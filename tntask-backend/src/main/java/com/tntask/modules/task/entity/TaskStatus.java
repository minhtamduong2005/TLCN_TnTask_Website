package com.tntask.modules.task.entity;

/**
 * Trạng thái của Task theo luồng Kanban (SRS Mục 3.5.2 FR-TASK-08 & Mục 3.5.4).
 */
public enum TaskStatus {
    TODO,
    IN_PROGRESS,
    REVIEW,
    DONE,
    BLOCKED
}
