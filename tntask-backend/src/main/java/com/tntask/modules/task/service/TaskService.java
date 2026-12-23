package com.tntask.modules.task.service;

import com.tntask.common.base.IdCountProjection;
import com.tntask.common.exception.AppException;
import com.tntask.common.tx.AfterCommit;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.dto.AssignTaskRequest;
import com.tntask.modules.task.dto.CreateSubtaskRequest;
import com.tntask.modules.task.dto.CreateTaskRequest;
import com.tntask.modules.task.dto.SubtaskCountProjection;
import com.tntask.modules.task.dto.SubtaskResponse;
import com.tntask.modules.task.dto.TaskAssigneeResponse;
import com.tntask.modules.task.dto.TaskDependencyResponse;
import com.tntask.modules.task.dto.TaskDetailResponse;
import com.tntask.modules.task.dto.TaskResponse;
import com.tntask.modules.task.dto.TaskWebSocketEvent;
import com.tntask.modules.task.dto.UpdateSubtaskRequest;
import com.tntask.modules.task.dto.UpdateTaskRequest;
import com.tntask.modules.task.dto.UpdateTaskStatusRequest;
import com.tntask.modules.task.entity.Subtask;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.entity.TaskAssignee;
import com.tntask.modules.task.entity.TaskAssigneeId;
import com.tntask.modules.task.entity.TaskDependency;
import com.tntask.modules.task.entity.TaskDependencyId;
import com.tntask.modules.task.repository.SubtaskRepository;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskDependencyRepository;
import com.tntask.modules.task.repository.TaskRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.Objects;
import java.util.LinkedHashMap;
import java.util.Collection;

/**
 * TaskService — hiện thực nghiệp vụ quản lý Task và Subtask (SRS Mục 3.5, FR-TASK-01 -> FR-TASK-11, FR-SUBTASK-01 -> FR-SUBTASK-05).
 * Đồng bộ thời gian thực qua WebSocket (SRS Mục 3.6, FR-KANBAN-03).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskService {

    /**
     * SRS 3.5.4: chuyển trạng thái hợp lệ. Blocked chỉ phát sinh từ To Do/In Progress và quay về In Progress;
     * Done phải qua Review; Done có thể mở lại về In Progress.
     */
    private static final Map<String, Set<String>> ALLOWED_STATUS_TRANSITIONS = Map.of(
            "TODO", Set.of("IN_PROGRESS", "BLOCKED"),
            "IN_PROGRESS", Set.of("TODO", "REVIEW", "BLOCKED"),
            "REVIEW", Set.of("IN_PROGRESS", "DONE"),
            "DONE", Set.of("IN_PROGRESS"),
            "BLOCKED", Set.of("IN_PROGRESS")
    );

    private final TaskRepository taskRepository;
    private final TaskAssigneeRepository taskAssigneeRepository;
    private final SubtaskRepository subtaskRepository;
    private final TaskDependencyRepository taskDependencyRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final SprintRepository sprintRepository;
    private final UserRepository userRepository;
    private final ProjectSecurityService projectSecurityService;
    private final EntityManager entityManager;
    private final SimpMessagingTemplate messagingTemplate;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    // =========================================================================
    // TASK CRUD & LIFECYCLE
    // =========================================================================

    /**
     * FR-TASK-01: Tạo Task mới trong Project.
     */
    @Transactional
    public TaskDetailResponse createTask(UUID projectId, UUID currentUserId, CreateTaskRequest request) {
        Project project = getValidProject(projectId);
        projectSecurityService.requireWritable(project);
        projectSecurityService.requireProjectMember(project, currentUserId);

        Sprint targetSprint = validateTargetSprint(projectId, request.getSprintId());
        UUID sprintId = targetSprint != null ? targetSprint.getId() : null;

        String priority = validatePriority(request.getPriority());

        Task task = Task.builder()
                .projectId(projectId)
                .sprintId(sprintId)
                .title(request.getTitle().trim())
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .priority(priority)
                .status("TODO")
                .deadline(request.getDeadline())
                .label(request.getLabel() != null ? request.getLabel().trim() : null)
                .needsReassignment(false)
                .build();

        Task savedTask = taskRepository.save(task);

        // Xử lý Assignees nếu có
        if (request.getAssigneeIds() != null && !request.getAssigneeIds().isEmpty()) {
            boolean isPM = isProjectManagerOrOwner(project, currentUserId);
            for (UUID assigneeId : request.getAssigneeIds()) {
                User assigneeUser = resolveActiveProjectUser(project, assigneeId);
                UUID resolvedUserId = assigneeUser.getId();

                // Thành viên thông thường chỉ được tự gán cho chính mình khi tạo; PM được gán cho bất kỳ ai
                if (!isPM && !resolvedUserId.equals(currentUserId)) {
                    throw new AppException("Chỉ Trưởng dự án mới có quyền phân công công việc cho thành viên khác", HttpStatus.FORBIDDEN);
                }

                TaskAssignee assignee = TaskAssignee.builder()
                        .id(new TaskAssigneeId(savedTask.getId(), resolvedUserId))
                        .task(savedTask)
                        .user(assigneeUser)
                        .assignedAt(Instant.now())
                        .build();

                                taskAssigneeRepository.save(assignee);

                if (!resolvedUserId.equals(currentUserId)) {
                    try {
                        User creator = userRepository.findById(currentUserId).orElse(null);
                        String creatorName = creator != null ? creator.getFullName() : "Trưởng dự án";
                        notificationService.createNotification(
                                resolvedUserId,
                                "TASK_ASSIGNED",
                                creatorName + " đã giao việc cho bạn",
                                "Công việc: \"" + savedTask.getTitle() + "\" trong dự án " + project.getName(),
                                "TASK",
                                savedTask.getId()
                        );
                    } catch (Exception e) {
                        log.warn("Không thể gửi thông báo gán task cho user {}: {}", resolvedUserId, e.getMessage());
                    }
                }
            }
        }

        activityLogService.log(
                currentUserId,
                projectId,
                ActivityAction.TASK_CREATED,
                "TASK",
                savedTask.getId(),
                savedTask.getTitle(),
                "Tạo công việc: " + savedTask.getTitle()
        );
        TaskDetailResponse detail = getTaskDetail(savedTask.getId(), currentUserId);

        // FR-KANBAN-03: Phát sự kiện thời gian thực khi tạo Task mới
        broadcastTaskEvent(TaskWebSocketEvent.builder()
                .eventType(TaskWebSocketEvent.EventType.TASK_CREATED)
                .projectId(projectId)
                .taskId(savedTask.getId())
                .sprintId(savedTask.getSprintId())
                .status(savedTask.getStatus())
                .task(toTaskResponse(savedTask))
                .updatedByUserId(currentUserId)
                .timestamp(Instant.now())
                .build());

        return detail;
    }

    /**
     * FR-TASK-02: Xem danh sách Task có bộ lọc & tìm kiếm.
     */
    @Transactional(readOnly = true)
    public List<TaskResponse> getProjectTasks(
            UUID projectId,
            UUID currentUserId,
            UUID sprintId,
            Boolean isBacklog,
            String status,
            String priority,
            UUID assigneeId,
            String search
    ) {
        Project project = getValidProject(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        boolean backlogFilter = Boolean.TRUE.equals(isBacklog);
        String keyword = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
        String statusFilter = (status != null && !status.trim().isEmpty()) ? status.trim().toUpperCase() : null;
        String priorityFilter = (priority != null && !priority.trim().isEmpty()) ? priority.trim().toUpperCase() : null;

        StringBuilder jpql = new StringBuilder("SELECT DISTINCT t FROM Task t ");
        UUID resolvedAssigneeId = assigneeId;
        if (assigneeId != null) {
            Optional<ProjectMember> pmOpt = projectMemberRepository.findById(assigneeId);
            if (pmOpt.isPresent() && pmOpt.get().getProject().getId().equals(projectId)) {
                resolvedAssigneeId = pmOpt.get().getUser().getId();
            }
            jpql.append("JOIN TaskAssignee ta ON ta.task.id = t.id ");
        }
        jpql.append("WHERE t.projectId = :projectId AND t.deletedAt IS NULL ");

        Map<String, Object> params = new HashMap<>();
        params.put("projectId", projectId);

        if (backlogFilter) {
            jpql.append("AND t.sprintId IS NULL ");
        } else if (sprintId != null) {
            jpql.append("AND t.sprintId = :sprintId ");
            params.put("sprintId", sprintId);
        }

        if (statusFilter != null) {
            jpql.append("AND t.status = :status ");
            params.put("status", statusFilter);
        }

        if (priorityFilter != null) {
            jpql.append("AND t.priority = :priority ");
            params.put("priority", priorityFilter);
        }

        if (resolvedAssigneeId != null) {
            jpql.append("AND ta.user.id = :assigneeId ");
            params.put("assigneeId", resolvedAssigneeId);
        }

        if (keyword != null) {
            jpql.append("AND LOWER(t.title) LIKE :keyword ");
            params.put("keyword", "%" + keyword.toLowerCase() + "%");
        }

        jpql.append("ORDER BY t.createdAt DESC");

        TypedQuery<Task> query = entityManager.createQuery(jpql.toString(), Task.class);
        params.forEach(query::setParameter);
        List<Task> tasks = query.getResultList();

        return toTaskResponses(tasks);
    }

    /**
     * FR-TASK-03: Xem chi tiết Task (gồm Assignees, Subtasks, Dependencies).
     */
    @Transactional(readOnly = true)
    public TaskDetailResponse getTaskDetail(UUID taskId, UUID currentUserId) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireProjectMember(project, currentUserId);

        return buildTaskDetailResponse(task, null);
    }

    /**
     * FR-TASK-04: Cập nhật thông tin Task.
     */
    @Transactional
    public TaskDetailResponse updateTask(UUID taskId, UUID currentUserId, UpdateTaskRequest request) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);
        // #17: dòng assignee còn sót (task DONE) không mở quyền cho người đã bị loại khỏi project
        projectSecurityService.requireProjectMember(project, currentUserId);

        boolean isPM = isProjectManagerOrOwner(project, currentUserId);
        boolean isAssignee = taskAssigneeRepository.existsByTaskIdAndUserId(taskId, currentUserId);

        // BR-TASK-01: Chỉ PM hoặc Assignee của Task mới được cập nhật
        if (!isPM && !isAssignee) {
            throw new AppException("Bạn không có quyền chỉnh sửa công việc này (chỉ Trưởng dự án hoặc người thực hiện)", HttpStatus.FORBIDDEN);
        }

        // BR-TASK-01: Member không được tự đổi Priority của chính mình
        if (request.getPriority() != null) {
            if (!isPM && !request.getPriority().equalsIgnoreCase(task.getPriority())) {
                throw new AppException("Chỉ Trưởng dự án mới có quyền thay đổi mức độ ưu tiên (Priority)", HttpStatus.FORBIDDEN);
            }
            task.setPriority(validatePriority(request.getPriority()));
        }

        if (request.getTitle() != null && !request.getTitle().trim().isEmpty()) {
            task.setTitle(request.getTitle().trim());
        }

        // #18: chỉ xử lý trường được gửi lên; null tường minh nghĩa là xóa
        if (request.getDescription().isPresent()) {
            task.setDescription(blankToNull(request.getDescription().get()));
        }

        if (request.getDeadline().isPresent()) {
            task.setDeadline(request.getDeadline().get());
        }

        if (request.getLabel().isPresent()) {
            task.setLabel(blankToNull(request.getLabel().get()));
        }

        // Đổi Sprint hoặc đưa về Backlog (null) — chỉ PM
        if (request.getSprintId().isPresent()) {
            UUID targetSprintId = request.getSprintId().get();
            if (!Objects.equals(targetSprintId, task.getSprintId()) && !isPM) {
                throw new AppException("Chỉ Trưởng dự án mới có quyền di chuyển công việc giữa các Sprint", HttpStatus.FORBIDDEN);
            }
            applySprintChange(task, targetSprintId);
        }

        Task saved = taskRepository.save(task);

        // FR-KANBAN-03: Phát sự kiện thời gian thực khi cập nhật Task
        broadcastTaskUpdated(saved, currentUserId);

        activityLogService.log(
                currentUserId,
                saved.getProjectId(),
                ActivityAction.TASK_UPDATED,
                "TASK",
                saved.getId(),
                saved.getTitle(),
                "Cập nhật công việc: " + saved.getTitle()
        );
        return buildTaskDetailResponse(saved, null);
    }

    /**
     * Chuyển Task vào Sprint khác hoặc về Backlog ({@code targetSprintId = null}). Chỉ PM.
     * Mọi đường đổi sprint của task (gán/gỡ ở SprintService) đi qua đây (#12).
     */
    @Transactional
    public TaskDetailResponse moveTaskToSprint(UUID taskId, UUID targetSprintId, UUID currentUserId) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);
        projectSecurityService.requireProjectManager(project, currentUserId);

        if (applySprintChange(task, targetSprintId)) {
            Task saved = taskRepository.save(task);
            String detail = targetSprintId == null
                    ? "Đưa công việc về Backlog"
                    : "Chuyển công việc vào Sprint: " + sprintRepository.findById(targetSprintId).map(Sprint::getName).orElse("");
            activityLogService.log(
                    currentUserId,
                    saved.getProjectId(),
                    ActivityAction.TASK_UPDATED,
                    "TASK",
                    saved.getId(),
                    saved.getTitle(),
                    detail
            );
            broadcastTaskUpdated(saved, currentUserId);
            return buildTaskDetailResponse(saved, null);
        }
        return buildTaskDetailResponse(task, null);
    }

    /** #65: nhãn tiếng Việt của trạng thái để đưa vào thông báo lỗi (thay vì mã enum thô). */
    private static String statusLabelVi(String status) {
        return switch (status == null ? "" : status) {
            case "TODO" -> "Cần làm";
            case "IN_PROGRESS" -> "Đang làm";
            case "REVIEW" -> "Chờ duyệt";
            case "DONE" -> "Hoàn thành";
            case "BLOCKED" -> "Bị chặn";
            default -> String.valueOf(status);
        };
    }

    /**
     * FR-TASK-08: Cập nhật trạng thái Task (hỗ trợ kéo-thả Kanban và cảnh báo mềm Dependency / Subtask).
     */
    @Transactional
    public TaskDetailResponse updateTaskStatus(UUID taskId, UUID currentUserId, UpdateTaskStatusRequest request) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);
        // #17: dòng assignee còn sót (task DONE) không mở quyền cho người đã bị loại khỏi project
        projectSecurityService.requireProjectMember(project, currentUserId);

        boolean isPM = isProjectManagerOrOwner(project, currentUserId);
        boolean isAssignee = taskAssigneeRepository.existsByTaskIdAndUserId(taskId, currentUserId);

        if (!isPM && !isAssignee) {
            throw new AppException("Bạn không có quyền thay đổi trạng thái công việc này", HttpStatus.FORBIDDEN);
        }

        String targetStatus = validateStatus(request.getStatus());
        // #24: máy trạng thái SRS 3.5.4; giữ nguyên trạng thái luôn được phép
        String currentStatus = task.getStatus();
        if (currentStatus != null && !currentStatus.equals(targetStatus)
                && !ALLOWED_STATUS_TRANSITIONS.getOrDefault(currentStatus, Set.of()).contains(targetStatus)) {
            throw new AppException("Không thể chuyển công việc từ trạng thái \"" + statusLabelVi(currentStatus) + "\" sang \"" + statusLabelVi(targetStatus) + "\"",
                    HttpStatus.BAD_REQUEST);
        }
        String warningMsg = null;
        String warningCode = null;
        Map<String, String> warningParams = null;

        // BR-TASK-04: Cảnh báo mềm nếu Task phụ thuộc (Dependency) chưa Done khi chuyển sang IN_PROGRESS
        if ("IN_PROGRESS".equals(targetStatus)) {
            List<TaskDependency> deps = taskDependencyRepository.findByTaskIdWithDependsOnTask(taskId);
            List<String> unfinishedDeps = deps.stream()
                    .map(TaskDependency::getDependsOnTask)
                    .filter(t -> !"DONE".equals(t.getStatus()) && t.getDeletedAt() == null)
                    .map(Task::getTitle)
                    .toList();

            if (!unfinishedDeps.isEmpty()) {
                warningMsg = "Lưu ý (BR-TASK-04): Công việc phụ thuộc [" + String.join(", ", unfinishedDeps) + "] chưa hoàn thành (chưa DONE).";
                warningCode = "DEPENDENCIES_NOT_DONE";
                warningParams = Map.of("deps", String.join(", ", unfinishedDeps));
            }
        }

        // BR-TASK-03: Gợi ý mềm khi chuyển sang DONE mà còn Subtask chưa xong
        if ("DONE".equals(targetStatus)) {
            long unfinishedSubtasks = subtaskRepository.countByTaskIdAndStatus(taskId, "TODO");
            if (unfinishedSubtasks > 0) {
                warningMsg = "Gợi ý (BR-TASK-03): Công việc này vẫn còn " + unfinishedSubtasks + " việc con (Subtask) chưa hoàn thành.";
                warningCode = "SUBTASKS_NOT_DONE";
                warningParams = Map.of("count", String.valueOf(unfinishedSubtasks));
            }
        }

        task.setStatus(targetStatus);
        Task saved = taskRepository.save(task);

        // Phát thông báo in-app cho các thành viên phụ trách task nếu không phải người cập nhật
        try {
            List<TaskAssignee> assignees = taskAssigneeRepository.findByTaskIdWithUser(taskId);
            User actor = userRepository.findById(currentUserId).orElse(null);
            String actorName = actor != null ? actor.getFullName() : "Một thành viên";
            for (TaskAssignee ta : assignees) {
                if (ta.getUser() != null && !ta.getUser().getId().equals(currentUserId)) {
                    notificationService.createNotification(
                            ta.getUser().getId(),
                            "TASK_STATUS_CHANGED",
                            actorName + " đã cập nhật trạng thái công việc",
                            "Công việc: \"" + task.getTitle() + "\" chuyển sang trạng thái: " + targetStatus,
                            "TASK",
                            task.getId()
                    );
                }
            }
        } catch (Exception e) {
            log.warn("Lỗi khi gửi thông báo cập nhật trạng thái task: {}", e.getMessage());
        }

        // FR-KANBAN-03: Phát sự kiện thời gian thực khi chuyển trạng thái Task trên Kanban
        broadcastTaskEvent(TaskWebSocketEvent.builder()
                .eventType(TaskWebSocketEvent.EventType.STATUS_UPDATED)
                .projectId(saved.getProjectId())
                .taskId(saved.getId())
                .sprintId(saved.getSprintId())
                .status(targetStatus)
                .task(toTaskResponse(saved))
                .updatedByUserId(currentUserId)
                .warningMessage(warningMsg)
                .warningCode(warningCode)
                .warningParams(warningParams)
                .timestamp(Instant.now())
                .build());

        activityLogService.log(
                currentUserId,
                saved.getProjectId(),
                ActivityAction.TASK_STATUS_CHANGED,
                "TASK",
                saved.getId(),
                saved.getTitle(),
                "Chuyển trạng thái sang: " + targetStatus
        );
        TaskDetailResponse detail = buildTaskDetailResponse(saved, warningMsg);
        detail.setWarningCode(warningCode);
        detail.setWarningParams(warningParams);
        return detail;
    }

    /**
     * FR-TASK-05: Gán / Thay đổi người thực hiện (Assignee).
     */
    @Transactional
    public TaskDetailResponse updateTaskAssignees(UUID taskId, UUID currentUserId, AssignTaskRequest request) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);

        // BR-TASK-02: Chỉ PM có quyền gán/thay đổi Assignee
        projectSecurityService.requireProjectManager(project, currentUserId);

        // #22: cập nhật theo chênh lệch — giữ dòng cũ (kể cả assignee lịch sử của task DONE), chỉ thêm/xóa phần khác
        Map<UUID, TaskAssignee> current = new HashMap<>();
        for (TaskAssignee ta : taskAssigneeRepository.findByTaskIdWithUser(taskId)) {
            current.put(ta.getUser().getId(), ta);
        }

        Set<UUID> kept = new java.util.HashSet<>();
        List<User> added = new ArrayList<>();
        if (request.getAssigneeIds() != null) {
            for (UUID assigneeId : request.getAssigneeIds()) {
                if (current.containsKey(assigneeId)) {
                    kept.add(assigneeId);
                    continue;
                }
                User user;
                try {
                    user = resolveActiveProjectUser(project, assigneeId);
                } catch (AppException e) {
                    // Người không còn hoạt động trong dự án: bỏ qua thay vì ngắt cả luồng phân công lại của PM
                    if ("Người dùng không phải thành viên hoạt động trong dự án này".equals(e.getMessage())) {
                        continue;
                    }
                    throw e;
                }
                UUID resolvedUserId = user.getId();
                if (current.containsKey(resolvedUserId)) {
                    kept.add(resolvedUserId);
                } else if (added.stream().noneMatch(u -> u.getId().equals(resolvedUserId))) {
                    added.add(user);
                }
            }
        }

        // Task DONE: người đã rời project là assignee lịch sử — UI không gửi lại họ, nên không xóa dòng của họ
        boolean isDone = "DONE".equals(task.getStatus());
        for (UUID existingUserId : current.keySet()) {
            if (isDone && !isAssigneeActiveInProject(task.getProjectId(), existingUserId)) {
                continue;
            }
            if (!kept.contains(existingUserId)) {
                taskAssigneeRepository.deleteByTaskIdAndUserId(taskId, existingUserId);
                // #44: FR-LOG-01 gỡ assignee
                User removed = current.get(existingUserId).getUser();
                activityLogService.log(
                        currentUserId,
                        task.getProjectId(),
                        ActivityAction.TASK_UNASSIGNED,
                        "TASK",
                        taskId,
                        task.getTitle(),
                        "Gỡ " + (removed != null ? removed.getFullName() : existingUserId) + " khỏi công việc: " + task.getTitle()
                );
            }
        }

        if (!added.isEmpty()) {
            User actor = userRepository.findById(currentUserId).orElse(null);
            String actorName = actor != null ? actor.getFullName() : "Trưởng dự án";
            for (User user : added) {
                taskAssigneeRepository.save(TaskAssignee.builder()
                        .id(new TaskAssigneeId(taskId, user.getId()))
                        .task(task)
                        .user(user)
                        .assignedAt(Instant.now())
                        .build());

                if (!user.getId().equals(currentUserId)) {
                    try {
                        notificationService.createNotification(
                                user.getId(),
                                "TASK_ASSIGNED",
                                actorName + " đã phân công công việc cho bạn",
                                "Công việc: \"" + task.getTitle() + "\" trong dự án " + project.getName(),
                                "TASK",
                                task.getId()
                        );
                    } catch (Exception e) {
                        log.warn("Không thể gửi thông báo phân công task cho user {}: {}", user.getId(), e.getMessage());
                    }
                }
            }
        }

        task.setNeedsReassignment(false);
        Task saved = taskRepository.save(task);

        // FR-KANBAN-03: Phát sự kiện thời gian thực khi cập nhật Assignee
        broadcastTaskEvent(TaskWebSocketEvent.builder()
                .eventType(TaskWebSocketEvent.EventType.ASSIGNEES_UPDATED)
                .projectId(saved.getProjectId())
                .taskId(saved.getId())
                .sprintId(saved.getSprintId())
                .status(saved.getStatus())
                .task(toTaskResponse(saved))
                .updatedByUserId(currentUserId)
                .timestamp(Instant.now())
                .build());

        activityLogService.log(
                currentUserId,
                saved.getProjectId(),
                ActivityAction.TASK_ASSIGNED,
                "TASK",
                saved.getId(),
                saved.getTitle(),
                "Cập nhật người thực hiện cho công việc: " + saved.getTitle()
        );
        return buildTaskDetailResponse(saved, null);
    }

    /**
     * FR-TASK-10: Xóa mềm Task.
     */
    @Transactional
    public void deleteTask(UUID taskId, UUID currentUserId) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);

        // Chỉ PM hoặc Workspace Owner được xóa Task
        projectSecurityService.requireProjectManager(project, currentUserId);

        task.setDeletedAt(Instant.now());
        taskRepository.save(task);

        // Xóa liên kết dependency liên quan để không cản trở các task khác
        taskDependencyRepository.deleteAllByTaskId(taskId);

        // FR-KANBAN-03: Phát sự kiện thời gian thực khi xóa Task
        activityLogService.log(
                currentUserId,
                task.getProjectId(),
                ActivityAction.TASK_DELETED,
                "TASK",
                task.getId(),
                task.getTitle(),
                "Xóa công việc: " + task.getTitle()
        );
        broadcastTaskEvent(TaskWebSocketEvent.builder()
                .eventType(TaskWebSocketEvent.EventType.TASK_DELETED)
                .projectId(task.getProjectId())
                .taskId(task.getId())
                .sprintId(task.getSprintId())
                .updatedByUserId(currentUserId)
                .timestamp(Instant.now())
                .build());
    }

    // =========================================================================
    // TASK DEPENDENCY (FR-TASK-09, BR-TASK-02, BR-TASK-04)
    // =========================================================================

    /**
     * FR-TASK-09: Thiết lập quan hệ phụ thuộc giữa 2 Task.
     * Task A phụ thuộc vào Task B (Task B cần xong trước).
     */
    @Transactional
    public void addDependency(UUID taskId, UUID dependsOnTaskId, UUID currentUserId) {
        if (taskId.equals(dependsOnTaskId)) {
            throw new AppException("Công việc không thể tự phụ thuộc vào chính nó", HttpStatus.BAD_REQUEST);
        }

        Task task = getValidTask(taskId);
        Task dependsOnTask = getValidTask(dependsOnTaskId);

        if (!task.getProjectId().equals(dependsOnTask.getProjectId())) {
            throw new AppException("Hai công việc phải thuộc cùng một Dự án", HttpStatus.BAD_REQUEST);
        }

        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);

        // BR-TASK-02: Chỉ PM có quyền thiết lập Dependency
        projectSecurityService.requireProjectManager(project, currentUserId);

        if (taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(taskId, dependsOnTaskId)) {
            throw new AppException("Quan hệ phụ thuộc này đã tồn tại", HttpStatus.BAD_REQUEST);
        }

        // #20: chống phụ thuộc vòng tròn ở mọi độ dài (A→B→C→A), không chỉ cặp ngược trực tiếp
        if (wouldCreateCycle(taskId, dependsOnTaskId)) {
            throw new AppException("Không thể thiết lập phụ thuộc vì sẽ tạo vòng lặp giữa các công việc", HttpStatus.BAD_REQUEST);
        }

        TaskDependency dependency = TaskDependency.builder()
                .id(new TaskDependencyId(taskId, dependsOnTaskId))
                .task(task)
                .dependsOnTask(dependsOnTask)
                .createdAt(Instant.now())
                .build();

        taskDependencyRepository.save(dependency);

        activityLogService.log(
                currentUserId,
                task.getProjectId(),
                ActivityAction.TASK_UPDATED,
                "TASK",
                task.getId(),
                task.getTitle(),
                "Thêm phụ thuộc vào: " + dependsOnTask.getTitle()
        );
        broadcastTaskUpdated(task, currentUserId);
    }

    /**
     * DFS lặp từ dependsOnTaskId theo cạnh "phụ thuộc vào": tới được taskId nghĩa là thêm cạnh sẽ tạo vòng.
     * Có tập visited nên kết thúc cả khi dữ liệu cũ đã có vòng ở chỗ khác.
     */
    private boolean wouldCreateCycle(UUID taskId, UUID dependsOnTaskId) {
        java.util.Deque<UUID> stack = new java.util.ArrayDeque<>();
        Set<UUID> visited = new java.util.HashSet<>();
        stack.push(dependsOnTaskId);
        while (!stack.isEmpty()) {
            UUID current = stack.pop();
            if (current.equals(taskId)) {
                return true;
            }
            if (!visited.add(current)) {
                continue;
            }
            for (UUID next : taskDependencyRepository.findDependsOnTaskIdsByTaskId(current)) {
                if (!visited.contains(next)) {
                    stack.push(next);
                }
            }
        }
        return false;
    }

    /**
     * Xóa quan hệ phụ thuộc.
     */
    @Transactional
    public void removeDependency(UUID taskId, UUID dependsOnTaskId, UUID currentUserId) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);

        projectSecurityService.requireProjectManager(project, currentUserId);

        if (!taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(taskId, dependsOnTaskId)) {
            throw new AppException("Không tìm thấy quan hệ phụ thuộc", HttpStatus.NOT_FOUND);
        }

        taskDependencyRepository.deleteByTaskIdAndDependsOnTaskId(taskId, dependsOnTaskId);

        String dependsOnTitle = taskRepository.findById(dependsOnTaskId).map(Task::getTitle).orElse("");
        activityLogService.log(
                currentUserId,
                task.getProjectId(),
                ActivityAction.TASK_UPDATED,
                "TASK",
                task.getId(),
                task.getTitle(),
                "Bỏ phụ thuộc vào: " + dependsOnTitle
        );
        broadcastTaskUpdated(task, currentUserId);
    }

    // =========================================================================
    // SUBTASK MANAGEMENT (FR-SUBTASK-01 -> FR-SUBTASK-05, BR-TASK-05)
    // =========================================================================

    /**
     * FR-SUBTASK-01: Tạo Subtask thuộc Task cha.
     */
    @Transactional
    public SubtaskResponse createSubtask(UUID taskId, UUID currentUserId, CreateSubtaskRequest request) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);
        // #17: dòng assignee còn sót (task DONE) không mở quyền cho người đã bị loại khỏi project
        projectSecurityService.requireProjectMember(project, currentUserId);

        boolean isPM = isProjectManagerOrOwner(project, currentUserId);
        boolean isAssignee = taskAssigneeRepository.existsByTaskIdAndUserId(taskId, currentUserId);

        if (!isPM && !isAssignee) {
            throw new AppException("Bạn không có quyền tạo công việc con cho Task này", HttpStatus.FORBIDDEN);
        }

        User assigneeUser = null;
        if (request.getAssigneeId() != null) {
            assigneeUser = resolveActiveProjectUser(project, request.getAssigneeId());
        }

        Subtask subtask = Subtask.builder()
                .task(task)
                .assignee(assigneeUser)
                .title(request.getTitle().trim())
                .deadline(request.getDeadline())
                .status("TODO")
                .build();

        Subtask saved = subtaskRepository.save(subtask);
        activityLogService.log(
                currentUserId,
                task.getProjectId(),
                ActivityAction.SUBTASK_CREATED,
                "TASK",
                task.getId(),
                task.getTitle(),
                "Thêm công việc con: " + saved.getTitle()
        );
        // #21: thẻ Kanban của người khác cập nhật tiến độ subtask
        broadcastTaskUpdated(task, currentUserId);
        return toSubtaskResponse(saved);
    }

    /**
     * FR-SUBTASK-02: Xem danh sách Subtask theo Task cha.
     */
    @Transactional(readOnly = true)
    public List<SubtaskResponse> getSubtasks(UUID taskId, UUID currentUserId) {
        Task task = getValidTask(taskId);
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireProjectMember(project, currentUserId);

        List<Subtask> subtasks = subtaskRepository.findByTaskIdWithAssignee(taskId);
        Set<UUID> activeUserIds = projectMemberRepository.findActiveUserIdsByProjectId(task.getProjectId());
        return subtasks.stream().map(st -> toSubtaskResponse(st, activeUserIds)).toList();
    }

    /**
     * FR-SUBTASK-03: Cập nhật Subtask.
     */
    @Transactional
    public SubtaskResponse updateSubtask(UUID subtaskId, UUID currentUserId, UpdateSubtaskRequest request) {
        Subtask subtask = getValidSubtask(subtaskId);

        Task task = subtask.getTask();
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);
        // #17: dòng assignee còn sót (task DONE) không mở quyền cho người đã bị loại khỏi project
        projectSecurityService.requireProjectMember(project, currentUserId);

        boolean isPM = isProjectManagerOrOwner(project, currentUserId);
        boolean isTaskAssignee = taskAssigneeRepository.existsByTaskIdAndUserId(task.getId(), currentUserId);
        boolean isSubtaskAssignee = subtask.getAssignee() != null && subtask.getAssignee().getId().equals(currentUserId);

        if (!isPM && !isTaskAssignee && !isSubtaskAssignee) {
            throw new AppException("Bạn không có quyền cập nhật công việc con này", HttpStatus.FORBIDDEN);
        }

        if (request.getTitle() != null && !request.getTitle().trim().isEmpty()) {
            subtask.setTitle(request.getTitle().trim());
        }

        if (request.getDeadline() != null) {
            subtask.setDeadline(request.getDeadline());
        }

        if (request.getStatus() != null) {
            String s = request.getStatus().trim().toUpperCase();
            if (!"TODO".equals(s) && !"DONE".equals(s)) {
                throw new AppException("Trạng thái công việc con chỉ có thể là TODO hoặc DONE", HttpStatus.BAD_REQUEST);
            }
            subtask.setStatus(s);
        }

        if (request.getAssigneeId() != null) {
            verifyProjectMembership(project.getId(), request.getAssigneeId());
            User user = userRepository.findById(request.getAssigneeId())
                    .orElseThrow(() -> new AppException("Không tìm thấy người dùng", HttpStatus.NOT_FOUND));
            subtask.setAssignee(user);
        }

        Subtask saved = subtaskRepository.save(subtask);
        activityLogService.log(
                currentUserId,
                task.getProjectId(),
                ActivityAction.SUBTASK_STATUS_CHANGED,
                "TASK",
                task.getId(),
                task.getTitle(),
                "Cập nhật công việc con: " + saved.getTitle()
        );
        // #21: thẻ Kanban của người khác cập nhật tiến độ subtask
        broadcastTaskUpdated(task, currentUserId);
        return toSubtaskResponse(saved);
    }

    /**
     * FR-SUBTASK-04: Xóa Subtask.
     */
    @Transactional
    public void deleteSubtask(UUID subtaskId, UUID currentUserId) {
        Subtask subtask = getValidSubtask(subtaskId);

        Task task = subtask.getTask();
        Project project = getValidProject(task.getProjectId());
        projectSecurityService.requireWritable(project);
        // #17: dòng assignee còn sót (task DONE) không mở quyền cho người đã bị loại khỏi project
        projectSecurityService.requireProjectMember(project, currentUserId);

        boolean isPM = isProjectManagerOrOwner(project, currentUserId);
        boolean isTaskAssignee = taskAssigneeRepository.existsByTaskIdAndUserId(task.getId(), currentUserId);

        if (!isPM && !isTaskAssignee) {
            throw new AppException("Bạn không có quyền xóa công việc con này", HttpStatus.FORBIDDEN);
        }

        subtaskRepository.delete(subtask);
        activityLogService.log(
                currentUserId,
                task.getProjectId(),
                ActivityAction.SUBTASK_DELETED,
                "TASK",
                task.getId(),
                task.getTitle(),
                "Xóa công việc con: " + subtask.getTitle()
        );
        // #21: thẻ Kanban của người khác cập nhật tiến độ subtask
        broadcastTaskUpdated(task, currentUserId);
    }

    // =========================================================================
    // WEBSOCKET BROADCAST HELPER (FR-KANBAN-03)
    // =========================================================================

    public void broadcastTaskEvent(TaskWebSocketEvent event) {
        if (messagingTemplate != null && event != null && event.getProjectId() != null) {
            // #113: chỉ phát sau khi giao dịch commit; rollback thì không phát gì
            AfterCommit.run(() -> {
                try {
                    messagingTemplate.convertAndSend("/topic/projects/" + event.getProjectId() + "/tasks", event);
                    log.info("Broadcasted WebSocket event {} for task {} in project {}",
                            event.getEventType(), event.getTaskId(), event.getProjectId());
                } catch (Exception e) {
                    log.error("Failed to broadcast task event via WebSocket: {}", e.getMessage());
                }
            });
        }
    }

    /**
     * FR-KANBAN-03: phát TASK_UPDATED kèm TaskResponse đầy đủ.
     */
    private void broadcastTaskUpdated(Task task, UUID actorId) {
        broadcastTaskEvent(TaskWebSocketEvent.builder()
                .eventType(TaskWebSocketEvent.EventType.TASK_UPDATED)
                .projectId(task.getProjectId())
                .taskId(task.getId())
                .sprintId(task.getSprintId())
                .status(task.getStatus())
                .task(toTaskResponse(task))
                .updatedByUserId(actorId)
                .timestamp(Instant.now())
                .build());
    }

    // =========================================================================
    // HELPER & MAPPING METHODS
    // =========================================================================

    /**
     * Sprint đích phải thuộc project và chưa COMPLETED. {@code sprintId = null} (Backlog) trả về null.
     */
    private Sprint validateTargetSprint(UUID projectId, UUID sprintId) {
        if (sprintId == null) {
            return null;
        }
        Sprint sprint = sprintRepository.findByIdAndProjectId(sprintId, projectId)
                .orElseThrow(() -> new AppException("Sprint không tồn tại trong dự án này", HttpStatus.BAD_REQUEST));
        if (sprint.getStatus() == SprintStatus.COMPLETED) {
            throw new AppException("Không thể thêm công việc vào Sprint đã hoàn thành", HttpStatus.BAD_REQUEST);
        }
        return sprint;
    }

    /**
     * Đổi sprint của task (chưa lưu). Trả về false nếu đích trùng sprint hiện tại.
     * Không cho chuyển task DONE ra khỏi Sprint COMPLETED để giữ số liệu tiến độ đã chốt.
     */
    private boolean applySprintChange(Task task, UUID targetSprintId) {
        if (Objects.equals(task.getSprintId(), targetSprintId)) {
            return false;
        }
        // Chỉ task DONE bị giữ lại trong Sprint COMPLETED; task đã mở lại phải lên kế hoạch lại được
        if (task.getSprintId() != null && "DONE".equals(task.getStatus())) {
            boolean fromCompleted = sprintRepository.findById(task.getSprintId())
                    .map(s -> s.getStatus() == SprintStatus.COMPLETED)
                    .orElse(false);
            if (fromCompleted) {
                throw new AppException("Không thể chuyển công việc đã hoàn thành ra khỏi Sprint đã kết thúc", HttpStatus.BAD_REQUEST);
            }
        }
        validateTargetSprint(task.getProjectId(), targetSprintId);
        task.setSprintId(targetSprintId);
        return true;
    }

    private Task getValidTask(UUID taskId) {
        return taskRepository.findByIdAndDeletedAtIsNull(taskId)
                .orElseThrow(() -> new AppException("Không tìm thấy công việc yêu cầu", HttpStatus.NOT_FOUND));
    }

    /**
     * Subtask của task đã xóa mềm coi như không tồn tại.
     */
    private Subtask getValidSubtask(UUID subtaskId) {
        Subtask subtask = subtaskRepository.findById(subtaskId)
                .orElseThrow(() -> new AppException("Không tìm thấy công việc con", HttpStatus.NOT_FOUND));
        if (subtask.getTask().getDeletedAt() != null) {
            throw new AppException("Không tìm thấy công việc con", HttpStatus.NOT_FOUND);
        }
        return subtask;
    }

    private Project getValidProject(UUID projectId) {
        return projectSecurityService.getAccessibleProject(projectId);
    }


    private boolean isProjectManagerOrOwner(Project project, UUID userId) {
        ProjectRole role = projectSecurityService.getCurrentUserRole(project, userId);
        return role == ProjectRole.PROJECT_MANAGER;
    }

    private User resolveActiveProjectUser(Project project, UUID assigneeId) {
        User user = findActiveProjectUser(project, assigneeId);
        // #46: tài khoản bị khóa vẫn là thành viên nhưng không được giao việc mới
        if (user.getStatus() == com.tntask.modules.auth.entity.UserStatus.LOCKED) {
            throw new AppException("Không thể giao việc cho tài khoản đã bị khóa", HttpStatus.BAD_REQUEST);
        }
        return user;
    }

    private User findActiveProjectUser(Project project, UUID assigneeId) {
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

    private void verifyProjectMembership(UUID projectId, UUID userId) {
        Project project = getValidProject(projectId);
        resolveActiveProjectUser(project, userId);
    }

    private static String blankToNull(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private String validatePriority(String priority) {
        if (priority == null || priority.trim().isEmpty()) {
            return "MEDIUM";
        }
        String p = priority.trim().toUpperCase();
        if (!List.of("LOW", "MEDIUM", "HIGH", "URGENT").contains(p)) {
            throw new AppException("Mức độ ưu tiên chỉ có thể là LOW, MEDIUM, HIGH hoặc URGENT", HttpStatus.BAD_REQUEST);
        }
        return p;
    }

    private String validateStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            return "TODO";
        }
        String s = status.trim().toUpperCase();
        if (!List.of("TODO", "IN_PROGRESS", "REVIEW", "DONE", "BLOCKED").contains(s)) {
            throw new AppException("Trạng thái chỉ có thể là TODO, IN_PROGRESS, REVIEW, DONE hoặc BLOCKED", HttpStatus.BAD_REQUEST);
        }
        return s;
    }

    private boolean isAssigneeActiveInProject(UUID projectId, UUID userId) {
        return projectMemberRepository.existsByProjectIdAndUserIdAndStatus(projectId, userId, ProjectMemberStatus.ACTIVE);
    }

    private TaskResponse toTaskResponse(Task task) {
        return toTaskResponses(List.of(task)).get(0);
    }

    /**
     * #24: dựng danh sách TaskResponse với số truy vấn cố định (assignee, thành viên ACTIVE mỗi project,
     * số subtask, số phụ thuộc, tên sprint), không truy vấn theo từng task.
     */
    List<TaskResponse> toTaskResponses(List<Task> tasks) {
        if (tasks.isEmpty()) {
            return List.of();
        }
        List<UUID> taskIds = tasks.stream().map(Task::getId).toList();
        Map<UUID, List<TaskAssigneeResponse>> assigneesByTask = loadVisibleAssignees(tasks);

        Map<UUID, SubtaskCountProjection> subtaskCounts = new HashMap<>();
        for (SubtaskCountProjection c : subtaskRepository.countTotalAndDoneByTaskIdIn(taskIds)) {
            subtaskCounts.put(c.getTaskId(), c);
        }
        Map<UUID, Long> dependencyCounts = new HashMap<>();
        for (IdCountProjection c : taskDependencyRepository.countByTaskIdIn(taskIds)) {
            dependencyCounts.put(c.getId(), c.getCount());
        }

        Set<UUID> sprintIds = tasks.stream().map(Task::getSprintId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, String> sprintNames = new HashMap<>();
        if (!sprintIds.isEmpty()) {
            for (Sprint sp : sprintRepository.findAllById(sprintIds)) {
                sprintNames.put(sp.getId(), sp.getName());
            }
        }

        List<TaskResponse> result = new ArrayList<>(tasks.size());
        for (Task task : tasks) {
            SubtaskCountProjection sc = subtaskCounts.get(task.getId());
            boolean isOverdue = task.getDeadline() != null
                    && LocalDate.now().isAfter(task.getDeadline())
                    && !"DONE".equals(task.getStatus());

            result.add(TaskResponse.builder()
                    .id(task.getId())
                    .projectId(task.getProjectId())
                    .sprintId(task.getSprintId())
                    .sprintName(task.getSprintId() != null ? sprintNames.get(task.getSprintId()) : null)
                    .title(task.getTitle())
                    .description(task.getDescription())
                    .priority(task.getPriority())
                    .status(task.getStatus())
                    .deadline(task.getDeadline())
                    .label(task.getLabel())
                    .needsReassignment(task.isNeedsReassignment())
                    .isOverdue(isOverdue)
                    .assignees(assigneesByTask.getOrDefault(task.getId(), List.of()))
                    .totalSubtasks(sc != null ? (int) sc.getTotal() : 0)
                    .doneSubtasks(sc != null ? (int) sc.getDone() : 0)
                    .dependencyCount(dependencyCounts.getOrDefault(task.getId(), 0L).intValue())
                    .createdAt(task.getCreatedAt())
                    .updatedAt(task.getUpdatedAt())
                    .build());
        }
        return result;
    }

    /**
     * #24, #15: assignee hiển thị của nhiều task (khóa = taskId). Ẩn người không còn là thành viên ACTIVE
     * của project, trừ trên task DONE. Thành viên ACTIVE nạp một lần cho mỗi project trong danh sách.
     */
    public Map<UUID, List<TaskAssigneeResponse>> loadVisibleAssignees(Collection<Task> tasks) {
        Map<UUID, List<TaskAssigneeResponse>> result = new HashMap<>();
        if (tasks.isEmpty()) {
            return result;
        }
        Map<UUID, Task> taskById = new LinkedHashMap<>();
        for (Task t : tasks) {
            taskById.put(t.getId(), t);
            result.put(t.getId(), new ArrayList<>());
        }
        Map<UUID, Set<UUID>> activeByProject = new HashMap<>();
        for (TaskAssignee ta : taskAssigneeRepository.findByTaskIdInWithUser(taskById.keySet())) {
            Task task = taskById.get(ta.getTask().getId());
            if (task == null) {
                continue;
            }
            boolean visible = "DONE".equals(task.getStatus())
                    || activeByProject.computeIfAbsent(task.getProjectId(), projectMemberRepository::findActiveUserIdsByProjectId)
                            .contains(ta.getUser().getId());
            if (visible) {
                result.get(task.getId()).add(toAssigneeResponse(ta));
            }
        }
        return result;
    }

    private TaskDetailResponse buildTaskDetailResponse(Task task, String warningMessage) {
        Set<UUID> activeUserIds = projectMemberRepository.findActiveUserIdsByProjectId(task.getProjectId());
        List<TaskAssigneeResponse> assignees = taskAssigneeRepository.findByTaskIdWithUser(task.getId())
                .stream()
                .filter(ta -> "DONE".equals(task.getStatus()) || activeUserIds.contains(ta.getUser().getId()))
                .map(this::toAssigneeResponse)
                .toList();

        List<SubtaskResponse> subtasks = subtaskRepository.findByTaskIdWithAssignee(task.getId())
                .stream()
                .map(st -> toSubtaskResponse(st, activeUserIds))
                .toList();

        List<TaskDependencyResponse> dependencies = taskDependencyRepository.findByTaskIdWithDependsOnTask(task.getId())
                .stream()
                .map(td -> TaskDependencyResponse.builder()
                        .taskId(td.getTask().getId())
                        .dependsOnTaskId(td.getDependsOnTask().getId())
                        .dependsOnTaskTitle(td.getDependsOnTask().getTitle())
                        .dependsOnTaskStatus(td.getDependsOnTask().getStatus())
                        .build())
                .toList();

        List<TaskDependencyResponse> dependents = taskDependencyRepository.findByDependsOnTaskIdWithTask(task.getId())
                .stream()
                .map(td -> TaskDependencyResponse.builder()
                        .taskId(td.getTask().getId())
                        .dependsOnTaskId(td.getDependsOnTask().getId())
                        .dependsOnTaskTitle(td.getTask().getTitle())
                        .dependsOnTaskStatus(td.getTask().getStatus())
                        .build())
                .toList();

        String sprintName = null;
        if (task.getSprintId() != null) {
            sprintName = sprintRepository.findById(task.getSprintId()).map(Sprint::getName).orElse(null);
        }

        boolean isOverdue = task.getDeadline() != null
                && LocalDate.now().isAfter(task.getDeadline())
                && !"DONE".equals(task.getStatus());

        return TaskDetailResponse.builder()
                .id(task.getId())
                .projectId(task.getProjectId())
                .sprintId(task.getSprintId())
                .sprintName(sprintName)
                .title(task.getTitle())
                .description(task.getDescription())
                .priority(task.getPriority())
                .status(task.getStatus())
                .deadline(task.getDeadline())
                .label(task.getLabel())
                .needsReassignment(task.isNeedsReassignment())
                .isOverdue(isOverdue)
                .assignees(assignees)
                .subtasks(subtasks)
                .dependencies(dependencies)
                .dependents(dependents)
                .warningMessage(warningMessage)
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }

    private TaskAssigneeResponse toAssigneeResponse(TaskAssignee ta) {
        return TaskAssigneeResponse.builder()
                .userId(ta.getUser().getId())
                .fullName(ta.getUser().getFullName())
                .email(ta.getUser().getEmail())
                .avatarUrl(ta.getUser().getAvatarUrl())
                .assignedAt(ta.getAssignedAt())
                .build();
    }

    private SubtaskResponse toSubtaskResponse(Subtask s) {
        Set<UUID> activeUserIds = s.getAssignee() != null && !"DONE".equals(s.getStatus())
                ? projectMemberRepository.findActiveUserIdsByProjectId(s.getTask().getProjectId())
                : Set.of();
        return toSubtaskResponse(s, activeUserIds);
    }

    private SubtaskResponse toSubtaskResponse(Subtask s, Set<UUID> activeUserIds) {
        TaskAssigneeResponse assignee = null;
        if (s.getAssignee() != null) {
            boolean isValid = "DONE".equals(s.getStatus()) || activeUserIds.contains(s.getAssignee().getId());
            if (isValid) {
                assignee = TaskAssigneeResponse.builder()
                        .userId(s.getAssignee().getId())
                        .fullName(s.getAssignee().getFullName())
                        .email(s.getAssignee().getEmail())
                        .avatarUrl(s.getAssignee().getAvatarUrl())
                        .build();
            }
        }

        return SubtaskResponse.builder()
                .id(s.getId())
                .taskId(s.getTask().getId())
                .title(s.getTitle())
                .status(s.getStatus())
                .deadline(s.getDeadline())
                .assignee(assignee)
                .createdAt(s.getCreatedAt())
                .build();
    }
}
