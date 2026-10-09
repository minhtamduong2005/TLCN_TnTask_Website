package com.tntask.modules.sprint.dto;

import com.tntask.modules.sprint.entity.SprintStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Chi tiết Sprint (FR-SPR-03).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SprintDetailResponse {

    private UUID id;
    private UUID projectId;
    private String name;
    private String goal;
    private LocalDate startDate;
    private LocalDate endDate;
    private SprintStatus status;
    private SprintTaskStatsResponse stats;
    private List<SprintTaskResponse> tasks;
    private Instant createdAt;
    private Instant updatedAt;
}
