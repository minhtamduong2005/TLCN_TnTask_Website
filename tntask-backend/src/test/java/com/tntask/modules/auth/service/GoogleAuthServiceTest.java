package com.tntask.modules.auth.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class GoogleAuthServiceTest {

    private static GoogleAuthService.GoogleTokenInfo tokenInfo(String aud, String emailVerified) {
        GoogleAuthService.GoogleTokenInfo info = new GoogleAuthService.GoogleTokenInfo();
        info.setEmail("a@gmail.com");
        info.setAud(aud);
        info.setEmailVerified(emailVerified);
        return info;
    }

    @Test
    void verifyIdToken_NoClientId_ServiceUnavailable() {
        GoogleAuthService service = new GoogleAuthService("");

        AppException ex = assertThrows(AppException.class, () -> service.verifyIdToken("any-token"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    @Test
    void checkTokenInfo_AudMismatch_Unauthorized() {
        GoogleAuthService service = new GoogleAuthService("a");

        assertThrows(UnauthorizedException.class, () -> service.checkTokenInfo(tokenInfo("b", "true")));
    }

    @Test
    void checkTokenInfo_EmailNotVerified_Unauthorized() {
        GoogleAuthService service = new GoogleAuthService("a");

        assertThrows(UnauthorizedException.class, () -> service.checkTokenInfo(tokenInfo("a", "false")));
    }

    @Test
    void checkTokenInfo_Valid_Passes() {
        GoogleAuthService service = new GoogleAuthService("a");

        assertDoesNotThrow(() -> service.checkTokenInfo(tokenInfo("a", "true")));
    }
}
