package com.tntask.modules.workspace.dto;

import com.tntask.modules.workspace.entity.WorkspaceRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record InviteMemberRequest(
    @NotBlank(message = "Email không được để trống")
    @Email(message = "Định dạng email không hợp lệ")
    String email,

    @NotNull(message = "Vai trò không được để trống")
    WorkspaceRole role
) {}
