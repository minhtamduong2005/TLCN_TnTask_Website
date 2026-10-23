package com.tntask.modules.meeting.repository;

import com.tntask.modules.meeting.entity.MeetingTranscript;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MeetingTranscriptRepository extends JpaRepository<MeetingTranscript, UUID> {

    Optional<MeetingTranscript> findByMeetingId(UUID meetingId);

    boolean existsByMeetingId(UUID meetingId);

    /**
     * Batch-load transcripts cho nhiều meetingId cùng lúc — tránh N+1 query khi lấy danh sách cuộc họp.
     */
    List<MeetingTranscript> findByMeetingIdIn(List<UUID> meetingIds);
}
