package com.tntask.modules.task.dto;

import java.util.UUID;

/**
 * Số subtask (tổng và DONE) theo task, đếm theo lô (#24).
 */
public interface SubtaskCountProjection {
    UUID getTaskId();
    long getTotal();
    long getDone();
}
