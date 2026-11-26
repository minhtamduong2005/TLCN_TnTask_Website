package com.tntask.modules.meeting.repository;

import com.tntask.modules.meeting.entity.MeetingTranscript;
import com.tntask.modules.meeting.entity.TranscriptAiStatus;
import com.tntask.modules.meeting.entity.TranscriptStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MeetingTranscriptRepository extends JpaRepository<MeetingTranscript, UUID> {

    @Query("SELECT mt FROM MeetingTranscript mt WHERE mt.meeting.id = :meetingId")
    Optional<MeetingTranscript> findByMeetingId(@Param("meetingId") UUID meetingId);

    /**
     * Khóa hàng biên bản (SELECT ... FOR UPDATE) để hai lần trích xuất AI cho cùng một biên bản chạy lần lượt
     * (module ai, extractSignalsFromMeeting): lần sau thấy và thay gợi ý PENDING của lần trước thay vì lưu trùng.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM MeetingTranscript t WHERE t.id = :id")
    Optional<MeetingTranscript> lockById(@Param("id") UUID id);

    @Query("SELECT COUNT(mt) > 0 FROM MeetingTranscript mt WHERE mt.meeting.id = :meetingId")
    boolean existsByMeetingId(@Param("meetingId") UUID meetingId);

    /**
     * Batch-load transcripts cho nhiều meetingId cùng lúc — tránh N+1 query khi lấy danh sách cuộc họp.
     */
    @Query("SELECT mt FROM MeetingTranscript mt WHERE mt.meeting.id IN :meetingIds")
    List<MeetingTranscript> findByMeetingIdIn(@Param("meetingIds") List<UUID> meetingIds);

    // ===== Job ghi âm (phiên R2). processingStartedAt là "vé" của lần chạy: chỉ lần chạy giữ đúng vé mới được ghi kết quả. =====

    /** Nhận bước 1 (tạo biên bản từ ghi âm): chỉ một lần chạy thắng khi transcript AUDIO đang PROCESSING và chưa có ai nhận. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingTranscript t SET t.processingStartedAt = :token WHERE t.id = :id "
            + "AND t.processingStatus = com.tntask.modules.meeting.entity.TranscriptStatus.PROCESSING "
            + "AND t.source = com.tntask.modules.meeting.entity.TranscriptSource.AUDIO "
            + "AND t.processingStartedAt IS NULL")
    int claimTranscription(@Param("id") UUID id, @Param("token") Instant token);

    /** Kết thúc bước 1 (COMPLETED / NO_DATA / FAILED), chỉ khi vé còn đúng (không bị nộp tay hay chạy lại chen ngang). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingTranscript t SET t.content = :content, t.processingStatus = :status, t.errorMessage = :error, "
            + "t.processingStartedAt = NULL WHERE t.id = :id "
            + "AND t.processingStatus = com.tntask.modules.meeting.entity.TranscriptStatus.PROCESSING "
            + "AND t.source = com.tntask.modules.meeting.entity.TranscriptSource.AUDIO "
            + "AND t.processingStartedAt = :token")
    int finishTranscription(@Param("id") UUID id, @Param("token") Instant token, @Param("content") String content,
                            @Param("status") TranscriptStatus status, @Param("error") String error);

    /** Nhận bước AI: biên bản COMPLETED và AI chưa chạy. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingTranscript t SET t.aiStatus = com.tntask.modules.meeting.entity.TranscriptAiStatus.RUNNING, "
            + "t.processingStartedAt = :token, t.errorMessage = NULL WHERE t.id = :id "
            + "AND t.processingStatus = com.tntask.modules.meeting.entity.TranscriptStatus.COMPLETED "
            + "AND t.aiStatus <> com.tntask.modules.meeting.entity.TranscriptAiStatus.RUNNING")
    int claimAi(@Param("id") UUID id, @Param("token") Instant token);

    /** Kết thúc bước AI (DONE / FAILED), chỉ khi vé còn đúng. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingTranscript t SET t.aiStatus = :status, t.errorMessage = :error, t.processingStartedAt = NULL "
            + "WHERE t.id = :id AND t.aiStatus = com.tntask.modules.meeting.entity.TranscriptAiStatus.RUNNING "
            + "AND t.processingStartedAt = :token")
    int finishAi(@Param("id") UUID id, @Param("token") Instant token,
                 @Param("status") TranscriptAiStatus status, @Param("error") String error);

    /** R2.6: bước 1 đã nhận nhưng treo quá lâu (server khởi động lại giữa chừng). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingTranscript t SET t.processingStatus = com.tntask.modules.meeting.entity.TranscriptStatus.FAILED, "
            + "t.errorMessage = :error, t.processingStartedAt = NULL "
            + "WHERE t.processingStatus = com.tntask.modules.meeting.entity.TranscriptStatus.PROCESSING "
            + "AND t.processingStartedAt < :cutoff")
    int failStaleTranscriptions(@Param("cutoff") Instant cutoff, @Param("error") String error);

    /** R2.6: bước AI treo quá lâu. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE MeetingTranscript t SET t.aiStatus = com.tntask.modules.meeting.entity.TranscriptAiStatus.FAILED, "
            + "t.errorMessage = :error, t.processingStartedAt = NULL "
            + "WHERE t.aiStatus = com.tntask.modules.meeting.entity.TranscriptAiStatus.RUNNING "
            + "AND t.processingStartedAt < :cutoff")
    int failStaleAi(@Param("cutoff") Instant cutoff, @Param("error") String error);

    /** Cuộc họp có transcript AUDIO đang chờ job mà chưa ai nhận (mất lịch hẹn khi server khởi động lại). */
    @Query("SELECT t.meeting.id FROM MeetingTranscript t "
            + "WHERE t.processingStatus = com.tntask.modules.meeting.entity.TranscriptStatus.PROCESSING "
            + "AND t.source = com.tntask.modules.meeting.entity.TranscriptSource.AUDIO "
            + "AND t.processingStartedAt IS NULL")
    List<UUID> findMeetingIdsAwaitingTranscription();
}
