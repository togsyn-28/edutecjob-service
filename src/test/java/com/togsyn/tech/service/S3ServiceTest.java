package com.togsyn.tech.service;

import com.togsyn.tech.exception.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.net.URL;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3ServiceTest {

    @Mock private S3Client s3Client;
    @Mock private S3Presigner s3Presigner;

    private S3Service s3Service;

    @BeforeEach
    void setUp() {
        s3Service = new S3Service(s3Client, s3Presigner);
        ReflectionTestUtils.setField(s3Service, "bucketName", "edutecjob-bucket");
    }

    @Test
    void uploadResume_ShouldUploadToS3_AndReturnGeneratedKey() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "dummy content".getBytes());

        String key = s3Service.uploadResume(file, "u1");

        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        ArgumentCaptor<RequestBody> bodyCaptor = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3Client).putObject(requestCaptor.capture(), bodyCaptor.capture());

        assertThat(requestCaptor.getValue().bucket()).isEqualTo("edutecjob-bucket");
        assertThat(requestCaptor.getValue().contentType()).isEqualTo("application/pdf");
        assertThat(key).startsWith("resumes/u1/");
        assertThat(key).endsWith(".pdf");
        assertThat(requestCaptor.getValue().key()).isEqualTo(key);
    }

    @Test
    void uploadResume_ShouldHandleFileWithNoExtension() throws Exception {

        MockMultipartFile file =
                new MockMultipartFile(
                        "file",
                        "resume",
                        "application/pdf",
                        "dummy".getBytes());

        String key = s3Service.uploadResume(file, "u1");

        ArgumentCaptor<PutObjectRequest> requestCaptor =
                ArgumentCaptor.forClass(PutObjectRequest.class);

        ArgumentCaptor<RequestBody> bodyCaptor =
                ArgumentCaptor.forClass(RequestBody.class);

        verify(s3Client)
                .putObject(requestCaptor.capture(),
                        bodyCaptor.capture());

        assertThat(requestCaptor.getValue().bucket())
                .isEqualTo("edutecjob-bucket");

        assertThat(key)
                .startsWith("resumes/u1/");
    }

    @Test
    void generatePublicLink_ShouldBuildCorrectUrl() {
        String result = s3Service.generatePublicLink("resumes/u1/file.pdf");
        assertThat(result).isEqualTo("https://edutecjob-bucket.s3.ap-south-1.amazonaws.com/resumes/u1/file.pdf");
    }

    @Test
    void generateFileUrl_ShouldBuildCorrectUrl() {
        String result = s3Service.generateFileUrl("resumes/u1/file.pdf");
        assertThat(result).isEqualTo("https://edutecjob-bucket.s3.ap-south-1.amazonaws.com/resumes/u1/file.pdf");
    }

    @Test
    void generatePresignedUrl_ShouldReturnSignedUrl() throws Exception {
        PresignedGetObjectRequest presignedRequest = mock(PresignedGetObjectRequest.class);
        when(presignedRequest.url()).thenReturn(new URL("https://signed.example.com/resumes/u1/file.pdf"));
        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(presignedRequest);

        String result = s3Service.generatePresignedUrl("resumes/u1/file.pdf");

        assertThat(result).isEqualTo("https://signed.example.com/resumes/u1/file.pdf");
    }
}