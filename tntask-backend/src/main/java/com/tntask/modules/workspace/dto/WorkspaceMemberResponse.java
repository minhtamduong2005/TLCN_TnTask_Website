package com.tntask.modules.workspace.dto;

import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.WorkspaceRole;

import java.time.Instant;
import java.util.UUID;

public record WorkspaceMemberResponse(
    UUID id,
    UUID userId,
    String fullName,
    String email,
    String avatarUrl,
    WorkspaceRole role,
    MemberStatus status,
    Instant joinedAt
) {}
