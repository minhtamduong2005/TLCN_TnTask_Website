package com.tntask.modules.meeting.repository;

import org.springframework.data.jpa.repository.EntityGraph;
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

    @EntityGraph(attributePaths = {"project", "project.workspace", "organizer"})
    List<Meeting> findByProjectIdOrderByScheduledTimeDesc(UUID projectId);

    @EntityGraph(attributePaths = {"project", "project.workspace", "organizer"})
    List<Meeting> findByProjectIdAndStatusOrderByScheduledTimeDesc(UUID projectId, MeetingStatus status);

    /**
     * #35 / BR-PRJ-05, BR-ACL-04: cuộc họp trong workspace thuộc project chưa xóa mà user được truy cập
     * (owner workspace thấy mọi project, người khác chỉ thấy project mình là thành viên ACTIVE).
     */
    @Query("""
        SELECT m FROM Meeting m
        WHERE m.project.workspace.id = :workspaceId
          AND m.project.deletedAt IS NULL
          AND (
              :isWorkspaceOwner = true
              OR EXISTS (
                  SELECT 1 FROM ProjectMember pm
                  WHERE pm.project = m.project
                    AND pm.user.id = :userId
                    AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE
              )
          )
        ORDER BY m.scheduledTime DESC
    """)
    @EntityGraph(attributePaths = {"project", "project.workspace", "organizer"})
    List<Meeting> findAccessibleByWorkspaceId(
            @Param("workspaceId") UUID workspaceId,
            @Param("userId") UUID userId,
            @Param("isWorkspaceOwner") boolean isWorkspaceOwner
    );

    @Query("""
        SELECT m FROM Meeting m
        WHERE m.project.workspace.id = :workspaceId
          AND m.project.deletedAt IS NULL
          AND m.status = :status
          AND (
              :isWorkspaceOwner = true
              OR EXISTS (
                  SELECT 1 FROM ProjectMember pm
                  WHERE pm.project = m.project
                    AND pm.user.id = :userId
                    AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE
              )
          )
        ORDER BY m.scheduledTime DESC
    """)
    @EntityGraph(attributePaths = {"project", "project.workspace", "organizer"})
    List<Meeting> findAccessibleByWorkspaceIdAndStatus(
            @Param("workspaceId") UUID workspaceId,
            @Param("userId") UUID userId,
            @Param("status") MeetingStatus status,
            @Param("isWorkspaceOwner") boolean isWorkspaceOwner
    );

    @Query("SELECT m FROM Meeting m JOIN m.participants p WHERE p.user.id = :userId AND m.status IN ('SCHEDULED', 'ONGOING') ORDER BY m.scheduledTime ASC")
    List<Meeting> findUpcomingOrOngoingMeetingsForUser(@Param("userId") UUID userId);

    @Query("SELECT m FROM Meeting m LEFT JOIN FETCH m.participants p LEFT JOIN FETCH p.user WHERE m.id = :id")
    Optional<Meeting> findByIdWithParticipants(@Param("id") UUID id);
}
