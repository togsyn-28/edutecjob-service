package com.togsyn.tech.service;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

/** GD private bank adapter. No HTTP projection of keys; no provider fallback.
 * Explicit hash pins, approved content and an evidence-bound scoring/review
 * policy are required on every use. Existing draft files cannot be activated
 * merely by switching the feature on. Identical source is used by both services.
 */
@Service
public class GdQuestionBankService {
    @Value("${academy.gd.scored-enabled:false}") private boolean enabled;
    @Value("${academy.gd.practice-enabled:false}") private boolean practiceEnabled;
    @Value("${academy.gd.practice-history-enabled:false}") private boolean practiceHistoryEnabled;
    @Value("${academy.gd.practice-approval-root:}") private String practiceApprovalRoot;
    @Value("${academy.gd.practice-approval-sha256:}") private String practiceApprovalSha;
    public static final String PRACTICE_MODE="PRACTICE_ONLY", PRACTICE_ID="EDUTECJOB_AGNIVEER_GD_PRACTICE", PRACTICE_VERSION="1";
    public static final String PRACTICE_LABEL="EduTecJob Practice Score — Not Official Army CEE Scoring";
    public static final String V4_BANK="babb83454cd6bfe32cf797d203114c6f7d76b1aaa58159a0807ef39e96e2c4ed";
    public static final String V4_FORMS="1184d9f3a4a525c5587fe71b93c2c085e9eea4d6fadbb703a7c1b635936821c8";
    @Value("${academy.gd.root:}") private String root;
    @Value("${academy.gd.bank-sha256:}") private String bankSha;
    @Value("${academy.gd.forms-sha256:}") private String formsSha;
    @Value("${academy.gd.policy-sha256:}") private String policySha;
    @Value("${spring.profiles.active:}") private String profiles;
    @Value("${server.address:}") private String address;
    private final ObjectMapper json=new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final Map<String,Integer> QUOTAS=Map.of("GK",15,"GENERAL_SCIENCE",15,"MATHS",15,"LOGICAL_REASONING",5);
    public record Form(String versionId,int questionCount,int durationSeconds) {}
    public record Catalog(boolean scoredAvailable,String message,List<Form> forms,String scoringMode,String scoringDisclaimer,String scoringPolicyId,String scoringPolicyVersion,boolean officialScoredAvailable) {
        public Catalog(boolean ready,String message,List<Form> forms){this(ready,message,forms,null,null,null,null,false);}
    }
    public record Option(String id,String text) {}
    // Internal server object, never returned by the catalog controller.
    public record Item(String sourceId,String section,String prompt,String explanation,List<Option> options,
                       String correctOptionId,int points,double negativeFraction) {}
    public record Selection(String binding,String versionId,List<Item> items) {}
    private record Source(JsonNode bank,JsonNode forms,Map<String,JsonNode> questions,Map<String,JsonNode> versions) {}
    public static boolean isGd(String code) {return "AGNIVEER_GD".equals(code);}
    public static class Unavailable extends IllegalStateException {
        public Unavailable(String reason){super("GD unavailable: "+reason);}
    }
    private static void check(boolean ok,String reason) {if(!ok)throw new Unavailable(reason);}
    private static String hash(byte[] bytes) throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    private JsonNode read(String name,String expected) throws Exception {
        return readAt(root,name,expected);
    }
    private JsonNode readAt(String location,String name,String expected) throws Exception {
        check(location!=null&&!location.isBlank(),"private approval/source location required");
        check(expected!=null&&expected.matches("[0-9a-f]{64}"),"explicit source hash required");
        Path folder=Path.of(location).toAbsolutePath().normalize();
        check(!Files.isSymbolicLink(folder),"unsafe root");folder=folder.toRealPath();
        check(!folder.toString().contains("/public/")&&!folder.toString().contains("/assets/"),"private source root required");
        Path file=folder.resolve(name);
        check(!Files.isSymbolicLink(file)&&file.toRealPath().getParent().equals(folder),"unsafe source path");
        check(Files.size(file)>0&&Files.size(file)<=6_000_000,"source size");
        byte[] raw=Files.readAllBytes(file);check(hash(raw).equals(expected),"source identity changed");
        return json.readTree(raw);
    }
    private Source source() throws Exception {
        check(root!=null&&!root.isBlank(),"private source root required");
        JsonNode bank=read("question-bank.private.json",bankSha),forms=read("mock-definitions.private.json",formsSha);
        check("1.0.0".equals(bank.path("schemaVersion").asText()),"unsupported bank version");
        check(bankSha.equals(forms.path("bankSha256").asText()),"manifest/bank binding");
        if(bank.path("testOnly").asBoolean(false)) {
            Set<String> active=new HashSet<>(Arrays.asList(profiles.split(",")));
            check(active.contains("gd-integration-test")&&active.stream().noneMatch(p->p.toLowerCase().contains("prod"))
                &&Set.of("127.0.0.1","::1").contains(address),"synthetic content restricted to loopback integration tests");
        }
        Map<String,JsonNode> questions=new HashMap<>(),versions=new LinkedHashMap<>();
        for(JsonNode q:bank.path("questions")) {
            String id=q.path("id").asText();
            check(!id.isBlank()&&questions.put(id,q)==null&&"AGNIVEER_GD".equals(q.path("trackId").asText()),"question identity/track");
            check(QUOTAS.containsKey(q.path("subject").asText()),"unknown subject");
            check(Set.of("Easy","Medium","Hard").contains(q.path("difficulty").asText()),"difficulty label");
            Set<String> opts=new HashSet<>();check(q.path("options").size()==4,"four options required");
            for(JsonNode o:q.path("options"))check(opts.add(o.path("id").asText()),"duplicate option ID");
            check(opts.equals(Set.of("A","B","C","D"))&&opts.contains(q.path("correctOptionId").asText()),"stored answer");
            for(String lang:List.of("en","te")) {
                check(!q.path("prompt").path(lang).asText().isBlank(),"missing prompt");
                JsonNode explanation=q.path("explanation").path(lang);check(explanation.isArray()&&!explanation.isEmpty(),"missing explanation");
                for(JsonNode step:explanation)check(step.isTextual()&&!step.asText().isBlank(),"empty explanation step");
                Set<String> texts=new HashSet<>();
                for(JsonNode o:q.path("options"))check(!o.path("text").path(lang).asText().isBlank()&&texts.add(o.path("text").path(lang).asText().strip().toLowerCase(Locale.ROOT)),"option text");
            }
        }
        check(!questions.isEmpty()&&questions.size()<=10000,"bank size");
        Set<Set<String>> sets=new HashSet<>();
        for(JsonNode form:forms.path("plans")) {
            String id=form.path("planId").asText();check(!id.isBlank()&&versions.put(id,form)==null,"form identity");
            check(form.path("questionIds").size()==50,"fifty questions required");
            Set<String> used=new HashSet<>();Map<String,Integer> counts=new HashMap<>();
            for(JsonNode ref:form.path("questionIds")) {
                JsonNode q=questions.get(ref.asText());check(q!=null&&used.add(ref.asText()),"unknown/repeated question");
                counts.merge(q.path("subject").asText(),1,Integer::sum);
            }
            check(counts.equals(QUOTAS)&&sets.add(Set.copyOf(used)),"subject allocation/repeated form");
        }
        check(versions.size()==20,"twenty forms required");
        return new Source(bank,forms,questions,versions);
    }
    private static void approved(JsonNode obj) {
        check("APPROVED".equals(obj.path("status").asText()),"draft content");
        for(String key:List.of("active","published","studentAccessible","scoredEligible","educatorApproved","teluguApproved"))
            check(obj.path(key).isBoolean()&&obj.path(key).asBoolean(),"approval/activation missing");
    }
    private JsonNode policy(Source s) throws Exception {
        check(enabled,"scored switch is off");
        approved(s.bank);approved(s.forms);
        for(JsonNode f:s.versions.values())approved(f);
        for(JsonNode q:s.questions.values()) {
            check("APPROVED".equals(q.path("status").asText())&&q.path("review").path("educatorApproved").asBoolean(false)
                &&q.path("review").path("teluguApproved").asBoolean(false),"question review pending");
        }
        JsonNode p=read("release-policy.private.json",policySha);
        check("1.0.0".equals(p.path("schemaVersion").asText())&&"AGNIVEER_GD".equals(p.path("examId").asText())&&"APPROVED".equals(p.path("status").asText()),"policy identity/status");
        check(bankSha.equals(p.path("bankSha256").asText())&&formsSha.equals(p.path("formsSha256").asText()),"policy/content binding");
        check(p.path("officialScoringVerified").asBoolean(false)&&p.path("durationSeconds").asInt()==3600,"official policy pending");
        check(p.path("correctAnswerMarks").isIntegralNumber()&&p.path("correctAnswerMarks").asInt()>0&&p.path("correctAnswerMarks").asInt()<=100,"numeric correct marks required");
        check(p.path("wrongAnswerPenaltyFraction").isNumber(),"numeric wrong-answer fraction required");
        BigDecimal fraction=p.path("wrongAnswerPenaltyFraction").decimalValue();
        check(fraction.signum()>=0&&fraction.compareTo(BigDecimal.ONE)<=0,"wrong-answer fraction domain");
        check(fraction.multiply(p.path("correctAnswerMarks").decimalValue()).stripTrailingZeros().scale()<=0,
            "verified policy needs fractional-score storage; integer engine must not round GD marks");
        for(String key:List.of("approvalId","educatorReviewId","nativeTeluguReviewId","factualReviewId"))check(p.path(key).isTextual()&&!p.path(key).asText().isBlank(),"review evidence required");
        check(p.path("officialEvidenceUrl").asText().startsWith("https://")&&p.path("officialEvidenceSha256").asText().matches("[0-9a-f]{64}"),"official evidence required");
        Instant.parse(p.path("approvedAt").asText());
        Set<String> reviewed=new HashSet<>();for(JsonNode id:p.path("reviewedQuestionIds"))check(reviewed.add(id.asText()),"duplicate reviewed ID");
        check(reviewed.equals(s.questions.keySet()),"incomplete reviewer coverage");return p;
    }
    public Catalog catalog() {
        try {
            Source s=source();List<Form> forms=s.versions.keySet().stream().map(id->new Form(id,50,3600)).toList();
            boolean ready;try {selectedPolicy(s);ready=true;}catch(Exception ex){ready=false;}
            return new Catalog(ready,ready?(practiceEnabled?"Reviewed GD practice forms available":"Reviewed GD forms available"):"GD access blocked: content approval or scoring mode pending",forms,
                practiceEnabled?PRACTICE_MODE:null,practiceEnabled?PRACTICE_LABEL:null,practiceEnabled?PRACTICE_ID:null,practiceEnabled?PRACTICE_VERSION:null,ready&&enabled&&!practiceEnabled);
        } catch(Exception ex) {return new Catalog(false,"GD scored access blocked: source not configured or not validated",List.of());}
    }
    public Selection prepare(String formId,String language) {
        check(enabled||practiceEnabled,"scored switch is off");
        check(language!=null&&Set.of("ENGLISH","TELUGU").contains(language),"English/Telugu required");
        try {
            Source s=source();JsonNode policy=selectedPolicy(s);
            check(formId!=null&&s.versions.containsKey(formId),"select a known GD form");
            String lang="TELUGU".equals(language)?"te":"en";List<Item> items=new ArrayList<>();
            for(JsonNode id:s.versions.get(formId).path("questionIds")) {
                JsonNode q=s.questions.get(id.asText());List<Option> options=new ArrayList<>();
                for(JsonNode o:q.path("options"))options.add(new Option(o.path("id").asText(),o.path("text").path(lang).asText()));
                List<String> steps=new ArrayList<>();q.path("explanation").path(lang).forEach(step->steps.add(step.asText()));
                items.add(new Item(id.asText(),q.path("subject").asText(),q.path("prompt").path(lang).asText(),String.join("\n",steps),List.copyOf(options),q.path("correctOptionId").asText(),policy.path("correctAnswerMarks").asInt(),policy.path("wrongAnswerPenaltyFraction").asDouble()));
            }
            String binding=json.writeValueAsString(Map.of("versionId",formId,"bankSha256",bankSha,"formsSha256",formsSha,"policySha256",policySha,"language",language));
            if(practiceEnabled) binding=json.writeValueAsString(Map.of("versionId",formId,"bankSha256",bankSha,"formsSha256",formsSha,
                "language",language,"scoringMode",PRACTICE_MODE,"scoringPolicyId",PRACTICE_ID,"scoringPolicyVersion",PRACTICE_VERSION,"contentApprovalSha256",practiceApprovalSha));
            return new Selection(binding,formId,List.copyOf(items));
        } catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("source validation failed");}
    }
    public Selection selectBound(String binding) {
        try {
            check(binding!=null&&!binding.isBlank()&&binding.length()<2048,"missing version binding");
            JsonNode b=json.readTree(binding);
            if(PRACTICE_MODE.equals(b.path("scoringMode").asText())) {
                check(practiceEnabled&&!enabled,"practice mode is disabled");
                check(PRACTICE_ID.equals(b.path("scoringPolicyId").asText())&&PRACTICE_VERSION.equals(b.path("scoringPolicyVersion").asText())
                    &&Objects.equals(practiceApprovalSha,b.path("contentApprovalSha256").asText()),"bound practice policy/review changed");
            } else {check(!practiceEnabled&&Objects.equals(policySha,b.path("policySha256").asText()),"bound source/policy changed");}
            check(Objects.equals(bankSha,b.path("bankSha256").asText())&&Objects.equals(formsSha,b.path("formsSha256").asText()),"bound source/policy changed");
            return prepare(b.path("versionId").asText(),b.path("language").asText());
        }catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid version binding");}
    }
    private JsonNode selectedPolicy(Source s) throws Exception {
        check(!(enabled&&practiceEnabled),"official and practice modes cannot both be enabled");
        if(!practiceEnabled)return policy(s);
        check(!enabled,"official scoring must be disabled for practice");
        if(!s.bank.path("testOnly").asBoolean(false))check(V4_BANK.equals(bankSha)&&V4_FORMS.equals(formsSha),"practice requires exact immutable GD v4 source");
        JsonNode a=readAt(practiceApprovalRoot,"practice-content-approval.private.json",practiceApprovalSha);
        check(!a.path("testOnly").asBoolean(false)||s.bank.path("testOnly").asBoolean(false),"synthetic approval cannot approve real content");
        check("1.0.0".equals(a.path("schemaVersion").asText())&&"AGNIVEER_GD".equals(a.path("examId").asText())
            &&"APPROVED".equals(a.path("status").asText())&&PRACTICE_MODE.equals(a.path("scope").asText()),"human content approval pending");
        check(bankSha.equals(a.path("bankSha256").asText())&&formsSha.equals(a.path("formsSha256").asText()),"human approval/source binding");
        check(a.path("educatorApproved").isBoolean()&&a.path("educatorApproved").asBoolean()&&a.path("teluguApproved").isBoolean()&&a.path("teluguApproved").asBoolean(),"actual educator/Telugu approval required");
        for(String key:List.of("educatorReviewerName","nativeTeluguReviewerName","educatorReviewId","factualReviewId","nativeTeluguReviewId"))
            check(a.path(key).isTextual()&&!a.path(key).asText().isBlank(),"human reviewer evidence required");
        check(a.path("reviewEvidenceSha256").asText().matches("[0-9a-f]{64}"),"review evidence hash required");Instant.parse(a.path("approvedAt").asText());
        Set<String> ids=new HashSet<>();for(JsonNode id:a.path("reviewedQuestionIds"))check(ids.add(id.asText()),"duplicate reviewed ID");
        check(ids.equals(s.questions.keySet()),"all questions require human approval");
        return json.createObjectNode().put("correctAnswerMarks",1).put("wrongAnswerPenaltyFraction",0);
    }
    public boolean isPracticeBinding(String binding) {
        try{return binding!=null&&PRACTICE_MODE.equals(json.readTree(binding).path("scoringMode").asText());}catch(Exception ex){return false;}
    }
    public String practiceSnapshot(String binding) {
        try {
            JsonNode b=json.readTree(binding);check(PRACTICE_MODE.equals(b.path("scoringMode").asText())&&PRACTICE_ID.equals(b.path("scoringPolicyId").asText())&&PRACTICE_VERSION.equals(b.path("scoringPolicyVersion").asText()),"unknown practice policy");
            return json.writeValueAsString(Map.of("binding",binding,"mode",PRACTICE_MODE,"policyId",PRACTICE_ID,"version",PRACTICE_VERSION,
                "correctPoints",1,"incorrectPoints",0,"unansweredPoints",0,"maximumPoints",50,"disclaimer",PRACTICE_LABEL));
        }catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid practice snapshot");}
    }
    public void requirePracticeSnapshot(String snapshot) {
        try{JsonNode node=json.readTree(snapshot);check(node.equals(json.readTree(practiceSnapshot(node.path("binding").asText()))),"persisted practice policy changed");}
        catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid persisted practice policy");}
    }
    public void requirePracticeBinding(String snapshot,String binding) {
        requirePracticeSnapshot(snapshot);
        try{check(json.readTree(json.readTree(snapshot).path("binding").asText()).equals(json.readTree(binding)),"practice source binding changed");}
        catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid practice binding");}
    }
    public void requirePracticeHistory(String snapshot) {check(practiceHistoryEnabled,"practice history is disabled");requirePracticeSnapshot(snapshot);}
}
