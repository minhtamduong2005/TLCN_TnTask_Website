package com.tntask.modules.workspace.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.workspace.dto.CreateWorkspaceRequest;
import com.tntask.modules.workspace.dto.UpdateWorkspaceRequest;
import com.tntask.modules.workspace.dto.WorkspaceDetailResponse;
import com.tntask.modules.workspace.dto.WorkspaceSummaryResponse;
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
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkspaceServiceTest {

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private WorkspaceSecurityService workspaceSecurityService;

    @Mock
    private com.tntask.config.WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private WorkspaceService workspaceService;

    private User sampleUser;
    private Workspace sampleWorkspace;
    private WorkspaceMember sampleOwnerMember;
    private UUID sampleUserId;
    private UUID sampleWorkspaceId;

    @BeforeEach
    void setUp() {
        sampleUserId = UUID.randomUUID();
        sampleWorkspaceId = UUID.randomUUID();

        sampleUser = User.builder()
                .email("user@tntask.com")
                .fullName("User Test")
                .passwordHash("hash")
                .build();
        sampleUser.setId(sampleUserId);

        sampleWorkspace = Workspace.builder()
                .name("Core Engineering")
                .description("Team workspace")
                .avatarUrl("https://avatar.url")
                .build();
        sampleWorkspace.setId(sampleWorkspaceId);

        sampleOwnerMember = WorkspaceMember.builder()
                .workspace(sampleWorkspace)
                .user(sampleUser)
                .role(WorkspaceRole.OWNER)
                .status(MemberStatus.ACTIVE)
                .build();
        sampleOwnerMember.setId(UUID.randomUUID());
    }

    @Test
    @DisplayName("FR-WS-01: Tạo Workspace thành công và người tạo tự động là OWNER")
    void createWorkspace_Success() {
        CreateWorkspaceRequest request = new CreateWorkspaceRequest("Core Engineering", "Team workspace", "https://avatar.url");

        when(userRepository.findById(sampleUserId)).thenReturn(Optional.of(sampleUser));
        when(workspaceRepository.save(any(Workspace.class))).thenReturn(sampleWorkspace);
        when(workspaceMemberRepository.save(any(WorkspaceMember.class))).thenReturn(sampleOwnerMember);

        WorkspaceDetailResponse response = workspaceService.createWorkspace(sampleUserId, request);

        assertNotNull(response);
        assertEquals("Core Engineering", response.name());
        assertEquals(WorkspaceRole.OWNER, response.myRole());
        assertEquals(1, response.memberCount());
        verify(workspaceRepository, times(1)).save(any(Workspace.class));
        verify(workspaceMemberRepository, times(1)).save(any(WorkspaceMember.class));
    }

    @Test
    @DisplayName("FR-WS-02: Lấy danh sách Workspace của tôi thành công")
    void getUserWorkspaces_Success() {
        when(workspaceRepository.findAllActiveByUserId(sampleUserId)).thenReturn(List.of(sampleWorkspace));
        when(workspaceSecurityService.getRole(sampleWorkspaceId, sampleUserId)).thenReturn(WorkspaceRole.OWNER);
        when(workspaceMemberRepository.countByWorkspaceIdAndStatus(sampleWorkspaceId, MemberStatus.ACTIVE)).thenReturn(3L);
        when(workspaceRepository.countProjectsByWorkspaceId(sampleWorkspaceId)).thenReturn(2L);

        List<WorkspaceSummaryResponse> workspaces = workspaceService.getUserWorkspaces(sampleUserId);

        assertNotNull(workspaces);
        assertEquals(1, workspaces.size());
        assertEquals("Core Engineering", workspaces.get(0).name());
        assertEquals(WorkspaceRole.OWNER, workspaces.get(0).myRole());
        assertEquals(3L, workspaces.get(0).memberCount());
        assertEquals(2L, workspaces.get(0).projectCount());
    }

    @Test
    @DisplayName("FR-WS-03: Xem chi tiết Workspace thành công khi là thành viên")
    void getWorkspaceDetail_Success() {
        when(workspaceSecurityService.requireActiveMember(sampleWorkspaceId, sampleUserId)).thenReturn(sampleOwnerMember);
        when(workspaceRepository.findByIdAndDeletedAtIsNull(sampleWorkspaceId)).thenReturn(Optional.of(sampleWorkspace));
        when(workspaceMemberRepository.countByWorkspaceIdAndStatus(sampleWorkspaceId, MemberStatus.ACTIVE)).thenReturn(5L);
        when(workspaceRepository.countProjectsByWorkspaceId(sampleWorkspaceId)).thenReturn(1L);

        WorkspaceDetailResponse response = workspaceService.getWorkspaceDetail(sampleWorkspaceId, sampleUserId);

        assertNotNull(response);
        assertEquals(sampleWorkspaceId, response.id());
        assertEquals("Core Engineering", response.name());
        assertEquals(5L, response.memberCount());
    }

    @Test
    @DisplayName("FR-WS-04: Cập nhật thông tin Workspace thành công khi có quyền OWNER/PM")
    void updateWorkspace_Success() {
        UpdateWorkspaceRequest request = new UpdateWorkspaceRequest("Renamed Workspace", "Updated desc", null);

        when(workspaceSecurityService.requireOwnerOrManager(sampleWorkspaceId, sampleUserId)).thenReturn(sampleOwnerMember);
        when(workspaceRepository.findByIdAndDeletedAtIsNull(sampleWorkspaceId)).thenReturn(Optional.of(sampleWorkspace));
        when(workspaceRepository.save(any(Workspace.class))).thenReturn(sampleWorkspace);
        when(workspaceMemberRepository.countByWorkspaceIdAndStatus(sampleWorkspaceId, MemberStatus.ACTIVE)).thenReturn(1L);
        when(workspaceRepository.countProjectsByWorkspaceId(sampleWorkspaceId)).thenReturn(0L);

        WorkspaceDetailResponse response = workspaceService.updateWorkspace(sampleWorkspaceId, sampleUserId, request);

        assertNotNull(response);
        assertEquals("Renamed Workspace", sampleWorkspace.getName());
        verify(workspaceRepository, times(1)).save(sampleWorkspace);
    }

    private void stubUpdateWorkspace() {
        when(workspaceSecurityService.requireOwnerOrManager(sampleWorkspaceId, sampleUserId)).thenReturn(sampleOwnerMember);
        when(workspaceRepository.findByIdAndDeletedAtIsNull(sampleWorkspaceId)).thenReturn(Optional.of(sampleWorkspace));
        when(workspaceRepository.save(any(Workspace.class))).thenReturn(sampleWorkspace);
    }

    @Test
    @DisplayName("#51: avatarUrl rỗng/khoảng trắng thì xóa ảnh đại diện")
    void updateWorkspace_BlankAvatar_ClearsAvatar() {
        sampleWorkspace.setAvatarUrl("https://cdn/avatar.png");
        stubUpdateWorkspace();

        workspaceService.updateWorkspace(sampleWorkspaceId, sampleUserId,
                new UpdateWorkspaceRequest("Renamed Workspace", "desc", "  "));

        assertNull(sampleWorkspace.getAvatarUrl());
    }

    @Test
    @DisplayName("#51: avatarUrl null thì giữ nguyên ảnh đại diện")
    void updateWorkspace_NullAvatar_KeepsAvatar() {
        sampleWorkspace.setAvatarUrl("https://cdn/avatar.png");
        stubUpdateWorkspace();

        workspaceService.updateWorkspace(sampleWorkspaceId, sampleUserId,
                new UpdateWorkspaceRequest("Renamed Workspace", "desc", null));

        assertEquals("https://cdn/avatar.png", sampleWorkspace.getAvatarUrl());
    }

    @Test
    @DisplayName("FR-WS-05: Xóa Workspace (Soft-delete) thành công khi là OWNER (BR-WS-04)")
    void deleteWorkspace_Success() {
        when(workspaceSecurityService.requireOwner(sampleWorkspaceId, sampleUserId)).thenReturn(sampleOwnerMember);
        when(workspaceRepository.findByIdAndDeletedAtIsNull(sampleWorkspaceId)).thenReturn(Optional.of(sampleWorkspace));

        workspaceService.deleteWorkspace(sampleWorkspaceId, sampleUserId);

        assertTrue(sampleWorkspace.isDeleted());
        assertNotNull(sampleWorkspace.getDeletedAt());
        verify(workspaceRepository, times(1)).save(sampleWorkspace);
    }

    @Test
    @DisplayName("FR-WS-05: Xóa Workspace thất bại nếu không phải OWNER (BR-WS-04)")
    void deleteWorkspace_ForbiddenIfNotOwner() {
        doThrow(new AppException("Chỉ Chủ sở hữu (Owner) mới có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN))
                .when(workspaceSecurityService).requireOwner(sampleWorkspaceId, sampleUserId);

        assertThrows(AppException.class, () -> workspaceService.deleteWorkspace(sampleWorkspaceId, sampleUserId));
        verify(workspaceRepository, never()).save(any(Workspace.class));
    }

    // ===== Phiên 4 (#50): xóa workspace thì đóng phiên WebSocket đang nghe =====

    @Test
    void deleteWorkspace_ClosesWorkspaceSessions() {
        when(workspaceSecurityService.requireOwner(sampleWorkspaceId, sampleUserId)).thenReturn(sampleOwnerMember);
        when(workspaceRepository.findByIdAndDeletedAtIsNull(sampleWorkspaceId)).thenReturn(Optional.of(sampleWorkspace));

        workspaceService.deleteWorkspace(sampleWorkspaceId, sampleUserId);

        verify(webSocketSessionRegistry).closeWorkspaceSessions(sampleWorkspaceId);
    }

    @Test
    void deleteWorkspace_NotOwner_DoesNotCloseSessions() {
        doThrow(new AppException("Chỉ Chủ sở hữu (Owner) mới có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN))
                .when(workspaceSecurityService).requireOwner(sampleWorkspaceId, sampleUserId);

        assertThrows(AppException.class, () -> workspaceService.deleteWorkspace(sampleWorkspaceId, sampleUserId));

        verify(webSocketSessionRegistry, never()).closeWorkspaceSessions(any());
    }

    // ===== Review Phiên 4 (#8): workspace bị tạm đình chỉ không xóa được =====

    @Test
    void deleteWorkspace_Suspended_Forbidden() {
        when(workspaceSecurityService.requireOwner(sampleWorkspaceId, sampleUserId)).thenReturn(sampleOwnerMember);
        lenient().when(workspaceRepository.findByIdAndDeletedAtIsNull(sampleWorkspaceId)).thenReturn(Optional.of(sampleWorkspace));
        doThrow(new AppException("Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: x", HttpStatus.FORBIDDEN)).when(workspaceSecurityService).requireNotSuspendedForUpdate(sampleWorkspaceId);

        AppException ex = assertThrows(AppException.class, () -> workspaceService.deleteWorkspace(sampleWorkspaceId, sampleUserId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertNull(sampleWorkspace.getDeletedAt());
        verify(workspaceRepository, never()).save(any(Workspace.class));
        verify(webSocketSessionRegistry, never()).closeWorkspaceSessions(any());
    }

    // ===== #60 =====

    @Test
    void updateWorkspace_Suspended_Forbidden() {
        when(workspaceSecurityService.requireOwnerOrManager(sampleWorkspaceId, sampleUserId)).thenReturn(sampleOwnerMember);
        lenient().when(workspaceRepository.findByIdAndDeletedAtIsNull(sampleWorkspaceId)).thenReturn(Optional.of(sampleWorkspace));
        doThrow(new AppException("Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: x", HttpStatus.FORBIDDEN)).when(workspaceSecurityService).requireNotSuspendedForUpdate(sampleWorkspaceId);

        AppException ex = assertThrows(AppException.class, () -> workspaceService.updateWorkspace(sampleWorkspaceId, sampleUserId,
                new com.tntask.modules.workspace.dto.UpdateWorkspaceRequest("Mới", null, null)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("Core Engineering", sampleWorkspace.getName());
        verify(workspaceRepository, never()).save(any(Workspace.class));
    }
}
