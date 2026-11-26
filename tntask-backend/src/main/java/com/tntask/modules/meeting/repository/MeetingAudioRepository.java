package com.tntask.modules.meeting.repository;

import com.tntask.modules.meeting.entity.MeetingAudio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface MeetingAudioRepository extends JpaRepository<MeetingAudio, UUID> {

    long countByMeetingId(UUID meetingId);

    long countByMeetingIdAndUserId(UUID meetingId, UUID userId);

    /** File ghi âm của một cuộc họp kèm người ghi, theo thứ tự bắt đầu ghi (job tạo biên bản dùng). */
    @Query("SELECT a FROM MeetingAudio a JOIN FETCH a.user WHERE a.meeting.id = :meetingId ORDER BY a.recordingStartedAt ASC")
    List<MeetingAudio> findByMeetingIdWithUser(@Param("meetingId") UUID meetingId);
}
