package com.tntask.common.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenProviderTest {

    private static final byte[] KEY_BYTES = new byte[64];

    static {
        for (int i = 0; i < KEY_BYTES.length; i++) {
            KEY_BYTES[i] = (byte) (i * 7 + 3);
        }
    }

    private static final String SECRET = Base64.getEncoder().encodeToString(KEY_BYTES);

    private JwtTokenProvider provider;
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider(SECRET, 60_000, 120_000);
    }

    @Test
    void validateAccessToken_AccessToken_ReturnsTrue() {
        String token = provider.generateAccessToken(userId, "a@b.c", "USER");
        assertTrue(provider.validateAccessToken(token));
    }

    @Test
    void validateAccessToken_RefreshToken_ReturnsFalse() {
        String token = provider.generateRefreshToken(userId);
        assertFalse(provider.validateAccessToken(token));
    }

    @Test
    void validateAccessToken_PasswordResetToken_ReturnsFalse() {
        String token = provider.generatePasswordResetToken(userId, "a@b.c", "abcd");
        assertFalse(provider.validateAccessToken(token));
    }

    @Test
    void validateAccessToken_LegacyTokenWithoutType_ReturnsTrue() {
        // Token phát trước khi có claim "type" vẫn phải dùng được cho tới khi hết hạn
        Date now = new Date();
        String token = Jwts.builder()
                .subject(userId.toString())
                .claim("email", "a@b.c")
                .claim("role", "USER")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 60_000))
                .signWith(Keys.hmacShaKeyFor(KEY_BYTES))
                .compact();
        assertTrue(provider.validateAccessToken(token));
    }

    @Test
    void validateAccessToken_GarbageToken_ReturnsFalse() {
        assertFalse(provider.validateAccessToken("not-a-jwt"));
    }

    @Test
    void validateRefreshToken_AccessToken_ReturnsFalse() {
        String token = provider.generateAccessToken(userId, "a@b.c", "USER");
        assertFalse(provider.validateRefreshToken(token));
    }

    @Test
    void validateRefreshToken_RefreshToken_ReturnsTrue() {
        String token = provider.generateRefreshToken(userId);
        assertTrue(provider.validateRefreshToken(token));
    }

    @Test
    void constructor_BlankSecret_Throws() {
        assertThrows(IllegalStateException.class, () -> new JwtTokenProvider("", 1, 1));
    }

    @Test
    void constructor_ShortSecret_Throws() {
        String shortSecret = Base64.getEncoder().encodeToString(new byte[16]);
        assertThrows(IllegalStateException.class, () -> new JwtTokenProvider(shortSecret, 1, 1));
    }
}
