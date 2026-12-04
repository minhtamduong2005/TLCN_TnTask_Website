package com.tntask.common.ratelimit;

/** Kết quả kiểm tra giới hạn: được phép hay phải chờ {@code retryAfterSeconds} giây. */
public record RateLimitDecision(boolean allowed, long retryAfterSeconds) {

    public static RateLimitDecision allow() {
        return new RateLimitDecision(true, 0);
    }

    public static RateLimitDecision deny(long retryAfterSeconds) {
        return new RateLimitDecision(false, Math.max(1, retryAfterSeconds));
    }
}
