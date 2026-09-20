package com.togsyn.tech.service;

import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.AttemptExpiredException;
import com.togsyn.tech.exception.AttemptNotFoundException;
import com.togsyn.tech.exception.QuizNotFoundException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.repo.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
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

    public List<QuizSummaryDTO> listQuizzes() {
        return quizRepository.findAll().stream().map(quiz -> {
            QuizSummaryDTO dto = new QuizSummaryDTO();
            dto.setId(quiz.getId());
            dto.setTitle(quiz.getTitle());
            dto.setDurationSeconds(quiz.getDurationSeconds());
            dto.setQuestionCount(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quiz.getId()).size());
            return dto;
        }).collect(Collectors.toList());
    }

    @Transactional
    public AttemptStartResponseDTO startAttempt(Long quizId, String callerUserId) {
        Quiz quiz = quizRepository.findById(quizId)
                .orElseThrow(() -> new QuizNotFoundException("Quiz not found: " + quizId));
        UserDetails userDetails = userDetailsRepository.findByUserId(callerUserId);
        if (userDetails == null) {
            throw new UserNotFoundException("User not found: " + callerUserId);
        }

        Attempt attempt = new Attempt();
        attempt.setQuiz(quiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(LocalDateTime.now());
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());
        attempt = attemptRepository.save(attempt);

        List<Question> questions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(quizId);

        AttemptStartResponseDTO response = new AttemptStartResponseDTO();
        response.setAttemptId(attempt.getId());
        response.setStartedAt(attempt.getStartedAt());
        response.setDeadline(attempt.getStartedAt().plusSeconds(quiz.getDurationSeconds()));
        response.setQuestions(questions.stream().map(this::toQuestionForAttemptDTO).collect(Collectors.toList()));
        return response;
    }

    private QuestionForAttemptDTO toQuestionForAttemptDTO(Question question) {
        QuestionForAttemptDTO dto = new QuestionForAttemptDTO();
        dto.setId(question.getId());
        dto.setSection(question.getSection());
        dto.setPrompt(question.getPrompt());
        dto.setOrderIndex(question.getOrderIndex());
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
        LocalDateTime deadline = attempt.getStartedAt().plusSeconds(attempt.getQuiz().getDurationSeconds());
        if (LocalDateTime.now().isAfter(deadline)) {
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
        LocalDateTime deadline = attempt.getStartedAt().plusSeconds(attempt.getQuiz().getDurationSeconds());
        boolean late = LocalDateTime.now().isAfter(deadline);

        List<Question> allQuestions = questionRepository.findByQuiz_IdOrderByOrderIndexAsc(attempt.getQuiz().getId());
        List<AttemptAnswer> existingAnswers = attemptAnswerRepository.findByAttempt_Id(attemptId);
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

        return buildResult(attempt, allQuestions, attemptAnswerRepository.findByAttempt_Id(attemptId));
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
