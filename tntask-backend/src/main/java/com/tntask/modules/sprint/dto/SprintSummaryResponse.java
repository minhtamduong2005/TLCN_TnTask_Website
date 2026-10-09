package com.tntask.modules.sprint.dto;

import com.tntask.modules.sprint.entity.SprintStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Tóm tắt Sprint cho danh sách (FR-SPR-02).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SprintSummaryResponse {

    private UUID id;
    private UUID projectId;
    private String name;
    private String goal;
    private LocalDate startDate;
    private LocalDate endDate;
    private SprintStatus status;
    private SprintTaskStatsResponse stats;
    private Instant createdAt;
    private Instant updatedAt;
}
