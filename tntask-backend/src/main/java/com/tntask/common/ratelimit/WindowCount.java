package com.tntask.common.ratelimit;

/** Số lần đã đếm trong cửa sổ hiện tại và số giây còn lại của cửa sổ đó. */
public record WindowCount(long count, long ttlSeconds) {
}
