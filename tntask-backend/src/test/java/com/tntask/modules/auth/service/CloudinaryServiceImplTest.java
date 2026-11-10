package com.tntask.modules.auth.service;

import com.cloudinary.Cloudinary;
import com.tntask.common.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class CloudinaryServiceImplTest {

    @TempDir
    Path tmp;

    private CloudinaryServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        // uploadDir = tmp/uploads; secret.txt nằm ngoài uploadDir (tmp/secret.txt)
        Path uploadDir = tmp.resolve("uploads");
        Files.createDirectories(uploadDir.resolve("chat"));
        Files.writeString(uploadDir.resolve("chat/a.txt"), "hello");
        Files.writeString(uploadDir.resolve("chat/bao..cao.pdf"), "pdf");
        Files.writeString(tmp.resolve("secret.txt"), "SECRET");

        service = new CloudinaryServiceImpl(mock(Cloudinary.class));
        ReflectionTestUtils.setField(service, "uploadDir", uploadDir.toString());
        ReflectionTestUtils.setField(service, "cloudName", "demo");
    }

    private void assertBadRequest(String url) {
        AppException ex = assertThrows(AppException.class, () -> service.downloadFile(url));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void downloadFile_LocalFileInsideUploadDir_ReturnsBytes() {
        assertEquals("hello", new String(service.downloadFile("/uploads/chat/a.txt"), StandardCharsets.UTF_8));
        assertEquals("hello", new String(service.downloadFile("/api/v1/uploads/chat/a.txt"), StandardCharsets.UTF_8));
    }

    @Test
    void downloadFile_LocalFileWithDoubleDotInName_Allowed() {
        assertEquals("pdf", new String(service.downloadFile("/uploads/chat/bao..cao.pdf"), StandardCharsets.UTF_8));
    }

    @Test
    void downloadFile_PathTraversal_Rejected() {
        assertBadRequest("/uploads/../secret.txt");
        assertBadRequest("/api/v1/uploads/chat/../../secret.txt");
    }

    @Test
    void downloadFile_FileScheme_Rejected() {
        assertBadRequest("file:///etc/passwd");
    }

    @Test
    void downloadFile_ExternalHttpUrl_Rejected() {
        assertBadRequest("http://169.254.169.254/latest/meta-data");
    }

    @Test
    void isTrustedFileUrl_OtherCloudinaryAccount_False() {
        assertFalse(service.isTrustedFileUrl("https://res.cloudinary.com/attacker/image/upload/x.png"));
        assertFalse(service.isTrustedFileUrl("https://res.cloudinary.com/demo.evil.com/x.png"));
    }

    @Test
    void isTrustedFileUrl_OwnCloudinary_True() {
        assertTrue(service.isTrustedFileUrl("https://res.cloudinary.com/demo/image/upload/x.png"));
    }

    @Test
    void isTrustedFileUrl_BlankCloudName_CloudinaryFalse() {
        ReflectionTestUtils.setField(service, "cloudName", "");
        assertFalse(service.isTrustedFileUrl("https://res.cloudinary.com//image/upload/x.png"));
    }
}
