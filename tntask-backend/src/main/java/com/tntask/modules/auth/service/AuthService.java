package com.tntask.modules.auth.service;

import com.tntask.modules.auth.dto.AuthResponse;
import com.tntask.modules.auth.dto.ChangePasswordRequest;
import com.tntask.modules.auth.dto.LoginRequest;
import com.tntask.modules.auth.dto.RefreshTokenRequest;
import com.tntask.modules.auth.dto.RegisterRequest;
import com.tntask.modules.auth.dto.UpdateProfileRequest;
import com.tntask.modules.auth.dto.UserResponse;

import java.util.UUID;

public interface AuthService {

    /**
     * Registers a new user account with default role USER and status ACTIVE.
     *
     * @param request the registration details
     * @return AuthResponse containing tokens and created user info
     */
    AuthResponse register(RegisterRequest request);

    /**
     * Authenticates a user with email and password.
     *
     * @param request the login credentials
     * @return AuthResponse containing tokens and user info
     */
    AuthResponse login(LoginRequest request, String clientIp);

    /**
     * Generates a new access token using a valid refresh token.
     *
     * @param request the refresh token request
     * @return AuthResponse containing renewed access token and user info
     */
    AuthResponse refreshToken(RefreshTokenRequest request);

    /**
     * Retrieves the profile of the currently authenticated user.
     *
     * @param userId the user's UUID
     * @return UserResponse
     */
    UserResponse getCurrentUser(UUID userId);

    /**
     * Authenticates or registers a user via Google OAuth2 ID Token.
     *
     * @param request the google login request containing idToken
     * @return AuthResponse containing tokens and user info
     */
    AuthResponse loginWithGoogle(com.tntask.modules.auth.dto.GoogleLoginRequest request);

    /**
     * FR-AUTH-07: Cập nhật thông tin cá nhân (họ tên, ảnh đại diện).
     * Email không được thay đổi qua endpoint này.
     *
     * @param userId  ID của người dùng đang đăng nhập
     * @param request dữ liệu cập nhật (fullName, avatarUrl)
     * @return UserResponse phản ánh thông tin đã được cập nhật
     */
    UserResponse updateProfile(UUID userId, UpdateProfileRequest request);

    /**
     * FR-AUTH-08: Đổi mật khẩu.
     * Yêu cầu xác thực mật khẩu hiện tại trước khi cho phép đổi.
     * Áp dụng quy tắc độ phức tạp: ≥8 ký tự, có chữ hoa, chữ thường, chữ số.
     *
     * @param userId  ID của người dùng đang đăng nhập
     * @param request currentPassword, newPassword, confirmPassword
     */
    void changePassword(UUID userId, ChangePasswordRequest request);

    /**
     * FR-AUTH-07: Tải lên ảnh đại diện từ tệp tin trên máy tính.
     *
     * @param userId ID của người dùng đang đăng nhập
     * @param file   tệp ảnh đại diện (JPEG, PNG, WEBP, GIF tối đa 5MB)
     * @return UserResponse thông tin người dùng với URL ảnh mới
     */
    UserResponse uploadAvatar(UUID userId, org.springframework.web.multipart.MultipartFile file);

    /**
     * FR-AUTH-07: Xóa ảnh đại diện hiện tại của người dùng.
     *
     * @param userId ID của người dùng đang đăng nhập
     * @return UserResponse thông tin người dùng sau khi xóa avatar
     */
    UserResponse deleteAvatar(UUID userId);

    /**
     * FR-AUTH-06: Xử lý yêu cầu quên mật khẩu (tạo token 15 phút và gửi email).
     *
     * @param request chứa email người dùng
     */
    void forgotPassword(com.tntask.modules.auth.dto.ForgotPasswordRequest request);

    /**
     * FR-AUTH-06: Đặt lại mật khẩu bằng token từ email.
     *
     * @param request token, mật khẩu mới, xác nhận mật khẩu
     */
    void resetPassword(com.tntask.modules.auth.dto.ResetPasswordRequest request);
}

