package com.tntask.modules.project.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectSecurityServiceTest {

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private WorkspaceSecurityService workspaceSecurityService;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private ProjectSecurityService projectSecurityService;

    @Test
    void getAccessibleProject_Found_ReturnsProject() {
        UUID id = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        when(projectRepository.findAccessibleById(id)).thenReturn(Optional.of(project));

        assertSame(project, projectSecurityService.getAccessibleProject(id));
    }

    @Test
    void getAccessibleProject_NotFound_Throws404() {
        UUID id = UUID.randomUUID();
        when(projectRepository.findAccessibleById(id)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.getAccessibleProject(id));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void getAccessibleProject_UsesFetchQuery() {
        UUID id = UUID.randomUUID();
        when(projectRepository.findAccessibleById(id)).thenReturn(Optional.of(Project.builder().build()));

        projectSecurityService.getAccessibleProject(id);

        verify(projectRepository).findAccessibleById(id);
        verify(projectRepository, never()).findByIdAndDeletedAtIsNull(any());
    }

    // ===== #8: requireWritable / requireNotSuspended =====

    private Project project(ProjectStatus status, Instant projectSuspendedAt, String projectReason,
                            Instant wsSuspendedAt, String wsReason) {
        Workspace ws = Workspace.builder().name("W").suspendedAt(wsSuspendedAt).suspensionReason(wsReason).build();
        return Project.builder().name("P").workspace(ws).status(status)
                .suspendedAt(projectSuspendedAt).suspensionReason(projectReason).build();
    }

    @Test
    void requireWritable_SuspendedProject_Forbidden() {
        Project p = project(ProjectStatus.ACTIVE, Instant.now(), "Spam", null, null);

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWritable(p));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertTrue(ex.getMessage().contains("Spam"));
    }

    @Test
    void requireWritable_SuspendedWorkspace_Forbidden() {
        Project p = project(ProjectStatus.ACTIVE, null, null, Instant.now(), "Nợ phí");

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWritable(p));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertTrue(ex.getMessage().startsWith("Không gian làm việc"));
        assertTrue(ex.getMessage().contains("Nợ phí"));
    }

    @Test
    void requireWritable_Archived_BadRequest() {
        Project p = project(ProjectStatus.ARCHIVED, null, null, null, null);

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWritable(p));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void requireWritable_Active_Passes() {
        assertDoesNotThrow(() -> projectSecurityService.requireWritable(project(ProjectStatus.ACTIVE, null, null, null, null)));
    }

    @Test
    void requireNotSuspended_Archived_Passes() {
        assertDoesNotThrow(() -> projectSecurityService.requireNotSuspended(project(ProjectStatus.ARCHIVED, null, null, null, null)));
    }

    @Test
    void requireNotSuspended_NullReason_UsesDefault() {
        Project p = project(ProjectStatus.ACTIVE, Instant.now(), null, null, null);

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireNotSuspended(p));
        assertTrue(ex.getMessage().endsWith("Vi phạm quy định"));
    }

    @Test
    void requireWorkspaceNotSuspended_Suspended_Forbidden() {
        Workspace ws = Workspace.builder().name("W").suspendedAt(Instant.now()).build();

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWorkspaceNotSuspended(ws));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    // ===== #58 =====

    @Test
    void getUserIdsWithProjectAccess_IncludesOwner() {
        com.tntask.modules.workspace.entity.Workspace ws = com.tntask.modules.workspace.entity.Workspace.builder().name("W").build();
        ws.setId(UUID.randomUUID());
        Project p = Project.builder().name("P").workspace(ws).build();
        p.setId(UUID.randomUUID());
        UUID u0 = UUID.randomUUID();
        UUID u1 = UUID.randomUUID();
        when(projectMemberRepository.findActiveUserIdsByProjectId(p.getId())).thenReturn(java.util.Set.of(u1));
        when(workspaceSecurityService.getActiveOwnerIds(ws.getId())).thenReturn(java.util.Set.of(u0));

        assertEquals(java.util.Set.of(u0, u1), projectSecurityService.getUserIdsWithProjectAccess(p));
    }

    // ===== #45 =====

    @Test
    void getManagerUserIds_PmsAndOwner() {
        com.tntask.modules.workspace.entity.Workspace ws = com.tntask.modules.workspace.entity.Workspace.builder().name("W").build();
        ws.setId(UUID.randomUUID());
        Project p = Project.builder().name("P").workspace(ws).build();
        p.setId(UUID.randomUUID());
        UUID owner = UUID.randomUUID();
        UUID pm = UUID.randomUUID();
        when(projectMemberRepository.findActiveUserIdsByProjectIdAndRole(p.getId(), com.tntask.modules.project.entity.ProjectRole.PROJECT_MANAGER))
                .thenReturn(java.util.Set.of(pm));
        when(workspaceSecurityService.getActiveOwnerIds(ws.getId())).thenReturn(java.util.Set.of(owner));

        assertEquals(java.util.Set.of(owner, pm), projectSecurityService.getManagerUserIds(p));
    }
}
