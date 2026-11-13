package com.tntask.modules.project.service;

import com.tntask.common.exception.AppException;
import com.tntask.config.WebSocketSessionRegistry;
import com.tntask.modules.activitylog.service.ActivityLogService;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.dto.AddProjectMemberRequest;
import com.tntask.modules.project.dto.CreateProjectRequest;
import com.tntask.modules.project.dto.UpdateProjectRequest;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.workspace.repository.WorkspaceRepository;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import org.springframework.http.HttpStatus;
import com.tntask.modules.task.repository.SubtaskRepository;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private TaskAssigneeRepository taskAssigneeRepository;
    @Mock private SubtaskRepository subtaskRepository;
    @Mock private ProjectSecurityService projectSecurityService;
    @Mock private ActivityLogService activityLogService;
    @Mock private WebSocketSessionRegistry webSocketSessionRegistry;
    @Mock private ProjectRepository projectRepository;
    @Mock private WorkspaceRepository workspaceRepository;
    @Mock private WorkspaceSecurityService workspaceSecurityService;
    @Mock private SprintRepository sprintRepository;
    @Mock private com.tntask.modules.workspace.repository.WorkspaceMemberRepository workspaceMemberRepository;
    @Mock private com.tntask.modules.auth.repository.UserRepository userRepository;
    @Mock private com.tntask.modules.notification.service.NotificationService notificationService;

    @InjectMocks
    private ProjectService projectService;

    private final UUID projectId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private Project project;
    private Workspace workspace;
    private User removedUser;

    @BeforeEach
    void setUp() {
        workspace = Workspace.builder().name("W").build();
        workspace.setId(UUID.randomUUID());
        project = Project.builder().name("P").workspace(workspace).build();
        project.setId(projectId);
        removedUser = User.builder().fullName("B").build();
        removedUser.setId(UUID.randomUUID());
        lenient().when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
    }

    private ProjectMember member(ProjectRole role) {
        ProjectMember m = ProjectMember.builder().project(project).user(removedUser)
                .role(role).status(ProjectMemberStatus.ACTIVE).build();
        m.setId(UUID.randomUUID());
        when(projectMemberRepository.findById(m.getId())).thenReturn(Optional.of(m));
        return m;
    }

    @Test
    void removeMember_ClosesUserProjectSessions() {
        ProjectMember m = member(ProjectRole.PROJECT_MEMBER);

        projectService.removeMember(projectId, actorId, m.getId());

        verify(webSocketSessionRegistry).closeUserProjectSessions(removedUser.getId(), projectId);
    }

    @Test
    void removeMember_LastManager_DoesNotCloseSessions() {
        ProjectMember m = member(ProjectRole.PROJECT_MANAGER);
        when(projectMemberRepository.countByProjectIdAndRoleAndStatus(projectId, ProjectRole.PROJECT_MANAGER, ProjectMemberStatus.ACTIVE))
                .thenReturn(1L);
        when(projectSecurityService.isWorkspaceOwner(project, actorId)).thenReturn(false);

        assertThrows(AppException.class, () -> projectService.removeMember(projectId, actorId, m.getId()));

        verify(webSocketSessionRegistry, never()).closeUserProjectSessions(any(), any());
    }

    // ===== #8: tạm khóa / lưu trữ =====

    private AppException forbidden() {
        return new AppException("Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: x", HttpStatus.FORBIDDEN);
    }

    @Test
    void createProject_WorkspaceSuspended_Forbidden() {
        when(workspaceRepository.findByIdAndDeletedAtIsNull(workspace.getId())).thenReturn(Optional.of(workspace));
        doThrow(forbidden()).when(projectSecurityService).requireWorkspaceNotSuspended(workspace);

        assertThrows(AppException.class, () -> projectService.createProject(workspace.getId(), actorId,
                new CreateProjectRequest("Dự án", null, LocalDate.now(), null)));

        verify(projectRepository, never()).save(any());
    }

    @Test
    void updateProject_NotWritable_Rejected() {
        doThrow(forbidden()).when(projectSecurityService).requireWritableForUpdate(project);

        assertThrows(AppException.class, () -> projectService.updateProject(projectId, actorId,
                new UpdateProjectRequest("Mới", null, LocalDate.now(), null, null)));

        verify(projectRepository, never()).save(any());
        assertEquals("P", project.getName());
    }

    @Test
    void updateProject_UsesForUpdateLock() {
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        projectService.updateProject(projectId, actorId, new UpdateProjectRequest("Mới", null, LocalDate.now(), null, null));

        verify(projectSecurityService).requireWritableForUpdate(project);
        verify(projectSecurityService, never()).requireWritable(any());
    }

    @Test
    void archiveProject_UsesForUpdateLock() {
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        projectService.archiveProject(projectId, actorId);

        verify(projectSecurityService).requireNotSuspendedForUpdate(project);
        verify(projectSecurityService, never()).requireNotSuspended(any());
    }

    @Test
    void addMember_NotWritable_Rejected() {
        doThrow(forbidden()).when(projectSecurityService).requireWritable(project);

        assertThrows(AppException.class, () -> projectService.addMember(projectId, actorId,
                new AddProjectMemberRequest(UUID.randomUUID(), null)));

        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void unarchiveProject_ArchivedProject_Allowed() {
        project.setStatus(ProjectStatus.ARCHIVED);
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        projectService.unarchiveProject(projectId, actorId);

        assertEquals(ProjectStatus.ACTIVE, project.getStatus());
        verify(projectSecurityService).requireNotSuspendedForUpdate(project);
        verify(projectSecurityService, never()).requireWritable(any());
    }

    @Test
    void unarchiveProject_Suspended_Forbidden() {
        project.setStatus(ProjectStatus.ARCHIVED);
        doThrow(forbidden()).when(projectSecurityService).requireNotSuspendedForUpdate(project);

        assertThrows(AppException.class, () -> projectService.unarchiveProject(projectId, actorId));

        assertEquals(ProjectStatus.ARCHIVED, project.getStatus());
        verify(projectRepository, never()).save(any());
    }

    @Test
    void deleteProject_Suspended_Forbidden() {
        doThrow(forbidden()).when(projectSecurityService).requireNotSuspendedForUpdate(project);

        assertThrows(AppException.class, () -> projectService.deleteProject(projectId, actorId));

        assertNull(project.getDeletedAt());
        verify(projectRepository, never()).save(any());
    }

    @Test
    void getProjectDetail_WorkspaceSuspended_ReturnsSuspendedWithWorkspaceReason() {
        workspace.setSuspendedAt(Instant.now());
        workspace.setSuspensionReason("Nợ phí");

        var detail = projectService.getProjectDetail(projectId, actorId);

        assertTrue(detail.suspended());
        assertEquals("Nợ phí", detail.suspensionReason());
    }

    @Test
    void getProjectDetail_ProjectSuspended_PrefersProjectReason() {
        workspace.setSuspendedAt(Instant.now());
        workspace.setSuspensionReason("Nợ phí");
        project.setSuspendedAt(Instant.now());
        project.setSuspensionReason("Spam");

        var detail = projectService.getProjectDetail(projectId, actorId);

        assertTrue(detail.suspended());
        assertEquals("Spam", detail.suspensionReason());
    }

    @Test
    void getProjectDetail_NotSuspended_NullReason() {
        var detail = projectService.getProjectDetail(projectId, actorId);

        assertFalse(detail.suspended());
        assertNull(detail.suspensionReason());
    }

    // ===== Phiên 4 (#50): xóa project thì đóng phiên WebSocket đang nghe =====

    @Test
    void deleteProject_ClosesProjectSessions() {
        projectService.deleteProject(projectId, actorId);

        assertNotNull(project.getDeletedAt());
        verify(webSocketSessionRegistry).closeProjectSessions(projectId);
    }

    @Test
    void deleteProject_Suspended_DoesNotCloseSessions() {
        doThrow(forbidden()).when(projectSecurityService).requireNotSuspendedForUpdate(project);

        assertThrows(AppException.class, () -> projectService.deleteProject(projectId, actorId));

        verify(webSocketSessionRegistry, never()).closeProjectSessions(any());
    }

    // ===== #15: danh sách project đếm theo lô =====

    record StatusCount(UUID getGroupId, String getStatus, long getCount)
            implements com.tntask.modules.task.dto.TaskStatusCountProjection {}
    record IdCount(UUID getId, long getCount) implements com.tntask.common.base.IdCountProjection {}

    private Project secondProject() {
        Project p2 = Project.builder().name("P2").workspace(workspace).build();
        p2.setId(UUID.randomUUID());
        return p2;
    }

    @Test
    void getWorkspaceProjects_StatsFromGroupedCounts() {
        Project p2 = secondProject();
        when(workspaceSecurityService.getRole(workspace.getId(), actorId)).thenReturn(com.tntask.modules.workspace.entity.WorkspaceRole.PROJECT_MEMBER);
        when(projectRepository.findAccessibleProjects(workspace.getId(), actorId, false)).thenReturn(java.util.List.of(project, p2));
        when(taskRepository.countByStatusGroupedByProjectIdIn(org.mockito.ArgumentMatchers.anyCollection())).thenReturn(java.util.List.of(
                new StatusCount(projectId, "TODO", 2), new StatusCount(projectId, "DONE", 2)));
        when(taskRepository.countOverdueGroupedByProjectIdIn(org.mockito.ArgumentMatchers.anyCollection(), any()))
                .thenReturn(java.util.List.of(new IdCount(projectId, 1)));
        when(sprintRepository.countByStatusGroupedByProjectIdIn(org.mockito.ArgumentMatchers.anyCollection(), eq(com.tntask.modules.sprint.entity.SprintStatus.ACTIVE)))
                .thenReturn(java.util.List.of(new IdCount(projectId, 1)));
        when(projectMemberRepository.countActiveGroupedByProjectIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(java.util.List.of(new IdCount(projectId, 3)));

        var res = projectService.getWorkspaceProjects(workspace.getId(), actorId, null);

        var r1 = res.get(0);
        assertEquals(4, r1.taskStats().total());
        assertEquals(2, r1.taskStats().done());
        assertEquals(50, r1.taskStats().completionPercent());
        assertEquals(1, r1.overdueTasksCount());
        assertEquals(1, r1.activeSprintsCount());
        assertEquals(3, r1.memberCount());
        var r2 = res.get(1);
        assertEquals(0, r2.taskStats().total());
        assertEquals(0, r2.taskStats().completionPercent());
        assertEquals(0, r2.memberCount());
        verify(taskRepository, times(1)).countByStatusGroupedByProjectIdIn(org.mockito.ArgumentMatchers.anyCollection());
        verify(taskRepository, never()).countByProjectIdAndStatusAndDeletedAtIsNull(any(), any());
        verify(sprintRepository, never()).countByProjectIdAndStatus(any(), any());
        verify(projectSecurityService, never()).getCurrentUserRole(any(), any());
    }

    @Test
    void getWorkspaceProjects_OwnerIsManagerEverywhere() {
        Project p2 = secondProject();
        when(workspaceSecurityService.getRole(workspace.getId(), actorId)).thenReturn(com.tntask.modules.workspace.entity.WorkspaceRole.OWNER);
        when(projectRepository.findAccessibleProjects(workspace.getId(), actorId, true)).thenReturn(java.util.List.of(project, p2));

        var res = projectService.getWorkspaceProjects(workspace.getId(), actorId, null);

        assertTrue(res.stream().allMatch(r -> r.currentUserRole() == ProjectRole.PROJECT_MANAGER));
        verify(projectMemberRepository, never()).findByUserIdAndProjectIdInAndStatus(any(), any(), any());
    }

    @Test
    void getWorkspaceProjects_MemberRolesFromBatch() {
        Project p2 = secondProject();
        when(workspaceSecurityService.getRole(workspace.getId(), actorId)).thenReturn(com.tntask.modules.workspace.entity.WorkspaceRole.PROJECT_MEMBER);
        when(projectRepository.findAccessibleProjects(workspace.getId(), actorId, false)).thenReturn(java.util.List.of(project, p2));
        ProjectMember pm = ProjectMember.builder().project(project).user(removedUser)
                .role(ProjectRole.PROJECT_MEMBER).status(ProjectMemberStatus.ACTIVE).build();
        when(projectMemberRepository.findByUserIdAndProjectIdInAndStatus(eq(actorId), org.mockito.ArgumentMatchers.anyCollection(), eq(ProjectMemberStatus.ACTIVE)))
                .thenReturn(java.util.List.of(pm));

        var res = projectService.getWorkspaceProjects(workspace.getId(), actorId, null);

        assertEquals(ProjectRole.PROJECT_MEMBER, res.get(0).currentUserRole());
        assertNull(res.get(1).currentUserRole());
    }

    @Test
    void getWorkspaceProjects_NoProjects_NoCountQueries() {
        when(workspaceSecurityService.getRole(workspace.getId(), actorId)).thenReturn(com.tntask.modules.workspace.entity.WorkspaceRole.PROJECT_MEMBER);
        when(projectRepository.findAccessibleProjects(workspace.getId(), actorId, false)).thenReturn(java.util.List.of());

        assertTrue(projectService.getWorkspaceProjects(workspace.getId(), actorId, null).isEmpty());
        verifyNoInteractions(taskRepository, sprintRepository);
    }

    // ===== #46 =====

    @Test
    void addMember_LockedUser_BadRequest() {
        User locked = User.builder().fullName("K").email("k@x").status(com.tntask.modules.auth.entity.UserStatus.LOCKED).build();
        locked.setId(UUID.randomUUID());
        when(workspaceMemberRepository.findByWorkspaceIdAndUserIdAndStatus(workspace.getId(), locked.getId(), com.tntask.modules.workspace.entity.MemberStatus.ACTIVE))
                .thenReturn(Optional.of(new com.tntask.modules.workspace.entity.WorkspaceMember()));
        when(userRepository.findById(locked.getId())).thenReturn(Optional.of(locked));

        AppException ex = assertThrows(AppException.class, () -> projectService.addMember(projectId, actorId,
                new AddProjectMemberRequest(locked.getId(), null)));

        assertEquals("Không thể thêm tài khoản đã bị khóa vào dự án", ex.getMessage());
        verify(projectMemberRepository, never()).save(any());
    }

    // ===== #44: nhật ký project =====

    private void verifyProjectLog(com.tntask.modules.activitylog.entity.ActivityAction action) {
        verify(activityLogService).log(eq(actorId), eq(projectId), eq(action), eq("PROJECT"), eq(projectId), any(), any());
    }

    @Test
    void createProject_Logs() {
        when(workspaceRepository.findByIdAndDeletedAtIsNull(workspace.getId())).thenReturn(Optional.of(workspace));
        User creator = User.builder().fullName("C").build();
        creator.setId(actorId);
        when(userRepository.findById(actorId)).thenReturn(Optional.of(creator));
        when(projectRepository.save(any())).thenAnswer(inv -> {
            Project p = inv.getArgument(0);
            p.setId(projectId);
            return p;
        });

        projectService.createProject(workspace.getId(), actorId,
                new com.tntask.modules.project.dto.CreateProjectRequest("Dự án mới", null, LocalDate.now(), null));

        verifyProjectLog(com.tntask.modules.activitylog.entity.ActivityAction.PROJECT_CREATED);
    }

    @Test
    void updateProject_Logs() {
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        projectService.updateProject(projectId, actorId, new UpdateProjectRequest("Tên mới", null, LocalDate.now(), null, null));
        verifyProjectLog(com.tntask.modules.activitylog.entity.ActivityAction.PROJECT_UPDATED);
    }

    @Test
    void updateProject_StatusArchived_LogsArchived() {
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        projectService.updateProject(projectId, actorId, new UpdateProjectRequest("P", null, LocalDate.now(), null, ProjectStatus.ARCHIVED));
        verifyProjectLog(com.tntask.modules.activitylog.entity.ActivityAction.PROJECT_ARCHIVED);
        verify(activityLogService, never()).log(any(), any(), eq(com.tntask.modules.activitylog.entity.ActivityAction.PROJECT_UPDATED), any(), any(), any(), any());
    }

    @Test
    void archiveProject_Logs() {
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        projectService.archiveProject(projectId, actorId);
        verifyProjectLog(com.tntask.modules.activitylog.entity.ActivityAction.PROJECT_ARCHIVED);
    }

    @Test
    void unarchiveProject_Logs() {
        project.setStatus(ProjectStatus.ARCHIVED);
        when(projectRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        projectService.unarchiveProject(projectId, actorId);
        verifyProjectLog(com.tntask.modules.activitylog.entity.ActivityAction.PROJECT_UNARCHIVED);
    }

    @Test
    void deleteProject_Logs() {
        projectService.deleteProject(projectId, actorId);
        verifyProjectLog(com.tntask.modules.activitylog.entity.ActivityAction.PROJECT_DELETED);
    }

    // ===== #45 =====

    @Test
    void updateMemberRole_NotifiesTarget() {
        ProjectMember m = member(ProjectRole.PROJECT_MEMBER);
        when(projectMemberRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        projectService.updateMemberRole(projectId, actorId, m.getId(),
                new com.tntask.modules.project.dto.UpdateProjectMemberRoleRequest(ProjectRole.PROJECT_MANAGER));

        verify(notificationService).createNotification(eq(removedUser.getId()), eq("PROJECT_ROLE_CHANGED"), any(), any(), eq("PROJECT"), eq(projectId));
    }
}
