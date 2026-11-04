package com.tntask.modules.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminWorkspaceSummaryResponse {
    private UUID id;
    private String name;
    private String description;
    private String avatarUrl;
    private Instant createdAt;
    private UUID ownerId;
    private String ownerName;
    private String ownerEmail;
    private long membersCount;
    private long projectsCount;
    private boolean suspended;
    private Instant suspendedAt;
    private String suspensionReason;
}

