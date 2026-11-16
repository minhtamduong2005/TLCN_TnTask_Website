package com.tntask.modules.notification.repository;

import com.tntask.modules.notification.entity.Notification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    long countByUserIdAndIsReadFalse(UUID userId);

    Optional<Notification> findByIdAndUserId(UUID id, UUID userId);

    @Modifying
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.userId = :userId AND n.isRead = false")
    void markAllAsRead(@Param("userId") UUID userId);

    boolean existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter(UUID userId, String type, UUID resourceId, java.time.Instant after);

    /** #45: thông báo chỉ gửi một lần cho mỗi (user, loại, đối tượng) — task quá hạn, cuộc họp sắp diễn ra. */
    boolean existsByUserIdAndTypeAndResourceId(UUID userId, String type, UUID resourceId);
}
