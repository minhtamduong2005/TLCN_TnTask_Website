package com.tntask.modules.dashboard.dto;

import com.tntask.modules.sprint.entity.SprintStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Thống kê so sánh hiệu suất qua các Sprint (FR-DASH-03)")
public record SprintComparisonResponse(
        @Schema(description = "ID của Sprint")
        UUID sprintId,

        @Schema(description = "Tên Sprint")
        String sprintName,

        @Schema(description = "Mục tiêu Sprint")
        String goal,

        @Schema(description = "Ngày bắt đầu Sprint")
        LocalDate startDate,

        @Schema(description = "Ngày kết thúc Sprint")
        LocalDate endDate,

        @Schema(description = "Trạng thái Sprint (PLANNED, ACTIVE, COMPLETED)")
        SprintStatus status,

        @Schema(description = "Tổng số Task trong Sprint")
        long totalTasks,

        @Schema(description = "Số Task đã hoàn thành (DONE)")
        long completedTasks,

        @Schema(description = "Số Task chưa hoàn thành")
        long incompleteTasks,

        @Schema(description = "Số Task cần làm (TODO)")
        long todoTasks,

        @Schema(description = "Số Task đang làm (IN_PROGRESS)")
        long inProgressTasks,

        @Schema(description = "Số Task đang duyệt (REVIEW)")
        long reviewTasks,

        @Schema(description = "Số Task bị nghẽn (BLOCKED)")
        long blockedTasks,

        @Schema(description = "Số Task quá hạn trong Sprint")
        long overdueTasks,

        @Schema(description = "Tỷ lệ hoàn thành của Sprint (%)")
        int completionPercent
) {}

