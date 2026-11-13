package com.tntask.modules.meeting.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.ai.suggestion.repository.AiSuggestionRepository;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.meeting.dto.CreateMeetingRequest;
import com.tntask.modules.meeting.dto.MeetingDetailResponse;
import com.tntask.modules.meeting.dto.MeetingJoinResponse;
import com.tntask.modules.meeting.dto.MeetingParticipantDto;
import com.tntask.modules.meeting.dto.MeetingResponse;
import com.tntask.modules.meeting.dto.MeetingTranscriptDto;
import com.tntask.modules.meeting.dto.SubmitTranscriptRequest;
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
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MeetingServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private MeetingTranscriptRepository meetingTranscriptRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @Mock
    private WorkspaceSecurityService workspaceSecurityService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private AiSuggestionRepository aiSuggestionRepository;

    @Mock
    private JaaSTokenService jaaSTokenService;

    @InjectMocks
    private MeetingServiceImpl meetingService;

    private User testUser;
    private Project testProject;
    private Workspace testWorkspace;
    private Meeting testMeeting;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .email("test@tntask.com")
                .fullName("Test User")
                .systemRole(SystemRole.USER)
                .status(UserStatus.ACTIVE)
                .build();
        testUser.setId(UUID.randomUUID());

        testWorkspace = Workspace.builder()
                .name("Test Workspace")
                .build();
        testWorkspace.setId(UUID.randomUUID());

        testProject = Project.builder()
                .workspace(testWorkspace)
                .name("Test Project")
                .startDate(LocalDate.now())
                .status(ProjectStatus.ACTIVE)
                .build();
        testProject.setId(UUID.randomUUID());

        testMeeting = Meeting.builder()
                .project(testProject)
                .organizer(testUser)
                .title("Daily Standup")
                .scheduledTime(Instant.now().plusSeconds(3600))
                .status(MeetingStatus.SCHEDULED)
                .roomUrl("https://meet.jit.si/tntask-test")
                .participants(new ArrayList<>())
                .build();
        testMeeting.setId(UUID.randomUUID());

        // Phiên 2: mọi đường tra project đi qua getAccessibleProject
        lenient().when(projectSecurityService.getAccessibleProject(testProject.getId())).thenReturn(testProject);
        // Phiên 3 (#37): người tổ chức phải còn là thành viên project
        lenient().when(projectSecurityService.getCurrentUserRole(testProject, testUser.getId())).thenReturn(ProjectRole.PROJECT_MEMBER);
    }

    @Test
    @DisplayName("Tạo cuộc họp thành công và sinh room_url an toàn (FR-MEET-01)")
    void createMeeting_Success() {
        UUID invitedUserId = UUID.randomUUID();
        User invitedUser = User.builder()
                .email("member@tntask.com")
                .fullName("Member User")
                .systemRole(SystemRole.USER)
                .status(UserStatus.ACTIVE)
                .build();
        invitedUser.setId(invitedUserId);

        CreateMeetingRequest request = CreateMeetingRequest.builder()
                .title("Sprint Planning")
                .scheduledTime(Instant.now().plusSeconds(1800))
                .invitedUserIds(List.of(invitedUserId))
                .build();

        when(projectSecurityService.getAccessibleProject(testProject.getId())).thenReturn(testProject);
        when(userRepository.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(userRepository.findById(invitedUserId)).thenReturn(Optional.of(invitedUser));
        when(projectSecurityService.getCurrentUserRole(testProject, invitedUserId)).thenReturn(ProjectRole.PROJECT_MEMBER);
        when(meetingRepository.save(any(Meeting.class))).thenAnswer(invocation -> {
            Meeting m = invocation.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });

        MeetingResponse response = meetingService.createMeeting(testProject.getId(), request, testUser.getId());

        assertNotNull(response);
        assertEquals("Sprint Planning", response.getTitle());
        assertTrue(response.getRoomUrl().startsWith("https://meet.jit.si/tntask-"));
        assertEquals("SCHEDULED", response.getStatus());

        verify(projectSecurityService).requireProjectMember(testProject, testUser.getId());
        verify(meetingParticipantRepository, times(2)).save(any(MeetingParticipant.class));
        verify(notificationService).createNotification(eq(invitedUserId), eq("MEETING_INVITATION"), any(), any(), eq("MEETING"), any());
    }

    @Test
    @DisplayName("Tham gia cuộc họp chuyển trạng thái sang ONGOING (FR-MEET-02)")
    void joinMeeting_TransitionsToOngoing() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(userRepository.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(meetingParticipantRepository.findByMeetingIdAndUserId(testMeeting.getId(), testUser.getId()))
                .thenReturn(Optional.empty());
        when(meetingParticipantRepository.save(any(MeetingParticipant.class))).thenAnswer(inv -> inv.getArgument(0));

        MeetingJoinResponse result = meetingService.joinMeeting(testMeeting.getId(), testUser.getId());

        assertNotNull(result);
        assertEquals("JOINED", result.getParticipant().getStatus());
        assertEquals(MeetingStatus.ONGOING, testMeeting.getStatus());
        assertNotNull(testMeeting.getStartedAt());
        verify(meetingRepository).save(testMeeting);
    }

    @Test
    @DisplayName("Kết thúc cuộc họp chuyển trạng thái sang ENDED (FR-MEET-04)")
    void endMeeting_Success() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(meetingRepository.save(any(Meeting.class))).thenAnswer(inv -> inv.getArgument(0));

        MeetingResponse response = meetingService.endMeeting(testMeeting.getId(), testUser.getId());

        assertNotNull(response);
        assertEquals("ENDED", response.getStatus());
        assertNotNull(testMeeting.getEndedAt());
    }

    @Test
    @DisplayName("Nộp biên bản cuộc họp thành công (FR-MEET-05)")
    void submitTranscript_Success() {
        SubmitTranscriptRequest request = SubmitTranscriptRequest.builder()
                .content("[00:05] PM: Bắt đầu họp\n[05:10] Dev: Sẽ hoàn thành API Chat trước ngày mai")
                .build();

        testMeeting.setStatus(MeetingStatus.ENDED);
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(meetingTranscriptRepository.findByMeetingId(testMeeting.getId())).thenReturn(Optional.empty());
        when(meetingTranscriptRepository.save(any(MeetingTranscript.class))).thenAnswer(inv -> {
            MeetingTranscript t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });

        MeetingTranscriptDto result = meetingService.submitTranscript(testMeeting.getId(), request, testUser.getId());

        assertNotNull(result);
        assertTrue(result.getContent().contains("Dev: Sẽ hoàn thành API Chat"));
        assertEquals("COMPLETED", result.getProcessingStatus());
    }

    @Test
    @DisplayName("#35: Thành viên thường -> chỉ lấy cuộc họp của project mình thuộc về")
    void getWorkspaceMeetings_Member_UsesAccessibleQueryWithOwnerFalse() {
        UUID wsId = testWorkspace.getId();
        UUID userId = testUser.getId();
        when(workspaceSecurityService.getRole(wsId, userId)).thenReturn(WorkspaceRole.PROJECT_MEMBER);
        when(meetingRepository.findAccessibleByWorkspaceId(wsId, userId, false)).thenReturn(List.of(testMeeting));

        List<MeetingResponse> result = meetingService.getWorkspaceMeetings(wsId, null, userId);

        assertEquals(1, result.size());
        verify(workspaceSecurityService).requireActiveMember(wsId, userId);
        verify(meetingRepository).findAccessibleByWorkspaceId(wsId, userId, false);
    }

    @Test
    @DisplayName("#35: Owner workspace -> thấy cuộc họp của mọi project (BR-ACL-04)")
    void getWorkspaceMeetings_Owner_SeesAllProjects() {
        UUID wsId = testWorkspace.getId();
        UUID userId = testUser.getId();
        when(workspaceSecurityService.getRole(wsId, userId)).thenReturn(WorkspaceRole.OWNER);
        when(meetingRepository.findAccessibleByWorkspaceId(wsId, userId, true)).thenReturn(List.of());

        meetingService.getWorkspaceMeetings(wsId, null, userId);

        verify(meetingRepository).findAccessibleByWorkspaceId(wsId, userId, true);
    }

    @Test
    @DisplayName("#35: Lọc theo trạng thái -> dùng query có status")
    void getWorkspaceMeetings_WithStatus_UsesStatusQuery() {
        UUID wsId = testWorkspace.getId();
        UUID userId = testUser.getId();
        when(workspaceSecurityService.getRole(wsId, userId)).thenReturn(WorkspaceRole.PROJECT_MANAGER);
        when(meetingRepository.findAccessibleByWorkspaceIdAndStatus(wsId, userId, MeetingStatus.SCHEDULED, false))
                .thenReturn(List.of(testMeeting));

        List<MeetingResponse> result = meetingService.getWorkspaceMeetings(wsId, MeetingStatus.SCHEDULED, userId);

        assertEquals(1, result.size());
        verify(meetingRepository).findAccessibleByWorkspaceIdAndStatus(wsId, userId, MeetingStatus.SCHEDULED, false);
    }

    // ===== Phiên 2 (#38): cuộc họp của project/workspace đã xóa =====

    private void projectDeleted() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(projectSecurityService.getAccessibleProject(testProject.getId()))
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", org.springframework.http.HttpStatus.NOT_FOUND));
    }

    @Test
    void getMeetingDetail_DeletedProject_NotFound() {
        projectDeleted();

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.getMeetingDetail(testMeeting.getId(), testUser.getId()));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void joinMeeting_DeletedProject_NotFound() {
        projectDeleted();

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.joinMeeting(testMeeting.getId(), testUser.getId()));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
        verify(meetingParticipantRepository, never()).save(any());
    }

    @Test
    void endMeeting_DeletedWorkspace_NotFound() {
        projectDeleted();

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.endMeeting(testMeeting.getId(), testUser.getId()));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
        verify(meetingRepository, never()).save(any());
    }

    // ===== Phiên 3 (#37): người được mời / tham gia / tổ chức phải là thành viên project =====

    private CreateMeetingRequest createRequestInviting(UUID invitedUserId) {
        return CreateMeetingRequest.builder()
                .title("Họp")
                .scheduledTime(Instant.now().plusSeconds(1800))
                .invitedUserIds(List.of(invitedUserId))
                .build();
    }

    @Test
    void createMeeting_InviteeNotProjectMember_BadRequest() {
        UUID outsiderId = UUID.randomUUID();
        lenient().when(userRepository.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(projectSecurityService.getCurrentUserRole(testProject, outsiderId)).thenReturn(null);

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.createMeeting(testProject.getId(), createRequestInviting(outsiderId), testUser.getId()));

        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(meetingRepository, never()).save(any());
        verify(meetingParticipantRepository, never()).save(any());
        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
    }

    @Test
    void createMeeting_InviteeIsWorkspaceOwner_Allowed() {
        UUID ownerId = UUID.randomUUID();
        User owner = User.builder().email("owner@tntask.com").fullName("Owner").build();
        owner.setId(ownerId);
        when(userRepository.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(userRepository.findById(ownerId)).thenReturn(Optional.of(owner));
        when(projectSecurityService.getCurrentUserRole(testProject, ownerId)).thenReturn(ProjectRole.PROJECT_MANAGER);
        when(meetingRepository.save(any(Meeting.class))).thenAnswer(inv -> {
            Meeting m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });

        meetingService.createMeeting(testProject.getId(), createRequestInviting(ownerId), testUser.getId());

        verify(meetingParticipantRepository, times(2)).save(any(MeetingParticipant.class));
    }

    @Test
    @DisplayName("#55: id trùng trong invitedUserIds chỉ tạo một participant")
    void createMeeting_DuplicateInvitees_SavedOnce() {
        UUID memberId = UUID.randomUUID();
        User member = User.builder().email("dup@tntask.com").fullName("Dup").build();
        member.setId(memberId);
        when(userRepository.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(userRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(projectSecurityService.getCurrentUserRole(testProject, memberId)).thenReturn(ProjectRole.PROJECT_MEMBER);
        when(meetingRepository.save(any(Meeting.class))).thenAnswer(inv -> {
            Meeting m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });
        CreateMeetingRequest request = CreateMeetingRequest.builder()
                .title("Daily")
                .scheduledTime(Instant.now().plusSeconds(1800))
                .invitedUserIds(List.of(memberId, memberId))
                .build();

        meetingService.createMeeting(testProject.getId(), request, testUser.getId());

        verify(meetingParticipantRepository, times(2)).save(any(MeetingParticipant.class));
        verify(notificationService, times(1)).createNotification(eq(memberId), eq("MEETING_INVITATION"), any(), any(), eq("MEETING"), any());
    }

    @Test
    void updateMeeting_InviteeNotProjectMember_BadRequest() {
        UUID outsiderId = UUID.randomUUID();
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(projectSecurityService.getCurrentUserRole(testProject, outsiderId)).thenReturn(null);
        lenient().when(userRepository.findById(outsiderId)).thenReturn(Optional.of(User.builder().build()));
        com.tntask.modules.meeting.dto.UpdateMeetingRequest req = com.tntask.modules.meeting.dto.UpdateMeetingRequest.builder()
                .invitedUserIds(List.of(outsiderId)).build();

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.updateMeeting(testMeeting.getId(), req, testUser.getId()));

        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(meetingParticipantRepository, never()).save(any());
    }

    @Test
    void joinMeeting_InvitedButRemovedFromProject_Forbidden() {
        UUID removedId = UUID.randomUUID();
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        lenient().when(meetingParticipantRepository.existsByMeetingIdAndUserId(testMeeting.getId(), removedId)).thenReturn(true);
        doThrow(new AppException("Bạn không có quyền truy cập vào Dự án này", org.springframework.http.HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(testProject, removedId);

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.joinMeeting(testMeeting.getId(), removedId));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, ex.getStatus());
        verify(meetingParticipantRepository, never()).save(any());
        verify(meetingRepository, never()).save(any());
    }

    @Test
    void endMeeting_RemovedOrganizer_Forbidden() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(projectSecurityService.getCurrentUserRole(testProject, testUser.getId())).thenReturn(null);
        lenient().when(projectSecurityService.isWorkspaceOwner(testProject, testUser.getId())).thenReturn(false);

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.endMeeting(testMeeting.getId(), testUser.getId()));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, ex.getStatus());
        verify(meetingRepository, never()).save(any());
    }

    // ===== Phiên 4 (#8, #38): tạm khóa / lưu trữ =====

    private AppException notWritable() {
        return new AppException("Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: x", org.springframework.http.HttpStatus.FORBIDDEN);
    }

    @Test
    void createMeeting_NotWritable_Rejected() {
        CreateMeetingRequest request = CreateMeetingRequest.builder()
                .title("Họp").scheduledTime(Instant.now().plusSeconds(1800)).build();
        doThrow(notWritable()).when(projectSecurityService).requireWritable(testProject);

        assertThrows(AppException.class, () -> meetingService.createMeeting(testProject.getId(), request, testUser.getId()));

        verify(meetingRepository, never()).save(any());
        verify(meetingParticipantRepository, never()).save(any());
    }

    @Test
    void joinMeeting_NotWritable_Rejected() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        doThrow(notWritable()).when(projectSecurityService).requireWritable(testProject);

        assertThrows(AppException.class, () -> meetingService.joinMeeting(testMeeting.getId(), testUser.getId()));

        verify(meetingParticipantRepository, never()).save(any());
        verify(meetingRepository, never()).save(any());
        assertEquals(MeetingStatus.SCHEDULED, testMeeting.getStatus());
    }

    @Test
    void submitTranscript_NotWritable_Rejected() {
        testMeeting.setStatus(MeetingStatus.ENDED);
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        doThrow(notWritable()).when(projectSecurityService).requireWritable(testProject);

        assertThrows(AppException.class, () -> meetingService.submitTranscript(testMeeting.getId(),
                SubmitTranscriptRequest.builder().content("[00:01] PM: chào").build(), testUser.getId()));

        verify(meetingTranscriptRepository, never()).save(any());
    }

    @Test
    void endMeeting_ArchivedProject_Allowed() {
        testProject.setStatus(ProjectStatus.ARCHIVED);
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(meetingRepository.save(any(Meeting.class))).thenAnswer(inv -> inv.getArgument(0));

        MeetingResponse response = meetingService.endMeeting(testMeeting.getId(), testUser.getId());

        assertEquals("ENDED", response.getStatus());
        verify(projectSecurityService).requireNotSuspended(testProject);
        verify(projectSecurityService, never()).requireWritable(any());
    }

    @Test
    void endMeeting_Suspended_Forbidden() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        doThrow(notWritable()).when(projectSecurityService).requireNotSuspended(testProject);

        assertThrows(AppException.class, () -> meetingService.endMeeting(testMeeting.getId(), testUser.getId()));

        verify(meetingRepository, never()).save(any());
        assertEquals(MeetingStatus.SCHEDULED, testMeeting.getStatus());
    }

    @Test
    void cancelMeeting_Suspended_Forbidden() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        doThrow(notWritable()).when(projectSecurityService).requireNotSuspended(testProject);

        assertThrows(AppException.class, () -> meetingService.cancelMeeting(testMeeting.getId(), testUser.getId()));

        verify(meetingRepository, never()).save(any());
    }

    // ===== Phiên 8 (#36, #39): JWT JaaS, tên phòng, join/leave =====

    private static final String APP_ID = "vpaas-magic-cookie-abc";

    private void stubJoinable() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        lenient().when(userRepository.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        lenient().when(meetingParticipantRepository.findByMeetingIdAndUserId(testMeeting.getId(), testUser.getId()))
                .thenReturn(Optional.empty());
        lenient().when(meetingParticipantRepository.save(any(MeetingParticipant.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void jaasEnabled() {
        when(jaaSTokenService.isEnabled()).thenReturn(true);
        when(jaaSTokenService.getAppId()).thenReturn(APP_ID);
        lenient().when(jaaSTokenService.createToken(any(), any(), anyBoolean())).thenReturn("signed-jwt");
    }

    @Test
    void createMeeting_RandomRoomAndOrganizerInvited() {
        CreateMeetingRequest request = CreateMeetingRequest.builder()
                .title("Họp").scheduledTime(Instant.now().plusSeconds(1800)).build();
        when(userRepository.findById(testUser.getId())).thenReturn(Optional.of(testUser));
        when(meetingRepository.save(any(Meeting.class))).thenAnswer(inv -> {
            Meeting m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });
        List<MeetingParticipant> saved = new ArrayList<>();
        when(meetingParticipantRepository.save(any(MeetingParticipant.class))).thenAnswer(inv -> {
            saved.add(inv.getArgument(0));
            return inv.getArgument(0);
        });

        MeetingResponse response = meetingService.createMeeting(testProject.getId(), request, testUser.getId());

        assertTrue(response.getRoomUrl().matches("^https://meet\\.jit\\.si/tntask-[0-9a-f]{32}$"), response.getRoomUrl());
        assertEquals(1, saved.size());
        assertEquals(ParticipantStatus.INVITED, saved.get(0).getStatus());
        assertNull(saved.get(0).getJoinedAt());
    }

    @Test
    void joinMeeting_JaaSEnabled_ReturnsSignedRoom() {
        testMeeting.setRoomUrl("https://8x8.vc/" + APP_ID + "/tntask-x");
        stubJoinable();
        jaasEnabled();

        MeetingJoinResponse result = meetingService.joinMeeting(testMeeting.getId(), testUser.getId());

        assertEquals("8x8.vc", result.getDomain());
        assertEquals(APP_ID + "/tntask-x", result.getRoomName());
        assertEquals("signed-jwt", result.getJwt());
        assertEquals("https://8x8.vc/" + APP_ID + "/external_api.js", result.getExternalApiUrl());
        verify(jaaSTokenService).createToken(eq("tntask-x"), any(), eq(true));
    }

    @Test
    void joinMeeting_InviteeNotManager_NotModerator() {
        User invitee = User.builder().email("m@tntask.com").fullName("Member").build();
        invitee.setId(UUID.randomUUID());
        testMeeting.setRoomUrl("https://8x8.vc/" + APP_ID + "/tntask-x");
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(meetingParticipantRepository.existsByMeetingIdAndUserId(testMeeting.getId(), invitee.getId())).thenReturn(true);
        when(userRepository.findById(invitee.getId())).thenReturn(Optional.of(invitee));
        when(meetingParticipantRepository.findByMeetingIdAndUserId(testMeeting.getId(), invitee.getId()))
                .thenReturn(Optional.empty());
        when(meetingParticipantRepository.save(any(MeetingParticipant.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(projectSecurityService.getCurrentUserRole(testProject, invitee.getId())).thenReturn(ProjectRole.PROJECT_MEMBER);
        lenient().when(projectSecurityService.isWorkspaceOwner(testProject, invitee.getId())).thenReturn(false);
        jaasEnabled();

        meetingService.joinMeeting(testMeeting.getId(), invitee.getId());

        verify(jaaSTokenService).createToken(eq("tntask-x"), any(), eq(false));
    }

    @Test
    void joinMeeting_LegacyPublicRoom_MigratedToJaaS() {
        testMeeting.setRoomUrl("https://meet.jit.si/tntask-old");
        stubJoinable();
        jaasEnabled();

        MeetingJoinResponse result = meetingService.joinMeeting(testMeeting.getId(), testUser.getId());

        assertEquals(APP_ID + "/tntask-old", result.getRoomName());
        assertEquals("https://8x8.vc/" + APP_ID + "/tntask-old", testMeeting.getRoomUrl());
        assertEquals(testMeeting.getRoomUrl(), result.getRoomUrl());
    }

    @Test
    void joinMeeting_JaaSDisabled_PublicRoomNoJwt() {
        testMeeting.setRoomUrl("https://meet.jit.si/tntask-x");
        stubJoinable();
        when(jaaSTokenService.isEnabled()).thenReturn(false);

        MeetingJoinResponse result = meetingService.joinMeeting(testMeeting.getId(), testUser.getId());

        assertEquals("meet.jit.si", result.getDomain());
        assertEquals("tntask-x", result.getRoomName());
        assertNull(result.getJwt());
        assertEquals("https://meet.jit.si/external_api.js", result.getExternalApiUrl());
        verify(jaaSTokenService, never()).createToken(any(), any(), anyBoolean());
    }

    @Test
    void joinMeeting_NotInvited_NoTokenIssued() {
        UUID strangerId = UUID.randomUUID();
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(meetingParticipantRepository.existsByMeetingIdAndUserId(testMeeting.getId(), strangerId)).thenReturn(false);

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.joinMeeting(testMeeting.getId(), strangerId));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, ex.getStatus());
        verify(jaaSTokenService, never()).createToken(any(), any(), anyBoolean());
    }

    @Test
    void joinMeeting_Rejoin_ClearsLeftAt() {
        Instant t0 = Instant.now().minusSeconds(600);
        MeetingParticipant existing = MeetingParticipant.builder()
                .meeting(testMeeting).user(testUser).status(ParticipantStatus.JOINED)
                .joinedAt(t0).leftAt(Instant.now().minusSeconds(60)).build();
        stubJoinable();
        when(meetingParticipantRepository.findByMeetingIdAndUserId(testMeeting.getId(), testUser.getId()))
                .thenReturn(Optional.of(existing));

        meetingService.joinMeeting(testMeeting.getId(), testUser.getId());

        assertNull(existing.getLeftAt());
        assertEquals(t0, existing.getJoinedAt());
    }

    @Test
    void leaveMeeting_SetsLeftAt() {
        MeetingParticipant existing = MeetingParticipant.builder()
                .meeting(testMeeting).user(testUser).status(ParticipantStatus.JOINED)
                .joinedAt(Instant.now().minusSeconds(600)).build();
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(meetingParticipantRepository.findByMeetingIdAndUserId(testMeeting.getId(), testUser.getId()))
                .thenReturn(Optional.of(existing));
        lenient().when(meetingParticipantRepository.save(any(MeetingParticipant.class))).thenAnswer(inv -> inv.getArgument(0));

        MeetingParticipantDto result = meetingService.leaveMeeting(testMeeting.getId(), testUser.getId());

        assertNotNull(existing.getLeftAt());
        assertEquals(ParticipantStatus.JOINED, existing.getStatus());
        assertNotNull(result.getLeftAt());
    }

    @Test
    void leaveMeeting_NoParticipant_NotFound() {
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(meetingParticipantRepository.findByMeetingIdAndUserId(testMeeting.getId(), testUser.getId()))
                .thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class,
                () -> meetingService.leaveMeeting(testMeeting.getId(), testUser.getId()));

        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void leaveMeeting_ArchivedProject_StillAllowed() {
        MeetingParticipant existing = MeetingParticipant.builder()
                .meeting(testMeeting).user(testUser).status(ParticipantStatus.JOINED)
                .joinedAt(Instant.now()).build();
        when(meetingRepository.findById(testMeeting.getId())).thenReturn(Optional.of(testMeeting));
        when(meetingParticipantRepository.findByMeetingIdAndUserId(testMeeting.getId(), testUser.getId()))
                .thenReturn(Optional.of(existing));
        lenient().when(meetingParticipantRepository.save(any(MeetingParticipant.class))).thenAnswer(inv -> inv.getArgument(0));

        meetingService.leaveMeeting(testMeeting.getId(), testUser.getId());

        verify(projectSecurityService, never()).requireWritable(any());
    }

    // ===== #41: danh sách cuộc họp đếm người tham gia theo lô =====

    record IdCount(UUID getId, long getCount) implements com.tntask.common.base.IdCountProjection {}

    private Meeting secondMeeting() {
        Meeting m = Meeting.builder().project(testProject).organizer(testUser).title("Retro")
                .scheduledTime(Instant.now()).status(MeetingStatus.SCHEDULED)
                .roomUrl("https://meet.jit.si/tntask-2").participants(new ArrayList<>()).build();
        m.setId(UUID.randomUUID());
        return m;
    }

    @Test
    void getProjectMeetings_ParticipantCountFromBatch() {
        Meeting m2 = secondMeeting();
        when(meetingRepository.findByProjectIdOrderByScheduledTimeDesc(testProject.getId())).thenReturn(List.of(testMeeting, m2));
        when(meetingParticipantRepository.countGroupedByMeetingIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(testMeeting.getId(), 3), new IdCount(m2.getId(), 1)));

        List<MeetingResponse> res = meetingService.getProjectMeetings(testProject.getId(), null, testUser.getId());

        assertEquals(3, res.get(0).getParticipantCount());
        assertEquals(1, res.get(1).getParticipantCount());
        verify(meetingParticipantRepository, times(1)).countGroupedByMeetingIdIn(org.mockito.ArgumentMatchers.anyCollection());
    }

    @Test
    void getWorkspaceMeetings_ParticipantCountFromBatch() {
        UUID wsId = testWorkspace.getId();
        UUID userId = testUser.getId();
        Meeting m2 = secondMeeting();
        when(workspaceSecurityService.getRole(wsId, userId)).thenReturn(WorkspaceRole.PROJECT_MEMBER);
        when(meetingRepository.findAccessibleByWorkspaceId(wsId, userId, false)).thenReturn(List.of(testMeeting, m2));
        when(meetingParticipantRepository.countGroupedByMeetingIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(m2.getId(), 2)));

        List<MeetingResponse> res = meetingService.getWorkspaceMeetings(wsId, null, userId);

        assertEquals(0, res.get(0).getParticipantCount());
        assertEquals(2, res.get(1).getParticipantCount());
        verify(meetingParticipantRepository, times(1)).countGroupedByMeetingIdIn(org.mockito.ArgumentMatchers.anyCollection());
    }
}
