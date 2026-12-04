package com.tntask.common.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/**
 * Giới hạn tần suất theo cửa sổ cố định. Redis lỗi thì cho qua (fail-open) và ghi cảnh báo:
 * Nginx vẫn chặn theo IP, không để Redis hỏng làm sập đăng nhập.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimitService {

    private static final String PREFIX = "rl:";

    private final RateLimitStore store;

    /** Tính một lần gọi vào nhóm {@code group} của {@code key}; vượt giới hạn thì trả deny kèm số giây phải chờ. */
    public RateLimitDecision tryConsume(String group, String key, RateLimitRule rule) {
        try {
            WindowCount c = store.hit(PREFIX + group + ":" + key, rule.window());
            return c.count() <= rule.limit() ? RateLimitDecision.allow() : RateLimitDecision.deny(c.ttlSeconds());
        } catch (DataAccessException ex) {
            log.warn("Redis lỗi khi đếm giới hạn tần suất nhóm {}, cho qua: {}", group, ex.getMessage());
            return RateLimitDecision.allow();
        }
    }

    /** Ghi nhận một lần thất bại (ví dụ đăng nhập sai) cho {@code key}. */
    public void recordFailure(String key, RateLimitRule rule) {
        try {
            store.hit(PREFIX + key, rule.window());
        } catch (DataAccessException ex) {
            log.warn("Redis lỗi khi ghi nhận lần thất bại, bỏ qua: {}", ex.getMessage());
        }
    }

    /** Đã đủ {@code rule.limit()} lần thất bại trong cửa sổ chưa; không tăng bộ đếm. */
    public RateLimitDecision isBlocked(String key, RateLimitRule rule) {
        try {
            WindowCount c = store.peek(PREFIX + key);
            return c.count() >= rule.limit() ? RateLimitDecision.deny(c.ttlSeconds()) : RateLimitDecision.allow();
        } catch (DataAccessException ex) {
            log.warn("Redis lỗi khi đọc bộ đếm thất bại, cho qua: {}", ex.getMessage());
            return RateLimitDecision.allow();
        }
    }

    public void clear(String key) {
        try {
            store.delete(PREFIX + key);
        } catch (DataAccessException ex) {
            log.warn("Redis lỗi khi xoá bộ đếm, bỏ qua: {}", ex.getMessage());
        }
    }
}
