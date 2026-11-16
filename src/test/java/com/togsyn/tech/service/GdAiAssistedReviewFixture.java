package com.togsyn.tech.service;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/** Fictional test bank/AI-review only; never approves any actual GD source. */
class GdAiAssistedReviewFixture {
    final GdTestFixture base;final Path root;ObjectNode review;
    GdAiAssistedReviewFixture(Path root)throws Exception{
        this.root=root;base=new GdTestFixture(root);
        Instant reviewedAt=Instant.parse("2026-11-12T00:00:00Z");
        review=base.json.createObjectNode().put("schemaVersion","1.0.0").put("examId","AGNIVEER_GD").put("status","APPROVED")
            .put("scope","PRACTICE_ONLY").put("reviewType","AI_ASSISTED_AUTOMATED").put("testOnly",true)
            .put("humanEducatorApproved",false).put("humanTeluguApproved",false)
            .put("reviewedAt",reviewedAt.toString()).put("expiresAt",reviewedAt.plus(90,ChronoUnit.DAYS).toString())
            .put("toolVersion","gd-ai-review-test").put("runId","SYNTHETIC_NOT_REAL");
        review.putObject("automatedChecks").put("shuffleImplementationVerified",true);
        var ids=review.putArray("reviewedQuestionIds");for(var q:base.bank.path("questions"))ids.add(q.path("id").asText());
        // Default: every synthetic question has a clean Telugu review and zero unresolved
        // claims, so every synthetic form is eligible -- existing tests that don't care about
        // this dimension are unaffected. The gate recomputes eligibility from these raw arrays,
        // not from any precomputed summary, so populating real per-question data here (not a
        // formEligibility shortcut) is what actually exercises the real code path.
        var factualReview=review.putObject("factualReview");
        factualReview.putArray("claims");
        var telugu=factualReview.putArray("teluguQualityReviews");
        for(var q:base.bank.path("questions"))
            telugu.addObject().put("questionId",q.path("id").asText()).put("reviewerType","AI_ASSISTED").putNull("concern");
        base.policy.put("officialScoringVerified",false).putNull("correctAnswerMarks").putNull("wrongAnswerPenaltyFraction");
    }
    void pin(GdQuestionBankService service)throws Exception{
        base.pin(service);String bs=(String)ReflectionTestUtils.getField(service,"bankSha"),fs=(String)ReflectionTestUtils.getField(service,"formsSha");
        review.put("bankSha256",bs).put("formsSha256",fs);String hash=base.file("ai-practice-content-review.private.json",review);
        ReflectionTestUtils.setField(service,"enabled",false);ReflectionTestUtils.setField(service,"practiceEnabled",true);
        ReflectionTestUtils.setField(service,"practiceHistoryEnabled",true);
        ReflectionTestUtils.setField(service,"practiceReviewMode",GdQuestionBankService.AI_ASSISTED);
        ReflectionTestUtils.setField(service,"aiReviewRoot",root.toString());ReflectionTestUtils.setField(service,"aiReviewSha",hash);
    }
}
