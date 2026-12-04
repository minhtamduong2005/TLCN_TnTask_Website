package com.tntask.common.ratelimit;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Giới hạn tần suất tầng backend; mọi giá trị đổi được bằng biến môi trường {@code RATE_LIMIT_*}. */
@Getter
@Setter
@Component
@ConfigurationProperties("tntask.rate-limit")
public class RateLimitProperties {

    /** Tắt cả tầng backend (dev/test): {@code RATE_LIMIT_ENABLED=false}. */
    private boolean enabled = true;
    /** Số lần gọi AI mỗi phút cho mỗi người dùng. */
    private long aiPerMin = 10;
    /** Số lần tải tệp lên mỗi phút cho mỗi người dùng. */
    private long uploadPerMin = 20;
    /** Số lần đăng nhập sai tối đa theo (email + IP) trong cửa sổ. */
    private long loginMaxFailures = 5;
    private long loginWindowMinutes = 15;
    /** Số lần yêu cầu quên mật khẩu tối đa mỗi giờ cho mỗi email. */
    private long forgotPasswordPerHour = 3;
}
