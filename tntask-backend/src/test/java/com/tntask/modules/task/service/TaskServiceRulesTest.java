package com.tntask.modules.task.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.dto.TaskWebSocketEvent;
import com.tntask.modules.task.dto.UpdateTaskRequest;
import com.tntask.modules.task.dto.UpdateTaskStatusRequest;
import org.openapitools.jackson.nullable.JsonNullable;
import java.time.LocalDate;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.entity.Subtask;
import com.tntask.modules.task.entity.TaskAssignee;
import com.tntask.modules.task.entity.TaskAssigneeId;
import com.tntask.modules.task.dto.AssignTaskRequest;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.task.dto.CreateSubtaskRequest;
import java.util.List;
import com.tntask.modules.task.repository.SubtaskRepository;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskDependencyRepository;
import com.tntask.modules.task.repository.TaskRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Phiên 5: quy tắc Sprint/Task (#12, #18, #20, #21, #22, #24).
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceRulesTest {

    @Mock private TaskRepository taskRepository;
    @Mock private TaskAssigneeRepository taskAssigneeRepository;
    @Mock private SubtaskRepository subtaskRepository;
    @Mock private TaskDependencyRepository taskDependencyRepository;
    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private SprintRepository sprintRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProjectSecurityService projectSecurityService;
    @Mock private EntityManager entityManager;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private NotificationService notificationService;
    @Mock private ActivityLogService activityLogService;

    @InjectMocks
    private TaskService taskService;

    private final UUID userId = UUID.randomUUID();
    private UUID projectId;
    private Project project;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        project = Project.builder().name("P").build();
        project.setId(projectId);
        lenient().when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        lenient().when(projectSecurityService.getCurrentUserRole(project, userId)).thenReturn(ProjectRole.PROJECT_MANAGER);
    }

    private Task stubTask(UUID sprintId, String status) {
        Task task = Task.builder().id(UUID.randomUUID()).projectId(projectId).sprintId(sprintId)
                .title("T").status(status).priority("MEDIUM").build();
        lenient().when(taskRepository.findByIdAndDeletedAtIsNull(task.getId())).thenReturn(Optional.of(task));
        lenient().when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        return task;
    }

    private Sprint stubSprint(SprintStatus status) {
        Sprint sprint = Sprint.builder().name("S-" + status).status(status).project(project).build();
        sprint.setId(UUID.randomUUID());
        lenient().when(sprintRepository.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        lenient().when(sprintRepository.findByIdAndProjectId(sprint.getId(), projectId)).thenReturn(Optional.of(sprint));
        return sprint;
    }

    // ===== #12: moveTaskToSprint =====

    @Test
    void moveTaskToSprint_CompletedTargetSprint_BadRequest() {
        Task task = stubTask(null, "TODO");
        Sprint completed = stubSprint(SprintStatus.COMPLETED);

        AppException ex = assertThrows(AppException.class,
                () -> taskService.moveTaskToSprint(task.getId(), completed.getId(), userId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void moveTaskToSprint_SprintOfOtherProject_BadRequest() {
        Task task = stubTask(null, "TODO");
        UUID otherSprintId = UUID.randomUUID();
        when(sprintRepository.findByIdAndProjectId(otherSprintId, projectId)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class,
                () -> taskService.moveTaskToSprint(task.getId(), otherSprintId, userId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void moveTaskToSprint_FromCompletedSprint_BadRequest() {
        Sprint completed = stubSprint(SprintStatus.COMPLETED);
        Task task = stubTask(completed.getId(), "DONE");

        AppException ex = assertThrows(AppException.class,
                () -> taskService.moveTaskToSprint(task.getId(), null, userId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void moveTaskToSprint_DeletedTask_NotFound() {
        UUID taskId = UUID.randomUUID();
        when(taskRepository.findByIdAndDeletedAtIsNull(taskId)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class,
                () -> taskService.moveTaskToSprint(taskId, null, userId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void moveTaskToSprint_NonPm_Forbidden() {
        Task task = stubTask(null, "TODO");
        Sprint planned = stubSprint(SprintStatus.PLANNED);
        doThrow(new AppException("x", HttpStatus.FORBIDDEN)).when(projectSecurityService).requireProjectManager(project, userId);

        AppException ex = assertThrows(AppException.class,
                () -> taskService.moveTaskToSprint(task.getId(), planned.getId(), userId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void moveTaskToSprint_Success_LogsAndBroadcasts() {
        Task task = stubTask(null, "TODO");
        Sprint planned = stubSprint(SprintStatus.PLANNED);

        taskService.moveTaskToSprint(task.getId(), planned.getId(), userId);

        assertEquals(planned.getId(), task.getSprintId());
        verify(taskRepository).save(task);
        verify(activityLogService).log(eq(userId), eq(projectId), eq(ActivityAction.TASK_UPDATED), eq("TASK"),
                eq(task.getId()), any(), any());
        verify(messagingTemplate).convertAndSend(eq("/topic/projects/" + projectId + "/tasks"), any(TaskWebSocketEvent.class));
    }

    // ===== #18: updateTask với JsonNullable =====

    @Test
    void updateTask_ExplicitNullSprint_MovesToBacklog() {
        Sprint planned = stubSprint(SprintStatus.PLANNED);
        Task task = stubTask(planned.getId(), "TODO");
        UpdateTaskRequest req = UpdateTaskRequest.builder().sprintId(JsonNullable.of(null)).build();

        taskService.updateTask(task.getId(), userId, req);

        assertNull(task.getSprintId());
        verify(taskRepository).save(task);
    }

    @Test
    void updateTask_ExplicitNullDeadlineAndLabel_Clears() {
        Task task = stubTask(null, "TODO");
        task.setDeadline(LocalDate.now());
        task.setLabel("bug");
        task.setDescription("mô tả");
        UpdateTaskRequest req = UpdateTaskRequest.builder()
                .deadline(JsonNullable.of(null))
                .label(JsonNullable.of(null))
                .description(JsonNullable.of("   "))
                .build();

        taskService.updateTask(task.getId(), userId, req);

        assertNull(task.getDeadline());
        assertNull(task.getLabel());
        assertNull(task.getDescription());
    }

    @Test
    void updateTask_UndefinedFields_Unchanged() {
        Sprint planned = stubSprint(SprintStatus.PLANNED);
        Task task = stubTask(planned.getId(), "TODO");
        LocalDate deadline = LocalDate.now().plusDays(3);
        task.setDeadline(deadline);
        task.setLabel("bug");
        UpdateTaskRequest req = new UpdateTaskRequest();
        req.setTitle("Mới");

        taskService.updateTask(task.getId(), userId, req);

        assertEquals("Mới", task.getTitle());
        assertEquals(planned.getId(), task.getSprintId());
        assertEquals(deadline, task.getDeadline());
        assertEquals("bug", task.getLabel());
    }

    @Test
    void updateTask_MoveToCompletedSprint_BadRequest() {
        Task task = stubTask(null, "TODO");
        Sprint completed = stubSprint(SprintStatus.COMPLETED);
        UpdateTaskRequest req = UpdateTaskRequest.builder().sprintId(JsonNullable.of(completed.getId())).build();

        AppException ex = assertThrows(AppException.class, () -> taskService.updateTask(task.getId(), userId, req));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void updateTask_NonPmChangesSprint_Forbidden() {
        Task task = stubTask(null, "TODO");
        Sprint planned = stubSprint(SprintStatus.PLANNED);
        when(projectSecurityService.getCurrentUserRole(project, userId)).thenReturn(ProjectRole.PROJECT_MEMBER);
        when(taskAssigneeRepository.existsByTaskIdAndUserId(task.getId(), userId)).thenReturn(true);
        UpdateTaskRequest req = UpdateTaskRequest.builder().sprintId(JsonNullable.of(planned.getId())).build();

        AppException ex = assertThrows(AppException.class, () -> taskService.updateTask(task.getId(), userId, req));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void updateTask_SameSprintOfCompletedSprint_Allowed() {
        Sprint completed = stubSprint(SprintStatus.COMPLETED);
        Task task = stubTask(completed.getId(), "DONE");
        when(projectSecurityService.getCurrentUserRole(project, userId)).thenReturn(ProjectRole.PROJECT_MEMBER);
        when(taskAssigneeRepository.existsByTaskIdAndUserId(task.getId(), userId)).thenReturn(true);
        UpdateTaskRequest req = UpdateTaskRequest.builder().sprintId(JsonNullable.of(completed.getId())).build();
        req.setTitle("Sửa tiêu đề");

        taskService.updateTask(task.getId(), userId, req);

        assertEquals(completed.getId(), task.getSprintId());
        verify(taskRepository).save(task);
    }

    // ===== #20: vòng phụ thuộc nhiều bước; log + WS =====

    @Test
    void addDependency_LongCycle_BadRequest() {
        Task a = stubTask(null, "TODO");
        Task b = stubTask(null, "TODO");
        Task c = stubTask(null, "TODO");
        // Có sẵn C→B, B→A; thêm A→C sẽ tạo vòng A→C→B→A
        when(taskDependencyRepository.findDependsOnTaskIdsByTaskId(c.getId())).thenReturn(List.of(b.getId()));
        when(taskDependencyRepository.findDependsOnTaskIdsByTaskId(b.getId())).thenReturn(List.of(a.getId()));

        AppException ex = assertThrows(AppException.class, () -> taskService.addDependency(a.getId(), c.getId(), userId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskDependencyRepository, never()).save(any());
    }

    @Test
    void addDependency_ExistingCycleElsewhere_Terminates() {
        Task a = stubTask(null, "TODO");
        Task b = stubTask(null, "TODO");
        Task c = stubTask(null, "TODO");
        // Dữ liệu cũ đã có vòng B↔C; thêm A→B không chạm A, phải kết thúc và lưu
        when(taskDependencyRepository.findDependsOnTaskIdsByTaskId(b.getId())).thenReturn(List.of(c.getId()));
        when(taskDependencyRepository.findDependsOnTaskIdsByTaskId(c.getId())).thenReturn(List.of(b.getId()));

        taskService.addDependency(a.getId(), b.getId(), userId);

        verify(taskDependencyRepository).save(any());
    }

    @Test
    void addDependency_Duplicate_BadRequest() {
        Task a = stubTask(null, "TODO");
        Task b = stubTask(null, "TODO");
        when(taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(a.getId(), b.getId())).thenReturn(true);

        AppException ex = assertThrows(AppException.class, () -> taskService.addDependency(a.getId(), b.getId(), userId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskDependencyRepository, never()).save(any());
    }

    @Test
    void addDependency_Success_LogsAndBroadcasts() {
        Task a = stubTask(null, "TODO");
        Task b = stubTask(null, "TODO");

        taskService.addDependency(a.getId(), b.getId(), userId);

        verify(taskDependencyRepository).save(any());
        verify(activityLogService).log(eq(userId), eq(projectId), eq(ActivityAction.TASK_UPDATED), eq("TASK"),
                eq(a.getId()), any(), any());
        verify(messagingTemplate).convertAndSend(eq("/topic/projects/" + projectId + "/tasks"), any(TaskWebSocketEvent.class));
    }

    @Test
    void removeDependency_NotFound() {
        Task a = stubTask(null, "TODO");
        UUID other = UUID.randomUUID();
        when(taskDependencyRepository.existsByTaskIdAndDependsOnTaskId(a.getId(), other)).thenReturn(false);

        AppException ex = assertThrows(AppException.class, () -> taskService.removeDependency(a.getId(), other, userId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(taskDependencyRepository, never()).deleteByTaskIdAndDependsOnTaskId(any(), any());
    }

    // ===== #21: subtask đẩy TASK_UPDATED =====

    @Test
    void createSubtask_BroadcastsTaskUpdated() {
        Task task = stubTask(null, "TODO");
        when(subtaskRepository.save(any(Subtask.class))).thenAnswer(inv -> inv.getArgument(0));
        CreateSubtaskRequest req = new CreateSubtaskRequest();
        req.setTitle("S");

        taskService.createSubtask(task.getId(), userId, req);

        verify(messagingTemplate).convertAndSend(eq("/topic/projects/" + projectId + "/tasks"), any(TaskWebSocketEvent.class));
    }

    @Test
    void deleteSubtask_BroadcastsTaskUpdated() {
        Task task = stubTask(null, "TODO");
        Subtask subtask = Subtask.builder().task(task).title("S").status("TODO").build();
        subtask.setId(UUID.randomUUID());
        when(subtaskRepository.findById(subtask.getId())).thenReturn(Optional.of(subtask));

        taskService.deleteSubtask(subtask.getId(), userId);

        verify(subtaskRepository).delete(subtask);
        verify(messagingTemplate).convertAndSend(eq("/topic/projects/" + projectId + "/tasks"), any(TaskWebSocketEvent.class));
    }

    // ===== #22: assignee theo chênh lệch =====

    private User user(UUID id) {
        User u = User.builder().fullName("U").email(id + "@x").build();
        u.setId(id);
        return u;
    }

    private TaskAssignee assigneeRow(Task task, UUID uid) {
        return TaskAssignee.builder().id(new TaskAssigneeId(task.getId(), uid)).task(task).user(user(uid)).build();
    }

    private AssignTaskRequest assignRequest(UUID... ids) {
        AssignTaskRequest req = new AssignTaskRequest();
        req.setAssigneeIds(List.of(ids));
        return req;
    }

    @Test
    void updateTaskAssignees_ExistingAssignee_NotRenotified() {
        Task task = stubTask(null, "TODO");
        UUID existingId = UUID.randomUUID();
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of(assigneeRow(task, existingId)));

        taskService.updateTaskAssignees(task.getId(), userId, assignRequest(existingId));

        verify(notificationService, never()).createNotification(eq(existingId), any(), any(), any(), any(), any());
        verify(taskAssigneeRepository, never()).deleteByTaskIdAndUserId(task.getId(), existingId);
        verify(taskAssigneeRepository, never()).deleteByTaskId(any());
    }

    @Test
    void updateTaskAssignees_HistoricalAssigneeOnDoneTask_Kept() {
        Task task = stubTask(null, "DONE");
        UUID historicalId = UUID.randomUUID();
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of(assigneeRow(task, historicalId)));
        lenient().when(projectMemberRepository.existsByProjectIdAndUserIdAndStatus(projectId, historicalId, ProjectMemberStatus.ACTIVE))
                .thenReturn(false);

        taskService.updateTaskAssignees(task.getId(), userId, assignRequest(historicalId));

        verify(taskAssigneeRepository, never()).deleteByTaskIdAndUserId(task.getId(), historicalId);
        verify(taskAssigneeRepository, never()).deleteByTaskId(any());
    }

    @Test
    void updateTaskAssignees_OmittedAssignee_Removed() {
        Task task = stubTask(null, "TODO");
        UUID removedId = UUID.randomUUID();
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of(assigneeRow(task, removedId)));

        taskService.updateTaskAssignees(task.getId(), userId, assignRequest());

        verify(taskAssigneeRepository).deleteByTaskIdAndUserId(task.getId(), removedId);
    }

    @Test
    void updateTaskAssignees_NewAssignee_SavedAndNotified() {
        Task task = stubTask(null, "TODO");
        UUID newId = UUID.randomUUID();
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of());
        when(projectMemberRepository.existsByProjectIdAndUserIdAndStatus(projectId, newId, ProjectMemberStatus.ACTIVE)).thenReturn(true);
        when(userRepository.findById(newId)).thenReturn(Optional.of(user(newId)));

        taskService.updateTaskAssignees(task.getId(), userId, assignRequest(newId));

        verify(taskAssigneeRepository).save(any(TaskAssignee.class));
        verify(notificationService).createNotification(eq(newId), eq("TASK_ASSIGNED"), any(), any(), eq("TASK"), eq(task.getId()));
    }

    // ===== #24: máy trạng thái task (SRS 3.5.4) =====

    private void changeStatus(Task task, String target) {
        UpdateTaskStatusRequest req = new UpdateTaskStatusRequest();
        req.setStatus(target);
        taskService.updateTaskStatus(task.getId(), userId, req);
    }

    private void assertTransitionRejected(String from, String to) {
        Task task = stubTask(null, from);
        AppException ex = assertThrows(AppException.class, () -> changeStatus(task, to));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals(from, task.getStatus());
        verify(taskRepository, never()).save(any());
    }

    private void assertTransitionAllowed(String from, String to) {
        Task task = stubTask(null, from);
        changeStatus(task, to);
        assertEquals(to, task.getStatus());
        verify(taskRepository).save(task);
    }

    @Test
    void updateTaskStatus_TodoToDone_BadRequest() {
        assertTransitionRejected("TODO", "DONE");
    }

    @Test
    void updateTaskStatus_BlockedToTodo_BadRequest() {
        assertTransitionRejected("BLOCKED", "TODO");
    }

    @Test
    void updateTaskStatus_TodoToBlocked_Allowed() {
        assertTransitionAllowed("TODO", "BLOCKED");
    }

    @Test
    void updateTaskStatus_ReviewToDone_Allowed() {
        assertTransitionAllowed("REVIEW", "DONE");
    }

    @Test
    void updateTaskStatus_DoneToInProgress_Allowed() {
        assertTransitionAllowed("DONE", "IN_PROGRESS");
    }

    @Test
    void updateTaskStatus_SameStatus_Allowed() {
        assertTransitionAllowed("REVIEW", "REVIEW");
    }

    // ===== Phiên 7 (#23): cảnh báo mềm có mã để frontend dịch qua i18n =====

    @Test
    void updateTaskStatus_UnfinishedDependencies_ReturnsWarningCode() {
        Task task = stubTask(null, "TODO");
        Task dep = Task.builder().id(UUID.randomUUID()).projectId(projectId).title("Thiết kế DB").status("TODO").build();
        when(taskDependencyRepository.findByTaskIdWithDependsOnTask(task.getId()))
                .thenReturn(List.of(com.tntask.modules.task.entity.TaskDependency.builder().task(task).dependsOnTask(dep).build()));
        UpdateTaskStatusRequest req = new UpdateTaskStatusRequest();
        req.setStatus("IN_PROGRESS");

        com.tntask.modules.task.dto.TaskDetailResponse response = taskService.updateTaskStatus(task.getId(), userId, req);

        assertEquals("DEPENDENCIES_NOT_DONE", response.getWarningCode());
        assertEquals("Thiết kế DB", response.getWarningParams().get("deps"));
    }

    @Test
    void updateTaskStatus_UnfinishedSubtasks_ReturnsWarningCode() {
        Task task = stubTask(null, "REVIEW");
        when(subtaskRepository.countByTaskIdAndStatus(task.getId(), "TODO")).thenReturn(2L);
        UpdateTaskStatusRequest req = new UpdateTaskStatusRequest();
        req.setStatus("DONE");

        com.tntask.modules.task.dto.TaskDetailResponse response = taskService.updateTaskStatus(task.getId(), userId, req);

        assertEquals("SUBTASKS_NOT_DONE", response.getWarningCode());
        assertEquals("2", response.getWarningParams().get("count"));
    }

    // ===== Review cuối phiên =====

    @Test
    void updateTaskAssignees_HistoricalAssigneeOmittedOnDoneTask_Kept() {
        // UI lọc bỏ người đã rời project khỏi payload; task DONE vẫn phải giữ lịch sử (#22)
        Task task = stubTask(null, "DONE");
        UUID historicalId = UUID.randomUUID();
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of(assigneeRow(task, historicalId)));
        when(projectMemberRepository.existsByProjectIdAndUserIdAndStatus(projectId, historicalId, ProjectMemberStatus.ACTIVE))
                .thenReturn(false);

        taskService.updateTaskAssignees(task.getId(), userId, assignRequest());

        verify(taskAssigneeRepository, never()).deleteByTaskIdAndUserId(task.getId(), historicalId);
    }

    @Test
    void moveTaskToSprint_ReopenedTaskOutOfCompletedSprint_Allowed() {
        // Task DONE mở lại (IN_PROGRESS) trong Sprint COMPLETED phải lên kế hoạch lại được
        Sprint completed = stubSprint(SprintStatus.COMPLETED);
        Task task = stubTask(completed.getId(), "IN_PROGRESS");

        taskService.moveTaskToSprint(task.getId(), null, userId);

        assertNull(task.getSprintId());
        verify(taskRepository).save(task);
    }

    // ===== #46: tài khoản bị khóa =====

    @Test
    void updateTaskAssignees_AddLockedUser_BadRequest() {
        Task task = stubTask(null, "TODO");
        UUID lockedId = UUID.randomUUID();
        User locked = user(lockedId);
        locked.setStatus(com.tntask.modules.auth.entity.UserStatus.LOCKED);
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of());
        when(projectMemberRepository.existsByProjectIdAndUserIdAndStatus(projectId, lockedId, ProjectMemberStatus.ACTIVE)).thenReturn(true);
        when(userRepository.findById(lockedId)).thenReturn(Optional.of(locked));

        AppException ex = assertThrows(AppException.class,
                () -> taskService.updateTaskAssignees(task.getId(), userId, assignRequest(lockedId)));

        assertEquals("Không thể giao việc cho tài khoản đã bị khóa", ex.getMessage());
        verify(taskAssigneeRepository, never()).save(any(TaskAssignee.class));
    }

    @Test
    void updateTaskAssignees_KeepsExistingLockedAssignee() {
        Task task = stubTask(null, "TODO");
        UUID lockedId = UUID.randomUUID();
        TaskAssignee row = assigneeRow(task, lockedId);
        row.getUser().setStatus(com.tntask.modules.auth.entity.UserStatus.LOCKED);
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of(row));

        taskService.updateTaskAssignees(task.getId(), userId, assignRequest(lockedId));

        verify(taskAssigneeRepository, never()).deleteByTaskIdAndUserId(task.getId(), lockedId);
    }

    // ===== #44: TASK_UNASSIGNED =====

    @Test
    void updateTaskAssignees_LogsUnassignedPerRemovedUser() {
        Task task = stubTask(null, "TODO");
        UUID r1 = UUID.randomUUID();
        UUID r2 = UUID.randomUUID();
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of(assigneeRow(task, r1), assigneeRow(task, r2)));

        taskService.updateTaskAssignees(task.getId(), userId, assignRequest());

        verify(activityLogService, times(2)).log(eq(userId), eq(projectId), eq(com.tntask.modules.activitylog.entity.ActivityAction.TASK_UNASSIGNED), eq("TASK"),
                eq(task.getId()), eq(task.getTitle()), contains("U"));
    }

    @Test
    void updateTaskAssignees_NoneRemoved_NoUnassignedLog() {
        Task task = stubTask(null, "TODO");
        UUID existingId = UUID.randomUUID();
        when(taskAssigneeRepository.findByTaskIdWithUser(task.getId())).thenReturn(List.of(assigneeRow(task, existingId)));

        taskService.updateTaskAssignees(task.getId(), userId, assignRequest(existingId));

        verify(activityLogService, never()).log(any(), any(), eq(com.tntask.modules.activitylog.entity.ActivityAction.TASK_UNASSIGNED), any(), any(), any(), any());
    }
}
