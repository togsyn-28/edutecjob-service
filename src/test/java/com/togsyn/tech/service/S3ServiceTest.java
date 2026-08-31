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
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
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

    @Mock
    private S3Client s3Client;
    @Mock
    private S3Presigner s3Presigner;
    private S3Service s3Service;

    @BeforeEach
    void setUp() {
        s3Service = new S3Service(s3Client, s3Presigner);
        ReflectionTestUtils.setField(s3Service, "bucketName", "edutecjob-bucket");
    }

    @Test
    void uploadResume_ShouldUploadToS3_AndReturnGeneratedKey() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "resume.pdf", "application/pdf", "dummy content".getBytes());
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
    void uploadResume_ShouldDeriveExtensionFromContentType_WhenFilenameHasNone() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "resume", "application/pdf", "dummy".getBytes());
        String key = s3Service.uploadResume(file, "u1");
        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        ArgumentCaptor<RequestBody> bodyCaptor = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3Client).putObject(requestCaptor.capture(), bodyCaptor.capture());
        assertThat(requestCaptor.getValue().bucket()).isEqualTo("edutecjob-bucket");
        assertThat(key).startsWith("resumes/u1/").endsWith(".pdf");
    }

    @Test
    void uploadResume_ShouldDeriveExtensionFromContentType_IgnoringClientFilename() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "../../evil.exe", "application/msword", "dummy".getBytes());
        String key = s3Service.uploadResume(file, "u1");
        assertThat(key).startsWith("resumes/u1/");
        assertThat(key).endsWith(".doc");
        assertThat(key).doesNotContain("..").doesNotContain("evil");
    }

    @Test
    void uploadResume_ShouldUseDocxExtension_ForOpenXmlContentType() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "resume.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "dummy".getBytes());
        String key = s3Service.uploadResume(file, "u1");
        assertThat(key).endsWith(".docx");
    }

    @Test
    void uploadProfilePhoto_ShouldUploadToS3_AndReturnGeneratedKey() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", "dummy content".getBytes());
        String key = s3Service.uploadProfilePhoto(file, "u1");
        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(requestCaptor.capture(), any(RequestBody.class));
        assertThat(requestCaptor.getValue().bucket()).isEqualTo("edutecjob-bucket");
        assertThat(requestCaptor.getValue().contentType()).isEqualTo("image/jpeg");
        assertThat(key).startsWith("profile-photos/u1/");
        assertThat(key).endsWith(".jpg");
    }

    @Test
    void uploadProfilePhoto_ShouldDeriveExtensionFromContentType_IgnoringClientFilename() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "../../evil.png", "image/png", "dummy content".getBytes());
        String key = s3Service.uploadProfilePhoto(file, "u1");
        assertThat(key).startsWith("profile-photos/u1/");
        assertThat(key).endsWith(".png");
        assertThat(key).doesNotContain("..").doesNotContain("evil");
    }

    @Test
    void uploadProfilePhoto_ShouldThrow_WhenFileEmpty() {
        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[0]);
        assertThrows(InvalidRequestException.class, () -> s3Service.uploadProfilePhoto(file, "u1"));
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadProfilePhoto_ShouldThrow_WhenOverSizeLimit() {
        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[21 * 1024]);
        assertThrows(InvalidRequestException.class, () -> s3Service.uploadProfilePhoto(file, "u1"));
        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadProfilePhoto_ShouldThrow_WhenContentTypeNotAllowed() {
        MockMultipartFile file = new MockMultipartFile("file", "photo.gif", "image/gif", "dummy".getBytes());
        assertThrows(InvalidRequestException.class, () -> s3Service.uploadProfilePhoto(file, "u1"));
        verifyNoInteractions(s3Client);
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
    void deleteObject_ShouldCallS3ClientWithCorrectBucketAndKey() {
        s3Service.deleteObject("profile-photos/u1/old.jpg");
        ArgumentCaptor<DeleteObjectRequest> requestCaptor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(requestCaptor.capture());
        assertThat(requestCaptor.getValue().bucket()).isEqualTo("edutecjob-bucket");
        assertThat(requestCaptor.getValue().key()).isEqualTo("profile-photos/u1/old.jpg");
    }

    @Test
    void deleteObject_ShouldSwallowException_WhenS3ClientFails() {
        when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenThrow(new RuntimeException("S3 unavailable"));
        s3Service.deleteObject("profile-photos/u1/old.jpg"); // should not throw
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