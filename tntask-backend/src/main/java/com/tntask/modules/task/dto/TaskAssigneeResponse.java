package com.tntask.modules.task.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskAssigneeResponse {

    private UUID userId;
    private String fullName;
    private String email;
    private String avatarUrl;
    private Instant assignedAt;
}
