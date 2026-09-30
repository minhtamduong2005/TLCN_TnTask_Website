package com.tntask.modules.workspace.dto;

import com.tntask.modules.workspace.entity.WorkspaceRole;
import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(
    @NotNull(message = "Vai trò mới không được để trống")
    WorkspaceRole role
) {}
