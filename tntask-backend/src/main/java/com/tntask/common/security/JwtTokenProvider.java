package com.tntask.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SecurityException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;

@Slf4j
@Component
public class JwtTokenProvider implements TokenProvider {

    private static final String TYPE_ACCESS = "ACCESS";
    private static final String TYPE_REFRESH = "REFRESH";

    private final SecretKey key;
    private final long jwtExpirationMs;
    private final long refreshExpirationMs;

    public JwtTokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration:86400000}") long jwtExpirationMs,
            @Value("${jwt.refresh-expiration:604800000}") long refreshExpirationMs
    ) {
        // Không dùng secret mặc định viết cứng: thiếu JWT_SECRET thì dừng khởi động
        byte[] keyBytes;
        try {
            keyBytes = (secret == null || secret.isBlank()) ? new byte[0] : Decoders.BASE64.decode(secret.trim());
        } catch (RuntimeException e) {
            keyBytes = new byte[0];
        }
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET phải được cấu hình và dài ít nhất 32 byte");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.jwtExpirationMs = jwtExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    @Override
    public String generateAccessToken(UUID userId, String email, String role) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationMs);

        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("role", role)
                .claim("type", TYPE_ACCESS)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(key)
                .compact();
    }

    @Override
    public String generateRefreshToken(UUID userId) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + refreshExpirationMs);

        return Jwts.builder()
                .subject(userId.toString())
                .claim("type", TYPE_REFRESH)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(key)
                .compact();
    }

    @Override
    public boolean validateToken(String token) {
        try {
            Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
            return true;
        } catch (SecurityException | MalformedJwtException e) {
            log.error("Invalid JWT token: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            log.error("JWT token is expired: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            log.error("JWT token is unsupported: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.error("JWT claims string is empty: {}", e.getMessage());
        }
        return false;
    }

    @Override
    public boolean validateAccessToken(String token) {
        String type = extractTypeIfValid(token);
        // Token phát trước khi có claim "type" (type rỗng) vẫn được coi là access token
        return type != null && (type.isEmpty() || TYPE_ACCESS.equals(type));
    }

    @Override
    public boolean validateRefreshToken(String token) {
        return TYPE_REFRESH.equals(extractTypeIfValid(token));
    }

    /** Trả về claim type ("" nếu không có), hoặc null nếu token không hợp lệ. */
    private String extractTypeIfValid(String token) {
        if (!validateToken(token)) {
            return null;
        }
        String type = getClaims(token).get("type", String.class);
        return type == null ? "" : type;
    }

    @Override
    public UUID extractUserId(String token) {
        Claims claims = getClaims(token);
        return UUID.fromString(claims.getSubject());
    }

    @Override
    public String extractEmail(String token) {
        Claims claims = getClaims(token);
        return claims.get("email", String.class);
    }

    @Override
    public long getAccessTokenExpiration() {
        return jwtExpirationMs;
    }

    @Override
    public String generatePasswordResetToken(UUID userId, String email, String passwordHashPrefix) {
        Date now = new Date();
        // Thời hạn 15 phút theo đặc tả SRS FR-AUTH-06
        Date expiryDate = new Date(now.getTime() + 15 * 60 * 1000);

        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("type", "PASSWORD_RESET")
                .claim("ph", passwordHashPrefix)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(key)
                .compact();
    }

    @Override
    public boolean validatePasswordResetToken(String token) {
        try {
            Claims claims = getClaims(token);
            String type = claims.get("type", String.class);
            return "PASSWORD_RESET".equals(type);
        } catch (Exception e) {
            log.error("Invalid password reset token: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public String extractPasswordHashPrefix(String token) {
        Claims claims = getClaims(token);
        return claims.get("ph", String.class);
    }

    private Claims getClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
