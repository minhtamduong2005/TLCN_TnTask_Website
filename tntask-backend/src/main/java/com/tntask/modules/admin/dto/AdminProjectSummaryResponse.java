package com.tntask.modules.admin.dto;

import com.tntask.modules.project.entity.ProjectStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminProjectSummaryResponse {
    private UUID id;
    private String name;
    private String description;
    private UUID workspaceId;
    private String workspaceName;
    private ProjectStatus status;
    private LocalDate startDate;
    private LocalDate endDate;
    private Instant createdAt;
    private long membersCount;
    private long tasksCount;
    private boolean suspended;
    private Instant suspendedAt;
    private String suspensionReason;
}

