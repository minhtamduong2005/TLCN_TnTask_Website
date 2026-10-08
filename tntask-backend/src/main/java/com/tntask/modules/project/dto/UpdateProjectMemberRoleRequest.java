package com.tntask.modules.project.dto;

import com.tntask.modules.project.entity.ProjectRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Yêu cầu thay đổi vai trò thành viên trong Project (FR-PRJ-08, BR-PRJ-01)")
public record UpdateProjectMemberRoleRequest(

        @NotNull(message = "Vai trò không được để trống")
        @Schema(description = "Vai trò mới trong dự án", example = "PROJECT_MANAGER")
        ProjectRole role
) {}
