package com.tntask.modules.workspace.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import com.tntask.modules.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WorkspaceSecurityService {

    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final WorkspaceRepository workspaceRepository;

    /**
     * BR-ACL-02: Kiểm tra người dùng có phải là thành viên ACTIVE trong Workspace hay không.
     * BR-WS-04: Workspace đã bị xóa thì trả 404 cho mọi thao tác cấp workspace.
     */
    public WorkspaceMember requireActiveMember(UUID workspaceId, UUID userId) {
        if (!workspaceRepository.existsByIdAndDeletedAtIsNull(workspaceId)) {
            throw new AppException("Không gian làm việc không tồn tại hoặc đã bị xóa", HttpStatus.NOT_FOUND);
        }
        return workspaceMemberRepository.findByWorkspaceIdAndUserIdAndStatus(workspaceId, userId, MemberStatus.ACTIVE)
                .orElseThrow(() -> new AppException("Bạn không phải là thành viên của Không gian làm việc này", HttpStatus.FORBIDDEN));
    }

    /**
     * Kiểm tra quyền OWNER hoặc PROJECT_MANAGER.
     */
    public WorkspaceMember requireOwnerOrManager(UUID workspaceId, UUID userId) {
        WorkspaceMember member = requireActiveMember(workspaceId, userId);
        if (member.getRole() != WorkspaceRole.OWNER && member.getRole() != WorkspaceRole.PROJECT_MANAGER) {
            throw new AppException("Chỉ Trưởng dự án hoặc Chủ sở hữu mới có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN);
        }
        return member;
    }

    /**
     * BR-WS-01 / BR-WS-02 / BR-WS-04: Yêu cầu quyền OWNER duy nhất.
     */
    public WorkspaceMember requireOwner(UUID workspaceId, UUID userId) {
        WorkspaceMember member = requireActiveMember(workspaceId, userId);
        if (member.getRole() != WorkspaceRole.OWNER) {
            throw new AppException("Chỉ Chủ sở hữu (Owner) mới có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN);
        }
        return member;
    }

    /** #58: user id của mọi OWNER ACTIVE trong workspace (cùng điều kiện với getRole == OWNER). */
    public Set<UUID> getActiveOwnerIds(UUID workspaceId) {
        return workspaceMemberRepository.findActiveOwnerIdsByWorkspaceId(workspaceId);
    }

    public WorkspaceRole getRole(UUID workspaceId, UUID userId) {
        return workspaceMemberRepository.findByWorkspaceIdAndUserIdAndStatus(workspaceId, userId, MemberStatus.ACTIVE)
                .map(WorkspaceMember::getRole)
                .orElse(null);
    }
}
