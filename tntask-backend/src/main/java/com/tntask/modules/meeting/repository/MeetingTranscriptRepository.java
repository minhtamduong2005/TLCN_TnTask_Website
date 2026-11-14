package com.tntask.modules.meeting.repository;

import com.tntask.modules.meeting.entity.MeetingTranscript;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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
}
