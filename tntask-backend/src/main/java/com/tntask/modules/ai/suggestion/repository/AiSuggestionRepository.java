package com.tntask.modules.ai.suggestion.repository;

import com.tntask.modules.ai.suggestion.entity.AiSuggestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AiSuggestionRepository extends JpaRepository<AiSuggestion, UUID> {

    List<AiSuggestion> findByChatMessageIdOrderByCreatedAtDesc(UUID chatMessageId);

    List<AiSuggestion> findByMeetingTranscriptIdOrderByCreatedAtDesc(UUID meetingTranscriptId);

    long countByMeetingTranscriptId(UUID meetingTranscriptId);

    /** #78: khóa của các gợi ý còn chờ duyệt trước khi trích xuất lại. */
    @Query("SELECT s.type AS type, s.title AS title FROM AiSuggestion s WHERE s.meetingTranscriptId = :id AND s.status = 'PENDING'")
    List<AiSuggestionKeyView> findPendingKeysByMeetingTranscriptId(@Param("id") UUID meetingTranscriptId);

    /**
     * #68: chỉ xóa hàng còn PENDING tại thời điểm DELETE; gợi ý vừa được chấp nhận (và ai_trace_link của nó) không bị xóa.
     */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM AiSuggestion s WHERE s.meetingTranscriptId = :id AND s.status = 'PENDING'")
    int deletePendingByMeetingTranscriptId(@Param("id") UUID meetingTranscriptId);

    List<AiSuggestion> findByRelatedTaskIdOrderByCreatedAtDesc(UUID relatedTaskId);

    /**
     * #28: chuyển PENDING -> ACCEPTED nguyên tử; trả 0 nếu gợi ý đã được người khác xử lý.
     * Không clearAutomatically để entity đã nạp trong transaction vẫn được quản lý.
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE AiSuggestion s SET s.status = 'ACCEPTED' WHERE s.id = :id AND s.status = 'PENDING'")
    int markAcceptedIfPending(@Param("id") UUID id);

    /** #28: chuyển PENDING -> REJECTED nguyên tử; trả 0 nếu gợi ý đã được người khác xử lý. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE AiSuggestion s SET s.status = 'REJECTED' WHERE s.id = :id AND s.status = 'PENDING'")
    int markRejectedIfPending(@Param("id") UUID id);
}
