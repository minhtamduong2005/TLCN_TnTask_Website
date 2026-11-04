package com.tntask.modules.sprint.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.dto.CompleteSprintRequest;
import com.tntask.modules.sprint.dto.CreateSprintRequest;
import com.tntask.modules.sprint.dto.QuickCreateTaskRequest;
import com.tntask.modules.sprint.dto.SprintDetailResponse;
import com.tntask.modules.sprint.dto.SprintProgressResponse;
import com.tntask.modules.sprint.dto.SprintSummaryResponse;
import com.tntask.modules.sprint.dto.SprintTaskResponse;
import com.tntask.modules.sprint.dto.SprintTaskStatsResponse;
import com.tntask.modules.sprint.dto.UpdateSprintRequest;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.dto.TaskAssigneeResponse;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.entity.TaskAssignee;
import com.tntask.modules.task.entity.TaskAssigneeId;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskRepository;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * SprintService — Hiện thực nghiệp vụ quản lý Sprint (SRS Mục 3.4, FR-SPR-01 -> FR-SPR-08).
 */
@Service
@RequiredArgsConstructor
public class SprintService {

    private final SprintRepository sprintRepository;
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final ProjectSecurityService projectSecurityService;
    private final TaskAssigneeRepository taskAssigneeRepository;
    private final UserRepository userRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ActivityLogService activityLogService;

    /**
     * FR-SPR-01: Tạo Sprint mới trong Project.
     */
    @Transactional
    public SprintDetailResponse createSprint(UUID projectId, UUID currentUserId, CreateSprintRequest request) {
        Project project = getValidProject(projectId);
        checkProjectActive(project);
        projectSecurityService.requireProjectManager(project, currentUserId);

        validateDates(request.getStartDate(), request.getEndDate());

        Sprint sprint = Sprint.builder()
                .project(project)
                .name(request.getName().trim())
                .goal(request.getGoal() != null ? request.getGoal().trim() : null)
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .status(SprintStatus.PLANNED)
                .build();

        Sprint saved = sprintRepository.save(sprint);
        activityLogService.log(
                currentUserId,
                projectId,
                ActivityAction.SPRINT_CREATED,
                "SPRINT",
                saved.getId(),
                saved.getName(),
                "Tạo Sprint: " + saved.getName()
        );
        return toDetailResponse(saved, List.of());
    }

    /**
     * FR-SPR-02: Xem danh sách Sprint của Project.
     */
    @Transactional(readOnly = true)
    public List<SprintSummaryResponse> getProjectSprints(UUID projectId, UUID currentUserId, SprintStatus statusFilter) {
        Project project = getValidProject(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        List<Sprint> sprints;
        if (statusFilter != null) {
            sprints = sprintRepository.findByProjectIdAndStatusOrderByStartDateAsc(projectId, statusFilter);
        } else {
            sprints = sprintRepository.findByProjectIdOrderByStartDateAscCreatedAtDesc(projectId);
        }

        return sprints.stream()
                .map(this::toSummaryResponse)
                .toList();
    }

    /**
     * FR-SPR-03: Xem chi tiết Sprint (bao gồm danh sách Task và thống kê).
     */
    @Transactional(readOnly = true)
    public SprintDetailResponse getSprintDetail(UUID sprintId, UUID currentUserId) {
        Sprint sprint = getValidSprint(sprintId);
        projectSecurityService.requireProjectMember(sprint.getProject(), currentUserId);

        List<Task> tasks = taskRepository.findBySprintIdAndDeletedAtIsNullOrderByCreatedAtDesc(sprintId);
        List<SprintTaskResponse> taskResponses = tasks.stream().map(this::toTaskResponse).toList();

        return toDetailResponse(sprint, taskResponses);
    }

    /**
     * FR-SPR-04: Cập nhật thông tin Sprint.
     */
    @Transactional
    public SprintSummaryResponse updateSprint(UUID sprintId, UUID currentUserId, UpdateSprintRequest request) {
        Sprint sprint = getValidSprint(sprintId);
        checkProjectActive(sprint.getProject());
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new AppException("Không thể chỉnh sửa Sprint đã hoàn thành", HttpStatus.BAD_REQUEST);
        }

        validateDates(request.getStartDate(), request.getEndDate());

        sprint.setName(request.getName().trim());
        sprint.setGoal(request.getGoal() != null ? request.getGoal().trim() : null);
        sprint.setStartDate(request.getStartDate());
        sprint.setEndDate(request.getEndDate());

        Sprint updated = sprintRepository.save(sprint);
        return toSummaryResponse(updated);
    }

    /**
     * FR-SPR-05: Bắt đầu Sprint (PLANNED -> ACTIVE).
     * Chỉ 1 Sprint được phép ACTIVE tại 1 thời điểm trong Project (SRS 3.4.2 & 3.4.5).
     */
    @Transactional
    public SprintSummaryResponse startSprint(UUID sprintId, UUID currentUserId) {
        Sprint sprint = getValidSprint(sprintId);
        checkProjectActive(sprint.getProject());
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        if (sprint.getStatus() != SprintStatus.PLANNED) {
            throw new AppException("Chỉ có thể bắt đầu Sprint đang ở trạng thái Chưa bắt đầu (PLANNED)", HttpStatus.BAD_REQUEST);
        }

        boolean hasActive = sprintRepository.existsByProjectIdAndStatus(sprint.getProject().getId(), SprintStatus.ACTIVE);
        if (hasActive) {
            throw new AppException("Dự án đã có một Sprint đang diễn ra. Vui lòng hoàn thành Sprint hiện tại trước khi bắt đầu Sprint mới.", HttpStatus.BAD_REQUEST);
        }

        sprint.setStatus(SprintStatus.ACTIVE);
        Sprint updated = sprintRepository.save(sprint);
        activityLogService.log(
                currentUserId,
                sprint.getProject().getId(),
                ActivityAction.SPRINT_STARTED,
                "SPRINT",
                updated.getId(),
                updated.getName(),
                "Bắt đầu Sprint: " + updated.getName()
        );
        return toSummaryResponse(updated);
    }

    /**
     * FR-SPR-06: Kết thúc Sprint (ACTIVE -> COMPLETED).
     * Xử lý các Task chưa hoàn thành: chuyển sang Sprint tiếp theo hoặc đưa về Backlog.
     */
    @Transactional
    public SprintSummaryResponse completeSprint(UUID sprintId, UUID currentUserId, CompleteSprintRequest request) {
        Sprint sprint = getValidSprint(sprintId);
        checkProjectActive(sprint.getProject());
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        if (sprint.getStatus() != SprintStatus.ACTIVE) {
            throw new AppException("Chỉ có thể kết thúc Sprint đang diễn ra (ACTIVE)", HttpStatus.BAD_REQUEST);
        }

        if (request != null && request.getMoveToSprintId() != null) {
            Sprint targetSprint = sprintRepository.findByIdAndProjectId(request.getMoveToSprintId(), sprint.getProject().getId())
                    .orElseThrow(() -> new AppException("Sprint đích không tồn tại hoặc không thuộc dự án này", HttpStatus.BAD_REQUEST));

            if (targetSprint.getStatus() != SprintStatus.PLANNED) {
                throw new AppException("Sprint đích phải ở trạng thái Chưa bắt đầu (PLANNED)", HttpStatus.BAD_REQUEST);
            }

            taskRepository.moveIncompleteTasksToSprint(sprintId, targetSprint.getId());
        } else {
            taskRepository.moveIncompleteTasksToBacklog(sprintId);
        }

        sprint.setStatus(SprintStatus.COMPLETED);
        Sprint completed = sprintRepository.save(sprint);
        activityLogService.log(
                currentUserId,
                sprint.getProject().getId(),
                ActivityAction.SPRINT_COMPLETED,
                "SPRINT",
                completed.getId(),
                completed.getName(),
                "Hoàn thành Sprint: " + completed.getName()
        );
        return toSummaryResponse(completed);
    }

    /**
     * FR-SPR-07: Xóa Sprint.
     * Toàn bộ Task trong Sprint bị xóa sẽ được đưa an toàn về Backlog (không xóa Task).
     */
    @Transactional
    public void deleteSprint(UUID sprintId, UUID currentUserId) {
        Sprint sprint = getValidSprint(sprintId);
        checkProjectActive(sprint.getProject());
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        if (sprint.getStatus() == SprintStatus.ACTIVE) {
            throw new AppException("Không thể xóa Sprint đang diễn ra. Vui lòng hoàn thành Sprint trước khi xóa.", HttpStatus.BAD_REQUEST);
        }

        // An toàn dữ liệu: đưa toàn bộ task thuộc sprint này về Backlog
        taskRepository.moveAllTasksToBacklog(sprintId);
        sprintRepository.delete(sprint);
        activityLogService.log(
                currentUserId,
                sprint.getProject().getId(),
                ActivityAction.SPRINT_DELETED,
                "SPRINT",
                sprint.getId(),
                sprint.getName(),
                "Xóa Sprint: " + sprint.getName()
        );
    }

    /**
     * FR-SPR-08: Theo dõi tiến độ Sprint thời gian thực.
     */
    @Transactional(readOnly = true)
    public SprintProgressResponse getSprintProgress(UUID sprintId, UUID currentUserId) {
        Sprint sprint = getValidSprint(sprintId);
        projectSecurityService.requireProjectMember(sprint.getProject(), currentUserId);

        SprintTaskStatsResponse stats = computeSprintTaskStats(sprintId);
        LocalDate today = LocalDate.now();
        long daysTotal = ChronoUnit.DAYS.between(sprint.getStartDate(), sprint.getEndDate());
        long daysRemaining = ChronoUnit.DAYS.between(today, sprint.getEndDate());
        boolean isOverdue = today.isAfter(sprint.getEndDate()) && sprint.getStatus() != SprintStatus.COMPLETED;

        return SprintProgressResponse.builder()
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .status(sprint.getStatus())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .daysTotal(Math.max(0, daysTotal))
                .daysRemaining(daysRemaining)
                .isOverdue(isOverdue)
                .stats(stats)
                .build();
    }

    /**
     * Lấy danh sách Task trong Backlog của Project.
     */
    @Transactional(readOnly = true)
    public List<SprintTaskResponse> getProjectBacklog(UUID projectId, UUID currentUserId) {
        Project project = getValidProject(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        List<Task> tasks = taskRepository.findByProjectIdAndSprintIdIsNullAndDeletedAtIsNullOrderByCreatedAtDesc(projectId);
        return tasks.stream().map(this::toTaskResponse).toList();
    }

    /**
     * Gán Task vào Sprint.
     */
    @Transactional
    public void assignTaskToSprint(UUID sprintId, UUID taskId, UUID currentUserId) {
        Sprint sprint = getValidSprint(sprintId);
        checkProjectActive(sprint.getProject());
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new AppException("Công việc không tồn tại", HttpStatus.NOT_FOUND));

        if (!task.getProjectId().equals(sprint.getProject().getId())) {
            throw new AppException("Công việc không thuộc dự án của Sprint này", HttpStatus.BAD_REQUEST);
        }

        taskRepository.assignTaskToSprint(taskId, sprintId);
    }

    /**
     * Đưa Task ra khỏi Sprint về Backlog.
     */
    @Transactional
    public void removeTaskFromSprint(UUID sprintId, UUID taskId, UUID currentUserId) {
        Sprint sprint = getValidSprint(sprintId);
        checkProjectActive(sprint.getProject());
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new AppException("Công việc không tồn tại", HttpStatus.NOT_FOUND));

        if (task.getSprintId() == null || !task.getSprintId().equals(sprintId)) {
            throw new AppException("Công việc không thuộc Sprint này", HttpStatus.BAD_REQUEST);
        }

        taskRepository.removeTaskFromSprint(taskId);
    }

    /**
     * Tạo nhanh Task vào Backlog hoặc vào Sprint.
     */
    @Transactional
    public SprintTaskResponse quickCreateTask(UUID projectId, UUID sprintId, UUID currentUserId, QuickCreateTaskRequest request) {
        Project project = getValidProject(projectId);
        checkProjectActive(project);
        projectSecurityService.requireProjectMember(project, currentUserId);

        if (sprintId != null) {
            getValidSprint(sprintId);
        }

        Task task = Task.builder()
                .projectId(projectId)
                .sprintId(sprintId)
                .title(request.getTitle().trim())
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .priority(request.getPriority() != null ? request.getPriority() : "MEDIUM")
                .status(request.getStatus() != null ? request.getStatus() : "TODO")
                .deadline(request.getDeadline())
                .label(request.getLabel())
                .needsReassignment(false)
                .build();

        Task saved = taskRepository.save(task);

        if (request.getAssigneeIds() != null && !request.getAssigneeIds().isEmpty()) {
            boolean isPM = projectSecurityService.getCurrentUserRole(project, currentUserId) == ProjectRole.PROJECT_MANAGER;
            for (UUID assigneeId : request.getAssigneeIds()) {
                try {
                    User assigneeUser = resolveActiveProjectUser(project, assigneeId);
                    UUID resolvedUserId = assigneeUser.getId();

                    if (!isPM && !resolvedUserId.equals(currentUserId)) {
                        throw new AppException("Chỉ Trưởng dự án mới có quyền phân công cho thành viên khác", HttpStatus.FORBIDDEN);
                    }

                    TaskAssignee assignee = TaskAssignee.builder()
                            .id(new TaskAssigneeId(saved.getId(), resolvedUserId))
                            .task(saved)
                            .user(assigneeUser)
                            .assignedAt(Instant.now())
                            .build();

                    taskAssigneeRepository.save(assignee);
                } catch (AppException e) {
                    if ("Người dùng không phải thành viên hoạt động trong dự án này".equals(e.getMessage())) {
                        continue;
                    }
                    throw e;
                }
            }
        }

        return toTaskResponse(saved);
    }

    // =========================================================================
    // HELPER & MAPPING METHODS
    // =========================================================================

    private User resolveActiveProjectUser(Project project, UUID assigneeId) {
        // 1. Kiểm tra trực tiếp theo userId của ProjectMember có status ACTIVE
        if (projectMemberRepository.existsByProjectIdAndUserIdAndStatus(project.getId(), assigneeId, ProjectMemberStatus.ACTIVE)) {
            return userRepository.findById(assigneeId)
                    .orElseThrow(() -> new AppException("Không tìm thấy người dùng", HttpStatus.NOT_FOUND));
        }

        // 2. Dự phòng: Nếu client gửi ID của bản ghi ProjectMember
        Optional<ProjectMember> pmOpt = projectMemberRepository.findById(assigneeId);
        if (pmOpt.isPresent() && pmOpt.get().getProject().getId().equals(project.getId())
                && pmOpt.get().getStatus() == ProjectMemberStatus.ACTIVE) {
            return pmOpt.get().getUser();
        }

        // 3. Kiểm tra nếu là Chủ sở hữu Workspace chứa dự án
        if (projectSecurityService.isWorkspaceOwner(project, assigneeId)) {
            return userRepository.findById(assigneeId)
                    .orElseThrow(() -> new AppException("Không tìm thấy người dùng", HttpStatus.NOT_FOUND));
        }

        throw new AppException("Người dùng không phải thành viên hoạt động trong dự án này", HttpStatus.BAD_REQUEST);
    }

    private Project getValidProject(UUID projectId) {
        return projectRepository.findByIdAndDeletedAtIsNull(projectId)
                .orElseThrow(() -> new AppException("Không tìm thấy Dự án yêu cầu", HttpStatus.NOT_FOUND));
    }

    private Sprint getValidSprint(UUID sprintId) {
        return sprintRepository.findById(sprintId)
                .orElseThrow(() -> new AppException("Không tìm thấy Sprint yêu cầu", HttpStatus.NOT_FOUND));
    }

    private void checkProjectActive(Project project) {
        if (project.isSuspended()) {
            throw new AppException(
                "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: " +
                (project.getSuspensionReason() != null ? project.getSuspensionReason() : "Vi phạm quy định"),
                HttpStatus.FORBIDDEN
            );
        }
        if (project.getWorkspace() != null && project.getWorkspace().isSuspended()) {
            throw new AppException(
                "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: " +
                (project.getWorkspace().getSuspensionReason() != null ? project.getWorkspace().getSuspensionReason() : "Vi phạm quy định"),
                HttpStatus.FORBIDDEN
            );
        }
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new AppException("Không thể thao tác trên Dự án đã lưu trữ (Archived)", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (!endDate.isAfter(startDate)) {
            throw new AppException("Ngày kết thúc phải sau ngày bắt đầu", HttpStatus.BAD_REQUEST);
        }
    }

    private SprintTaskStatsResponse computeSprintTaskStats(UUID sprintId) {
        long total = taskRepository.countBySprintIdAndDeletedAtIsNull(sprintId);
        long todo = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "TODO");
        long inProgress = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "IN_PROGRESS");
        long review = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "REVIEW");
        long done = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "DONE");
        long blocked = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "BLOCKED");

        return SprintTaskStatsResponse.of(total, todo, inProgress, review, done, blocked);
    }

    private SprintSummaryResponse toSummaryResponse(Sprint sprint) {
        SprintTaskStatsResponse stats = computeSprintTaskStats(sprint.getId());

        return SprintSummaryResponse.builder()
                .id(sprint.getId())
                .projectId(sprint.getProject().getId())
                .name(sprint.getName())
                .goal(sprint.getGoal())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .status(sprint.getStatus())
                .stats(stats)
                .createdAt(sprint.getCreatedAt())
                .updatedAt(sprint.getUpdatedAt())
                .build();
    }

    private SprintDetailResponse toDetailResponse(Sprint sprint, List<SprintTaskResponse> tasks) {
        SprintTaskStatsResponse stats = computeSprintTaskStats(sprint.getId());

        return SprintDetailResponse.builder()
                .id(sprint.getId())
                .projectId(sprint.getProject().getId())
                .name(sprint.getName())
                .goal(sprint.getGoal())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .status(sprint.getStatus())
                .stats(stats)
                .tasks(tasks)
                .createdAt(sprint.getCreatedAt())
                .updatedAt(sprint.getUpdatedAt())
                .build();
    }

    private SprintTaskResponse toTaskResponse(Task task) {
        List<TaskAssigneeResponse> assignees = taskAssigneeRepository.findByTaskIdWithUser(task.getId())
                .stream()
                .filter(ta -> "DONE".equals(task.getStatus()) || projectMemberRepository.existsByProjectIdAndUserIdAndStatus(task.getProjectId(), ta.getUser().getId(), ProjectMemberStatus.ACTIVE))
                .map(ta -> TaskAssigneeResponse.builder()
                        .userId(ta.getUser().getId())
                        .fullName(ta.getUser().getFullName())
                        .email(ta.getUser().getEmail())
                        .avatarUrl(ta.getUser().getAvatarUrl())
                        .assignedAt(ta.getAssignedAt())
                        .build())
                .toList();

        return SprintTaskResponse.builder()
                .id(task.getId())
                .projectId(task.getProjectId())
                .sprintId(task.getSprintId())
                .title(task.getTitle())
                .description(task.getDescription())
                .priority(task.getPriority())
                .status(task.getStatus())
                .deadline(task.getDeadline())
                .label(task.getLabel())
                .needsReassignment(task.isNeedsReassignment())
                .assignees(assignees)
                .createdAt(task.getCreatedAt())
                .build();
    }
}
