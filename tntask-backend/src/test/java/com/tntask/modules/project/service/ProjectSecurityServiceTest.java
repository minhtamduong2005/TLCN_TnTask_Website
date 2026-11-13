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

    // ===== #8 / #62: requireWritable / requireNotSuspended đọc trạng thái có khóa hàng từ DB =====

    record WriteState(String getStatus, Boolean getProjectSuspended, String getProjectSuspensionReason,
                      Boolean getWorkspaceSuspended, String getWorkspaceSuspensionReason)
            implements com.tntask.modules.project.repository.ProjectWriteState {}

    /** Entity luôn ở trạng thái "ghi được" — kết quả chỉ có thể đến từ DB. */
    private Project staleProject() {
        Workspace ws = Workspace.builder().name("W").build();
        ws.setId(UUID.randomUUID());
        Project p = Project.builder().name("P").workspace(ws).status(ProjectStatus.ACTIVE).build();
        p.setId(UUID.randomUUID());
        return p;
    }

    private Project withDbState(String status, boolean prjSuspended, String prjReason, boolean wsSuspended, String wsReason) {
        Project p = staleProject();
        lenient().when(projectRepository.lockWriteState(p.getId()))
                .thenReturn(Optional.of(new WriteState(status, prjSuspended, prjReason, wsSuspended, wsReason)));
        lenient().when(projectRepository.lockWriteStateForUpdate(p.getId()))
                .thenReturn(Optional.of(new WriteState(status, prjSuspended, prjReason, wsSuspended, wsReason)));
        return p;
    }

    @Test
    void requireWritable_SuspendedProject_Forbidden() {
        Project p = withDbState("ACTIVE", true, "Spam", false, null);

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWritable(p));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertTrue(ex.getMessage().contains("Spam"));
    }

    @Test
    void requireWritable_DbSaysSuspended_EntityStale_Forbidden() {
        Project p = withDbState("ACTIVE", true, null, false, null);
        assertFalse(p.isSuspended());

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWritable(p));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void requireWritable_SuspendedWorkspace_Forbidden() {
        Project p = withDbState("ACTIVE", false, null, true, "Nợ phí");

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWritable(p));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertTrue(ex.getMessage().startsWith("Không gian làm việc"));
        assertTrue(ex.getMessage().contains("Nợ phí"));
    }

    @Test
    void requireWritable_Archived_BadRequest() {
        Project p = withDbState("ARCHIVED", false, null, false, null);

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWritable(p));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void requireWritable_Active_Passes() {
        Project p = withDbState("ACTIVE", false, null, false, null);
        assertDoesNotThrow(() -> projectSecurityService.requireWritable(p));
        verify(projectRepository).lockWriteState(p.getId());
    }

    @Test
    void requireWritable_LockStateEmpty_NotFound() {
        Project p = staleProject();
        when(projectRepository.lockWriteState(p.getId())).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireWritable(p));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void requireWritableForUpdate_UsesForUpdateQuery() {
        Project p = withDbState("ACTIVE", false, null, false, null);

        projectSecurityService.requireWritableForUpdate(p);

        verify(projectRepository).lockWriteStateForUpdate(p.getId());
        verify(projectRepository, never()).lockWriteState(any());
    }

    @Test
    void requireNotSuspendedForUpdate_ArchivedPasses_SuspendedFails() {
        Project archived = withDbState("ARCHIVED", false, null, false, null);
        assertDoesNotThrow(() -> projectSecurityService.requireNotSuspendedForUpdate(archived));
        Project suspended = withDbState("ACTIVE", true, null, false, null);
        assertThrows(AppException.class, () -> projectSecurityService.requireNotSuspendedForUpdate(suspended));
    }

    @Test
    void requireNotSuspended_Archived_Passes() {
        Project p = withDbState("ARCHIVED", false, null, false, null);
        assertDoesNotThrow(() -> projectSecurityService.requireNotSuspended(p));
    }

    @Test
    void requireNotSuspended_NullReason_UsesDefault() {
        Project p = withDbState("ACTIVE", true, null, false, null);

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.requireNotSuspended(p));
        assertTrue(ex.getMessage().endsWith("Vi phạm quy định"));
    }

    @Test
    void precheckWritable_ArchivedEntity_BadRequest() {
        Project p = staleProject();
        p.setStatus(ProjectStatus.ARCHIVED);

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.precheckWritable(p));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(projectRepository, never()).lockWriteState(any());
        verify(projectRepository, never()).lockWriteStateForUpdate(any());
    }

    @Test
    void lockingChecks_AreTransactionalMandatory() throws Exception {
        for (String name : java.util.List.of("requireWritable", "requireNotSuspended",
                "requireWritableForUpdate", "requireNotSuspendedForUpdate")) {
            var tx = ProjectSecurityService.class.getMethod(name, Project.class)
                    .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
            assertNotNull(tx, name);
            assertEquals(org.springframework.transaction.annotation.Propagation.MANDATORY, tx.propagation(), name);
        }
    }

    @Test
    void requireWorkspaceNotSuspended_DelegatesToWorkspaceSecurity() {
        Workspace ws = Workspace.builder().name("W").build();
        ws.setId(UUID.randomUUID());

        projectSecurityService.requireWorkspaceNotSuspended(ws);

        verify(workspaceSecurityService).requireNotSuspended(ws.getId());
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
