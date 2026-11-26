package com.togsyn.tech.integration.games;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.repo.NotificationRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.*;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;

class NativeCampaignTest {
    @Test
    void allCategoriesGenerateRepeatablyAcrossDifficulties() throws Exception {
        var day=LocalDate.of(2026,12,7);
        var art=new NativePuzzleArt();
        for(String category:NativePuzzle.CATEGORIES) for(String level:NativePuzzle.LEVELS) {
            var p=NativePuzzle.generate(day,category,level,0);
            assertThat(p).isEqualTo(NativePuzzle.generate(day,category,level,0));
            assertThat(p.answer()).isNotBlank();
            assertThat(p.explanation()).isNotBlank();
            assertThat(p.playableUrl()).isEmpty();
            assertThat(CampaignMedia.verify("feed","image/jpeg",art.image(p,1350,false))).isEqualTo(".jpg");
            assertThat(CampaignMedia.verify("story","image/jpeg",art.image(p,1920,true))).isEqualTo(".jpg");
            if(category.equals("hidden-object")) assertThat(p.art().stream().filter(tile->tile==5).count()).isEqualTo(1);
            if(category.equals("spot-difference")) {
                int n=p.art().size()/2;
                assertThat(IntStream.range(0,n).filter(i->!p.art().get(i).equals(p.art().get(i+n))).count()).isEqualTo(1);
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named="GAMES_TEST_FFMPEG",matches="/.+")
    void generatedPuzzleAndAnswerReelsPassProductionMediaValidation() throws Exception {
        var art=new NativePuzzleArt();
        var p=NativePuzzle.generate(LocalDate.of(2026,12,7),"missing-number","hard",0);
        for(boolean solution:List.of(false,true)) {
            byte[] video=art.video(p,solution,System.getenv("GAMES_TEST_FFMPEG"));
            assertThat(CampaignMedia.verify("reel","video/mp4",video)).isEqualTo(".mp4");
        }
    }

    @Test
    void rotationCadenceAndChannelConflictsAreValidated() {
        var day=LocalDate.of(2026,12,7);
        var s=new NativeCampaign.Settings("approval",false,day,2,"rotate",
                List.of("zip","missing-number"),List.of("feed"),"story");
        NativeCampaign.validate(s);
        assertThat(NativeCampaign.preview(s,day).playableUrl()).endsWith("/2026-12-07/zip");
        assertThat(NativeCampaign.preview(s,day.plusDays(1))).isNull();
        assertThat(NativeCampaign.preview(s,day.plusDays(2)).difficulty()).isEqualTo("medium");
        assertThatThrownBy(()->NativeCampaign.validate(new NativeCampaign.Settings("manual",true,day,1,"easy",
                List.of("zip"),List.of("story"),"story"))).hasMessageContaining("400");
    }

    @Test
    @EnabledIfEnvironmentVariable(named="GAMES_TEST_DATABASE",matches="jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/games_campaign_test")
    void automaticPreparationQueuesWithoutApprovalAndWaitsForParentBeforeReveal() throws Exception {
        var db=new JdbcTemplate(new DriverManagerDataSource(System.getenv("GAMES_TEST_DATABASE"),System.getProperty("user.name"),""));
        for(String name:List.of("games-campaign.sql","games-campaign-phase2.sql","games-campaign-native.sql"))
            db.execute(Files.readString(Path.of("scripts",name)));
        db.update("DELETE FROM games_campaign_live");
        db.update("DELETE FROM games_native_post");
        db.update("DELETE FROM games_native_puzzle");
        var first=LocalDateTime.now(ZoneId.of("Asia/Kolkata")).plusMinutes(3);
        var second=first.plusMinutes(2);
        // Keep both slots on the same local calendar day even when the test crosses midnight.
        if (!second.toLocalDate().equals(first.toLocalDate())) {
            first=second.toLocalDate().atStartOfDay().plusMinutes(3);
            second=first.plusMinutes(2);
        }
        var format=java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        db.update("UPDATE games_campaign_schedule SET paused=false,zone='Asia/Kolkata',feed=?,story=? WHERE singleton",
                first.format(format),second.format(format));
        @SuppressWarnings("unchecked") ObjectProvider<CampaignMedia> storage=mock(ObjectProvider.class);
        @SuppressWarnings("unchecked") ObjectProvider<CampaignLiveJobs> provider=mock(ObjectProvider.class);
        var media=mock(CampaignMedia.class);
        when(storage.getIfAvailable()).thenReturn(media);
        when(media.put(anyString(),eq("image/jpeg"),any())).thenAnswer(call->{
            String channel=call.getArgument(0);
            byte[] bytes=call.getArgument(2);
            assertThat(CampaignMedia.verify(channel,"image/jpeg",bytes)).isEqualTo(".jpg");
            return new CampaignMedia.Asset("instagram-games/"+channel+"/"+"b".repeat(64)+".jpg","image/jpeg",bytes.length);
        });
        var graph=mock(CampaignGraph.class);
        var worker=new CampaignLiveJobs(db,storage,mock(CampaignMetaCredentials.class),
                mock(NotificationRepository.class),mock(UserDetailsRepository.class),"",graph);
        ReflectionTestUtils.setField(worker,"nativeEnabled",true);
        ReflectionTestUtils.setField(worker,"automaticAuthorized",true);
        when(provider.getIfAvailable()).thenReturn(worker);
        var campaign=new NativeCampaign(db,new ObjectMapper().findAndRegisterModules(),provider,storage,true,"ffmpeg");
        var day=first.toLocalDate();
        campaign.save(new NativeCampaign.Settings("automatic",false,day,1,"easy",
                List.of("missing-number"),List.of("feed"),"story"));
        campaign.tick();
        campaign.tick();
        assertThat(worker.history()).extracting(CampaignLiveJobs.View::channel).containsExactly("feed");
        assertThat(db.queryForObject("SELECT count(*) FROM games_native_post WHERE approved",Integer.class)).isZero();
        db.update("UPDATE games_campaign_live SET state='published' WHERE channel='feed'");
        campaign.tick();
        assertThat(worker.history()).extracting(CampaignLiveJobs.View::channel).containsExactly("feed","story");
        verify(media,times(1)).put(eq("feed"),anyString(),any());
        verify(media,times(1)).put(eq("story"),anyString(),any());
        verify(graph,never()).publish(any(),any(),any());
        db.update("UPDATE games_campaign_schedule SET paused=true,feed='08:00',story='08:05' WHERE singleton");
        db.update("DELETE FROM games_campaign_live");
    }

    @Test
    @EnabledIfEnvironmentVariable(named="GAMES_TEST_DATABASE",matches="jdbc:postgresql://127\\.0\\.0\\.1:[0-9]+/games_campaign_test")
    void nativeCalendarAndQueueEnforceApprovalPauseAndSingleClaim() throws Exception {
        var db=new JdbcTemplate(new DriverManagerDataSource(System.getenv("GAMES_TEST_DATABASE"),System.getProperty("user.name"),""));
        for(String name:List.of("games-campaign.sql","games-campaign-phase2.sql","games-campaign-native.sql"))
            db.execute(Files.readString(Path.of("scripts",name)));
        db.update("DELETE FROM games_campaign_live");
        db.update("DELETE FROM games_native_post");
        db.update("DELETE FROM games_native_puzzle");
        db.update("UPDATE games_campaign_schedule SET paused=false,feed='08:00',story='08:05' WHERE singleton");
        @SuppressWarnings("unchecked") ObjectProvider<CampaignMedia> storage=mock(ObjectProvider.class);
        @SuppressWarnings("unchecked") ObjectProvider<CampaignLiveJobs> provider=mock(ObjectProvider.class);
        var users=mock(UserDetailsRepository.class);
        var graph=mock(CampaignGraph.class);
        var identity=mock(CampaignMetaCredentials.class);
        var worker=new CampaignLiveJobs(db,storage,identity,mock(NotificationRepository.class),users,"",graph);
        ReflectionTestUtils.setField(worker,"nativeEnabled",true);
        var campaign=new NativeCampaign(db,new ObjectMapper().findAndRegisterModules(),provider,storage,false,"ffmpeg");
        var day=LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1);
        var s=new NativeCampaign.Settings("approval",false,day,1,"easy",List.of("missing-number"),List.of("feed"),"story");
        var controller=new NativeCampaignController(campaign,users);
        assertThatThrownBy(()->controller.dashboard(null,day)).hasMessageContaining("403");
        campaign.save(s);
        campaign.inventory(day);
        assertThat(campaign.dashboard(day).calendar()).hasSize(30);
        assertThat(db.queryForObject("SELECT count(DISTINCT fingerprint) FROM games_native_puzzle",Integer.class)).isEqualTo(30);
        String key="instagram-games/feed/"+"a".repeat(64)+".jpg";
        Instant due=day.atTime(8,0).atZone(ZoneId.of("Asia/Kolkata")).toInstant();
        assertThatThrownBy(()->worker.enqueueNative(day,"feed",key,"fixture",due,"approval")).hasMessageContaining("409");
        campaign.approve(day,"feed");
        worker.enqueueNative(day,"feed",key,"fixture",due,"approval");
        assertThatThrownBy(()->worker.enqueueNative(day,"feed",key,"fixture",due,"approval")).hasMessageContaining("409");
        db.update("UPDATE games_campaign_live SET next_at=now()");
        campaign.pause();
        worker.tick();
        verifyNoInteractions(graph);
        ReflectionTestUtils.setField(worker,"nativeEnabled",false);
        campaign.save(s);
        worker.tick();
        verifyNoInteractions(graph);
        assertThat(worker.history()).singleElement().satisfies(p->assertThat(p.state()).isEqualTo("queued"));
        assertThatThrownBy(()->campaign.save(new NativeCampaign.Settings("automatic",false,day,1,"easy",
                List.of("zip"),List.of("feed"),null))).hasMessageContaining("409");
    }
}
