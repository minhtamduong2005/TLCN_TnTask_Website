package com.tntask.modules.sprint.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import com.tntask.modules.sprint.entity.SprintStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Theo dõi tiến độ Sprint (FR-SPR-08).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SprintProgressResponse {

    private UUID sprintId;
    private String sprintName;
    private SprintStatus status;
    private LocalDate startDate;
    private LocalDate endDate;
    private long daysTotal;
    private long daysRemaining;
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
    private SprintTaskStatsResponse stats;
}
