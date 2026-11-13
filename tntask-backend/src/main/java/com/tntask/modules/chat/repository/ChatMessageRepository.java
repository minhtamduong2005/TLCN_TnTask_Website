package com.tntask.modules.chat.repository;


import org.springframework.data.jpa.repository.EntityGraph;
import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.chat.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Collection;
import java.util.UUID;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    /**
     * Lấy danh sách tin nhắn kênh chung của Dự án (không thuộc task và không phải là reply).
     * Phân trang mới nhất trước (DESC) để hiển thị lịch sử chat.
     */
    @EntityGraph(attributePaths = "sender")
    Slice<ChatMessage> findByProjectIdAndTaskIdIsNullAndParentMessageIsNullOrderBySentAtDesc(
            UUID projectId, Pageable pageable
    );

    /**
     * Cursor-based pagination: Lấy tin nhắn kênh chung của Dự án trước một mốc thời gian sentAt.
     */
    @EntityGraph(attributePaths = "sender")
    Slice<ChatMessage> findByProjectIdAndTaskIdIsNullAndParentMessageIsNullAndSentAtBeforeOrderBySentAtDesc(
            UUID projectId, Instant sentAt, Pageable pageable
    );

    /**
     * Lấy danh sách tin nhắn thảo luận trong Task (không phải là reply).
     */
    @EntityGraph(attributePaths = "sender")
    Slice<ChatMessage> findByTaskIdAndParentMessageIsNullOrderBySentAtDesc(
            UUID taskId, Pageable pageable
    );

    /**
     * Cursor-based pagination: Lấy tin nhắn trong Task trước một mốc thời gian sentAt.
     */
    @EntityGraph(attributePaths = "sender")
    Slice<ChatMessage> findByTaskIdAndParentMessageIsNullAndSentAtBeforeOrderBySentAtDesc(
            UUID taskId, Instant sentAt, Pageable pageable
    );

    /**
     * Lấy toàn bộ các tin nhắn trả lời (Thread replies) của một tin nhắn gốc theo thứ tự thời gian tăng dần.
     */
    @EntityGraph(attributePaths = "sender")
    List<ChatMessage> findByParentMessageIdOrderBySentAtAsc(UUID parentMessageId);

    /**
     * Đếm số lượt trả lời (thread reply count) của một tin nhắn gốc.
     */
    long countByParentMessageId(UUID parentMessageId);

    /** #34: số lượt trả lời của nhiều tin gốc. */
    @Query("SELECT m.parentMessage.id AS id, COUNT(m) AS count FROM ChatMessage m WHERE m.parentMessage.id IN :parentIds GROUP BY m.parentMessage.id")
    List<IdCountProjection> countRepliesGroupedByParentIdIn(@Param("parentIds") Collection<UUID> parentIds);

    /**
     * Tìm kiếm tin nhắn kênh dự án (không thuộc công việc nào, gồm cả phản hồi trong thread) theo từ khóa (#33).
     * Từ khóa đã được escape với ký tự '!'.
     */
    @Query("""
        SELECT m FROM ChatMessage m
        WHERE m.project.id = :projectId
          AND m.task IS NULL
          AND LOWER(m.content) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!'
        ORDER BY m.sentAt DESC
    """)
    @EntityGraph(attributePaths = "sender")
    Slice<ChatMessage> searchChannelMessages(
            @Param("projectId") UUID projectId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    /**
     * Tìm kiếm tin nhắn thảo luận của một công việc theo từ khóa (#33). Từ khóa đã được escape với ký tự '!'.
     */
    @Query("""
        SELECT m FROM ChatMessage m
        WHERE m.project.id = :projectId
          AND m.task.id = :taskId
          AND LOWER(m.content) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!'
        ORDER BY m.sentAt DESC
    """)
    @EntityGraph(attributePaths = "sender")
    Slice<ChatMessage> searchTaskMessages(
            @Param("projectId") UUID projectId,
            @Param("taskId") UUID taskId,
            @Param("keyword") String keyword,
            Pageable pageable
    );
}
