package com.togsyn.tech.service;

import com.togsyn.tech.entity.*;
import com.togsyn.tech.repo.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

/** Verifies startAttempt()'s lost-creation-race recovery (Phase 4 completion,
 * Priority A) -- the scenario the 20261115 migration's partial unique index on
 * attempts(quiz_id, user_details_id) WHERE status='IN_PROGRESS' exists to
 * close: two concurrent "Start Test" calls both pass the plain-read
 * findResumableAttempt() check (nothing exists yet to lock) and both attempt
 * to insert. Real Postgres would let exactly one INSERT succeed and fail the
 * other with a unique-violation; this test simulates that outcome directly
 * via the mocked AttemptRepository, since a mocked in-memory repo cannot
 * reproduce real transaction-abort semantics -- the actual cross-thread
 * guarantee can only be proven against a real Postgres instance. What IS
 * provable here, and is this test's job: given that failure signal, does
 * startAttempt() recover to the winner's attempt instead of surfacing a raw
 * conflict, and does it still propagate a genuine, unrelated failure. */
class QuizServiceConcurrencyTest {
    @TempDir Path root;GdQuestionBankService source;QuizService engine;
    QuizRepository quizzes;QuestionRepository questions;AttemptRepository attempts;AttemptAnswerRepository answers;UserDetailsRepository users;
    Map<Long,Quiz> quizRows;Map<Long,List<Question>> questionRows;Map<Long,Attempt> attemptRows;
    UserDetails student;AtomicLong next;
    @BeforeEach void setup() throws Exception {
        source=new GdQuestionBankService();new GdTestFixture(root).pin(source);
        quizzes=mock(QuizRepository.class);questions=mock(QuestionRepository.class);attempts=mock(AttemptRepository.class);answers=mock(AttemptAnswerRepository.class);users=mock(UserDetailsRepository.class);
        engine=new QuizService(quizzes,questions,attempts,answers,users,mock(CertificateService.class));
        ReflectionTestUtils.setField(engine,"gdQuestionBankService",source);
        // Deliberately NOT setting "self" -- startAttempt() falls back to
        // `this` when it's null (see that method's own comment), which is
        // exactly what every pre-existing test already relies on and is
        // what's being exercised here too.
        student=new UserDetails();student.setId(1L);student.setUserId("student");
        quizRows=new HashMap<>();questionRows=new HashMap<>();attemptRows=new HashMap<>();next=new AtomicLong(100);
        when(users.findByUserId("student")).thenReturn(student);
        when(quizzes.findById(anyLong())).thenAnswer(i->Optional.ofNullable(quizRows.get(i.getArgument(0))));
        when(questions.findByQuiz_IdOrderByOrderIndexAsc(anyLong())).thenAnswer(i->questionRows.getOrDefault(i.getArgument(0),List.of()));
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(anyLong(),anyLong(),anyString())).thenAnswer(i->attemptRows.values().stream().filter(a->a.getQuiz().getId().equals(i.getArgument(0))&&a.getStatus().equals(i.getArgument(2))).findFirst());
        when(attempts.existsByQuiz_IdAndUserDetails_Id(anyLong(),anyLong())).thenAnswer(i->attemptRows.values().stream().anyMatch(a->a.getQuiz().getId().equals(i.getArgument(0))));
    }
    Quiz create(int ordinal) {
        var selected=source.prepare(String.format("M3B-AGNIVEER_GD-%02d-R2",ordinal),"ENGLISH");
        Quiz quiz=new Quiz();quiz.setId((long)ordinal);quiz.setTitle("Synthetic GD "+ordinal);quiz.setDurationSeconds(3600);quiz.setSubCategory("AGNIVEER_GD");quiz.setCategory("COMPETITIVE_EXAM");quiz.setOwnerUserDetails(student);quiz.setGenerationStatus("READY");quiz.setGdSourceBinding(selected.binding());
        List<Question> qs=new ArrayList<>();int order=0;
        for(var item:selected.items()) {
            Question q=new Question();q.setId(ordinal*1000L+order);q.setQuiz(quiz);q.setOrderIndex(++order);q.setSection(item.section());q.setPrompt(item.prompt());q.setExplanation(item.explanation());q.setPoints(item.points());q.setNegativeMarkingFraction(item.negativeFraction());q.setSourceQuestionId(item.sourceId());
            List<QuestionOption> opts=new ArrayList<>();int o=0;
            for(var option:item.options()){QuestionOption op=new QuestionOption();op.setId(q.getId()*10+o++);op.setQuestion(q);op.setText(option.text());op.setCorrect(option.id().equals(item.correctOptionId()));opts.add(op);}
            q.setOptions(opts);qs.add(q);
        }
        quizRows.put(quiz.getId(),quiz);questionRows.put(quiz.getId(),qs);return quiz;
    }
    @Test void losingTheCreationRaceResumesTheWinnersAttemptInsteadOfSurfacingTheConflict() {
        var quiz=create(1);
        // The "winner" of the race: an Attempt that already exists by the
        // time this caller's own insert fails -- exactly what a real unique-
        // violation means (someone else's row is already committed).
        Attempt winner=new Attempt();winner.setId(777L);winner.setQuiz(quiz);winner.setUserDetails(student);
        winner.setStartedAt(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));winner.setStatus("IN_PROGRESS");
        // A real winner's row would have gone through initializeGdOptions()
        // itself (that's what the losing side's own save() would have done
        // too, had it won) -- invoke the same real production logic here
        // rather than fabricate the snapshot JSON by hand.
        ReflectionTestUtils.invokeMethod(engine,"initializeGdOptions",winner,questionRows.get(quiz.getId()),true);
        when(attempts.save(any())).thenThrow(new DataIntegrityViolationException("uq_attempts_quiz_user_inprogress"));
        // findResumableAttempt() is called twice in this flow: once (returns
        // empty) inside startAttemptInTransaction() before the losing
        // save(), and once more inside resumeAfterLostCreationRace() after
        // catching the violation -- simulate the winner's row appearing in
        // between those two reads, exactly as a real concurrent commit would.
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(quiz.getId(),student.getId(),"IN_PROGRESS"))
            .thenReturn(Optional.empty())
            .thenReturn(Optional.of(winner));

        var result=engine.startAttempt(quiz.getId(),"student");

        assertThat(result.getAttemptId()).isEqualTo(777L);
    }
    @Test void aGenuineSaveFailureWithNoWinnerToResumeStillPropagates() {
        var quiz=create(1);
        when(attempts.save(any())).thenThrow(new DataIntegrityViolationException("some unrelated constraint"));
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(anyLong(),anyLong(),anyString()))
            .thenReturn(Optional.empty());

        assertThatThrownBy(()->engine.startAttempt(quiz.getId(),"student"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
    @Test void exposureIsNeverRecordedWhenAttemptCreationFailsOutright() {
        var quiz=create(1);
        var exposures=mock(QuestionExposureRepository.class);
        ReflectionTestUtils.setField(engine,"questionExposureRepository",exposures);
        when(attempts.save(any())).thenThrow(new DataIntegrityViolationException("some unrelated constraint"));
        when(attempts.findFirstByQuiz_IdAndUserDetails_IdAndStatusOrderByStartedAtDesc(anyLong(),anyLong(),anyString()))
            .thenReturn(Optional.empty());

        assertThatThrownBy(()->engine.startAttempt(quiz.getId(),"student")).isInstanceOf(DataIntegrityViolationException.class);
        verifyNoInteractions(exposures);
    }
    @Test void successfulFirstTimeStartIsUnaffectedByTheRaceRecoveryWiring() {
        var quiz=create(1);
        when(attempts.save(any())).thenAnswer(i->{Attempt a=i.getArgument(0);if(a.getId()==null)a.setId(next.incrementAndGet());attemptRows.put(a.getId(),a);return a;});
        when(attempts.findLockedById(anyLong())).thenAnswer(i->Optional.ofNullable(attemptRows.get(i.getArgument(0))));

        var result=engine.startAttempt(quiz.getId(),"student");

        assertThat(result.getQuestions()).hasSize(50);
    }
}
