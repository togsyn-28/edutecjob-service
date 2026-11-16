package com.togsyn.tech.service;
import org.junit.jupiter.api.*;import org.junit.jupiter.api.io.TempDir;import org.springframework.test.util.ReflectionTestUtils;import java.nio.file.Path;import java.util.*;
import static org.assertj.core.api.Assertions.*;
class GdPracticePolicyTest {
 @TempDir Path root;GdQuestionBankService s;GdPracticeFixture f;
 @BeforeEach void setup()throws Exception{s=new GdQuestionBankService();f=new GdPracticeFixture(root);f.pin(s);}
 @Test void allTwentyBothLanguagesUseOnlyPracticeOneZeroZeroWithoutOfficialEvidence(){
  assertThat(s.catalog().officialScoredAvailable()).isFalse();assertThat(s.catalog().scoringMode()).isEqualTo("PRACTICE_ONLY");
  for(var form:s.catalog().forms())for(String lang:List.of("ENGLISH","TELUGU")){
   var selected=s.prepare(form.versionId(),lang);assertThat(selected.items()).hasSize(50).allMatch(q->q.points()==1&&q.negativeFraction()==0);
   assertThat(s.selectBound(selected.binding())).isEqualTo(selected);var snapshot=s.practiceSnapshot(selected.binding());s.requirePracticeSnapshot(snapshot);assertThat(snapshot).contains("PRACTICE_ONLY","Not Official Army CEE Scoring");
  }
 }
 @Test void actualHumanReviewCannotBeReplacedByPracticeSwitch()throws Exception{
  f.approval.put("teluguApproved",false);f.pin(s);assertThat(s.catalog().scoredAvailable()).isFalse();assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("actual educator/Telugu");
 }
 @Test void blankHumanIdentityOrMissingQuestionCoverageBlocks()throws Exception{
  f.approval.putNull("educatorReviewerName");f.pin(s);assertThat(s.catalog().scoredAvailable()).isFalse();f.approval.put("educatorReviewerName","SYNTHETIC");((com.fasterxml.jackson.databind.node.ArrayNode)f.approval.path("reviewedQuestionIds")).remove(0);f.pin(s);assertThat(s.catalog().scoredAvailable()).isFalse();
 }
 @Test void defaultsDisabledAndConflictingModesFailClosed(){assertThatThrownBy(()->new GdQuestionBankService().prepare("anything","ENGLISH")).hasMessageContaining("switch is off");ReflectionTestUtils.setField(s,"enabled",true);assertThat(s.catalog().scoredAvailable()).isFalse();assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("cannot both");}
 @Test void persistedPracticeBindingDoesNotDependOnOfficialPolicyPin(){var selected=s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH");ReflectionTestUtils.setField(s,"policySha","9".repeat(64));assertThat(s.selectBound(selected.binding())).isEqualTo(selected);assertThatThrownBy(()->s.requirePracticeSnapshot(s.practiceSnapshot(selected.binding()).replace("\"correctPoints\":1","\"correctPoints\":100"))).hasMessageContaining("changed");}
 @Test void syntheticPracticeCannotRunOutsideLoopbackTestProfile(){ReflectionTestUtils.setField(s,"profiles","production,gd-integration-test");assertThat(s.catalog().forms()).isEmpty();}
 @Test void realPracticeRequiresExactV4RatherThanAnotherBank()throws Exception{f.base.bank.remove("testOnly");f.pin(s);assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("exact immutable GD v4");}
 @Test void unsetActiveFormIdsMeansEveryReviewedFormStaysServable(){assertThat(s.catalog().forms()).hasSize(20);assertThat(s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH").items()).hasSize(50);}
 @Test void activeFormIdsRestrictsCatalogAndPrepareToExactlyThoseForms(){
  ReflectionTestUtils.setField(s,"activeFormIdsCsv","M3B-AGNIVEER_GD-01-R2, M3B-AGNIVEER_GD-05-R2");
  assertThat(s.catalog().forms()).extracting("versionId").containsExactlyInAnyOrder("M3B-AGNIVEER_GD-01-R2","M3B-AGNIVEER_GD-05-R2");
  assertThat(s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH").items()).hasSize(50);
  assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-02-R2","ENGLISH")).hasMessageContaining("not yet activated for release");
 }
}
