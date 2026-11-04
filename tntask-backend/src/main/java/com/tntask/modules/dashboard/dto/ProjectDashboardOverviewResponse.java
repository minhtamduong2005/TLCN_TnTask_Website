package com.tntask.modules.dashboard.dto;

import com.tntask.modules.project.dto.ProjectTaskStatsResponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Thông tin Dashboard tổng quan Project (FR-DASH-01, FR-DASH-04)")
public record ProjectDashboardOverviewResponse(
        @Schema(description = "ID của Project")
        UUID projectId,

        @Schema(description = "Tên dự án")
        String projectName,

        @Schema(description = "ID Sprint được chọn lọc (nếu có, null nếu xem toàn dự án)")
        UUID selectedSprintId,

        @Schema(description = "Thống kê Task chi tiết theo từng trạng thái")
        ProjectTaskStatsResponse taskStats,

        @Schema(description = "Số lượng Sprint đang hoạt động (ACTIVE)")
        long activeSprintsCount,

        @Schema(description = "Tổng số Task quá hạn (chưa hoàn thành và quá hạn chót)")
        long overdueTasksCount,

        @Schema(description = "Tổng số thành viên trong dự án")
        long totalMembersCount,

        @Schema(description = "Tỷ lệ hoàn thành tổng thể (%)")
        int completionPercent
) {}

