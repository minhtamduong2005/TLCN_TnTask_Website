package com.tntask.common.ratelimit;

import java.time.Duration;

/** Nơi lưu bộ đếm cửa sổ cố định. Bản chạy thật dùng Redis; test dùng bản trong bộ nhớ. */
public interface RateLimitStore {

    /** Tăng bộ đếm của khoá thêm 1 (mở cửa sổ mới nếu chưa có) và trả số đếm hiện tại. */
    WindowCount hit(String key, Duration window);

    /** Đọc bộ đếm mà không tăng; khoá chưa có trả {@code WindowCount(0, 0)}. */
    WindowCount peek(String key);

    void delete(String key);
}
