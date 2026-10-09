package com.tntask.modules.sprint.dto;

import com.tntask.modules.task.dto.TaskAssigneeResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SprintTaskResponse {

    private UUID id;
    private UUID projectId;
    private UUID sprintId;
    private String title;
    private String description;
    private String priority;
    private String status;
    private LocalDate deadline;
    private String label;
    private boolean needsReassignment;
    private List<TaskAssigneeResponse> assignees;
    private Instant createdAt;
}
