package com.tntask.modules.admin.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.admin.dto.AdminProjectAuditDto;
import com.tntask.modules.admin.dto.AdminSystemOverviewResponse;
import com.tntask.modules.admin.dto.AdminUserDetailResponse;
import com.tntask.modules.admin.dto.AdminUserSummaryResponse;
import com.tntask.modules.admin.dto.AdminWorkspaceAuditDto;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.task.repository.TaskRepository;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import com.tntask.modules.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminServiceImpl implements AdminService {

    private final UserRepository userRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final TaskRepository taskRepository;

    @Override
    public AdminSystemOverviewResponse getSystemOverview() {
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByStatus(UserStatus.ACTIVE);
        long lockedUsers = userRepository.countByStatus(UserStatus.LOCKED);
        long systemAdmins = userRepository.countBySystemRole(SystemRole.SYSTEM_ADMIN);

        long totalWorkspaces = workspaceRepository.countByDeletedAtIsNull();
        long totalProjects = projectRepository.countByDeletedAtIsNull();
        long activeProjects = projectRepository.countByStatusAndDeletedAtIsNull(ProjectStatus.ACTIVE);
        long archivedProjects = projectRepository.countByStatusAndDeletedAtIsNull(ProjectStatus.ARCHIVED);
        long totalTasks = taskRepository.count();

        return AdminSystemOverviewResponse.builder()
                .totalUsers(totalUsers)
                .activeUsers(activeUsers)
                .lockedUsers(lockedUsers)
                .systemAdmins(systemAdmins)
                .totalWorkspaces(totalWorkspaces)
                .totalProjects(totalProjects)
                .activeProjects(activeProjects)
                .archivedProjects(archivedProjects)
                .totalTasks(totalTasks)
                .build();
    }

    @Override
    public Page<AdminUserSummaryResponse> getUsers(
            String keyword,
            UserStatus status,
            SystemRole role,
            int page,
            int size
    ) {
        String sanitizedKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));

        Page<User> usersPage = userRepository.searchUsers(sanitizedKeyword, status, role, pageable);

        return usersPage.map(u -> {
            long wsCount = workspaceMemberRepository.countByUserIdAndStatus(u.getId(), MemberStatus.ACTIVE);
            long prjCount = projectMemberRepository.countByUserIdAndStatus(u.getId(), ProjectMemberStatus.ACTIVE);
            return AdminUserSummaryResponse.builder()
                    .id(u.getId())
                    .email(u.getEmail())
                    .fullName(u.getFullName())
                    .avatarUrl(u.getAvatarUrl())
                    .status(u.getStatus())
                    .systemRole(u.getSystemRole())
                    .createdAt(u.getCreatedAt())
                    .workspaceCount(wsCount)
                    .projectCount(prjCount)
                    .build();
        });
    }

    @Override
    public AdminUserDetailResponse getUserDetail(UUID targetUserId) {
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin tài khoản người dùng"));

        List<WorkspaceMember> wsMembers = workspaceMemberRepository.findAllByUserIdWithWorkspace(targetUserId);
        List<AdminWorkspaceAuditDto> wsAuditList = wsMembers.stream().map(wm ->
                AdminWorkspaceAuditDto.builder()
                        .workspaceId(wm.getWorkspace().getId())
                        .workspaceName(wm.getWorkspace().getName())
                        .workspaceAvatarUrl(wm.getWorkspace().getAvatarUrl())
                        .role(wm.getRole())
                        .status(wm.getStatus())
                        .joinedAt(wm.getCreatedAt())
                        .build()
        ).toList();

        List<ProjectMember> prjMembers = projectMemberRepository.findAllByUserIdWithProject(targetUserId);
        List<AdminProjectAuditDto> prjAuditList = prjMembers.stream().map(pm ->
                AdminProjectAuditDto.builder()
                        .projectId(pm.getProject().getId())
                        .projectName(pm.getProject().getName())
                        .workspaceId(pm.getProject().getWorkspace().getId())
                        .workspaceName(pm.getProject().getWorkspace().getName())
                        .role(pm.getRole())
                        .status(pm.getStatus())
                        .joinedAt(pm.getCreatedAt())
                        .build()
        ).toList();

        return AdminUserDetailResponse.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .avatarUrl(user.getAvatarUrl())
                .status(user.getStatus())
                .systemRole(user.getSystemRole())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .workspaces(wsAuditList)
                .projects(prjAuditList)
                .build();
    }

    @Override
    @Transactional
    public AdminUserDetailResponse updateUserStatus(UUID currentAdminId, UUID targetUserId, UserStatus newStatus) {
        if (currentAdminId.equals(targetUserId)) {
            throw new AppException("Bạn không thể tự khóa tài khoản của chính mình");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người dùng"));

        user.setStatus(newStatus);
        userRepository.save(user);
        log.info("System Admin {} updated user {} status to {}", currentAdminId, targetUserId, newStatus);

        return getUserDetail(targetUserId);
    }

    @Override
    @Transactional
    public AdminUserDetailResponse updateSystemRole(UUID currentAdminId, UUID targetUserId, SystemRole newRole) {
        if (currentAdminId.equals(targetUserId)) {
            throw new AppException("Bạn không thể tự thay đổi vai trò hệ thống của chính mình");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người dùng"));

        user.setSystemRole(newRole);
        userRepository.save(user);
        log.info("System Admin {} updated user {} system_role to {}", currentAdminId, targetUserId, newRole);

        return getUserDetail(targetUserId);
    }

    @Override
    @Transactional
    public void deleteUser(UUID currentAdminId, UUID targetUserId) {
        if (currentAdminId.equals(targetUserId)) {
            throw new AppException("Bạn không thể tự xóa tài khoản của chính mình");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người dùng"));

        List<UUID> soleOwnerWs = workspaceMemberRepository.findWorkspaceIdsWhereUserIsSoleOwner(targetUserId);
        if (!soleOwnerWs.isEmpty()) {
            throw new AppException("Không thể xóa tài khoản đang là chủ sở hữu (Owner) duy nhất của Workspace. Vui lòng chuyển giao quyền sở hữu trước.");
        }

        try {
            List<ProjectMember> prjMembers = projectMemberRepository.findAllByUserIdWithProject(targetUserId);
            if (!prjMembers.isEmpty()) {
                projectMemberRepository.deleteAll(prjMembers);
            }

            List<WorkspaceMember> wsMembers = workspaceMemberRepository.findAllByUserIdWithWorkspace(targetUserId);
            if (!wsMembers.isEmpty()) {
                workspaceMemberRepository.deleteAll(wsMembers);
            }

            userRepository.delete(user);
            userRepository.flush();
            log.info("System Admin {} permanently deleted user {}", currentAdminId, targetUserId);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Cannot delete user {} due to foreign key constraints: {}", targetUserId, ex.getMessage());
            throw new AppException("Không thể xóa vĩnh viễn tài khoản do có ràng buộc dữ liệu lịch sử (Task, Chat, Cuộc họp...). Bạn hãy sử dụng tính năng Khóa tài khoản (Lock) để vô hiệu hóa tài khoản an toàn.");
        }
    }
}
