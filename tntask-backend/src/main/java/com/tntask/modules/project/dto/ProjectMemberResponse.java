package com.tntask.modules.project.dto;

import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Thông tin thành viên trong Project (FR-PRJ-08)")
public record ProjectMemberResponse(
        @Schema(description = "ID của bản ghi ProjectMember")
        UUID id,

        @Schema(description = "ID người dùng")
        UUID userId,

        @Schema(description = "Họ và tên")
        String fullName,

        @Schema(description = "Email người dùng")
        String email,

        @Schema(description = "Ảnh đại diện")
        String avatarUrl,

        @Schema(description = "Vai trò trong dự án")
        ProjectRole role,

        @Schema(description = "Trạng thái thành viên trong dự án")
        ProjectMemberStatus status,

        @Schema(description = "Thời điểm tham gia dự án")
        Instant joinedAt
) {}
