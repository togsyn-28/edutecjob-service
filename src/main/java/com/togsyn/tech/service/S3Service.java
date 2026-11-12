package com.togsyn.tech.service;

import com.togsyn.tech.exception.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.time.Duration;

import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class S3Service {

    private static final Logger logger = LoggerFactory.getLogger(S3Service.class);

    @Value("${aws.s3.bucket-name}")
    private String bucketName;
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private static final long MAX_RESUME_SIZE_BYTES = 2 * 1024 * 1024; // 2MB, matches frontend copy
    private static final Set<String> ALLOWED_RESUME_TYPES = Set.of("application/pdf", "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    private static final long MAX_PROFILE_PHOTO_SIZE_BYTES = 20 * 1024; // 20KB, matches controller-level check
    private static final Set<String> ALLOWED_PROFILE_PHOTO_TYPES = Set.of("image/jpeg", "image/png");

    public String uploadResume(MultipartFile file, String userId) throws IOException {
        if (file.isEmpty()) {
            throw new InvalidRequestException("Resume file is empty");
        }
        if (file.getSize() > MAX_RESUME_SIZE_BYTES) {
            throw new InvalidRequestException("Resume file exceeds the 2MB size limit");
        }
        String contentType = file.getContentType();
        if (!ALLOWED_RESUME_TYPES.contains(contentType)) {
            throw new InvalidRequestException("Resume must be a PDF, DOC, or DOCX file");
        }
        String extension = resolveResumeExtension(contentType);
        String key = String.format("resumes/%s/%s.%s", userId, UUID.randomUUID(), extension);
        PutObjectRequest request = PutObjectRequest.builder().bucket(bucketName).key(key).contentType(file.getContentType()).build();
        s3Client.putObject(request, RequestBody.fromBytes(file.getBytes()));
        return key;
    }

    public String generatePublicLink(String key) {
        return String.format("https://%s.s3.ap-south-1.amazonaws.com/%s", bucketName, key);
    }

    public String generateFileUrl(String key) {
        return String.format("https://%s.s3.ap-south-1.amazonaws.com/%s", bucketName, key);
    }

    private String resolveResumeExtension(String contentType) {
        return switch (contentType) {
            case "application/pdf" -> "pdf";
            case "application/msword" -> "doc";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx";
            default -> throw new InvalidRequestException("Resume must be a PDF, DOC, or DOCX file");
        };
    }

    public String generatePresignedUrl(String key) {
        GetObjectRequest getObjectRequest = GetObjectRequest.builder().bucket(bucketName).key(key).build();
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder().signatureDuration(Duration.ofMinutes(15)).getObjectRequest(getObjectRequest).build();
        PresignedGetObjectRequest presignedRequest = s3Presigner.presignGetObject(presignRequest);
        return presignedRequest.url().toString();
    }

    public String uploadProfilePhoto(MultipartFile file, String userId) throws IOException {
        if (file.isEmpty()) {
            throw new InvalidRequestException("Profile photo is empty");
        }
        if (file.getSize() > MAX_PROFILE_PHOTO_SIZE_BYTES) {
            throw new InvalidRequestException("Profile photo must be less than 20 KB.");
        }
        String contentType = file.getContentType();
        if (!ALLOWED_PROFILE_PHOTO_TYPES.contains(contentType)) {
            throw new InvalidRequestException("Only JPG and PNG images are allowed.");
        }
        String extension = "image/png".equals(contentType) ? "png" : "jpg";
        String key = String.format("profile-photos/%s/%s.%s", userId, UUID.randomUUID(), extension);
        PutObjectRequest request = PutObjectRequest.builder().bucket(bucketName).key(key).contentType(file.getContentType()).build();
        s3Client.putObject(request, RequestBody.fromBytes(file.getBytes()));
        return key;
    }

    public void deleteObject(String key) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucketName).key(key).build());
        } catch (Exception ex) {
            logger.warn("Failed to delete stale S3 object key:{}", key, ex);
        }
    }
}