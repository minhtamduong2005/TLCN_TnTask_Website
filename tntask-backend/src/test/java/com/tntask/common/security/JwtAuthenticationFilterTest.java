package com.tntask.common.security;

import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.UserStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private TokenProvider tokenProvider;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @InjectMocks
    private JwtAuthenticationFilter filter;

    private final UUID userId = UUID.randomUUID();
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        principal = UserPrincipal.builder()
                .id(userId)
                .email("a@b.c")
                .password("x")
                .fullName("A")
                .systemRole(SystemRole.USER)
                .status(UserStatus.ACTIVE)
                .authorities(List.of())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void stubValidToken(String token) {
        when(tokenProvider.validateAccessToken(token)).thenReturn(true);
        when(tokenProvider.extractUserId(token)).thenReturn(userId);
        when(userDetailsService.loadUserById(userId)).thenReturn(principal);
    }

    @Test
    void queryToken_OnDownloadPath_Authenticates() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/chat/attachments/x/download");
        request.setServletPath("/chat/attachments/" + UUID.randomUUID() + "/download");
        request.setParameter("token", "t");
        stubValidToken("t");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void queryToken_OnOtherPath_Ignored() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/projects/x/tasks");
        request.setServletPath("/projects/" + UUID.randomUUID() + "/tasks");
        request.setParameter("token", "t");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(tokenProvider, never()).validateAccessToken(any());
    }

    @Test
    void bearerHeader_OnAnyPath_Authenticates() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/projects/x/tasks");
        request.setServletPath("/projects/" + UUID.randomUUID() + "/tasks");
        request.addHeader("Authorization", "Bearer h");
        stubValidToken("h");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
