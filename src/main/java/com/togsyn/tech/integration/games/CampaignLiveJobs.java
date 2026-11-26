package com.togsyn.tech.integration.games;

import com.togsyn.tech.entity.UserNotification;
import com.togsyn.tech.repo.NotificationRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.utility.Constants;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@ConditionalOnProperty(name = "games.campaign.live.enabled", havingValue = "true")
class CampaignLiveJobs {
    record Job(LocalDate day, String channel, String key, String caption, String state,
               String container, int checks, int attempts, Instant lease) {}
    record View(String day, String channel, String state, String reason, String mediaId, int attempts) {}
    record Request(String day, String channel, String key, String caption, boolean scheduled) {}

    private final JdbcTemplate db;
    private final ObjectProvider<CampaignMedia> assets;
    private final CampaignMetaCredentials identity;
    private final NotificationRepository notifications;
    private final UserDetailsRepository users;
    private final String alertSubject;
    private final CampaignGraph graph;
    @Value("${games.campaign.native.enabled:false}")
    private boolean nativeEnabled;
    @Value("${games.campaign.native.automatic-authorized:false}")
    private boolean automaticAuthorized;
    private static final String NATIVE_ACTIVE = """
            (j.native_mode IS NULL OR EXISTS(SELECT 1 FROM games_native_settings n
              WHERE n.singleton AND NOT n.paused AND n.mode=j.native_mode
                AND (n.mode<>'automatic' OR %s)
                AND EXISTS (SELECT 1 FROM games_campaign_schedule s WHERE s.singleton AND NOT s.paused)))
            """;

    @org.springframework.beans.factory.annotation.Autowired
    CampaignLiveJobs(JdbcTemplate db, ObjectProvider<CampaignMedia> assets, CampaignMetaCredentials identity,
                     NotificationRepository notifications, UserDetailsRepository users,
                     @Value("${games.campaign.alert.admin.subject:}") String alertSubject) {
        this(db, assets, identity, notifications, users, alertSubject, new CampaignGraph());
    }

    CampaignLiveJobs(JdbcTemplate db, ObjectProvider<CampaignMedia> assets, CampaignMetaCredentials identity,
                     NotificationRepository notifications, UserDetailsRepository users, String alertSubject, CampaignGraph graph) {
        this.db = db; this.assets = assets; this.identity = identity; this.notifications = notifications;
        this.users = users; this.alertSubject = alertSubject; this.graph = graph;
    }

    List<View> history() {
        return db.query("""
                SELECT day, channel, state, reason, media_id, attempts FROM games_campaign_live
                ORDER BY day DESC, channel LIMIT 100
                """, (rs, n) -> new View(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getInt(6)));
    }

    void enqueue(Request request) {
        if (assets.getIfAvailable() == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        String channel = request.channel();
        if (channel == null || !java.util.Set.of("feed", "story", "reel").contains(channel) || !CampaignMedia.validKey(request.key())
                || !request.key().startsWith("instagram-games/" + channel + "/")
                || !request.key().endsWith("reel".equals(channel) ? ".mp4" : ".jpg")
                || request.caption() == null || request.caption().length() > 2200)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        LocalDate day;
        try { day = LocalDate.parse(request.day()); }
        catch (RuntimeException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST); }
        if (day.getYear() < 2026 || day.getYear() > 2099) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        Instant due = Instant.now();
        if (request.scheduled()) {
            due = db.queryForObject("""
                    SELECT zone, CASE ? WHEN 'feed' THEN feed WHEN 'story' THEN story ELSE reel END
                    FROM games_campaign_schedule WHERE singleton
                    """, (rs, i) -> day.atTime(LocalTime.parse(rs.getString(2))).atZone(ZoneId.of(rs.getString(1))).toInstant(), channel);
            if (due == null || due.isBefore(Instant.now())) {
                Boolean retry = db.queryForObject("""
                        SELECT exists(SELECT 1 FROM games_campaign_live
                          WHERE day=? AND channel=? AND scheduled AND state='failed')
                        """, Boolean.class, day, channel);
                if (!Boolean.TRUE.equals(retry))
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scheduled time has passed");
                due = Instant.now();
            }
        }
        // Retry only a known pre-submit failure, preserving the original operation.
        int changed = db.update("""
                INSERT INTO games_campaign_live(day, channel, asset_key, caption, scheduled, state, attempts, next_at)
                VALUES (?, ?, ?, ?, ?, 'queued', 1, ?)
                ON CONFLICT (day, channel) DO UPDATE SET state='queued', attempts=games_campaign_live.attempts+1,
                    checks=0, container_id=NULL, reason=NULL, next_at=EXCLUDED.next_at
                WHERE games_campaign_live.state='failed' AND games_campaign_live.attempts<3
                    AND games_campaign_live.asset_key=EXCLUDED.asset_key AND games_campaign_live.caption=EXCLUDED.caption
                    AND games_campaign_live.scheduled=EXCLUDED.scheduled
                """, day, channel, request.key(), request.caption(), request.scheduled(), Timestamp.from(due));
        if (changed != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "Publication already claimed or retry blocked");
    }

    CampaignGraph.Engagement engagement(String mediaId) {
        try { return graph.engagement(mediaId,identity.token()); }
        catch (CampaignGraph.Failure failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,failure.code);
        }
    }

    String eligibility() {
        try {
            graph.check(identity.account(), identity.appId(), identity.appSecret(), identity.token());
            return "eligible";
        } catch (CampaignGraph.Failure failure) {
            return failure.code;
        } catch (RuntimeException failure) {
            return "eligibility_unavailable";
        }
    }

    void enqueueNative(LocalDate day, String channel, String key, String caption, Instant due, String mode) {
        if (!nativeEnabled || !due.isAfter(Instant.now()) || !CampaignMedia.validKey(key)
                || !key.startsWith("instagram-games/" + channel + "/") || caption.length() > 2200)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Native publication is unavailable");
        int changed=db.update("""
                INSERT INTO games_campaign_live(day,channel,asset_key,caption,scheduled,state,attempts,next_at,native_mode)
                SELECT p.day,p.channel,?,?,true,'queued',1,?,n.mode
                FROM games_native_post p JOIN games_native_settings n ON n.singleton
                JOIN games_campaign_schedule s ON s.singleton
                WHERE p.day=? AND p.channel=? AND n.mode=? AND NOT n.paused AND NOT s.paused
                  AND ((n.mode='approval' AND p.approved) OR (n.mode='automatic' AND ?))
                  AND ((p.day + CASE p.channel WHEN 'feed' THEN s.feed::time
                        WHEN 'story' THEN s.story::time ELSE s.reel::time END) AT TIME ZONE s.zone) = ?
                ON CONFLICT DO NOTHING
                """,key,caption,Timestamp.from(due),day,channel,mode,automaticAuthorized,Timestamp.from(due));
        if(changed!=1) throw new ResponseStatusException(HttpStatus.CONFLICT,"Slot unavailable or paused");
    }

    @Scheduled(fixedDelay = 10000)
    void tick() {
        db.query("""
                WITH picked AS (
                  SELECT j.day,j.channel FROM games_campaign_live j
                  CROSS JOIN games_campaign_schedule s
                  WHERE s.singleton AND j.next_at<=now() AND j.lease_until<=now()
                    AND j.state IN ('queued','processing','submitting')
                    AND (NOT j.scheduled OR NOT s.paused OR j.state='submitting')
                    AND (j.state='submitting' OR %s)
                  ORDER BY j.next_at,j.day,j.channel LIMIT 1 FOR UPDATE OF j SKIP LOCKED
                )
                UPDATE games_campaign_live j SET lease_until=now()+interval '2 minutes'
                FROM picked p WHERE j.day=p.day AND j.channel=p.channel
                RETURNING j.day,j.channel,j.asset_key,j.caption,j.state,j.container_id,j.checks,j.attempts,j.lease_until
                """.formatted(nativeEnabled ? NATIVE_ACTIVE.formatted(automaticAuthorized) : "(to_jsonb(j)->>'native_mode') IS NULL"), (rs, i) -> new Job(rs.getObject(1, LocalDate.class), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getString(6), rs.getInt(7), rs.getInt(8), rs.getTimestamp(9).toInstant()))
                .forEach(this::process);
    }

    private void process(Job job) {
        try {
            String token = identity.token();
            switch (job.state()) {
                case "queued" -> {
                    graph.check(identity.account(), identity.appId(), identity.appSecret(), token);
                    CampaignMedia media = assets.getIfAvailable();
                    if (media == null) throw new CampaignGraph.Failure("asset_unavailable", 0);
                    String container = graph.create(identity.account(), job.channel(), media.fetchUrl(job.key()), job.caption(), token);
                    update(job, "processing", container, null, null, 30);
                }
                case "processing" -> {
                    String status = graph.status(job.container(), token);
                    if ("FINISHED".equals(status)) {
                        // The durable intent is recorded before the only publish request.
                        // A crashed worker or ambiguous response is reconciled by status, never replayed.
                        int changed = db.update("""
                                UPDATE games_campaign_live j SET state='submitting',checks=0
                                WHERE day=? AND channel=? AND state='processing' AND lease_until=? AND %s
                                """.formatted(nativeEnabled ? NATIVE_ACTIVE.formatted(automaticAuthorized) : "(to_jsonb(j)->>'native_mode') IS NULL"), job.day(), job.channel(), Timestamp.from(job.lease()));
                        if (changed == 1) {
                            try {
                                String id = graph.publish(identity.account(), job.container(), token);
                                update(job, "published", job.container(), id, null, 0);
                            } catch (CampaignGraph.Failure e) {
                                update(job, "submitting", job.container(), null, e.code, Math.max(60, e.retrySeconds));
                            }
                        }
                    } else if ("PUBLISHED".equals(status)) update(job, "published", job.container(), null, null, 0);
                    else if ("IN_PROGRESS".equals(status) && job.checks()<12) update(job, "processing", job.container(), null, null, 60);
                    else fail(job, "failed", "container_not_ready");
                }
                case "submitting" -> {
                    String status = graph.status(job.container(), token);
                    if ("PUBLISHED".equals(status)) update(job, "published", job.container(), null, null, 0);
                    else if (job.checks()<5 && !java.util.Set.of("ERROR","EXPIRED").contains(status))
                        update(job, "submitting", job.container(), null, "awaiting_reconciliation", 60);
                    else fail(job, "needs_review", "publish_not_confirmed");
                }
                default -> throw new IllegalStateException("Unexpected job state");
            }
        } catch (CampaignGraph.Failure e) {
            if (e.retrySeconds>0 && job.checks()<5)
                update(job, job.state(), job.container(), null, e.code, e.retrySeconds);
            else fail(job, "submitting".equals(job.state()) ? "needs_review" : "failed", e.code);
        } catch (RuntimeException e) {
            // Preserve durable submit intent even when a local failure occurs after dispatch.
            String state = db.queryForObject("SELECT state FROM games_campaign_live WHERE day=? AND channel=?",
                    String.class, job.day(), job.channel());
            fail(job, "submitting".equals(state) ? "needs_review" : "failed", "campaign_worker_error");
        }
    }

    private int update(Job j, String state, String container, String id, String reason, int delay) {
        return db.update("""
                UPDATE games_campaign_live SET state=?,container_id=?,media_id=?,reason=?,next_at=now()+make_interval(secs=>?),
                    checks=checks+1,lease_until='-infinity' WHERE day=? AND channel=? AND lease_until=?
                """, state, container, id, reason, delay, j.day(), j.channel(), Timestamp.from(j.lease()));
    }

    private void fail(Job job, String state, String reason) {
        if (update(job, state, job.container(), null, reason, 0) == 1) alert(job.day(), job.channel(), reason);
    }

    void alert(LocalDate day, String channel, String reason) {
        if (alertSubject.isBlank()) return;
        try {
            var user = users.findByUserId(alertSubject);
            if (user == null || !Boolean.TRUE.equals(user.getActive()) || !users.isAdmin(user.getId())) return;
            var alert = new UserNotification();
            alert.setReceiver(user);
            alert.setFlag(Constants.NOTIFICATION_FLAG_UNREAD);
            alert.setMessage("Instagram campaign " + day + " " + channel + ": " + reason);
            notifications.save(alert);
        } catch (RuntimeException e) {
            // The durable publication state remains the source of truth if alerts are unavailable.
        }
    }
}
