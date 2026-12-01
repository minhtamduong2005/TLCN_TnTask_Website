package com.tntask.modules.activitylog.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.activitylog.dto.ActivityLogPageResponse;
import com.tntask.modules.activitylog.dto.ActivityLogResponse;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/projects/{projectId}")
@RequiredArgsConstructor
@Tag(name = "Activity Log", description = "API Nhật ký hoạt động dự án (SRS Mục 3.13, FR-LOG-01 -> FR-LOG-03)")
public class ActivityLogController {

    private final ActivityLogService activityLogService;

    @GetMapping("/activity-logs")
    @Operation(
            summary = "Xem nhật ký hoạt động theo Project (FR-LOG-02)",
            description = "Lấy danh sách nhật ký các hoạt động quan trọng trong dự án, hỗ trợ lọc theo loại hành động, người thực hiện, loại đối tượng và mốc thời gian"
    )
    public ResponseEntity<BaseResponse<ActivityLogPageResponse>> getProjectActivityLogs(
            @PathVariable UUID projectId,
            @RequestParam(required = false) ActivityAction action,
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        PageRequest pageRequest = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)), Sort.by(Sort.Direction.DESC, "timestamp"));
        ActivityLogPageResponse response = activityLogService.getProjectLogs(
                projectId, currentUser.getId(), action, userId, resourceType, fromTime, toTime, pageRequest
        );
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/tasks/{taskId}/activity-logs")
    @Operation(
            summary = "Xem nhật ký hoạt động theo Task cụ thể (FR-LOG-03)",
            description = "Lấy toàn bộ lịch sử cập nhật và thao tác của một Task cụ thể trong dự án"
    )
    public ResponseEntity<BaseResponse<List<ActivityLogResponse>>> getTaskActivityLogs(
            @PathVariable UUID projectId,
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<ActivityLogResponse> response = activityLogService.getTaskLogs(
                projectId, taskId, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok(response));
    }
}

