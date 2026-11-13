package com.tntask.modules.admin.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.admin.dto.AdminProjectSummaryResponse;
import com.tntask.modules.admin.dto.AdminSystemOverviewResponse;
import com.tntask.modules.admin.dto.AdminUserDetailResponse;
import com.tntask.modules.admin.dto.AdminUserSummaryResponse;
import com.tntask.modules.admin.dto.AdminWorkspaceSummaryResponse;
import com.tntask.modules.admin.dto.UpdateSuspensionRequest;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.task.repository.TaskRepository;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import com.tntask.modules.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private com.tntask.config.WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private AdminServiceImpl adminService;

    private UUID adminId;
    private UUID targetUserId;
    private User targetUser;
    private Workspace sampleWorkspace;
    private Project sampleProject;

    @BeforeEach
    void setUp() {
        adminId = UUID.randomUUID();
        targetUserId = UUID.randomUUID();

        targetUser = User.builder()
                .email("member@tntask.dev")
                .fullName("Nguyen Van A")
                .passwordHash("hashed")
                .status(UserStatus.ACTIVE)
                .systemRole(SystemRole.USER)
                .build();
        targetUser.setId(targetUserId);
        targetUser.setCreatedAt(Instant.now());
        targetUser.setUpdatedAt(Instant.now());

        sampleWorkspace = Workspace.builder()
                .name("Workspace Alpha")
                .build();
        sampleWorkspace.setId(UUID.randomUUID());

        sampleProject = Project.builder()
                .name("Project TnTask")
                .workspace(sampleWorkspace)
                .status(ProjectStatus.ACTIVE)
                .build();
        sampleProject.setId(UUID.randomUUID());
    }

    @Test
    @DisplayName("FR-ADMIN-04: Lấy số liệu thống kê tổng quan hệ thống thành công")
    void getSystemOverview_success() {
        when(userRepository.count()).thenReturn(100L);
        when(userRepository.countByStatus(UserStatus.ACTIVE)).thenReturn(90L);
        when(userRepository.countByStatus(UserStatus.LOCKED)).thenReturn(10L);
        when(userRepository.countBySystemRole(SystemRole.SYSTEM_ADMIN)).thenReturn(2L);
        when(workspaceRepository.countByDeletedAtIsNull()).thenReturn(20L);
        when(projectRepository.countByDeletedAtIsNull()).thenReturn(45L);
        when(projectRepository.countByStatusAndDeletedAtIsNull(ProjectStatus.ACTIVE)).thenReturn(40L);
        when(projectRepository.countByStatusAndDeletedAtIsNull(ProjectStatus.ARCHIVED)).thenReturn(5L);
        when(taskRepository.count()).thenReturn(350L);

        AdminSystemOverviewResponse overview = adminService.getSystemOverview();

        assertNotNull(overview);
        assertEquals(100L, overview.getTotalUsers());
        assertEquals(90L, overview.getActiveUsers());
        assertEquals(10L, overview.getLockedUsers());
        assertEquals(2L, overview.getSystemAdmins());
        assertEquals(20L, overview.getTotalWorkspaces());
        assertEquals(45L, overview.getTotalProjects());
        assertEquals(40L, overview.getActiveProjects());
        assertEquals(5L, overview.getArchivedProjects());
        assertEquals(350L, overview.getTotalTasks());
    }

    @Test
    @DisplayName("FR-ADMIN-01: Lấy danh sách người dùng với phân trang và số lượng Workspace/Project")
    void getUsers_success() {
        Page<User> userPage = new PageImpl<>(List.of(targetUser));
        when(userRepository.searchUsers(eq("Nguyen"), eq(UserStatus.ACTIVE), eq(SystemRole.USER), any(Pageable.class)))
                .thenReturn(userPage);
        when(workspaceMemberRepository.countActiveGroupedByUserIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(targetUserId, 2)));
        when(projectMemberRepository.countActiveGroupedByUserIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(targetUserId, 5)));

        Page<AdminUserSummaryResponse> result = adminService.getUsers("Nguyen", UserStatus.ACTIVE, SystemRole.USER, 0, 10);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        AdminUserSummaryResponse summary = result.getContent().get(0);
        assertEquals(targetUserId, summary.getId());
        assertEquals("member@tntask.dev", summary.getEmail());
        assertEquals(2L, summary.getWorkspaceCount());
        assertEquals(5L, summary.getProjectCount());
        verify(workspaceMemberRepository, never()).countByUserIdAndStatus(any(), any());
        verify(projectMemberRepository, never()).countByUserIdAndStatus(any(), any());
    }

    @Test
    @DisplayName("FR-ADMIN-01: Xem chi tiết tài khoản kèm Read-only Audit View")
    void getUserDetail_success() {
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));

        WorkspaceMember wm = WorkspaceMember.builder()
                .workspace(sampleWorkspace)
                .user(targetUser)
                .role(WorkspaceRole.PROJECT_MANAGER)
                .status(MemberStatus.ACTIVE)
                .build();
        wm.setCreatedAt(Instant.now());
        when(workspaceMemberRepository.findAllByUserIdWithWorkspace(targetUserId)).thenReturn(List.of(wm));

        ProjectMember pm = ProjectMember.builder()
                .project(sampleProject)
                .user(targetUser)
                .role(ProjectRole.PROJECT_MEMBER)
                .status(ProjectMemberStatus.ACTIVE)
                .build();
        pm.setCreatedAt(Instant.now());
        when(projectMemberRepository.findAllByUserIdWithProject(targetUserId)).thenReturn(List.of(pm));

        AdminUserDetailResponse detail = adminService.getUserDetail(targetUserId);

        assertNotNull(detail);
        assertEquals(targetUserId, detail.getId());
        assertEquals(1, detail.getWorkspaces().size());
        assertEquals("Workspace Alpha", detail.getWorkspaces().get(0).getWorkspaceName());
        assertEquals(WorkspaceRole.PROJECT_MANAGER, detail.getWorkspaces().get(0).getRole());
        assertEquals(1, detail.getProjects().size());
        assertEquals("Project TnTask", detail.getProjects().get(0).getProjectName());
        assertEquals(ProjectRole.PROJECT_MEMBER, detail.getProjects().get(0).getRole());
    }

    @Test
    @DisplayName("FR-ADMIN-02: Khóa tài khoản thành công")
    void updateUserStatus_lock_success() {
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        when(workspaceMemberRepository.findAllByUserIdWithWorkspace(targetUserId)).thenReturn(Collections.emptyList());
        when(projectMemberRepository.findAllByUserIdWithProject(targetUserId)).thenReturn(Collections.emptyList());

        AdminUserDetailResponse updated = adminService.updateUserStatus(adminId, targetUserId, UserStatus.LOCKED);

        assertNotNull(updated);
        assertEquals(UserStatus.LOCKED, targetUser.getStatus());
        verify(userRepository, times(1)).save(targetUser);
    }

    @Test
    @DisplayName("#46: Khóa tài khoản đóng các phiên WebSocket đang mở")
    void updateUserStatus_lock_closesWebSocketSessions() {
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        lenient().when(workspaceMemberRepository.findAllByUserIdWithWorkspace(targetUserId)).thenReturn(Collections.emptyList());
        lenient().when(projectMemberRepository.findAllByUserIdWithProject(targetUserId)).thenReturn(Collections.emptyList());

        adminService.updateUserStatus(adminId, targetUserId, UserStatus.LOCKED);

        verify(webSocketSessionRegistry).closeUserSessions(targetUserId);
    }

    @Test
    @DisplayName("#46: Mở khóa không đóng phiên WebSocket")
    void updateUserStatus_unlock_doesNotCloseSessions() {
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        lenient().when(workspaceMemberRepository.findAllByUserIdWithWorkspace(targetUserId)).thenReturn(Collections.emptyList());
        lenient().when(projectMemberRepository.findAllByUserIdWithProject(targetUserId)).thenReturn(Collections.emptyList());

        adminService.updateUserStatus(adminId, targetUserId, UserStatus.ACTIVE);

        verify(webSocketSessionRegistry, never()).closeUserSessions(any());
    }

    @Test
    @DisplayName("FR-ADMIN-02: Khóa tài khoản thất bại khi cố gắng tự khóa chính mình")
    void updateUserStatus_selfLock_throwsException() {
        AppException ex = assertThrows(AppException.class, () ->
                adminService.updateUserStatus(adminId, adminId, UserStatus.LOCKED)
        );
        assertTrue(ex.getMessage().contains("không thể tự khóa tài khoản của chính mình"));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("FR-ADMIN-03: Xóa tài khoản thành công khi đủ điều kiện an toàn")
    void deleteUser_success() {
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));
        when(workspaceMemberRepository.findWorkspaceIdsWhereUserIsSoleOwner(targetUserId)).thenReturn(Collections.emptyList());
        when(projectMemberRepository.findAllByUserIdWithProject(targetUserId)).thenReturn(Collections.emptyList());
        when(workspaceMemberRepository.findAllByUserIdWithWorkspace(targetUserId)).thenReturn(Collections.emptyList());

        assertDoesNotThrow(() -> adminService.deleteUser(adminId, targetUserId));
        verify(userRepository, times(1)).delete(targetUser);
    }

    @Test
    @DisplayName("FR-ADMIN-03: Không thể tự xóa chính mình")
    void deleteUser_selfDelete_throwsException() {
        AppException ex = assertThrows(AppException.class, () ->
                adminService.deleteUser(adminId, adminId)
        );
        assertTrue(ex.getMessage().contains("không thể tự xóa"));
        verify(userRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Admin: Lấy danh sách workspace phân trang")
    void getWorkspaces_success() {
        Page<Workspace> page = new PageImpl<>(List.of(sampleWorkspace));
        when(workspaceRepository.searchWorkspacesForAdmin(eq("Alpha"), eq(false), any(Pageable.class))).thenReturn(page);
        when(workspaceMemberRepository.countActiveGroupedByWorkspaceIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(sampleWorkspace.getId(), 3)));
        when(projectRepository.countNotDeletedGroupedByWorkspaceIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(sampleWorkspace.getId(), 2)));

        Page<AdminWorkspaceSummaryResponse> result = adminService.getWorkspaces("Alpha", false, 0, 10);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(sampleWorkspace.getId(), result.getContent().get(0).getId());
        assertEquals("Workspace Alpha", result.getContent().get(0).getName());
        assertEquals(3L, result.getContent().get(0).getMembersCount());
        assertEquals(2L, result.getContent().get(0).getProjectsCount());
        assertEquals("Chưa có chủ sở hữu", result.getContent().get(0).getOwnerName());
        verify(workspaceMemberRepository, times(1)).findByWorkspaceIdInAndRoleAndStatusWithUser(
                org.mockito.ArgumentMatchers.anyCollection(), eq(WorkspaceRole.OWNER), eq(MemberStatus.ACTIVE));
        verify(workspaceMemberRepository, never()).findFirstByWorkspaceIdAndRoleAndStatus(any(), any(), any());
        verify(workspaceMemberRepository, never()).countByWorkspaceIdAndStatus(any(), any());
    }

    @Test
    @DisplayName("Admin: Vô hiệu hóa và mở khóa workspace")
    void toggleWorkspaceSuspension_success() {
        when(workspaceRepository.findByIdAndDeletedAtIsNull(sampleWorkspace.getId())).thenReturn(Optional.of(sampleWorkspace));
        when(workspaceRepository.save(any(Workspace.class))).thenAnswer(i -> i.getArgument(0));

        AdminWorkspaceSummaryResponse res1 = adminService.toggleWorkspaceSuspension(adminId, sampleWorkspace.getId(), true, "Vi phạm điều khoản dịch vụ");
        assertTrue(res1.isSuspended());
        assertEquals("Vi phạm điều khoản dịch vụ", res1.getSuspensionReason());

        AdminWorkspaceSummaryResponse res2 = adminService.toggleWorkspaceSuspension(adminId, sampleWorkspace.getId(), false, null);
        assertFalse(res2.isSuspended());
        assertNull(res2.getSuspensionReason());
    }

    @Test
    @DisplayName("Admin: Lấy danh sách project phân trang")
    void getProjects_success() {
        Page<Project> page = new PageImpl<>(List.of(sampleProject));
        when(projectRepository.searchProjectsForAdmin(isNull(), eq("TnTask"), eq(false), any(Pageable.class))).thenReturn(page);
        when(projectMemberRepository.countActiveGroupedByProjectIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(sampleProject.getId(), 4)));
        when(taskRepository.countNotDeletedGroupedByProjectIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(sampleProject.getId(), 15)));

        Page<AdminProjectSummaryResponse> result = adminService.getProjects(null, "TnTask", false, 0, 10);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(sampleProject.getId(), result.getContent().get(0).getId());
        assertEquals("Project TnTask", result.getContent().get(0).getName());
        assertEquals("Workspace Alpha", result.getContent().get(0).getWorkspaceName());
        assertEquals(4L, result.getContent().get(0).getMembersCount());
        assertEquals(15L, result.getContent().get(0).getTasksCount());
        verify(projectMemberRepository, never()).countByProjectIdAndStatus(any(), any());
        verify(taskRepository, never()).countByProjectIdAndDeletedAtIsNull(any());
    }

    @Test
    @DisplayName("Admin: Vô hiệu hóa và mở khóa project")
    void toggleProjectSuspension_success() {
        when(projectRepository.findByIdAndDeletedAtIsNull(sampleProject.getId())).thenReturn(Optional.of(sampleProject));
        when(projectRepository.save(any(Project.class))).thenAnswer(i -> i.getArgument(0));

        AdminProjectSummaryResponse res1 = adminService.toggleProjectSuspension(adminId, sampleProject.getId(), true, "Nghi vấn rò rỉ mã độc");
        assertTrue(res1.isSuspended());
        assertEquals("Nghi vấn rò rỉ mã độc", res1.getSuspensionReason());

        AdminProjectSummaryResponse res2 = adminService.toggleProjectSuspension(adminId, sampleProject.getId(), false, null);
        assertFalse(res2.isSuspended());
        assertNull(res2.getSuspensionReason());
    }
    record IdCount(UUID getId, long getCount) implements com.tntask.common.base.IdCountProjection {}
}
