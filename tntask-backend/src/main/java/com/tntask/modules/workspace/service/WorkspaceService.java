package com.tntask.modules.workspace.service;

import com.tntask.config.WebSocketSessionRegistry;
import com.tntask.common.exception.AppException;
import org.springframework.http.HttpStatus;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final UserRepository userRepository;
    private final WorkspaceSecurityService workspaceSecurityService;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    /**
     * FR-WS-01: Tạo Workspace mới (Người tạo tự động là OWNER).
     */
    @Transactional
    public WorkspaceDetailResponse createWorkspace(UUID userId, CreateWorkspaceRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin người dùng"));

        Workspace workspace = Workspace.builder()
                .name(request.name().trim())
                .description(request.description() != null ? request.description().trim() : null)
                .avatarUrl(request.avatarUrl())
                .build();

        workspace = workspaceRepository.save(workspace);

        WorkspaceMember ownerMember = WorkspaceMember.builder()
                .workspace(workspace)
                .user(user)
                .role(WorkspaceRole.OWNER)
                .status(MemberStatus.ACTIVE)
                .build();

        workspaceMemberRepository.save(ownerMember);

        return new WorkspaceDetailResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getDescription(),
                workspace.getAvatarUrl(),
                WorkspaceRole.OWNER,
                1,
                0,
                workspace.getCreatedAt(),
                workspace.getUpdatedAt()
        );
    }

    /**
     * FR-WS-02: Xem danh sách Workspace của tôi.
     */
    @Transactional(readOnly = true)
    public List<WorkspaceSummaryResponse> getUserWorkspaces(UUID userId) {
        List<Workspace> workspaces = workspaceRepository.findAllActiveByUserId(userId);

        return workspaces.stream().map(ws -> {
            WorkspaceRole role = workspaceSecurityService.getRole(ws.getId(), userId);
            long memberCount = workspaceMemberRepository.countByWorkspaceIdAndStatus(ws.getId(), MemberStatus.ACTIVE);
            long projectCount = workspaceRepository.countProjectsByWorkspaceId(ws.getId());

            return new WorkspaceSummaryResponse(
                    ws.getId(),
                    ws.getName(),
                    ws.getDescription(),
                    ws.getAvatarUrl(),
                    role,
                    memberCount,
                    projectCount,
                    ws.getCreatedAt()
            );
        }).toList();
    }

    /**
     * FR-WS-03: Xem chi tiết Workspace.
     */
    @Transactional(readOnly = true)
    public WorkspaceDetailResponse getWorkspaceDetail(UUID workspaceId, UUID userId) {
        WorkspaceMember member = workspaceSecurityService.requireActiveMember(workspaceId, userId);
        Workspace workspace = workspaceRepository.findByIdAndDeletedAtIsNull(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy không gian làm việc hoặc đã bị xóa"));

        long memberCount = workspaceMemberRepository.countByWorkspaceIdAndStatus(workspaceId, MemberStatus.ACTIVE);
        long projectCount = workspaceRepository.countProjectsByWorkspaceId(workspaceId);

        return new WorkspaceDetailResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getDescription(),
                workspace.getAvatarUrl(),
                member.getRole(),
                memberCount,
                projectCount,
                workspace.getCreatedAt(),
                workspace.getUpdatedAt()
        );
    }

    /**
     * FR-WS-04: Cập nhật thông tin Workspace (Chỉ OWNER hoặc PM).
     */
    @Transactional
    public WorkspaceDetailResponse updateWorkspace(UUID workspaceId, UUID userId, UpdateWorkspaceRequest request) {
        WorkspaceMember member = workspaceSecurityService.requireOwnerOrManager(workspaceId, userId);
        Workspace workspace = workspaceRepository.findByIdAndDeletedAtIsNull(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy không gian làm việc"));

        workspace.setName(request.name().trim());
        workspace.setDescription(request.description() != null ? request.description().trim() : null);
        // #51: null = giữ nguyên, chuỗi rỗng/khoảng trắng = xóa ảnh đại diện
        if (request.avatarUrl() != null) {
            String avatarUrl = request.avatarUrl().trim();
            workspace.setAvatarUrl(avatarUrl.isEmpty() ? null : avatarUrl);
        }

        workspace = workspaceRepository.save(workspace);

        long memberCount = workspaceMemberRepository.countByWorkspaceIdAndStatus(workspaceId, MemberStatus.ACTIVE);
        long projectCount = workspaceRepository.countProjectsByWorkspaceId(workspaceId);

        return new WorkspaceDetailResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getDescription(),
                workspace.getAvatarUrl(),
                member.getRole(),
                memberCount,
                projectCount,
                workspace.getCreatedAt(),
                workspace.getUpdatedAt()
        );
    }

    /**
     * FR-WS-05: Xóa Workspace (Soft-delete — Chỉ OWNER, BR-WS-04).
     */
    @Transactional
    public void deleteWorkspace(UUID workspaceId, UUID userId) {
        workspaceSecurityService.requireOwner(workspaceId, userId);
        Workspace workspace = workspaceRepository.findByIdAndDeletedAtIsNull(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy không gian làm việc"));

        // #8: workspace bị tạm đình chỉ là chỉ đọc; xóa nó sẽ xóa luôn các dự án mà deleteProject đang chặn
        if (workspace.isSuspended()) {
            throw new AppException(
                    "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: " +
                    (workspace.getSuspensionReason() != null ? workspace.getSuspensionReason() : "Vi phạm quy định"),
                    HttpStatus.FORBIDDEN
            );
        }

        workspace.setDeletedAt(Instant.now());
        workspaceRepository.save(workspace);
        // #50: phiên đang nghe topic của các project trong workspace bị đóng sau commit; SUBSCRIBE lại sẽ bị từ chối
        webSocketSessionRegistry.closeWorkspaceSessions(workspaceId);
    }
}
