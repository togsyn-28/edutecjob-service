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
    @Value("${academy.gd.practice-review-mode:HUMAN}") private String practiceReviewMode;
    @Value("${academy.gd.ai-review-root:}") private String aiReviewRoot;
    @Value("${academy.gd.ai-review-sha256:}") private String aiReviewSha;
    // Comma-separated plan/form IDs eligible for serving right now, on top of
    // whatever review (human or AI-assisted) has already cleared the whole
    // bank -- review coverage stays bank-wide (nothing here changes that),
    // but this lets specific forms go live incrementally rather than
    // all-or-nothing. Blank/unset (the default) means no extra restriction:
    // every reviewed form is servable, exactly as before this existed.
    @Value("${academy.gd.active-form-ids:}") private String activeFormIdsCsv;
    // Every successor EVER approved for practice serving, beyond the one
    // permanently hardcoded baseline below -- "bankSha256:formsSha256" pairs,
    // comma-separated. This is what used to require a Java constant + full
    // rebuild/redeploy of BOTH services every time a new successor (v5, then
    // v7, ...) was approved; a real incident (GD v7 activation, 2026-11-13)
    // happened specifically because this allowlist was hardcoded separately
    // from the already-config-driven academy.gd.bank-sha256/forms-sha256
    // pins, so updating the pin alone silently broke every request until the
    // allowlist was also found and fixed in code. Approving a new successor
    // now only needs this env var updated on both services -- no code change,
    // no rebuild, no redeploy, and nothing to forget.
    @Value("${academy.gd.approved-successor-hashes:}") private String approvedSuccessorHashesCsv;
    public static final String PRACTICE_MODE="PRACTICE_ONLY", PRACTICE_ID="EDUTECJOB_AGNIVEER_GD_PRACTICE", PRACTICE_VERSION="1";
    public static final String PRACTICE_LABEL="EduTecJob Practice Score — Not Official Army CEE Scoring";
    public static final String HUMAN_REVIEW="HUMAN", AI_ASSISTED="AI_ASSISTED";
    public static final String REVIEW_TYPE_HUMAN="HUMAN_APPROVED", REVIEW_TYPE_AI="AI_ASSISTED_AUTOMATED";
    public static final String AI_REVIEW_NOTICE="AI-Reviewed Practice Content — Automated math, structural and "
        +"bilingual-population checks passed. Not yet certified by a human educator or native-Telugu reviewer.";
    // The one permanently hardcoded baseline -- the original, pre-successor-chain
    // GD v4 content this whole project started from. Every later successor (v5,
    // v7, ...) is approved via academy.gd.approved-successor-hashes instead (see
    // above), never by adding another hardcoded constant here.
    public static final String V4_BANK="babb83454cd6bfe32cf797d203114c6f7d76b1aaa58159a0807ef39e96e2c4ed";
    public static final String V4_FORMS="1184d9f3a4a525c5587fe71b93c2c085e9eea4d6fadbb703a7c1b635936821c8";
    @Value("${academy.gd.root:}") private String root;
    @Value("${academy.gd.bank-sha256:}") private String bankSha;
    @Value("${academy.gd.forms-sha256:}") private String formsSha;
    @Value("${academy.gd.policy-sha256:}") private String policySha;
    // Every PAST successor that still has a retained (not yet submitted-and-expired,
    // or simply still worth keeping resumable) quiz/attempt pointed at it, once a
    // NEWER successor has taken over academy.gd.{root,bank-sha256,forms-sha256,...}
    // above. Format: "root|bankSha256|formsSha256|policySha256|aiReviewRoot|aiReviewSha256"
    // per entry, entries separated by ';'. This is what the 2026-11-13 incident's
    // destructive DB binding/snapshot rewrite should have been instead of: moving a
    // superseded version here (and NEVER deleting its files while it's listed) lets
    // every attempt still bound to it keep resolving its own real, original content
    // forever, without ever needing another hash rewrite. See resolveVersion()/
    // ContentVersion. A version's hash pair should also remain listed forever in
    // academy.gd.approved-successor-hashes even after being moved here -- "approved"
    // and "currently active for new generation" are different questions.
    @Value("${academy.gd.retired-content-versions:}") private String retiredContentVersionsCsv;
    @Value("${spring.profiles.active:}") private String profiles;
    @Value("${server.address:}") private String address;
    private final ObjectMapper json=new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
        .enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final Map<String,Integer> QUOTAS=Map.of("GK",15,"GENERAL_SCIENCE",15,"MATHS",15,"LOGICAL_REASONING",5);
    /** The real official per-subject question-count requirement every static
     * GD form is validated against above (see source()'s "subject allocation"
     * check) -- exposed read-only so a dynamic blueprint-building caller (see
     * GdDynamicAssemblyService) targets the SAME real quota rather than a
     * second, independently-maintained copy that could silently drift from
     * this one. */
    public static Map<String,Integer> subjectQuotas() {return QUOTAS;}
    public record Form(String versionId,int questionCount,int durationSeconds) {}
    public record Catalog(boolean scoredAvailable,String message,List<Form> forms,String scoringMode,String scoringDisclaimer,String scoringPolicyId,String scoringPolicyVersion,boolean officialScoredAvailable,String contentReviewType,String contentReviewNotice) {
        public Catalog(boolean ready,String message,List<Form> forms){this(ready,message,forms,null,null,null,null,false,null,null);}
    }
    public record Option(String id,String text) {}
    // Internal server object, never returned by the catalog controller.
    public record Item(String sourceId,String section,String prompt,String explanation,List<Option> options,
                       String correctOptionId,int points,double negativeFraction) {}
    public record Selection(String binding,String versionId,List<Item> items) {}
    private record Source(JsonNode bank,JsonNode forms,Map<String,JsonNode> questions,Map<String,JsonNode> versions) {}
    /** An immutable snapshot of exactly the fields needed to resolve one specific
     * approved content version's files -- either the one currently pinned by
     * academy.gd.{root,bank-sha256,forms-sha256,policy-sha256,ai-review-root,
     * ai-review-sha256} (via activeVersion()), or a retired one looked up by hash
     * (via resolveVersion()). Passed explicitly through every resolution method
     * instead of reading instance fields directly, so concurrent requests
     * resolving different versions at the same time never interfere with each
     * other -- the single-active-version instance fields stay thread-safe exactly
     * as before (still read-only @Value config, never mutated at runtime); this
     * record is just a local, per-call snapshot of whichever version applies. */
    private record ContentVersion(String root,String bankSha,String formsSha,String policySha,String aiReviewRoot,String aiReviewSha) {}
    public static boolean isGd(String code) {return "AGNIVEER_GD".equals(code);}
    public static class Unavailable extends IllegalStateException {
        public Unavailable(String reason){super("GD unavailable: "+reason);}
    }
    private static void check(boolean ok,String reason) {if(!ok)throw new Unavailable(reason);}
    private static String hash(byte[] bytes) throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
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
    private Source source(ContentVersion ctx) throws Exception {
        check(ctx.root()!=null&&!ctx.root().isBlank(),"private source root required");
        JsonNode bank=readAt(ctx.root(),"question-bank.private.json",ctx.bankSha()),forms=readAt(ctx.root(),"mock-definitions.private.json",ctx.formsSha());
        check("1.0.0".equals(bank.path("schemaVersion").asText()),"unsupported bank version");
        check(ctx.bankSha().equals(forms.path("bankSha256").asText()),"manifest/bank binding");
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
    private JsonNode policy(Source s,ContentVersion ctx) throws Exception {
        check(enabled,"scored switch is off");
        approved(s.bank);approved(s.forms);
        for(JsonNode f:s.versions.values())approved(f);
        for(JsonNode q:s.questions.values()) {
            check("APPROVED".equals(q.path("status").asText())&&q.path("review").path("educatorApproved").asBoolean(false)
                &&q.path("review").path("teluguApproved").asBoolean(false),"question review pending");
        }
        JsonNode p=readAt(ctx.root(),"release-policy.private.json",ctx.policySha());
        check("1.0.0".equals(p.path("schemaVersion").asText())&&"AGNIVEER_GD".equals(p.path("examId").asText())&&"APPROVED".equals(p.path("status").asText()),"policy identity/status");
        check(ctx.bankSha().equals(p.path("bankSha256").asText())&&ctx.formsSha().equals(p.path("formsSha256").asText()),"policy/content binding");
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
    private String contentReviewType() {
        return practiceEnabled&&AI_ASSISTED.equals(practiceReviewMode)?REVIEW_TYPE_AI:REVIEW_TYPE_HUMAN;
    }
    /** null means no restriction (every reviewed form is servable, today's
     * behavior); a non-null set restricts serving to exactly those plan IDs. */
    private Set<String> activeFormIds() {
        if(activeFormIdsCsv==null||activeFormIdsCsv.isBlank())return null;
        Set<String> ids=new LinkedHashSet<>();
        for(String id:activeFormIdsCsv.split(","))if(!id.isBlank())ids.add(id.strip());
        return ids;
    }
    /** Parses "bankSha256:formsSha256,bankSha256:formsSha256,..." into a set of
     * "bankSha256|formsSha256" composite keys (hex hashes never contain '|',
     * so this is an unambiguous delimiter). Each entry here is an ADDITIONAL
     * approved successor beyond the one hardcoded V4 baseline -- see the
     * field's own Javadoc for why this moved out of hardcoded Java constants. */
    private Set<String> approvedSuccessorHashes() {
        Set<String> pairs=new LinkedHashSet<>();
        if(approvedSuccessorHashesCsv==null||approvedSuccessorHashesCsv.isBlank())return pairs;
        for(String entry:approvedSuccessorHashesCsv.split(",")) {
            if(entry.isBlank())continue;
            String[] parts=entry.strip().split(":",2);
            check(parts.length==2&&parts[0].matches("[0-9a-f]{64}")&&parts[1].matches("[0-9a-f]{64}"),
                "malformed academy.gd.approved-successor-hashes entry");
            pairs.add(parts[0]+"|"+parts[1]);
        }
        return pairs;
    }
    /** The version currently pinned for NEW generation -- built fresh from the
     * single academy.gd.{root,...} @Value fields on every call (they're
     * read-only config, so this is cheap and always current). */
    private ContentVersion activeVersion() {
        return new ContentVersion(root,bankSha,formsSha,policySha,aiReviewRoot,aiReviewSha);
    }
    /** The real, non-fabricated identity of the currently active version --
     * its bank file's own hash. Public so a generic ApprovedQuestionPool
     * adapter (see GdApprovedQuestionPool) has a single, unambiguous string
     * to compare an ExamBlueprint's approvedBankVersionId against, instead of
     * each caller inventing its own "friendly" version label. */
    public String activeVersionId() {
        return bankSha;
    }
    /** The exact extra fields buildSelection() stamps into a STATIC binding
     * when practiceEnabled -- isPracticeBinding()/practiceSnapshot() both key
     * off these, and a caller that assembles its own binding by some other
     * route (see GdDynamicAssemblyService) needs the identical fields or an
     * attempt built from it is silently misclassified as non-practice at
     * startAttempt() time. Null when !practiceEnabled, meaning the caller
     * adds nothing -- exactly mirrors buildSelection()'s own branch. */
    public record PracticeBindingFields(String scoringMode,String scoringPolicyId,String scoringPolicyVersion,
                                         String contentApprovalSha256,String contentReviewType) {}
    public PracticeBindingFields practiceBindingFields() {
        if(!practiceEnabled)return null;
        String reviewType=contentReviewType();
        ContentVersion ctx=activeVersion();
        return new PracticeBindingFields(PRACTICE_MODE,PRACTICE_ID,PRACTICE_VERSION,
            REVIEW_TYPE_AI.equals(reviewType)?ctx.aiReviewSha():practiceApprovalSha,reviewType);
    }
    /** Parses academy.gd.retired-content-versions (see its own Javadoc) into
     * ContentVersion records. */
    private List<ContentVersion> retiredVersions() {
        List<ContentVersion> versions=new ArrayList<>();
        if(retiredContentVersionsCsv==null||retiredContentVersionsCsv.isBlank())return versions;
        for(String entry:retiredContentVersionsCsv.split(";")) {
            if(entry.isBlank())continue;
            String[] p=entry.strip().split("\\|",6);
            check(p.length==6,"malformed academy.gd.retired-content-versions entry");
            versions.add(new ContentVersion(p[0],p[1],p[2],p[3],p[4],p[5]));
        }
        return versions;
    }
    /** Resolves which approved ContentVersion a binding's own bankSha256/formsSha256
     * pair actually belongs to -- the currently active one (the common case for a
     * binding created since the last successor swap), or a retired one if the
     * active version has since moved on. Returns null if neither matches (the
     * caller is responsible for turning that into its own precise check()
     * failure -- this stays a pure lookup, never throws itself, so it can be used
     * safely from both "does this exist" and "find and use it" call sites). */
    private ContentVersion resolveVersion(String bankSha256,String formsSha256) {
        ContentVersion active=activeVersion();
        if(Objects.equals(active.bankSha(),bankSha256)&&Objects.equals(active.formsSha(),formsSha256))return active;
        for(ContentVersion v:retiredVersions())
            if(Objects.equals(v.bankSha(),bankSha256)&&Objects.equals(v.formsSha(),formsSha256))return v;
        return null;
    }
    public Catalog catalog() {
        try {
            ContentVersion ctx=activeVersion();
            Source s=source(ctx);List<Form> forms=s.versions.keySet().stream().map(id->new Form(id,50,3600)).toList();
            Set<String> active=activeFormIds();
            if(active!=null)forms=forms.stream().filter(f->active.contains(f.versionId())).toList();
            boolean ready;try {selectedPolicy(s,ctx);ready=true;}catch(Exception ex){ready=false;}
            String reviewType=ready?contentReviewType():null;
            return new Catalog(ready,ready?(practiceEnabled?"Reviewed GD practice forms available":"Reviewed GD forms available"):"GD access blocked: content approval or scoring mode pending",forms,
                practiceEnabled?PRACTICE_MODE:null,practiceEnabled?PRACTICE_LABEL:null,practiceEnabled?PRACTICE_ID:null,practiceEnabled?PRACTICE_VERSION:null,ready&&enabled&&!practiceEnabled,
                reviewType,REVIEW_TYPE_AI.equals(reviewType)?AI_REVIEW_NOTICE:null);
        } catch(Exception ex) {return new Catalog(false,"GD scored access blocked: source not configured or not validated",List.of());}
    }
    private static final java.security.SecureRandom ATTEMPT_RANDOM=new java.security.SecureRandom();
    // Canonical loading stays deterministic. Randomization is requested only
    // by the core NEW-attempt lifecycle and persisted before presentation.
    // Always resolves against the CURRENTLY ACTIVE version -- this is the one
    // entry point that creates brand-new bindings, so it must never serve a
    // retired version even if one happened to still validate. Resuming/
    // re-presenting an EXISTING binding goes through resolveExisting() below
    // instead, which can legitimately resolve a retired version.
    public Selection prepare(String formId,String language,boolean shuffleForNewAttempt) {
        check(enabled||practiceEnabled,"scored switch is off");
        check(language!=null&&Set.of("ENGLISH","TELUGU","HINDI").contains(language),"English, Telugu or Hindi required");
        ContentVersion ctx=activeVersion();
        try {
            Source s=source(ctx);JsonNode policy=selectedPolicy(s,ctx);
            check(formId!=null&&s.versions.containsKey(formId),"select a known GD form");
            Set<String> active=activeFormIds();
            check(active==null||active.contains(formId),"this GD form is not yet activated for release");
            requireFormFactuallyEligible(s,formId,ctx);
            return buildSelection(s,ctx,policy,formId,language,shuffleForNewAttempt);
        } catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("source validation failed");}
    }
    public Selection prepare(String formId,String language) {return prepare(formId,language,false);}
    /** Shared by prepare()'s new-generation path and resolveExisting()'s
     * resume/re-present path -- the only difference between the two is which
     * ContentVersion was resolved and whether the active-form-ids/factual-
     * eligibility gates were already applied (new generation only; see each
     * caller). Content assembly itself (reading questions, building items,
     * writing the binding) is identical either way and must stay that way. */
    /** Builds exactly one question's presentable Item from its raw bank node --
     * shared by buildSelection()'s per-form loop and questionContent()'s
     * per-question lookup below, so there is exactly one place that knows how
     * to turn a bank question into an Item. shuffleForNewAttempt=false leaves
     * option order as stored (canonical/deterministic); true applies a fresh
     * SecureRandom shuffle. */
    private Item itemFor(String questionId,JsonNode q,String language,JsonNode policy,boolean shuffleForNewAttempt) {
        String lang="TELUGU".equals(language)?"te":"HINDI".equals(language)?"hi":"en";
        List<Option> options=new ArrayList<>();
        for(JsonNode o:q.path("options"))options.add(new Option(o.path("id").asText(),o.path("text").path(lang).asText()));
        if(shuffleForNewAttempt) Collections.shuffle(options,ATTEMPT_RANDOM);
        List<String> steps=new ArrayList<>();q.path("explanation").path(lang).forEach(step->steps.add(step.asText()));
        return new Item(questionId,q.path("subject").asText(),q.path("prompt").path(lang).asText(),String.join("\n",steps),
            List.copyOf(options),q.path("correctOptionId").asText(),policy.path("correctAnswerMarks").asInt(),policy.path("wrongAnswerPenaltyFraction").asDouble());
    }
    private Selection buildSelection(Source s,ContentVersion ctx,JsonNode policy,String formId,String language,boolean shuffleForNewAttempt) throws Exception {
        List<Item> items=new ArrayList<>();
        for(JsonNode id:s.versions.get(formId).path("questionIds")) {
            items.add(itemFor(id.asText(),s.questions.get(id.asText()),language,policy,shuffleForNewAttempt));
        }
        String binding=json.writeValueAsString(Map.of("versionId",formId,"bankSha256",ctx.bankSha(),"formsSha256",ctx.formsSha(),"policySha256",ctx.policySha(),"language",language));
        if(practiceEnabled) {
            String reviewType=contentReviewType();
            binding=json.writeValueAsString(Map.of("versionId",formId,"bankSha256",ctx.bankSha(),"formsSha256",ctx.formsSha(),
                "language",language,"scoringMode",PRACTICE_MODE,"scoringPolicyId",PRACTICE_ID,"scoringPolicyVersion",PRACTICE_VERSION,
                "contentApprovalSha256",REVIEW_TYPE_AI.equals(reviewType)?ctx.aiReviewSha():practiceApprovalSha,"contentReviewType",reviewType));
        }
        return new Selection(binding,formId,List.copyOf(items));
    }
    /** Re-presents a form from an EXISTING, already-validly-created binding --
     * used for resuming an in-progress attempt, switching its display language,
     * or starting the actual timed attempt for an already-generated quiz.
     * Deliberately skips activeFormIds()/requireFormFactuallyEligible(): those
     * gate whether a NEW attempt may be created against a form right now: once
     * a binding already exists, whether it may keep being presented is a
     * question about the binding's own historical validity (checked by
     * requireResolvedVersion()/validateBindingAgainstVersion() before this is
     * ever called), not about today's admin configuration. This mirrors the
     * same "historical correctness is locked at generation time" principle
     * requirePracticeSnapshot() already applies to submitted results -- see
     * historicalPracticeResultsNeverUseFutureOfficialPolicyOrChangedQuestions. */
    private Selection resolveExisting(ContentVersion ctx,String formId,String language,boolean shuffleOptions) {
        check(enabled||practiceEnabled,"scored switch is off");
        check(language!=null&&Set.of("ENGLISH","TELUGU","HINDI").contains(language),"English, Telugu or Hindi required");
        try {
            Source s=source(ctx);JsonNode policy=selectedPolicy(s,ctx,false);
            check(formId!=null&&s.versions.containsKey(formId),"select a known GD form");
            return buildSelection(s,ctx,policy,formId,language,shuffleOptions);
        } catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("source validation failed");}
    }
    public Selection prepareForNewAttempt(String binding) {
        try {
            JsonNode b=parseBinding(binding);
            ContentVersion ctx=requireResolvedVersion(b);
            validateBindingAgainstVersion(b,ctx);
            return resolveExisting(ctx,b.path("versionId").asText(),b.path("language").asText(),true);
        }catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid new-attempt binding");}
    }
    public Selection inLanguage(String binding,String language) {
        try {
            JsonNode b=parseBinding(binding);
            ContentVersion ctx=requireResolvedVersion(b);
            validateBindingAgainstVersion(b,ctx);
            return resolveExisting(ctx,b.path("versionId").asText(),language,false);
        }catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid language binding");}
    }
    public Selection selectBound(String binding) {
        try {
            JsonNode b=parseBinding(binding);
            ContentVersion ctx=requireResolvedVersion(b);
            validateBindingAgainstVersion(b,ctx);
            return resolveExisting(ctx,b.path("versionId").asText(),b.path("language").asText(),false);
        }catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid version binding");}
    }
    /** Exactly the original raw-string envelope check, shared by all three
     * binding-consuming entry points above (previously duplicated inline in
     * selectBound() alone, since it was the only one that re-validated the
     * envelope before this refactor). */
    private JsonNode parseBinding(String binding) throws Exception {
        check(binding!=null&&!binding.isBlank()&&binding.length()<2048,"missing version binding");
        return json.readTree(binding);
    }
    /** Resolves which approved ContentVersion (active or retired) the binding's
     * own bankSha256/formsSha256 pair actually belongs to -- this is the one
     * lookup that makes resuming an attempt bound to a SUPERSEDED successor
     * keep working after a newer one goes live, instead of requiring the
     * destructive hash rewrite the 2026-11-13 incident needed. */
    private ContentVersion requireResolvedVersion(JsonNode b) {
        ContentVersion ctx=resolveVersion(b.path("bankSha256").asText(),b.path("formsSha256").asText());
        check(ctx!=null,"bound source/policy changed");
        return ctx;
    }
    /** The scoring-mode/review-pathway/policy checks that used to read the
     * single currently-active bankSha/formsSha/aiReviewSha instance fields
     * directly -- now checked against whichever ContentVersion the binding
     * actually resolved to, active or retired, so a retired version's own
     * (unchanging) review-approval hash is what's compared, not today's. */
    private void validateBindingAgainstVersion(JsonNode b,ContentVersion ctx) {
        if(PRACTICE_MODE.equals(b.path("scoringMode").asText())) {
            check(practiceEnabled&&!enabled,"practice mode is disabled");
            check(PRACTICE_ID.equals(b.path("scoringPolicyId").asText())&&PRACTICE_VERSION.equals(b.path("scoringPolicyVersion").asText()),"bound practice policy/review changed");
            String reviewType=contentReviewType();
            check(Objects.equals(reviewType,b.path("contentReviewType").asText()),"bound content review pathway changed");
            String expectedSha=REVIEW_TYPE_AI.equals(reviewType)?ctx.aiReviewSha():practiceApprovalSha;
            check(Objects.equals(expectedSha,b.path("contentApprovalSha256").asText()),"bound practice policy/review changed");
        } else {check(!practiceEnabled&&Objects.equals(ctx.policySha(),b.path("policySha256").asText()),"bound source/policy changed");}
    }
    private JsonNode selectedPolicy(Source s,ContentVersion ctx) throws Exception {
        return selectedPolicy(s,ctx,true);
    }
    /** forNewGeneration=false (only ever passed from resolveExisting(), i.e. resuming/
     * re-presenting an already-created binding) skips the AI review's 90-day
     * freshness expiry (see aiAssistedPolicy()) -- that expiry exists to force a
     * re-review or escalation before approving NEW attempts against aging
     * content, not to retroactively invalidate an attempt a student is still
     * legitimately in the middle of. Every OTHER check (schema, hash binding,
     * no human-approval claim, shuffle verified, full bank coverage, the v4/
     * approved-successor allowlist) still applies unconditionally either way --
     * those are the review record's own structural trustworthiness, not a
     * time-boxed admin gate. */
    private JsonNode selectedPolicy(Source s,ContentVersion ctx,boolean forNewGeneration) throws Exception {
        check(!(enabled&&practiceEnabled),"official and practice modes cannot both be enabled");
        if(!practiceEnabled)return policy(s,ctx);
        check(!enabled,"official scoring must be disabled for practice");
        if(!s.bank.path("testOnly").asBoolean(false))check((V4_BANK.equals(ctx.bankSha())&&V4_FORMS.equals(ctx.formsSha()))||approvedSuccessorHashes().contains(ctx.bankSha()+"|"+ctx.formsSha()),"practice requires exact immutable GD v4 source or an approved successor");
        // Anything other than the exact literal "AI_ASSISTED" (including unset/null, as in existing
        // reflection-based test fixtures that predate this field) defaults to the human-approval path --
        // the stricter, existing gate -- never to a silently-looser or unknown state.
        return AI_ASSISTED.equals(practiceReviewMode)?aiAssistedPolicy(s,ctx,forNewGeneration):humanPracticePolicy(s,ctx);
    }
    private JsonNode humanPracticePolicy(Source s,ContentVersion ctx) throws Exception {
        JsonNode a=readAt(practiceApprovalRoot,"practice-content-approval.private.json",practiceApprovalSha);
        check(!a.path("testOnly").asBoolean(false)||s.bank.path("testOnly").asBoolean(false),"synthetic approval cannot approve real content");
        check("1.0.0".equals(a.path("schemaVersion").asText())&&"AGNIVEER_GD".equals(a.path("examId").asText())
            &&"APPROVED".equals(a.path("status").asText())&&PRACTICE_MODE.equals(a.path("scope").asText()),"human content approval pending");
        check(ctx.bankSha().equals(a.path("bankSha256").asText())&&ctx.formsSha().equals(a.path("formsSha256").asText()),"human approval/source binding");
        check(a.path("educatorApproved").isBoolean()&&a.path("educatorApproved").asBoolean()&&a.path("teluguApproved").isBoolean()&&a.path("teluguApproved").asBoolean(),"actual educator/Telugu approval required");
        for(String key:List.of("educatorReviewerName","nativeTeluguReviewerName","educatorReviewId","factualReviewId","nativeTeluguReviewId"))
            check(a.path(key).isTextual()&&!a.path(key).asText().isBlank(),"human reviewer evidence required");
        check(a.path("reviewEvidenceSha256").asText().matches("[0-9a-f]{64}"),"review evidence hash required");Instant.parse(a.path("approvedAt").asText());
        Set<String> ids=new HashSet<>();for(JsonNode id:a.path("reviewedQuestionIds"))check(ids.add(id.asText()),"duplicate reviewed ID");
        check(ids.equals(s.questions.keySet()),"all questions require human approval");
        return json.createObjectNode().put("correctAnswerMarks",1).put("wrongAnswerPenaltyFraction",0);
    }
    /** Explicitly-labeled alternative to humanPracticePolicy(): automated academic/math/bilingual-structure
     * checks only, never a human educator/native-Telugu certification. The schema actively rejects any
     * attempt to claim human approval through this file, and the review expires (forcing a re-run or
     * escalation to human review) rather than staying valid indefinitely. See
     * docs/competitive-academy/gd-practice-release/ai-content-review/ for the schema and tools/gd-ai-review/
     * for the tool that produces this file -- it must never be authored by the same system that writes the
     * question bank content.
     */
    private JsonNode aiAssistedPolicy(Source s,ContentVersion ctx,boolean forNewGeneration) throws Exception {
        JsonNode a=readAt(ctx.aiReviewRoot(),"ai-practice-content-review.private.json",ctx.aiReviewSha());
        check(!a.path("testOnly").asBoolean(false)||s.bank.path("testOnly").asBoolean(false),"synthetic AI review cannot approve real content");
        // Deliberately does NOT require a.path("status")=="APPROVED" -- that field is a bank-wide
        // summary the review tool computes for human/audit reporting, and a single question's
        // content-quality defect anywhere in the bank must never be able to invalidate every other,
        // independently-clean form through it. Content-quality (factual claims, Telugu concerns) is
        // gated per-form in requireFormFactuallyEligible() below, recomputed from the raw per-question
        // data every time -- never from this or any other precomputed summary field. What DOES gate
        // unconditionally here is the file's own structural/source integrity (schema, identity, binding,
        // no human-approval claim, shuffle actually verified) -- a defect in any of those means the
        // review record itself cannot be trusted at all, which is a different kind of failure than
        // "this one question has a problem." Freshness (expiresAt) is the one exception -- see below.
        check("1.0.0".equals(a.path("schemaVersion").asText())&&"AGNIVEER_GD".equals(a.path("examId").asText())
            &&PRACTICE_MODE.equals(a.path("scope").asText())
            &&REVIEW_TYPE_AI.equals(a.path("reviewType").asText()),"AI-assisted content review pending");
        check(ctx.bankSha().equals(a.path("bankSha256").asText())&&ctx.formsSha().equals(a.path("formsSha256").asText()),"AI review/source binding");
        check(a.path("humanEducatorApproved").isBoolean()&&!a.path("humanEducatorApproved").asBoolean()
            &&a.path("humanTeluguApproved").isBoolean()&&!a.path("humanTeluguApproved").asBoolean(),"AI-assisted review must not claim human approval");
        check(a.path("automatedChecks").path("shuffleImplementationVerified").isBoolean()
            &&a.path("automatedChecks").path("shuffleImplementationVerified").asBoolean(),"shuffle not verified");
        Instant reviewedAt=Instant.parse(a.path("reviewedAt").asText());
        Instant expiresAt=Instant.parse(a.path("expiresAt").asText());
        check(expiresAt.isAfter(reviewedAt),"AI-assisted review expiry predates its own review");
        // Only a brand-new attempt needs the review to still be fresh right now --
        // resuming/re-presenting one already created under a since-expired (but
        // structurally valid, never-revoked) review must keep working. See this
        // method's own forNewGeneration parameter Javadoc on selectedPolicy().
        if(forNewGeneration)check(Instant.now().isBefore(expiresAt),"AI-assisted review expired");
        Set<String> ids=new HashSet<>();for(JsonNode id:a.path("reviewedQuestionIds"))check(ids.add(id.asText()),"duplicate reviewed ID");
        check(ids.equals(s.questions.keySet()),"all questions require AI-assisted review");
        return json.createObjectNode().put("correctAnswerMarks",1).put("wrongAnswerPenaltyFraction",0);
    }
    /** Per-form factual/Telugu-quality coverage gate for the AI-assisted pathway, separate from the
     * bank-wide automated-checks coverage above. This is what actually enables incremental release:
     * a form can only be served once EVERY question it uses has a clean (VERIFIED, no unresolved
     * Telugu concern) outcome, recomputed HERE directly from the review file's raw per-question
     * claims/teluguQualityReviews arrays and the form's actual question IDs (read from the real,
     * hash-pinned bank/forms source, not from the review file) -- never trusted from any precomputed
     * summary field (like a stored "formEligibility" map) that could be edited independently of the
     * underlying data it's supposed to summarize. A single unresolved material claim or translation
     * concern anywhere in a form blocks that form specifically, without blocking forms that don't use
     * the affected question. No-op for the human pathway, which doesn't have this dimension (a human
     * reviewer's sign-off already covers factual judgment).
     */
    /** Raw per-question review facts, recomputed from the review file's
     * claims/teluguQualityReviews arrays every call -- shared by
     * requireFormFactuallyEligible() (form-scoped, gates new generation) and
     * activeQuestionMetadata() (bank-wide, used by an ApprovedQuestionPool
     * adapter). Empty for the human pathway, which has no per-question
     * dimension here. Each caller still does its own final per-ID check
     * against whichever ID set it actually cares about (one form's
     * questionIds vs. the whole bank) -- "not reviewed in Telugu at all" can
     * only be detected relative to a known universe of IDs, which this
     * method doesn't have on its own. */
    private record QuestionReviewFacts(Map<String,String> worstOutcome,Set<String> teluguReviewed,Set<String> teluguUnresolved) {}
    private QuestionReviewFacts questionReviewFacts(ContentVersion ctx) throws Exception {
        Map<String,String> worstOutcome=new HashMap<>();
        Set<String> teluguReviewed=new HashSet<>(),teluguUnresolved=new HashSet<>();
        if(!(practiceEnabled&&AI_ASSISTED.equals(practiceReviewMode)))return new QuestionReviewFacts(worstOutcome,teluguReviewed,teluguUnresolved);
        JsonNode a=readAt(ctx.aiReviewRoot(),"ai-practice-content-review.private.json",ctx.aiReviewSha());
        for(JsonNode claim:a.path("factualReview").path("claims")) {
            String qid=claim.path("questionId").asText(),outcome=claim.path("outcome").asText();
            if(!"VERIFIED".equals(outcome))worstOutcome.putIfAbsent(qid,outcome);
        }
        for(JsonNode tq:a.path("factualReview").path("teluguQualityReviews")) {
            String qid=tq.path("questionId").asText();teluguReviewed.add(qid);
            if(!tq.path("concern").isNull()&&!tq.path("concern").asText().isBlank())teluguUnresolved.add(qid);
        }
        return new QuestionReviewFacts(worstOutcome,teluguReviewed,teluguUnresolved);
    }
    private void requireFormFactuallyEligible(Source s,String formId,ContentVersion ctx) throws Exception {
        if(!(practiceEnabled&&AI_ASSISTED.equals(practiceReviewMode)))return;
        var facts=questionReviewFacts(ctx);
        Set<String> required=new HashSet<>();
        for(JsonNode id:s.versions.get(formId).path("questionIds"))required.add(id.asText());
        for(String qid:required) {
            check(!facts.worstOutcome().containsKey(qid),"this GD form's factual/Telugu-quality review is not yet complete (unresolved claim)");
            check(facts.teluguReviewed().contains(qid)&&!facts.teluguUnresolved().contains(qid),
                "this GD form's factual/Telugu-quality review is not yet complete (Telugu review)");
        }
    }
    /** One real approved question's selection-relevant metadata -- for use by
     * a generic ApprovedQuestionPool adapter (see GdApprovedQuestionPool).
     * Never includes the correct answer or full bilingual text; questionContent()
     * below is the only source for that, fetched only for questions actually
     * selected, the same separation GdQuestionBankService already keeps
     * between "which forms/questions exist" (catalog()) and "what's actually
     * in them" (prepare()). individuallyEligible/ineligibleReason recompute
     * eligibility PER QUESTION directly from the raw review data, generalizing
     * requireFormFactuallyEligible()'s per-form check -- never from any
     * precomputed summary field, same principle as that method. */
    public record QuestionMetadata(String questionId,String subject,String difficulty,boolean individuallyEligible,String ineligibleReason) {}
    /** Every question in the ACTIVE version's bank, after the same full
     * structural/hash validation prepare() itself performs (throws Unavailable
     * under the same conditions prepare()/catalog() would). Deliberately
     * does NOT infer or guess subtopic or semantic-equivalence-group data --
     * the real GD bank schema has neither field, so this never fabricates
     * them; a caller that needs that data for now gets null, which is the
     * honest answer, not a made-up one. */
    public List<QuestionMetadata> activeQuestionMetadata() {
        ContentVersion ctx=activeVersion();
        try {
            Source s=source(ctx);
            selectedPolicy(s,ctx);
            var facts=questionReviewFacts(ctx);
            List<QuestionMetadata> result=new ArrayList<>();
            for(var entry:s.questions.entrySet()) {
                String qid=entry.getKey();JsonNode q=entry.getValue();
                String reason=null;
                if(facts.worstOutcome().containsKey(qid))reason="unresolved factual claim: "+facts.worstOutcome().get(qid);
                else if(!facts.teluguReviewed().contains(qid))reason="not yet Telugu-reviewed";
                else if(facts.teluguUnresolved().contains(qid))reason="unresolved Telugu-quality concern";
                result.add(new QuestionMetadata(qid,q.path("subject").asText(),q.path("difficulty").asText(),reason==null,reason));
            }
            return result;
        } catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("source validation failed");}
    }
    /** Full bilingual content + correct answer for exactly one question from
     * the ACTIVE version, addressed directly by its real question ID rather
     * than via a form's questionIds list -- the one new capability a dynamic,
     * per-question (not per-form) assembly path needs that didn't exist
     * before. Options are returned in canonical (unshuffled) stored order --
     * shuffling for presentation is the caller's job (see ExamAssemblyService),
     * not duplicated here. Does not re-check per-question eligibility; callers
     * are expected to have already selected only IDs activeQuestionMetadata()
     * reported as individuallyEligible. */
    public Item questionContent(String questionId,String language) {return questionContent(questionId,language,true);}
    /** forNewGeneration has the exact same meaning as selectedPolicy()'s own
     * parameter (see its Javadoc) -- true for the one call that actually
     * DECIDES a question belongs in a brand-new dynamic attempt
     * (GdDynamicAssemblyService.assembleForNewAttempt()), false for every
     * later re-fetch of already-decided content (resolveDynamicBinding()
     * below, used by both the async persistence worker and requireGdReady()'s
     * ongoing re-verification). Without this split, a dynamic attempt built
     * under a since-expired AI-assisted review would wrongly start failing
     * requireGdReady() on every later resume/submit -- the same bug
     * resolveExisting()'s own forNewGeneration split already prevents for
     * the static path. */
    public Item questionContent(String questionId,String language,boolean forNewGeneration) {
        ContentVersion ctx=activeVersion();
        try {
            Source s=source(ctx);JsonNode policy=selectedPolicy(s,ctx,forNewGeneration);
            JsonNode q=s.questions.get(questionId);
            check(q!=null,"unknown question ID");
            return itemFor(questionId,q,language,policy,false);
        } catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("source validation failed");}
    }
    public static final String DYNAMIC_MODE="DYNAMIC";
    public static boolean isDynamicBinding(String binding) {
        try{return binding!=null&&DYNAMIC_MODE.equals(new ObjectMapper().readTree(binding).path("mode").asText());}
        catch(Exception ex){return false;}
    }
    /** Re-fetches full content for the EXACT question IDs a dynamic binding
     * already names, in their stored order -- never re-selects, never
     * re-randomizes (that decision was made once, synchronously, by
     * GdDynamicAssemblyService.assembleForNewAttempt() and is immutable from
     * here on). The one place both services share for resolving a dynamic
     * binding: ai-service's async persistence worker calls this with
     * forNewGeneration=false (re-fetch for a SELECTION already made, same as
     * selectBound()'s own role for the static path); edutecjob-service's
     * QuizService.requireGdReady() calls it the same way, on every
     * subsequent attempt operation, to re-verify persisted content still
     * matches the binding it was generated from. */
    public Selection resolveDynamicBinding(String binding,boolean forNewGeneration) {
        try {
            JsonNode b=parseBinding(binding);
            return resolveDynamicBinding(binding,b.path("language").asText(),forNewGeneration);
        } catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid dynamic-assembly binding");}
    }
    /** Same as the 2-arg overload, but presents in an explicitly requested
     * language rather than the binding's own stored one -- mirrors
     * inLanguage()'s role for the static path (switching a resumed attempt's
     * display language without touching which questions/answers it's bound
     * to). */
    public Selection resolveDynamicBinding(String binding,String language,boolean forNewGeneration) {
        try {
            JsonNode b=parseBinding(binding);
            check(DYNAMIC_MODE.equals(b.path("mode").asText()),"not a dynamic-assembly binding");
            check(activeVersionId().equals(b.path("approvedBankVersionId").asText()),"bound dynamic-assembly content version changed");
            check(language!=null&&Set.of("ENGLISH","TELUGU","HINDI").contains(language),"English, Telugu or Hindi required");
            List<String> ids=new ArrayList<>();for(JsonNode id:b.path("questionIds"))ids.add(id.asText());
            check(!ids.isEmpty(),"empty dynamic-assembly binding");
            List<Item> items=new ArrayList<>();
            for(String id:ids)items.add(questionContent(id,language,forNewGeneration));
            return new Selection(binding,DYNAMIC_MODE+"-"+activeVersionId(),List.copyOf(items));
        } catch(IllegalStateException ex){throw ex;}catch(Exception ex){throw new Unavailable("invalid dynamic-assembly binding");}
    }
    public boolean isPracticeBinding(String binding) {
        try{return binding!=null&&PRACTICE_MODE.equals(json.readTree(binding).path("scoringMode").asText());}catch(Exception ex){return false;}
    }
    public String practiceSnapshot(String binding) {
        try {
            JsonNode b=json.readTree(binding);check(PRACTICE_MODE.equals(b.path("scoringMode").asText())&&PRACTICE_ID.equals(b.path("scoringPolicyId").asText())&&PRACTICE_VERSION.equals(b.path("scoringPolicyVersion").asText()),"unknown practice policy");
            String reviewType=b.path("contentReviewType").asText();
            Map<String,Object> snapshot=new LinkedHashMap<>();
            snapshot.put("binding",binding);snapshot.put("mode",PRACTICE_MODE);snapshot.put("policyId",PRACTICE_ID);snapshot.put("version",PRACTICE_VERSION);
            snapshot.put("correctPoints",1);snapshot.put("incorrectPoints",0);snapshot.put("unansweredPoints",0);snapshot.put("maximumPoints",50);
            snapshot.put("disclaimer",PRACTICE_LABEL);snapshot.put("contentReviewType",reviewType);
            if(REVIEW_TYPE_AI.equals(reviewType))snapshot.put("contentReviewNotice",AI_REVIEW_NOTICE);
            return json.writeValueAsString(snapshot);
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
