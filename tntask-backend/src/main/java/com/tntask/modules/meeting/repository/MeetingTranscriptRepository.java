package com.tntask.modules.meeting.repository;

import com.tntask.modules.meeting.entity.MeetingTranscript;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MeetingTranscriptRepository extends JpaRepository<MeetingTranscript, UUID> {

    Optional<MeetingTranscript> findByMeetingId(UUID meetingId);

    boolean existsByMeetingId(UUID meetingId);
}
