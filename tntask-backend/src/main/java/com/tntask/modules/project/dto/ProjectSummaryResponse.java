package com.tntask.modules.project.dto;

import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.entity.ProjectStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Thông tin tóm tắt của Project phục vụ danh sách thẻ (FR-PRJ-02, FR-DASH-01)")
public record ProjectSummaryResponse(
        @Schema(description = "ID của Project")
        UUID id,

        @Schema(description = "ID của Workspace chứa Project")
        UUID workspaceId,

        @Schema(description = "Tên dự án")
        String name,

        @Schema(description = "Mô tả dự án")
        String description,

        @Schema(description = "Ngày bắt đầu")
        LocalDate startDate,

        @Schema(description = "Ngày kết thúc dự kiến")
        LocalDate endDate,

        @Schema(description = "Trạng thái dự án")
        ProjectStatus status,

        @Schema(description = "Số lượng thành viên đang hoạt động")
        long memberCount,

        @Schema(description = "Thống kê tiến độ Task")
        ProjectTaskStatsResponse taskStats,

        @Schema(description = "Số lượng Sprint đang hoạt động (ACTIVE)")
        long activeSprintsCount,

        @Schema(description = "Số lượng Task quá hạn")
        long overdueTasksCount,

        @Schema(description = "Vai trò của người dùng hiện tại trong dự án")
        ProjectRole currentUserRole,

        @Schema(description = "Thời điểm tạo")
        Instant createdAt
) {}
