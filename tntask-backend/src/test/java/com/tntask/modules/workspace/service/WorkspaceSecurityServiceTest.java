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
}
