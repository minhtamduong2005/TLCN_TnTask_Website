package com.tntask.modules.meeting.repository;

import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.meeting.entity.MeetingParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.UUID;

@Repository
public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, UUID> {

    List<MeetingParticipant> findByMeetingId(UUID meetingId);

    /** #47: xóa lời mời họp mà user chưa từng vào phòng (dòng đã vào phòng là lịch sử, giữ lại). */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM MeetingParticipant p WHERE p.user.id = :userId AND p.joinedAt IS NULL")
    int deleteNeverJoinedByUserId(@Param("userId") UUID userId);

    /** #41: số người tham gia của nhiều cuộc họp. */
    @Query("SELECT p.meeting.id AS id, COUNT(p) AS count FROM MeetingParticipant p WHERE p.meeting.id IN :meetingIds GROUP BY p.meeting.id")
    List<IdCountProjection> countGroupedByMeetingIdIn(@Param("meetingIds") Collection<UUID> meetingIds);

    Optional<MeetingParticipant> findByMeetingIdAndUserId(UUID meetingId, UUID userId);

    boolean existsByMeetingIdAndUserId(UUID meetingId, UUID userId);

    @Query("SELECT p FROM MeetingParticipant p JOIN FETCH p.user WHERE p.meeting.id = :meetingId")
    List<MeetingParticipant> findByMeetingIdWithUser(@Param("meetingId") UUID meetingId);

    void deleteByMeetingIdAndUserId(UUID meetingId, UUID userId);
}
