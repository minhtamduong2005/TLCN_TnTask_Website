package com.tntask.modules.notification.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.tx.AfterCommit;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.notification.dto.NotificationListResponse;
import com.tntask.modules.notification.dto.NotificationResponse;
import com.tntask.modules.notification.entity.Notification;
import com.tntask.modules.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Value("${app.notification.max-page-size:50}")
    private int maxPageSize;

    @Override
    @Transactional
    public NotificationResponse createNotification(
            UUID userId,
            String type,
            String title,
            String content,
            String resourceType,
            UUID resourceId
    ) {
        // #46: người nhận không còn hoặc bị khóa thì không tạo thông báo
        User recipient = userRepository.findById(userId).orElse(null);
        if (recipient == null || recipient.getStatus() == UserStatus.LOCKED) {
            log.debug("Bỏ qua thông báo {} cho user {}: không tồn tại hoặc bị khóa", type, userId);
            return null;
        }

        Notification notification = Notification.builder()
                .userId(userId)
                .type(type)
                .title(title)
                .content(content)
                .isRead(false)
                .resourceType(resourceType)
                .resourceId(resourceId)
                .build();

        Notification saved = notificationRepository.save(notification);
        NotificationResponse response = mapToResponse(saved);

        // #45: chỉ đẩy WebSocket sau khi giao dịch của nơi gọi commit (rollback thì không đẩy)
        AfterCommit.run(() -> messagingTemplate.convertAndSend("/topic/user/" + userId + "/notifications", response));

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationListResponse getUserNotifications(UUID userId, int page, int size) {
        int pageSize = Math.max(1, Math.min(size, maxPageSize > 0 ? maxPageSize : 50));
        int pageIndex = Math.max(0, page);

        List<Notification> list = notificationRepository.findByUserIdOrderByCreatedAtDesc(
                userId, PageRequest.of(pageIndex, pageSize)
        );

        long unreadCount = notificationRepository.countByUserIdAndIsReadFalse(userId);

        List<NotificationResponse> responses = list.stream()
                .map(this::mapToResponse)
                .toList();

        return NotificationListResponse.builder()
                .notifications(responses)
                .unreadCount(unreadCount)
                .build();
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(UUID notificationId, UUID userId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new AppException("Không tìm thấy thông báo", HttpStatus.NOT_FOUND));

        notification.setRead(true);
        Notification saved = notificationRepository.save(notification);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public void markAllAsRead(UUID userId) {
        notificationRepository.markAllAsRead(userId);
    }

    private NotificationResponse mapToResponse(Notification n) {
        return NotificationResponse.builder()
                .id(n.getId())
                .userId(n.getUserId())
                .type(n.getType())
                .title(n.getTitle())
                .content(n.getContent())
                .isRead(n.isRead())
                .createdAt(n.getCreatedAt())
                .resourceType(n.getResourceType())
                .resourceId(n.getResourceId())
                .build();
    }
}
