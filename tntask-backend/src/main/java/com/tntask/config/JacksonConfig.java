package com.tntask.config;

import org.openapitools.jackson.nullable.JsonNullableModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Đăng ký JsonNullableModule vào ObjectMapper của Spring (Spring Boot tự nhận mọi bean Module).
 * Dùng cho request PUT cần phân biệt "không gửi" và "gửi null" (#18).
 */
@Configuration
public class JacksonConfig {

    @Bean
    public JsonNullableModule jsonNullableModule() {
        return new JsonNullableModule();
    }
}
