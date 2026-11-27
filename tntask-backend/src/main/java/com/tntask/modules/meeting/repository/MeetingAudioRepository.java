package com.tntask.modules.meeting.repository;

import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.meeting.entity.MeetingAudio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface MeetingAudioRepository extends JpaRepository<MeetingAudio, UUID> {

    long countByMeetingId(UUID meetingId);

    long countByMeetingIdAndUserId(UUID meetingId, UUID userId);

    /** File ghi âm của một cuộc họp kèm người ghi, theo thứ tự bắt đầu ghi (job tạo biên bản dùng). */
    @Query("SELECT a FROM MeetingAudio a JOIN FETCH a.user WHERE a.meeting.id = :meetingId ORDER BY a.recordingStartedAt ASC")
    List<MeetingAudio> findByMeetingIdWithUser(@Param("meetingId") UUID meetingId);

    /** Những người đã gửi ít nhất một file (hook "đủ file chưa"). */
    @Query("SELECT DISTINCT a.user.id FROM MeetingAudio a WHERE a.meeting.id = :meetingId")
    List<UUID> findDistinctUserIdsByMeetingId(@Param("meetingId") UUID meetingId);

    /** Số file ghi âm của nhiều cuộc họp (danh sách cuộc họp). */
    @Query("SELECT a.meeting.id AS id, COUNT(a) AS count FROM MeetingAudio a WHERE a.meeting.id IN :meetingIds GROUP BY a.meeting.id")
    List<IdCountProjection> countGroupedByMeetingIdIn(@Param("meetingIds") Collection<UUID> meetingIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM MeetingAudio a WHERE a.meeting.id = :meetingId")
    int deleteByMeetingId(@Param("meetingId") UUID meetingId);

    /** Cuộc họp có file ghi âm cũ hơn cutoff và không có job tạo biên bản đang chờ/chạy (dọn file quá hạn). */
    @Query("SELECT DISTINCT a.meeting.id FROM MeetingAudio a WHERE a.createdAt < :cutoff AND NOT EXISTS ("
            + "SELECT 1 FROM MeetingTranscript t WHERE t.meeting = a.meeting "
            + "AND t.processingStatus = com.tntask.modules.meeting.entity.TranscriptStatus.PROCESSING)")
    List<UUID> findMeetingIdsWithExpiredAudio(@Param("cutoff") Instant cutoff);

    /** Xoá ghi âm của một cuộc họp, trừ khi lúc này đã có job tạo biên bản đang chờ/chạy (vd. vừa bấm "Phân tích lại"). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM MeetingAudio a WHERE a.meeting.id = :meetingId AND NOT EXISTS ("
            + "SELECT 1 FROM MeetingTranscript t WHERE t.meeting.id = :meetingId "
            + "AND t.processingStatus = com.tntask.modules.meeting.entity.TranscriptStatus.PROCESSING)")
    int deleteByMeetingIdUnlessProcessing(@Param("meetingId") UUID meetingId);
}
