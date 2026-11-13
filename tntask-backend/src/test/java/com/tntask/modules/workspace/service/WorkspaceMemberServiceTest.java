package com.tntask.modules.workspace.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import com.tntask.modules.task.repository.TaskRepository;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkspaceMemberServiceTest {

    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;

    @Mock
    private WorkspaceSecurityService workspaceSecurityService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private com.tntask.modules.task.repository.TaskAssigneeRepository taskAssigneeRepository;

    @Mock
    private com.tntask.modules.task.repository.SubtaskRepository subtaskRepository;

    @Mock
    private com.tntask.modules.project.repository.ProjectMemberRepository projectMemberRepository;

    @Mock
    private com.tntask.config.WebSocketSessionRegistry webSocketSessionRegistry;

    @Mock
    private com.tntask.modules.notification.service.NotificationService notificationService;

    @InjectMocks
    private WorkspaceMemberService workspaceMemberService;

    private UUID workspaceId;
    private UUID actorId;
    private UUID memberId;
    private Workspace workspace;
    private User actorUser;
    private User memberUser;

    @BeforeEach
    void setUp() {
        workspaceId = UUID.randomUUID();
        actorId = UUID.randomUUID();
        memberId = UUID.randomUUID();

        actorUser = User.builder()
                .email("owner@tntask.com")
                .fullName("Owner User")
                .build();
        actorUser.setId(actorId);

        memberUser = User.builder()
                .email("member@tntask.com")
                .fullName("Member User")
                .build();
        memberUser.setId(UUID.randomUUID());

        workspace = Workspace.builder()
                .name("Engineering Team")
                .build();
        workspace.setId(workspaceId);
    }

    private WorkspaceMember createMember(UUID id, User user, WorkspaceRole role, MemberStatus status) {
        WorkspaceMember member = WorkspaceMember.builder()
                .workspace(workspace)
                .user(user)
                .role(role)
                .status(status)
                .build();
        member.setId(id);
        return member;
    }

    @Test
    @DisplayName("BR-WS-01: Cannot demote sole owner")
    void changeMemberRole_whenSoleOwner_shouldThrowAppException() {
        WorkspaceMember soleOwner = createMember(memberId, actorUser, WorkspaceRole.OWNER, MemberStatus.ACTIVE);

        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(soleOwner));
        when(workspaceMemberRepository.countByWorkspaceIdAndRoleAndStatus(
                workspaceId, WorkspaceRole.OWNER, MemberStatus.ACTIVE
        )).thenReturn(1L);

        assertThatThrownBy(() -> workspaceMemberService.changeMemberRole(
                workspaceId, actorId, memberId, WorkspaceRole.PROJECT_MEMBER
        )).isInstanceOf(AppException.class)
                .hasMessageContaining("Chủ sở hữu (Owner) duy nhất");

        verify(workspaceMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("Change member role should succeed when there are multiple owners or promoting to owner")
    void changeMemberRole_whenValid_shouldSucceed() {
        WorkspaceMember normalMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);

        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(normalMember));
        when(workspaceMemberRepository.save(any(WorkspaceMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = workspaceMemberService.changeMemberRole(
                workspaceId, actorId, memberId, WorkspaceRole.PROJECT_MANAGER
        );

        assertThat(response).isNotNull();
        assertThat(response.role()).isEqualTo(WorkspaceRole.PROJECT_MANAGER);
        verify(workspaceMemberRepository).save(normalMember);
    }

    @Test
    @DisplayName("BR-WS-01: Cannot remove sole owner")
    void removeMember_whenSoleOwner_shouldThrowAppException() {
        WorkspaceMember soleOwner = createMember(memberId, actorUser, WorkspaceRole.OWNER, MemberStatus.ACTIVE);

        when(workspaceSecurityService.requireOwnerOrManager(workspaceId, actorId)).thenReturn(soleOwner);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(soleOwner));
        when(workspaceMemberRepository.countByWorkspaceIdAndRoleAndStatus(
                workspaceId, WorkspaceRole.OWNER, MemberStatus.ACTIVE
        )).thenReturn(1L);

        assertThatThrownBy(() -> workspaceMemberService.removeMember(workspaceId, actorId, memberId))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Không thể xóa Chủ sở hữu duy nhất");
    }

    @Test
    @DisplayName("PM cannot remove another PM or OWNER")
    void removeMember_whenPMAttemptsToRemovePM_shouldThrowForbidden() {
        WorkspaceMember pmActor = createMember(UUID.randomUUID(), actorUser, WorkspaceRole.PROJECT_MANAGER, MemberStatus.ACTIVE);
        WorkspaceMember targetPM = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MANAGER, MemberStatus.ACTIVE);

        when(workspaceSecurityService.requireOwnerOrManager(workspaceId, actorId)).thenReturn(pmActor);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(targetPM));

        assertThatThrownBy(() -> workspaceMemberService.removeMember(workspaceId, actorId, memberId))
                .isInstanceOf(AppException.class)
                .satisfies(e -> assertThat(((AppException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("BR-WS-02: Sole owner cannot leave workspace without transferring ownership")
    void leaveWorkspace_whenSoleOwner_shouldThrowAppException() {
        WorkspaceMember soleOwner = createMember(memberId, actorUser, WorkspaceRole.OWNER, MemberStatus.ACTIVE);

        when(workspaceSecurityService.requireActiveMember(workspaceId, actorId)).thenReturn(soleOwner);
        when(workspaceMemberRepository.countByWorkspaceIdAndRoleAndStatus(
                workspaceId, WorkspaceRole.OWNER, MemberStatus.ACTIVE
        )).thenReturn(1L);

        assertThatThrownBy(() -> workspaceMemberService.leaveWorkspace(workspaceId, actorId))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Bạn là Chủ sở hữu duy nhất");
    }

    @Test
    @DisplayName("Normal member can leave workspace and unfinished tasks get marked needs reassignment (BR-WS-03)")
    void leaveWorkspace_whenNormalMember_shouldSucceed() {
        WorkspaceMember normalMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);

        when(workspaceSecurityService.requireActiveMember(workspaceId, memberUser.getId())).thenReturn(normalMember);

        workspaceMemberService.leaveWorkspace(workspaceId, memberUser.getId());

        assertThat(normalMember.getStatus()).isEqualTo(MemberStatus.REMOVED);
        verify(workspaceMemberRepository).save(normalMember);
        verify(taskRepository).markNeedsReassignmentByUserInWorkspace(memberUser.getId(), workspaceId);
    }

    @Test
    @DisplayName("BR-WS-03: Removing a member marks their unfinished tasks as needs_reassignment")
    void removeMember_whenValid_shouldMarkTasksNeedsReassignment() {
        WorkspaceMember ownerActor = createMember(UUID.randomUUID(), actorUser, WorkspaceRole.OWNER, MemberStatus.ACTIVE);
        WorkspaceMember targetMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);

        when(workspaceSecurityService.requireOwnerOrManager(workspaceId, actorId)).thenReturn(ownerActor);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(targetMember));

        workspaceMemberService.removeMember(workspaceId, actorId, memberId);

        assertThat(targetMember.getStatus()).isEqualTo(MemberStatus.REMOVED);
        verify(workspaceMemberRepository).save(targetMember);
        verify(taskRepository).markNeedsReassignmentByUserInWorkspace(memberUser.getId(), workspaceId);
    }

    @Test
    @DisplayName("#2: Loại thành viên khỏi workspace thì gỡ luôn mọi project_member của workspace")
    void removeMember_MarksProjectMembershipsRemoved() {
        WorkspaceMember ownerActor = createMember(UUID.randomUUID(), actorUser, WorkspaceRole.OWNER, MemberStatus.ACTIVE);
        WorkspaceMember targetMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);
        when(workspaceSecurityService.requireOwnerOrManager(workspaceId, actorId)).thenReturn(ownerActor);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(targetMember));

        workspaceMemberService.removeMember(workspaceId, actorId, memberId);

        verify(projectMemberRepository).removeAllActiveByUserIdAndWorkspaceId(memberUser.getId(), workspaceId);
    }

    @Test
    @DisplayName("#2: Rời workspace thì gỡ luôn mọi project_member của workspace")
    void leaveWorkspace_MarksProjectMembershipsRemoved() {
        WorkspaceMember normalMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);
        when(workspaceSecurityService.requireActiveMember(workspaceId, memberUser.getId())).thenReturn(normalMember);

        workspaceMemberService.leaveWorkspace(workspaceId, memberUser.getId());

        verify(projectMemberRepository).removeAllActiveByUserIdAndWorkspaceId(memberUser.getId(), workspaceId);
    }

    @Test
    @DisplayName("#2: Loại Owner duy nhất bị chặn thì không đụng tới project_member")
    void removeMember_LastOwner_DoesNotTouchProjectMemberships() {
        WorkspaceMember soleOwner = createMember(memberId, actorUser, WorkspaceRole.OWNER, MemberStatus.ACTIVE);
        when(workspaceSecurityService.requireOwnerOrManager(workspaceId, actorId)).thenReturn(soleOwner);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(soleOwner));
        when(workspaceMemberRepository.countByWorkspaceIdAndRoleAndStatus(
                workspaceId, WorkspaceRole.OWNER, MemberStatus.ACTIVE)).thenReturn(1L);

        assertThatThrownBy(() -> workspaceMemberService.removeMember(workspaceId, actorId, memberId))
                .isInstanceOf(AppException.class);
        verify(projectMemberRepository, never()).removeAllActiveByUserIdAndWorkspaceId(any(), any());
    }

    @Test
    @DisplayName("#52: Không đổi được vai trò của thành viên đã bị loại")
    void changeMemberRole_RemovedMember_BadRequest() {
        WorkspaceMember removed = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.REMOVED);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(removed));

        assertThatThrownBy(() -> workspaceMemberService.changeMemberRole(
                workspaceId, actorId, memberId, WorkspaceRole.OWNER))
                .isInstanceOf(AppException.class)
                .satisfies(e -> assertThat(((AppException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(workspaceMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("#52: Hạ quyền Owner đã bị loại báo 'không còn hoạt động', không phải 'Owner duy nhất'")
    void changeMemberRole_RemovedOwner_BadRequestNotLastOwnerError() {
        WorkspaceMember removedOwner = createMember(memberId, memberUser, WorkspaceRole.OWNER, MemberStatus.REMOVED);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(removedOwner));
        lenient().when(workspaceMemberRepository.countByWorkspaceIdAndRoleAndStatus(
                workspaceId, WorkspaceRole.OWNER, MemberStatus.ACTIVE)).thenReturn(1L);

        assertThatThrownBy(() -> workspaceMemberService.changeMemberRole(
                workspaceId, actorId, memberId, WorkspaceRole.PROJECT_MEMBER))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("không còn hoạt động");
    }

    @Test
    @DisplayName("#50: Loại thành viên đóng phiên WebSocket của họ trong workspace")
    void removeMember_ClosesUserWorkspaceSessions() {
        WorkspaceMember ownerActor = createMember(UUID.randomUUID(), actorUser, WorkspaceRole.OWNER, MemberStatus.ACTIVE);
        WorkspaceMember targetMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);
        when(workspaceSecurityService.requireOwnerOrManager(workspaceId, actorId)).thenReturn(ownerActor);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(targetMember));

        workspaceMemberService.removeMember(workspaceId, actorId, memberId);

        verify(webSocketSessionRegistry).closeUserWorkspaceSessions(memberUser.getId(), workspaceId);
    }

    @Test
    @DisplayName("#50: Rời workspace đóng phiên WebSocket của mình trong workspace")
    void leaveWorkspace_ClosesUserWorkspaceSessions() {
        WorkspaceMember normalMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);
        when(workspaceSecurityService.requireActiveMember(workspaceId, memberUser.getId())).thenReturn(normalMember);

        workspaceMemberService.leaveWorkspace(workspaceId, memberUser.getId());

        verify(webSocketSessionRegistry).closeUserWorkspaceSessions(memberUser.getId(), workspaceId);
    }

    // ===== #45 =====

    @Test
    void changeMemberRole_NotifiesTarget() {
        WorkspaceMember normalMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);
        when(workspaceMemberRepository.findById(memberId)).thenReturn(Optional.of(normalMember));
        when(workspaceMemberRepository.save(any(WorkspaceMember.class))).thenAnswer(invocation -> invocation.getArgument(0));

        workspaceMemberService.changeMemberRole(workspaceId, actorId, memberId, WorkspaceRole.PROJECT_MANAGER);

        verify(notificationService).createNotification(eq(memberUser.getId()), eq("WORKSPACE_ROLE_CHANGED"), any(), any(), eq("WORKSPACE"), eq(workspaceId));
    }

    // ===== #60: workspace bị tạm khóa =====

    private AppException suspended() {
        return new AppException("Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: x", HttpStatus.FORBIDDEN);
    }

    @Test
    void changeMemberRole_Suspended_Forbidden() {
        doThrow(suspended()).when(workspaceSecurityService).requireNotSuspended(workspaceId);

        assertThatThrownBy(() -> workspaceMemberService.changeMemberRole(workspaceId, actorId, memberId, WorkspaceRole.PROJECT_MANAGER))
                .isInstanceOf(AppException.class).hasMessageContaining("tạm đình chỉ");
        verify(workspaceMemberRepository, never()).save(any());
    }

    @Test
    void removeMember_Suspended_Forbidden() {
        WorkspaceMember actor = createMember(UUID.randomUUID(), actorUser, WorkspaceRole.OWNER, MemberStatus.ACTIVE);
        when(workspaceSecurityService.requireOwnerOrManager(workspaceId, actorId)).thenReturn(actor);
        doThrow(suspended()).when(workspaceSecurityService).requireNotSuspended(workspaceId);

        assertThatThrownBy(() -> workspaceMemberService.removeMember(workspaceId, actorId, memberId))
                .isInstanceOf(AppException.class).hasMessageContaining("tạm đình chỉ");
        verify(workspaceMemberRepository, never()).save(any());
        verify(taskRepository, never()).markNeedsReassignmentByUserInWorkspace(any(), any());
    }

    @Test
    void leaveWorkspace_Suspended_Forbidden() {
        WorkspaceMember normalMember = createMember(memberId, memberUser, WorkspaceRole.PROJECT_MEMBER, MemberStatus.ACTIVE);
        when(workspaceSecurityService.requireActiveMember(workspaceId, memberUser.getId())).thenReturn(normalMember);
        doThrow(suspended()).when(workspaceSecurityService).requireNotSuspended(workspaceId);

        assertThatThrownBy(() -> workspaceMemberService.leaveWorkspace(workspaceId, memberUser.getId()))
                .isInstanceOf(AppException.class).hasMessageContaining("tạm đình chỉ");
        assertThat(normalMember.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        verify(workspaceMemberRepository, never()).save(any());
    }
}
