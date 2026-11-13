package com.tntask.modules.task.service;

import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.activitylog.service.ActivityLogService;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.dto.SubtaskCountProjection;
import com.tntask.modules.task.dto.TaskResponse;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.entity.TaskAssignee;
import com.tntask.modules.task.repository.SubtaskRepository;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskDependencyRepository;
import com.tntask.modules.task.repository.TaskRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

/**
 * #24: dựng danh sách TaskResponse với số truy vấn cố định, không theo từng task.
 */
@ExtendWith(MockitoExtension.class)
class TaskResponseBatchTest {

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

    private final UUID projectId = UUID.randomUUID();

    record IdCount(UUID getId, long getCount) implements IdCountProjection {}
    record SubCount(UUID getTaskId, long getTotal, long getDone) implements SubtaskCountProjection {}

    private Task task(String status, UUID sprintId) {
        return Task.builder().id(UUID.randomUUID()).projectId(projectId).sprintId(sprintId)
                .title("T-" + status).status(status).priority("MEDIUM").build();
    }

    private User user() {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setFullName("U");
        u.setEmail(u.getId() + "@x.vn");
        return u;
    }

    private TaskAssignee assignee(Task t, User u) {
        return TaskAssignee.builder().task(t).user(u).build();
    }

    @Test
    void toTaskResponses_BatchesQueries() {
        UUID sprintId = UUID.randomUUID();
        Task t1 = task("TODO", sprintId);
        Task t2 = task("IN_PROGRESS", sprintId);
        Task t3 = task("TODO", null);
        Sprint sprint = Sprint.builder().name("Sprint 1").build();
        sprint.setId(sprintId);

        when(taskAssigneeRepository.findByTaskIdInWithUser(anyCollection()))
                .thenReturn(List.of(assignee(t1, user()), assignee(t2, user())));
        when(sprintRepository.findAllById(anyCollection())).thenReturn(List.of(sprint));
        when(subtaskRepository.countTotalAndDoneByTaskIdIn(anyCollection()))
                .thenReturn(List.of(new SubCount(t1.getId(), 4, 1)));
        when(taskDependencyRepository.countByTaskIdIn(anyCollection()))
                .thenReturn(List.of(new IdCount(t2.getId(), 2)));

        List<TaskResponse> res = taskService.toTaskResponses(List.of(t1, t2, t3));

        assertEquals(List.of(t1.getId(), t2.getId(), t3.getId()), res.stream().map(TaskResponse::getId).toList());
        assertEquals(4, res.get(0).getTotalSubtasks());
        assertEquals(1, res.get(0).getDoneSubtasks());
        assertEquals(2, res.get(1).getDependencyCount());
        assertEquals("Sprint 1", res.get(0).getSprintName());
        assertEquals("Sprint 1", res.get(1).getSprintName());
        assertNull(res.get(2).getSprintName());

        verify(taskAssigneeRepository, times(1)).findByTaskIdInWithUser(anyCollection());
        verify(projectMemberRepository, times(1)).findActiveUserIdsByProjectId(projectId);
        verify(sprintRepository, times(1)).findAllById(anyCollection());
        verify(taskAssigneeRepository, never()).findByTaskIdWithUser(any());
        verify(subtaskRepository, never()).countByTaskId(any());
        verify(subtaskRepository, never()).countByTaskIdAndStatus(any(), any());
        verify(taskDependencyRepository, never()).findByTaskIdWithDependsOnTask(any());
        verify(projectMemberRepository, never()).existsByProjectIdAndUserIdAndStatus(any(), any(), any(ProjectMemberStatus.class));
        verify(sprintRepository, never()).findById(any());
    }

    @Test
    void toTaskResponses_HidesRemovedAssigneeExceptDone() {
        Task todo = task("TODO", null);
        Task done = task("DONE", null);
        User u1 = user();
        User u2 = user();
        when(taskAssigneeRepository.findByTaskIdInWithUser(anyCollection())).thenReturn(List.of(
                assignee(todo, u1), assignee(todo, u2), assignee(done, u2)));
        when(projectMemberRepository.findActiveUserIdsByProjectId(projectId)).thenReturn(Set.of(u1.getId()));

        List<TaskResponse> res = taskService.toTaskResponses(List.of(todo, done));

        assertEquals(List.of(u1.getId()), res.get(0).getAssignees().stream().map(a -> a.getUserId()).toList());
        assertEquals(List.of(u2.getId()), res.get(1).getAssignees().stream().map(a -> a.getUserId()).toList());
    }

    @Test
    void toTaskResponses_EmptyList_NoQueries() {
        assertTrue(taskService.toTaskResponses(List.of()).isEmpty());
        verifyNoInteractions(taskAssigneeRepository, subtaskRepository, taskDependencyRepository,
                sprintRepository, projectMemberRepository);
    }

    @Test
    void toTaskResponses_TaskWithoutCounts_Zero() {
        Task t = task("TODO", null);

        TaskResponse r = taskService.toTaskResponses(List.of(t)).get(0);

        assertEquals(0, r.getTotalSubtasks());
        assertEquals(0, r.getDoneSubtasks());
        assertEquals(0, r.getDependencyCount());
        assertTrue(r.getAssignees().isEmpty());
        verify(sprintRepository, never()).findAllById(anyCollection());
    }
}
