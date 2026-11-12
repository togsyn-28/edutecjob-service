package com.togsyn.tech.service;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.Path;
/** Fictional test bank/review only; never approves any actual GD source. */
class GdPracticeFixture {
 final GdTestFixture base;final Path root;ObjectNode approval;
 GdPracticeFixture(Path root)throws Exception{this.root=root;base=new GdTestFixture(root);approval=base.json.createObjectNode().put("schemaVersion","1.0.0").put("examId","AGNIVEER_GD").put("status","APPROVED").put("scope","PRACTICE_ONLY").put("testOnly",true).put("educatorApproved",true).put("teluguApproved",true).put("educatorReviewerName","SYNTHETIC_NOT_HUMAN").put("nativeTeluguReviewerName","SYNTHETIC_NOT_HUMAN").put("educatorReviewId","SYNTHETIC").put("nativeTeluguReviewId","SYNTHETIC").put("factualReviewId","SYNTHETIC").put("reviewEvidenceSha256","0".repeat(64)).put("approvedAt","2026-11-12T00:00:00Z");var ids=approval.putArray("reviewedQuestionIds");for(var q:base.bank.path("questions"))ids.add(q.path("id").asText());base.policy.put("officialScoringVerified",false).putNull("correctAnswerMarks").putNull("wrongAnswerPenaltyFraction");}
 void pin(GdQuestionBankService service)throws Exception{
  base.pin(service);String bs=(String)ReflectionTestUtils.getField(service,"bankSha"),fs=(String)ReflectionTestUtils.getField(service,"formsSha");approval.put("bankSha256",bs).put("formsSha256",fs);String hash=base.file("practice-content-approval.private.json",approval);
  ReflectionTestUtils.setField(service,"enabled",false);ReflectionTestUtils.setField(service,"practiceEnabled",true);ReflectionTestUtils.setField(service,"practiceHistoryEnabled",true);ReflectionTestUtils.setField(service,"practiceApprovalRoot",root.toString());ReflectionTestUtils.setField(service,"practiceApprovalSha",hash);
 }
}
