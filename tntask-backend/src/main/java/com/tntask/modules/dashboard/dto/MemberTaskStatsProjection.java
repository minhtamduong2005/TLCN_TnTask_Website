package com.tntask.modules.dashboard.dto;

import java.util.UUID;

/**
 * Projection thống kê số lượng Task theo thành viên (FR-DASH-02).
 */
public interface MemberTaskStatsProjection {
    UUID getUserId();
    long getTotal();
    long getTodo();
    long getInProgress();
    long getReview();
    long getDone();
    long getBlocked();
    long getOverdue();
}

