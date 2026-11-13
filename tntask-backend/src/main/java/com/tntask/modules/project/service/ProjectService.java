package com.tntask.modules.project.service;

import com.tntask.modules.task.dto.TaskStatusCountProjection;
import com.tntask.common.base.IdCountProjection;
import com.tntask.config.WebSocketSessionRegistry;
import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.project.dto.AddProjectMemberRequest;
import com.tntask.modules.project.dto.CreateProjectRequest;
import com.tntask.modules.project.dto.ProjectDetailResponse;
import com.tntask.modules.project.dto.ProjectMemberResponse;
import com.tntask.modules.project.dto.ProjectSummaryResponse;
import com.tntask.modules.project.dto.ProjectTaskStatsResponse;
import com.tntask.modules.project.dto.UpdateProjectMemberRoleRequest;
import com.tntask.modules.project.dto.UpdateProjectRequest;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.repository.SubtaskRepository;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskRepository;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import com.tntask.modules.workspace.repository.WorkspaceRepository;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Service xử lý nghiệp vụ Quản lý Project (SRS Mục 3.3, FR-PRJ-01 -> FR-PRJ-10, BR-PRJ-01 -> BR-PRJ-05, FR-DASH-01).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final TaskAssigneeRepository taskAssigneeRepository;
    private final SubtaskRepository subtaskRepository;
    private final SprintRepository sprintRepository;
    private final WorkspaceSecurityService workspaceSecurityService;
    private final ProjectSecurityService projectSecurityService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    /**
     * FR-PRJ-01: Tạo Project mới trong phạm vi Workspace.
     * Người tạo tự động trở thành Project Manager của dự án này.
     */
    @Transactional
    public ProjectDetailResponse createProject(UUID workspaceId, UUID userId, CreateProjectRequest request) {
        workspaceSecurityService.requireOwnerOrManager(workspaceId, userId);

        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new AppException("Ngày kết thúc dự án không thể trước ngày bắt đầu", HttpStatus.BAD_REQUEST);
        }

        Workspace workspace = workspaceRepository.findByIdAndDeletedAtIsNull(workspaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Không gian làm việc"));
        // #8: workspace bị tạm đình chỉ thì không tạo dự án mới
        projectSecurityService.requireWorkspaceNotSuspended(workspace);

        User creator = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin người dùng"));

        Project project = Project.builder()
                .workspace(workspace)
                .name(request.name().trim())
                .description(request.description() != null ? request.description().trim() : null)
                .startDate(request.startDate())
                .endDate(request.endDate())
                .status(ProjectStatus.ACTIVE)
                .build();

        project = projectRepository.save(project);

        ProjectMember pm = ProjectMember.builder()
                .project(project)
                .user(creator)
                .role(ProjectRole.PROJECT_MANAGER)
                .status(ProjectMemberStatus.ACTIVE)
                .build();

        projectMemberRepository.save(pm);

        log.info("Đã tạo Project mới: id={}, name='{}', workspaceId={}, creatorId={}",
                project.getId(), project.getName(), workspaceId, userId);
        logProject(userId, project, ActivityAction.PROJECT_CREATED, "Tạo dự án: " + project.getName());

        return toDetailResponse(project, userId);
    }

    /**
     * FR-PRJ-02: Lấy danh sách Project mà người dùng có quyền xem trong Workspace.
     */
    @Transactional(readOnly = true)
    public List<ProjectSummaryResponse> getWorkspaceProjects(UUID workspaceId, UUID userId, ProjectStatus status) {
        workspaceSecurityService.requireActiveMember(workspaceId, userId);
        boolean isWorkspaceOwner = workspaceSecurityService.getRole(workspaceId, userId) == WorkspaceRole.OWNER;

        List<Project> projects;
        if (status != null) {
            projects = projectRepository.findAccessibleProjectsByStatus(workspaceId, userId, status, isWorkspaceOwner);
        } else {
            projects = projectRepository.findAccessibleProjects(workspaceId, userId, isWorkspaceOwner);
        }

        return toSummaryResponses(projects, userId, isWorkspaceOwner);
    }

    /**
     * FR-PRJ-03: Xem chi tiết Project.
     */
    @Transactional(readOnly = true)
    public ProjectDetailResponse getProjectDetail(UUID projectId, UUID userId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, userId);
        return toDetailResponse(project, userId);
    }

    /**
     * FR-PRJ-04: Cập nhật thông tin Project.
     */
    @Transactional
    public ProjectDetailResponse updateProject(UUID projectId, UUID userId, UpdateProjectRequest request) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectManager(project, userId);
        projectSecurityService.requireWritableForUpdate(project);

        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new AppException("Ngày kết thúc dự án không thể trước ngày bắt đầu", HttpStatus.BAD_REQUEST);
        }

        project.setName(request.name().trim());
        project.setDescription(request.description() != null ? request.description().trim() : null);
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());

        ProjectStatus oldStatus = project.getStatus();
        if (request.status() != null) {
            project.setStatus(request.status());
        }

        project = projectRepository.save(project);
        log.info("Cập nhật Project: id={}, name='{}', byUserId={}", project.getId(), project.getName(), userId);
        // #44: đổi trạng thái qua PUT ghi như lưu trữ / mở lại
        if (oldStatus != project.getStatus() && project.getStatus() == ProjectStatus.ARCHIVED) {
            logProject(userId, project, ActivityAction.PROJECT_ARCHIVED, "Lưu trữ dự án: " + project.getName());
        } else if (oldStatus != project.getStatus() && project.getStatus() == ProjectStatus.ACTIVE) {
            logProject(userId, project, ActivityAction.PROJECT_UNARCHIVED, "Mở lại dự án: " + project.getName());
        } else {
            logProject(userId, project, ActivityAction.PROJECT_UPDATED, "Cập nhật thông tin dự án: " + project.getName());
        }

        return toDetailResponse(project, userId);
    }

    /**
     * FR-PRJ-05: Lưu trữ Project (Archive).
     */
    @Transactional
    public ProjectDetailResponse archiveProject(UUID projectId, UUID userId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectManager(project, userId);
        projectSecurityService.requireNotSuspendedForUpdate(project);

        project.setStatus(ProjectStatus.ARCHIVED);
        project = projectRepository.save(project);
        log.info("Lưu trữ Project (Archive): id={}, byUserId={}", project.getId(), userId);
        logProject(userId, project, ActivityAction.PROJECT_ARCHIVED, "Lưu trữ dự án: " + project.getName());

        return toDetailResponse(project, userId);
    }

    /**
     * Mở lại Project đã lưu trữ (Unarchive/Restore).
     */
    @Transactional
    public ProjectDetailResponse unarchiveProject(UUID projectId, UUID userId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectManager(project, userId);
        projectSecurityService.requireNotSuspendedForUpdate(project);

        project.setStatus(ProjectStatus.ACTIVE);
        project = projectRepository.save(project);
        log.info("Mở lại Project (Unarchive): id={}, byUserId={}", project.getId(), userId);
        logProject(userId, project, ActivityAction.PROJECT_UNARCHIVED, "Mở lại dự án: " + project.getName());

        return toDetailResponse(project, userId);
    }

    /**
     * FR-PRJ-06: Xóa Project (Soft delete).
     */
    @Transactional
    public void deleteProject(UUID projectId, UUID userId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectManager(project, userId);
        projectSecurityService.requireNotSuspendedForUpdate(project);

        project.setDeletedAt(Instant.now());
        projectRepository.save(project);
        log.info("Đã xóa mềm Project: id={}, byUserId={}", projectId, userId);
        logProject(userId, project, ActivityAction.PROJECT_DELETED, "Xóa dự án: " + project.getName());
        // #50: phiên đang nghe topic của project bị đóng sau commit; SUBSCRIBE lại sẽ bị từ chối (404)
        webSocketSessionRegistry.closeProjectSessions(projectId);
    }

    /**
     * FR-PRJ-07 & BR-PRJ-02: Thêm thành viên vào Project từ thành viên hiện có của Workspace.
     */
    @Transactional
    public ProjectMemberResponse addMember(UUID projectId, UUID actorId, AddProjectMemberRequest request) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectManager(project, actorId);
        projectSecurityService.requireWritable(project);

        // BR-PRJ-02: Chỉ thành viên đã thuộc Workspace mới có thể được thêm vào Project
        UUID workspaceId = project.getWorkspace().getId();
        boolean isWorkspaceMember = workspaceMemberRepository.findByWorkspaceIdAndUserIdAndStatus(
                workspaceId, request.userId(), MemberStatus.ACTIVE
        ).isPresent();

        if (!isWorkspaceMember) {
            throw new AppException(
                    "Người dùng phải là thành viên đang hoạt động trong Không gian làm việc trước khi được thêm vào Dự án (BR-PRJ-02)",
                    HttpStatus.BAD_REQUEST
            );
        }

        User targetUser = userRepository.findById(request.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông tin người dùng"));
        // #46: tài khoản bị khóa không được thêm vào dự án
        if (targetUser.getStatus() == com.tntask.modules.auth.entity.UserStatus.LOCKED) {
            throw new AppException("Không thể thêm tài khoản đã bị khóa vào dự án", HttpStatus.BAD_REQUEST);
        }

        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, targetUser.getId())
                .orElse(null);

        if (member != null) {
            if (member.getStatus() == ProjectMemberStatus.ACTIVE) {
                throw new AppException("Người dùng đã là thành viên đang hoạt động trong Dự án này", HttpStatus.BAD_REQUEST);
            }
            // Thành viên từng bị loại -> khôi phục lại
            member.setStatus(ProjectMemberStatus.ACTIVE);
            member.setRole(request.role() != null ? request.role() : ProjectRole.PROJECT_MEMBER);
        } else {
            member = ProjectMember.builder()
                    .project(project)
                    .user(targetUser)
                    .role(request.role() != null ? request.role() : ProjectRole.PROJECT_MEMBER)
                    .status(ProjectMemberStatus.ACTIVE)
                    .build();
        }

        member = projectMemberRepository.save(member);
        log.info("Thêm thành viên vào Project: projectId={}, userId={}, role={}", projectId, targetUser.getId(), member.getRole());

        // Phát thông báo thời gian thực cho người được thêm vào Dự án (FR-NOTI-01)
        try {
            User actor = userRepository.findById(actorId).orElse(null);
            String actorName = actor != null ? actor.getFullName() : "Trưởng dự án";
            notificationService.createNotification(
                    targetUser.getId(),
                    "PROJECT_MEMBER_ADDED",
                    "Bạn đã được thêm vào dự án",
                    actorName + " đã thêm bạn vào dự án \"" + project.getName() + "\" với vai trò: " + member.getRole(),
                    "PROJECT",
                    project.getId()
            );
        } catch (Exception e) {
            log.warn("Lỗi khi gửi thông báo thêm thành viên dự án: {}", e.getMessage());
        }

        activityLogService.log(
                actorId,
                projectId,
                ActivityAction.MEMBER_ADDED,
                "MEMBER",
                targetUser.getId(),
                targetUser.getFullName(),
                "Thêm thành viên " + targetUser.getFullName() + " vào dự án"
        );
        return toMemberResponse(member);
    }

    /**
     * FR-PRJ-08 & BR-PRJ-01: Thay đổi vai trò thành viên trong Project.
     */
    @Transactional
    public ProjectMemberResponse updateMemberRole(UUID projectId, UUID actorId, UUID memberId, UpdateProjectMemberRoleRequest request) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectManager(project, actorId);
        projectSecurityService.requireWritable(project);

        ProjectMember member = projectMemberRepository.findById(memberId)
                .filter(m -> m.getProject().getId().equals(projectId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên trong Dự án"));

        if (member.getStatus() != ProjectMemberStatus.ACTIVE) {
            throw new AppException("Không thể thay đổi vai trò của thành viên không còn hoạt động", HttpStatus.BAD_REQUEST);
        }

        // Nếu hạ quyền Trưởng dự án thành Thành viên thông thường, kiểm tra xem còn PM nào khác không
        if (member.getRole() == ProjectRole.PROJECT_MANAGER && request.role() == ProjectRole.PROJECT_MEMBER) {
            long pmCount = projectMemberRepository.countByProjectIdAndRoleAndStatus(
                    projectId, ProjectRole.PROJECT_MANAGER, ProjectMemberStatus.ACTIVE
            );
            boolean isWorkspaceOwnerActing = projectSecurityService.isWorkspaceOwner(project, actorId);
            if (pmCount <= 1 && !isWorkspaceOwnerActing) {
                throw new AppException("Không thể hạ quyền vì đây là Trưởng dự án duy nhất", HttpStatus.BAD_REQUEST);
            }
        }

        ProjectRole oldRole = member.getRole();
        member.setRole(request.role());
        member = projectMemberRepository.save(member);
        log.info("Đổi vai trò thành viên Project: projectId={}, memberId={}, newRole={}", projectId, memberId, request.role());
        // #45: báo cho người bị đổi vai trò
        if (oldRole != request.role() && !member.getUser().getId().equals(actorId)) {
            try {
                notificationService.createNotification(member.getUser().getId(), "PROJECT_ROLE_CHANGED",
                        "Vai trò trong dự án đã thay đổi",
                        "Vai trò của bạn trong dự án \"" + project.getName() + "\" đã được đổi thành " + request.role(),
                        "PROJECT", projectId);
            } catch (Exception e) {
                log.warn("Không gửi được thông báo đổi vai trò dự án: {}", e.getMessage());
            }
        }

        activityLogService.log(
                actorId,
                projectId,
                ActivityAction.MEMBER_ROLE_CHANGED,
                "MEMBER",
                member.getUser().getId(),
                member.getUser().getFullName(),
                "Thay đổi vai trò của " + member.getUser().getFullName() + " thành " + request.role()
        );
        return toMemberResponse(member);
    }

    /**
     * FR-PRJ-09 & BR-PRJ-03: Loại bỏ thành viên khỏi Project.
     * Các Task đang gán cho họ trong Project sẽ được đánh dấu needs_reassignment = TRUE.
     */
    @Transactional
    public void removeMember(UUID projectId, UUID actorId, UUID memberId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectManager(project, actorId);
        projectSecurityService.requireNotSuspended(project);

        ProjectMember member = projectMemberRepository.findById(memberId)
                .filter(m -> m.getProject().getId().equals(projectId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên trong Dự án"));

        if (member.getStatus() == ProjectMemberStatus.REMOVED) {
            return;
        }

        // Không cho phép loại bỏ PM duy nhất trừ khi có Workspace Owner can thiệp
        if (member.getRole() == ProjectRole.PROJECT_MANAGER) {
            long pmCount = projectMemberRepository.countByProjectIdAndRoleAndStatus(
                    projectId, ProjectRole.PROJECT_MANAGER, ProjectMemberStatus.ACTIVE
            );
            boolean isWorkspaceOwnerActing = projectSecurityService.isWorkspaceOwner(project, actorId);
            if (pmCount <= 1 && !isWorkspaceOwnerActing) {
                throw new AppException("Không thể loại bỏ Trưởng dự án duy nhất của Dự án", HttpStatus.BAD_REQUEST);
            }
        }

        member.setStatus(ProjectMemberStatus.REMOVED);
        projectMemberRepository.save(member);

        // BR-PRJ-03: Đánh dấu các Task chưa hoàn thành của thành viên bị loại trong Project là needs_reassignment = TRUE,
        // đồng thời gỡ phân công thành viên bị loại khỏi các Task và Subtask chưa hoàn thành để chuyển về Unassigned
        UUID removedUserId = member.getUser().getId();
        int markedCount = taskRepository.markNeedsReassignmentByUserInProject(removedUserId, projectId);
        taskAssigneeRepository.deleteUncompletedByUserIdAndProjectId(removedUserId, projectId);
        subtaskRepository.unassignUncompletedByUserIdAndProjectId(removedUserId, projectId);
        // #50: đóng phiên WebSocket đang nghe topic của project (chạy sau commit)
        webSocketSessionRegistry.closeUserProjectSessions(removedUserId, projectId);
        if (markedCount > 0) {
            log.info("[BR-PRJ-03] Đã đánh dấu {} Task trong Project {} cần phân công lại và gỡ gán thành viên bị loại {}",
                    markedCount, projectId, removedUserId);
        }

        activityLogService.log(
                actorId,
                projectId,
                ActivityAction.MEMBER_REMOVED,
                "MEMBER",
                member.getUser().getId(),
                member.getUser().getFullName(),
                "Loại bỏ thành viên " + member.getUser().getFullName() + " khỏi dự án"
        );
    }

    /**
     * Xem danh sách thành viên đang hoạt động của Project.
     */
    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> getProjectMembers(UUID projectId, UUID userId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, userId);

        List<ProjectMember> members = projectMemberRepository.findByProjectIdAndStatusWithUser(
                projectId, ProjectMemberStatus.ACTIVE
        );

        return members.stream()
                .map(this::toMemberResponse)
                .toList();
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private Project getProjectOrThrow(UUID projectId) {
        return projectSecurityService.getAccessibleProject(projectId);
    }

    private ProjectTaskStatsResponse computeTaskStats(UUID projectId) {
        return computeTaskStats(List.of(projectId)).get(projectId);
    }

    /**
     * #15: thống kê task theo trạng thái và số quá hạn cho nhiều project bằng hai truy vấn GROUP BY.
     * Project không có task nào vẫn có mặt trong map với mọi số bằng 0.
     */
    private Map<UUID, ProjectTaskStatsResponse> computeTaskStats(Collection<UUID> projectIds) {
        Map<UUID, Map<String, Long>> counts = new HashMap<>();
        Map<UUID, Long> overdue = new HashMap<>();
        if (!projectIds.isEmpty()) {
            for (TaskStatusCountProjection c : taskRepository.countByStatusGroupedByProjectIdIn(projectIds)) {
                counts.computeIfAbsent(c.getGroupId(), k -> new HashMap<>()).put(c.getStatus(), c.getCount());
            }
            overdue = toCountMap(taskRepository.countOverdueGroupedByProjectIdIn(projectIds, LocalDate.now()));
        }
        Map<UUID, ProjectTaskStatsResponse> result = new HashMap<>();
        for (UUID id : projectIds) {
            Map<String, Long> m = counts.getOrDefault(id, Map.of());
            long total = m.values().stream().mapToLong(Long::longValue).sum();
            result.put(id, ProjectTaskStatsResponse.of(total,
                    m.getOrDefault("TODO", 0L), m.getOrDefault("IN_PROGRESS", 0L), m.getOrDefault("REVIEW", 0L),
                    m.getOrDefault("DONE", 0L), m.getOrDefault("BLOCKED", 0L), overdue.getOrDefault(id, 0L)));
        }
        return result;
    }

    private static Map<UUID, Long> toCountMap(List<IdCountProjection> rows) {
        Map<UUID, Long> map = new HashMap<>();
        for (IdCountProjection r : rows) {
            map.put(r.getId(), r.getCount());
        }
        return map;
    }

    /**
     * #15: danh sách project với số truy vấn cố định. Vai trò: owner workspace là PROJECT_MANAGER ở mọi project
     * (BR-ACL-04), còn lại lấy từ dòng project_member ACTIVE — cùng kết quả với getCurrentUserRole.
     */
    private List<ProjectSummaryResponse> toSummaryResponses(List<Project> projects, UUID userId, boolean isWorkspaceOwner) {
        if (projects.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = projects.stream().map(Project::getId).toList();
        Map<UUID, ProjectTaskStatsResponse> stats = computeTaskStats(ids);
        Map<UUID, Long> activeSprints = toCountMap(sprintRepository.countByStatusGroupedByProjectIdIn(ids, SprintStatus.ACTIVE));
        Map<UUID, Long> memberCounts = toCountMap(projectMemberRepository.countActiveGroupedByProjectIdIn(ids));
        Map<UUID, ProjectRole> roles = new HashMap<>();
        if (!isWorkspaceOwner) {
            for (ProjectMember pm : projectMemberRepository.findByUserIdAndProjectIdInAndStatus(userId, ids, ProjectMemberStatus.ACTIVE)) {
                roles.put(pm.getProject().getId(), pm.getRole());
            }
        }
        return projects.stream().map(p -> toSummaryResponse(
                p,
                memberCounts.getOrDefault(p.getId(), 0L),
                stats.get(p.getId()),
                activeSprints.getOrDefault(p.getId(), 0L),
                isWorkspaceOwner ? ProjectRole.PROJECT_MANAGER : roles.get(p.getId())
        )).toList();
    }

    private ProjectSummaryResponse toSummaryResponse(Project project, long memberCount, ProjectTaskStatsResponse stats,
                                                     long activeSprintsCount, ProjectRole role) {
        return new ProjectSummaryResponse(
                project.getId(),
                project.getWorkspace().getId(),
                project.getName(),
                project.getDescription(),
                project.getStartDate(),
                project.getEndDate(),
                project.getStatus(),
                memberCount,
                stats,
                activeSprintsCount,
                stats.overdue(),
                role,
                project.getCreatedAt()
        );
    }

    private ProjectDetailResponse toDetailResponse(Project project, UUID userId) {
        List<ProjectMemberResponse> memberResponses = projectMemberRepository
                .findByProjectIdAndStatusWithUser(project.getId(), ProjectMemberStatus.ACTIVE)
                .stream()
                .map(this::toMemberResponse)
                .toList();

        ProjectTaskStatsResponse stats = computeTaskStats(project.getId());
        long activeSprintsCount = sprintRepository.countByProjectIdAndStatus(project.getId(), SprintStatus.ACTIVE);
        long overdueTasksCount = stats.overdue();
        ProjectRole role = projectSecurityService.getCurrentUserRole(project, userId);
        boolean workspaceSuspended = project.getWorkspace() != null && project.getWorkspace().isSuspended();
        String suspensionReason = project.isSuspended() ? project.getSuspensionReason()
                : workspaceSuspended ? project.getWorkspace().getSuspensionReason() : null;

        return new ProjectDetailResponse(
                project.getId(),
                project.getWorkspace().getId(),
                project.getWorkspace().getName(),
                project.getName(),
                project.getDescription(),
                project.getStartDate(),
                project.getEndDate(),
                project.getStatus(),
                role,
                memberResponses,
                stats,
                activeSprintsCount,
                overdueTasksCount,
                project.getCreatedAt(),
                project.getUpdatedAt(),
                project.isSuspended() || workspaceSuspended,
                suspensionReason
        );
    }

    private ProjectMemberResponse toMemberResponse(ProjectMember member) {
        return new ProjectMemberResponse(
                member.getId(),
                member.getUser().getId(),
                member.getUser().getFullName(),
                member.getUser().getEmail(),
                member.getUser().getAvatarUrl(),
                member.getRole(),
                member.getStatus(),
                member.getCreatedAt()
        );
    }

    /** #44: nhật ký thao tác trên chính project (resourceType PROJECT, resourceId = projectId). */
    private void logProject(UUID actorId, Project project, ActivityAction action, String description) {
        activityLogService.log(actorId, project.getId(), action, "PROJECT", project.getId(), project.getName(), description);
    }
}
