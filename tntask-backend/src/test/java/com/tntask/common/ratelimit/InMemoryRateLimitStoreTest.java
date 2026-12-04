package com.tntask.common.ratelimit;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** Bản giả trong bộ nhớ cho test: giờ do test tự tiến ({@link #advance}), không dùng sleep. */
public class InMemoryRateLimitStoreTest implements RateLimitStore {

    private record Entry(long count, long expiresAtSec) {
    }

    private final Map<String, Entry> data = new HashMap<>();
    private long nowSec = 1_000;

    public void advance(Duration d) {
        nowSec += d.toSeconds();
    }

    private Entry live(String key) {
        Entry e = data.get(key);
        if (e != null && e.expiresAtSec() <= nowSec) {
            data.remove(key);
            return null;
        }
        return e;
    }

    @Override
    public WindowCount hit(String key, Duration window) {
        Entry e = live(key);
        Entry next = e == null ? new Entry(1, nowSec + window.toSeconds()) : new Entry(e.count() + 1, e.expiresAtSec());
        data.put(key, next);
        return new WindowCount(next.count(), next.expiresAtSec() - nowSec);
    }

    @Override
    public WindowCount peek(String key) {
        Entry e = live(key);
        return e == null ? new WindowCount(0, 0) : new WindowCount(e.count(), e.expiresAtSec() - nowSec);
    }

    @Override
    public void delete(String key) {
        data.remove(key);
    }
}
