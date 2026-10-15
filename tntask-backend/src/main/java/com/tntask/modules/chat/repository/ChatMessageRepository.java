package com.tntask.modules.chat.repository;

import com.tntask.modules.chat.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    /**
     * Lấy danh sách tin nhắn kênh chung của Dự án (không thuộc task và không phải là reply).
     * Phân trang mới nhất trước (DESC) để hiển thị lịch sử chat.
     */
    Slice<ChatMessage> findByProjectIdAndTaskIdIsNullAndParentMessageIsNullOrderBySentAtDesc(
            UUID projectId, Pageable pageable
    );

    /**
     * Cursor-based pagination: Lấy tin nhắn kênh chung của Dự án trước một mốc thời gian sentAt.
     */
    Slice<ChatMessage> findByProjectIdAndTaskIdIsNullAndParentMessageIsNullAndSentAtBeforeOrderBySentAtDesc(
            UUID projectId, Instant sentAt, Pageable pageable
    );

    /**
     * Lấy danh sách tin nhắn thảo luận trong Task (không phải là reply).
     */
    Slice<ChatMessage> findByTaskIdAndParentMessageIsNullOrderBySentAtDesc(
            UUID taskId, Pageable pageable
    );

    /**
     * Cursor-based pagination: Lấy tin nhắn trong Task trước một mốc thời gian sentAt.
     */
    Slice<ChatMessage> findByTaskIdAndParentMessageIsNullAndSentAtBeforeOrderBySentAtDesc(
            UUID taskId, Instant sentAt, Pageable pageable
    );

    /**
     * Lấy toàn bộ các tin nhắn trả lời (Thread replies) của một tin nhắn gốc theo thứ tự thời gian tăng dần.
     */
    List<ChatMessage> findByParentMessageIdOrderBySentAtAsc(UUID parentMessageId);

    /**
     * Đếm số lượt trả lời (thread reply count) của một tin nhắn gốc.
     */
    long countByParentMessageId(UUID parentMessageId);

    /**
     * Tìm kiếm tin nhắn theo từ khóa trong phạm vi Dự án.
     */
    @Query("""
        SELECT m FROM ChatMessage m
        WHERE m.project.id = :projectId
          AND LOWER(m.content) LIKE LOWER(CONCAT('%', :keyword, '%'))
        ORDER BY m.sentAt DESC
    """)
    Slice<ChatMessage> searchMessagesInProject(
            @Param("projectId") UUID projectId,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}
