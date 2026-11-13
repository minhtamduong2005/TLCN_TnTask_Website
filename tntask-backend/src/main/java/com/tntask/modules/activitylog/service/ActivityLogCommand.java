package com.tntask.modules.activitylog.service;

import com.tntask.modules.activitylog.entity.ActivityAction;

import java.util.UUID;

/** Tham số của một dòng nhật ký, chuyển từ luồng nghiệp vụ sang luồng ghi (#44). */
public record ActivityLogCommand(
        UUID userId,
        UUID projectId,
        ActivityAction action,
        String resourceType,
        UUID resourceId,
        String resourceName,
        String description
) {
}
