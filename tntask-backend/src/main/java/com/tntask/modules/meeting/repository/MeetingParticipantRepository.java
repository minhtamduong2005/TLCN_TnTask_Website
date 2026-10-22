package com.tntask.modules.meeting.repository;

import com.tntask.modules.meeting.entity.MeetingParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, UUID> {

    List<MeetingParticipant> findByMeetingId(UUID meetingId);

    Optional<MeetingParticipant> findByMeetingIdAndUserId(UUID meetingId, UUID userId);

    boolean existsByMeetingIdAndUserId(UUID meetingId, UUID userId);

    @Query("SELECT p FROM MeetingParticipant p JOIN FETCH p.user WHERE p.meeting.id = :meetingId")
    List<MeetingParticipant> findByMeetingIdWithUser(@Param("meetingId") UUID meetingId);

    void deleteByMeetingIdAndUserId(UUID meetingId, UUID userId);
}
