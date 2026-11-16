package com.tntask.modules.notification.service;

import com.tntask.modules.notification.dto.NotificationListResponse;
import com.tntask.modules.notification.dto.NotificationResponse;
import com.tntask.modules.notification.entity.Notification;
import com.tntask.modules.notification.repository.NotificationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.auth.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    private UUID userId;
    private UUID notificationId;
    private Notification testNotification;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        notificationId = UUID.randomUUID();

        testNotification = Notification.builder()
                .id(notificationId)
                .userId(userId)
                .type("TASK_ASSIGNED")
                .title("Bạn có công việc mới")
                .content("Công việc: Fix bug đăng nhập")
                .isRead(false)
                .resourceType("TASK")
                .resourceId(UUID.randomUUID())
                .createdAt(Instant.now())
                .build();
    }

    @AfterEach
    void clearSync() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void recipient(UserStatus status) {
        User u = User.builder().email("r@tntask.com").fullName("R").status(status).build();
        u.setId(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(u));
    }

    @Test
    @DisplayName("Tạo thông báo: lưu ngay, chỉ đẩy WebSocket sau commit")
    void createNotification_PushOnlyAfterCommit() {
        recipient(UserStatus.ACTIVE);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        TransactionSynchronizationManager.initSynchronization();

        notificationService.createNotification(userId, "TASK_ASSIGNED", "T", "C", "TASK", UUID.randomUUID());

        verify(notificationRepository).save(any(Notification.class));
        verifyNoInteractions(messagingTemplate);
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(messagingTemplate).convertAndSend(eq("/topic/user/" + userId + "/notifications"), any(NotificationResponse.class));
    }

    @Test
    @DisplayName("Tạo thông báo: người nhận bị khóa thì bỏ qua")
    void createNotification_LockedRecipient_Skipped() {
        recipient(UserStatus.LOCKED);
        assertNull(notificationService.createNotification(userId, "TASK_ASSIGNED", "T", "C", "TASK", UUID.randomUUID()));
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    @DisplayName("Tạo thông báo: người nhận không tồn tại thì bỏ qua")
    void createNotification_UnknownRecipient_Skipped() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        assertNull(notificationService.createNotification(userId, "TASK_ASSIGNED", "T", "C", "TASK", UUID.randomUUID()));
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    @DisplayName("Tạo thông báo: Lưu Database và đẩy WebSocket thành công")
    void testCreateNotification_Success() {
        recipient(UserStatus.ACTIVE);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification n = invocation.getArgument(0);
            n.setId(notificationId);
            return n;
        });

        NotificationResponse response = notificationService.createNotification(
                userId,
                "TASK_ASSIGNED",
                "Bạn có công việc mới",
                "Công việc: Fix bug đăng nhập",
                "TASK",
                UUID.randomUUID()
        );

        assertNotNull(response);
        assertEquals("TASK_ASSIGNED", response.getType());
        assertEquals("Bạn có công việc mới", response.getTitle());
        assertFalse(response.isRead());

        verify(notificationRepository, times(1)).save(any(Notification.class));
        verify(messagingTemplate, times(1)).convertAndSend(
                eq("/topic/user/" + userId + "/notifications"),
                any(NotificationResponse.class)
        );
    }

    @Test
    @DisplayName("Lấy danh sách thông báo của người dùng: Trả về phân trang và số lượng chưa đọc")
    void testGetUserNotifications_Success() {
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(eq(userId), any(Pageable.class)))
                .thenReturn(List.of(testNotification));
        when(notificationRepository.countByUserIdAndIsReadFalse(userId)).thenReturn(1L);

        NotificationListResponse listResponse = notificationService.getUserNotifications(userId, 0, 20);

        assertNotNull(listResponse);
        assertEquals(1, listResponse.getNotifications().size());
        assertEquals(1L, listResponse.getUnreadCount());
        assertEquals("TASK_ASSIGNED", listResponse.getNotifications().get(0).getType());
    }

    @Test
    @DisplayName("Đánh dấu 1 thông báo là đã đọc: Cập nhật isRead thành true")
    void testMarkAsRead_Success() {
        when(notificationRepository.findByIdAndUserId(notificationId, userId))
                .thenReturn(Optional.of(testNotification));
        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse response = notificationService.markAsRead(notificationId, userId);

        assertNotNull(response);
        assertTrue(response.isRead());
        verify(notificationRepository, times(1)).save(testNotification);
    }

    @Test
    @DisplayName("Đánh dấu tất cả thông báo là đã đọc")
    void testMarkAllAsRead_Success() {
        doNothing().when(notificationRepository).markAllAsRead(userId);

        notificationService.markAllAsRead(userId);

        verify(notificationRepository, times(1)).markAllAsRead(userId);
    }
}

