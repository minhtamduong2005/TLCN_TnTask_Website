package com.tntask.modules.activitylog.dto;

import com.tntask.modules.activitylog.entity.ActivityAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityLogResponse {
    private UUID id;
    private UUID projectId;
    private ActivityAction action;
    private Instant timestamp;
    private String resourceType;
    private UUID resourceId;
    private String resourceName;
    private String description;

    // Người thực hiện (Actor)
    private UUID userId;
    private String userName;
    private String userEmail;
    private String userAvatar;
}

