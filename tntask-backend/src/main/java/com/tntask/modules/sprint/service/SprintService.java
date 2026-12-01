package com.tntask.modules.sprint.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.entity.Project;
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
import com.tntask.modules.task.dto.CreateTaskRequest;
import com.tntask.modules.task.dto.TaskAssigneeResponse;
import com.tntask.modules.task.dto.TaskDetailResponse;
import com.tntask.modules.task.dto.TaskStatusCountProjection;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.repository.TaskRepository;
import com.tntask.modules.task.service.TaskService;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * SprintService — Hiện thực nghiệp vụ quản lý Sprint (SRS Mục 3.4, FR-SPR-01 -> FR-SPR-08).
 */
@Service
@RequiredArgsConstructor
public class SprintService {

    private static final String ONE_ACTIVE_SPRINT_MESSAGE =
            "Dự án đã có một Sprint đang diễn ra. Vui lòng hoàn thành Sprint hiện tại trước khi bắt đầu Sprint mới.";

    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final ProjectSecurityService projectSecurityService;
    private final ActivityLogService activityLogService;
    private final TaskService taskService;

    /**
     * FR-SPR-01: Tạo Sprint mới trong Project.
     */
    @Transactional
    public SprintDetailResponse createSprint(UUID projectId, UUID currentUserId, CreateSprintRequest request) {
        Project project = getValidProject(projectId);
        projectSecurityService.requireWritable(project);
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

        Map<UUID, SprintTaskStatsResponse> statsBySprint =
                computeSprintTaskStats(sprints.stream().map(Sprint::getId).toList());
        return sprints.stream()
                .map(sp -> toSummaryResponse(sp, statsBySprint.get(sp.getId())))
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
        List<SprintTaskResponse> taskResponses = toTaskResponses(tasks);

        return toDetailResponse(sprint, taskResponses);
    }

    /**
     * FR-SPR-04: Cập nhật thông tin Sprint.
     */
    @Transactional
    public SprintSummaryResponse updateSprint(UUID sprintId, UUID currentUserId, UpdateSprintRequest request) {
        Sprint sprint = getValidSprint(sprintId);
        projectSecurityService.requireWritable(sprint.getProject());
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
        // #44
        activityLogService.log(
                currentUserId,
                updated.getProject().getId(),
                ActivityAction.SPRINT_UPDATED,
                "SPRINT",
                updated.getId(),
                updated.getName(),
                "Cập nhật Sprint: " + updated.getName()
        );
        return toSummaryResponse(updated);
    }

    /**
     * FR-SPR-05: Bắt đầu Sprint (PLANNED -> ACTIVE).
     * Chỉ 1 Sprint được phép ACTIVE tại 1 thời điểm trong Project (SRS 3.4.2 & 3.4.5).
     */
    @Transactional
    public SprintSummaryResponse startSprint(UUID sprintId, UUID currentUserId) {
        Sprint sprint = getValidSprint(sprintId);
        projectSecurityService.requireWritable(sprint.getProject());
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        if (sprint.getStatus() != SprintStatus.PLANNED) {
            throw new AppException("Chỉ có thể bắt đầu Sprint đang ở trạng thái Chưa bắt đầu (PLANNED)", HttpStatus.BAD_REQUEST);
        }

        boolean hasActive = sprintRepository.existsByProjectIdAndStatus(sprint.getProject().getId(), SprintStatus.ACTIVE);
        if (hasActive) {
            throw new AppException(ONE_ACTIVE_SPRINT_MESSAGE, HttpStatus.BAD_REQUEST);
        }

        sprint.setStatus(SprintStatus.ACTIVE);
        Sprint updated;
        try {
            // #13: unique index uq_sprint_one_active_per_project chặn hai yêu cầu bắt đầu đồng thời.
            // Transaction đã bị đánh rollback-only nên phải ném lỗi, không được chạy tiếp.
            updated = sprintRepository.saveAndFlush(sprint);
        } catch (DataIntegrityViolationException e) {
            throw new AppException(ONE_ACTIVE_SPRINT_MESSAGE, HttpStatus.BAD_REQUEST);
        }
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
        projectSecurityService.requireWritable(sprint.getProject());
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
        projectSecurityService.requireWritable(sprint.getProject());
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        // SRS 3.4.3: chỉ PLANNED → Đã xóa; Sprint COMPLETED giữ lại số liệu tiến độ (#11)
        if (sprint.getStatus() != SprintStatus.PLANNED) {
            throw new AppException("Chỉ có thể xóa Sprint chưa bắt đầu (PLANNED)", HttpStatus.BAD_REQUEST);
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
        return toTaskResponses(tasks);
    }

    /**
     * Gán Task vào Sprint. Kiểm tra (cùng project, Sprint chưa COMPLETED), log và WebSocket nằm ở TaskService (#12).
     */
    @Transactional
    public void assignTaskToSprint(UUID sprintId, UUID taskId, UUID currentUserId) {
        getValidSprint(sprintId);
        taskService.moveTaskToSprint(taskId, sprintId, currentUserId);
    }

    /**
     * Đưa Task ra khỏi Sprint về Backlog.
     */
    @Transactional
    public void removeTaskFromSprint(UUID sprintId, UUID taskId, UUID currentUserId) {
        Sprint sprint = getValidSprint(sprintId);
        // #66: kiểm quyền trước, để người không có quyền không phân biệt được 404/400
        projectSecurityService.requireProjectManager(sprint.getProject(), currentUserId);

        Task task = taskRepository.findByIdAndDeletedAtIsNull(taskId)
                .orElseThrow(() -> new AppException("Công việc không tồn tại", HttpStatus.NOT_FOUND));

        if (task.getSprintId() == null || !task.getSprintId().equals(sprintId)) {
            throw new AppException("Công việc không thuộc Sprint này", HttpStatus.BAD_REQUEST);
        }

        taskService.moveTaskToSprint(taskId, null, currentUserId);
    }

    /**
     * Tạo nhanh Task vào Backlog hoặc vào Sprint.
     * Đi qua TaskService.createTask để có cùng kiểm tra Sprint, priority, assignee, log, thông báo, WebSocket (#9).
     */
    @Transactional
    public SprintTaskResponse quickCreateTask(UUID projectId, UUID sprintId, UUID currentUserId, QuickCreateTaskRequest request) {
        CreateTaskRequest createRequest = CreateTaskRequest.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .sprintId(sprintId)
                .priority(request.getPriority())
                .deadline(request.getDeadline())
                .label(request.getLabel())
                .assigneeIds(request.getAssigneeIds())
                .build();

        TaskDetailResponse created = taskService.createTask(projectId, currentUserId, createRequest);
        Task task = taskRepository.findById(created.getId())
                .orElseThrow(() -> new AppException("Không tìm thấy công việc vừa tạo", HttpStatus.INTERNAL_SERVER_ERROR));
        return toTaskResponses(List.of(task)).get(0);
    }

    // =========================================================================
    // HELPER & MAPPING METHODS
    // =========================================================================

    private Project getValidProject(UUID projectId) {
        return projectSecurityService.getAccessibleProject(projectId);
    }

    /**
     * FR-PRJ-06 / BR-WS-04: Sprint của project (hoặc workspace) đã xóa coi như không tồn tại.
     */
    private Sprint getValidSprint(UUID sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new AppException("Không tìm thấy Sprint yêu cầu", HttpStatus.NOT_FOUND));
        projectSecurityService.getAccessibleProject(sprint.getProject().getId());
        return sprint;
    }


    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (!endDate.isAfter(startDate)) {
            throw new AppException("Ngày kết thúc phải sau ngày bắt đầu", HttpStatus.BAD_REQUEST);
        }
    }

    private SprintTaskStatsResponse computeSprintTaskStats(UUID sprintId) {
        return computeSprintTaskStats(List.of(sprintId)).get(sprintId);
    }

    /**
     * #15: thống kê task theo trạng thái cho nhiều sprint bằng một truy vấn GROUP BY.
     * Sprint không có task nào vẫn có mặt trong map với mọi số bằng 0.
     */
    private Map<UUID, SprintTaskStatsResponse> computeSprintTaskStats(Collection<UUID> sprintIds) {
        Map<UUID, Map<String, Long>> counts = new HashMap<>();
        if (!sprintIds.isEmpty()) {
            for (TaskStatusCountProjection c : taskRepository.countByStatusGroupedBySprintIdIn(sprintIds)) {
                counts.computeIfAbsent(c.getGroupId(), k -> new HashMap<>()).put(c.getStatus(), c.getCount());
            }
        }
        Map<UUID, SprintTaskStatsResponse> result = new HashMap<>();
        for (UUID id : sprintIds) {
            Map<String, Long> m = counts.getOrDefault(id, Map.of());
            long total = m.values().stream().mapToLong(Long::longValue).sum();
            result.put(id, SprintTaskStatsResponse.of(total,
                    m.getOrDefault("TODO", 0L), m.getOrDefault("IN_PROGRESS", 0L), m.getOrDefault("REVIEW", 0L),
                    m.getOrDefault("DONE", 0L), m.getOrDefault("BLOCKED", 0L)));
        }
        return result;
    }

    private SprintSummaryResponse toSummaryResponse(Sprint sprint) {
        return toSummaryResponse(sprint, computeSprintTaskStats(sprint.getId()));
    }

    private SprintSummaryResponse toSummaryResponse(Sprint sprint, SprintTaskStatsResponse stats) {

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

    /** #15: assignee nạp theo lô qua TaskService.loadVisibleAssignees (cùng quy tắc ẩn người đã bị loại). */
    private List<SprintTaskResponse> toTaskResponses(List<Task> tasks) {
        if (tasks.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<TaskAssigneeResponse>> assigneesByTask = taskService.loadVisibleAssignees(tasks);
        return tasks.stream()
                .map(t -> toTaskResponse(t, assigneesByTask.getOrDefault(t.getId(), List.of())))
                .toList();
    }

    private SprintTaskResponse toTaskResponse(Task task, List<TaskAssigneeResponse> assignees) {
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
