package com.tntask.modules.auth.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.ratelimit.ClientIp;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.auth.dto.AuthResponse;
import com.tntask.modules.auth.dto.ChangePasswordRequest;
import com.tntask.modules.auth.dto.ForgotPasswordRequest;
import com.tntask.modules.auth.dto.LoginRequest;
import com.tntask.modules.auth.dto.RefreshTokenRequest;
import com.tntask.modules.auth.dto.RegisterRequest;
import com.tntask.modules.auth.dto.ResetPasswordRequest;
import com.tntask.modules.auth.dto.UpdateProfileRequest;
import com.tntask.modules.auth.dto.UserResponse;
import com.tntask.modules.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Các API xác thực và quản lý tài khoản người dùng")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @Operation(summary = "Đăng ký tài khoản người dùng mới", description = "Tạo mới tài khoản với vai trò mặc định USER")
    public ResponseEntity<BaseResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Đăng ký tài khoản thành công", response));
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập tài khoản", description = "Xác thực email và mật khẩu, trả về Access Token và Refresh Token")
    public ResponseEntity<BaseResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request,
                                                            HttpServletRequest httpRequest) {
        AuthResponse response = authService.login(request, ClientIp.of(httpRequest));
        return ResponseEntity.ok(BaseResponse.ok("Đăng nhập thành công", response));
    }

    @PostMapping("/google")
    @Operation(summary = "Đăng nhập bằng tài khoản Google", description = "Xác thực Google ID Token và trả về Access Token / Refresh Token")
    public ResponseEntity<BaseResponse<AuthResponse>> loginWithGoogle(@Valid @RequestBody com.tntask.modules.auth.dto.GoogleLoginRequest request) {
        AuthResponse response = authService.loginWithGoogle(request);
        return ResponseEntity.ok(BaseResponse.ok("Đăng nhập Google thành công", response));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Làm mới Access Token", description = "Cấp mới Access Token khi hết hạn sử dụng Refresh Token")
    public ResponseEntity<BaseResponse<AuthResponse>> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        AuthResponse response = authService.refreshToken(request);
        return ResponseEntity.ok(BaseResponse.ok("Làm mới token thành công", response));
    }

    @GetMapping("/me")
    @Operation(summary = "Lấy thông tin người dùng hiện tại", description = "Lấy hồ sơ cá nhân của người dùng đang đăng nhập thông qua Bearer token")
    public ResponseEntity<BaseResponse<UserResponse>> getCurrentUser(@AuthenticationPrincipal UserPrincipal currentUser) {
        UserResponse response = authService.getCurrentUser(currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy thông tin người dùng thành công", response));
    }

    /**
     * FR-AUTH-07: Cập nhật thông tin cá nhân (họ tên, ảnh đại diện).
     * Email KHÔNG được phép thay đổi qua endpoint này (SRS FR-AUTH-07).
     */
    @PutMapping("/me/profile")
    @Operation(
        summary = "Cập nhật thông tin cá nhân",
        description = "FR-AUTH-07: Cập nhật họ tên và ảnh đại diện. Email không thay đổi được qua endpoint này."
    )
    public ResponseEntity<BaseResponse<UserResponse>> updateProfile(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody UpdateProfileRequest request) {
        UserResponse response = authService.updateProfile(currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật thông tin cá nhân thành công", response));
    }

    /**
     * FR-AUTH-08: Đổi mật khẩu với xác thực mật khẩu hiện tại.
     */
    @PutMapping("/me/password")
    @Operation(
        summary = "Đổi mật khẩu",
        description = "FR-AUTH-08: Đổi mật khẩu sau khi xác thực mật khẩu hiện tại. Mật khẩu mới phải ≥8 ký tự, có chữ hoa, chữ thường và chữ số."
    )
    public ResponseEntity<BaseResponse<Void>> changePassword(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Đổi mật khẩu thành công", null));
    }

    /**
     * FR-AUTH-07: Tải lên ảnh đại diện trực tiếp từ máy tính người dùng.
     */
    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
        summary = "Tải lên ảnh đại diện từ máy tính",
        description = "FR-AUTH-07: Tải lên tệp ảnh (JPEG, PNG, WEBP, GIF tối đa 5MB) để đặt làm ảnh đại diện."
    )
    public ResponseEntity<BaseResponse<UserResponse>> uploadAvatar(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam("file") MultipartFile file) {
        UserResponse response = authService.uploadAvatar(currentUser.getId(), file);
        return ResponseEntity.ok(BaseResponse.ok("Tải lên ảnh đại diện thành công", response));
    }

    /**
     * FR-AUTH-07: Xóa ảnh đại diện hiện tại.
     */
    @DeleteMapping("/me/avatar")
    @Operation(
        summary = "Xóa ảnh đại diện",
        description = "FR-AUTH-07: Xóa ảnh đại diện và quay về trạng thái mặc định (hiển thị ký tự viết tắt)."
    )
    public ResponseEntity<BaseResponse<UserResponse>> deleteAvatar(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        UserResponse response = authService.deleteAvatar(currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã xóa ảnh đại diện", response));
    }

    /**
     * FR-AUTH-06: Yêu cầu đặt lại mật khẩu qua email.
     */
    @PostMapping("/forgot-password")
    @Operation(
        summary = "Yêu cầu đặt lại mật khẩu qua email",
        description = "FR-AUTH-06: Gửi email chứa liên kết và token đặt lại mật khẩu với thời hạn 15 phút."
    )
    public ResponseEntity<BaseResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(BaseResponse.ok(
                "Nếu địa chỉ email tồn tại trong hệ thống, liên kết đặt lại mật khẩu đã được gửi đi.",
                null
        ));
    }

    /**
     * FR-AUTH-06: Đặt lại mật khẩu mới thông qua token từ email.
     */
    @PostMapping("/reset-password")
    @Operation(
        summary = "Đặt lại mật khẩu mới",
        description = "FR-AUTH-06: Đặt lại mật khẩu bằng token được gửi qua email. Mật khẩu mới phải ≥8 ký tự."
    )
    public ResponseEntity<BaseResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(BaseResponse.ok("Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới.", null));
    }
}

