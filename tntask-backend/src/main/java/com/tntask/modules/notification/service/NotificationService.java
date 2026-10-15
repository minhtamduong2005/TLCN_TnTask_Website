package com.tntask.modules.notification.service;

import com.tntask.modules.notification.dto.NotificationListResponse;
import com.tntask.modules.notification.dto.NotificationResponse;

import java.util.UUID;

public interface NotificationService {

    NotificationResponse createNotification(
            UUID userId,
            String type,
            String title,
            String content,
            String resourceType,
            UUID resourceId
    );

    NotificationListResponse getUserNotifications(UUID userId, int page, int size);

    NotificationResponse markAsRead(UUID notificationId, UUID userId);

    void markAllAsRead(UUID userId);
}
