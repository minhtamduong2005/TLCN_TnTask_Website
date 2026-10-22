package com.tntask.modules.meeting.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.ai.suggestion.repository.AiSuggestionRepository;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.meeting.dto.CreateMeetingRequest;
import com.tntask.modules.meeting.dto.MeetingDetailResponse;
import com.tntask.modules.meeting.dto.MeetingParticipantDto;
import com.tntask.modules.meeting.dto.MeetingResponse;
import com.tntask.modules.meeting.dto.MeetingTranscriptDto;
import com.tntask.modules.meeting.dto.SubmitTranscriptRequest;
import com.tntask.modules.meeting.dto.UpdateMeetingRequest;
import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingParticipant;
import com.tntask.modules.meeting.entity.MeetingStatus;
import com.tntask.modules.meeting.entity.MeetingTranscript;
import com.tntask.modules.meeting.entity.ParticipantStatus;
import com.tntask.modules.meeting.entity.TranscriptStatus;
import com.tntask.modules.meeting.repository.MeetingParticipantRepository;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Cài đặt nghiệp vụ Quản lý Cuộc họp trực tuyến (SRS Mục 3.8, FR-MEET-01 -> FR-MEET-06).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingServiceImpl implements MeetingService {

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MeetingTranscriptRepository meetingTranscriptRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectSecurityService projectSecurityService;
    private final WorkspaceSecurityService workspaceSecurityService;
    private final NotificationService notificationService;
    private final AiSuggestionRepository aiSuggestionRepository;

    @Override
    @Transactional
    public MeetingResponse createMeeting(UUID projectId, CreateMeetingRequest request, UUID currentUserId) {
        Project project = projectRepository.findByIdAndDeletedAtIsNull(projectId)
                .orElseThrow(() -> new AppException("Không tìm thấy dự án", HttpStatus.NOT_FOUND));

        projectSecurityService.requireProjectMember(project, currentUserId);

        User organizer = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException("Không tìm thấy thông tin người dùng", HttpStatus.NOT_FOUND));

        // Sinh liên kết phòng họp JaaS / Jitsi Meet an toàn
        String roomName;
        if (request.getCustomRoomName() != null && !request.getCustomRoomName().trim().isEmpty()) {
            roomName = request.getCustomRoomName().trim().toLowerCase().replaceAll("[^a-z0-9_-]", "-");
        } else {
            String projectPrefix = projectId.toString().substring(0, 8);
            String meetingRandom = UUID.randomUUID().toString().substring(0, 8);
            roomName = "tntask-" + projectPrefix + "-" + meetingRandom;
        }
        String roomUrl = "https://meet.jit.si/" + roomName;

        Meeting meeting = Meeting.builder()
                .project(project)
                .organizer(organizer)
                .title(request.getTitle().trim())
                .scheduledTime(request.getScheduledTime())
                .status(MeetingStatus.SCHEDULED)
                .roomUrl(roomUrl)
                .build();

        meeting = meetingRepository.save(meeting);

        // Đưa người tổ chức vào danh sách người tham gia
        MeetingParticipant organizerParticipant = MeetingParticipant.builder()
                .meeting(meeting)
                .user(organizer)
                .status(ParticipantStatus.JOINED)
                .joinedAt(Instant.now())
                .build();
        meetingParticipantRepository.save(organizerParticipant);

        // Mời các thành viên được chỉ định
        if (request.getInvitedUserIds() != null && !request.getInvitedUserIds().isEmpty()) {
            for (UUID invitedUserId : request.getInvitedUserIds()) {
                if (invitedUserId.equals(currentUserId)) {
                    continue;
                }
                Optional<User> userOpt = userRepository.findById(invitedUserId);
                if (userOpt.isPresent()) {
                    User invitedUser = userOpt.get();
                    MeetingParticipant participant = MeetingParticipant.builder()
                            .meeting(meeting)
                            .user(invitedUser)
                            .status(ParticipantStatus.INVITED)
                            .build();
                    meetingParticipantRepository.save(participant);

                    // Gửi thông báo đến thành viên được mời (SRS FR-MEET-01, Mục 3.10)
                    try {
                        notificationService.createNotification(
                                invitedUser.getId(),
                                "MEETING_INVITATION",
                                "Lời mời tham gia cuộc họp",
                                organizer.getFullName() + " đã mời bạn tham gia cuộc họp: " + meeting.getTitle(),
                                "MEETING",
                                meeting.getId()
                        );
                    } catch (Exception e) {
                        log.warn("Không thể gửi thông báo mời họp cho user {}: {}", invitedUserId, e.getMessage());
                    }
                }
            }
        }

        return mapToResponse(meeting);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MeetingResponse> getProjectMeetings(UUID projectId, MeetingStatus status, UUID currentUserId) {
        Project project = projectRepository.findByIdAndDeletedAtIsNull(projectId)
                .orElseThrow(() -> new AppException("Không tìm thấy dự án", HttpStatus.NOT_FOUND));

        projectSecurityService.requireProjectMember(project, currentUserId);

        List<Meeting> meetings;
        if (status != null) {
            meetings = meetingRepository.findByProjectIdAndStatusOrderByScheduledTimeDesc(projectId, status);
        } else {
            meetings = meetingRepository.findByProjectIdOrderByScheduledTimeDesc(projectId);
        }

        return meetings.stream().map(this::mapToResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MeetingResponse> getWorkspaceMeetings(UUID workspaceId, MeetingStatus status, UUID currentUserId) {
        workspaceSecurityService.requireActiveMember(workspaceId, currentUserId);

        List<Meeting> meetings;
        if (status != null) {
            meetings = meetingRepository.findByWorkspaceIdAndStatusOrderByScheduledTimeDesc(workspaceId, status);
        } else {
            meetings = meetingRepository.findByWorkspaceIdOrderByScheduledTimeDesc(workspaceId);
        }

        return meetings.stream().map(this::mapToResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MeetingDetailResponse getMeetingDetail(UUID meetingId, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));

        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);

        List<MeetingParticipant> participants = meetingParticipantRepository.findByMeetingIdWithUser(meetingId);
        Optional<MeetingTranscript> transcriptOpt = meetingTranscriptRepository.findByMeetingId(meetingId);

        int aiSuggestionCount = 0;
        if (transcriptOpt.isPresent()) {
            aiSuggestionCount = (int) aiSuggestionRepository.countByMeetingTranscriptId(transcriptOpt.get().getId());
        }

        return MeetingDetailResponse.builder()
                .id(meeting.getId())
                .projectId(meeting.getProject().getId())
                .projectName(meeting.getProject().getName())
                .workspaceId(meeting.getProject().getWorkspace().getId())
                .organizerId(meeting.getOrganizer().getId())
                .organizerName(meeting.getOrganizer().getFullName())
                .organizerAvatar(meeting.getOrganizer().getAvatarUrl())
                .title(meeting.getTitle())
                .scheduledTime(meeting.getScheduledTime())
                .startedAt(meeting.getStartedAt())
                .endedAt(meeting.getEndedAt())
                .status(meeting.getStatus().name())
                .roomUrl(meeting.getRoomUrl())
                .createdAt(meeting.getCreatedAt())
                .participants(participants.stream().map(this::mapToParticipantDto).toList())
                .transcript(transcriptOpt.map(this::mapToTranscriptDto).orElse(null))
                .aiSuggestionCount(aiSuggestionCount)
                .build();
    }

    @Override
    @Transactional
    public MeetingResponse updateMeeting(UUID meetingId, UpdateMeetingRequest request, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));

        requireOrganizerOrManager(meeting, currentUserId);

        if (request.getTitle() != null && !request.getTitle().trim().isEmpty()) {
            meeting.setTitle(request.getTitle().trim());
        }
        if (request.getScheduledTime() != null) {
            meeting.setScheduledTime(request.getScheduledTime());
        }

        if (request.getInvitedUserIds() != null) {
            for (UUID userId : request.getInvitedUserIds()) {
                if (!meetingParticipantRepository.existsByMeetingIdAndUserId(meetingId, userId)) {
                    Optional<User> userOpt = userRepository.findById(userId);
                    if (userOpt.isPresent()) {
                        MeetingParticipant p = MeetingParticipant.builder()
                                .meeting(meeting)
                                .user(userOpt.get())
                                .status(ParticipantStatus.INVITED)
                                .build();
                        meetingParticipantRepository.save(p);
                    }
                }
            }
        }

        meeting = meetingRepository.save(meeting);
        return mapToResponse(meeting);
    }

    @Override
    @Transactional
    public void cancelMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));

        requireOrganizerOrManager(meeting, currentUserId);

        meeting.setStatus(MeetingStatus.CANCELLED);
        meetingRepository.save(meeting);
    }

    @Override
    @Transactional
    public MeetingParticipantDto joinMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));

        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException("Không tìm thấy thông tin người dùng", HttpStatus.NOT_FOUND));

        // Tự động chuyển trạng thái cuộc họp sang ONGOING nếu đang là SCHEDULED
        if (meeting.getStatus() == MeetingStatus.SCHEDULED) {
            meeting.setStatus(MeetingStatus.ONGOING);
            if (meeting.getStartedAt() == null) {
                meeting.setStartedAt(Instant.now());
            }
            meetingRepository.save(meeting);
        }

        // Cập nhật trạng thái người tham gia
        MeetingParticipant participant = meetingParticipantRepository
                .findByMeetingIdAndUserId(meetingId, currentUserId)
                .orElseGet(() -> MeetingParticipant.builder()
                        .meeting(meeting)
                        .user(currentUser)
                        .status(ParticipantStatus.JOINED)
                        .joinedAt(Instant.now())
                        .build());

        participant.setStatus(ParticipantStatus.JOINED);
        if (participant.getJoinedAt() == null) {
            participant.setJoinedAt(Instant.now());
        }
        participant = meetingParticipantRepository.save(participant);

        return mapToParticipantDto(participant);
    }

    @Override
    @Transactional
    public MeetingResponse endMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));

        requireOrganizerOrManager(meeting, currentUserId);

        meeting.setStatus(MeetingStatus.ENDED);
        meeting.setEndedAt(Instant.now());
        meeting = meetingRepository.save(meeting);

        return mapToResponse(meeting);
    }

    @Override
    @Transactional
    public MeetingTranscriptDto submitTranscript(UUID meetingId, SubmitTranscriptRequest request, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));

        requireOrganizerOrManager(meeting, currentUserId);

        MeetingTranscript transcript = meetingTranscriptRepository.findByMeetingId(meetingId)
                .orElseGet(() -> MeetingTranscript.builder()
                        .meeting(meeting)
                        .build());

        transcript.setContent(request.getContent().trim());
        transcript.setProcessingStatus(TranscriptStatus.COMPLETED);
        transcript = meetingTranscriptRepository.save(transcript);

        return mapToTranscriptDto(transcript);
    }

    @Override
    @Transactional(readOnly = true)
    public MeetingTranscriptDto getTranscript(UUID meetingId, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));

        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);

        MeetingTranscript transcript = meetingTranscriptRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new AppException("Cuộc họp chưa có biên bản thoại", HttpStatus.NOT_FOUND));

        return mapToTranscriptDto(transcript);
    }

    private void requireOrganizerOrManager(Meeting meeting, UUID currentUserId) {
        boolean isOrganizer = meeting.getOrganizer().getId().equals(currentUserId);
        boolean isPM = projectSecurityService.getCurrentUserRole(meeting.getProject(), currentUserId) == ProjectRole.PROJECT_MANAGER;
        boolean isOwner = projectSecurityService.isWorkspaceOwner(meeting.getProject(), currentUserId);

        if (!isOrganizer && !isPM && !isOwner) {
            throw new AppException("Chỉ người tổ chức cuộc họp hoặc Trưởng dự án mới có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN);
        }
    }

    private MeetingResponse mapToResponse(Meeting meeting) {
        int participantCount = meeting.getParticipants() != null ? meeting.getParticipants().size() : 0;
        Optional<MeetingTranscript> transcriptOpt = meetingTranscriptRepository.findByMeetingId(meeting.getId());

        return MeetingResponse.builder()
                .id(meeting.getId())
                .projectId(meeting.getProject().getId())
                .projectName(meeting.getProject().getName())
                .workspaceId(meeting.getProject().getWorkspace().getId())
                .organizerId(meeting.getOrganizer().getId())
                .organizerName(meeting.getOrganizer().getFullName())
                .organizerAvatar(meeting.getOrganizer().getAvatarUrl())
                .title(meeting.getTitle())
                .scheduledTime(meeting.getScheduledTime())
                .startedAt(meeting.getStartedAt())
                .endedAt(meeting.getEndedAt())
                .status(meeting.getStatus().name())
                .roomUrl(meeting.getRoomUrl())
                .participantCount(participantCount)
                .hasTranscript(transcriptOpt.isPresent())
                .transcriptStatus(transcriptOpt.map(t -> t.getProcessingStatus().name()).orElse(null))
                .createdAt(meeting.getCreatedAt())
                .build();
    }

    private MeetingParticipantDto mapToParticipantDto(MeetingParticipant p) {
        return MeetingParticipantDto.builder()
                .id(p.getId())
                .userId(p.getUser().getId())
                .fullName(p.getUser().getFullName())
                .email(p.getUser().getEmail())
                .avatarUrl(p.getUser().getAvatarUrl())
                .status(p.getStatus().name())
                .joinedAt(p.getJoinedAt())
                .leftAt(p.getLeftAt())
                .build();
    }

    private MeetingTranscriptDto mapToTranscriptDto(MeetingTranscript t) {
        return MeetingTranscriptDto.builder()
                .id(t.getId())
                .meetingId(t.getMeeting().getId())
                .content(t.getContent())
                .processingStatus(t.getProcessingStatus().name())
                .createdAt(t.getCreatedAt())
                .build();
    }
}
