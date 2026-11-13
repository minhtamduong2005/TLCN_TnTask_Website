package com.tntask.modules.admin.dto;

import com.tntask.modules.admin.entity.AdminAuditAction;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class AdminAuditLogResponse {
    private UUID id;
    private UUID adminId;
    private String adminEmail;
    private AdminAuditAction action;
    private String targetType;
    private UUID targetId;
    private String targetName;
    private String detail;
    private Instant createdAt;
}
