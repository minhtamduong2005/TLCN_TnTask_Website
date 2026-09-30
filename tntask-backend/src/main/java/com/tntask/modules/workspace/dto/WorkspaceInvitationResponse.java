package com.tntask.modules.workspace.dto;

import com.tntask.modules.workspace.entity.InvitationStatus;
import com.tntask.modules.workspace.entity.WorkspaceRole;

import java.time.Instant;
import java.util.UUID;

public record WorkspaceInvitationResponse(
    UUID id,
    UUID workspaceId,
    String workspaceName,
    String workspaceAvatarUrl,
    String email,
    WorkspaceRole role,
    InvitationStatus status,
    String token,
    String invitedByName,
    Instant expiresAt,
    Instant createdAt
) {}
