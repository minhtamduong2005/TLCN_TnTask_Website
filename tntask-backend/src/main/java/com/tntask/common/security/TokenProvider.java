package com.tntask.common.security;

import java.util.UUID;

public interface TokenProvider {

    String generateAccessToken(UUID userId, String email, String role);

    String generateRefreshToken(UUID userId);

    /** Chỉ kiểm tra chữ ký và hạn; nơi gọi ngoài JwtTokenProvider phải dùng validateAccessToken/validateRefreshToken. */
    boolean validateToken(String token);

    /** Token hợp lệ và claim type là null (token cũ) hoặc "ACCESS". */
    boolean validateAccessToken(String token);

    /** Token hợp lệ và claim type là "REFRESH". */
    boolean validateRefreshToken(String token);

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
