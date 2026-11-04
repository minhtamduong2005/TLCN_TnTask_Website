package com.tntask.modules.dashboard.dto;

import com.tntask.modules.project.entity.ProjectRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Thống kê khối lượng công việc theo từng thành viên (FR-DASH-02)")
public record MemberWorkloadResponse(
        @Schema(description = "ID người dùng")
        UUID userId,

        @Schema(description = "Họ và tên")
        String fullName,

        @Schema(description = "Email người dùng")
        String email,

        @Schema(description = "Đường dẫn ảnh đại diện")
        String avatarUrl,

        @Schema(description = "Vai trò trong dự án (PROJECT_MANAGER hoặc PROJECT_MEMBER)")
        ProjectRole role,

        @Schema(description = "Tổng số Task được phân công")
        long totalTasks,

        @Schema(description = "Số Task cần làm (TODO)")
        long todoTasks,

        @Schema(description = "Số Task đang làm (IN_PROGRESS)")
        long inProgressTasks,

        @Schema(description = "Số Task đang duyệt (REVIEW)")
        long reviewTasks,

        @Schema(description = "Số Task đã hoàn thành (DONE)")
        long doneTasks,

        @Schema(description = "Số Task bị nghẽn (BLOCKED)")
        long blockedTasks,

        @Schema(description = "Số Task quá hạn (chưa hoàn thành và quá hạn chót)")
        long overdueTasks,

        @Schema(description = "Tỷ lệ hoàn thành công việc cá nhân (%)")
        int completionPercent
) {}

