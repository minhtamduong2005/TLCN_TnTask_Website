package com.tntask.common.ratelimit;

import com.tntask.common.security.UserPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

/**
 * Giới hạn tần suất theo userId cho endpoint tốn tiền: AI và tải tệp lên.
 * Đặt sau {@code JwtAuthenticationFilter} (cần userId trong SecurityContext); request chưa đăng nhập
 * để Spring Security trả 401 như cũ, không đếm.
 */
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private static final List<String> AI_PATHS = List.of(
            "/chat/messages/*/extract-tasks",
            "/meetings/*/extract-signals",
            "/meetings/*/ai-extract",
            "/meetings/*/transcript/reprocess");
    private static final List<String> UPLOAD_PATHS = List.of(
            "/projects/*/attachments",
            "/meetings/*/audio",
            "/auth/me/avatar");

    private final RateLimitService rateLimitService;
    private final RateLimitProperties properties;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (properties.isEnabled() && "POST".equals(request.getMethod())) {
            String group = groupOf(request.getServletPath());
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (group != null && auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
                long limit = "ai".equals(group) ? properties.getAiPerMin() : properties.getUploadPerMin();
                RateLimitDecision decision = rateLimitService.tryConsume(
                        group, principal.getId().toString(), new RateLimitRule(limit, WINDOW));
                if (!decision.allowed()) {
                    reject(response, decision.retryAfterSeconds());
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }

    private static String groupOf(String servletPath) {
        if (AI_PATHS.stream().anyMatch(p -> MATCHER.match(p, servletPath))) {
            return "ai";
        }
        if (UPLOAD_PATHS.stream().anyMatch(p -> MATCHER.match(p, servletPath))) {
            return "upload";
        }
        return null;
    }

    private static void reject(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"message\":\"Bạn thao tác quá nhanh, vui lòng thử lại sau "
                + retryAfterSeconds + " giây\",\"data\":null}");
    }
}
