package com.tntask.common.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitServiceTest {

    private static final RateLimitRule RULE = new RateLimitRule(3, Duration.ofMinutes(1));

    private InMemoryRateLimitStoreTest store;
    private RateLimitService service;

    @BeforeEach
    void setUp() {
        store = new InMemoryRateLimitStoreTest();
        service = new RateLimitService(store);
    }

    @Test
    @DisplayName("Cho đủ limit lần rồi chặn, retryAfter = TTL còn lại")
    void tryConsume_BlocksAfterLimit() {
        for (int i = 0; i < 3; i++) {
            assertTrue(service.tryConsume("ai", "u1", RULE).allowed());
        }
        store.advance(Duration.ofSeconds(20));
        RateLimitDecision d = service.tryConsume("ai", "u1", RULE);
        assertFalse(d.allowed());
        assertEquals(40, d.retryAfterSeconds());
    }

    @Test
    @DisplayName("Hai key và hai group đếm độc lập")
    void tryConsume_IndependentKeysAndGroups() {
        for (int i = 0; i < 3; i++) {
            service.tryConsume("ai", "u1", RULE);
        }
        assertFalse(service.tryConsume("ai", "u1", RULE).allowed());
        assertTrue(service.tryConsume("ai", "u2", RULE).allowed());
        assertTrue(service.tryConsume("upload", "u1", RULE).allowed());
    }

    @Test
    @DisplayName("Hết cửa sổ thì cho phép lại")
    void tryConsume_AllowsAgainAfterWindow() {
        for (int i = 0; i < 4; i++) {
            service.tryConsume("ai", "u1", RULE);
        }
        store.advance(Duration.ofMinutes(1));
        assertTrue(service.tryConsume("ai", "u1", RULE).allowed());
    }

    @Test
    @DisplayName("Store ném DataAccessException thì cho qua (fail-open)")
    void redisDown_FailsOpen() {
        RateLimitStore broken = new RateLimitStore() {
            public WindowCount hit(String k, Duration w) { throw new RedisConnectionFailureException("down"); }
            public WindowCount peek(String k) { throw new RedisConnectionFailureException("down"); }
            public void delete(String k) { throw new RedisConnectionFailureException("down"); }
        };
        RateLimitService s = new RateLimitService(broken);
        assertTrue(s.tryConsume("ai", "u1", RULE).allowed());
        assertTrue(s.isBlocked("login:x", RULE).allowed());
        assertDoesNotThrow(() -> s.recordFailure("login:x", RULE));
        assertDoesNotThrow(() -> s.clear("login:x"));
    }

    @Test
    @DisplayName("isBlocked chỉ chặn khi đủ số lần thất bại; clear đặt lại")
    void failureCounter() {
        for (int i = 0; i < 2; i++) {
            service.recordFailure("login:a", RULE);
        }
        assertTrue(service.isBlocked("login:a", RULE).allowed());
        service.recordFailure("login:a", RULE);
        assertFalse(service.isBlocked("login:a", RULE).allowed());
        service.clear("login:a");
        assertTrue(service.isBlocked("login:a", RULE).allowed());
    }
}
