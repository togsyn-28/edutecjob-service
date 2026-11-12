package com.togsyn.tech.service;
import com.togsyn.tech.dto.SubmitAnswerRequestDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.exception.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
// Proposed finalization policy tests; isolated staging only.
class Sec03MockFinalizationTest {
 final QuizRepository quizzes=mock(QuizRepository.class);final QuestionRepository questions=mock(QuestionRepository.class);final AttemptRepository attempts=mock(AttemptRepository.class);final AttemptAnswerRepository answers=mock(AttemptAnswerRepository.class);final UserDetailsRepository users=mock(UserDetailsRepository.class);
 final QuizService service=new QuizService(quizzes,questions,attempts,answers,users,mock(CertificateService.class));
 Attempt attempt(String status){var u=new UserDetails();u.setUserId("owner");u.setId(1L);var q=new Quiz();q.setId(1L);q.setDurationSeconds(3600);var a=new Attempt();a.setId(4L);a.setUserDetails(u);a.setQuiz(q);a.setStartedAt(LocalDateTime.now());a.setStatus(status);when(attempts.findLockedById(4L)).thenReturn(Optional.of(a));return a;}
 Question question(Quiz quiz){var q=new Question();q.setId(10L);q.setQuiz(quiz);q.setPrompt("Test question");q.setSection("ARITHMETIC");q.setExplanation("Review-only explanation");var o=new QuestionOption();o.setId(100L);o.setText("Correct option");o.setCorrect(true);q.setOptions(List.of(o));return q;}
 SubmitAnswerRequestDTO response(){var r=new SubmitAnswerRequestDTO();r.setQuestionId(10L);r.setSelectedOptionId(100L);return r;}
 @Test void inProgressResultCannotDiscloseAnswers(){attempt("IN_PROGRESS");assertThatThrownBy(()->service.getAttemptResult(4L,"owner")).isInstanceOf(AttemptExpiredException.class);verifyNoInteractions(answers);}
 @Test void otherOwnerCannotReadOrSave(){attempt("IN_PROGRESS");assertThatThrownBy(()->service.getAttemptResult(4L,"intruder")).isInstanceOf(UnauthorizedAccessException.class);assertThatThrownBy(()->service.submitAnswer(4L,"intruder",response())).isInstanceOf(UnauthorizedAccessException.class);verifyNoInteractions(answers);}
 @Test void explicitSubmittedReviewIncludesSkippedQuestionSolution(){var a=attempt("SUBMITTED");var q=question(a.getQuiz());when(questions.findByQuiz_IdOrderByOrderIndexAsc(1L)).thenReturn(List.of(q));when(answers.findByAttempt_Id(4L)).thenReturn(List.of());var r=service.getAttemptResult(4L,"owner");assertThat(r.getTotalScore()).isZero();assertThat(r.getAnswers().get(0).getCorrectOptionText()).isEqualTo("Correct option");assertThat(r.getAnswers().get(0).getExplanation()).isEqualTo("Review-only explanation");}
 @Test void finalizedAnswerMutationIsRejected(){var a=attempt("SUBMITTED");var q=question(a.getQuiz());when(questions.findById(10L)).thenReturn(Optional.of(q));assertThatThrownBy(()->service.submitAnswer(4L,"owner",response())).isInstanceOf(AttemptExpiredException.class);verifyNoInteractions(answers);}
 @Test void foreignQuizQuestionCannotBeSaved(){var a=attempt("IN_PROGRESS");var foreign=new Quiz();foreign.setId(99L);var q=question(foreign);when(questions.findById(10L)).thenReturn(Optional.of(q));assertThatThrownBy(()->service.submitAnswer(4L,"owner",response())).isInstanceOf(QuizNotFoundException.class);verifyNoInteractions(answers);}

 @Test void repeatedFinalSubmitReturnsReviewWithoutRegrading(){var a=attempt("SUBMITTED");var q=question(a.getQuiz());when(questions.findByQuiz_IdOrderByOrderIndexAsc(1L)).thenReturn(List.of(q));when(answers.findByAttempt_Id(4L)).thenReturn(List.of());service.submitAttempt(4L,"owner");verify(attempts,never()).save(any());verify(answers,never()).save(any());}
 @Test void unknownStateCannotReviewOrSubmit(){attempt("UNKNOWN");assertThatThrownBy(()->service.getAttemptResult(4L,"owner")).isInstanceOf(AttemptExpiredException.class);assertThatThrownBy(()->service.submitAttempt(4L,"owner")).isInstanceOf(AttemptExpiredException.class);verify(attempts,never()).save(any());}
 @Test void clearedOptionIsUnansweredNotNegativelyMarked(){var a=attempt("IN_PROGRESS");var q=question(a.getQuiz());q.setPoints(3);q.setNegativeMarkingFraction(1d/3);var cleared=new AttemptAnswer();cleared.setQuestion(q);cleared.setSelectedOption(null);when(questions.findByQuiz_IdOrderByOrderIndexAsc(1L)).thenReturn(List.of(q));when(answers.findByAttempt_Id(4L)).thenReturn(List.of(cleared));assertThat(service.submitAttempt(4L,"owner").getTotalScore()).isZero();}
}
