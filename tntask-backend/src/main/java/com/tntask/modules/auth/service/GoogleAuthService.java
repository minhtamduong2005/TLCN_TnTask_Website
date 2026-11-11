package com.tntask.modules.auth.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tntask.common.exception.AppException;
import com.tntask.common.exception.UnauthorizedException;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Slf4j
@Service
public class GoogleAuthService {

    private final String configuredClientId;

    private final RestClient restClient;

    public GoogleAuthService(@Value("${google.client-id:}") String configuredClientId) {
        this.configuredClientId = configuredClientId;
        this.restClient = RestClient.builder()
                .baseUrl("https://oauth2.googleapis.com")
                .build();
    }

    @PostConstruct
    void warnIfNotConfigured() {
        if (!isConfigured()) {
            log.warn("GOOGLE_CLIENT_ID chưa cấu hình: đăng nhập bằng Google sẽ bị từ chối (503)");
        }
    }

    public GoogleTokenInfo verifyIdToken(String idToken) {
        // #5: không có client id thì không kiểm được aud, nên từ chối luôn thay vì nhận ID token của ứng dụng khác
        if (!isConfigured()) {
            throw new AppException("Đăng nhập bằng Google chưa được cấu hình trên máy chủ", HttpStatus.SERVICE_UNAVAILABLE);
        }
        try {
            GoogleTokenInfo tokenInfo = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/tokeninfo")
                            .queryParam("id_token", idToken)
                            .build())
                    .retrieve()
                    .body(GoogleTokenInfo.class);

            checkTokenInfo(tokenInfo);
            return tokenInfo;
        } catch (UnauthorizedException ue) {
            throw ue;
        } catch (Exception e) {
            log.error("Lỗi khi xác thực Google ID Token: {}", e.getMessage());
            throw new UnauthorizedException("Xác thực tài khoản Google thất bại: " + e.getMessage());
        }
    }

    /** Kiểm tra nội dung tokeninfo: có email, email đã xác thực, aud đúng client id của hệ thống. */
    void checkTokenInfo(GoogleTokenInfo tokenInfo) {
        if (tokenInfo == null || tokenInfo.getEmail() == null) {
            throw new UnauthorizedException("Google ID Token không hợp lệ");
        }

        if (!"true".equalsIgnoreCase(tokenInfo.getEmailVerified())) {
            throw new UnauthorizedException("Tài khoản Google chưa được xác thực email");
        }

        if (!configuredClientId.equals(tokenInfo.getAud())) {
            log.warn("Google token audience mismatch: expected {}, got {}", configuredClientId, tokenInfo.getAud());
            throw new UnauthorizedException("Google Client ID không khớp với cấu hình hệ thống");
        }
    }

    private boolean isConfigured() {
        return configuredClientId != null && !configuredClientId.isBlank();
    }

    @Data
    public static class GoogleTokenInfo {
        private String email;

        @JsonProperty("email_verified")
        private String emailVerified;

        private String name;

        private String picture;

        private String sub;

        private String aud;
    }
}
