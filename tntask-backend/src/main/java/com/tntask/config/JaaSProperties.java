package com.tntask.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Cấu hình tích hợp JaaS (Jitsi as a Service) - SRS Mục 3.8.2, FR-MEET-01.
 * Khi appId được cấu hình, hệ thống sẽ sinh liên kết phòng họp dạng JaaS bảo mật.
 * Nếu chưa cấu hình, fallback về phòng Jitsi Meet public (meet.jit.si) phục vụ môi trường dev.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "integration.jaas")
public class JaaSProperties {

    /**
     * JaaS App ID (lấy từ https://jaas.8x8.vc).
     * Khi không rỗng, room URL sẽ có dạng: https://8x8.vc/{appId}/{roomName}
     */
    private String appId = "";

    /**
     * JaaS API Key - dùng để ký JWT token cấp quyền tham gia phòng họp JaaS.
     */
    private String apiKey = "";

    /**
     * Kiểm tra xem JaaS đã được cấu hình hay chưa.
     */
    public boolean isConfigured() {
        return appId != null && !appId.isBlank();
    }
}
