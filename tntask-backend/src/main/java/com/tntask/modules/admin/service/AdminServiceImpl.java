package com.tntask.modules.admin.service;

import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.admin.dto.AdminProjectSummaryResponse;
import com.tntask.modules.admin.dto.AdminWorkspaceSummaryResponse;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.project.entity.Project;
import java.time.Instant;
import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.admin.dto.AdminProjectAuditDto;
import com.tntask.modules.admin.dto.AdminSystemOverviewResponse;
import com.tntask.modules.admin.dto.AdminUserDetailResponse;
import com.tntask.modules.admin.dto.AdminUserSummaryResponse;
import com.tntask.modules.admin.dto.AdminWorkspaceAuditDto;
import com.tntask.config.WebSocketSessionRegistry;
import com.tntask.modules.admin.dto.AdminAuditLogResponse;
import com.tntask.modules.admin.entity.AdminAuditAction;
import com.tntask.modules.admin.entity.AdminAuditLog;
import com.tntask.modules.admin.repository.AdminAuditLogRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.project.service.ProjectSecurityService;
import org.springframework.http.HttpStatus;
import java.util.Collection;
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
import java.util.HashMap;
import java.util.Map;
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
    private final com.tntask.modules.meeting.repository.MeetingParticipantRepository meetingParticipantRepository;
    private final WebSocketSessionRegistry webSocketSessionRegistry;
    private final AdminAuditLogRepository adminAuditLogRepository;
    private final NotificationService notificationService;
    private final ProjectSecurityService projectSecurityService;

    static final String LAST_ADMIN_MESSAGE = "Hệ thống phải còn ít nhất một Quản trị viên hệ thống đang hoạt động";

    @Override
    public AdminSystemOverviewResponse getSystemOverview() {
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByStatus(UserStatus.ACTIVE);
        long lockedUsers = userRepository.countByStatus(UserStatus.LOCKED);
        long systemAdmins = userRepository.countBySystemRole(SystemRole.SYSTEM_ADMIN);

        long totalWorkspaces = workspaceRepository.countByDeletedAtIsNull();
        // #47: chỉ tính project/task mà chính nó, project và workspace đều chưa xóa
        long totalProjects = projectRepository.countVisible();
        long activeProjects = projectRepository.countVisibleByStatus(ProjectStatus.ACTIVE);
        long archivedProjects = projectRepository.countVisibleByStatus(ProjectStatus.ARCHIVED);
        long totalTasks = taskRepository.countVisible();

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

        // #47: đếm theo lô cho cả trang, không truy vấn theo từng dòng
        List<UUID> userIds = usersPage.getContent().stream().map(User::getId).toList();
        Map<UUID, Long> wsCounts = userIds.isEmpty() ? Map.of() : toCountMap(workspaceMemberRepository.countActiveGroupedByUserIdIn(userIds));
        Map<UUID, Long> prjCounts = userIds.isEmpty() ? Map.of() : toCountMap(projectMemberRepository.countActiveGroupedByUserIdIn(userIds));

        return usersPage.map(u -> {
            long wsCount = wsCounts.getOrDefault(u.getId(), 0L);
            long prjCount = prjCounts.getOrDefault(u.getId(), 0L);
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

        UserStatus oldStatus = user.getStatus();
        if (newStatus == UserStatus.LOCKED && oldStatus != UserStatus.LOCKED) {
            // #46: không khóa admin ACTIVE cuối cùng
            requireAnotherActiveAdmin(user);
        }

        user.setStatus(newStatus);
        userRepository.save(user);
        if (newStatus == UserStatus.LOCKED) {
            // #46: phiên WebSocket đang mở không qua lại bộ lọc JWT, nên phải đóng chủ động (sau commit)
            webSocketSessionRegistry.closeUserSessions(targetUserId);
        }
        if (oldStatus != newStatus) {
            boolean locked = newStatus == UserStatus.LOCKED;
            audit(currentAdminId, locked ? AdminAuditAction.USER_LOCKED : AdminAuditAction.USER_UNLOCKED,
                    "USER", user.getId(), user.getEmail(), oldStatus + " → " + newStatus);
            if (!locked) {
                notify(List.of(user.getId()), "ACCOUNT_UNLOCKED", "Tài khoản đã được mở khóa",
                        "Quản trị viên hệ thống đã mở khóa tài khoản của bạn.", "USER", user.getId());
            }
        }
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

        SystemRole oldRole = user.getSystemRole();
        if (oldRole == SystemRole.SYSTEM_ADMIN && newRole != SystemRole.SYSTEM_ADMIN) {
            // #46: hai admin hạ quyền nhau cùng lúc không được làm hệ thống mất admin
            requireAnotherActiveAdmin(user);
        }

        user.setSystemRole(newRole);
        userRepository.save(user);
        if (oldRole != newRole) {
            audit(currentAdminId, AdminAuditAction.USER_ROLE_CHANGED, "USER", user.getId(), user.getEmail(),
                    oldRole + " → " + newRole);
            notify(List.of(user.getId()), "SYSTEM_ROLE_CHANGED", "Vai trò hệ thống đã thay đổi",
                    "Vai trò hệ thống của bạn đã được đổi thành " + newRole + ".", "USER", user.getId());
        }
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
        // #47: không để project còn sống mất Trưởng dự án cuối cùng
        if (!projectMemberRepository.findProjectIdsWhereUserIsSoleManager(targetUserId).isEmpty()) {
            throw new AppException("Không thể xóa tài khoản đang là Trưởng dự án duy nhất của Dự án. Vui lòng chỉ định Trưởng dự án khác trước.");
        }
        // #46: không xóa admin ACTIVE cuối cùng
        requireAnotherActiveAdmin(user);
        // Ghi audit trước khi xóa (giữ email làm ảnh chụp); lỗi FK rollback cả audit
        audit(currentAdminId, AdminAuditAction.USER_DELETED, "USER", user.getId(), user.getEmail(), user.getFullName());

        try {
            // #47: lời mời họp chưa từng vào phòng không phải lịch sử; dòng thành viên xóa hết,
            // kể cả của workspace/project đã xóa mềm (FK RESTRICT)
            meetingParticipantRepository.deleteNeverJoinedByUserId(targetUserId);
            projectMemberRepository.deleteAllByUserId(targetUserId);
            workspaceMemberRepository.deleteAllByUserId(targetUserId);

            userRepository.delete(user);
            userRepository.flush();
            // #46: phiên WebSocket đang mở của user đã xóa phải đóng (sau commit)
            webSocketSessionRegistry.closeUserSessions(targetUserId);
            log.info("System Admin {} permanently deleted user {}", currentAdminId, targetUserId);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Cannot delete user {} due to foreign key constraints: {}", targetUserId, ex.getMessage());
            throw new AppException("Không thể xóa vĩnh viễn tài khoản do có ràng buộc dữ liệu lịch sử (Task, Chat, Cuộc họp...). Bạn hãy sử dụng tính năng Khóa tài khoản " +
                    "(Lock) để vô hiệu hóa tài khoản an toàn.");
        }
    }

    @Override
    public Page<AdminWorkspaceSummaryResponse> getWorkspaces(String keyword, Boolean suspended, int page, int size) {
        String sanitizedKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));

        Page<Workspace> wsPage = workspaceRepository.searchWorkspacesForAdmin(sanitizedKeyword, suspended, pageable);

        // #47: owner và số đếm theo lô cho cả trang
        List<UUID> wsIds = wsPage.getContent().stream().map(Workspace::getId).toList();
        Map<UUID, User> owners = new HashMap<>();
        Map<UUID, Long> memberCounts = Map.of();
        Map<UUID, Long> projectCounts = Map.of();
        if (!wsIds.isEmpty()) {
            for (WorkspaceMember wm : workspaceMemberRepository.findByWorkspaceIdInAndRoleAndStatusWithUser(
                    wsIds, WorkspaceRole.OWNER, MemberStatus.ACTIVE)) {
                owners.putIfAbsent(wm.getWorkspace().getId(), wm.getUser());
            }
            memberCounts = toCountMap(workspaceMemberRepository.countActiveGroupedByWorkspaceIdIn(wsIds));
            projectCounts = toCountMap(projectRepository.countNotDeletedGroupedByWorkspaceIdIn(wsIds));
        }
        Map<UUID, Long> finalMemberCounts = memberCounts;
        Map<UUID, Long> finalProjectCounts = projectCounts;

        return wsPage.map(w -> {
            User owner = owners.get(w.getId());

            long membersCount = finalMemberCounts.getOrDefault(w.getId(), 0L);
            long projectsCount = finalProjectCounts.getOrDefault(w.getId(), 0L);

            return AdminWorkspaceSummaryResponse.builder()
                    .id(w.getId())
                    .name(w.getName())
                    .description(w.getDescription())
                    .avatarUrl(w.getAvatarUrl())
                    .createdAt(w.getCreatedAt())
                    .ownerId(owner != null ? owner.getId() : null)
                    .ownerName(owner != null ? owner.getFullName() : "Chưa có chủ sở hữu")
                    .ownerEmail(owner != null ? owner.getEmail() : "")
                    .membersCount(membersCount)
                    .projectsCount(projectsCount)
                    .suspended(w.isSuspended())
                    .suspendedAt(w.getSuspendedAt())
                    .suspensionReason(w.getSuspensionReason())
                    .build();
        });
    }

    @Override
    @Transactional
    public AdminWorkspaceSummaryResponse toggleWorkspaceSuspension(UUID currentAdminId, UUID workspaceId, boolean suspend, String reason) {
        Workspace workspace = workspaceRepository.findByIdAndDeletedAtIsNull(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Không gian làm việc"));

        if (suspend) {
            workspace.setSuspendedAt(Instant.now());
            workspace.setSuspensionReason(reason != null && !reason.trim().isEmpty() ? reason.trim() : "Quản trị viên hệ thống tạm đình chỉ");
            log.info("System Admin {} suspended workspace {} for reason: {}", currentAdminId, workspaceId, workspace.getSuspensionReason());
        } else {
            workspace.setSuspendedAt(null);
            workspace.setSuspensionReason(null);
            log.info("System Admin {} unsuspended workspace {}", currentAdminId, workspaceId);
        }

        workspaceRepository.save(workspace);
        audit(currentAdminId, suspend ? AdminAuditAction.WORKSPACE_SUSPENDED : AdminAuditAction.WORKSPACE_UNSUSPENDED,
                "WORKSPACE", workspace.getId(), workspace.getName(), suspend ? workspace.getSuspensionReason() : null);
        List<UUID> memberIds = workspaceMemberRepository.findByWorkspaceIdAndStatus(workspace.getId(), MemberStatus.ACTIVE).stream()
                .map(m -> m.getUser().getId())
                .toList();
        notify(memberIds,
                suspend ? "WORKSPACE_SUSPENDED" : "WORKSPACE_UNSUSPENDED",
                suspend ? "Không gian làm việc bị tạm đình chỉ" : "Không gian làm việc đã được mở lại",
                suspend
                        ? "Không gian làm việc \"" + workspace.getName() + "\" bị Quản trị viên hệ thống tạm đình chỉ: " + workspace.getSuspensionReason()
                        : "Không gian làm việc \"" + workspace.getName() + "\" đã được mở lại.",
                "WORKSPACE", workspace.getId());

        var ownerOpt = workspaceMemberRepository.findFirstByWorkspaceIdAndRoleAndStatus(
                workspace.getId(), WorkspaceRole.OWNER, MemberStatus.ACTIVE
        );
        User owner = ownerOpt.map(WorkspaceMember::getUser).orElse(null);
        long membersCount = workspaceMemberRepository.countByWorkspaceIdAndStatus(workspace.getId(), MemberStatus.ACTIVE);
        long projectsCount = projectRepository.countByWorkspaceIdAndDeletedAtIsNull(workspace.getId());

        return AdminWorkspaceSummaryResponse.builder()
                .id(workspace.getId())
                .name(workspace.getName())
                .description(workspace.getDescription())
                .avatarUrl(workspace.getAvatarUrl())
                .createdAt(workspace.getCreatedAt())
                .ownerId(owner != null ? owner.getId() : null)
                .ownerName(owner != null ? owner.getFullName() : "Chưa có chủ sở hữu")
                .ownerEmail(owner != null ? owner.getEmail() : "")
                .membersCount(membersCount)
                .projectsCount(projectsCount)
                .suspended(workspace.isSuspended())
                .suspendedAt(workspace.getSuspendedAt())
                .suspensionReason(workspace.getSuspensionReason())
                .build();
    }

    @Override
    public Page<AdminProjectSummaryResponse> getProjects(UUID workspaceId, String keyword, Boolean suspended, int page, int size) {
        String sanitizedKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));

        Page<Project> prjPage = projectRepository.searchProjectsForAdmin(workspaceId, sanitizedKeyword, suspended, pageable);

        // #47: số đếm theo lô cho cả trang
        List<UUID> prjIds = prjPage.getContent().stream().map(Project::getId).toList();
        Map<UUID, Long> memberCounts = prjIds.isEmpty() ? Map.of() : toCountMap(projectMemberRepository.countActiveGroupedByProjectIdIn(prjIds));
        Map<UUID, Long> taskCounts = prjIds.isEmpty() ? Map.of() : toCountMap(taskRepository.countNotDeletedGroupedByProjectIdIn(prjIds));

        return prjPage.map(p -> {
            long membersCount = memberCounts.getOrDefault(p.getId(), 0L);
            long tasksCount = taskCounts.getOrDefault(p.getId(), 0L);

            return AdminProjectSummaryResponse.builder()
                    .id(p.getId())
                    .name(p.getName())
                    .description(p.getDescription())
                    .workspaceId(p.getWorkspace().getId())
                    .workspaceName(p.getWorkspace().getName())
                    .status(p.getStatus())
                    .startDate(p.getStartDate())
                    .endDate(p.getEndDate())
                    .createdAt(p.getCreatedAt())
                    .membersCount(membersCount)
                    .tasksCount(tasksCount)
                    .suspended(p.isSuspended())
                    .suspendedAt(p.getSuspendedAt())
                    .suspensionReason(p.getSuspensionReason())
                    .build();
        });
    }

    @Override
    @Transactional
    public AdminProjectSummaryResponse toggleProjectSuspension(UUID currentAdminId, UUID projectId, boolean suspend, String reason) {
        // #47: project thuộc workspace đã xóa cũng coi như không tồn tại
        Project project = projectRepository.findAccessibleById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Dự án"));

        if (suspend) {
            project.setSuspendedAt(Instant.now());
            project.setSuspensionReason(reason != null && !reason.trim().isEmpty() ? reason.trim() : "Quản trị viên hệ thống tạm đình chỉ");
            log.info("System Admin {} suspended project {} for reason: {}", currentAdminId, projectId, project.getSuspensionReason());
        } else {
            project.setSuspendedAt(null);
            project.setSuspensionReason(null);
            log.info("System Admin {} unsuspended project {}", currentAdminId, projectId);
        }

        projectRepository.save(project);
        audit(currentAdminId, suspend ? AdminAuditAction.PROJECT_SUSPENDED : AdminAuditAction.PROJECT_UNSUSPENDED,
                "PROJECT", project.getId(), project.getName(), suspend ? project.getSuspensionReason() : null);
        notify(projectSecurityService.getUserIdsWithProjectAccess(project),
                suspend ? "PROJECT_SUSPENDED" : "PROJECT_UNSUSPENDED",
                suspend ? "Dự án bị tạm đình chỉ" : "Dự án đã được mở lại",
                suspend
                        ? "Dự án \"" + project.getName() + "\" bị Quản trị viên hệ thống tạm đình chỉ: " + project.getSuspensionReason()
                        : "Dự án \"" + project.getName() + "\" đã được mở lại.",
                "PROJECT", project.getId());

        long membersCount = projectMemberRepository.countByProjectIdAndStatus(project.getId(), ProjectMemberStatus.ACTIVE);
        long tasksCount = taskRepository.countByProjectIdAndDeletedAtIsNull(project.getId());

        return AdminProjectSummaryResponse.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .workspaceId(project.getWorkspace().getId())
                .workspaceName(project.getWorkspace().getName())
                .status(project.getStatus())
                .startDate(project.getStartDate())
                .endDate(project.getEndDate())
                .createdAt(project.getCreatedAt())
                .membersCount(membersCount)
                .tasksCount(tasksCount)
                .suspended(project.isSuspended())
                .suspendedAt(project.getSuspendedAt())
                .suspensionReason(project.getSuspensionReason())
                .build();
    }

    private static Map<UUID, Long> toCountMap(List<IdCountProjection> rows) {
        Map<UUID, Long> map = new HashMap<>();
        for (IdCountProjection r : rows) {
            map.put(r.getId(), r.getCount());
        }
        return map;
    }

    @Override
    public Page<AdminAuditLogResponse> getAuditLogs(AdminAuditAction action, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        Page<AdminAuditLog> logs = action == null
                ? adminAuditLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                : adminAuditLogRepository.findByActionOrderByCreatedAtDesc(action, pageable);
        return logs.map(l -> AdminAuditLogResponse.builder()
                .id(l.getId())
                .adminId(l.getAdminId())
                .adminEmail(l.getAdminEmail())
                .action(l.getAction())
                .targetType(l.getTargetType())
                .targetId(l.getTargetId())
                .targetName(l.getTargetName())
                .detail(l.getDetail())
                .createdAt(l.getCreatedAt())
                .build());
    }

    /**
     * #46: hạ quyền / khóa / xóa một SYSTEM_ADMIN chỉ được khi còn admin ACTIVE khác.
     * Khóa hàng mọi admin (thứ tự id) để hai admin thao tác lên nhau cùng lúc phải xếp hàng;
     * giao dịch sau đọc lại sau khi chờ khóa nên thấy kết quả của giao dịch trước.
     */
    private void requireAnotherActiveAdmin(User target) {
        if (target.getSystemRole() != SystemRole.SYSTEM_ADMIN) {
            return;
        }
        boolean anotherActive = userRepository.findBySystemRoleForUpdate(SystemRole.SYSTEM_ADMIN).stream()
                .anyMatch(a -> !a.getId().equals(target.getId()) && a.getStatus() == UserStatus.ACTIVE);
        if (!anotherActive) {
            throw new AppException(LAST_ADMIN_MESSAGE, HttpStatus.CONFLICT);
        }
    }

    /** #46: ghi audit đồng bộ trong giao dịch của thao tác. */
    private void audit(UUID adminId, AdminAuditAction action, String targetType, UUID targetId, String targetName, String detail) {
        String adminEmail = userRepository.findById(adminId).map(User::getEmail).orElse(String.valueOf(adminId));
        adminAuditLogRepository.save(AdminAuditLog.builder()
                .adminId(adminId)
                .adminEmail(adminEmail)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .targetName(targetName)
                .detail(detail)
                .build());
    }

    /** Thông báo best-effort cho người bị ảnh hưởng; lỗi không làm hỏng thao tác admin. */
    private void notify(Collection<UUID> userIds, String type, String title, String content, String resourceType, UUID resourceId) {
        for (UUID userId : userIds) {
            try {
                notificationService.createNotification(userId, type, title, content, resourceType, resourceId);
            } catch (Exception e) {
                log.warn("Không gửi được thông báo {} cho user {}: {}", type, userId, e.getMessage());
            }
        }
    }
}
