package com.tntask.common.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Bộ đếm trên Redis: INCR + EXPIRE chạy trong một script Lua nên không để lại khoá vĩnh viễn. */
@Component
@RequiredArgsConstructor
public class RedisRateLimitStore implements RateLimitStore {

    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> WINDOW_SCRIPT = buildScript();

    @SuppressWarnings("rawtypes")
    private static DefaultRedisScript<List> buildScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("ratelimit/window.lua"));
        script.setResultType(List.class);
        return script;
    }

    private final StringRedisTemplate redis;

    @Override
    public WindowCount hit(String key, Duration window) {
        List<?> result = redis.execute(WINDOW_SCRIPT, List.of(key), String.valueOf(window.toSeconds()));
        if (result == null || result.size() < 2) {
            throw new InvalidDataAccessResourceUsageException("Script giới hạn tần suất trả kết quả rỗng");
        }
        return new WindowCount(((Number) result.get(0)).longValue(), ((Number) result.get(1)).longValue());
    }

    @Override
    public WindowCount peek(String key) {
        String value = redis.opsForValue().get(key);
        if (value == null) {
            return new WindowCount(0, 0);
        }
        Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
        return new WindowCount(Long.parseLong(value), ttl == null ? 0 : Math.max(0, ttl));
    }

    @Override
    public void delete(String key) {
        redis.delete(key);
    }
}
