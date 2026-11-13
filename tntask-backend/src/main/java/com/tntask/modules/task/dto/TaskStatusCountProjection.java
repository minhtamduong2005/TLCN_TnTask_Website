package com.tntask.modules.task.dto;

import java.util.UUID;

/**
 * Số task theo trạng thái, gộp theo project hoặc sprint (groupId), đếm theo lô (#15).
 */
public interface TaskStatusCountProjection {
    UUID getGroupId();
    String getStatus();
    long getCount();
}
