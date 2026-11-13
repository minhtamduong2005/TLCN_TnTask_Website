package com.tntask.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Cấu hình tích hợp JaaS (Jitsi as a Service) - SRS Mục 3.8.2, FR-MEET-01, BR-MEET-01.
 * Khi appId được cấu hình, phòng họp chạy trên 8x8.vc và chỉ vào được bằng JWT do backend ký (#36).
 * Nếu chưa cấu hình, fallback về phòng Jitsi Meet public (meet.jit.si) phục vụ môi trường dev.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "integration.jaas")
public class JaaSProperties {

    /** JaaS App ID (dạng vpaas-magic-cookie-...). Rỗng = tắt JaaS. */
    private String appId = "";

    /** Key ID của cặp khóa API trên JaaS console (dạng {appId}/xxxxxx), đặt vào header kid của JWT. */
    private String kid = "";

    /** Private key RSA dạng PEM PKCS#8 dùng ký JWT RS256. Không commit, chỉ đặt qua JAAS_PRIVATE_KEY. */
    private String privateKey = "";

    public boolean isConfigured() {
        return appId != null && !appId.isBlank();
    }
}
