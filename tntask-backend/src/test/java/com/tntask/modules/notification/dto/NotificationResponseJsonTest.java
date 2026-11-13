package com.tntask.modules.notification.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationResponseJsonTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    @DisplayName("#42: JSON thông báo dùng trường isRead, không phải read")
    void serializesIsReadNotRead() throws Exception {
        JsonNode json = objectMapper.valueToTree(NotificationResponse.builder().isRead(true).build());

        assertThat(json.has("isRead")).isTrue();
        assertThat(json.get("isRead").asBoolean()).isTrue();
        assertThat(json.has("read")).isFalse();

        NotificationResponse parsed = objectMapper.readValue("{\"isRead\":true}", NotificationResponse.class);
        assertThat(parsed.isRead()).isTrue();
    }
}
