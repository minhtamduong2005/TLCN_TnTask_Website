package com.tntask.common.ratelimit;

import jakarta.servlet.http.HttpServletRequest;

/** IP client: lấy từ {@code X-Real-IP} do Nginx đặt (không tin {@code X-Forwarded-For} thô), thiếu thì dùng địa chỉ kết nối. */
public final class ClientIp {

    private ClientIp() {
    }

    public static String of(HttpServletRequest request) {
        String real = request.getHeader("X-Real-IP");
        return real != null && !real.isBlank() ? real.trim() : request.getRemoteAddr();
    }
}
