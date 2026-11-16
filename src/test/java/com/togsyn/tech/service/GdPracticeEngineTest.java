package com.togsyn.tech.service;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.io.TempDir;import org.springframework.test.util.ReflectionTestUtils;import java.nio.file.Path;import java.time.*;import java.util.*;import com.togsyn.tech.exception.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;import static org.mockito.ArgumentMatchers.*;
class GdPracticeEngineTest {
 @TempDir Path root;GdStudentEngineTest h;
 // GD practice attempts require the aspirant role (QuizService.requireAspirantForGdPractice);
 // this fixture's synthetic "student" represents an aspirant taking a practice exam.
 @BeforeEach void setup()throws Exception{h=new GdStudentEngineTest();h.root=root;h.setup();new GdPracticeFixture(root).pin(h.source);when(h.users.isAspirantRole(anyLong())).thenReturn(true);}
 void reset(){h.quizRows.clear();h.questionRows.clear();h.attemptRows.clear();h.answerRows.clear();}
 @Test void allTwentyBothLanguagesScoreOneZeroZeroWithPrivateKeysAndVersionedHistory()throws Exception{
  for(int ordinal=1;ordinal<=20;ordinal++)for(String lang:List.of("ENGLISH","TELUGU")){
   reset();var quiz=h.create(ordinal,lang);var start=h.engine.startAttempt(quiz.getId(),"student");
   assertThat(start.getScoringMode()).isEqualTo("PRACTICE_ONLY");assertThat(start.getScoringDisclaimer()).isEqualTo(GdQuestionBankService.PRACTICE_LABEL);
   var stored=h.attemptRows.get(start.getAttemptId());assertThat(stored.getScoringPolicyId()).isEqualTo(GdQuestionBankService.PRACTICE_ID);assertThat(stored.getScoringPolicyVersion()).isEqualTo("1");
   assertThat(Duration.between(start.getStartedAt(),start.getDeadline()).getSeconds()).isEqualTo(3600);
   var json=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules().writeValueAsString(start);assertThat(json).doesNotContain("correctOptionId","explanation","gdPracticePolicySnapshot");
   assertThatThrownBy(()->h.engine.getAttemptResult(start.getAttemptId(),"student")).isInstanceOf(AttemptExpiredException.class);
   var qs=h.questionRows.get(quiz.getId());h.answer(start.getAttemptId(),qs.get(0),0);h.answer(start.getAttemptId(),qs.get(1),1);
   var result=h.engine.submitAttempt(start.getAttemptId(),"student");assertThat(result.getTotalScore()).isEqualTo(1);assertThat(result.getMaximumScore()).isEqualTo(50);assertThat(result.getPercentage()).isEqualTo(2);assertThat(result.getCorrectCount()).isEqualTo(1);assertThat(result.getIncorrectCount()).isEqualTo(1);assertThat(result.getUnansweredCount()).isEqualTo(48);assertThat(result.getAnswers()).hasSize(50);
   assertThat(result.getSectionScores().stream().mapToInt(q->q.getCorrect()+q.getIncorrect()+q.getUnanswered()).sum()).isEqualTo(50);
   assertThat(h.engine.submitAttempt(start.getAttemptId(),"student")).isEqualTo(result);assertThat(h.engine.listQuizzes("student").getFirst().getScoringDisclaimer()).isEqualTo(GdQuestionBankService.PRACTICE_LABEL);
   assertThatThrownBy(()->h.engine.getAttemptResult(start.getAttemptId(),"intruder")).isInstanceOf(UnauthorizedAccessException.class);
   assertThatThrownBy(()->h.engine.startAttempt(quiz.getId(),"student")).isInstanceOf(QuizAlreadyAttemptedException.class);
  }
 }
 @Test void correctWrongUnansweredAndExpiredCasesAreExact(){
  for(int[] c:new int[][]{{50,0,0},{0,50,0},{0,0,0},{37,8,0},{33,10,1}}){reset();var q=h.create(1,"ENGLISH");var a=h.engine.startAttempt(q.getId(),"student");var qs=h.questionRows.get(q.getId());for(int i=0;i<c[0]+c[1];i++)h.answer(a.getAttemptId(),qs.get(i),i<c[0]?0:1);if(c[2]==1)h.attemptRows.get(a.getAttemptId()).setStartedAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(3601));var r=h.engine.submitAttempt(a.getAttemptId(),"student");assertThat(r.getTotalScore()).isEqualTo(c[0]);assertThat(r.getPercentage()).isEqualTo(c[0]*2.0);assertThat(r.getIncorrectCount()).isEqualTo(c[1]);assertThat(r.getUnansweredCount()).isEqualTo(50-c[0]-c[1]);if(c[2]==1)assertThat(h.attemptRows.get(a.getAttemptId()).getStatus()).isEqualTo("EXPIRED");}
 }
 @Test void historicalPracticeResultsNeverUseFutureOfficialPolicyOrChangedQuestions(){var q=h.create(1,"ENGLISH");var a=h.engine.startAttempt(q.getId(),"student");h.answer(a.getAttemptId(),h.questionRows.get(q.getId()).getFirst(),0);var original=h.engine.submitAttempt(a.getAttemptId(),"student");ReflectionTestUtils.setField(h.source,"practiceEnabled",false);ReflectionTestUtils.setField(h.source,"enabled",true);ReflectionTestUtils.setField(h.source,"policySha","9".repeat(64));ReflectionTestUtils.setField(h.source,"bankSha","8".repeat(64));h.questionRows.get(q.getId()).getFirst().setExplanation("CHANGED AFTER COMPLETION");assertThat(h.engine.getAttemptResult(a.getAttemptId(),"student")).isEqualTo(original);assertThat(h.engine.submitAttempt(a.getAttemptId(),"student")).isEqualTo(original);assertThat(h.engine.listQuizzes("student").getFirst().getScore()).isEqualTo(1);}
 @Test void separateRollbackFlagsBlockActiveUseAndOptionalHistoricalKeyDisclosure(){var q=h.create(1,"ENGLISH");var a=h.engine.startAttempt(q.getId(),"student");ReflectionTestUtils.setField(h.source,"practiceEnabled",false);assertThatThrownBy(()->h.engine.getAttemptState(a.getAttemptId(),"student")).isInstanceOf(AttemptExpiredException.class);ReflectionTestUtils.setField(h.source,"practiceEnabled",true);h.engine.submitAttempt(a.getAttemptId(),"student");ReflectionTestUtils.setField(h.source,"practiceHistoryEnabled",false);assertThatThrownBy(()->h.engine.getAttemptResult(a.getAttemptId(),"student")).isInstanceOf(AttemptExpiredException.class);assertThat(h.engine.listQuizzes("student")).hasSize(1);}
 @Test void nonAspirantNonAdminCannotStartOrResumeGdPracticeAttempt(){
  when(h.users.isAspirantRole(anyLong())).thenReturn(false);when(h.users.isAdmin(anyLong())).thenReturn(false);
  var quiz=h.create(1,"ENGLISH");
  assertThatThrownBy(()->h.engine.startAttempt(quiz.getId(),"student")).isInstanceOf(UnauthorizedAccessException.class);
 }
 @Test void adminCanStartGdPracticeAttemptEvenWithoutAspirantRole(){
  // Explicit founder instruction: admin accounts get GD practice access the same
  // as aspirants, e.g. so the owner's own account can smoke-test a newly
  // activated form without needing a separate aspirant-role identity.
  when(h.users.isAspirantRole(anyLong())).thenReturn(false);when(h.users.isAdmin(anyLong())).thenReturn(true);
  var quiz=h.create(1,"ENGLISH");
  assertThat(h.engine.startAttempt(quiz.getId(),"student").getQuestions()).hasSize(50);
 }
 @Test void activePolicySnapshotAcceptsReorderedJsonAcrossRestarts()throws Exception{
  var quiz=h.create(1,"ENGLISH");var a=h.engine.startAttempt(quiz.getId(),"student");var stored=h.attemptRows.get(a.getAttemptId());
  var mapper=new com.fasterxml.jackson.databind.ObjectMapper();var original=mapper.readTree(stored.getGdPracticePolicySnapshot());var reverse=mapper.createObjectNode();var keys=new ArrayList<String>();original.fieldNames().forEachRemaining(keys::add);keys.sort(Comparator.reverseOrder());for(String key:keys)reverse.set(key,original.get(key));stored.setGdPracticePolicySnapshot(mapper.writeValueAsString(reverse));
  assertThat(h.engine.getAttemptState(a.getAttemptId(),"student").getQuestions()).hasSize(50);assertThat(h.engine.submitAttempt(a.getAttemptId(),"student").getTotalScore()).isZero();
 }
}
