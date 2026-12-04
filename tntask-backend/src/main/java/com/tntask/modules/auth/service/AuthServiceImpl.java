package com.tntask.modules.auth.service;

import com.tntask.common.exception.AppException;
import org.springframework.http.HttpStatus;
import com.tntask.common.exception.DuplicateResourceException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.common.exception.UnauthorizedException;
import com.tntask.common.ratelimit.RateLimitDecision;
import com.tntask.common.ratelimit.RateLimitProperties;
import com.tntask.common.ratelimit.RateLimitRule;
import com.tntask.common.ratelimit.RateLimitService;
import com.tntask.common.ratelimit.TooManyRequestsException;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenProvider tokenProvider;
    private final GoogleAuthService googleAuthService;
    private final EmailService emailService;
    private final CloudinaryService cloudinaryService;
    private final RateLimitService rateLimitService;
    private final RateLimitProperties rateLimitProperties;


    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("Email '" + normalizedEmail + "' đã được sử dụng trong hệ thống");
        }
        // #6: đăng ký dùng chung quy tắc mật khẩu SRS 7.1 với đổi/đặt lại mật khẩu
        validatePasswordComplexity(request.getPassword());

        User user = User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName().trim())
                .status(UserStatus.ACTIVE)
                .systemRole(SystemRole.USER)
                .build();

        User savedUser = userRepository.save(user);
        log.info("User registered successfully: id={}, email={}", savedUser.getId(), savedUser.getEmail());

        String accessToken = tokenProvider.generateAccessToken(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getSystemRole().name()
        );
        String refreshToken = tokenProvider.generateRefreshToken(savedUser.getId());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(tokenProvider.getAccessTokenExpiration() / 1000)
                .user(UserResponse.fromEntity(savedUser))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request, String clientIp) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        // Làm chậm dò mật khẩu theo (email + IP); không khoá tài khoản để kẻ tấn công không khoá được nạn nhân
        String failureKey = "login:" + normalizedEmail + "|" + clientIp;
        RateLimitRule failureRule = new RateLimitRule(rateLimitProperties.getLoginMaxFailures(),
                Duration.ofMinutes(rateLimitProperties.getLoginWindowMinutes()));
        if (rateLimitProperties.isEnabled()) {
            RateLimitDecision blocked = rateLimitService.isBlocked(failureKey, failureRule);
            if (!blocked.allowed()) {
                throw new TooManyRequestsException("Bạn đã đăng nhập sai quá nhiều lần, vui lòng thử lại sau "
                        + ((blocked.retryAfterSeconds() + 59) / 60) + " phút", blocked.retryAfterSeconds());
            }
        }

        User user = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (user == null) {
            rateLimitService.recordFailure(failureKey, failureRule);
            throw new UnauthorizedException("Email hoặc mật khẩu không chính xác");
        }

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new UnauthorizedException("Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên hệ thống");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            rateLimitService.recordFailure(failureKey, failureRule);
            throw new UnauthorizedException("Email hoặc mật khẩu không chính xác");
        }
        rateLimitService.clear(failureKey);

        String accessToken = tokenProvider.generateAccessToken(
                user.getId(),
                user.getEmail(),
                user.getSystemRole().name()
        );
        String refreshToken = tokenProvider.generateRefreshToken(user.getId());

        log.info("User logged in successfully: id={}, email={}", user.getId(), user.getEmail());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(tokenProvider.getAccessTokenExpiration() / 1000)
                .user(UserResponse.fromEntity(user))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();

        if (!tokenProvider.validateRefreshToken(refreshToken)) {
            throw new UnauthorizedException("Refresh token không hợp lệ hoặc đã hết hạn");
        }

        UUID userId = tokenProvider.extractUserId(refreshToken);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Không tìm thấy người dùng cho token này"));

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new UnauthorizedException("Tài khoản của bạn đã bị khóa");
        }

        String newAccessToken = tokenProvider.generateAccessToken(
                user.getId(),
                user.getEmail(),
                user.getSystemRole().name()
        );

        return AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(refreshToken)
                .expiresIn(tokenProvider.getAccessTokenExpiration() / 1000)
                .user(UserResponse.fromEntity(user))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin người dùng"));

        return UserResponse.fromEntity(user);
    }

    @Override
    @Transactional
    public AuthResponse loginWithGoogle(GoogleLoginRequest request) {
        GoogleAuthService.GoogleTokenInfo tokenInfo = googleAuthService.verifyIdToken(request.getIdToken());
        String normalizedEmail = tokenInfo.getEmail().trim().toLowerCase();

        User user = userRepository.findByEmail(normalizedEmail).orElseGet(() -> {
            log.info("Tạo mới tài khoản người dùng từ Google OAuth2: email={}", normalizedEmail);
            String fullName = tokenInfo.getName();
            if (fullName == null || fullName.isBlank()) {
                fullName = normalizedEmail.split("@")[0];
            }

            User newUser = User.builder()
                    .email(normalizedEmail)
                    .fullName(fullName.trim())
                    .avatarUrl(tokenInfo.getPicture())
                    .passwordHash(passwordEncoder.encode(UUID.randomUUID().toString()))
                    .status(UserStatus.ACTIVE)
                    .systemRole(SystemRole.USER)
                    .build();

            return userRepository.save(newUser);
        });

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new UnauthorizedException("Tài khoản của bạn đã bị khóa hoặc chưa kích hoạt");
        }

        // Cập nhật avatar nếu người dùng chưa có avatar
        if ((user.getAvatarUrl() == null || user.getAvatarUrl().isBlank()) && tokenInfo.getPicture() != null) {
            user.setAvatarUrl(tokenInfo.getPicture());
            userRepository.save(user);
        }

        String accessToken = tokenProvider.generateAccessToken(
                user.getId(),
                user.getEmail(),
                user.getSystemRole().name()
        );
        String refreshToken = tokenProvider.generateRefreshToken(user.getId());

        log.info("Xác thực Google thành công cho user: id={}, email={}", user.getId(), user.getEmail());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(tokenProvider.getAccessTokenExpiration() / 1000)
                .user(UserResponse.fromEntity(user))
                .build();
    }

    /**
     * FR-AUTH-07: Cập nhật thông tin cá nhân.
     * Chỉ cho phép đổi fullName và avatarUrl — email không thay đổi qua endpoint này.
     * Thay đổi phải phản ánh ngay trên toàn bộ UI (SRS FR-AUTH-07).
     */
    @Override
    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin người dùng"));

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new UnauthorizedException("Tài khoản của bạn đã bị khóa, không thể cập nhật thông tin");
        }

        String trimmedFullName = request.getFullName().trim();
        if (trimmedFullName.isEmpty()) {
            throw new AppException("Họ và tên không được để trống");
        }

        user.setFullName(trimmedFullName);

        // avatarUrl: null = giữ nguyên, empty string = xóa avatar, URL hợp lệ = cập nhật
        if (request.getAvatarUrl() != null) {
            String avatarUrl = request.getAvatarUrl().trim();
            // #106: chỉ nhận ảnh do hệ thống lưu (Cloudinary của mình hoặc /uploads), hoặc giữ nguyên giá trị hiện có
            // (ảnh Google lấy khi đăng nhập); không nhận URL ngoài tùy ý
            boolean unchanged = avatarUrl.equals(user.getAvatarUrl());
            if (!avatarUrl.isEmpty() && !unchanged && !cloudinaryService.isTrustedFileUrl(avatarUrl)) {
                throw new AppException("Ảnh đại diện phải được tải lên từ hệ thống");
            }
            user.setAvatarUrl(avatarUrl.isEmpty() ? null : avatarUrl);
        }

        User savedUser = userRepository.save(user);
        log.info("User profile updated: id={}, fullName={}", savedUser.getId(), savedUser.getFullName());

        return UserResponse.fromEntity(savedUser);
    }

    /**
     * FR-AUTH-08: Đổi mật khẩu.
     * Quy tắc độ phức tạp (SRS 7.1): ≥8 ký tự, có chữ hoa, chữ thường, chữ số.
     * Xác thực mật khẩu hiện tại trước khi cho phép đổi.
     */
    @Override
    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin người dùng"));

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new UnauthorizedException("Tài khoản của bạn đã bị khóa, không thể đổi mật khẩu");
        }

        // Xác thực mật khẩu hiện tại (SRS FR-AUTH-08: phải kiểm tra trước khi đổi)
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            // 400 thay vì 401: frontend coi 401 là hết phiên và đăng xuất
            throw new AppException("Mật khẩu hiện tại không chính xác", HttpStatus.BAD_REQUEST);
        }

        // Kiểm tra mật khẩu mới ≠ mật khẩu cũ
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new AppException("Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        // Kiểm tra xác nhận mật khẩu khớp
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new AppException("Xác nhận mật khẩu không khớp với mật khẩu mới");
        }

        // Validate độ phức tạp mật khẩu (SRS 7.1: tham chiếu quy tắc tối thiểu)
        validatePasswordComplexity(request.getNewPassword());

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        log.info("Password changed successfully for user: id={}", userId);
    }

    /**
     * Kiểm tra độ phức tạp mật khẩu theo SRS Section 7.1.
     * Quy tắc: ≥8 ký tự, ít nhất 1 chữ hoa (A-Z), 1 chữ thường (a-z), 1 chữ số (0-9).
     */
    private void validatePasswordComplexity(String password) {
        if (password.length() < 8) {
            throw new AppException("Mật khẩu phải có ít nhất 8 ký tự");
        }
        if (!password.matches(".*[A-Z].*")) {
            throw new AppException("Mật khẩu phải chứa ít nhất 1 chữ hoa (A-Z)");
        }
        if (!password.matches(".*[a-z].*")) {
            throw new AppException("Mật khẩu phải chứa ít nhất 1 chữ thường (a-z)");
        }
        if (!password.matches(".*[0-9].*")) {
            throw new AppException("Mật khẩu phải chứa ít nhất 1 chữ số (0-9)");
        }
    }

    /**
     * FR-AUTH-07: Tải lên ảnh đại diện từ máy tính.
     */
    @Override
    @Transactional
    public UserResponse uploadAvatar(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException("Vui lòng chọn tệp ảnh để tải lên");
        }

        // Giới hạn 5MB
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new AppException("Kích thước tệp ảnh không được vượt quá 5MB");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin người dùng"));

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new UnauthorizedException("Tài khoản của bạn đã bị khóa");
        }

        // Xóa ảnh đại diện cũ trước khi cập nhật ảnh mới (tránh lưu tệp rác trên cloud)
        if (user.getAvatarUrl() != null) {
            cloudinaryService.deleteImage(user.getAvatarUrl());
        }

        String newAvatarUrl = cloudinaryService.uploadAvatar(file, userId);
        user.setAvatarUrl(newAvatarUrl);
        User savedUser = userRepository.save(user);

        log.info("Uploaded avatar successfully via CloudinaryService: userId={}, url={}", userId, newAvatarUrl);
        return UserResponse.fromEntity(savedUser);
    }

    /**
     * FR-AUTH-07: Xóa ảnh đại diện hiện tại.
     */
    @Override
    @Transactional
    public UserResponse deleteAvatar(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin người dùng"));

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new UnauthorizedException("Tài khoản của bạn đã bị khóa");
        }

        if (user.getAvatarUrl() != null) {
            cloudinaryService.deleteImage(user.getAvatarUrl());
        }

        user.setAvatarUrl(null);
        User savedUser = userRepository.save(user);
        log.info("Deleted avatar for userId={}", userId);

        return UserResponse.fromEntity(savedUser);
    }

    /**
     * FR-AUTH-06: Xử lý yêu cầu quên mật khẩu.
     * Tạo token hạn 15 phút và gửi email chứa liên kết đặt lại mật khẩu.
     */
    @Override
    @Transactional(readOnly = true)
    public void forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        // Đếm theo email TRƯỚC khi tra DB nên email có/không tồn tại bị đối xử y hệt (không lộ tài khoản)
        if (rateLimitProperties.isEnabled()) {
            RateLimitDecision decision = rateLimitService.tryConsume("forgot", normalizedEmail,
                    new RateLimitRule(rateLimitProperties.getForgotPasswordPerHour(), Duration.ofHours(1)));
            if (!decision.allowed()) {
                throw new TooManyRequestsException("Bạn đã yêu cầu đặt lại mật khẩu quá nhiều lần, vui lòng thử lại sau "
                        + ((decision.retryAfterSeconds() + 59) / 60) + " phút", decision.retryAfterSeconds());
            }
        }

        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);

        if (userOpt.isEmpty()) {
            // Theo chuẩn an toàn OWASP: không để lộ tài khoản có tồn tại hay không
            log.info("Yêu cầu quên mật khẩu cho email không tồn tại: {}", normalizedEmail);
            return;
        }

        User user = userOpt.get();
        if (user.getStatus() == UserStatus.LOCKED) {
            log.warn("Yêu cầu quên mật khẩu cho tài khoản đã bị khóa: {}", normalizedEmail);
            return;
        }

        // Lấy 16 ký tự đầu của password_hash làm tiền tố token để token tự động vô hiệu sau khi đổi mật khẩu thành công
        String hashPrefix = user.getPasswordHash().length() >= 16
                ? user.getPasswordHash().substring(0, 16)
                : user.getPasswordHash();

        String resetToken = tokenProvider.generatePasswordResetToken(user.getId(), user.getEmail(), hashPrefix);
        emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), resetToken);
    }

    /**
     * FR-AUTH-06: Đặt lại mật khẩu với token từ email.
     */
    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String token = request.getToken();

        if (!tokenProvider.validatePasswordResetToken(token)) {
            throw new AppException("Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn (quá 15 phút)");
        }

        UUID userId = tokenProvider.extractUserId(token);
        String tokenHashPrefix = tokenProvider.extractPasswordHashPrefix(token);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException("Không tìm thấy thông tin tài khoản người dùng"));

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new UnauthorizedException("Tài khoản của bạn đã bị khóa");
        }

        // Kiểm tra xem token này đã từng được sử dụng chưa (đối chiếu tiền tố hash tại thời điểm sinh token)
        String currentHashPrefix = user.getPasswordHash().length() >= 16
                ? user.getPasswordHash().substring(0, 16)
                : user.getPasswordHash();

        if (!currentHashPrefix.equals(tokenHashPrefix)) {
            throw new AppException("Liên kết đặt lại mật khẩu này đã qua sử dụng. Vui lòng yêu cầu liên kết mới.");
        }

        // Kiểm tra xác nhận mật khẩu khớp
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new AppException("Xác nhận mật khẩu không khớp với mật khẩu mới");
        }

        // Validate độ phức tạp mật khẩu theo SRS 7.1
        validatePasswordComplexity(request.getNewPassword());

        // Kiểm tra mật khẩu mới không trùng với mật khẩu cũ
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new AppException("Mật khẩu mới phải khác mật khẩu trước đó");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        log.info("Đặt lại mật khẩu thành công qua email cho userId={}, email={}", user.getId(), user.getEmail());
    }
}

