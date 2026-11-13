package com.tntask.modules.sprint.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.dto.QuickCreateTaskRequest;
import com.tntask.modules.sprint.dto.SprintTaskResponse;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.task.dto.TaskDetailResponse;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.repository.TaskRepository;
import com.tntask.modules.task.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SprintServiceTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @Mock
    private TaskService taskService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private com.tntask.modules.task.repository.TaskAssigneeRepository taskAssigneeRepository;

    @Mock
    private com.tntask.modules.activitylog.service.ActivityLogService activityLogService;

    @InjectMocks
    private SprintService sprintService;

    private UUID sprintId;
    private UUID projectId;
    private UUID userId;
    private Project project;
    private Sprint sprint;

    /** Project còn truy cập được (ghi đè stub "đã xóa" của setUp). */
    private void projectAccessible() {
        doReturn(project).when(projectSecurityService).getAccessibleProject(projectId);
    }

    @BeforeEach
    void setUp() {
        sprintId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        userId = UUID.randomUUID();

        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        Sprint sprint = Sprint.builder().name("S1").status(SprintStatus.PLANNED).project(project).build();
        sprint.setId(sprintId);

        lenient().when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));
        this.project = project;
        this.sprint = sprint;
        lenient().when(projectSecurityService.getAccessibleProject(projectId))
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));
    }

    @Test
    void getSprintDetail_DeletedProject_NotFound() {
        AppException ex = assertThrows(AppException.class, () -> sprintService.getSprintDetail(sprintId, userId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(projectSecurityService, never()).requireProjectMember(any(), any());
    }

    @Test
    void startSprint_DeletedProject_NotFound() {
        AppException ex = assertThrows(AppException.class, () -> sprintService.startSprint(sprintId, userId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(sprintRepository, never()).save(any());
    }

    // #8: tạm khóa / lưu trữ chặn trước khi lưu
    @Test
    void startSprint_NotWritable_RejectedBeforeSave() {
        doReturn(null).when(projectSecurityService).getAccessibleProject(projectId);
        doThrow(new AppException("x", HttpStatus.FORBIDDEN)).when(projectSecurityService).requireWritable(any());

        AppException ex = assertThrows(AppException.class, () -> sprintService.startSprint(sprintId, userId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(sprintRepository, never()).save(any());
    }

    // ===== #12: gán/gỡ task khỏi Sprint đi qua TaskService =====

    @Test
    void assignTaskToSprint_DelegatesToTaskService() {
        projectAccessible();
        UUID taskId = UUID.randomUUID();

        sprintService.assignTaskToSprint(sprintId, taskId, userId);

        verify(taskService).moveTaskToSprint(taskId, sprintId, userId);
    }

    @Test
    void removeTaskFromSprint_TaskNotInSprint_BadRequest() {
        projectAccessible();
        Task task = Task.builder().id(UUID.randomUUID()).projectId(projectId).sprintId(UUID.randomUUID()).title("T").build();
        when(taskRepository.findByIdAndDeletedAtIsNull(task.getId())).thenReturn(Optional.of(task));

        AppException ex = assertThrows(AppException.class,
                () -> sprintService.removeTaskFromSprint(sprintId, task.getId(), userId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskService, never()).moveTaskToSprint(any(), any(), any());
    }

    @Test
    void removeTaskFromSprint_DelegatesWithNullTarget() {
        projectAccessible();
        Task task = Task.builder().id(UUID.randomUUID()).projectId(projectId).sprintId(sprintId).title("T").build();
        when(taskRepository.findByIdAndDeletedAtIsNull(task.getId())).thenReturn(Optional.of(task));

        sprintService.removeTaskFromSprint(sprintId, task.getId(), userId);

        verify(taskService).moveTaskToSprint(task.getId(), null, userId);
    }

    // ===== #9: quick-create đi qua TaskService.createTask =====

    @Test
    void quickCreateTask_DelegatesToCreateTask() {
        UUID taskId = UUID.randomUUID();
        when(taskService.createTask(eq(projectId), eq(userId), any()))
                .thenReturn(TaskDetailResponse.builder().id(taskId).build());
        Task created = Task.builder().id(taskId).projectId(projectId).sprintId(sprintId).title("T").priority("HIGH").status("TODO").build();
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(created));
        QuickCreateTaskRequest req = QuickCreateTaskRequest.builder().title("T").priority("HIGH").build();

        SprintTaskResponse res = sprintService.quickCreateTask(projectId, sprintId, userId, req);

        assertEquals(taskId, res.getId());
        verify(taskService).createTask(eq(projectId), eq(userId), argThat(r ->
                sprintId.equals(r.getSprintId()) && "HIGH".equals(r.getPriority()) && "T".equals(r.getTitle())));
    }

    @Test
    void quickCreateTask_CreateTaskRejects_Propagates() {
        when(taskService.createTask(eq(projectId), eq(userId), any()))
                .thenThrow(new AppException("Không thể thêm công việc vào Sprint đã hoàn thành", HttpStatus.BAD_REQUEST));
        QuickCreateTaskRequest req = QuickCreateTaskRequest.builder().title("T").build();

        AppException ex = assertThrows(AppException.class,
                () -> sprintService.quickCreateTask(projectId, sprintId, userId, req));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    // ===== #11: chỉ xóa Sprint PLANNED; #13: unique index Sprint ACTIVE =====

    @Test
    void deleteSprint_Completed_BadRequest() {
        projectAccessible();
        sprint.setStatus(SprintStatus.COMPLETED);

        AppException ex = assertThrows(AppException.class, () -> sprintService.deleteSprint(sprintId, userId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskRepository, never()).moveAllTasksToBacklog(any());
        verify(sprintRepository, never()).delete(any());
    }

    @Test
    void deleteSprint_Planned_MovesTasksAndDeletes() {
        projectAccessible();

        sprintService.deleteSprint(sprintId, userId);

        verify(taskRepository).moveAllTasksToBacklog(sprintId);
        verify(sprintRepository).delete(sprint);
    }

    @Test
    void startSprint_ConcurrentActive_BadRequest() {
        projectAccessible();
        when(sprintRepository.existsByProjectIdAndStatus(projectId, SprintStatus.ACTIVE)).thenReturn(false);
        when(sprintRepository.saveAndFlush(any()))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("uq_sprint_one_active_per_project"));

        AppException ex = assertThrows(AppException.class, () -> sprintService.startSprint(sprintId, userId));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    // ===== #15: thống kê và assignee theo lô =====

    record StatusCount(UUID getGroupId, String getStatus, long getCount)
            implements com.tntask.modules.task.dto.TaskStatusCountProjection {}

    @Test
    void getProjectSprints_StatsInOneQuery() {
        projectAccessible();
        Sprint s2 = Sprint.builder().name("S2").status(SprintStatus.PLANNED).project(project).build();
        s2.setId(UUID.randomUUID());
        Sprint s3 = Sprint.builder().name("S3").status(SprintStatus.PLANNED).project(project).build();
        s3.setId(UUID.randomUUID());
        when(sprintRepository.findByProjectIdOrderByStartDateAscCreatedAtDesc(projectId))
                .thenReturn(java.util.List.of(sprint, s2, s3));
        when(taskRepository.countByStatusGroupedBySprintIdIn(anyCollection())).thenReturn(java.util.List.of(
                new StatusCount(sprintId, "TODO", 2), new StatusCount(sprintId, "DONE", 1)));

        var res = sprintService.getProjectSprints(projectId, userId, null);

        assertEquals(3, res.get(0).getStats().getTotal());
        assertEquals(1, res.get(0).getStats().getDone());
        assertEquals(2, res.get(0).getStats().getTodo());
        assertEquals(0, res.get(1).getStats().getTotal());
        verify(taskRepository, times(1)).countByStatusGroupedBySprintIdIn(anyCollection());
        verify(taskRepository, never()).countBySprintIdAndStatusAndDeletedAtIsNull(any(), any());
        verify(taskRepository, never()).countBySprintIdAndDeletedAtIsNull(any());
    }

    @Test
    void getSprintDetail_HidesRemovedAssigneeExceptDone() {
        projectAccessible();
        Task t1 = Task.builder().id(UUID.randomUUID()).projectId(projectId).sprintId(sprintId).title("A").status("TODO").build();
        Task t2 = Task.builder().id(UUID.randomUUID()).projectId(projectId).sprintId(sprintId).title("B").status("DONE").build();
        when(taskRepository.findBySprintIdAndDeletedAtIsNullOrderByCreatedAtDesc(sprintId)).thenReturn(java.util.List.of(t1, t2));
        var a = com.tntask.modules.task.dto.TaskAssigneeResponse.builder().userId(UUID.randomUUID()).build();
        when(taskService.loadVisibleAssignees(anyCollection()))
                .thenReturn(java.util.Map.of(t1.getId(), java.util.List.of(), t2.getId(), java.util.List.of(a)));

        var res = sprintService.getSprintDetail(sprintId, userId);

        assertTrue(res.getTasks().get(0).getAssignees().isEmpty());
        assertEquals(java.util.List.of(a), res.getTasks().get(1).getAssignees());
        verify(taskService, times(1)).loadVisibleAssignees(anyCollection());
        verify(taskAssigneeRepository, never()).findByTaskIdWithUser(any());
    }

    @Test
    void getProjectBacklog_UsesBatchAssignees() {
        projectAccessible();
        Task t1 = Task.builder().id(UUID.randomUUID()).projectId(projectId).title("A").status("TODO").build();
        when(taskRepository.findByProjectIdAndSprintIdIsNullAndDeletedAtIsNullOrderByCreatedAtDesc(projectId))
                .thenReturn(java.util.List.of(t1));
        var a = com.tntask.modules.task.dto.TaskAssigneeResponse.builder().userId(UUID.randomUUID()).build();
        when(taskService.loadVisibleAssignees(anyCollection())).thenReturn(java.util.Map.of(t1.getId(), java.util.List.of(a)));

        var res = sprintService.getProjectBacklog(projectId, userId);

        assertEquals(java.util.List.of(a), res.get(0).getAssignees());
        verify(taskService, times(1)).loadVisibleAssignees(anyCollection());
        verify(taskAssigneeRepository, never()).findByTaskIdWithUser(any());
    }

    // ===== #44 =====

    @Test
    void updateSprint_Logs() {
        projectAccessible();
        when(sprintRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        com.tntask.modules.sprint.dto.UpdateSprintRequest req = new com.tntask.modules.sprint.dto.UpdateSprintRequest();
        req.setName("S1 mới");
        req.setStartDate(java.time.LocalDate.now());
        req.setEndDate(java.time.LocalDate.now().plusDays(7));

        sprintService.updateSprint(sprintId, userId, req);

        verify(activityLogService).log(eq(userId), eq(projectId), eq(com.tntask.modules.activitylog.entity.ActivityAction.SPRINT_UPDATED), eq("SPRINT"), eq(sprintId), any(), any());
    }
}
