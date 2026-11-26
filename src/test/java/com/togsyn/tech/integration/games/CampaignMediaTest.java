package com.togsyn.tech.integration.games;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

class CampaignMediaTest {
    @Test
    void validatesActualFormatSizeAndChannel() throws Exception {
        var stream = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1080,1350,BufferedImage.TYPE_INT_RGB), "jpeg", stream);
        var jpeg = stream.toByteArray();
        assertThat(CampaignMedia.verify("feed","image/jpeg",jpeg)).isEqualTo(".jpg");
        assertThatThrownBy(() -> CampaignMedia.verify("story","image/jpeg",jpeg)).hasMessageContaining("415");
        assertThatThrownBy(() -> CampaignMedia.verify("feed","image/jpeg",new byte[20])).hasMessageContaining("415");
        assertThatThrownBy(() -> CampaignMedia.verify("reel","video/mp4",new byte[64])).hasMessageContaining("415");
    }

    @Test
    void acceptsTheExportedPortraitH264Reel() throws Exception {
        var path = java.nio.file.Path.of("../../frontend/edutecjob-ui/exports/daily-games/edutecjob-2026-11-27-reel.mp4");
        // A tiny bounded BMFF fixture checks the structural validation when the sibling export is absent.
        if (java.nio.file.Files.isRegularFile(path)) {
            assertThat(CampaignMedia.verify("reel","video/mp4",java.nio.file.Files.readAllBytes(path))).isEqualTo(".mp4");
            return;
        }
        var buffer = java.nio.ByteBuffer.allocate(118);
        buffer.putInt(16).putInt(0x66747970).putLong(0);
        buffer.putInt(94).putInt(0x6d6f6f76).putInt(86).putInt(0x61766331);
        buffer.position(56);
        buffer.putShort((short)1080).putShort((short)1920);
        buffer.position(110).putInt(8).putInt(0x6d646174);
        assertThat(CampaignMedia.verify("reel","video/mp4",buffer.array())).isEqualTo(".mp4");
    }

    @Test
    void identicalUploadIsConditionalAndUsesSamePrivateDigestKey() throws Exception {
        var stream = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1080,1080,BufferedImage.TYPE_INT_RGB), "png", stream);
        var png = stream.toByteArray();
        S3Client s3 = mock(S3Client.class);
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build())
                .thenThrow(S3Exception.builder().statusCode(412).build());
        CampaignMedia media = new CampaignMedia(s3, mock(S3Presigner.class), "fixture-media", 120);
        var first = media.put("result","image/png",png);
        assertThat(media.put("result","image/png",png)).isEqualTo(first);
        assertThat(CampaignMedia.validKey(first.key())).isTrue();
        verify(s3,times(2)).putObject(argThat((PutObjectRequest r) -> r.key().equals(first.key())
                && "*".equals(r.ifNoneMatch()) && r.acl() == null && r.serverSideEncryptionAsString().equals("AES256")),
                any(RequestBody.class));
    }
}
