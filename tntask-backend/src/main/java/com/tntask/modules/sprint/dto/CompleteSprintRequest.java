package com.tntask.modules.sprint.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Request khi kết thúc Sprint (FR-SPR-06).
 * moveToSprintId: ID của Sprint đích (PLANNED) để chuyển các Task chưa hoàn thành sang.
 * Nếu moveToSprintId = null -> toàn bộ Task chưa hoàn thành sẽ được chuyển về Backlog.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteSprintRequest {

    private UUID moveToSprintId;
}
