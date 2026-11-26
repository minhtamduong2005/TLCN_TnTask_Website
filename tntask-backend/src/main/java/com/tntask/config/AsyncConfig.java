package com.tntask.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Cấu hình xử lý bất đồng bộ (Async) cho hệ thống TnTask.
 * Đảm bảo các tác vụ tốn thời gian như gửi email qua mạng SMTP hoặc ghi nhật ký không làm gián đoạn request của người dùng.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "mailTaskExecutor")
    public Executor mailTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("mail-exec-");
        executor.initialize();
        return executor;
    }

    @Bean(name = "activityLogExecutor")
    public Executor activityLogExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("activity-log-exec-");
        // #44: hàng đợi đầy thì ghi trên luồng gọi (đã sau commit) thay vì ném TaskRejectedException về nghiệp vụ
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * Phiên R2: job nền tạo biên bản từ ghi âm rồi chạy AI. Ít luồng (mỗi job giữ vài MB âm thanh và chờ Gemini lâu).
     * Không dùng CallerRunsPolicy: hàng đợi đầy thì ném TaskRejectedException để nơi gọi đánh FAILED (hiện nút "Phân tích lại").
     */
    @Bean(name = "meetingAiExecutor")
    public Executor meetingAiExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(10);
        executor.setThreadNamePrefix("meeting-ai-exec-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }
}
