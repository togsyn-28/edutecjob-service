package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.AttemptExpiredException;
import com.togsyn.tech.exception.AttemptNotFoundException;
import com.togsyn.tech.exception.QuizAlreadyAttemptedException;
import com.togsyn.tech.exception.QuizNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

// The one rule that matters most here: the client-side countdown timer is
// cosmetic only. Every deadline check below is computed server-side from
// Attempt.startedAt + Quiz.durationSeconds -- a candidate cannot extend
// their own time limit by manipulating the frontend.
@Service
@RequiredArgsConstructor
public class QuizService {

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final AttemptRepository attemptRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final CertificateService certificateService;

    public List<QuizSummaryDTO> listQuizzes(String callerUserId) {
        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);

        List<QuizSummaryDTO> result = new ArrayList<>();
        // The caller's own generated quizzes first -- including still-
        // GENERATING and FAILED ones, so a paid/free generation never just
        // disappears from view the moment it leaves the generate page.
        if (userDetails != null) {
            quizRepository.findByOwnerUserDetails_IdOrderByIdDesc(userDetails.getId())
                    .forEach(quiz -> result.add(toSummaryDTO(quiz, userDetails, true)));
        }

        // Then shared/seeded quizzes -- a private, paid AI-generated quiz
        // must never appear in another user's list. See QuizRepository.
        quizRepository.findByOwnerUserDetailsIsNullAndGenerationStatus(QuizGenerationStatus.READY.name())
                .forEach(quiz -> result.add(toSummaryDTO(quiz, userDetails, false)));

        return result;
    }

    private QuizSummaryDTO toSummaryDTO(Quiz quiz, UserDetails userDetails, boolean mine) {
        QuizSummaryDTO dto = new QuizSummaryDTO();
        dto.setId(quiz.getId());
        dto.setTitle(quiz.getTitle());
        dto.setDurationSeconds(quiz.getDurationSeconds());
        dto.setMine(mine);
        dto.setGenerationStatus(quiz.getGenerationStatus());

        if (!QuizGenerationStatus.READY.name().equals(quiz.getGenerationStatus())) {
            // Still generating or failed -- there are no questions/attempts
            // to report yet.
            dto.setQuestionCount(0);
            return dto;
        }
        dto.setQuestionCount(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quiz.getId()).size());
        if (userDetails == null) {
            return dto;
        }

        findResumableAttempt(quiz, userDetails).ifPresent(a -> dto.setInProgressAttemptId(a.getId()));
        attemptRepository.findFirstByQuiz_IdAndUserDetails_IdOrderByStartedAtDesc(quiz.getId(), userDetails.getId())
                .filter(a -> !QuizAttemptStatus.IN_PROGRESS.name().equals(a.getStatus()))
                .ifPresent(a -> {
                    dto.setCompletedAttemptId(a.getId());
                    dto.setScore(a.getScore());
                });
        return dto;
    }

    @Transactional
    public AttemptStartResponseDTO startAttempt(Long quizId, String callerUserId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new QuizNotFoundException("Quiz not found: " + quizId));
        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);
        if (userDetails == null) {
            throw new UserNotFoundException("User not found: " + callerUserId);
        }
        // A private (owned) quiz can only be attempted by the user who paid
        // to generate it -- and regardless of ownership, it must actually
        // be READY (not still generating, not failed).
        if (quiz.getOwnerUserDetails() != null && !quiz.getOwnerUserDetails().getUserId().equals(callerUserId)) {
            throw new UnauthorizedAccessException("This quiz does not belong to the caller");
        }
        if (!QuizGenerationStatus.READY.name().equals(quiz.getGenerationStatus())) {
            throw new AttemptExpiredException("This quiz isn't ready yet.");
        }

        // Idempotent by design -- a candidate re-clicking "Start Test" (or a
        // network hiccup causing a retry) resumes their existing attempt
        // with its ORIGINAL startedAt rather than silently creating a second
        // one with a fresh clock. Time spent away is not given back.
        Optional<Attempt> resumable = findResumableAttempt(quiz, userDetails);
        if (resumable.isPresent()) {
            return buildAttemptStartResponse(resumable.get());
        }

        // A private (paid) quiz is one attempt only -- once any attempt
        // (submitted or expired) exists for it, no new one is created even
        // though the old one is no longer "resumable." Shared/seeded quizzes
        // are meant to be retaken and skip this check entirely.
        if (quiz.getOwnerUserDetails() != null
                && attemptRepository.existsByQuiz_IdAndUserDetails_Id(quizId, userDetails.getId())) {
            throw new QuizAlreadyAttemptedException("You've already used your attempt for this test. Check your result, or generate a new one.");
        }

        Attempt attempt = new Attempt();
        attempt.setQuiz(quiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(LocalDateTime.now());
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());
        attempt = attemptRepository.save(attempt);

        return buildAttemptStartResponse(attempt);
    }

    /**
     * Looks up this user's IN_PROGRESS attempt on this quiz, if any. If one
     * exists but its deadline has already passed (e.g. they lost power/
     * network and came back well after time was up), it's finalized here --
     * graded and marked EXPIRED -- and treated as not resumable, since
     * "spend the full time" should end the attempt, not silently keep it
     * open forever.
     */
    private Optional<Attempt> findResumableAttempt(Quiz quiz, UserDetails userDetails) {
        Optional<Attempt> inProgress = attemptRepository.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(
                quiz.getId(), userDetails.getId(), QuizAttemptStatus.IN_PROGRESS.name());
        if (inProgress.isEmpty()) {
            return Optional.empty();
        }
        Attempt attempt = inProgress.get();
        if (LocalDateTime.now().isAfter(effectiveDeadline(attempt))) {
            finalizeExpiredAttempt(attempt);
            return Optional.empty();
        }
        return Optional.of(attempt);
    }

    /** Grades and closes out an attempt whose time ran out while nobody was watching. */
    private void finalizeExpiredAttempt(Attempt attempt) {
        List<Question> allQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        gradeAndFinalize(attempt, allQuestions, true);
    }

    /**
     * The real deadline, shifted forward by every second this attempt has
     * ever spent paused -- including a pause that's still open right now.
     * Because an open pause's elapsed time (now - pausedAt) is added back in
     * on every call, the gap between "now" and this deadline stays constant
     * for as long as the pause lasts, which is exactly what makes the
     * countdown appear frozen without the server needing a background job
     * or the client needing anything smarter than "stop ticking locally."
     * Resuming (see resumeAttempt()) folds that open-ended gap into
     * totalPausedSeconds and clears pausedAt, making the shift permanent.
     */
    private LocalDateTime effectiveDeadline(Attempt attempt) {
        int pausedSeconds = attempt.getTotalPausedSeconds() != null ? attempt.getTotalPausedSeconds() : 0;
        if (attempt.getPausedAt() != null) {
            pausedSeconds += (int) Duration.between(attempt.getPausedAt(), LocalDateTime.now()).getSeconds();
        }
        return attempt.getStartedAt().plusSeconds(attempt.getQuiz().getDurationSeconds() + pausedSeconds);
    }

    @Transactional
    public AttemptStartResponseDTO pauseAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is no longer in progress.");
        }
        if (LocalDateTime.now().isAfter(effectiveDeadline(attempt))) {
            finalizeExpiredAttempt(attempt);
            throw new AttemptExpiredException("This attempt's time ran out. Check your result instead.");
        }
        if (attempt.getPausedAt() == null) {
            attempt.setPausedAt(LocalDateTime.now());
            attemptRepository.save(attempt);
        }
        return buildAttemptStartResponse(attempt);
    }

    @Transactional
    public AttemptStartResponseDTO resumeAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is no longer in progress.");
        }
        if (attempt.getPausedAt() != null) {
            int elapsed = (int) Duration.between(attempt.getPausedAt(), LocalDateTime.now()).getSeconds();
            int priorPaused = attempt.getTotalPausedSeconds() != null ? attempt.getTotalPausedSeconds() : 0;
            attempt.setTotalPausedSeconds(priorPaused + elapsed);
            attempt.setPausedAt(null);
            attemptRepository.save(attempt);
        }
        return buildAttemptStartResponse(attempt);
    }

    private AttemptStartResponseDTO buildAttemptStartResponse(Attempt attempt) {
        List<Question> questions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        Map<Long, Long> selectedByQuestionId = attemptAnswerRepository.findByAttempt_Id(attempt.getId()).stream()
                .filter(a -> a.getSelectedOption() != null)
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a.getSelectedOption().getId()));

        AttemptStartResponseDTO response = new AttemptStartResponseDTO();
        response.setAttemptId(attempt.getId());
        // This server always runs in UTC (see AttemptStartResponseDTO's
        // Javadoc) -- treating the naive LocalDateTime as UTC here is
        // correct, not an assumption, since that's the clock it came from.
        response.setStartedAt(attempt.getStartedAt().toInstant(ZoneOffset.UTC));
        response.setDeadline(effectiveDeadline(attempt).toInstant(ZoneOffset.UTC));
        response.setPaused(attempt.getPausedAt() != null);
        response.setQuestions(questions.stream()
                .map(q -> toQuestionForAttemptDTO(q, selectedByQuestionId.get(q.getId())))
                .collect(Collectors.toList()));
        return response;
    }

    private QuestionForAttemptDTO toQuestionForAttemptDTO(Question question, Long selectedOptionId) {
        QuestionForAttemptDTO dto = new QuestionForAttemptDTO();
        dto.setId(question.getId());
        dto.setSection(question.getSection());
        dto.setPrompt(question.getPrompt());
        dto.setOrderIndex(question.getOrderIndex());
        dto.setSelectedOptionId(selectedOptionId);
        dto.setOptions(question.getOptions().stream().map(opt -> {
            QuestionOptionDTO optDto = new QuestionOptionDTO();
            optDto.setId(opt.getId());
            optDto.setText(opt.getText());
            return optDto;
            // Deliberately never sets isCorrect here -- see QuestionOptionDTO.
        }).collect(Collectors.toList()));
        return dto;
    }

    @Transactional
    public void submitAnswer(Long attemptId, String callerUserId, SubmitAnswerRequestDTO request) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (attempt.getPausedAt() != null) {
            // Belt and braces -- the frontend hides the question UI while
            // paused, but a stale tab/multi-tab could still fire this.
            throw new AttemptExpiredException("This attempt is paused. Resume it before answering.");
        }
        if (LocalDateTime.now().isAfter(effectiveDeadline(attempt))) {
            throw new AttemptExpiredException("This attempt's time limit has passed. Submit to see your result.");
        }

        Question question = questionRepository.findById(request.getQuestionId())
                .orElseThrow(() -> new QuizNotFoundException("Question not found: " + request.getQuestionId()));

        AttemptAnswer answer = attemptAnswerRepository
                .findByAttempt_IdAndQuestion_Id(attemptId, request.getQuestionId())
                .orElseGet(() -> {
                    AttemptAnswer newAnswer = new AttemptAnswer();
                    newAnswer.setAttempt(attempt);
                    newAnswer.setQuestion(question);
                    return newAnswer;
                });

        if (request.getSelectedOptionId() == null) {
            answer.setSelectedOption(null);
        } else {
            QuestionOption selected = question.getOptions().stream()
                    .filter(o -> o.getId().equals(request.getSelectedOptionId()))
                    .findFirst()
                    .orElseThrow(() -> new QuizNotFoundException("Option not found for this question"));
            answer.setSelectedOption(selected);
        }
        // isCorrect is intentionally left unset until submitAttempt() grades
        // the whole thing at once -- no point scoring answer-by-answer when
        // a candidate can still change their mind before final submit.
        attemptAnswerRepository.save(answer);
    }

    @Transactional
    public AttemptResultDTO submitAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        boolean late = LocalDateTime.now().isAfter(effectiveDeadline(attempt));

        List<Question> allQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        gradeAndFinalize(attempt, allQuestions, late);

        return buildResult(attempt, allQuestions, attemptAnswerRepository.findByAttempt_Id(attemptId));
    }

    /** Shared by an explicit Submit click and by auto-finalizing an attempt whose time ran out unattended. */
    private void gradeAndFinalize(Attempt attempt, List<Question> allQuestions, boolean late) {
        List<AttemptAnswer> existingAnswers = attemptAnswerRepository.findByAttempt_Id(attempt.getId());
        Map<Long, AttemptAnswer> answersByQuestionId = existingAnswers.stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a));

        int totalScore = 0;
        for (Question question : allQuestions) {
            AttemptAnswer answer = answersByQuestionId.get(question.getId());
            if (answer == null) {
                // Unanswered -- no negative marking, so simply nothing to
                // grade. Not creating a row keeps the answer sheet's
                // "unanswered" state unambiguous (no selectedOption at all).
                continue;
            }
            boolean correct = answer.getSelectedOption() != null && answer.getSelectedOption().isCorrect();
            answer.setIsCorrect(correct);
            attemptAnswerRepository.save(answer);
            if (correct) {
                totalScore += question.getPoints() != null ? question.getPoints() : 1;
            }
        }

        attempt.setSubmittedAt(LocalDateTime.now());
        attempt.setScore(totalScore);
        attempt.setStatus(late ? QuizAttemptStatus.EXPIRED.name() : QuizAttemptStatus.SUBMITTED.name());
        attemptRepository.save(attempt);

        // No-op for anything that isn't a passing CERTIFICATION attempt --
        // see CertificateService.issueIfEligible. A late/expired submit can
        // still earn a certificate (passing the content is what matters,
        // not whether Submit was clicked before the clock ran out) --
        // same no-negative-marking philosophy as the score itself.
        certificateService.issueIfEligible(attempt, attempt.getQuiz().getCategory(),
                attempt.getQuiz().getSubCategory(), allQuestions.size());
    }

    /**
     * Reloads an in-progress attempt's current state (questions + prior
     * selections) without creating or mutating anything on the happy path --
     * used when the attempt page itself is reloaded directly (e.g. after a
     * network drop) rather than navigated to via the quiz list.
     */
    @Transactional
    public AttemptStartResponseDTO getAttemptState(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is no longer in progress. Check your result instead.");
        }
        if (LocalDateTime.now().isAfter(effectiveDeadline(attempt))) {
            finalizeExpiredAttempt(attempt);
            throw new AttemptExpiredException("This attempt's time ran out. Check your result instead.");
        }
        return buildAttemptStartResponse(attempt);
    }

    public AttemptResultDTO getAttemptResult(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt hasn't been submitted yet.");
        }
        List<Question> allQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        List<AttemptAnswer> answers = attemptAnswerRepository.findByAttempt_Id(attemptId);
        return buildResult(attempt, allQuestions, answers);
    }

    private AttemptResultDTO buildResult(Attempt attempt, List<Question> allQuestions, List<AttemptAnswer> answers) {
        Map<Long, AttemptAnswer> answersByQuestionId = answers.stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a));

        Map<String, int[]> sectionTally = new LinkedHashMap<>(); // [correct, total]
        List<AnswerReviewDTO> reviews = new ArrayList<>();

        for (Question question : allQuestions) {
            String section = question.getSection();
            sectionTally.putIfAbsent(section, new int[2]);
            sectionTally.get(section)[1]++;

            AttemptAnswer answer = answersByQuestionId.get(question.getId());
            QuestionOption correctOption = question.getOptions().stream()
                    .filter(QuestionOption::isCorrect)
                    .findFirst()
                    .orElse(null);

            AnswerReviewDTO review = new AnswerReviewDTO();
            review.setQuestionId(question.getId());
            review.setSection(section);
            review.setPrompt(question.getPrompt());
            review.setExplanation(question.getExplanation());
            review.setOptions(question.getOptions().stream().map(opt -> {
                AnswerOptionReviewDTO optDto = new AnswerOptionReviewDTO();
                optDto.setId(opt.getId());
                optDto.setText(opt.getText());
                optDto.setCorrect(opt.isCorrect());
                return optDto;
            }).collect(Collectors.toList()));
            if (correctOption != null) {
                review.setCorrectOptionId(correctOption.getId());
                review.setCorrectOptionText(correctOption.getText());
            }
            if (answer != null && answer.getSelectedOption() != null) {
                review.setSelectedOptionId(answer.getSelectedOption().getId());
                review.setSelectedOptionText(answer.getSelectedOption().getText());
                review.setCorrect(Boolean.TRUE.equals(answer.getIsCorrect()));
                if (review.isCorrect()) {
                    sectionTally.get(section)[0]++;
                }
            }
            reviews.add(review);
        }

        List<SectionScoreDTO> sectionScores = sectionTally.entrySet().stream().map(e -> {
            SectionScoreDTO dto = new SectionScoreDTO();
            dto.setSection(e.getKey());
            dto.setCorrect(e.getValue()[0]);
            dto.setTotal(e.getValue()[1]);
            return dto;
        }).collect(Collectors.toList());

        AttemptResultDTO result = new AttemptResultDTO();
        result.setAttemptId(attempt.getId());
        result.setTotalScore(attempt.getScore() != null ? attempt.getScore() : 0);
        result.setTotalQuestions(allQuestions.size());
        result.setSectionScores(sectionScores);
        result.setAnswers(reviews);
        return result;
    }

    private Attempt loadOwnedAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = attemptRepository.findById(attemptId)
                .orElseThrow(() -> new AttemptNotFoundException("Attempt not found: " + attemptId));
        if (!attempt.getUserDetails().getUserId().equals(callerUserId)) {
            throw new UnauthorizedAccessException("This attempt does not belong to the caller");
        }
        return attempt;
    }

}
