package com.tntask.modules.sprint.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Thống kê Task theo trạng thái trong Sprint (SRS FR-SPR-08).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SprintTaskStatsResponse {

    private long total;
    private long todo;
    private long inProgress;
    private long review;
    private long done;
    private long blocked;
    private int completionPercent;

    public static SprintTaskStatsResponse of(
            long total,
            long todo,
            long inProgress,
            long review,
            long done,
            long blocked
    ) {
        int percent = total > 0 ? (int) Math.round(((double) done / total) * 100) : 0;
        return new SprintTaskStatsResponse(total, todo, inProgress, review, done, blocked, percent);
    }
}
