package com.tntask.modules.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {
    private UUID id;
    private UUID userId;
    private String type;
    private String title;
    private String content;
    // #42: giữ tên isRead trong JSON; Lombok không tự chép @JsonProperty sang getter isRead(), nên gắn tường minh
    @JsonProperty("isRead")
    @Getter(onMethod_ = @JsonProperty("isRead"))
    private boolean isRead;
    private Instant createdAt;
    private String resourceType;
    private UUID resourceId;
}
