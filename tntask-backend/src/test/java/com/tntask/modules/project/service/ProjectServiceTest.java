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
        doThrow(forbidden()).when(projectSecurityService).requireWritable(project);

        assertThrows(AppException.class, () -> projectService.updateProject(projectId, actorId,
                new UpdateProjectRequest("Mới", null, LocalDate.now(), null, null)));

        verify(projectRepository, never()).save(any());
        assertEquals("P", project.getName());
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
        verify(projectSecurityService).requireNotSuspended(project);
        verify(projectSecurityService, never()).requireWritable(any());
    }

    @Test
    void unarchiveProject_Suspended_Forbidden() {
        project.setStatus(ProjectStatus.ARCHIVED);
        doThrow(forbidden()).when(projectSecurityService).requireNotSuspended(project);

        assertThrows(AppException.class, () -> projectService.unarchiveProject(projectId, actorId));

        assertEquals(ProjectStatus.ARCHIVED, project.getStatus());
        verify(projectRepository, never()).save(any());
    }

    @Test
    void deleteProject_Suspended_Forbidden() {
        doThrow(forbidden()).when(projectSecurityService).requireNotSuspended(project);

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
        doThrow(forbidden()).when(projectSecurityService).requireNotSuspended(project);

        assertThrows(AppException.class, () -> projectService.deleteProject(projectId, actorId));

        verify(webSocketSessionRegistry, never()).closeProjectSessions(any());
    }
}
