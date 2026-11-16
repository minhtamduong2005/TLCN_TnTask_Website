package com.tntask.modules.workspace.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import com.tntask.modules.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkspaceSecurityServiceTest {

    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;

    @Mock
    private WorkspaceRepository workspaceRepository;

    @InjectMocks
    private WorkspaceSecurityService workspaceSecurityService;

    private final UUID workspaceId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Test
    void requireActiveMember_DeletedWorkspace_NotFound() {
        when(workspaceRepository.existsByIdAndDeletedAtIsNull(workspaceId)).thenReturn(false);

        AppException ex = assertThrows(AppException.class,
                () -> workspaceSecurityService.requireActiveMember(workspaceId, userId));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(workspaceMemberRepository, never()).findByWorkspaceIdAndUserIdAndStatus(any(), any(), any());
    }

    @Test
    void requireActiveMember_ActiveMember_ReturnsMember() {
        WorkspaceMember member = new WorkspaceMember();
        member.setRole(WorkspaceRole.PROJECT_MEMBER);
        when(workspaceRepository.existsByIdAndDeletedAtIsNull(workspaceId)).thenReturn(true);
        when(workspaceMemberRepository.findByWorkspaceIdAndUserIdAndStatus(workspaceId, userId, MemberStatus.ACTIVE))
                .thenReturn(Optional.of(member));

        assertSame(member, workspaceSecurityService.requireActiveMember(workspaceId, userId));
    }

    @Test
    void requireOwner_DeletedWorkspace_NotFound() {
        when(workspaceRepository.existsByIdAndDeletedAtIsNull(workspaceId)).thenReturn(false);

        AppException ex = assertThrows(AppException.class,
                () -> workspaceSecurityService.requireOwner(workspaceId, userId));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    // ===== #60: workspace bị tạm khóa chặn ghi (đọc trạng thái có khóa hàng) =====

    record SuspState(Boolean getSuspended, String getSuspensionReason)
            implements com.tntask.modules.workspace.repository.WorkspaceSuspensionState {}

    @Test
    void requireNotSuspended_Suspended_Forbidden() {
        when(workspaceRepository.lockSuspensionState(workspaceId)).thenReturn(Optional.of(new SuspState(true, "Spam")));

        AppException ex = assertThrows(AppException.class, () -> workspaceSecurityService.requireNotSuspended(workspaceId));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: Spam", ex.getMessage());
    }

    @Test
    void requireNotSuspended_NoReason_DefaultReason() {
        when(workspaceRepository.lockSuspensionState(workspaceId)).thenReturn(Optional.of(new SuspState(true, null)));

        AppException ex = assertThrows(AppException.class, () -> workspaceSecurityService.requireNotSuspended(workspaceId));
        assertTrue(ex.getMessage().endsWith("Vi phạm quy định"));
    }

    @Test
    void requireNotSuspended_Missing_NotFound() {
        when(workspaceRepository.lockSuspensionState(workspaceId)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class, () -> workspaceSecurityService.requireNotSuspended(workspaceId));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void requireNotSuspended_Active_Passes() {
        when(workspaceRepository.lockSuspensionState(workspaceId)).thenReturn(Optional.of(new SuspState(false, null)));
        assertDoesNotThrow(() -> workspaceSecurityService.requireNotSuspended(workspaceId));
    }

    @Test
    void requireNotSuspendedForUpdate_UsesForUpdateQuery() {
        when(workspaceRepository.lockSuspensionStateForUpdate(workspaceId)).thenReturn(Optional.of(new SuspState(false, null)));

        workspaceSecurityService.requireNotSuspendedForUpdate(workspaceId);

        verify(workspaceRepository).lockSuspensionStateForUpdate(workspaceId);
        verify(workspaceRepository, never()).lockSuspensionState(any());
    }

    @Test
    void suspensionChecks_AreTransactionalMandatory() throws Exception {
        for (String name : java.util.List.of("requireNotSuspended", "requireNotSuspendedForUpdate")) {
            var tx = WorkspaceSecurityService.class.getMethod(name, UUID.class)
                    .getAnnotation(org.springframework.transaction.annotation.Transactional.class);
            assertNotNull(tx, name);
            assertEquals(org.springframework.transaction.annotation.Propagation.MANDATORY, tx.propagation(), name);
        }
    }
}
