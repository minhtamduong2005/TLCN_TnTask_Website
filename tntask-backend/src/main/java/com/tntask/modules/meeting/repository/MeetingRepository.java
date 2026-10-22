package com.tntask.modules.meeting.repository;

import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MeetingRepository extends JpaRepository<Meeting, UUID> {

    List<Meeting> findByProjectIdOrderByScheduledTimeDesc(UUID projectId);

    List<Meeting> findByProjectIdAndStatusOrderByScheduledTimeDesc(UUID projectId, MeetingStatus status);

    @Query("SELECT m FROM Meeting m WHERE m.project.workspace.id = :workspaceId ORDER BY m.scheduledTime DESC")
    List<Meeting> findByWorkspaceIdOrderByScheduledTimeDesc(@Param("workspaceId") UUID workspaceId);

    @Query("SELECT m FROM Meeting m WHERE m.project.workspace.id = :workspaceId AND m.status = :status ORDER BY m.scheduledTime DESC")
    List<Meeting> findByWorkspaceIdAndStatusOrderByScheduledTimeDesc(
            @Param("workspaceId") UUID workspaceId,
            @Param("status") MeetingStatus status
    );

    @Query("SELECT m FROM Meeting m JOIN m.participants p WHERE p.user.id = :userId AND m.status IN ('SCHEDULED', 'ONGOING') ORDER BY m.scheduledTime ASC")
    List<Meeting> findUpcomingOrOngoingMeetingsForUser(@Param("userId") UUID userId);

    @Query("SELECT m FROM Meeting m LEFT JOIN FETCH m.participants p LEFT JOIN FETCH p.user WHERE m.id = :id")
    Optional<Meeting> findByIdWithParticipants(@Param("id") UUID id);
}
