package com.tntask.modules.auth.service;

import com.tntask.common.exception.UnauthorizedException;
import com.tntask.common.ratelimit.InMemoryRateLimitStoreTest;
import com.tntask.common.ratelimit.RateLimitProperties;
import com.tntask.common.ratelimit.RateLimitService;
import com.tntask.common.ratelimit.TooManyRequestsException;
import com.tntask.common.security.TokenProvider;
import com.tntask.modules.auth.dto.ForgotPasswordRequest;
import com.tntask.modules.auth.dto.LoginRequest;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Giới hạn đăng nhập sai (email + IP) và quên mật khẩu (email); dùng store giả trong bộ nhớ, không cần Redis. */
class AuthServiceImplLoginThrottleTest {

    private static final String IP = "10.0.0.1";

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private TokenProvider tokenProvider;
    private EmailService emailService;
    private InMemoryRateLimitStoreTest store;
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        tokenProvider = mock(TokenProvider.class);
        emailService = mock(EmailService.class);
        store = new InMemoryRateLimitStoreTest();
        service = new AuthServiceImpl(userRepository, passwordEncoder, tokenProvider,
                mock(GoogleAuthService.class), emailService, mock(CloudinaryService.class),
                new RateLimitService(store), new RateLimitProperties());

        User alice = user("alice@tntask.dev");
        User bob = user("bob@tntask.dev");
        when(userRepository.findByEmail("alice@tntask.dev")).thenReturn(Optional.of(alice));
        when(userRepository.findByEmail("bob@tntask.dev")).thenReturn(Optional.of(bob));
        when(passwordEncoder.matches(anyString(), anyString())).thenAnswer(i -> "good".equals(i.getArgument(0)));
        when(tokenProvider.generateAccessToken(any(), anyString(), anyString())).thenReturn("at");
        when(tokenProvider.generateRefreshToken(any())).thenReturn("rt");
        when(tokenProvider.getAccessTokenExpiration()).thenReturn(1000L);
    }

    private static User user(String email) {
        User u = User.builder().email(email).passwordHash("hash-of-good-password").fullName("U")
                .status(UserStatus.ACTIVE).systemRole(SystemRole.USER).build();
        u.setId(UUID.randomUUID());
        return u;
    }

    private static LoginRequest req(String email, String pw) {
        return LoginRequest.builder().email(email).password(pw).build();
    }

    private void failTimes(String email, int n, String ip) {
        for (int i = 0; i < n; i++) {
            assertThrows(UnauthorizedException.class, () -> service.login(req(email, "bad"), ip));
        }
    }

    @Test
    @DisplayName("5 lần sai → lần 6 bị 429 kể cả khi mật khẩu đúng")
    void blockedAfterFiveFailures() {
        failTimes("alice@tntask.dev", 5, IP);
        TooManyRequestsException ex = assertThrows(TooManyRequestsException.class,
                () -> service.login(req("alice@tntask.dev", "good"), IP));
        assertTrue(ex.getRetryAfterSeconds() > 0);
    }

    @Test
    @DisplayName("Email khác cùng IP, và cùng email khác IP, vẫn đăng nhập được")
    void otherEmailOrIpUnaffected() {
        failTimes("alice@tntask.dev", 5, IP);
        assertNotNull(service.login(req("bob@tntask.dev", "good"), IP));
        assertNotNull(service.login(req("alice@tntask.dev", "good"), "10.0.0.2"));
    }

    @Test
    @DisplayName("Đăng nhập đúng trước ngưỡng xoá bộ đếm")
    void successResetsCounter() {
        failTimes("alice@tntask.dev", 4, IP);
        assertNotNull(service.login(req("alice@tntask.dev", "good"), IP));
        failTimes("alice@tntask.dev", 4, IP);
        assertNotNull(service.login(req("alice@tntask.dev", "good"), IP));
    }

    @Test
    @DisplayName("Sau 15 phút vào lại được")
    void windowExpires() {
        failTimes("alice@tntask.dev", 5, IP);
        store.advance(Duration.ofMinutes(15));
        assertNotNull(service.login(req("alice@tntask.dev", "good"), IP));
    }

    @Test
    @DisplayName("Email không tồn tại cũng bị đếm; thông báo sai vẫn như cũ")
    void unknownEmailCountedWithSameMessage() {
        when(userRepository.findByEmail("ghost@tntask.dev")).thenReturn(Optional.empty());
        UnauthorizedException ex = assertThrows(UnauthorizedException.class,
                () -> service.login(req("ghost@tntask.dev", "x"), IP));
        assertEquals("Email hoặc mật khẩu không chính xác", ex.getMessage());
        failTimes("ghost@tntask.dev", 4, IP);
        assertThrows(TooManyRequestsException.class, () -> service.login(req("ghost@tntask.dev", "x"), IP));
    }

    @Test
    @DisplayName("Quên mật khẩu: lần 4 trong một giờ bị 429, không gửi thêm email; email lạ bị đối xử y hệt")
    void forgotPasswordLimited() {
        when(userRepository.findByEmail("ghost@tntask.dev")).thenReturn(Optional.empty());
        for (int i = 0; i < 3; i++) {
            service.forgotPassword(new ForgotPasswordRequest("alice@tntask.dev"));
            service.forgotPassword(new ForgotPasswordRequest("ghost@tntask.dev"));
        }
        verify(emailService, times(3)).sendPasswordResetEmail(anyString(), anyString(), any());
        assertThrows(TooManyRequestsException.class, () -> service.forgotPassword(new ForgotPasswordRequest("ALICE@tntask.dev")));
        assertThrows(TooManyRequestsException.class, () -> service.forgotPassword(new ForgotPasswordRequest("ghost@tntask.dev")));
        verify(emailService, times(3)).sendPasswordResetEmail(anyString(), anyString(), any());

        store.advance(Duration.ofHours(1));
        service.forgotPassword(new ForgotPasswordRequest("alice@tntask.dev"));
        verify(emailService, times(4)).sendPasswordResetEmail(anyString(), anyString(), any());
    }
}
