package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonParser;
import com.togsyn.tech.dto.GdEditorialPreviewDTOs.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import static org.springframework.http.HttpStatus.*;

/** Local editorial comparison; never imports the scored quiz/attempt/payment engine. */
public class GdEditorialPreviewService {
    public static final String PLAN_HASH="3f2d46df4e687ff35ab4bbc3cf017a7b5dfa7c4d9ff2ec386efd08ad75dd5010";
    public static final String SNAPSHOT_HASH="26eb8706d068243fcca65a463e0587381b97d1b19f7f5bc9a79984418caba4e7";
    public static final Map<String,String> PINS=Map.of(
        "bank","dad2a20ca23d622b8334ba7b970b7c1f37b9b7069c75eece89065c30a5a56ab6",
        "catalog","4a2c013729a0d366cfeb188194b7b75a9e958096839a4763d5fdacb392c539b5",
        "sources","6072be24f93f0588bfe59e85e646764cce31bffaf1d735c63734fb8863b26927",
        "config","dd3eb6bbff9d354bbe7b6a2f40a286a4f51e6fc100e4598a0ea75d5f32fc0d70");
    private static final Map<String,Integer> SUBJECTS=Map.of("GK",15,"GENERAL_SCIENCE",15,"MATHS",15,"LOGICAL_REASONING",5);
    private static final String GD="AGNIVEER_GD";
    private static final ObjectMapper JSON=new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION).enable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    public record Limits(int total,int perUser,int retentionSeconds) {
        public Limits {if(total<1||total>100||perUser<1||perUser>total||retentionSeconds<60||retentionSeconds>86400) throw new IllegalArgumentException("Invalid preview limits");}
    }
    public record Draft(Question question,String key,Map<String,List<String>> explanations,List<String> pending) {}
    public record Dataset(List<Plan> plans,Map<String,List<String>> ids,Map<String,Draft> questions) {}
    private final Dataset data;
    private final UserQueryService users;
    private final Clock clock;
    private final Limits limits;
    private final Runnable integrity;
    private final Map<String,Session> sessions=new ConcurrentHashMap<>();
    private volatile boolean unhealthy;
    private static class Session {
        final String id=UUID.randomUUID().toString(),owner,plan;
        final Instant created,deadline,retention;
        final Map<String,String> selections=new HashMap<>();
        final Set<String> marked=new HashSet<>();
        volatile Result result;
        Session(String owner,String plan,Instant now,Integer seconds,int retentionSeconds) {
            this.owner=owner;this.plan=plan;created=now;deadline=seconds==null?null:now.plusSeconds(seconds);retention=now.plusSeconds(retentionSeconds);
        }
    }
    /** Injectable in-memory constructor for synthetic tests; production wiring ONLY uses load(). */
    public GdEditorialPreviewService(Dataset data,UserQueryService users,Clock clock,Limits limits,Runnable integrity) {
        this.data=data;this.users=users;this.clock=clock;this.limits=limits;this.integrity=integrity;
    }
    public static GdEditorialPreviewService load(Path root,UserQueryService users,Clock clock,Limits limits) {
        Path plan=root.resolve("tools/exam-bank-readiness/output/editorial-plans.private.json");
        Path snapshot=root.resolve("tools/exam-bank-readiness/output/normalized-draft-bank.private.json");
        try {
            JsonNode p=JSON.readTree(readPinned(plan,PLAN_HASH));
            JsonNode s=JSON.readTree(readPinned(snapshot,SNAPSHOT_HASH));
            Dataset data=validateDocuments(s,p);
            Runnable verify=()->{readPinned(plan,PLAN_HASH);readPinned(snapshot,SNAPSHOT_HASH);};
            return new GdEditorialPreviewService(data,users,clock,limits,verify);
        } catch(Exception ex) {throw new IllegalStateException("GD frozen input validation failed",ex);}
    }
    public static byte[] readPinned(Path path,String expected) {
        try {
            Path absolute=path.toAbsolutePath().normalize();
            for(Path part=absolute;part!=null;part=part.getParent()) if(Files.isSymbolicLink(part)) throw new IllegalStateException("Symlink input");
            if(!Files.isRegularFile(absolute,LinkOption.NOFOLLOW_LINKS)||Files.size(absolute)>25000000) throw new IllegalStateException("Input size/type");
            byte[] bytes=Files.readAllBytes(absolute);
            if(!hash(bytes).equals(expected)) throw new IllegalStateException("Frozen input changed");
            return bytes;
        } catch(Exception ex) {throw new IllegalStateException("GD input integrity failed",ex);}
    }
    private static String hash(byte[] bytes) {
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(Exception ex){throw new IllegalStateException(ex);}
    }
    private static Object ordered(JsonNode node) {
        if(node.isObject()) {Map<String,Object> m=new TreeMap<>();node.fields().forEachRemaining(e->m.put(e.getKey(),ordered(e.getValue())));return m;}
        if(node.isArray()) {List<Object> a=new ArrayList<>();node.forEach(n->a.add(ordered(n)));return a;}
        return node;
    }
    public static String digest(JsonNode node) {
        try{return hash(JSON.writeValueAsBytes(ordered(node)));}catch(Exception ex){throw new IllegalStateException(ex);}
    }
    private static void require(boolean condition,String reason) {if(!condition)throw new IllegalArgumentException(reason);}
    private static void privateFlags(JsonNode n) {
        for(String key:List.of("scoredEligible","studentAccessible","activationAllowed")) require(n.path(key).isBoolean()&&!n.path(key).asBoolean(),"Private flags");
    }
    private static void pins(JsonNode node) {
        require(node.size()==4,"Pin fields");PINS.forEach((key,value)->require(node.path(key).asText().equals(value),"Pin mismatch"));
    }
    private static Map<String,String> bilingual(JsonNode node) {
        require(node.path("en").isTextual()&&!node.path("en").asText().isBlank()&&node.path("te").isTextual()&&!node.path("te").asText().isBlank(),"Bilingual text");
        return Map.of("en",node.path("en").asText(),"te",node.path("te").asText());
    }
    private static List<String> strings(JsonNode a) {
        require(a.isArray(),"Expected string list");List<String> r=new ArrayList<>();a.forEach(n->{require(n.isTextual()&&!n.asText().isBlank(),"Empty/list value");r.add(n.asText());});return List.copyOf(r);
    }
    public static Dataset validateDocuments(JsonNode snapshot,JsonNode report) {
        privateFlags(snapshot);privateFlags(report);pins(snapshot.path("sourcePins"));pins(report.path("sourcePins"));
        require(snapshot.path("kind").asText().equals("OFFLINE_DRAFT_BANK_AUDIT"),"Snapshot kind");
        JsonNode envelope=report.path("editorialPlanSet");privateFlags(envelope);pins(envelope.path("sourcePins"));
        require(envelope.path("kind").asText().equals("EDITORIAL_DRAFT_PLANSET"),"Plan kind");
        Map<String,Draft> questions=new HashMap<>();Map<String,JsonNode> rawById=new HashMap<>();Set<String> excluded=new HashSet<>();int gdRecords=0;
        for(JsonNode record:snapshot.path("records")) {
            if(!record.path("draftReviewCandidate").asBoolean()) excluded.add(record.path("questionId").asText());
            JsonNode raw=record.path("raw");if(!raw.path("trackId").asText().equals(GD))continue;gdRecords++;
            String id=raw.path("id").asText();require(id.equals(record.path("questionId").asText())&&rawById.put(id,raw)==null,"Duplicate/mismatched ID");
            require(digest(raw).equals(record.path("rawQuestionSha256").asText()),"Record digest");
            require(raw.path("status").asText().equals("draft_admin_only")&&raw.path("revision").isIntegralNumber()&&raw.path("revision").asInt()>0,"Draft revision");
            for(String flag:List.of("educatorApproved","teluguApproved")) require(raw.path("review").path(flag).isBoolean()&&!raw.path("review").path(flag).asBoolean(),"Review flag");
            if(!record.path("draftReviewCandidate").asBoolean())continue;
            JsonNode n=record.path("normalizedQuestion");
            require(n.path("questionId").asText().equals(id)&&n.path("revision").asInt()==raw.path("revision").asInt()&&n.path("status").asText().equals("DRAFT")&&!record.path("scoredEligible").asBoolean(),"Normalized identity");
            for(String flag:List.of("educatorApproved","teluguApproved","factualApproved"))require(n.path("approvals").path(flag).isBoolean()&&!n.path("approvals").path(flag).asBoolean(),"Approval escalation");
            require(n.path("approvals").path("approvalId").isNull(),"Approval identity");
            String proof=record.path("proofResult").path("status").asText();require(Set.of("VALUE_VERIFIED","NOT_PROVIDED_HUMAN_REVIEW").contains(proof),"Proof exclusion");
            require(!raw.path("subject").asText().equals("MATHS")||proof.equals("VALUE_VERIFIED"),"Math proof");
            List<Option> options=new ArrayList<>();Set<String> optIds=new HashSet<>();Set<String> en=new HashSet<>(),te=new HashSet<>();
            for(JsonNode option:raw.path("options")){String oid=option.path("id").asText();Map<String,String> text=bilingual(option.path("text"));require(optIds.add(oid)&&en.add(text.get("en").strip())&&te.add(text.get("te").strip()),"Ambiguous option");options.add(new Option(oid,text));}
            String key=raw.path("correctOptionId").asText();require(options.size()==4&&optIds.equals(Set.of("A","B","C","D"))&&optIds.contains(key)&&n.path("correctOptionId").asText().equals(key),"Stored key");
            var explanation=Map.of("en",strings(raw.path("explanation").path("en")),"te",strings(raw.path("explanation").path("te")));
            require(!explanation.get("en").isEmpty()&&!explanation.get("te").isEmpty(),"Explanations");
            questions.put(id,new Draft(new Question(id,raw.path("subject").asText(),bilingual(raw.path("prompt")),List.copyOf(options)),key,explanation,strings(record.path("pendingHumanReview"))));
        }
        require(gdRecords==117&&questions.size()==109&&excluded.size()==35,"Frozen counts");
        Set<String> gdExcluded=excluded.stream().filter(id->id.startsWith("AGN-RY2027-GD-")).collect(Collectors.toSet());
        require(gdExcluded.equals(Set.of("AGN-RY2027-GD-008","AGN-RY2027-GD-009","AGN-RY2027-GD-017","AGN-RY2027-GD-019","AGN-RY2027-GD-020","AGN-RY2027-GD-068","AGN-RY2027-GD-069","AGN-RY2027-GD-079")),"GD exclusions");
        Map<String,List<String>> ids=new LinkedHashMap<>();List<Plan> plans=new ArrayList<>();Set<String> fps=new HashSet<>();List<Set<String>> sets=new ArrayList<>();
        for(JsonNode plan:envelope.path("plans")) {
            if(!plan.path("trackId").asText().equals(GD))continue;
            String pid=plan.path("planId").asText();List<String> selected=strings(plan.path("questionIds"));Set<String> set=new HashSet<>(selected);
            require(selected.size()==50&&set.size()==50&&ids.put(pid,selected)==null,"Plan ID/count");
            require(plan.path("status").asText().equals("DRAFT_ADMIN_REVIEW")&&set.stream().allMatch(questions::containsKey),"Plan eligibility");
            Map<String,Integer> counts=new HashMap<>();Map<String,Integer> levels=new HashMap<>();
            for(String id:set){JsonNode q=rawById.get(id);String subject=q.path("subject").asText();counts.merge(subject,1,Integer::sum);levels.merge(subject+"/"+q.path("difficulty").asText(),1,Integer::sum);}
            require(counts.equals(SUBJECTS),"Subject quotas");
            for(String subject:SUBJECTS.keySet()) {int[] want=subject.equals("LOGICAL_REASONING")?new int[]{3,0,2}:new int[]{9,3,3};String[] names={"Easy","Medium","Hard"};for(int i=0;i<3;i++)require(levels.getOrDefault(subject+"/"+names[i],0)==want[i],"Difficulty quotas");}
            List<String> sorted=new ArrayList<>(selected);Collections.sort(sorted);String fp=digest(JSON.valueToTree(sorted));require(fps.add(fp),"Duplicate set");
            plans.add(new Plan(pid,fp,50,SUBJECTS,"DRAFT_UNAPPROVED_UNSCORED"));sets.add(set);
        }
        require(plans.size()==20,"Twenty GD versions");int sum=0;
        for(int a=0;a<20;a++)for(int b=a+1;b<20;b++){Set<String> common=new HashSet<>(sets.get(a));common.retainAll(sets.get(b));require(common.size()<=30,"Maximum overlap");sum+=common.size();}
        require(sum<=4750,"Mean overlap");
        JsonNode gd=null;for(JsonNode t:report.path("tracks"))if(t.path("trackId").asText().equals(GD))gd=t;
        require(gd!=null&&gd.path("status").asText().equals("PRIVATE_EDITORIAL_PLANNED"),"GD report status");
        for(int i=0;i<20;i++)require(plans.get(i).fingerprint().equals(gd.path("fingerprints").path(i).asText()),"Fingerprint reference");
        return new Dataset(List.copyOf(plans),Map.copyOf(ids),Map.copyOf(questions));
    }
    private void authorize(String subject) {
        if(subject==null||subject.isBlank())throw new ResponseStatusException(UNAUTHORIZED);
        try {var user=users.getUserByUserId(subject);if(user==null||!subject.equals(user.getUserId())||Boolean.FALSE.equals(user.getActive())||user.getRoles()==null||!user.getRoles().contains("role_admin"))throw new ResponseStatusException(FORBIDDEN);}
        catch(Exception ex){throw new ResponseStatusException(FORBIDDEN,"Administrator required");}
        if(unhealthy)throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Preview disabled: input integrity");
        try{integrity.run();}catch(Exception ex){unhealthy=true;throw new ResponseStatusException(SERVICE_UNAVAILABLE,"Preview disabled: input integrity");}
    }
    private JsonNode request(String body,Set<String> allowed,Set<String> required) {
        if(body==null||body.length()>4096)throw new ResponseStatusException(BAD_REQUEST);
        try {JsonNode n=JSON.readTree(body);if(n==null||!n.isObject())throw new IllegalArgumentException();Set<String> fields=new HashSet<>();n.fieldNames().forEachRemaining(fields::add);if(!allowed.containsAll(fields)||!fields.containsAll(required))throw new IllegalArgumentException();return n;}
        catch(Exception ex){throw new ResponseStatusException(BAD_REQUEST,"Invalid preview request");}
    }
    public List<Plan> plans(String subject){authorize(subject);return data.plans();}
    public State create(String subject,String body) {
        authorize(subject);JsonNode n=request(body,Set.of("planId","durationSeconds"),Set.of("planId"));
        String pid=n.path("planId").asText();if(!data.ids().containsKey(pid))throw new ResponseStatusException(BAD_REQUEST,"Unknown GD plan");
        Integer duration=null;
        if(n.hasNonNull("durationSeconds")){if(!n.path("durationSeconds").isIntegralNumber()||!n.path("durationSeconds").canConvertToInt())throw new ResponseStatusException(BAD_REQUEST);duration=n.path("durationSeconds").asInt();if(duration<60||duration>Math.min(10800,limits.retentionSeconds()))throw new ResponseStatusException(BAD_REQUEST,"Invalid review duration");}
        synchronized(sessions){Instant now=clock.instant();sessions.entrySet().removeIf(e->!now.isBefore(e.getValue().retention));for(Session existing:sessions.values()){synchronized(existing){expire(existing);}}if(sessions.size()>=limits.total()||sessions.values().stream().filter(s->s.owner.equals(subject)&&s.result==null).count()>=limits.perUser())throw new ResponseStatusException(TOO_MANY_REQUESTS,"Preview capacity");Session s=new Session(subject,pid,now,duration,limits.retentionSeconds());sessions.put(s.id,s);return stateOf(s);}
    }
    private Session owned(String subject,String id) {
        Session s=sessions.get(id);if(s==null||!s.owner.equals(subject))throw new ResponseStatusException(NOT_FOUND);
        if(!clock.instant().isBefore(s.retention)){sessions.remove(id,s);throw new ResponseStatusException(GONE,"Temporary review expired");}return s;
    }
    private void expire(Session s){if(s.result==null&&s.deadline!=null&&!clock.instant().isBefore(s.deadline))close(s,"EXPIRED");}
    private State stateOf(Session s){return new State(s.id,s.plan,s.result==null?"OPEN":s.result.status(),s.created,s.deadline,s.retention,clock.instant(),data.ids().get(s.plan).stream().map(q->data.questions().get(q).question()).toList(),Map.copyOf(s.selections),Set.copyOf(s.marked));}
    public State state(String subject,String id){authorize(subject);Session s=owned(subject,id);synchronized(s){expire(s);return stateOf(s);}}
    public State save(String subject,String id,String qid,String body) {
        authorize(subject);JsonNode n=request(body,Set.of("selectedOptionId","markedForReview"),Set.of("selectedOptionId","markedForReview"));Session s=owned(subject,id);
        synchronized(s){expire(s);if(s.result!=null)throw new ResponseStatusException(CONFLICT,"Review closed");if(!data.ids().get(s.plan).contains(qid))throw new ResponseStatusException(BAD_REQUEST,"Question not in review");if(!n.path("markedForReview").isBoolean()||(!n.path("selectedOptionId").isNull()&&!n.path("selectedOptionId").isTextual()))throw new ResponseStatusException(BAD_REQUEST);
            String selected=n.path("selectedOptionId").isNull()?null:n.path("selectedOptionId").asText();if(selected!=null&&data.questions().get(qid).question().options().stream().noneMatch(o->o.id().equals(selected)))throw new ResponseStatusException(BAD_REQUEST,"Unknown option");if(selected==null)s.selections.remove(qid);else s.selections.put(qid,selected);if(n.path("markedForReview").asBoolean())s.marked.add(qid);else s.marked.remove(qid);return stateOf(s);}
    }
    private Result close(Session s,String status){
        if(s.result!=null)return s.result;
        List<Item> items=new ArrayList<>();Map<String,Counts> counts=new HashMap<>();
        for(String id:data.ids().get(s.plan)){Draft d=data.questions().get(id);String selected=s.selections.get(id);items.add(new Item(id,selected,d.key(),selected==null?"UNANSWERED":selected.equals(d.key())?"MATCHES_DRAFT_KEY":"DIFFERS_FROM_DRAFT_KEY",d.explanations(),d.pending()));Counts old=counts.getOrDefault(d.question().subject(),new Counts(0,0));counts.put(d.question().subject(),new Counts(old.answered()+(selected==null?0:1),old.unanswered()+(selected==null?1:0)));}
        s.result=new Result(s.id,s.plan,status,clock.instant(),List.copyOf(items),Map.copyOf(counts));return s.result;
    }
    public Result finish(String subject,String id,String body){authorize(subject);request(body==null||body.isBlank()?"{}":body,Set.of(),Set.of());Session s=owned(subject,id);synchronized(s){expire(s);return close(s,"FINALIZED");}}
    public Result result(String subject,String id){authorize(subject);Session s=owned(subject,id);synchronized(s){expire(s);if(s.result==null)throw new ResponseStatusException(CONFLICT,"Finalize before review");return s.result;}}
}
