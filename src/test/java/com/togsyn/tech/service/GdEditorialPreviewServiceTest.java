package com.togsyn.tech.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.GdEditorialPreviewDTOs.*;
import com.togsyn.tech.dto.UserDetailsDTO;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GdEditorialPreviewServiceTest {
    static class Time extends Clock {
        Instant now=Instant.parse("2026-11-11T00:00:00Z");
        public ZoneId getZone(){return ZoneOffset.UTC;}public Clock withZone(ZoneId z){return this;}public Instant instant(){return now;}
    }
    Time time;UserQueryService users;GdEditorialPreviewService service;AtomicBoolean valid;
    public static GdEditorialPreviewService.Dataset fixture() {
        Map<String,GdEditorialPreviewService.Draft> questions=new HashMap<>();List<String> ids=new ArrayList<>();
        Map<String,Integer> counts=Map.of("GK",15,"GENERAL_SCIENCE",15,"MATHS",15,"LOGICAL_REASONING",5);
        for(String subject:List.of("GK","GENERAL_SCIENCE","MATHS","LOGICAL_REASONING"))for(int i=0;i<counts.get(subject);i++) {
            String id=subject+i;ids.add(id);var q=new Question(id,subject,Map.of("en","<script>text</script>","te","ప్రశ్న"),List.of(new Option("A",Map.of("en","one","te","ఒకటి")),new Option("B",Map.of("en","two","te","రెండు")),new Option("C",Map.of("en","three","te","మూడు")),new Option("D",Map.of("en","four","te","నాలుగు"))));
            questions.put(id,new GdEditorialPreviewService.Draft(q,"B",Map.of("en",List.of("draft explanation"),"te",List.of("వివరణ")),List.of("EDUCATOR","TELUGU")));
        }
        List<Plan> plans=new ArrayList<>();Map<String,List<String>> planIds=new HashMap<>();for(int i=1;i<=20;i++){String id="PLAN"+i;plans.add(new Plan(id,"synthetic-fingerprint-"+i,50,counts,"DRAFT_UNAPPROVED_UNSCORED"));planIds.put(id,List.copyOf(ids));}
        return new GdEditorialPreviewService.Dataset(List.copyOf(plans),Map.copyOf(planIds),Map.copyOf(questions));
    }
    public static UserDetailsDTO admin(String sub) {var u=new UserDetailsDTO();u.setUserId(sub);u.setRoles(List.of("role_admin"));u.setActive(true);return u;}
    @BeforeEach void setup(){time=new Time();users=mock(UserQueryService.class);when(users.getUserByUserId("admin")).thenReturn(admin("admin"));when(users.getUserByUserId("other")).thenReturn(admin("other"));valid=new AtomicBoolean(true);service=new GdEditorialPreviewService(fixture(),users,time,new GdEditorialPreviewService.Limits(50,5,14400),()->{if(!valid.get())throw new IllegalStateException();});}
    State open(){return service.create("admin","{\"planId\":\"PLAN1\"}");}
    void status(int expected,Runnable action){assertEquals(expected,assertThrows(ResponseStatusException.class,action::run).getStatusCode().value());}
    @Test void twentyPlansAndSubjectCounts(){assertEquals(20,service.plans("admin").size());for(var p:service.plans("admin")){assertEquals(50,p.questionCount());assertEquals(Map.of("GK",15,"GENERAL_SCIENCE",15,"MATHS",15,"LOGICAL_REASONING",5),p.subjects());}}
    @Test void anonymousDenied(){status(401,()->service.plans(null));}
    @Test void studentDenied(){var u=admin("student");u.setRoles(List.of("role_student"));when(users.getUserByUserId("student")).thenReturn(u);status(403,()->service.plans("student"));}
    @Test void lookupFailureDenied(){when(users.getUserByUserId("broken")).thenThrow(new IllegalStateException());status(403,()->service.plans("broken"));}
    @Test void inactiveAdminDenied(){var u=admin("admin");u.setActive(false);when(users.getUserByUserId("admin")).thenReturn(u);status(403,()->service.plans("admin"));}
    @Test void roleRevocationOnExistingSession(){var s=open();when(users.getUserByUserId("admin")).thenReturn(null);status(403,()->service.state("admin",s.reviewId()));}
    @Test void crossOwnerReadAndMutationDenied(){var s=open();status(404,()->service.state("other",s.reviewId()));status(404,()->service.finish("other",s.reviewId(),null));status(404,()->service.save("other",s.reviewId(),"GK0","{\"selectedOptionId\":\"B\",\"markedForReview\":false}"));status(404,()->service.result("other",s.reviewId()));}
    @Test void openStateContainsNoKeyOrExplanation() throws Exception {String json=new ObjectMapper().findAndRegisterModules().writeValueAsString(open());assertFalse(json.contains("draftOptionId"));assertFalse(json.contains("explanations"));assertFalse(json.contains("correctOptionId"));assertFalse(json.contains("score"));}
    @Test void bilingualAndSafeRawText(){var q=open().questions().getFirst();assertTrue(q.prompt().containsKey("te"));assertEquals("<script>text</script>",q.prompt().get("en"));}
    @Test void resultBeforeFinalizeDenied(){var s=open();status(409,()->service.result("admin",s.reviewId()));}
    @Test void unknownPlanDenied(){status(400,()->service.create("admin","{\"planId\":\"TECHNICAL\"}"));}
    @Test void keyInjectionRejected(){status(400,()->service.create("admin","{\"planId\":\"PLAN1\",\"score\":50}"));}
    @Test void duplicateJsonAndTrailingRejected(){status(400,()->service.create("admin","{\"planId\":\"PLAN1\",\"planId\":\"PLAN2\"}"));status(400,()->service.create("admin","{\"planId\":\"PLAN1\"} {}"));}
    @Test void oversizedBodyDenied(){status(400,()->service.create("admin"," ".repeat(4097)));}
    @Test void saveClearAndReviewFlag(){var s=open();var saved=service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":\"B\",\"markedForReview\":true}");assertEquals("B",saved.selections().get("GK0"));assertTrue(saved.markedForReview().contains("GK0"));var clear=service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":null,\"markedForReview\":false}");assertTrue(clear.selections().isEmpty());assertTrue(clear.markedForReview().isEmpty());}
    @Test void foreignQuestionAndOptionDenied(){var s=open();status(400,()->service.save("admin",s.reviewId(),"foreign","{\"selectedOptionId\":null,\"markedForReview\":false}"));status(400,()->service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":\"X\",\"markedForReview\":false}"));}
    @Test void absentAndUnknownSaveFieldsDenied(){var s=open();status(400,()->service.save("admin",s.reviewId(),"GK0","{}"));status(400,()->service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":\"A\",\"markedForReview\":false,\"correctOptionId\":\"A\"}"));}
    @Test void submissionIsUnscoredImmutableAndIdempotent(){var s=open();service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":\"B\",\"markedForReview\":false}");Result r=service.finish("admin",s.reviewId(),null);assertSame(r,service.finish("admin",s.reviewId(),"{}"));assertEquals("MATCHES_DRAFT_KEY",r.items().getFirst().comparison());assertEquals(1,r.subjects().get("GK").answered());assertThrows(UnsupportedOperationException.class,()->r.items().clear());status(409,()->service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":null,\"markedForReview\":false}"));}
    @Test void mismatchIsDraftComparisonNotGrade(){var s=open();service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":\"A\",\"markedForReview\":false}");assertEquals("DIFFERS_FROM_DRAFT_KEY",service.finish("admin",s.reviewId(),null).items().getFirst().comparison());}
    @Test void deadlineFreezesAtBoundary(){var s=service.create("admin","{\"planId\":\"PLAN1\",\"durationSeconds\":60}");time.now=time.now.plusSeconds(60);status(409,()->service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":\"A\",\"markedForReview\":false}"));assertEquals("EXPIRED",service.result("admin",s.reviewId()).status());}
    @Test void untimedDefaultAndResume(){var s=open();assertNull(s.deadline());assertEquals(s.reviewId(),service.state("admin",s.reviewId()).reviewId());}
    @Test void invalidDurationRejected(){for(String n:List.of("0","-1","59","10801","1.5","9999999999999","\"60\""))status(400,()->service.create("admin","{\"planId\":\"PLAN1\",\"durationSeconds\":"+n+"}"));}
    @Test void capacityAndTtl(){for(int i=0;i<5;i++)open();status(429,this::open);time.now=time.now.plusSeconds(14401);assertNotNull(open());}
    @Test void allTwentyVersionsCanBeReviewedSequentiallyByOneAdmin(){for(int i=1;i<=20;i++){var review=service.create("admin","{\"planId\":\"PLAN"+i+"\"}");assertEquals(50,review.questions().size());service.finish("admin",review.reviewId(),null);}}
    @Test void expiredOpenSessionsReleaseCapacity(){for(int i=0;i<5;i++)service.create("admin","{\"planId\":\"PLAN1\",\"durationSeconds\":60}");time.now=time.now.plusSeconds(61);assertNotNull(open());}
    @Test void retainedSessionExpires(){var s=open();time.now=time.now.plusSeconds(14400);status(410,()->service.state("admin",s.reviewId()));}
    @Test void integrityFailureLatches(){open();valid.set(false);status(503,()->service.plans("admin"));valid.set(true);status(503,()->service.plans("admin"));}
    @Test void concurrentFinalizationReturnsSameResult() throws Exception {var s=open();try(var executor=Executors.newFixedThreadPool(2)){var a=executor.submit(()->service.finish("admin",s.reviewId(),null));var b=executor.submit(()->service.finish("admin",s.reviewId(),null));assertSame(a.get(),b.get());}}
    @Test void racingSaveNeverMutatesClosedResult() throws Exception {var s=open();try(var executor=Executors.newFixedThreadPool(2)){var save=executor.submit(()->{try{service.save("admin",s.reviewId(),"GK0","{\"selectedOptionId\":\"B\",\"markedForReview\":false}");}catch(ResponseStatusException e){assertEquals(409,e.getStatusCode().value());}});var finish=executor.submit(()->service.finish("admin",s.reviewId(),null));save.get();var result=finish.get();assertSame(result,service.result("admin",s.reviewId()));assertEquals(result.items().getFirst().selectedOptionId(),service.state("admin",s.reviewId()).selections().get("GK0"));}}
    @Test void finalizeRejectsClientScore(){var s=open();status(400,()->service.finish("admin",s.reviewId(),"{\"score\":99}"));}
    @Test void recordAndPinValidationFailClosed() throws Exception {ObjectMapper m=new ObjectMapper();assertThrows(IllegalArgumentException.class,()->GdEditorialPreviewService.validateDocuments(m.readTree("{}"),m.readTree("{}")));}
    @Test void limitsBoundMemory(){assertThrows(IllegalArgumentException.class,()->new GdEditorialPreviewService.Limits(1000,5,60));}
    @Test void pinnedReadRejectsChangedAndSymlink(@org.junit.jupiter.api.io.TempDir Path tmp) throws Exception {var f=tmp.resolve("x");Files.writeString(f,"changed");assertThrows(IllegalStateException.class,()->GdEditorialPreviewService.readPinned(f,"0".repeat(64)));var link=tmp.resolve("link");Files.createSymbolicLink(link,f);assertThrows(IllegalStateException.class,()->GdEditorialPreviewService.readPinned(link,"0".repeat(64)));}
}
