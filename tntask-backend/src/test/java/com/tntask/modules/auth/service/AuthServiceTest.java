package com.tntask.modules.auth.service;

import com.tntask.common.exception.DuplicateResourceException;
import com.tntask.common.exception.UnauthorizedException;
import com.tntask.common.security.TokenProvider;
import com.tntask.modules.auth.dto.AuthResponse;
import com.tntask.modules.auth.dto.LoginRequest;
import com.tntask.modules.auth.dto.RefreshTokenRequest;
import com.tntask.modules.auth.dto.RegisterRequest;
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
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.tntask.common.exception.AppException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenProvider tokenProvider;

    @InjectMocks
    private AuthServiceImpl authService;

    private User sampleUser;
    private UUID sampleUserId;

    @BeforeEach
    void setUp() {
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

        AuthResponse response = authService.login(request);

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

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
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

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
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
}
