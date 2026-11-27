package com.tntask.modules.meeting.service;

import com.tntask.modules.meeting.dto.CreateMeetingRequest;
import com.tntask.modules.meeting.dto.MeetingDetailResponse;
import com.tntask.modules.meeting.dto.MeetingJoinResponse;
import com.tntask.modules.meeting.dto.MeetingParticipantDto;
import com.tntask.modules.meeting.dto.MeetingResponse;
import com.tntask.modules.meeting.dto.MeetingTranscriptDto;
import com.tntask.modules.meeting.dto.SubmitTranscriptRequest;
import com.tntask.modules.meeting.dto.UpdateMeetingRequest;
import com.tntask.modules.meeting.entity.MeetingStatus;

import java.util.List;
import java.util.UUID;

/**
 * Service định nghĩa các nghiệp vụ Quản lý Cuộc họp trực tuyến (SRS Mục 3.8, FR-MEET-01 -> FR-MEET-06).
 */
public interface MeetingService {

    MeetingResponse createMeeting(UUID projectId, CreateMeetingRequest request, UUID currentUserId);

    List<MeetingResponse> getProjectMeetings(UUID projectId, MeetingStatus status, UUID currentUserId);

    List<MeetingResponse> getWorkspaceMeetings(UUID workspaceId, MeetingStatus status, UUID currentUserId);

    MeetingDetailResponse getMeetingDetail(UUID meetingId, UUID currentUserId);

    MeetingResponse updateMeeting(UUID meetingId, UpdateMeetingRequest request, UUID currentUserId);

    void cancelMeeting(UUID meetingId, UUID currentUserId);

    MeetingJoinResponse joinMeeting(UUID meetingId, UUID currentUserId);

    MeetingParticipantDto leaveMeeting(UUID meetingId, UUID currentUserId);

    MeetingResponse endMeeting(UUID meetingId, UUID currentUserId);

    MeetingTranscriptDto submitTranscript(UUID meetingId, SubmitTranscriptRequest request, UUID currentUserId);

    MeetingTranscriptDto getTranscript(UUID meetingId, UUID currentUserId);

    /** Phiên R2.5: chạy lại job tạo biên bản từ ghi âm (khi FAILED) hoặc chỉ bước AI. */
    MeetingTranscriptDto reprocessTranscript(UUID meetingId, UUID currentUserId);

    /** #41: gỡ người khỏi danh sách mời. */
    void removeParticipant(UUID meetingId, UUID userId, UUID currentUserId);
}
