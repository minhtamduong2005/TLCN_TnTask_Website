package com.tntask.modules.task.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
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
public class TaskResponse {

    private UUID id;
    private UUID projectId;
    private UUID sprintId;
    private String sprintName;
    private String title;
    private String description;
    private String priority;
    private String status;
    private LocalDate deadline;
    private String label;
    private boolean needsReassignment;
    @JsonIgnore
    @Setter(AccessLevel.NONE)
    private boolean isOverdue;

    @JsonProperty("isOverdue")
    public boolean isOverdue() {
        return isOverdue;
    }

    @JsonProperty("overdue")
    public boolean getOverdueFlag() {
        return isOverdue;
    }
    private List<TaskAssigneeResponse> assignees;
    private int totalSubtasks;
    private int doneSubtasks;
    private int dependencyCount;
    private Instant createdAt;
    private Instant updatedAt;
}
