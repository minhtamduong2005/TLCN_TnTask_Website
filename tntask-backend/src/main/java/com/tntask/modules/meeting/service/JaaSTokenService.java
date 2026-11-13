package com.tntask.modules.meeting.service;

import com.tntask.config.JaaSProperties;
import com.tntask.modules.auth.entity.User;
import io.jsonwebtoken.Jwts;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ký JWT RS256 cho phòng họp JaaS (#36, BR-MEET-01): chỉ người đã qua kiểm tra quyền ở API join
 * mới nhận được token, nên biết tên phòng thôi thì không vào được.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JaaSTokenService {

    /** Jitsi chỉ kiểm exp khi vào/kết nối lại phòng, nên 2 giờ đủ cho một buổi họp. */
    static final Duration TOKEN_LIFETIME = Duration.ofHours(2);
    /** Bù lệch đồng hồ giữa server và 8x8. */
    static final Duration CLOCK_SKEW = Duration.ofSeconds(10);

    private final JaaSProperties properties;

    private PrivateKey privateKey;

    @PostConstruct
    public void init() {
        if (!properties.isConfigured()) {
            log.warn("JaaS chưa cấu hình (JAAS_APP_ID rỗng): phòng họp dùng meet.jit.si công khai, chỉ dùng cho môi trường dev");
            return;
        }
        if (isBlank(properties.getKid()) || isBlank(properties.getPrivateKey())) {
            throw new IllegalStateException("Đã cấu hình JAAS_APP_ID nhưng thiếu JAAS_KID hoặc JAAS_PRIVATE_KEY");
        }
        this.privateKey = parsePrivateKey(properties.getPrivateKey());
    }

    public boolean isEnabled() {
        return privateKey != null;
    }

    public String getAppId() {
        return properties.getAppId();
    }

    /**
     * @param room tên phòng không kèm tiền tố appId
     */
    public String createToken(String room, User user, boolean moderator) {
        if (!isEnabled()) {
            throw new IllegalStateException("JaaS chưa được cấu hình");
        }
        Instant now = Instant.now();

        Map<String, Object> contextUser = new LinkedHashMap<>();
        contextUser.put("id", user.getId().toString());
        contextUser.put("name", user.getFullName());
        contextUser.put("email", user.getEmail());
        contextUser.put("avatar", user.getAvatarUrl() != null ? user.getAvatarUrl() : "");
        // JaaS yêu cầu moderator là chuỗi "true"/"false"
        contextUser.put("moderator", String.valueOf(moderator));

        Map<String, Object> features = new LinkedHashMap<>();
        features.put("livestreaming", "false");
        features.put("recording", "false");
        features.put("transcription", "false");
        features.put("outbound-call", "false");

        Map<String, Object> context = new LinkedHashMap<>();
        context.put("user", contextUser);
        context.put("features", features);

        return Jwts.builder()
                .header().keyId(properties.getKid()).type("JWT").and()
                .audience().single("jitsi")
                .issuer("chat")
                .subject(properties.getAppId())
                .claim("room", room)
                .claim("context", context)
                .notBefore(Date.from(now.minus(CLOCK_SKEW)))
                .expiration(Date.from(now.plus(TOKEN_LIFETIME)))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    private static PrivateKey parsePrivateKey(String pem) {
        if (pem.contains("BEGIN RSA PRIVATE KEY")) {
            throw new IllegalStateException("JAAS_PRIVATE_KEY đang ở dạng PKCS#1; hãy chuyển sang PKCS#8 bằng: "
                    + "openssl pkcs8 -topk8 -nocrypt -in key.pem -out key-pkcs8.pem");
        }
        // .env khó viết nhiều dòng: chấp nhận cả "\n" literal lẫn xuống dòng thật, CRLF và khoảng trắng thừa
        String body = pem
                .replace("\\n", "")
                .replace("\\r", "")
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        try {
            byte[] der = Base64.getDecoder().decode(body);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("Không đọc được JAAS_PRIVATE_KEY (cần PEM PKCS#8 RSA): " + e.getMessage(), e);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
