package com.togsyn.tech.integration.games;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@ConditionalOnProperty(name="games.campaign.native.enabled", havingValue="true")
class NativeCampaign {
    static final List<String> CHANNELS=List.of("feed","story","reel");
    record Settings(String mode, boolean paused, LocalDate startDay, int cadence, String difficulty,
                    List<String> categories, List<String> channels, String revealChannel) {}
    record Schedule(String zone, String feed, String story, String reel, boolean paused) {
        Instant due(LocalDate day, String channel) {
            return day.atTime(LocalTime.parse(switch(channel){case "feed" -> feed; case "story" -> story; default -> reel;}))
                    .atZone(ZoneId.of(zone)).toInstant();
        }
    }
    record Post(LocalDate day, String channel, boolean reveal, boolean approved, String status, String reason, boolean engagementAvailable) {}
    record Day(LocalDate date, NativePuzzle.Puzzle puzzle, List<Post> posts, String caption, String answerCaption) {
        Day(LocalDate date, NativePuzzle.Puzzle puzzle, List<Post> posts) {
            this(date,puzzle,posts,puzzle==null?"":puzzle.caption(false),
                    puzzle==null || puzzle.answer().isBlank()?"":puzzle.caption(true));
        }
    }
    record Dashboard(Settings settings, Schedule schedule, String eligibility, boolean automaticAuthorized,
                     List<String> categories, List<Day> calendar) {}
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final ObjectProvider<CampaignLiveJobs> queue;
    private final ObjectProvider<CampaignMedia> media;
    private final boolean automaticAuthorized;
    private final String ffmpeg;
    private final NativePuzzleArt art=new NativePuzzleArt();
    private final java.util.concurrent.Semaphore previews=new java.util.concurrent.Semaphore(2);

    @org.springframework.beans.factory.annotation.Autowired
    NativeCampaign(JdbcTemplate db,ObjectProvider<CampaignLiveJobs> queue,ObjectProvider<CampaignMedia> media,
                   @Value("${games.campaign.native.automatic-authorized:false}") boolean automaticAuthorized,
                   @Value("${games.campaign.native.ffmpeg:ffmpeg}") String ffmpeg) {
        this(db,new ObjectMapper(),queue,media,automaticAuthorized,ffmpeg);
    }

    NativeCampaign(JdbcTemplate db,ObjectMapper json,ObjectProvider<CampaignLiveJobs> queue,
                   ObjectProvider<CampaignMedia> media,boolean automaticAuthorized,String ffmpeg) {
        this.db=db; this.json=json; this.queue=queue; this.media=media;
        this.automaticAuthorized=automaticAuthorized; this.ffmpeg=ffmpeg;
    }

    static List<String> categories() {
        var result=new ArrayList<>(NativePuzzle.CATEGORIES);
        result.addAll(NativePuzzle.GAMES);
        return List.copyOf(result);
    }

    Settings settings() {
        return db.queryForObject("""
                SELECT mode,paused,start_day,cadence,difficulty,categories,channels,reveal_channel
                FROM games_native_settings WHERE singleton
                """,(r,i)->new Settings(r.getString(1),r.getBoolean(2),r.getObject(3,LocalDate.class),
                r.getInt(4),r.getString(5),Arrays.asList((String[])r.getArray(6).getArray()),
                Arrays.asList((String[])r.getArray(7).getArray()),r.getString(8)));
    }

    private Schedule schedule() {
        return db.queryForObject("SELECT zone,feed,story,reel,paused FROM games_campaign_schedule WHERE singleton",
                (r,i)->new Schedule(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getBoolean(5)));
    }

    @Transactional
    void save(Settings s) {
        validate(s);
        if (!s.paused() && "automatic".equals(s.mode()) && (!automaticAuthorized || !"eligible".equals(eligibility())))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Automatic live authorization or eligibility missing");
        db.update("""
                UPDATE games_native_settings SET mode=?,paused=?,start_day=?,cadence=?,difficulty=?,
                    categories=string_to_array(?,','),channels=string_to_array(?,','),reveal_channel=? WHERE singleton
                """, s.mode(),s.paused(),s.startDay(),s.cadence(),s.difficulty(),String.join(",",s.categories()),
                String.join(",",s.channels()),s.revealChannel());
    }

    void pause() { db.update("UPDATE games_native_settings SET paused=true WHERE singleton"); }

    static void validate(Settings s) {
        if(s==null || s.startDay()==null || s.startDay().getYear()<2026 || s.startDay().getYear()>2099
                || !List.of("manual","approval","automatic").contains(Objects.toString(s.mode(),""))
                || s.cadence()<1 || s.cadence()>7
                || !List.of("rotate","easy","medium","hard").contains(Objects.toString(s.difficulty(),""))
                || !selection(s.categories(),categories()) || !selection(s.channels(),CHANNELS)
                || s.revealChannel()!=null && (!List.of("story","reel").contains(s.revealChannel()) || s.channels().contains(s.revealChannel())))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid content schedule or overlapping channel");
    }

    private static boolean selection(List<String> values,List<String> allowed) {
        return values!=null && !values.isEmpty() && values.stream().allMatch(value->value!=null && allowed.contains(value))
                && new HashSet<>(values).size()==values.size();
    }

    Dashboard dashboard(LocalDate first) {
        Settings settings=settings(); Schedule schedule=schedule();
        return new Dashboard(settings,schedule,eligibility(),automaticAuthorized,categories(),
                first.datesUntil(first.plusDays(30)).map(day->{
                    NativePuzzle.Puzzle p=find(day);
                    return p==null ? new Day(day,preview(settings,day),List.of()) : new Day(day,p,posts(day));
                }).filter(day->day.puzzle()!=null).toList());
    }

    private String eligibility() {
        CampaignLiveJobs worker=queue.getIfAvailable();
        return worker==null || media.getIfAvailable()==null ? "disabled" : worker.eligibility();
    }

    static NativePuzzle.Puzzle preview(Settings s,LocalDate day) {
        long difference=ChronoUnit.DAYS.between(s.startDay(),day);
        if(difference<0 || difference%s.cadence()!=0) return null;
        long slot=difference/s.cadence();
        int category=Math.floorMod(slot,s.categories().size());
        String level="rotate".equals(s.difficulty())?NativePuzzle.LEVELS.get(Math.floorMod(slot,3)):s.difficulty();
        return NativePuzzle.generate(day,s.categories().get(category),level,0);
    }

    NativePuzzle.Puzzle materialize(LocalDate day,Settings settings) {
        NativePuzzle.Puzzle p=find(day);
        if(p!=null) return p;
        p=preview(settings,day);
        if(p==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        for(int attempt=0;attempt<128;attempt++){
            if(attempt>0) p=NativePuzzle.generate(day,p.category(),p.difficulty(),attempt);
            try {
                var hash=MessageDigest.getInstance("SHA-256").digest(p.signature().getBytes(StandardCharsets.UTF_8));
                int created=db.update("""
                        INSERT INTO games_native_puzzle(day,fingerprint,definition) VALUES (?,?,?::jsonb)
                        ON CONFLICT DO NOTHING
                        """,day,HexFormat.of().formatHex(hash),json.writeValueAsString(p));
                if(created==1) return p;
                var concurrent=find(day);
                if(concurrent!=null) return concurrent;
            } catch(java.security.GeneralSecurityException | IOException e) {
                throw new IllegalStateException("Cannot persist native puzzle",e);
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT,"No unique candidate for this day");
    }

    private NativePuzzle.Puzzle find(LocalDate day) {
        return db.query("SELECT definition::text FROM games_native_puzzle WHERE day=?",(r,i)->{
            try { return json.readValue(r.getString(1),NativePuzzle.Puzzle.class); }
            catch(IOException e) { throw new IllegalStateException("Invalid persisted native puzzle",e); }
        },day).stream().findFirst().orElse(null);
    }

    private List<Post> posts(LocalDate day) {
        return db.query("""
                SELECT p.day,p.channel,p.reveal,p.approved,
                  CASE WHEN j.day IS NOT NULL AND j.native_mode IS NULL THEN 'occupied'
                    ELSE COALESCE(j.state,CASE WHEN p.reason IS NULL THEN 'draft' ELSE 'failed' END) END,
                  COALESCE(j.reason,p.reason), j.native_mode IS NOT NULL AND j.state='published'
                    AND j.media_id IS NOT NULL AND p.channel<>'story'
                FROM games_native_post p LEFT JOIN games_campaign_live j USING(day,channel)
                WHERE p.day=? ORDER BY p.channel
                """,(r,i)->new Post(r.getObject(1,LocalDate.class),r.getString(2),r.getBoolean(3),r.getBoolean(4),
                r.getString(5),r.getString(6),r.getBoolean(7)),day);
    }

    CampaignGraph.Engagement engagement(LocalDate day,String channel) {
        var worker=queue.getIfAvailable();
        if(worker==null || !List.of("feed","reel").contains(channel))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        String id=db.query("""
                SELECT j.media_id FROM games_campaign_live j JOIN games_native_post p USING(day,channel)
                WHERE j.day=? AND j.channel=? AND j.native_mode IS NOT NULL AND j.state='published' AND j.media_id IS NOT NULL
                """,(rs,i)->rs.getString(1),day,channel).stream().findFirst()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
        return worker.engagement(id);
    }

    void inventory(LocalDate start) {
        Settings settings=settings();
        start.datesUntil(start.plusDays(30)).filter(day->preview(settings,day)!=null).forEach(day->draft(day,settings));
    }

    private NativePuzzle.Puzzle draft(LocalDate day,Settings s) {
        NativePuzzle.Puzzle p=materialize(day,s);
        for(String channel:s.channels()) insertPost(day,channel,false);
        if(!p.answer().isBlank() && s.revealChannel()!=null) insertPost(day,s.revealChannel(),true);
        return p;
    }

    private void insertPost(LocalDate day,String channel,boolean reveal) {
        db.update("INSERT INTO games_native_post(day,channel,reveal) VALUES (?,?,?) ON CONFLICT DO NOTHING",day,channel,reveal);
    }

    void approve(LocalDate day,String channel) {
        Settings s=settings(); Schedule schedule=schedule();
        if(!"approval".equals(s.mode()) || !CHANNELS.contains(channel) || !schedule.due(day,channel).isAfter(Instant.now()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Approval requires a future slot in approval mode");
        draft(day,s);
        if(db.update("UPDATE games_native_post SET approved=true WHERE day=? AND channel=?",day,channel)!=1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    byte[] asset(LocalDate day,String channel,boolean reveal) throws IOException,InterruptedException {
        if(!CHANNELS.contains(channel)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        NativePuzzle.Puzzle p=find(day);
        if(p==null) p=preview(settings(),day);
        if(p==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if(reveal && p.answer().isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if(!previews.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        try { return render(p,channel,reveal); }
        finally { previews.release(); }
    }

    private byte[] render(NativePuzzle.Puzzle p,String channel,boolean reveal) throws IOException,InterruptedException {
        return "reel".equals(channel)?art.video(p,reveal,ffmpeg):art.image(p,"story".equals(channel)?1920:1350,reveal);
    }

    @Scheduled(fixedDelay=60000)
    void tick() {
        var worker=queue.getIfAvailable();
        var storage=media.getIfAvailable();
        if(worker==null || storage==null) return;
        Settings s=settings(); Schedule schedule=schedule();
        if(s.paused() || schedule.paused() || "manual".equals(s.mode()) || "automatic".equals(s.mode()) && !automaticAuthorized) return;
        Instant now=Instant.now();
        LocalDate today=now.atZone(ZoneId.of(schedule.zone())).toLocalDate();
        for(LocalDate day:List.of(today,today.plusDays(1))) {
            if(preview(s,day)==null && find(day)==null) continue;
            var puzzle=draft(day,s);
            var posts=posts(day);
            for(Post post:posts){
                Instant due=schedule.due(day,post.channel());
                if(!"draft".equals(post.status()) || !due.isAfter(now) || due.isAfter(now.plusSeconds(7200))
                        || "approval".equals(s.mode()) && !post.approved()
                        || post.reveal() && posts.stream().noneMatch(parent->!parent.reveal()
                        && "published".equals(parent.status()))) continue;
                int claimed=db.update("""
                        UPDATE games_native_post SET lease_until=now()+interval '2 minutes',attempts=attempts+1
                        WHERE day=? AND channel=? AND attempts<3 AND lease_until<=now()
                        """,day,post.channel());
                if(claimed!=1) continue;
                try {
                    String status=worker.eligibility();
                    if(!"eligible".equals(status)) {
                        failure(post,worker,status);
                        continue;
                    }
                    byte[] bytes=render(puzzle,post.channel(),post.reveal());
                    String type="reel".equals(post.channel())?"video/mp4":"image/jpeg";
                    String key=storage.put(post.channel(),type,bytes).key();
                    worker.enqueueNative(day,post.channel(),key,puzzle.caption(post.reveal()),due,s.mode());
                } catch(IOException | RuntimeException e) {
                    failure(post,worker,"native_preparation_failed");
                } catch(InterruptedException e) {
                    failure(post,worker,"native_preparation_interrupted");
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private void failure(Post post,CampaignLiveJobs worker,String reason) {
        int terminal=db.update("""
                UPDATE games_native_post SET reason=? WHERE day=? AND channel=? AND attempts=3
                """,reason,post.day(),post.channel());
        if(terminal==1) worker.alert(post.day(),post.channel(),reason);
    }
}
