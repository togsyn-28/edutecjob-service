package com.togsyn.tech.service;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class GdQuestionBankServiceTest {
    @TempDir Path root;GdQuestionBankService source;GdTestFixture fixture;
    @BeforeEach void setup() throws Exception {source=new GdQuestionBankService();fixture=new GdTestFixture(root);fixture.pin(source);}
    @Test void defaultOffDoesNotNeedSources(){assertThatThrownBy(()->new GdQuestionBankService().prepare("anything","ENGLISH")).hasMessageContaining("switch is off");}
    @Test void allTwentyFormsAndBothLanguagesSelectFiftyWithoutOmission() {
        Set<String> sets=new HashSet<>();
        for(var form:source.catalog().forms()) {
            var en=source.prepare(form.versionId(),"ENGLISH");var te=source.prepare(form.versionId(),"TELUGU");
            assertThat(en.items()).hasSize(50);assertThat(te.items()).hasSize(50);
            assertThat(en.items().stream().map(GdQuestionBankService.Item::sourceId)).containsExactlyElementsOf(te.items().stream().map(GdQuestionBankService.Item::sourceId).toList());
            assertThat(te.items().getFirst().prompt()).contains("కృత్రిమ");
            assertThat(source.selectBound(en.binding())).isEqualTo(en);
            sets.add(en.items().stream().map(GdQuestionBankService.Item::sourceId).sorted().toList().toString());
        }
        assertThat(sets).hasSize(20);
    }
    @Test void catalogNeverSerializesKeysOrSourceRecords() throws Exception {
        String serialized=new ObjectMapper().writeValueAsString(source.catalog());
        for(String field:List.of("correctOptionId","explanation","prompt","items","bankSha","policySha"))assertThat(serialized).doesNotContain(field);
        assertThat(source.catalog().scoredAvailable()).isTrue();
    }
    @Test void enablingCannotApproveDrafts() throws Exception {fixture.bank.put("status","DRAFT");fixture.pin(source);assertThat(source.catalog().forms()).hasSize(20);assertThat(source.catalog().scoredAvailable()).isFalse();assertThatThrownBy(()->source.prepare(source.catalog().forms().getFirst().versionId(),"ENGLISH")).hasMessageContaining("draft");}
    @Test void missingOfficialMarkingBlocks() throws Exception {fixture.policy.put("officialScoringVerified",false);fixture.pin(source);assertThatThrownBy(()->source.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("official policy");}
    @Test void nullPenaltyDoesNotBecomeZero() throws Exception {fixture.policy.putNull("wrongAnswerPenaltyFraction");fixture.pin(source);assertThat(source.catalog().scoredAvailable()).isFalse();}
    @Test void fractionalScoringIsBlockedRatherThanRounded() throws Exception {fixture.policy.put("wrongAnswerPenaltyFraction",0.25);fixture.pin(source);assertThatThrownBy(()->source.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("fractional-score storage");}
    @Test void everyReviewerAndQuestionMustBeCovered() throws Exception {
        fixture.policy.put("nativeTeluguReviewId","");fixture.pin(source);assertThat(source.catalog().scoredAvailable()).isFalse();
        fixture.policy.put("nativeTeluguReviewId","SYNTHETIC");((com.fasterxml.jackson.databind.node.ArrayNode)fixture.policy.path("reviewedQuestionIds")).remove(0);fixture.pin(source);assertThat(source.catalog().scoredAvailable()).isFalse();
    }
    @Test void nullReviewerReferencesCannotActAsApproval() throws Exception {
        for(String key:List.of("approvalId","educatorReviewId","nativeTeluguReviewId","factualReviewId")) {
            fixture=new GdTestFixture(root);fixture.policy.putNull(key);fixture.pin(source);
            assertThat(source.catalog().scoredAvailable()).isFalse();
        }
    }
    @Test void questionReviewFlagsCannotBeBypassedByTopLevelApproval() throws Exception {((ObjectNode)fixture.bank.path("questions").get(0).path("review")).put("teluguApproved",false);fixture.pin(source);assertThat(source.catalog().scoredAvailable()).isFalse();}
    @Test void unknownFormAndLanguageRejected() {assertThatThrownBy(()->source.prepare("unknown","ENGLISH")).hasMessageContaining("known GD form");assertThatThrownBy(()->source.prepare("M3B-AGNIVEER_GD-01-R2","KANNADA")).hasMessageContaining("English, Telugu or Hindi");}
    @Test void hindiIsNowAnAcceptedLanguage() {assertThat(source.prepare("M3B-AGNIVEER_GD-01-R2","HINDI")).isNotNull();}
    @Test void changedBytesAndSymlinksFailClosed() throws Exception {Files.writeString(root.resolve("question-bank.private.json"),"{}");assertThat(source.catalog().forms()).isEmpty();fixture.pin(source);Files.delete(root.resolve("question-bank.private.json"));Files.createSymbolicLink(root.resolve("question-bank.private.json"),root.resolve("mock-definitions.private.json"));assertThat(source.catalog().forms()).isEmpty();}
    @Test void boundPolicyCannotChangeForExistingQuiz() throws Exception {var selected=source.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH");fixture.policy.put("approvalId","DIFFERENT_SYNTHETIC_POLICY");fixture.pin(source);assertThatThrownBy(()->source.selectBound(selected.binding())).hasMessageContaining("bound source/policy changed");}
    @Test void malformedOrIncompleteFormsRejected() throws Exception {((com.fasterxml.jackson.databind.node.ArrayNode)fixture.forms.path("plans").get(0).path("questionIds")).remove(0);fixture.pin(source);assertThat(source.catalog().forms()).isEmpty();}
    @Test void syntheticSourcesCannotRunInProduction() {ReflectionTestUtils.setField(source,"profiles","prod,gd-integration-test");assertThat(source.catalog().forms()).isEmpty();}
}
