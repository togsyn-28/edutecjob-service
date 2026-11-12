package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Fictional content/approval claims, restricted by testOnly + loopback test profile.
 * Never approves or modifies the real private GD bank. */
class GdTestFixture {
    final ObjectMapper json=new ObjectMapper();final Path root;
    ObjectNode bank,forms,policy;
    GdTestFixture(Path root) throws Exception {
        this.root=root;bank=approved();bank.put("testOnly",true).put("schemaVersion","1.0.0");
        var qs=bank.putArray("questions");String[] subjects={"GK","GENERAL_SCIENCE","MATHS","LOGICAL_REASONING"};int[] sizes={28,34,37,10};
        for(int s=0;s<4;s++)for(int i=0;i<sizes[s];i++) {
            String id=subjects[s]+"-SYNTHETIC-"+i;
            var q=qs.addObject().put("id",id).put("trackId","AGNIVEER_GD").put("subject",subjects[s]).put("difficulty",new String[]{"Easy","Medium","Hard"}[i%3]).put("status","APPROVED").put("correctOptionId","A");
            q.putObject("review").put("educatorApproved",true).put("teluguApproved",true);
            q.putObject("prompt").put("en","Synthetic question "+id).put("te","కృత్రిమ పరీక్ష "+id);
            q.putObject("explanation").putArray("en").add("Synthetic explanation, not reviewed exam content.");
            ((ObjectNode)q.get("explanation")).putArray("te").add("కృత్రిమ పరీక్ష వివరణ; నిజమైన పరీక్ష విషయం కాదు.");
            var opts=q.putArray("options");for(String o:List.of("A","B","C","D"))opts.addObject().put("id",o).putObject("text").put("en",o+" synthetic "+i).put("te",o+" కృత్రిమ "+i);
        }
        forms=approved();var plans=forms.putArray("plans");
        for(int f=0;f<20;f++) {
            var p=approved().put("planId",String.format("M3B-AGNIVEER_GD-%02d-R2",f+1));var ids=p.putArray("questionIds");
            for(int s=0;s<4;s++)for(int j=0;j<(s==3?5:15);j++)ids.add(subjects[s]+"-SYNTHETIC-"+((j+f)%sizes[s]));
            plans.add(p);
        }
        policy=json.createObjectNode().put("schemaVersion","1.0.0").put("examId","AGNIVEER_GD").put("status","APPROVED")
            .put("officialScoringVerified",true).put("durationSeconds",3600).put("correctAnswerMarks",2).put("wrongAnswerPenaltyFraction",0.5)
            .put("approvalId","SYNTHETIC_TEST_ONLY").put("educatorReviewId","SYNTHETIC_NOT_HUMAN").put("nativeTeluguReviewId","SYNTHETIC_NOT_HUMAN").put("factualReviewId","SYNTHETIC_NOT_HUMAN")
            .put("officialEvidenceUrl","https://example.invalid/synthetic-not-official").put("officialEvidenceSha256","0".repeat(64)).put("approvedAt","2026-11-11T00:00:00Z");
        var ids=policy.putArray("reviewedQuestionIds");for(var q:qs)ids.add(q.path("id").asText());
    }
    ObjectNode approved(){var n=json.createObjectNode().put("status","APPROVED");for(String k:List.of("active","published","studentAccessible","scoredEligible","educatorApproved","teluguApproved"))n.put(k,true);return n;}
    String file(String name,ObjectNode node) throws Exception {byte[] raw=json.writeValueAsBytes(node);Files.write(root.resolve(name),raw);return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));}
    void pin(GdQuestionBankService service) throws Exception {
        Files.createDirectories(root);String bs=file("question-bank.private.json",bank);forms.put("bankSha256",bs);String fs=file("mock-definitions.private.json",forms);
        policy.put("bankSha256",bs).put("formsSha256",fs);String ps=file("release-policy.private.json",policy);
        for(var entry:Map.of("root",root.toString(),"bankSha",bs,"formsSha",fs,"policySha",ps,"profiles","gd-integration-test","address","127.0.0.1").entrySet())ReflectionTestUtils.setField(service,entry.getKey(),entry.getValue());
        ReflectionTestUtils.setField(service,"enabled",true);
    }
}
