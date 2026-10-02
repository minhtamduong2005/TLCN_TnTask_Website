package com.tntask.common.security;

import java.util.UUID;

public interface TokenProvider {

    String generateAccessToken(UUID userId, String email, String role);

    String generateRefreshToken(UUID userId);

    boolean validateToken(String token);

    UUID extractUserId(String token);

    String extractEmail(String token);

    long getAccessTokenExpiration();

    /**
     * FR-AUTH-06: Sinh token đặt lại mật khẩu với thời hạn 15 phút.
     */
    String generatePasswordResetToken(UUID userId, String email, String passwordHashPrefix);

    /**
     * FR-AUTH-06: Kiểm tra tính hợp lệ của token đặt lại mật khẩu.
     */
    boolean validatePasswordResetToken(String token);

    /**
     * Trích xuất tiền tố password hash để đảm bảo token chỉ được dùng 1 lần duy nhất.
     */
    String extractPasswordHashPrefix(String token);
}
