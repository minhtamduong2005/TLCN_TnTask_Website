package com.tntask.modules.task.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * TaskWebSocketEvent — Payload sự kiện thời gian thực cho Bảng Kanban (FR-KANBAN-03).
 * Được phát tới destination /topic/projects/{projectId}/tasks khi có bất kỳ thay đổi nào.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskWebSocketEvent {

    public enum EventType {
        STATUS_UPDATED,
        TASK_CREATED,
        TASK_UPDATED,
        TASK_DELETED,
        ASSIGNEES_UPDATED
    }

    private EventType eventType;
    private UUID projectId;
    private UUID taskId;
    private UUID sprintId;
    private String status;
    private TaskResponse task;
    private UUID updatedByUserId;
    private String warningMessage;
    // #23: mã cảnh báo mềm (DEPENDENCIES_NOT_DONE | SUBTASKS_NOT_DONE) và tham số, để frontend dịch qua i18n
    private String warningCode;
    private Map<String, String> warningParams;
    private Instant timestamp;
}
