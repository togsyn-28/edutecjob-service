package com.togsyn.tech.service;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.io.TempDir;import java.nio.file.Path;import java.util.*;
import com.togsyn.tech.dto.*;import com.togsyn.tech.exception.*;
import static org.assertj.core.api.Assertions.*;import static org.mockito.Mockito.*;import static org.mockito.ArgumentMatchers.*;
class GdAttemptShuffleTest {
 @TempDir Path root;GdStudentEngineTest h;
 @BeforeEach void setup()throws Exception{h=new GdStudentEngineTest();h.root=root;h.setup();new GdPracticeFixture(root).pin(h.source);when(h.users.isAspirantRole(anyLong())).thenReturn(true);}
 List<List<Long>> order(AttemptStartResponseDTO a){return a.getQuestions().stream().map(q->q.getOptions().stream().map(o->o.getId()).toList()).toList();}
 @Test void allFormsBothLanguagesRetainOrdersAnswersAndKeysThroughRefreshResumeTranslationAndHistory()throws Exception{
  for(int form=1;form<=20;form++)for(String lang:List.of("ENGLISH","TELUGU")){
   h.quizRows.clear();h.questionRows.clear();h.attemptRows.clear();h.answerRows.clear();
   var q=h.create(form,lang);var a=h.engine.startAttempt(q.getId(),"student");var ids=order(a);
   assertThat(a.getExamId()).isEqualTo("AGNIVEER_GD");assertThat(a.getLanguage()).isEqualTo(lang);
   for(int i=0;i<50;i++)assertThat(ids.get(i)).containsExactlyInAnyOrderElementsOf(h.questionRows.get(q.getId()).get(i).getOptions().stream().map(o->o.getId()).toList());
   h.answer(a.getAttemptId(),h.questionRows.get(q.getId()).getFirst(),0);
   assertThat(order(h.engine.startAttempt(q.getId(),"student"))).isEqualTo(ids);
   h.engine.pauseAttempt(a.getAttemptId(),"student");h.engine.resumeAttempt(a.getAttemptId(),"student");
   String other=lang.equals("ENGLISH")?"TELUGU":"ENGLISH";
   var translated=h.engine.getAttemptState(a.getAttemptId(),"student",other);
   assertThat(translated.getLanguage()).isEqualTo(other);assertThat(order(translated)).isEqualTo(ids);
   assertThat(translated.getQuestions().getFirst().getSelectedOptionId()).isEqualTo(h.questionRows.get(q.getId()).getFirst().getOptions().getFirst().getId());
   assertThat(order(h.engine.getAttemptState(a.getAttemptId(),"student"))).isEqualTo(ids);
   assertThat(order(h.engine.getAttemptState(a.getAttemptId(),"student",lang))).isEqualTo(ids);
   String raw=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules().writeValueAsString(translated);
   assertThat(raw).doesNotContain("correctOptionId","isCorrect","explanation","gdOptionOrderSnapshot","gdSourceBinding");
   h.engine.getAttemptState(a.getAttemptId(),"student",other);
   var expected=h.source.inLanguage(q.getGdSourceBinding(),other);
   var result=h.engine.submitAttempt(a.getAttemptId(),"student");
   for(int i=0;i<50;i++){
    var review=result.getAnswers().get(i);var item=expected.items().get(i);
    assertThat(review.getOptions().stream().map(o->o.getId()).toList()).isEqualTo(ids.get(i));
    assertThat(review.getPrompt()).isEqualTo(item.prompt());assertThat(review.getExplanation()).isEqualTo(item.explanation());
    assertThat(review.getCorrectOptionText()).isEqualTo(item.options().stream().filter(o->o.id().equals(item.correctOptionId())).findFirst().orElseThrow().text());
   }
   assertThat(result.getAnswers().getFirst().getSelectedOptionId()).isEqualTo(result.getAnswers().getFirst().getCorrectOptionId());
   assertThat(result.getAnswers().getFirst().getSelectedOptionText()).isEqualTo(result.getAnswers().getFirst().getCorrectOptionText());
   assertThat(result.getTotalScore()).isEqualTo(1);assertThat(result.getPercentage()).isEqualTo(2);
   assertThat(h.engine.getAttemptResult(a.getAttemptId(),"student")).isEqualTo(result);
  }
 }
 @Test void independentAttemptsOfSameQuestionsHaveDifferentOrderAndNeverMutateCanonicalOptions(){
  var q=h.create(1,"ENGLISH");var canonical=h.questionRows.get(q.getId()).stream().map(x->x.getOptions().stream().map(o->o.getId()).toList()).toList();
  var a=h.engine.startAttempt(q.getId(),"student");h.engine.submitAttempt(a.getAttemptId(),"student");h.attemptRows.clear();h.answerRows.clear();
  var b=h.engine.startAttempt(q.getId(),"student");assertThat(order(b)).isNotEqualTo(order(a));
  assertThat(h.questionRows.get(q.getId()).stream().map(x->x.getOptions().stream().map(o->o.getId()).toList()).toList()).isEqualTo(canonical);
 }
 @Test void legacyAttemptReceivesCanonicalOrderOnceWithoutReshuffling(){var q=h.create(1,"ENGLISH");var a=h.engine.startAttempt(q.getId(),"student");h.attemptRows.get(a.getAttemptId()).setGdOptionOrderSnapshot(null);var legacy=h.engine.getAttemptState(a.getAttemptId(),"student");assertThat(order(legacy)).isEqualTo(h.questionRows.get(q.getId()).stream().map(x->x.getOptions().stream().map(o->o.getId()).toList()).toList());assertThat(order(h.engine.getAttemptState(a.getAttemptId(),"student"))).isEqualTo(order(legacy));}
 @Test void invalidOrdersAndCrossUserLanguageUpdatesFailClosed(){var q=h.create(1,"ENGLISH");var a=h.engine.startAttempt(q.getId(),"student");var stored=h.attemptRows.get(a.getAttemptId());String snapshot=stored.getGdOptionOrderSnapshot();assertThatThrownBy(()->h.engine.getAttemptState(a.getAttemptId(),"intruder","TELUGU")).isInstanceOf(UnauthorizedAccessException.class);assertThat(stored.getGdOptionOrderSnapshot()).isEqualTo(snapshot);stored.setGdOptionOrderSnapshot(snapshot.replace("GD_ATTEMPT_OPTIONS_V1","OTHER"));assertThatThrownBy(()->h.engine.getAttemptState(a.getAttemptId(),"student")).isInstanceOf(AttemptExpiredException.class);}
}
