package com.tntask.modules.activitylog.entity;

/**
 * Các loại hành động được ghi nhận vào Activity Log (SRS Mục 3.13, FR-LOG-01).
 */
public enum ActivityAction {
    // Task
    TASK_CREATED,
    TASK_UPDATED,
    TASK_STATUS_CHANGED,
    TASK_ASSIGNED,
    TASK_UNASSIGNED,
    TASK_DELETED,

    // Subtask
    SUBTASK_CREATED,
    SUBTASK_STATUS_CHANGED,
    SUBTASK_DELETED,

    // Sprint
    SPRINT_CREATED,
    SPRINT_UPDATED,
    SPRINT_STARTED,
    SPRINT_COMPLETED,
    SPRINT_DELETED,

    // Project (#44)
    PROJECT_CREATED,
    PROJECT_UPDATED,
    PROJECT_ARCHIVED,
    PROJECT_UNARCHIVED,
    PROJECT_DELETED,

    // Meeting (#41)
    MEETING_CREATED,
    MEETING_UPDATED,
    MEETING_STARTED,
    MEETING_CANCELLED,
    MEETING_ENDED,
    MEETING_TRANSCRIPT_SUBMITTED,

    // Project Member
    MEMBER_ADDED,
    MEMBER_ROLE_CHANGED,
    MEMBER_REMOVED,

    // AI
    AI_PROPOSAL_CONFIRMED,
    AI_PROPOSAL_REJECTED
}

