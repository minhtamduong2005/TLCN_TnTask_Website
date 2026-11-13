package com.tntask.modules.meeting.service;

import com.tntask.common.base.IdCountProjection;
import com.tntask.common.exception.AppException;
import com.tntask.modules.ai.suggestion.repository.AiSuggestionRepository;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.meeting.dto.CreateMeetingRequest;
import com.tntask.modules.meeting.dto.MeetingDetailResponse;
import com.tntask.modules.meeting.dto.MeetingJoinResponse;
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
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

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
    private final UserRepository userRepository;
    private final ProjectSecurityService projectSecurityService;
    private final WorkspaceSecurityService workspaceSecurityService;
    private final NotificationService notificationService;
    private final AiSuggestionRepository aiSuggestionRepository;
    private final JaaSTokenService jaaSTokenService;
    private final SimpMessagingTemplate messagingTemplate;

    @Override
    @Transactional
    public MeetingResponse createMeeting(UUID projectId, CreateMeetingRequest request, UUID currentUserId) {
        Project project = projectSecurityService.getAccessibleProject(projectId);

        projectSecurityService.requireProjectMember(project, currentUserId);
        // #8/#38: dự án bị tạm đình chỉ hoặc đã lưu trữ thì không tạo cuộc họp
        projectSecurityService.requireWritable(project);

        // #55: khử id trùng (giữ thứ tự), tránh vi phạm unique (meeting, user)
        List<UUID> inviteeIds = request.getInvitedUserIds() == null
                ? List.of()
                : new ArrayList<>(new LinkedHashSet<>(request.getInvitedUserIds()));

        // #37: kiểm tra người được mời trước khi lưu bất cứ thứ gì
        requireInviteesInProject(project, inviteeIds.stream()
                .filter(id -> !id.equals(currentUserId))
                .toList());

        User organizer = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException("Không tìm thấy thông tin người dùng", HttpStatus.NOT_FOUND));

        // #36: tên phòng do server sinh, 32 hex ngẫu nhiên, để không trùng/đoán được (kể cả fallback dev)
        String roomName = "tntask-" + UUID.randomUUID().toString().replace("-", "");
        String roomUrl = buildRoomUrl(roomName);

        Meeting meeting = Meeting.builder()
                .project(project)
                .organizer(organizer)
                .title(request.getTitle().trim())
                .scheduledTime(request.getScheduledTime())
                .status(MeetingStatus.SCHEDULED)
                .roomUrl(roomUrl)
                .build();

        meeting = meetingRepository.save(meeting);

        // Đưa người tổ chức vào danh sách người tham gia; chỉ thành JOINED khi thật sự vào phòng (#39)
        MeetingParticipant organizerParticipant = MeetingParticipant.builder()
                .meeting(meeting)
                .user(organizer)
                .status(ParticipantStatus.INVITED)
                .build();
        organizerParticipant = meetingParticipantRepository.save(organizerParticipant);
        meeting.getParticipants().add(organizerParticipant);

        // Mời các thành viên được chỉ định
        if (!inviteeIds.isEmpty()) {
            for (UUID invitedUserId : inviteeIds) {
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
                    participant = meetingParticipantRepository.save(participant);
                    meeting.getParticipants().add(participant);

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
        Project project = projectSecurityService.getAccessibleProject(projectId);

        projectSecurityService.requireProjectMember(project, currentUserId);

        List<Meeting> meetings;
        if (status != null) {
            meetings = meetingRepository.findByProjectIdAndStatusOrderByScheduledTimeDesc(projectId, status);
        } else {
            meetings = meetingRepository.findByProjectIdOrderByScheduledTimeDesc(projectId);
        }

        // #8: Batch-load transcript trong 1 query duy nhất để tránh N+1
        Map<UUID, MeetingTranscript> transcriptMap = buildTranscriptMap(meetings);
        Map<UUID, Long> participantCounts = buildParticipantCountMap(meetings);
        return meetings.stream().map(m -> mapToResponse(m, transcriptMap.get(m.getId()),
                participantCounts.getOrDefault(m.getId(), 0L).intValue())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MeetingResponse> getWorkspaceMeetings(UUID workspaceId, MeetingStatus status, UUID currentUserId) {
        workspaceSecurityService.requireActiveMember(workspaceId, currentUserId);

        // #35: chỉ trả cuộc họp của project user được truy cập; owner workspace thấy tất cả (BR-ACL-04)
        boolean isOwner = workspaceSecurityService.getRole(workspaceId, currentUserId) == WorkspaceRole.OWNER;
        List<Meeting> meetings;
        if (status != null) {
            meetings = meetingRepository.findAccessibleByWorkspaceIdAndStatus(workspaceId, currentUserId, status, isOwner);
        } else {
            meetings = meetingRepository.findAccessibleByWorkspaceId(workspaceId, currentUserId, isOwner);
        }

        // #8: Batch-load transcript trong 1 query duy nhất để tránh N+1
        Map<UUID, MeetingTranscript> transcriptMap = buildTranscriptMap(meetings);
        Map<UUID, Long> participantCounts = buildParticipantCountMap(meetings);
        return meetings.stream().map(m -> mapToResponse(m, transcriptMap.get(m.getId()),
                participantCounts.getOrDefault(m.getId(), 0L).intValue())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MeetingDetailResponse getMeetingDetail(UUID meetingId, UUID currentUserId) {
        Meeting meeting = getAccessibleMeeting(meetingId);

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
                .hasTranscript(transcriptOpt.isPresent())
                .transcriptStatus(transcriptOpt.map(t -> t.getProcessingStatus().name()).orElse(null))
                .aiSuggestionCount(aiSuggestionCount)
                .build();
    }

    @Override
    @Transactional
    public MeetingResponse updateMeeting(UUID meetingId, UpdateMeetingRequest request, UUID currentUserId) {
        Meeting meeting = getAccessibleMeeting(meetingId);

        requireOrganizerOrManager(meeting, currentUserId);
        projectSecurityService.requireWritable(meeting.getProject());

        // #9: Chỉ cho phép cập nhật khi cuộc họp còn ở trạng thái SCHEDULED (chưa bắt đầu)
        if (meeting.getStatus() != MeetingStatus.SCHEDULED) {
            throw new AppException(
                    "Chỉ có thể chỉnh sửa cuộc họp khi chưa bắt đầu (trạng thái hiện tại: " + meeting.getStatus() + ")",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (request.getTitle() != null && !request.getTitle().trim().isEmpty()) {
            meeting.setTitle(request.getTitle().trim());
        }
        if (request.getScheduledTime() != null) {
            meeting.setScheduledTime(request.getScheduledTime());
        }

        if (request.getInvitedUserIds() != null) {
            // #37: người được mời thêm phải là thành viên project
            requireInviteesInProject(meeting.getProject(), request.getInvitedUserIds());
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
        // Lấy lại transcript từ DB sau khi save để map response
        Optional<MeetingTranscript> transcriptOpt = meetingTranscriptRepository.findByMeetingId(meetingId);
        return mapToResponse(meeting, transcriptOpt.orElse(null));
    }

    @Override
    @Transactional
    public void cancelMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = getAccessibleMeeting(meetingId);

        requireOrganizerOrManager(meeting, currentUserId);
        // Hủy/kết thúc vẫn được trên dự án đã lưu trữ để dọn cuộc họp dở dang; chỉ chặn khi tạm đình chỉ
        projectSecurityService.requireNotSuspended(meeting.getProject());

        // State machine guard: chỉ được hủy khi đang SCHEDULED
        if (meeting.getStatus() == MeetingStatus.ENDED) {
            throw new AppException("Không thể hủy cuộc họp đã kết thúc", HttpStatus.BAD_REQUEST);
        }
        if (meeting.getStatus() == MeetingStatus.CANCELLED) {
            throw new AppException("Cuộc họp đã được hủy trước đó", HttpStatus.BAD_REQUEST);
        }
        if (meeting.getStatus() == MeetingStatus.ONGOING) {
            throw new AppException("Không thể hủy cuộc họp đang diễn ra, hãy dùng chức năng Kết thúc", HttpStatus.BAD_REQUEST);
        }

        meeting.setStatus(MeetingStatus.CANCELLED);
        meetingRepository.save(meeting);

        try {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", "MEETING_CANCELLED");
            event.put("meetingId", meeting.getId().toString());
            event.put("projectId", meeting.getProject().getId().toString());
            event.put("message", "Cuộc họp đã bị hủy");
            messagingTemplate.convertAndSend("/topic/project/" + meeting.getProject().getId() + "/meetings", event);
        } catch (Exception e) {
            log.warn("Không thể gửi sự kiện hủy họp qua WebSocket: {}", e.getMessage());
        }
    }

    @Override
    @Transactional
    public MeetingJoinResponse joinMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = getAccessibleMeeting(meetingId);

        // #37: người đã bị loại khỏi project không vào được cuộc họp đã mời trước đó
        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);
        projectSecurityService.requireWritable(meeting.getProject());

        // BR-MEET-01: Chỉ thành viên được mời hoặc người tổ chức mới được tham gia cuộc họp
        boolean isOrganizer = meeting.getOrganizer().getId().equals(currentUserId);
        boolean isInvited = meetingParticipantRepository.existsByMeetingIdAndUserId(meetingId, currentUserId);
        if (!isOrganizer && !isInvited) {
            throw new AppException("Bạn không được mời tham gia cuộc họp này", HttpStatus.FORBIDDEN);
        }

        // Cuộc họp phải đang ở trạng thái có thể tham gia
        if (meeting.getStatus() == MeetingStatus.ENDED || meeting.getStatus() == MeetingStatus.CANCELLED) {
            throw new AppException("Cuộc họp đã kết thúc hoặc bị hủy, không thể tham gia", HttpStatus.BAD_REQUEST);
        }

        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException("Không tìm thấy thông tin người dùng", HttpStatus.NOT_FOUND));

        // Tự động chuyển trạng thái cuộc họp sang ONGOING nếu đang là SCHEDULED
        if (meeting.getStatus() == MeetingStatus.SCHEDULED) {
            meeting.setStatus(MeetingStatus.ONGOING);
            if (meeting.getStartedAt() == null) {
                meeting.setStartedAt(Instant.now());
            }
        }

        // Cập nhật trạng thái người tham gia
        MeetingParticipant participant = meetingParticipantRepository
                .findByMeetingIdAndUserId(meetingId, currentUserId)
                .orElseGet(() -> MeetingParticipant.builder()
                        .meeting(meeting)
                        .user(currentUser)
                        .build());

        participant.setStatus(ParticipantStatus.JOINED);
        if (participant.getJoinedAt() == null) {
            participant.setJoinedAt(Instant.now());
        }
        // #39: vào lại sau khi rời thì xóa mốc rời cũ, giữ joinedAt lần đầu
        participant.setLeftAt(null);

        // #36: phòng chạy theo cấu hình hiện tại; phòng cũ tạo khi chưa bật JaaS được chuyển sang JaaS
        String room = extractRoomName(meeting.getRoomUrl());
        meeting.setRoomUrl(buildRoomUrl(room));

        // Lưu cả meeting (nếu status/roomUrl thay đổi) và participant trong cùng transaction
        meetingRepository.save(meeting);
        participant = meetingParticipantRepository.save(participant);

        // Chỉ ký token sau khi đã qua mọi kiểm tra quyền (BR-MEET-01)
        boolean enabled = jaaSTokenService.isEnabled();
        String jwt = enabled
                ? jaaSTokenService.createToken(room, currentUser, isOrganizerOrManager(meeting, currentUserId))
                : null;

        return MeetingJoinResponse.builder()
                .participant(mapToParticipantDto(participant))
                .domain(enabled ? JAAS_DOMAIN : PUBLIC_DOMAIN)
                .roomName(enabled ? jaaSTokenService.getAppId() + "/" + room : room)
                .jwt(jwt)
                .externalApiUrl(enabled
                        ? "https://" + JAAS_DOMAIN + "/" + jaaSTokenService.getAppId() + "/external_api.js"
                        : "https://" + PUBLIC_DOMAIN + "/external_api.js")
                .roomUrl(meeting.getRoomUrl())
                .build();
    }

    @Override
    @Transactional
    public MeetingParticipantDto leaveMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = getAccessibleMeeting(meetingId);
        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);
        // Không kiểm requireWritable: rời phòng luôn được, kể cả khi dự án vừa bị lưu trữ/tạm khóa

        MeetingParticipant participant = meetingParticipantRepository
                .findByMeetingIdAndUserId(meetingId, currentUserId)
                .orElseThrow(() -> new AppException("Bạn chưa tham gia cuộc họp này", HttpStatus.NOT_FOUND));

        if (participant.getStatus() == ParticipantStatus.JOINED) {
            participant.setLeftAt(Instant.now());
            participant = meetingParticipantRepository.save(participant);
        }
        return mapToParticipantDto(participant);
    }

    private static final String JAAS_DOMAIN = "8x8.vc";
    private static final String PUBLIC_DOMAIN = "meet.jit.si";

    private String buildRoomUrl(String room) {
        return jaaSTokenService.isEnabled()
                ? "https://" + JAAS_DOMAIN + "/" + jaaSTokenService.getAppId() + "/" + room
                : "https://" + PUBLIC_DOMAIN + "/" + room;
    }

    /** Tên phòng gốc = đoạn cuối của roomUrl (backend tự sinh nên luôn có dạng .../{room}). */
    private static String extractRoomName(String roomUrl) {
        String trimmed = roomUrl.endsWith("/") ? roomUrl.substring(0, roomUrl.length() - 1) : roomUrl;
        return trimmed.substring(trimmed.lastIndexOf('/') + 1);
    }

    @Override
    @Transactional
    public MeetingResponse endMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = getAccessibleMeeting(meetingId);

        requireOrganizerOrManager(meeting, currentUserId);
        projectSecurityService.requireNotSuspended(meeting.getProject());

        // State machine guard: chỉ được kết thúc khi đang SCHEDULED hoặc ONGOING
        if (meeting.getStatus() == MeetingStatus.ENDED) {
            throw new AppException("Cuộc họp đã kết thúc trước đó", HttpStatus.BAD_REQUEST);
        }
        if (meeting.getStatus() == MeetingStatus.CANCELLED) {
            throw new AppException("Không thể kết thúc cuộc họp đã bị hủy", HttpStatus.BAD_REQUEST);
        }

        Instant now = Instant.now();
        // Ghi nhận started_at nếu chưa có (trường hợp kết thúc trước khi ai kịp join)
        if (meeting.getStartedAt() == null) {
            meeting.setStartedAt(now);
        }
        meeting.setStatus(MeetingStatus.ENDED);
        meeting.setEndedAt(now);
        meeting = meetingRepository.save(meeting);

        // Phát tín hiệu WebSocket để buộc tất cả người tham gia rời khỏi phòng họp ngay lập tức
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("eventType", "MEETING_ENDED");
            event.put("meetingId", meeting.getId().toString());
            event.put("projectId", meeting.getProject().getId().toString());
            event.put("endedAt", now.toString());
            event.put("message", "Chủ phòng đã kết thúc cuộc họp. Tất cả thành viên sẽ rời khỏi phòng.");
            messagingTemplate.convertAndSend("/topic/project/" + meeting.getProject().getId() + "/meetings", event);
        } catch (Exception e) {
            log.warn("Không thể gửi sự kiện kết thúc họp qua WebSocket: {}", e.getMessage());
        }

        return mapToResponse(meeting);
    }

    @Override
    @Transactional
    public MeetingTranscriptDto submitTranscript(UUID meetingId, SubmitTranscriptRequest request, UUID currentUserId) {
        Meeting meeting = getAccessibleMeeting(meetingId);

        requireOrganizerOrManager(meeting, currentUserId);
        projectSecurityService.requireWritable(meeting.getProject());

        // FR-MEET-05: Transcript chỉ được nộp sau khi cuộc họp đã kết thúc
        if (meeting.getStatus() != MeetingStatus.ENDED) {
            throw new AppException(
                    "Chỉ được nộp biên bản sau khi cuộc họp kết thúc (trạng thái hiện tại: " + meeting.getStatus() + ")",
                    HttpStatus.BAD_REQUEST
            );
        }

        MeetingTranscript transcript = meetingTranscriptRepository.findByMeetingId(meetingId)
                .orElseGet(() -> MeetingTranscript.builder()
                        .meeting(meeting)
                        .content("")
                        .build());

        transcript.setContent(request.getContent().trim());
        transcript.setProcessingStatus(TranscriptStatus.COMPLETED);
        transcript = meetingTranscriptRepository.save(transcript);
        meeting.setTranscript(transcript);

        return mapToTranscriptDto(transcript);
    }

    @Override
    @Transactional(readOnly = true)
    public MeetingTranscriptDto getTranscript(UUID meetingId, UUID currentUserId) {
        Meeting meeting = getAccessibleMeeting(meetingId);

        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);

        MeetingTranscript transcript = meetingTranscriptRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new AppException("Cuộc họp chưa có biên bản thoại", HttpStatus.NOT_FOUND));

        return mapToTranscriptDto(transcript);
    }

    private boolean isOrganizerOrManager(Meeting meeting, UUID currentUserId) {
        ProjectRole role = projectSecurityService.getCurrentUserRole(meeting.getProject(), currentUserId);
        // #37: người tổ chức chỉ còn quyền khi vẫn là thành viên project
        boolean isOrganizer = meeting.getOrganizer().getId().equals(currentUserId) && role != null;
        boolean isPM = role == ProjectRole.PROJECT_MANAGER;
        return isOrganizer || isPM || projectSecurityService.isWorkspaceOwner(meeting.getProject(), currentUserId);
    }

    private void requireOrganizerOrManager(Meeting meeting, UUID currentUserId) {
        if (!isOrganizerOrManager(meeting, currentUserId)) {
            throw new AppException("Chỉ người tổ chức cuộc họp hoặc Trưởng dự án mới có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN);
        }
    }

    /**
     * #37: Mọi người được mời phải là thành viên ACTIVE của project (Workspace OWNER được tính, BR-ACL-04).
     */
    private void requireInviteesInProject(Project project, Collection<UUID> userIds) {
        for (UUID userId : userIds) {
            if (projectSecurityService.getCurrentUserRole(project, userId) == null) {
                throw new AppException("Người được mời phải là thành viên của dự án", HttpStatus.BAD_REQUEST);
            }
        }
    }

    /**
     * #8 helper: Build map meetingId → transcript bằng 1 query batch duy nhất.
     */
    /**
     * #41: số người tham gia theo cuộc họp bằng 1 truy vấn GROUP BY (không nạp collection participants).
     */
    private Map<UUID, Long> buildParticipantCountMap(List<Meeting> meetings) {
        if (meetings.isEmpty()) return Map.of();
        List<UUID> meetingIds = meetings.stream().map(Meeting::getId).toList();
        return meetingParticipantRepository.countGroupedByMeetingIdIn(meetingIds).stream()
                .collect(Collectors.toMap(IdCountProjection::getId, IdCountProjection::getCount));
    }

    private Map<UUID, MeetingTranscript> buildTranscriptMap(List<Meeting> meetings) {
        if (meetings.isEmpty()) return Map.of();
        List<UUID> meetingIds = meetings.stream().map(Meeting::getId).toList();
        return meetingTranscriptRepository.findByMeetingIdIn(meetingIds).stream()
                .collect(Collectors.toMap(t -> t.getMeeting().getId(), t -> t));
    }

    /**
     * Map Meeting → MeetingResponse với transcript đã pre-fetched (tránh N+1).
     * Dùng cho list endpoints. Nếu transcript == null nghĩa là cuộc họp chưa có biên bản.
     */
    private MeetingResponse mapToResponse(Meeting meeting, MeetingTranscript transcript) {
        int participantCount = meeting.getParticipants() != null ? meeting.getParticipants().size() : 0;
        return mapToResponse(meeting, transcript, participantCount);
    }

    private MeetingResponse mapToResponse(Meeting meeting, MeetingTranscript transcript, int participantCount) {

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
                .hasTranscript(transcript != null)
                .transcriptStatus(transcript != null ? transcript.getProcessingStatus().name() : null)
                .createdAt(meeting.getCreatedAt())
                .build();
    }

    /**
     * Overload dùng cho single-meeting endpoints (create, end, join...) — vẫn query DB 1 lần.
     */
    private MeetingResponse mapToResponse(Meeting meeting) {
        Optional<MeetingTranscript> transcriptOpt = meetingTranscriptRepository.findByMeetingId(meeting.getId());
        return mapToResponse(meeting, transcriptOpt.orElse(null));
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

    /**
     * FR-PRJ-06 / BR-WS-04: Cuộc họp của project (hoặc workspace) đã xóa coi như không tồn tại.
     */
    private Meeting getAccessibleMeeting(UUID meetingId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));
        projectSecurityService.getAccessibleProject(meeting.getProject().getId());
        return meeting;
    }
}
