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
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
public class QuizService {

    private final QuizRepository quizRepository;
    private final QuestionRepository questionRepository;
    private final AttemptRepository attemptRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final CertificateService certificateService;
    @org.springframework.beans.factory.annotation.Value("${academy.aso.scored-enabled:false}")
    private boolean asoScoredEnabled;
    @org.springframework.beans.factory.annotation.Autowired
    private GdQuestionBankService gdQuestionBankService;
    // ASO uses an explicit UTC clock irrespective of the developer machine zone.
    // Other exams retain their existing clock behavior.
    private static LocalDateTime nowFor(Quiz quiz) {
        return GdQuestionBankService.isGd(quiz.getSubCategory()) || com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory())
                ? LocalDateTime.now(ZoneOffset.UTC) : LocalDateTime.now();
    }
    private void requireAsoEnabled(Quiz quiz) {
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory()) && !asoScoredEnabled)
            throw new AttemptExpiredException("ASO scored access disabled: official marking and content review pending");
    }

    private void requireGdReady(Quiz quiz) {
        if (!GdQuestionBankService.isGd(quiz.getSubCategory())) return;
        try {
            var source = gdQuestionBankService.selectBound(quiz.getGdSourceBinding());
            var persisted = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quiz.getId());
            if (!Integer.valueOf(3600).equals(quiz.getDurationSeconds()) || persisted.size()!=50 || source.items().size()!=50)
                throw new IllegalStateException("GD structure changed");
            for (int i=0;i<50;i++) {
                Question q=persisted.get(i);var expected=source.items().get(i);
                if (!Objects.equals(q.getSection(),expected.section()) || !Objects.equals(q.getPrompt(),expected.prompt())
                    || !Objects.equals(q.getExplanation(),expected.explanation()) || !Objects.equals(q.getPoints(),expected.points())
                    || !Objects.equals(q.getNegativeMarkingFraction(),expected.negativeFraction()) || !Integer.valueOf(i+1).equals(q.getOrderIndex()))
                    throw new IllegalStateException("GD copied question changed");
                Set<String> actual=new HashSet<>(), wanted=new HashSet<>();
                if(q.getOptions()==null || q.getOptions().size()!=4) throw new IllegalStateException("GD copied options changed");
                for(var o:q.getOptions())actual.add(o.getText()+"\u0000"+o.isCorrect());
                for(var o:expected.options())wanted.add(o.text()+"\u0000"+o.id().equals(expected.correctOptionId()));
                if(!actual.equals(wanted))throw new IllegalStateException("GD copied answer changed");
            }
        } catch (IllegalStateException ex) {
            throw new AttemptExpiredException("GD scored access blocked: verified source, marking and approvals required");
        }
    }

    // GD practice is aspirant-only. Scoped to the GD practice binding
    // specifically (not every GD quiz, and not any other category) so this
    // never touches quiz-taking for any other role/exam on the platform.
    // Gated at attempt creation only -- an attempt can't exist for a non-
    // aspirant once this holds, so result/history reads stay covered via
    // the existing per-attempt ownership check without re-checking the role
    // on every read (which would risk blocking a user's own past results if
    // a role mapping ever changed after they legitimately practiced).
    private void requireAspirantForGdPractice(Quiz quiz, UserDetails userDetails) {
        if (!GdQuestionBankService.isGd(quiz.getSubCategory())) return;
        if (!gdQuestionBankService.isPracticeBinding(quiz.getGdSourceBinding())) return;
        if (!userDetailsRepository.isAspirantRole(userDetails.getId())) {
            throw new UnauthorizedAccessException("GD practice requires the aspirant role");
        }
    }

    @Transactional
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
                .stream().filter(quiz -> !GdQuestionBankService.isGd(quiz.getSubCategory()))
                .forEach(quiz -> result.add(toSummaryDTO(quiz, userDetails, false)));

        return result;
    }

    private QuizSummaryDTO toSummaryDTO(Quiz quiz, UserDetails userDetails, boolean mine) {
        QuizSummaryDTO dto = new QuizSummaryDTO();
        dto.setId(quiz.getId());
        dto.setTitle(quiz.getTitle());
        if(GdQuestionBankService.isGd(quiz.getSubCategory())&&gdQuestionBankService.isPracticeBinding(quiz.getGdSourceBinding())) {
            dto.setScoringMode(GdQuestionBankService.PRACTICE_MODE);dto.setScoringPolicyId(GdQuestionBankService.PRACTICE_ID);dto.setScoringPolicyVersion(GdQuestionBankService.PRACTICE_VERSION);dto.setScoringDisclaimer(GdQuestionBankService.PRACTICE_LABEL);
        }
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
                    if(practice(a)) {
                        dto.setScoringMode(a.getScoringMode());dto.setScoringPolicyId(a.getScoringPolicyId());dto.setScoringPolicyVersion(a.getScoringPolicyVersion());dto.setScoringDisclaimer(GdQuestionBankService.PRACTICE_LABEL);
                        var r=storedPracticeResult(a,false);dto.setCorrectCount(r.getCorrectCount());dto.setIncorrectCount(r.getIncorrectCount());dto.setUnansweredCount(r.getUnansweredCount());dto.setMaximumScore(50);dto.setPercentage(r.getPercentage());
                    }
                });
        return dto;
    }

    @Transactional
    public AttemptStartResponseDTO startAttempt(Long quizId, String callerUserId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new QuizNotFoundException("Quiz not found: " + quizId));
        requireAsoEnabled(quiz);
        requireGdReady(quiz);
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(quiz.getSubCategory())) {
            var qs=questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quizId);
            com.togsyn.tech.utility.AsoPaperPolicy.requireStructure(quiz.getDurationSeconds(),
                    qs.stream().filter(q->"PAPER_I".equals(q.getSection())).count(),
                    qs.stream().filter(q->"PAPER_II".equals(q.getSection())).count(),qs.size());
        }
        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);
        if (userDetails == null) {
            throw new UserNotFoundException("User not found: " + callerUserId);
        }
        requireAspirantForGdPractice(quiz, userDetails);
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
        attempt.setStartedAt(nowFor(quiz));
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());
        if(GdQuestionBankService.isGd(quiz.getSubCategory())&&gdQuestionBankService.isPracticeBinding(quiz.getGdSourceBinding())) {
            attempt.setScoringMode(GdQuestionBankService.PRACTICE_MODE);attempt.setScoringPolicyId(GdQuestionBankService.PRACTICE_ID);attempt.setScoringPolicyVersion(GdQuestionBankService.PRACTICE_VERSION);
            attempt.setGdPracticePolicySnapshot(gdQuestionBankService.practiceSnapshot(quiz.getGdSourceBinding()));
        }
        attempt = attemptRepository.save(attempt);

        // Funnel visibility (launch-readiness Priority 6) -- no PII, no
        // answer-key content, just enough to count starts and join against
        // the eventual MOCK_TEST_SUBMITTED line by attemptId.
        log.info("FUNNEL_EVENT event=MOCK_TEST_STARTED attemptId={} quizId={} userDetailsId={}",
                attempt.getId(), quiz.getId(), userDetails.getId());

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
        if(GdQuestionBankService.isGd(quiz.getSubCategory())) {
            try { requireGdReady(quiz); } catch(AttemptExpiredException ex) {return Optional.empty();}
        }
        if (nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt))) {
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
            pausedSeconds += (int) Duration.between(attempt.getPausedAt(), nowFor(attempt.getQuiz())).getSeconds();
        }
        return attempt.getStartedAt().plusSeconds(attempt.getQuiz().getDurationSeconds() + pausedSeconds);
    }

    @Transactional
    public AttemptStartResponseDTO pauseAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory()))
            throw new AttemptExpiredException("ASO paper clocks cannot be paused");
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is no longer in progress.");
        }
        if (nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt))) {
            finalizeExpiredAttempt(attempt);
            throw new AttemptExpiredException("This attempt's time ran out. Check your result instead.");
        }
        if (attempt.getPausedAt() == null) {
            attempt.setPausedAt(nowFor(attempt.getQuiz()));
            attemptRepository.save(attempt);
        }
        return buildAttemptStartResponse(attempt);
    }

    @Transactional
    public AttemptStartResponseDTO resumeAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory()))
            throw new AttemptExpiredException("ASO paper clocks cannot be paused");
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is no longer in progress.");
        }
        if (attempt.getPausedAt() != null) {
            int elapsed = (int) Duration.between(attempt.getPausedAt(), nowFor(attempt.getQuiz())).getSeconds();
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
        if(practice(attempt)) {response.setScoringMode(attempt.getScoringMode());response.setScoringPolicyId(attempt.getScoringPolicyId());response.setScoringPolicyVersion(attempt.getScoringPolicyVersion());response.setScoringDisclaimer(GdQuestionBankService.PRACTICE_LABEL);}
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory())) {
            var start=response.getStartedAt();
            var window=com.togsyn.tech.utility.AsoPaperPolicy.window(start,java.time.Instant.now());
            response.setExamId("TGPSC_ASO");
            response.setActivePaperId(window.paperId());
            response.setPaperDeadline(window.deadline());
            response.setPaperWindows(List.of(
                new AttemptStartResponseDTO.PaperWindow("PAPER_I",start,start.plusSeconds(9000)),
                new AttemptStartResponseDTO.PaperWindow("PAPER_II",start.plusSeconds(9000),start.plusSeconds(18000))));
        }
        response.setQuestions(questions.stream()
                .filter(q -> response.getActivePaperId() == null || response.getActivePaperId().equals(q.getSection()))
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
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is finalized and cannot be changed.");
        }
        if (attempt.getPausedAt() != null) {
            // Belt and braces -- the frontend hides the question UI while
            // paused, but a stale tab/multi-tab could still fire this.
            throw new AttemptExpiredException("This attempt is paused. Resume it before answering.");
        }
        if (nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt))) {
            throw new AttemptExpiredException("This attempt's time limit has passed. Submit to see your result.");
        }

        Question question = questionRepository.findById(request.getQuestionId())
                .orElseThrow(() -> new QuizNotFoundException("Question not found: " + request.getQuestionId()));
        if (question.getQuiz() == null || !attempt.getQuiz().getId().equals(question.getQuiz().getId())) {
            throw new QuizNotFoundException("Question does not belong to this attempt's quiz");
        }

        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory()) &&
                !com.togsyn.tech.utility.AsoPaperPolicy.answerAllowed(question.getSection(),
                    attempt.getStartedAt().toInstant(ZoneOffset.UTC),java.time.Instant.now()))
            throw new AttemptExpiredException("Question is outside the current ASO paper window");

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
        if (QuizAttemptStatus.SUBMITTED.name().equals(attempt.getStatus())
                || QuizAttemptStatus.EXPIRED.name().equals(attempt.getStatus())) {
            // Idempotent final submission returns the existing review; never regrades.
            return getAttemptResult(attemptId, callerUserId);
        }
        if (!QuizAttemptStatus.IN_PROGRESS.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is not open for submission.");
        }
        if (com.togsyn.tech.utility.AsoPaperPolicy.isAso(attempt.getQuiz().getSubCategory()) &&
                java.time.Instant.now().isBefore(attempt.getStartedAt().toInstant(ZoneOffset.UTC).plusSeconds(9000)))
            throw new AttemptExpiredException("ASO final submission is available in Paper II; Paper I advances automatically");
        boolean late = nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt));

        List<Question> allQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        gradeAndFinalize(attempt, allQuestions, late);

        return buildResult(attempt, allQuestions, attemptAnswerRepository.findByAttempt_Id(attemptId));
    }

    /** Shared by an explicit Submit click and by auto-finalizing an attempt whose time ran out unattended. */
    private void gradeAndFinalize(Attempt attempt, List<Question> allQuestions, boolean late) {
        List<AttemptAnswer> existingAnswers = attemptAnswerRepository.findByAttempt_Id(attempt.getId());
        Map<Long, AttemptAnswer> answersByQuestionId = existingAnswers.stream()
                .collect(Collectors.toMap(a -> a.getQuestion().getId(), a -> a));

        // A running double, not an int: a question's negativeMarkingFraction
        // (e.g. 1d/3) makes the per-question deduction fractional even
        // though points themselves are whole numbers. Only the FINAL total
        // is rounded back to the Integer Attempt.score column expects --
        // keeping that column's type unchanged avoids a wider migration
        // (DTOs, frontend result display, certificate eligibility checks)
        // for a feature that only needs the net total to end up correct.
        double totalScore = 0;
        for (Question question : allQuestions) {
            AttemptAnswer answer = answersByQuestionId.get(question.getId());
            int points = question.getPoints() != null ? question.getPoints() : 1;
            if (answer == null) {
                // Unanswered -- no negative marking on an unanswered
                // question on any real exam this catalog models (every
                // sourced "-X per wrong answer" pattern is phrased as
                // "wrong", never "unattempted") -- simply nothing to grade.
                // Not creating a row keeps the answer sheet's "unanswered"
                // state unambiguous (no selectedOption at all).
                continue;
            }
            boolean correct = answer.getSelectedOption() != null && answer.getSelectedOption().isCorrect();
            answer.setIsCorrect(correct);
            attemptAnswerRepository.save(answer);
            if (correct) {
                totalScore += points;
            } else if (answer.getSelectedOption() != null && question.getNegativeMarkingFraction() != null) {
                totalScore -= points * question.getNegativeMarkingFraction();
            }
        }

        if(practice(attempt)) {
            gdQuestionBankService.requirePracticeBinding(attempt.getGdPracticePolicySnapshot(),attempt.getQuiz().getGdSourceBinding());
            if(allQuestions.size()!=50 || allQuestions.stream().anyMatch(q->!Integer.valueOf(1).equals(q.getPoints())||!Double.valueOf(0).equals(q.getNegativeMarkingFraction())))throw new AttemptExpiredException("Practice policy/structure changed");
        }
        attempt.setSubmittedAt(nowFor(attempt.getQuiz()));
        attempt.setScore((int) Math.round(totalScore));
        attempt.setStatus(late ? QuizAttemptStatus.EXPIRED.name() : QuizAttemptStatus.SUBMITTED.name());
        if(practice(attempt)) {
            try {attempt.setGdPracticeResultSnapshot(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(buildResult(attempt,allQuestions,existingAnswers)));}
            catch(java.io.IOException ex){throw new AttemptExpiredException("Could not persist practice result snapshot");}
        }
        attemptRepository.save(attempt);

        // Funnel visibility (launch-readiness Priority 6) -- score only,
        // never the answer key or which questions were right/wrong.
        log.info("FUNNEL_EVENT event=MOCK_TEST_SUBMITTED attemptId={} quizId={} userDetailsId={} status={} score={} late={}",
                attempt.getId(), attempt.getQuiz().getId(), attempt.getUserDetails().getId(),
                attempt.getStatus(), attempt.getScore(), late);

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
        if (nowFor(attempt.getQuiz()).isAfter(effectiveDeadline(attempt))) {
            finalizeExpiredAttempt(attempt);
            throw new AttemptExpiredException("This attempt's time ran out. Check your result instead.");
        }
        return buildAttemptStartResponse(attempt);
    }

    @Transactional
    public AttemptResultDTO getAttemptResult(Long attemptId, String callerUserId) {
        Attempt attempt = loadOwnedAttempt(attemptId, callerUserId);
        if (!QuizAttemptStatus.SUBMITTED.name().equals(attempt.getStatus())
                && !QuizAttemptStatus.EXPIRED.name().equals(attempt.getStatus())) {
            throw new AttemptExpiredException("This attempt is not finalized for review.");
        }
        if(practice(attempt))return storedPracticeResult(attempt,true);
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
        if(practice(attempt)) {
            result.setScoringMode(attempt.getScoringMode());result.setScoringPolicyId(attempt.getScoringPolicyId());result.setScoringPolicyVersion(attempt.getScoringPolicyVersion());result.setScoringDisclaimer(GdQuestionBankService.PRACTICE_LABEL);
            int correct=(int)reviews.stream().filter(AnswerReviewDTO::isCorrect).count();int unanswered=(int)reviews.stream().filter(r->r.getSelectedOptionId()==null).count();
            result.setCorrectCount(correct);result.setUnansweredCount(unanswered);result.setIncorrectCount(50-correct-unanswered);result.setMaximumScore(50);result.setPercentage(result.getTotalScore()*2.0);
            for(var section:sectionScores) {int empty=(int)reviews.stream().filter(r->Objects.equals(r.getSection(),section.getSection())&&r.getSelectedOptionId()==null).count();section.setUnanswered(empty);section.setIncorrect(section.getTotal()-section.getCorrect()-empty);}
        }
        return result;
    }

    private Attempt loadOwnedAttempt(Long attemptId, String callerUserId) {
        Attempt attempt = attemptRepository.findLockedById(attemptId)
                .orElseThrow(() -> new AttemptNotFoundException("Attempt not found: " + attemptId));
        requireAsoEnabled(attempt.getQuiz());
        if (!attempt.getUserDetails().getUserId().equals(callerUserId)) {
            throw new UnauthorizedAccessException("This attempt does not belong to the caller");
        }
        if(practice(attempt)&&(QuizAttemptStatus.SUBMITTED.name().equals(attempt.getStatus())||QuizAttemptStatus.EXPIRED.name().equals(attempt.getStatus()))) {
            try{gdQuestionBankService.requirePracticeHistory(attempt.getGdPracticePolicySnapshot());}catch(IllegalStateException ex){throw new AttemptExpiredException("Practice history access disabled");}
            return attempt;
        }
        requireGdReady(attempt.getQuiz());
        if(practice(attempt)) {
            gdQuestionBankService.requirePracticeBinding(attempt.getGdPracticePolicySnapshot(),attempt.getQuiz().getGdSourceBinding());
        }
        return attempt;
    }

    private boolean practice(Attempt a) {return GdQuestionBankService.isGd(a.getQuiz().getSubCategory())&&GdQuestionBankService.PRACTICE_MODE.equals(a.getScoringMode());}
    private AttemptResultDTO storedPracticeResult(Attempt a,boolean requireAccess) {
        try {
            if(requireAccess)gdQuestionBankService.requirePracticeHistory(a.getGdPracticePolicySnapshot());else gdQuestionBankService.requirePracticeSnapshot(a.getGdPracticePolicySnapshot());
            if(!GdQuestionBankService.PRACTICE_ID.equals(a.getScoringPolicyId())||!GdQuestionBankService.PRACTICE_VERSION.equals(a.getScoringPolicyVersion()))throw new IllegalStateException("Unknown historical policy");
            var r=new com.fasterxml.jackson.databind.ObjectMapper().readValue(a.getGdPracticeResultSnapshot(),AttemptResultDTO.class);
            if(!Objects.equals(r.getAttemptId(),a.getId())||r.getTotalScore()!=a.getScore()||!GdQuestionBankService.PRACTICE_LABEL.equals(r.getScoringDisclaimer())||!GdQuestionBankService.PRACTICE_MODE.equals(r.getScoringMode())||!GdQuestionBankService.PRACTICE_ID.equals(r.getScoringPolicyId())||!GdQuestionBankService.PRACTICE_VERSION.equals(r.getScoringPolicyVersion()))throw new IllegalStateException("Practice result snapshot mismatch");
            return r;
        }catch(Exception ex){throw new AttemptExpiredException("Practice result snapshot unavailable");}
    }
}
