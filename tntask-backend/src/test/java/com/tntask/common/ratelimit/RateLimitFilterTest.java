package com.tntask.common.ratelimit;

import com.tntask.common.security.UserPrincipal;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RateLimitFilterTest {

    private RateLimitProperties props;
    private RateLimitService service;
    private RateLimitFilter filter;
    private FilterChain chain;

    @BeforeEach
    void setUp() {
        props = new RateLimitProperties();
        service = new RateLimitService(new InMemoryRateLimitStoreTest());
        filter = new RateLimitFilter(service, props);
        chain = mock(FilterChain.class);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void login(UUID id) {
        UserPrincipal p = mock(UserPrincipal.class);
        when(p.getId()).thenReturn(id);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, List.of()));
    }

    private MockHttpServletResponse call(String path) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1" + path);
        req.setServletPath(path);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, chain);
        return res;
    }

    @Test
    @DisplayName("Lần thứ 11 gọi extract-tasks bị 429 kèm Retry-After và BaseResponse lỗi")
    void aiLimit() throws Exception {
        login(UUID.randomUUID());
        String path = "/chat/messages/" + UUID.randomUUID() + "/extract-tasks";
        for (int i = 0; i < 10; i++) {
            assertEquals(200, call(path).getStatus());
        }
        MockHttpServletResponse res = call(path);
        assertEquals(429, res.getStatus());
        assertNotNull(res.getHeader("Retry-After"));
        assertTrue(res.getContentAsString().contains("\"success\":false"));
        verify(chain, times(10)).doFilter(any(), any());
    }

    @Test
    @DisplayName("User khác không bị ảnh hưởng; AI dùng chung một hạn mức giữa các endpoint")
    void perUser() throws Exception {
        UUID a = UUID.randomUUID();
        login(a);
        for (int i = 0; i < 10; i++) {
            call("/meetings/" + UUID.randomUUID() + "/ai-extract");
        }
        assertEquals(429, call("/chat/messages/" + UUID.randomUUID() + "/extract-tasks").getStatus());
        login(UUID.randomUUID());
        assertEquals(200, call("/chat/messages/" + UUID.randomUUID() + "/extract-tasks").getStatus());
    }

    @Test
    @DisplayName("Upload giới hạn 20/phút; endpoint ngoài bảng đi qua")
    void uploadAndUnlisted() throws Exception {
        login(UUID.randomUUID());
        for (int i = 0; i < 20; i++) {
            assertEquals(200, call("/projects/" + UUID.randomUUID() + "/attachments").getStatus());
        }
        assertEquals(429, call("/meetings/" + UUID.randomUUID() + "/audio").getStatus());
        for (int i = 0; i < 50; i++) {
            assertEquals(200, call("/tasks").getStatus());
        }
    }

    @Test
    @DisplayName("RATE_LIMIT_ENABLED=false bỏ qua hết")
    void disabled() throws Exception {
        props.setEnabled(false);
        login(UUID.randomUUID());
        for (int i = 0; i < 30; i++) {
            assertEquals(200, call("/chat/messages/" + UUID.randomUUID() + "/extract-tasks").getStatus());
        }
    }

    @Test
    @DisplayName("Chưa đăng nhập: không đếm, để Spring Security xử lý")
    void anonymousPassesThrough() throws Exception {
        for (int i = 0; i < 30; i++) {
            assertEquals(200, call("/chat/messages/" + UUID.randomUUID() + "/extract-tasks").getStatus());
        }
    }

    @Test
    @DisplayName("Redis lỗi thì request vẫn đi qua, không 500")
    void redisDownFailsOpen() throws Exception {
        RateLimitStore broken = new RateLimitStore() {
            public WindowCount hit(String k, Duration w) { throw new org.springframework.data.redis.RedisConnectionFailureException("x"); }
            public WindowCount peek(String k) { return new WindowCount(0, 0); }
            public void delete(String k) { }
        };
        filter = new RateLimitFilter(new RateLimitService(broken), props);
        login(UUID.randomUUID());
        assertEquals(200, call("/chat/messages/" + UUID.randomUUID() + "/extract-tasks").getStatus());
        verify(chain, times(1)).doFilter(any(), any());
    }
}
