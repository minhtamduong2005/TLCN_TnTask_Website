package com.tntask.modules.auth.service;

import com.tntask.common.exception.DuplicateResourceException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.common.exception.UnauthorizedException;
import com.tntask.common.ratelimit.RateLimitProperties;
import com.tntask.common.ratelimit.RateLimitService;
import com.tntask.common.security.TokenProvider;
import com.tntask.modules.auth.dto.AuthResponse;
import com.tntask.modules.auth.dto.ChangePasswordRequest;
import com.tntask.modules.auth.dto.ForgotPasswordRequest;
import com.tntask.modules.auth.dto.GoogleLoginRequest;
import com.tntask.modules.auth.dto.LoginRequest;
import com.tntask.modules.auth.dto.RefreshTokenRequest;
import com.tntask.modules.auth.dto.RegisterRequest;
import com.tntask.modules.auth.dto.ResetPasswordRequest;
import com.tntask.modules.auth.dto.UpdateProfileRequest;
import com.tntask.modules.auth.dto.UserResponse;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.tntask.common.exception.AppException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private GoogleAuthService googleAuthService;

    @Mock
    private EmailService emailService;

    @Mock
    private CloudinaryService cloudinaryService;

    @Mock
    private RateLimitService rateLimitService;

    // Tắt giới hạn ở test này; hành vi giới hạn được kiểm ở AuthServiceImplLoginThrottleTest
    @Spy
    private RateLimitProperties rateLimitProperties = new RateLimitProperties();

    @InjectMocks
    private AuthServiceImpl authService;

    private User sampleUser;
    private UUID sampleUserId;

    @BeforeEach
    void setUp() {
        rateLimitProperties.setEnabled(false);
        sampleUserId = UUID.randomUUID();
        sampleUser = User.builder()
                .email("test@tntask.dev")
                .passwordHash("hashed_password")
                .fullName("Test User")
                .status(UserStatus.ACTIVE)
                .systemRole(SystemRole.USER)
                .build();
        sampleUser.setId(sampleUserId);
        sampleUser.setCreatedAt(Instant.now());
        sampleUser.setUpdatedAt(Instant.now());
    }

    @Test
    @DisplayName("Đăng ký thành công trả về AuthResponse chứa token")
    void register_Success() {
        RegisterRequest request = RegisterRequest.builder()
                .email("newuser@tntask.dev")
                .password("Password123")
                .fullName("New User")
                .build();

        when(userRepository.existsByEmail("newuser@tntask.dev")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("hashed_password");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);
        when(tokenProvider.generateAccessToken(any(), any(), any())).thenReturn("access_token");
        when(tokenProvider.generateRefreshToken(any())).thenReturn("refresh_token");
        when(tokenProvider.getAccessTokenExpiration()).thenReturn(86400000L);

        AuthResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("access_token", response.getAccessToken());
        assertEquals("refresh_token", response.getRefreshToken());
        assertEquals("test@tntask.dev", response.getUser().getEmail());
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Đổi mật khẩu sai mật khẩu hiện tại trả 400, không phải 401 (401 làm frontend đăng xuất)")
    void changePassword_WrongCurrentPassword_BadRequest() {
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("WrongPass1", "hashed_password")).thenReturn(false);
        com.tntask.modules.auth.dto.ChangePasswordRequest request =
                new com.tntask.modules.auth.dto.ChangePasswordRequest("WrongPass1", "NewPass123", "NewPass123");

        AppException ex = assertThrows(AppException.class, () -> authService.changePassword(sampleUserId, request));

        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("#6: Đăng ký với mật khẩu không đủ độ phức tạp (SRS 7.1) bị từ chối")
    void register_WeakPassword_Rejected() {
        RegisterRequest request = RegisterRequest.builder()
                .email("weak@tntask.dev")
                .password("abcdefgh")
                .fullName("Weak User")
                .build();
        lenient().when(userRepository.existsByEmail("weak@tntask.dev")).thenReturn(false);

        assertThrows(AppException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Đăng ký với email đã tồn tại ném DuplicateResourceException")
    void register_DuplicateEmail_ThrowsException() {
        RegisterRequest request = RegisterRequest.builder()
                .email("test@tntask.dev")
                .password("password123")
                .fullName("Test User")
                .build();

        when(userRepository.existsByEmail("test@tntask.dev")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Đăng nhập đúng thông tin trả về token hợp lệ")
    void login_Success() {
        LoginRequest request = LoginRequest.builder()
                .email("test@tntask.dev")
                .password("password123")
                .build();

        when(userRepository.findByEmail("test@tntask.dev")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("password123", "hashed_password")).thenReturn(true);
        when(tokenProvider.generateAccessToken(sampleUserId, "test@tntask.dev", "USER")).thenReturn("access_token");
        when(tokenProvider.generateRefreshToken(sampleUserId)).thenReturn("refresh_token");
        when(tokenProvider.getAccessTokenExpiration()).thenReturn(86400000L);

        AuthResponse response = authService.login(request, "1.2.3.4");

        assertNotNull(response);
        assertEquals("access_token", response.getAccessToken());
        assertEquals("test@tntask.dev", response.getUser().getEmail());
    }

    @Test
    @DisplayName("Đăng nhập sai mật khẩu ném UnauthorizedException")
    void login_WrongPassword_ThrowsException() {
        LoginRequest request = LoginRequest.builder()
                .email("test@tntask.dev")
                .password("wrongpassword")
                .build();

        when(userRepository.findByEmail("test@tntask.dev")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("wrongpassword", "hashed_password")).thenReturn(false);

        assertThrows(UnauthorizedException.class, () -> authService.login(request, "1.2.3.4"));
    }

    @Test
    @DisplayName("Đăng nhập tài khoản bị khóa ném UnauthorizedException")
    void login_LockedUser_ThrowsException() {
        sampleUser.setStatus(UserStatus.LOCKED);
        LoginRequest request = LoginRequest.builder()
                .email("test@tntask.dev")
                .password("password123")
                .build();

        when(userRepository.findByEmail("test@tntask.dev")).thenReturn(Optional.of(sampleUser));

        assertThrows(UnauthorizedException.class, () -> authService.login(request, "1.2.3.4"));
    }

    @Test
    @DisplayName("Refresh token hợp lệ cấp mới access token thành công")
    void refreshToken_Success() {
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("valid_refresh_token")
                .build();

        when(tokenProvider.validateRefreshToken("valid_refresh_token")).thenReturn(true);
        when(tokenProvider.extractUserId("valid_refresh_token")).thenReturn(sampleUserId);
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        when(tokenProvider.generateAccessToken(sampleUserId, "test@tntask.dev", "USER")).thenReturn("new_access_token");
        when(tokenProvider.getAccessTokenExpiration()).thenReturn(86400000L);

        AuthResponse response = authService.refreshToken(request);

        assertNotNull(response);
        assertEquals("new_access_token", response.getAccessToken());
    }

    @Test
    @DisplayName("Refresh bằng access token -> UNAUTHORIZED")
    void testRefreshToken_WithAccessToken_Unauthorized() {
        RefreshTokenRequest request = RefreshTokenRequest.builder()
                .refreshToken("an_access_token")
                .build();

        when(tokenProvider.validateRefreshToken("an_access_token")).thenReturn(false);

        assertThrows(UnauthorizedException.class, () -> authService.refreshToken(request));
        verify(tokenProvider, never()).generateAccessToken(any(), any(), any());
    }

    @Test
    @DisplayName("Lấy thông tin người dùng thành công")
    void getCurrentUser_Success() {
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));

        UserResponse response = authService.getCurrentUser(sampleUserId);

        assertNotNull(response);
        assertEquals(sampleUserId, response.getId());
        assertEquals("test@tntask.dev", response.getEmail());
        assertEquals("Test User", response.getFullName());
    }

    @Test
    @DisplayName("FR-AUTH-03: Đăng nhập Google với tài khoản mới tự tạo user ACTIVE và trả JWT")
    void loginWithGoogle_NewUser_Success() {
        GoogleAuthService.GoogleTokenInfo tokenInfo = new GoogleAuthService.GoogleTokenInfo();
        tokenInfo.setEmail("  NewGoogle@TnTask.dev ");
        tokenInfo.setName("Google User");
        tokenInfo.setPicture("https://img.example/avatar.png");

        when(googleAuthService.verifyIdToken("google-id-token")).thenReturn(tokenInfo);
        when(userRepository.findByEmail("newgoogle@tntask.dev")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("encoded_random_pw");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(sampleUserId);
            return u;
        });
        when(tokenProvider.generateAccessToken(sampleUserId, "newgoogle@tntask.dev", "USER")).thenReturn("g_access");
        when(tokenProvider.generateRefreshToken(sampleUserId)).thenReturn("g_refresh");
        when(tokenProvider.getAccessTokenExpiration()).thenReturn(86400000L);

        AuthResponse res = authService.loginWithGoogle(new GoogleLoginRequest("google-id-token"));

        assertEquals("g_access", res.getAccessToken());
        assertEquals("newgoogle@tntask.dev", res.getUser().getEmail());
        assertEquals("https://img.example/avatar.png", res.getUser().getAvatarUrl());
    }

    @Test
    @DisplayName("FR-AUTH-03: Đăng nhập Google với user bị khóa -> UNAUTHORIZED")
    void loginWithGoogle_LockedUser_Unauthorized() {
        sampleUser.setStatus(UserStatus.LOCKED);
        GoogleAuthService.GoogleTokenInfo tokenInfo = new GoogleAuthService.GoogleTokenInfo();
        tokenInfo.setEmail("test@tntask.dev");

        when(googleAuthService.verifyIdToken("id-token")).thenReturn(tokenInfo);
        when(userRepository.findByEmail("test@tntask.dev")).thenReturn(Optional.of(sampleUser));

        assertThrows(UnauthorizedException.class,
                () -> authService.loginWithGoogle(new GoogleLoginRequest("id-token")));
    }

    @Test
    @DisplayName("FR-AUTH-07: Cập nhật hồ sơ cắt khoảng trắng tên và xóa avatar khi truyền chuỗi rỗng")
    void updateProfile_ClearsEmptyAvatarAndTrimsName() {
        sampleUser.setAvatarUrl("https://old.avatar/1.png");
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse updated = authService.updateProfile(sampleUserId, new UpdateProfileRequest("  Nguyen Van A  ", "   "));

        assertEquals("Nguyen Van A", updated.getFullName());
        assertNull(updated.getAvatarUrl());
    }

    @Test
    @DisplayName("#106: Từ chối avatarUrl là URL ngoài, nhận URL hệ thống hoặc giá trị đang có")
    void updateProfile_RejectsUntrustedAvatarUrl() {
        sampleUser.setAvatarUrl("https://lh3.googleusercontent.com/google.png");
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cloudinaryService.isTrustedFileUrl("https://evil.example/track.png")).thenReturn(false);
        when(cloudinaryService.isTrustedFileUrl("/api/v1/uploads/avatars/a.png")).thenReturn(true);

        assertThrows(AppException.class, () -> authService.updateProfile(sampleUserId,
                new UpdateProfileRequest("Valid Name", "https://evil.example/track.png")));
        assertEquals("https://lh3.googleusercontent.com/google.png", sampleUser.getAvatarUrl());

        UserResponse same = authService.updateProfile(sampleUserId,
                new UpdateProfileRequest("Valid Name", "https://lh3.googleusercontent.com/google.png"));
        assertEquals("https://lh3.googleusercontent.com/google.png", same.getAvatarUrl());

        UserResponse own = authService.updateProfile(sampleUserId,
                new UpdateProfileRequest("Valid Name", "/api/v1/uploads/avatars/a.png"));
        assertEquals("/api/v1/uploads/avatars/a.png", own.getAvatarUrl());
    }

    @Test
    @DisplayName("FR-AUTH-07: Cập nhật hồ sơ giữ avatar khi null và từ chối tên rỗng / user khóa")
    void updateProfile_PreservesAvatarAndRejectsInvalid() {
        sampleUser.setAvatarUrl("https://keep.avatar/1.png");
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse kept = authService.updateProfile(sampleUserId, new UpdateProfileRequest("Valid Name", null));
        assertEquals("https://keep.avatar/1.png", kept.getAvatarUrl());

        assertThrows(AppException.class,
                () -> authService.updateProfile(sampleUserId, new UpdateProfileRequest("   ", null)));

        sampleUser.setStatus(UserStatus.LOCKED);
        assertThrows(UnauthorizedException.class,
                () -> authService.updateProfile(sampleUserId, new UpdateProfileRequest("Valid Name", null)));
    }

    @Test
    @DisplayName("FR-AUTH-08: Đổi mật khẩu thành công và chặn mật khẩu trùng cũ / không khớp")
    void changePassword_SuccessAndValidation() {
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("OldPass123", "hashed_password")).thenReturn(true);
        when(passwordEncoder.matches("NewPass123", "hashed_password")).thenReturn(false);
        when(passwordEncoder.encode("NewPass123")).thenReturn("new_hashed_pw");

        authService.changePassword(sampleUserId, new ChangePasswordRequest("OldPass123", "NewPass123", "NewPass123"));
        verify(userRepository).save(sampleUser);
        assertEquals("new_hashed_pw", sampleUser.getPasswordHash());

        sampleUser.setPasswordHash("hashed_password");
        assertThrows(AppException.class, () -> authService.changePassword(
                sampleUserId, new ChangePasswordRequest("OldPass123", "Mismatch123", "Other123")));
    }

    @Test
    @DisplayName("FR-AUTH-07: Upload và xóa ảnh đại diện qua CloudinaryService")
    void uploadAndDeleteAvatar_SuccessAndValidation() {
        MultipartFile emptyFile = mock(MultipartFile.class);
        when(emptyFile.isEmpty()).thenReturn(true);
        assertThrows(AppException.class, () -> authService.uploadAvatar(sampleUserId, emptyFile));

        MultipartFile oversizedFile = mock(MultipartFile.class);
        when(oversizedFile.isEmpty()).thenReturn(false);
        when(oversizedFile.getSize()).thenReturn(6L * 1024 * 1024);
        assertThrows(AppException.class, () -> authService.uploadAvatar(sampleUserId, oversizedFile));

        sampleUser.setAvatarUrl("https://old.img/a.png");
        MultipartFile validFile = mock(MultipartFile.class);
        when(validFile.isEmpty()).thenReturn(false);
        when(validFile.getSize()).thenReturn(1024L);
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        when(cloudinaryService.uploadAvatar(validFile, sampleUserId)).thenReturn("https://new.img/b.png");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse uploaded = authService.uploadAvatar(sampleUserId, validFile);
        assertEquals("https://new.img/b.png", uploaded.getAvatarUrl());
        verify(cloudinaryService).deleteImage("https://old.img/a.png");

        UserResponse deleted = authService.deleteAvatar(sampleUserId);
        assertNull(deleted.getAvatarUrl());
        verify(cloudinaryService).deleteImage("https://new.img/b.png");
    }

    @Test
    @DisplayName("FR-AUTH-06: Quên mật khẩu gửi email với token prefix 16 ký tự và bỏ qua email lạ/khóa")
    void forgotPassword_ActiveAndSilentCases() {
        sampleUser.setPasswordHash("$2a$10$1234567890abcdefXYZ");
        when(userRepository.findByEmail("test@tntask.dev")).thenReturn(Optional.of(sampleUser));
        when(tokenProvider.generatePasswordResetToken(sampleUserId, "test@tntask.dev", "$2a$10$123456789"))
                .thenReturn("reset_tok");

        authService.forgotPassword(new ForgotPasswordRequest(" TEST@TnTask.dev "));
        verify(emailService).sendPasswordResetEmail("test@tntask.dev", "Test User", "reset_tok");

        when(userRepository.findByEmail("missing@tntask.dev")).thenReturn(Optional.empty());
        authService.forgotPassword(new ForgotPasswordRequest("missing@tntask.dev"));

        sampleUser.setStatus(UserStatus.LOCKED);
        authService.forgotPassword(new ForgotPasswordRequest("test@tntask.dev"));
        verifyNoMoreInteractions(emailService);
    }

    @Test
    @DisplayName("FR-AUTH-06: Đặt lại mật khẩu thành công và chặn token hết hạn hoặc đã dùng một lần")
    void resetPassword_SuccessAndTokenReuseRejected() {
        sampleUser.setPasswordHash("$2a$10$1234567890abcdefXYZ");
        when(tokenProvider.validatePasswordResetToken("bad")).thenReturn(false);
        assertThrows(AppException.class,
                () -> authService.resetPassword(new ResetPasswordRequest("bad", "NewPass123", "NewPass123")));

        when(tokenProvider.validatePasswordResetToken("used")).thenReturn(true);
        when(tokenProvider.extractUserId("used")).thenReturn(sampleUserId);
        when(tokenProvider.extractPasswordHashPrefix("used")).thenReturn("old_prefix_12345");
        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        assertThrows(AppException.class,
                () -> authService.resetPassword(new ResetPasswordRequest("used", "NewPass123", "NewPass123")));

        when(tokenProvider.validatePasswordResetToken("good")).thenReturn(true);
        when(tokenProvider.extractUserId("good")).thenReturn(sampleUserId);
        when(tokenProvider.extractPasswordHashPrefix("good")).thenReturn("$2a$10$123456789");
        when(passwordEncoder.matches("NewPass123", "$2a$10$1234567890abcdefXYZ")).thenReturn(false);
        when(passwordEncoder.encode("NewPass123")).thenReturn("$2a$10$newhashencodedvalue");

        authService.resetPassword(new ResetPasswordRequest("good", "NewPass123", "NewPass123"));
        assertEquals("$2a$10$newhashencodedvalue", sampleUser.getPasswordHash());
        verify(userRepository).save(sampleUser);
    }
}
