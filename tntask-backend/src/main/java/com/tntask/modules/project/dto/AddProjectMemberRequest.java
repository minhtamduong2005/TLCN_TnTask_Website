package com.tntask.modules.project.dto;

import com.tntask.modules.project.entity.ProjectRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(description = "Yêu cầu thêm thành viên vào Project từ Workspace (FR-PRJ-07, BR-PRJ-02)")
public record AddProjectMemberRequest(

        @NotNull(message = "ID người dùng không được để trống")
        @Schema(description = "ID người dùng (phải là thành viên ACTIVE trong Workspace)", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID userId,

        @Schema(description = "Vai trò trong dự án (Mặc định: PROJECT_MEMBER)", example = "PROJECT_MEMBER")
        ProjectRole role
) {
    public AddProjectMemberRequest {
        if (role == null) {
            role = ProjectRole.PROJECT_MEMBER;
        }
    }
}
