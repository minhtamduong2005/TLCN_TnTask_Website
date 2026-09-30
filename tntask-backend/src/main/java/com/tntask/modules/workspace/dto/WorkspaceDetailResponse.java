package com.tntask.modules.workspace.dto;

import com.tntask.modules.workspace.entity.WorkspaceRole;

import java.time.Instant;
import java.util.UUID;

public record WorkspaceDetailResponse(
    UUID id,
    String name,
    String description,
    String avatarUrl,
    WorkspaceRole myRole,
    long memberCount,
    long projectCount,
    Instant createdAt,
    Instant updatedAt
) {}
