package com.tntask.common.ratelimit;

import java.time.Duration;

/** Tối đa {@code limit} lần trong mỗi cửa sổ {@code window}. */
public record RateLimitRule(long limit, Duration window) {
}
