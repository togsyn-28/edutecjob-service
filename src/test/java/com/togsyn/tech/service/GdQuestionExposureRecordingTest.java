package com.togsyn.tech.service;

import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

/** Verifies QuizService.startAttempt()'s exposure-recording side effect
 * (recordGdQuestionExposures) in isolation -- reuses GdStudentEngineTest's
 * real-engine/real-source, in-memory-repo harness pattern and additionally
 * wires a mocked QuestionExposureRepository via field injection, matching
 * how it's actually wired in production (@Autowired(required=false)). */
class GdQuestionExposureRecordingTest {
    @TempDir Path root;GdQuestionBankService source;QuizService engine;
    QuizRepository quizzes;QuestionRepository questions;AttemptRepository attempts;AttemptAnswerRepository answers;UserDetailsRepository users;
    QuestionExposureRepository exposures;
    Map<Long,Quiz> quizRows;Map<Long,List<Question>> questionRows;Map<Long,Attempt> attemptRows;
    UserDetails student;AtomicLong next;
    @BeforeEach void setup() throws Exception {
        source=new GdQuestionBankService();new GdTestFixture(root).pin(source);
        quizzes=mock(QuizRepository.class);questions=mock(QuestionRepository.class);attempts=mock(AttemptRepository.class);answers=mock(AttemptAnswerRepository.class);users=mock(UserDetailsRepository.class);
        exposures=mock(QuestionExposureRepository.class);
        engine=new QuizService(quizzes,questions,attempts,answers,users,mock(CertificateService.class));
        ReflectionTestUtils.setField(engine,"gdQuestionBankService",source);
        ReflectionTestUtils.setField(engine,"questionExposureRepository",exposures);
        student=new UserDetails();student.setId(1L);student.setUserId("student");
        quizRows=new HashMap<>();questionRows=new HashMap<>();attemptRows=new HashMap<>();next=new AtomicLong(100);
        when(users.findByUserId("student")).thenReturn(student);
        when(quizzes.findById(anyLong())).thenAnswer(i->Optional.ofNullable(quizRows.get(i.getArgument(0))));
        when(questions.findByQuiz_IdOrderByOrderIndexAsc(anyLong())).thenAnswer(i->questionRows.getOrDefault(i.getArgument(0),List.of()));
        when(attempts.save(any())).thenAnswer(i->{Attempt a=i.getArgument(0);if(a.getId()==null)a.setId(next.incrementAndGet());attemptRows.put(a.getId(),a);return a;});
        when(attempts.findLockedById(anyLong())).thenAnswer(i->Optional.ofNullable(attemptRows.get(i.getArgument(0))));
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(anyLong(),anyLong(),anyString())).thenAnswer(i->attemptRows.values().stream().filter(a->a.getQuiz().getId().equals(i.getArgument(0))&&a.getStatus().equals(i.getArgument(2))).findFirst());
        when(attempts.existsByQuiz_IdAndUserDetails_Id(anyLong(),anyLong())).thenAnswer(i->attemptRows.values().stream().anyMatch(a->a.getQuiz().getId().equals(i.getArgument(0))));
    }
    Quiz create(int ordinal,String tier,boolean withSourceIds) {
        var selected=source.prepare(String.format("M3B-AGNIVEER_GD-%02d-R2",ordinal),"ENGLISH");
        Quiz quiz=new Quiz();quiz.setId((long)ordinal);quiz.setTitle("Synthetic GD "+ordinal);quiz.setDurationSeconds(3600);quiz.setSubCategory("AGNIVEER_GD");quiz.setCategory("COMPETITIVE_EXAM");quiz.setOwnerUserDetails(student);quiz.setGenerationStatus("READY");quiz.setGdSourceBinding(selected.binding());quiz.setGenerationTier(tier);
        List<Question> qs=new ArrayList<>();int order=0;
        for(var item:selected.items()) {
            Question q=new Question();q.setId(ordinal*1000L+order);q.setQuiz(quiz);q.setOrderIndex(++order);q.setSection(item.section());q.setPrompt(item.prompt());q.setExplanation(item.explanation());q.setPoints(item.points());q.setNegativeMarkingFraction(item.negativeFraction());
            if(withSourceIds)q.setSourceQuestionId(item.sourceId());
            List<QuestionOption> opts=new ArrayList<>();int o=0;
            for(var option:item.options()){QuestionOption op=new QuestionOption();op.setId(q.getId()*10+o++);op.setQuestion(q);op.setText(option.text());op.setCorrect(option.id().equals(item.correctOptionId()));opts.add(op);}
            q.setOptions(opts);qs.add(q);
        }
        quizRows.put(quiz.getId(),quiz);questionRows.put(quiz.getId(),qs);return quiz;
    }
    @Test void startingAnAttemptRecordsOneExposureRowPerQuestionWithCorrectFields() {
        var quiz=create(1,"BASIC",true);
        var start=engine.startAttempt(quiz.getId(),"student");
        var captor=org.mockito.ArgumentCaptor.forClass(QuestionExposure.class);
        verify(exposures,times(50)).save(captor.capture());
        var realSourceIds=questionRows.get(quiz.getId()).stream().map(Question::getSourceQuestionId).toList();
        var recordedQuestionIds=captor.getAllValues().stream().map(QuestionExposure::getQuestionId).toList();
        assertThat(recordedQuestionIds).containsExactlyElementsOf(realSourceIds);
        var e=captor.getAllValues().get(0);
        assertThat(e.getUserDetailsId()).isEqualTo(student.getId());
        assertThat(e.getExamCategory()).isEqualTo("AGNIVEER_GD");
        assertThat(e.getTier()).isEqualTo("BASIC");
        assertThat(e.getQuizId()).isEqualTo(quiz.getId());
        assertThat(e.getAttemptId()).isEqualTo(start.getAttemptId());
        assertThat(e.getApprovedBankVersionId()).isEqualTo(source.activeVersionId());
        assertThat(e.getExposedAt()).isNotNull();
    }
    @Test void questionsWithoutARealSourceQuestionIdAreSkippedNotRecordedAsBlank() {
        var quiz=create(1,"BASIC",false);
        engine.startAttempt(quiz.getId(),"student");
        verifyNoInteractions(exposures);
    }
    @Test void resumingAnInProgressAttemptNeverCreatesAdditionalExposureRows() {
        var quiz=create(1,"BASIC",true);
        var start=engine.startAttempt(quiz.getId(),"student");
        verify(exposures,times(50)).save(any());
        var again=engine.startAttempt(quiz.getId(),"student");
        assertThat(again.getAttemptId()).isEqualTo(start.getAttemptId());
        verify(exposures,times(50)).save(any());
    }
    @Test void anUnwiredExposureRepositoryNeverBlocksOrChangesAttemptStart() {
        ReflectionTestUtils.setField(engine,"questionExposureRepository",null);
        var quiz=create(1,"BASIC",true);
        var start=engine.startAttempt(quiz.getId(),"student");
        assertThat(start.getQuestions()).hasSize(50);
    }
    @Test void eachStudentsAttemptRecordsExposureUnderTheirOwnUserDetailsIdOnly() {
        var other=new UserDetails();other.setId(2L);other.setUserId("other");
        when(users.findByUserId("other")).thenReturn(other);
        var quizForStudent=create(1,"BASIC",true);
        var quizForOther=create(2,"BASIC",true);quizForOther.setOwnerUserDetails(other);
        engine.startAttempt(quizForStudent.getId(),"student");
        engine.startAttempt(quizForOther.getId(),"other");
        var captor=org.mockito.ArgumentCaptor.forClass(QuestionExposure.class);
        verify(exposures,times(100)).save(captor.capture());
        var byQuiz=captor.getAllValues().stream().collect(java.util.stream.Collectors.groupingBy(QuestionExposure::getQuizId));
        assertThat(byQuiz.get(quizForStudent.getId())).allMatch(e->e.getUserDetailsId().equals(student.getId()));
        assertThat(byQuiz.get(quizForOther.getId())).allMatch(e->e.getUserDetailsId().equals(other.getId()));
    }
}
