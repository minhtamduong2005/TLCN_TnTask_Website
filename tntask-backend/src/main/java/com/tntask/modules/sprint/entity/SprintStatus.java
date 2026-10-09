package com.tntask.modules.sprint.entity;

/**
 * Vòng đời trạng thái của Sprint (SRS Mục 3.4.3).
 *   - PLANNED: Chưa bắt đầu
 *   - ACTIVE: Đang diễn ra (tối đa 1 Sprint Active tại một thời điểm trong 1 Project)
 *   - COMPLETED: Đã hoàn thành (không quay lại trạng thái trước)
 */
public enum SprintStatus {
    PLANNED,
    ACTIVE,
    COMPLETED
}
