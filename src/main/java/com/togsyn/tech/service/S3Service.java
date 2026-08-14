package com.togsyn.tech.service;

import com.togsyn.tech.exception.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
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

    @Value("${aws.s3.bucket-name}")
    private String bucketName;

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private static final long MAX_RESUME_SIZE_BYTES = 2 * 1024 * 1024; // 2MB, matches frontend copy
    private static final Set<String> ALLOWED_RESUME_TYPES = Set.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );



    public String uploadResume(MultipartFile file, String userId)
            throws IOException {
        if (file.isEmpty()) {
            throw new InvalidRequestException("Resume file is empty");
        }

        if (file.getSize() > MAX_RESUME_SIZE_BYTES) {
            throw new InvalidRequestException("Resume file exceeds the 2MB size limit");
        }

        if (!ALLOWED_RESUME_TYPES.contains(file.getContentType())) {
            throw new InvalidRequestException("Resume must be a PDF, DOC, or DOCX file");
        }

        String extension = getExtension(file.getOriginalFilename());

        String key = String.format(
                "resumes/%s/%s.%s",
                userId,
                UUID.randomUUID(),
                extension
        );

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(file.getContentType())
                .build();

        s3Client.putObject(
                request,
                RequestBody.fromBytes(file.getBytes())
        );

        return key;
    }

    public String generatePublicLink(String key) {
        return String.format(
                "https://%s.s3.ap-south-1.amazonaws.com/%s",
                bucketName,
                key
        );
    }

    public String generateFileUrl(String key) {
        return String.format(
                "https://%s.s3.ap-south-1.amazonaws.com/%s",
                bucketName,
                key
        );
    }

    private String getExtension(String fileName) {

        if (fileName == null || !fileName.contains(".")) {
            return "";
        }

        return fileName.substring(fileName.lastIndexOf('.') + 1);
    }

    public String generatePresignedUrl(String key) {

        GetObjectRequest getObjectRequest =
                GetObjectRequest.builder()
                        .bucket(bucketName)
                        .key(key)
                        .build();

        GetObjectPresignRequest presignRequest =
                GetObjectPresignRequest.builder()
                        .signatureDuration(
                                Duration.ofMinutes(15))
                        .getObjectRequest(
                                getObjectRequest)
                        .build();

        PresignedGetObjectRequest presignedRequest =
                s3Presigner.presignGetObject(
                        presignRequest);

        return presignedRequest.url().toString();
    }
    public String uploadProfilePhoto(MultipartFile file, String userId) throws IOException {

        String extension = getExtension(file.getOriginalFilename());

        String key = String.format(
                "profile-photos/%s/%s.%s",
                userId,
                UUID.randomUUID(),
                extension
        );

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(file.getContentType())
                .build();

        s3Client.putObject(request, RequestBody.fromBytes(file.getBytes()));

        return key;
    }
}