package com.tntask.modules.dashboard.dto;

import java.util.UUID;

/**
 * Projection thống kê số lượng Task theo Sprint (FR-DASH-03).
 */
public interface SprintTaskStatsProjection {
    UUID getSprintId();
    long getTotal();
    long getTodo();
    long getInProgress();
    long getReview();
    long getDone();
    long getBlocked();
    long getOverdue();
}

