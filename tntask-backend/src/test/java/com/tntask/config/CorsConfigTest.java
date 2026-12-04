package com.tntask.config;

import com.tntask.common.security.JwtAuthenticationEntryPoint;
import com.tntask.common.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

/** D2.3: CORS chỉ cho phép origin cấu hình, không còn "*". */
class CorsConfigTest {

    private CorsConfiguration build(String... origins) {
        SecurityConfig config = new SecurityConfig(mock(JwtAuthenticationFilter.class), mock(JwtAuthenticationEntryPoint.class),
                mock(com.tntask.common.ratelimit.RateLimitFilter.class));
        ReflectionTestUtils.setField(config, "allowedOrigins", origins);
        return config.corsConfigurationSource().getCorsConfiguration(new MockHttpServletRequest("GET", "/api/v1/tasks"));
    }

    @Test
    void chiChoPhepOriginCauHinh() {
        CorsConfiguration cors = build("https://tntask.example.com", " http://localhost:3000 ");
        assertEquals("https://tntask.example.com", cors.checkOrigin("https://tntask.example.com"));
        assertEquals("http://localhost:3000", cors.checkOrigin("http://localhost:3000"));
    }

    @Test
    void tuChoiOriginLa() {
        CorsConfiguration cors = build("https://tntask.example.com");
        assertNull(cors.checkOrigin("https://evil.example.org"));
    }
}
