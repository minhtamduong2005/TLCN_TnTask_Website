package com.tntask.modules.activitylog.service;

import com.tntask.modules.activitylog.dto.ActivityLogPageResponse;
import com.tntask.modules.activitylog.dto.ActivityLogResponse;
import com.tntask.modules.activitylog.entity.ActivityAction;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ActivityLogService {

    /**
     * Ghi nhận bất đồng bộ một hành động vào Activity Log (FR-LOG-01, NFR-PERF-01).
     */
    void log(UUID userId, UUID projectId, ActivityAction action, String resourceType, UUID resourceId, String resourceName, String description);

    /**
     * Lấy nhật ký hoạt động theo phạm vi Project (FR-LOG-02) kèm bộ lọc và phân trang.
     */
    ActivityLogPageResponse getProjectLogs(UUID projectId, UUID currentUserId, ActivityAction action, UUID userId, String resourceType, Instant fromTime, Instant toTime, Pageable pageable);

    /**
     * Lấy lịch sử hoạt động của một Task cụ thể (FR-LOG-03).
     */
    List<ActivityLogResponse> getTaskLogs(UUID projectId, UUID taskId, UUID currentUserId);
}

