package com.togsyn.tech.integration.games;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Service
@ConditionalOnProperty(name = "games.campaign.media.enabled", havingValue = "true")
class CampaignMedia {
    static final int MAX_VIDEO = 32 * 1024 * 1024;
    static final int MAX_IMAGE = 4 * 1024 * 1024;
    private final S3Client s3;
    private final S3Presigner signer;
    private final String bucket;
    private final Duration urlLife;

    CampaignMedia(S3Client s3, S3Presigner signer,
                  @Value("${games.campaign.media.bucket}") String bucket,
                  @Value("${games.campaign.media.url.minutes:120}") int minutes) {
        if (!bucket.matches("[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]") || minutes < 30 || minutes > 360) {
            throw new IllegalArgumentException("Invalid games media configuration");
        }
        this.s3 = s3;
        this.signer = signer;
        this.bucket = bucket;
        this.urlLife = Duration.ofMinutes(minutes);
    }

    record Asset(String key, String type, int bytes) {}

    Asset put(String channel, String type, byte[] bytes) {
        String suffix = verify(channel, type, bytes);
        String digest;
        try {
            digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
        String key = "instagram-games/" + channel + "/" + digest + suffix;
        var request = PutObjectRequest.builder().bucket(bucket).key(key).contentType(type)
                .serverSideEncryption("AES256").cacheControl("private, max-age=300").ifNoneMatch("*").build();
        for (int attempt = 1; ; attempt++) {
            try {
                s3.putObject(request, RequestBody.fromBytes(bytes));
                break;
            } catch (S3Exception e) {
                if (e.statusCode() == 412) break; // Identical object won a concurrent write.
                if (e.statusCode() != 409 || attempt >= 3) throw unavailable();
                try { Thread.sleep(100L * attempt); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); throw unavailable(); }
            } catch (RuntimeException e) { throw unavailable(); }
        }
        return new Asset(key, type, bytes.length);
    }

    URI fetchUrl(String key) {
        if (!validKey(key)) throw new IllegalArgumentException("Invalid campaign asset");
        try {
            return signer.presignGetObject(p -> p.signatureDuration(urlLife)
                    .getObjectRequest(r -> r.bucket(bucket).key(key))).url().toURI();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Media URL unavailable");
        }
    }

    static boolean validKey(String key) {
        return key != null && key.matches("instagram-games/(?:feed|story|reel|result)/[a-f0-9]{64}\\.(?:jpg|png|mp4)");
    }

    static String verify(String channel, String type, byte[] data) {
        if (channel == null || !Set.of("feed", "story", "reel", "result").contains(channel) || data == null || data.length == 0) throw invalid();
        if ("reel".equals(channel)) {
            if (!"video/mp4".equals(type) || data.length < 32 || data.length > MAX_VIDEO
                    || !box(data, "ftyp") || !box(data, "moov") || !box(data, "mdat") || !portraitAvc(data)) throw invalid();
            return ".mp4";
        }
        boolean jpeg = "image/jpeg".equals(type);
        boolean png = "image/png".equals(type) && "result".equals(channel);
        if ((!jpeg && !png) || data.length > MAX_IMAGE) throw invalid();
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw invalid();
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                if (!reader.getFormatName().equalsIgnoreCase(jpeg ? "jpeg" : "png") || reader.getWidth(0) != 1080) throw invalid();
                int height = reader.getHeight(0);
                if (height != switch (channel) { case "feed" -> 1350; case "story" -> 1920; default -> 1080; }) throw invalid();
                BufferedImage image = reader.read(0);
                if (image == null) throw invalid();
            } finally { reader.dispose(); }
        } catch (IOException e) {
            throw invalid();
        }
        return jpeg ? ".jpg" : ".png";
    }

    private static boolean box(byte[] data, String name) {
        var buffer = java.nio.ByteBuffer.wrap(data);
        while (buffer.remaining() >= 8) {
            int start = buffer.position();
            long size = Integer.toUnsignedLong(buffer.getInt());
            int tag = buffer.getInt();
            if (size == 1 && buffer.remaining() >= 8) size = buffer.getLong();
            if (size == 0) size = data.length - start;
            if (size < buffer.position() - start || size > data.length - start) return false;
            if (tag == java.nio.ByteBuffer.wrap(name.getBytes(java.nio.charset.StandardCharsets.US_ASCII)).getInt()) return true;
            buffer.position(start + (int) size);
        }
        return false;
    }

    private static boolean portraitAvc(byte[] data) {
        var buffer = java.nio.ByteBuffer.wrap(data);
        // avc1/avc3 visual sample entries declare dimensions at bytes 32–35.
        for (int type = 4; type + 32 < data.length; type++) {
            if (data[type] != 'a' || data[type+1] != 'v' || data[type+2] != 'c'
                    || (data[type+3] != '1' && data[type+3] != '3')) continue;
            int length = buffer.getInt(type - 4);
            if (length >= 86 && length <= data.length - type + 4
                    && buffer.getShort(type+28) == 1080 && buffer.getShort(type+30) == 1920) return true;
        }
        return false;
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Media upload unavailable");
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported campaign media");
    }
}
