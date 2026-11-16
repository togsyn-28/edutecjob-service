package com.togsyn.tech.service;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.time.Instant;
import static org.assertj.core.api.Assertions.*;

class GdAiAssistedReviewTest {
    @TempDir Path root;GdQuestionBankService s;GdAiAssistedReviewFixture f;
    @BeforeEach void setup()throws Exception{s=new GdQuestionBankService();f=new GdAiAssistedReviewFixture(root);f.pin(s);}

    @Test void aiAssistedReviewServesPracticeWithDistinctContentReviewType(){
        var catalog=s.catalog();
        assertThat(catalog.scoredAvailable()).isTrue();
        assertThat(catalog.officialScoredAvailable()).isFalse();
        assertThat(catalog.contentReviewType()).isEqualTo("AI_ASSISTED_AUTOMATED");
        assertThat(catalog.contentReviewNotice()).contains("Not yet certified by a human educator");
        var selected=s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH");
        assertThat(selected.items()).hasSize(50).allMatch(q->q.points()==1&&q.negativeFraction()==0);
        assertThat(s.selectBound(selected.binding())).isEqualTo(selected);
        var snapshot=s.practiceSnapshot(selected.binding());
        s.requirePracticeSnapshot(snapshot);
        assertThat(snapshot).contains("AI_ASSISTED_AUTOMATED","Not yet certified by a human educator");
    }

    @Test void humanApprovalFieldsClaimingTrueAreRejectedOutright()throws Exception{
        f.review.put("humanEducatorApproved",true);f.pin(s);
        assertThat(s.catalog().scoredAvailable()).isFalse();
        assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("must not claim human approval");
    }

    @Test void unverifiedShuffleBlocksActivation()throws Exception{
        ((ObjectNode)f.review.path("automatedChecks")).put("shuffleImplementationVerified",false);f.pin(s);
        assertThat(s.catalog().scoredAvailable()).isFalse();
        assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("shuffle not verified");
    }

    @Test void expiredReviewStopsSatisfyingTheGate()throws Exception{
        // expiresAt strictly after reviewedAt (2026-11-12, see the fixture) but
        // still in the past relative to "now" -- a well-formed, genuinely
        // expired review, not a nonsensical reviewedAt/expiresAt ordering (see
        // malformedExpiryOrderingIsRejected for that distinct case).
        f.review.put("expiresAt",Instant.parse("2026-11-12T12:00:00Z").toString());f.pin(s);
        assertThat(s.catalog().scoredAvailable()).isFalse();
        assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("expired");
    }

    @Test void malformedExpiryOrderingIsRejected()throws Exception{
        // expiresAt before reviewedAt is never valid, regardless of whether
        // either date is itself in the past or future -- a distinct structural
        // defect from "this review is simply too old now".
        f.review.put("expiresAt",Instant.parse("2020-01-01T00:00:00Z").toString());f.pin(s);
        assertThat(s.catalog().scoredAvailable()).isFalse();
        assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("predates its own review");
    }

    @Test void incompleteQuestionCoverageBlocks()throws Exception{
        ((ArrayNode)f.review.path("reviewedQuestionIds")).remove(0);f.pin(s);
        assertThat(s.catalog().scoredAvailable()).isFalse();
    }

    @Test void wrongReviewTypeLabelIsRejected()throws Exception{
        f.review.put("reviewType","SOMETHING_ELSE");f.pin(s);
        assertThat(s.catalog().scoredAvailable()).isFalse();
        assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH")).hasMessageContaining("AI-assisted content review pending");
    }

    /** A synthetic question used by form 2 but NOT by form 1 -- GdTestFixture's forms rotate
     * through a shared pool, so picking an arbitrary question risks hitting one both forms use. */
    private String questionOnlyInForm2NotForm1(){
        java.util.Set<String> form1=new java.util.HashSet<>();
        for(var form:f.base.forms.path("plans"))if(form.path("planId").asText().equals("M3B-AGNIVEER_GD-01-R2"))
            for(var id:form.path("questionIds"))form1.add(id.asText());
        for(var form:f.base.forms.path("plans"))if(form.path("planId").asText().equals("M3B-AGNIVEER_GD-02-R2"))
            for(var id:form.path("questionIds")){String qid=id.asText();if(!form1.contains(qid))return qid;}
        throw new IllegalStateException("no question found in form 2 that form 1 doesn't also use");
    }
    @Test void formWithIncompleteFactualReviewIsBlockedWithoutAffectingOtherForms()throws Exception{
        // Recomputed from real per-question data now, not a precomputed summary -- give an
        // unresolved Telugu concern directly to a question form 2 uses that form 1 doesn't
        // (editing a stored "formEligibility" shortcut would no longer do anything, which is
        // exactly the bypass this redesign closes).
        String form2OnlyQuestion=questionOnlyInForm2NotForm1();
        for(var tq:f.review.path("factualReview").path("teluguQualityReviews"))
            if(tq.path("questionId").asText().equals(form2OnlyQuestion))((ObjectNode)tq).put("concern","Unresolved for this test");
        f.pin(s);
        assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-02-R2","ENGLISH")).hasMessageContaining("factual/Telugu-quality review is not yet complete");
        assertThat(s.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH").items()).hasSize(50);
    }
    @Test void aFailedReviewCannotBeBypassedByEditingASummaryStatusField()throws Exception{
        // Even if someone sets the bank-wide status to APPROVED AND fabricates a formEligibility
        // map claiming everything is COMPLETE, the gate must still block based on the real,
        // underlying per-question data -- there is no summary field left to edit that the code
        // actually trusts.
        f.review.put("status","APPROVED");
        String form2OnlyQuestion=questionOnlyInForm2NotForm1();
        ((com.fasterxml.jackson.databind.node.ObjectNode)f.review.path("factualReview"))
            .putObject("formEligibility").put("M3B-AGNIVEER_GD-02-R2","COMPLETE");
        for(var tq:f.review.path("factualReview").path("teluguQualityReviews"))
            if(tq.path("questionId").asText().equals(form2OnlyQuestion))((ObjectNode)tq).put("concern","Still unresolved despite the summary field saying otherwise");
        f.pin(s);
        assertThatThrownBy(()->s.prepare("M3B-AGNIVEER_GD-02-R2","ENGLISH")).hasMessageContaining("factual/Telugu-quality review is not yet complete");
    }
    @Test void factualReviewGateOnlyAppliesToAiAssistedPathwayNotHuman()throws Exception{
        var humanFixture=new GdPracticeFixture(root.resolve("human-pathway"));
        var human=new GdQuestionBankService();humanFixture.pin(human);
        assertThat(human.prepare("M3B-AGNIVEER_GD-01-R2","ENGLISH").items()).hasSize(50);
    }
    @Test void defaultHumanPathwayIsUnaffectedByTheNewAiAssistedMode()throws Exception{
        var humanRoot=root.resolve("human");
        var humanFixture=new GdPracticeFixture(humanRoot);
        var human=new GdQuestionBankService();
        humanFixture.pin(human);
        assertThat(human.catalog().scoredAvailable()).isTrue();
        assertThat(human.catalog().contentReviewType()).isEqualTo("HUMAN_APPROVED");
        assertThat(human.catalog().contentReviewNotice()).isNull();
    }
}
