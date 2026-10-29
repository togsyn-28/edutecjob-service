package com.togsyn.tech.service;

import com.togsyn.tech.dto.AttemptResultDTO;
import com.togsyn.tech.dto.AttemptStartResponseDTO;
import com.togsyn.tech.dto.QuizSummaryDTO;
import com.togsyn.tech.dto.SectionScoreDTO;
import com.togsyn.tech.dto.SubmitAnswerRequestDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.AttemptExpiredException;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuizServiceTest {

    @Mock private QuizRepository quizRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private AttemptRepository attemptRepository;
    @Mock private AttemptAnswerRepository attemptAnswerRepository;
    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private CertificateService certificateService;

    private QuizService quizService;

    private Quiz quiz;
    private UserDetails userDetails;
    private Question arithmeticQuestion;
    private QuestionOption correctOption;
    private QuestionOption wrongOption;
    private Question reasoningQuestion;
    private QuestionOption reasoningCorrectOption;

    @BeforeEach
    void setUp() {
        quizService = new QuizService(quizRepository, questionRepository, attemptRepository,
                attemptAnswerRepository, userDetailsRepository, certificateService);

        quiz = new Quiz();
        quiz.setId(1L);
        quiz.setTitle("TS SI/Constable Preliminary Mock Test");
        quiz.setDurationSeconds(10800); // 3 hours
        quiz.setGenerationStatus(QuizGenerationStatus.READY.name()); // shared/seeded quiz, always READY

        userDetails = new UserDetails();
        userDetails.setId(1L);
        userDetails.setUserId("keycloak-user-1");

        correctOption = new QuestionOption();
        correctOption.setId(10L);
        correctOption.setText("90 km/h");
        correctOption.setCorrect(true);

        wrongOption = new QuestionOption();
        wrongOption.setId(11L);
        wrongOption.setText("60 km/h");
        wrongOption.setCorrect(false);

        arithmeticQuestion = new Question();
        arithmeticQuestion.setId(100L);
        arithmeticQuestion.setQuiz(quiz);
        arithmeticQuestion.setSection("ARITHMETIC");
        arithmeticQuestion.setPoints(1);
        arithmeticQuestion.setOptions(List.of(correctOption, wrongOption));

        reasoningCorrectOption = new QuestionOption();
        reasoningCorrectOption.setId(20L);
        reasoningCorrectOption.setCorrect(true);

        reasoningQuestion = new Question();
        reasoningQuestion.setId(200L);
        reasoningQuestion.setQuiz(quiz);
        reasoningQuestion.setSection("REASONING");
        reasoningQuestion.setPoints(1);
        reasoningQuestion.setOptions(List.of(reasoningCorrectOption));
    }

    @Test
    void listQuizzes_includesCallersOwnQuizzes_inEveryGenerationStatus() {
        Quiz generating = new Quiz();
        generating.setId(50L);
        generating.setTitle("My Technical Mock Test");
        generating.setOwnerUserDetails(userDetails);
        generating.setGenerationStatus(QuizGenerationStatus.GENERATING.name());

        Quiz failed = new Quiz();
        failed.setId(51L);
        failed.setTitle("My Failed Mock Test");
        failed.setOwnerUserDetails(userDetails);
        failed.setGenerationStatus(QuizGenerationStatus.FAILED.name());

        when(userDetailsRepository.findByUserId("keycloak-user-1")).thenReturn(userDetails);
        when(quizRepository.findByOwnerUserDetails_IdOrderByIdDesc(1L))
                .thenReturn(List.of(generating, failed));
        when(quizRepository.findByOwnerUserDetailsIsNullAndGenerationStatus(QuizGenerationStatus.READY.name()))
                .thenReturn(List.of());

        List<QuizSummaryDTO> result = quizService.listQuizzes("keycloak-user-1");

        assertThat(result).hasSize(2);
        assertThat(result).allMatch(QuizSummaryDTO::isMine);
        QuizSummaryDTO generatingDto = result.stream().filter(d -> d.getId().equals(50L)).findFirst().orElseThrow();
        assertThat(generatingDto.getGenerationStatus()).isEqualTo("GENERATING");
        QuizSummaryDTO failedDto = result.stream().filter(d -> d.getId().equals(51L)).findFirst().orElseThrow();
        assertThat(failedDto.getGenerationStatus()).isEqualTo("FAILED");
        // Neither has questions to generate a count from yet.
        verify(questionRepository, never()).findByQuiz_IdOrderByOrderIndexAsc(any());
    }

    @Test
    void listQuizzes_showsCompletedScore_forOwnReadyQuizWithSubmittedAttempt() {
        quiz.setOwnerUserDetails(userDetails); // my own generated (and already attempted) quiz

        Attempt submitted = new Attempt();
        submitted.setId(777L);
        submitted.setQuiz(quiz);
        submitted.setUserDetails(userDetails);
        submitted.setStatus(QuizAttemptStatus.SUBMITTED.name());
        submitted.setScore(9);

        when(userDetailsRepository.findByUserId("keycloak-user-1")).thenReturn(userDetails);
        when(quizRepository.findByOwnerUserDetails_IdOrderByIdDesc(1L)).thenReturn(List.of(quiz));
        when(quizRepository.findByOwnerUserDetailsIsNullAndGenerationStatus(QuizGenerationStatus.READY.name()))
                .thenReturn(List.of());
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(arithmeticQuestion, reasoningQuestion));
        when(attemptRepository.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(
                1L, 1L, QuizAttemptStatus.IN_PROGRESS.name())).thenReturn(Optional.empty());
        when(attemptRepository.findFirstByQuiz_IdAndUserDetails_IdOrderByStartedAtDesc(1L, 1L))
                .thenReturn(Optional.of(submitted));

        List<QuizSummaryDTO> result = quizService.listQuizzes("keycloak-user-1");

        assertThat(result).hasSize(1);
        QuizSummaryDTO dto = result.get(0);
        assertThat(dto.isMine()).isTrue();
        assertThat(dto.getCompletedAttemptId()).isEqualTo(777L);
        assertThat(dto.getScore()).isEqualTo(9);
        // Already completed -- must not be offered to start/resume again.
        assertThat(dto.getInProgressAttemptId()).isNull();
    }

    @Test
    void listQuizzes_stillIncludesSharedReadyQuizzes_alongsideOwnOnes() {
        when(userDetailsRepository.findByUserId("keycloak-user-1")).thenReturn(userDetails);
        when(quizRepository.findByOwnerUserDetails_IdOrderByIdDesc(1L)).thenReturn(List.of());
        when(quizRepository.findByOwnerUserDetailsIsNullAndGenerationStatus(QuizGenerationStatus.READY.name()))
                .thenReturn(List.of(quiz)); // quiz has no owner in setUp()
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(arithmeticQuestion, reasoningQuestion));
        when(attemptRepository.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(
                1L, 1L, QuizAttemptStatus.IN_PROGRESS.name())).thenReturn(Optional.empty());
        when(attemptRepository.findFirstByQuiz_IdAndUserDetails_IdOrderByStartedAtDesc(1L, 1L))
                .thenReturn(Optional.empty());

        List<QuizSummaryDTO> result = quizService.listQuizzes("keycloak-user-1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).isMine()).isFalse();
    }

    @Test
    void startAttempt_computesDeadlineFromServerTime_notClientInput() {
        when(quizRepository.findById(1L)).thenReturn(Optional.of(quiz));
        when(userDetailsRepository.findByUserId("keycloak-user-1")).thenReturn(userDetails);
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(arithmeticQuestion, reasoningQuestion));
        when(attemptRepository.save(any(Attempt.class))).thenAnswer(inv -> {
            Attempt a = inv.getArgument(0);
            a.setId(500L);
            return a;
        });

        AttemptStartResponseDTO response = quizService.startAttempt(1L, "keycloak-user-1");

        assertThat(response.getAttemptId()).isEqualTo(500L);
        assertThat(response.getDeadline()).isEqualTo(response.getStartedAt().plusSeconds(10800));
        assertThat(response.getQuestions()).hasSize(2);
        // The correct-answer flag must never reach the client during an
        // active attempt -- QuestionOptionDTO has no isCorrect field at all,
        // so this is really a compile-time guarantee, but assert the option
        // text/id still comes through correctly.
        assertThat(response.getQuestions().get(0).getOptions())
                .extracting("id").containsExactlyInAnyOrder(10L, 11L);
    }

    @Test
    void submitAnswer_rejectsAfterServerSideDeadline() {
        Attempt expiredAttempt = new Attempt();
        expiredAttempt.setId(500L);
        expiredAttempt.setQuiz(quiz);
        expiredAttempt.setUserDetails(userDetails);
        expiredAttempt.setStartedAt(LocalDateTime.now().minusHours(4)); // 4h ago, 3h limit
        expiredAttempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());

        when(attemptRepository.findById(500L)).thenReturn(Optional.of(expiredAttempt));

        SubmitAnswerRequestDTO request = new SubmitAnswerRequestDTO();
        request.setQuestionId(100L);
        request.setSelectedOptionId(10L);

        assertThrows(AttemptExpiredException.class,
                () -> quizService.submitAnswer(500L, "keycloak-user-1", request));
        verify(attemptAnswerRepository, never()).save(any());
    }

    @Test
    void submitAnswer_rejectsWhenAttemptBelongsToAnotherUser() {
        Attempt othersAttempt = new Attempt();
        othersAttempt.setId(500L);
        othersAttempt.setQuiz(quiz);
        UserDetails someoneElse = new UserDetails();
        someoneElse.setUserId("a-different-user");
        othersAttempt.setUserDetails(someoneElse);
        othersAttempt.setStartedAt(LocalDateTime.now());

        when(attemptRepository.findById(500L)).thenReturn(Optional.of(othersAttempt));

        SubmitAnswerRequestDTO request = new SubmitAnswerRequestDTO();
        request.setQuestionId(100L);

        assertThrows(UnauthorizedAccessException.class,
                () -> quizService.submitAnswer(500L, "keycloak-user-1", request));
    }

    @Test
    void submitAttempt_gradesCorrectlyAndBuildsSectionWiseBreakdown_noNegativeMarking() {
        Attempt attempt = new Attempt();
        attempt.setId(500L);
        attempt.setQuiz(quiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(LocalDateTime.now().minusMinutes(30)); // well within 3h
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());

        AttemptAnswer correctAnswer = new AttemptAnswer();
        correctAnswer.setAttempt(attempt);
        correctAnswer.setQuestion(arithmeticQuestion);
        correctAnswer.setSelectedOption(correctOption);
        // Reasoning question left unanswered entirely -- no AttemptAnswer
        // row for it at all, exercising the "unanswered, zero penalty" path.

        when(attemptRepository.findById(500L)).thenReturn(Optional.of(attempt));
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(arithmeticQuestion, reasoningQuestion));
        when(attemptAnswerRepository.findByAttempt_Id(500L))
                .thenReturn(List.of(correctAnswer))
                .thenReturn(List.of(correctAnswer)); // called again in buildResult
        when(attemptRepository.save(any(Attempt.class))).thenAnswer(inv -> inv.getArgument(0));
        when(attemptAnswerRepository.save(any(AttemptAnswer.class))).thenAnswer(inv -> inv.getArgument(0));

        AttemptResultDTO result = quizService.submitAttempt(500L, "keycloak-user-1");

        assertThat(result.getTotalScore()).isEqualTo(1); // only the arithmetic question is correct
        assertThat(result.getTotalQuestions()).isEqualTo(2);
        assertThat(attempt.getStatus()).isEqualTo(QuizAttemptStatus.SUBMITTED.name());

        SectionScoreDTO arithmeticScore = result.getSectionScores().stream()
                .filter(s -> s.getSection().equals("ARITHMETIC")).findFirst().orElseThrow();
        assertThat(arithmeticScore.getCorrect()).isEqualTo(1);
        assertThat(arithmeticScore.getTotal()).isEqualTo(1);

        SectionScoreDTO reasoningScore = result.getSectionScores().stream()
                .filter(s -> s.getSection().equals("REASONING")).findFirst().orElseThrow();
        assertThat(reasoningScore.getCorrect()).isEqualTo(0);
        assertThat(reasoningScore.getTotal()).isEqualTo(1);

        // The result page needs the full option list (not just the
        // selected/correct text) to re-render the question as a real
        // multiple-choice review, with each option's correctness revealed --
        // safe here since the attempt is already graded.
        com.togsyn.tech.dto.AnswerReviewDTO arithmeticReview = result.getAnswers().stream()
                .filter(a -> a.getQuestionId().equals(100L)).findFirst().orElseThrow();
        assertThat(arithmeticReview.getOptions()).hasSize(2);
        assertThat(arithmeticReview.getOptions())
                .filteredOn(o -> o.getId().equals(10L)).singleElement()
                .satisfies(o -> assertThat(o.isCorrect()).isTrue());
        assertThat(arithmeticReview.getOptions())
                .filteredOn(o -> o.getId().equals(11L)).singleElement()
                .satisfies(o -> assertThat(o.isCorrect()).isFalse());
    }

    @Test
    void submitAttempt_marksStatusExpiredWhenSubmittedPastDeadline_butStillGrades() {
        Attempt attempt = new Attempt();
        attempt.setId(500L);
        attempt.setQuiz(quiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(LocalDateTime.now().minusHours(4)); // past the 3h limit
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());

        when(attemptRepository.findById(500L)).thenReturn(Optional.of(attempt));
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L))
                .thenReturn(List.of(arithmeticQuestion));
        when(attemptAnswerRepository.findByAttempt_Id(500L)).thenReturn(List.of());
        when(attemptRepository.save(any(Attempt.class))).thenAnswer(inv -> inv.getArgument(0));

        AttemptResultDTO result = quizService.submitAttempt(500L, "keycloak-user-1");

        // No negative marking -- an attempt that ran out of time with zero
        // answers still scores 0, not a penalty below 0.
        assertThat(result.getTotalScore()).isEqualTo(0);
        assertThat(attempt.getStatus()).isEqualTo(QuizAttemptStatus.EXPIRED.name());
    }

    @Test
    void pauseAttempt_setsPausedAt_andReturnsPausedTrue() {
        Attempt attempt = new Attempt();
        attempt.setId(500L);
        attempt.setQuiz(quiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(LocalDateTime.now().minusMinutes(1));
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());

        when(attemptRepository.findById(500L)).thenReturn(Optional.of(attempt));
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L)).thenReturn(List.of(arithmeticQuestion));
        when(attemptAnswerRepository.findByAttempt_Id(500L)).thenReturn(List.of());
        when(attemptRepository.save(any(Attempt.class))).thenAnswer(inv -> inv.getArgument(0));

        AttemptStartResponseDTO response = quizService.pauseAttempt(500L, "keycloak-user-1");

        assertThat(attempt.getPausedAt()).isNotNull();
        assertThat(response.isPaused()).isTrue();
        verify(attemptRepository).save(attempt);
    }

    @Test
    void pauseAttempt_calledTwice_doesNotResetThePauseClock() {
        // A duplicate/retried pause click shouldn't push pausedAt forward --
        // that would silently erase however long they'd already been paused.
        LocalDateTime firstPauseTime = LocalDateTime.now().minusSeconds(20);
        Attempt attempt = new Attempt();
        attempt.setId(500L);
        attempt.setQuiz(quiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(LocalDateTime.now().minusMinutes(1));
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());
        attempt.setPausedAt(firstPauseTime);

        when(attemptRepository.findById(500L)).thenReturn(Optional.of(attempt));
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L)).thenReturn(List.of(arithmeticQuestion));
        when(attemptAnswerRepository.findByAttempt_Id(500L)).thenReturn(List.of());

        quizService.pauseAttempt(500L, "keycloak-user-1");

        assertThat(attempt.getPausedAt()).isEqualTo(firstPauseTime);
        verify(attemptRepository, never()).save(any());
    }

    @Test
    void resumeAttempt_foldsElapsedPauseTimeIntoTotal_andClearsPausedAt() {
        Attempt attempt = new Attempt();
        attempt.setId(500L);
        attempt.setQuiz(quiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(LocalDateTime.now().minusMinutes(5));
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());
        attempt.setPausedAt(LocalDateTime.now().minusSeconds(30));
        attempt.setTotalPausedSeconds(10); // from some earlier pause/resume cycle

        when(attemptRepository.findById(500L)).thenReturn(Optional.of(attempt));
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L)).thenReturn(List.of(arithmeticQuestion));
        when(attemptAnswerRepository.findByAttempt_Id(500L)).thenReturn(List.of());
        when(attemptRepository.save(any(Attempt.class))).thenAnswer(inv -> inv.getArgument(0));

        AttemptStartResponseDTO response = quizService.resumeAttempt(500L, "keycloak-user-1");

        assertThat(attempt.getPausedAt()).isNull();
        // 10 prior + ~30 from this pause -- allow slack for real test execution time.
        assertThat(attempt.getTotalPausedSeconds()).isBetween(39, 42);
        assertThat(response.isPaused()).isFalse();
    }

    @Test
    void getAttemptState_whilePaused_neverExpiresEvenPastTheRawDuration() {
        // Without the pause adjustment, startedAt + durationSeconds would
        // already be 100s in the past -- proving the countdown is genuinely
        // frozen (not just visually), not merely delayed in the UI.
        Quiz shortQuiz = new Quiz();
        shortQuiz.setId(1L);
        shortQuiz.setDurationSeconds(100);
        shortQuiz.setGenerationStatus(QuizGenerationStatus.READY.name());

        Attempt attempt = new Attempt();
        attempt.setId(500L);
        attempt.setQuiz(shortQuiz);
        attempt.setUserDetails(userDetails);
        attempt.setStartedAt(LocalDateTime.now().minusSeconds(200));
        attempt.setStatus(QuizAttemptStatus.IN_PROGRESS.name());
        attempt.setPausedAt(LocalDateTime.now().minusSeconds(150)); // paused before the raw deadline hit
        attempt.setTotalPausedSeconds(0);

        when(attemptRepository.findById(500L)).thenReturn(Optional.of(attempt));
        when(questionRepository.findByQuiz_IdOrderByOrderIndexAsc(1L)).thenReturn(List.of());
        when(attemptAnswerRepository.findByAttempt_Id(500L)).thenReturn(List.of());

        AttemptStartResponseDTO response = quizService.getAttemptState(500L, "keycloak-user-1");

        assertThat(response.isPaused()).isTrue();
        verify(attemptRepository, never()).save(any()); // not finalized/expired
        assertThat(attempt.getStatus()).isEqualTo(QuizAttemptStatus.IN_PROGRESS.name());
    }

}
