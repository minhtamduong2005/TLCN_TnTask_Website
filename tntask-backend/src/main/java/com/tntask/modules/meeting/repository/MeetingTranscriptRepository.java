package com.tntask.modules.meeting.repository;

import com.tntask.modules.meeting.entity.MeetingTranscript;
import org.springframework.data.jpa.repository.JpaRepository;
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

    @Query("SELECT COUNT(mt) > 0 FROM MeetingTranscript mt WHERE mt.meeting.id = :meetingId")
    boolean existsByMeetingId(@Param("meetingId") UUID meetingId);

    /**
     * Batch-load transcripts cho nhiều meetingId cùng lúc — tránh N+1 query khi lấy danh sách cuộc họp.
     */
    @Query("SELECT mt FROM MeetingTranscript mt WHERE mt.meeting.id IN :meetingIds")
    List<MeetingTranscript> findByMeetingIdIn(@Param("meetingIds") List<UUID> meetingIds);
}
