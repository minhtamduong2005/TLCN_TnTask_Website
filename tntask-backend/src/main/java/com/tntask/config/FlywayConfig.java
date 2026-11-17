package com.tntask.config;

import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình Flyway Migration Strategy:
 * Tự động chạy flyway.repair() trước khi migrate() để cập nhật checksum nếu file migration có thay đổi,
 * tránh lỗi 'Migration checksum mismatch' khi chạy local trên các máy khác nhau.
 */
@Slf4j
@Configuration
public class FlywayConfig {

    @Bean
    public FlywayMigrationStrategy flywayMigrationStrategy() {
        return flyway -> {
            try {
                log.info("[Flyway] Đang thực thi flyway.repair() để cập nhật checksum schema history...");
                flyway.repair();
            } catch (Exception e) {
                log.warn("[Flyway] Không thể chạy flyway.repair(): {}", e.getMessage());
            }
            log.info("[Flyway] Đang thực thi flyway.migrate()...");
            flyway.migrate();
        };
    }
}
