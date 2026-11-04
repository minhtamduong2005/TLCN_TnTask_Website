package com.tntask.modules.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Thống kê tiến độ công việc trong Project (FR-PRJ-10, FR-DASH-01)")
public record ProjectTaskStatsResponse(
        @Schema(description = "Tổng số Task", example = "12")
        long total,

        @Schema(description = "Số Task cần làm (TODO)", example = "3")
        long todo,

        @Schema(description = "Số Task đang làm (IN_PROGRESS)", example = "4")
        long inProgress,

        @Schema(description = "Số Task đang duyệt (REVIEW)", example = "2")
        long review,

        @Schema(description = "Số Task đã hoàn thành (DONE)", example = "3")
        long done,

        @Schema(description = "Số Task bị nghẽn (BLOCKED)", example = "0")
        long blocked,

        @Schema(description = "Số Task quá hạn (chưa hoàn thành và quá hạn chót)", example = "2")
        long overdue,

        @Schema(description = "Tỷ lệ hoàn thành (%)", example = "25")
        int completionPercent
) {
    public static ProjectTaskStatsResponse of(
            long total,
            long todo,
            long inProgress,
            long review,
            long done,
            long blocked,
            long overdue
    ) {
        int percent = total > 0 ? (int) Math.round(((double) done / total) * 100) : 0;
        return new ProjectTaskStatsResponse(total, todo, inProgress, review, done, blocked, overdue, percent);
    }

    public static ProjectTaskStatsResponse of(
            long total,
            long todo,
            long inProgress,
            long review,
            long done,
            long blocked
    ) {
        return of(total, todo, inProgress, review, done, blocked, 0);
    }
}
