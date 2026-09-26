package com.tntask.common.security;

import java.util.UUID;

public interface TokenProvider {

    String generateAccessToken(UUID userId, String email, String role);

    String generateRefreshToken(UUID userId);

    boolean validateToken(String token);

    UUID extractUserId(String token);

    String extractEmail(String token);

    long getAccessTokenExpiration();
}
