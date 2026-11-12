package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.*;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.exception.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

/** Real attempt/scoring service and real private-source validator; in-memory repos. */
class GdStudentEngineTest {
    @TempDir Path root;GdQuestionBankService source;QuizService engine;
    QuizRepository quizzes;QuestionRepository questions;AttemptRepository attempts;AttemptAnswerRepository answers;UserDetailsRepository users;
    Map<Long,Quiz> quizRows;Map<Long,List<Question>> questionRows;Map<Long,Attempt> attemptRows;Map<String,AttemptAnswer> answerRows;
    UserDetails student;AtomicLong next;
    @BeforeEach void setup() throws Exception {
        source=new GdQuestionBankService();new GdTestFixture(root).pin(source);
        quizzes=mock(QuizRepository.class);questions=mock(QuestionRepository.class);attempts=mock(AttemptRepository.class);answers=mock(AttemptAnswerRepository.class);users=mock(UserDetailsRepository.class);
        engine=new QuizService(quizzes,questions,attempts,answers,users,mock(CertificateService.class));ReflectionTestUtils.setField(engine,"gdQuestionBankService",source);
        student=new UserDetails();student.setId(1L);student.setUserId("student");
        quizRows=new HashMap<>();questionRows=new HashMap<>();attemptRows=new HashMap<>();answerRows=new HashMap<>();next=new AtomicLong(100);
        when(users.findByUserId("student")).thenReturn(student);
        when(quizzes.findById(anyLong())).thenAnswer(i->Optional.ofNullable(quizRows.get(i.getArgument(0))));
        when(questions.findByQuiz_IdOrderByOrderIndexAsc(anyLong())).thenAnswer(i->questionRows.getOrDefault(i.getArgument(0),List.of()));
        when(questions.findById(anyLong())).thenAnswer(i->questionRows.values().stream().flatMap(List::stream).filter(q->q.getId().equals(i.getArgument(0))).findFirst());
        when(attempts.save(any())).thenAnswer(i->{Attempt a=i.getArgument(0);if(a.getId()==null)a.setId(next.incrementAndGet());attemptRows.put(a.getId(),a);return a;});
        when(attempts.findLockedById(anyLong())).thenAnswer(i->Optional.ofNullable(attemptRows.get(i.getArgument(0))));
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(anyLong(),anyLong(),anyString())).thenAnswer(i->attemptRows.values().stream().filter(a->a.getQuiz().getId().equals(i.getArgument(0))&&a.getStatus().equals(i.getArgument(2))).findFirst());
        when(attempts.existsByQuiz_IdAndUserDetails_Id(anyLong(),anyLong())).thenAnswer(i->attemptRows.values().stream().anyMatch(a->a.getQuiz().getId().equals(i.getArgument(0))));
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdOrderByStartedAtDesc(anyLong(),anyLong())).thenAnswer(i->attemptRows.values().stream().filter(a->a.getQuiz().getId().equals(i.getArgument(0))).findFirst());
        when(answers.findByAttempt_Id(anyLong())).thenAnswer(i->answerRows.values().stream().filter(a->a.getAttempt().getId().equals(i.getArgument(0))).toList());
        when(answers.findByAttempt_IdAndQuestion_Id(anyLong(),anyLong())).thenAnswer(i->Optional.ofNullable(answerRows.get(i.getArgument(0)+":"+i.getArgument(1))));
        when(answers.save(any())).thenAnswer(i->{AttemptAnswer a=i.getArgument(0);answerRows.put(a.getAttempt().getId()+":"+a.getQuestion().getId(),a);return a;});
        when(quizzes.findByOwnerUserDetails_IdOrderByIdDesc(1L)).thenAnswer(i->new ArrayList<>(quizRows.values()));
        when(quizzes.findByOwnerUserDetailsIsNullAndGenerationStatus(anyString())).thenReturn(List.of());
    }
    Quiz create(int ordinal,String language) {
        var selected=source.prepare(String.format("M3B-AGNIVEER_GD-%02d-R2",ordinal),language);
        Quiz quiz=new Quiz();quiz.setId((long)ordinal);quiz.setTitle("Synthetic GD "+ordinal);quiz.setDurationSeconds(3600);quiz.setSubCategory("AGNIVEER_GD");quiz.setCategory("COMPETITIVE_EXAM");quiz.setOwnerUserDetails(student);quiz.setGenerationStatus("READY");quiz.setGdSourceBinding(selected.binding());
        List<Question> qs=new ArrayList<>();int order=0;
        for(var item:selected.items()) {
            Question q=new Question();q.setId(ordinal*1000L+order);q.setQuiz(quiz);q.setOrderIndex(++order);q.setSection(item.section());q.setPrompt(item.prompt());q.setExplanation(item.explanation());q.setPoints(item.points());q.setNegativeMarkingFraction(item.negativeFraction());
            List<QuestionOption> opts=new ArrayList<>();int o=0;
            for(var option:item.options()){QuestionOption op=new QuestionOption();op.setId(q.getId()*10+o++);op.setQuestion(q);op.setText(option.text());op.setCorrect(option.id().equals(item.correctOptionId()));opts.add(op);}
            q.setOptions(opts);qs.add(q);
        }
        quizRows.put(quiz.getId(),quiz);questionRows.put(quiz.getId(),qs);return quiz;
    }
    void answer(Long attemptId,Question q,int index) {var dto=new SubmitAnswerRequestDTO();dto.setQuestionId(q.getId());dto.setSelectedOptionId(q.getOptions().get(index).getId());engine.submitAnswer(attemptId,"student",dto);}
    @Test void allTwentyUseExistingStudentTimerSubmitResultsHistoryAndOwnerControls() throws Exception {
        for(int ordinal=1;ordinal<=20;ordinal++) {
            Quiz quiz=create(ordinal,ordinal%2==0?"TELUGU":"ENGLISH");
            var start=engine.startAttempt(quiz.getId(),"student");assertThat(start.getQuestions()).hasSize(50);
            assertThat(Duration.between(start.getStartedAt(),start.getDeadline()).getSeconds()).isEqualTo(3600);
            assertThat(engine.startAttempt(quiz.getId(),"student").getAttemptId()).isEqualTo(start.getAttemptId());
            String raw=new ObjectMapper().findAndRegisterModules().writeValueAsString(start);
            for(String forbidden:List.of("correctOptionId","isCorrect","explanation","gdSourceBinding"))assertThat(raw).doesNotContain(forbidden);
            assertThatThrownBy(()->engine.getAttemptResult(start.getAttemptId(),"student")).isInstanceOf(AttemptExpiredException.class);
            assertThatThrownBy(()->engine.getAttemptState(start.getAttemptId(),"another-student")).isInstanceOf(UnauthorizedAccessException.class);
            var qs=questionRows.get(quiz.getId());answer(start.getAttemptId(),qs.get(0),0);answer(start.getAttemptId(),qs.get(1),1);
            assertThat(engine.getAttemptState(start.getAttemptId(),"student").getQuestions().stream().filter(q->q.getSelectedOptionId()!=null).count()).isEqualTo(2);
            var result=engine.submitAttempt(start.getAttemptId(),"student");assertThat(result.getTotalScore()).isEqualTo(1);assertThat(result.getAnswers()).hasSize(50);
            assertThat(result.getAnswers()).allMatch(a->a.getExplanation()!=null&&!a.getExplanation().isBlank());
            assertThat(engine.submitAttempt(start.getAttemptId(),"student").getTotalScore()).isEqualTo(1);
            assertThat(engine.listQuizzes("student")).anyMatch(q->q.getId().equals(quiz.getId())&&q.getCompletedAttemptId().equals(start.getAttemptId())&&q.getScore()==1);
            assertThatThrownBy(()->engine.getAttemptResult(start.getAttemptId(),"another-student")).isInstanceOf(UnauthorizedAccessException.class);
        }
    }
    @Test void gdPauseResumeUsesUtcEvenInNonUtcJvm() {
        TimeZone previous=TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
            var quiz=create(1,"ENGLISH");var start=engine.startAttempt(quiz.getId(),"student");
            engine.pauseAttempt(start.getAttemptId(),"student");var stored=attemptRows.get(start.getAttemptId());
            assertThat(Math.abs(Duration.between(stored.getPausedAt(),LocalDateTime.now(ZoneOffset.UTC)).getSeconds())).isLessThan(3);
            stored.setPausedAt(stored.getPausedAt().minusSeconds(10));
            engine.resumeAttempt(start.getAttemptId(),"student");
            assertThat(stored.getTotalPausedSeconds()).isBetween(10,12);assertThat(stored.getPausedAt()).isNull();
        } finally {TimeZone.setDefault(previous);}
    }
    @Test void expirationIsServerEnforced() {var quiz=create(1,"ENGLISH");var state=engine.startAttempt(quiz.getId(),"student");var stored=attemptRows.get(state.getAttemptId());stored.setStartedAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(3601));assertThat(engine.submitAttempt(state.getAttemptId(),"student").getTotalScore()).isZero();assertThat(stored.getStatus()).isEqualTo("EXPIRED");}
    @Test void wrongOwnerAndForgedStoredAnswersCannotReachScoring() {var quiz=create(1,"ENGLISH");questionRows.get(quiz.getId()).getFirst().getOptions().getFirst().setCorrect(false);assertThatThrownBy(()->engine.startAttempt(quiz.getId(),"student")).isInstanceOf(AttemptExpiredException.class);verify(attempts,never()).save(any());}
    @Test void offSwitchBlocksExistingAttemptStateAndResults() {var quiz=create(1,"ENGLISH");var state=engine.startAttempt(quiz.getId(),"student");ReflectionTestUtils.setField(source,"enabled",false);assertThatThrownBy(()->engine.getAttemptState(state.getAttemptId(),"student")).isInstanceOf(AttemptExpiredException.class);assertThatThrownBy(()->engine.submitAttempt(state.getAttemptId(),"student")).isInstanceOf(AttemptExpiredException.class);}
}
