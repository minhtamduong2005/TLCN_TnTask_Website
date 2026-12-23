package com.tntask.modules.task.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.task.dto.CreateSubtaskRequest;
import com.tntask.modules.task.dto.UpdateTaskRequest;
import com.tntask.modules.task.dto.UpdateTaskStatusRequest;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.dto.UpdateSubtaskRequest;
import com.tntask.modules.task.entity.Subtask;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.repository.SubtaskRepository;
import com.tntask.modules.task.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private SubtaskRepository subtaskRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @Mock
    private TaskAssigneeRepository taskAssigneeRepository;

    @InjectMocks
    private TaskService taskService;

    private final UUID userId = UUID.randomUUID();

    @Test
    void getTaskDetail_DeletedWorkspace_NotFound() {
        UUID taskId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        Task task = Task.builder().id(taskId).projectId(projectId).title("T").build();
        when(taskRepository.findByIdAndDeletedAtIsNull(taskId)).thenReturn(Optional.of(task));
        when(projectSecurityService.getAccessibleProject(projectId))
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));

        AppException ex = assertThrows(AppException.class, () -> taskService.getTaskDetail(taskId, userId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(projectSecurityService, never()).requireProjectMember(any(), any());
    }

    @Test
    void updateSubtask_ParentTaskDeleted_NotFound() {
        UUID subtaskId = UUID.randomUUID();
        Task task = Task.builder().id(UUID.randomUUID()).projectId(UUID.randomUUID()).title("T")
                .deletedAt(Instant.now()).build();
        Subtask subtask = Subtask.builder().task(task).title("S").build();
        subtask.setId(subtaskId);
        when(subtaskRepository.findById(subtaskId)).thenReturn(Optional.of(subtask));

        AppException ex = assertThrows(AppException.class,
                () -> taskService.updateSubtask(subtaskId, userId, new UpdateSubtaskRequest()));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(subtaskRepository, never()).save(any());
    }

    // ===== #17: assignee đã bị loại khỏi project không còn quyền =====

    private Task stubTaskOfRemovedAssignee(String status) {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        Task task = Task.builder().id(UUID.randomUUID()).projectId(projectId).title("T").status(status).build();
        lenient().when(taskRepository.findByIdAndDeletedAtIsNull(task.getId())).thenReturn(Optional.of(task));
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        lenient().when(taskAssigneeRepository.existsByTaskIdAndUserId(task.getId(), userId)).thenReturn(true);
        doThrow(new AppException("Bạn không có quyền truy cập vào Dự án này", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(project, userId);
        return task;
    }

    private Subtask stubSubtaskOfRemovedAssignee() {
        Task task = stubTaskOfRemovedAssignee("DONE");
        Subtask subtask = Subtask.builder().task(task).title("S").status("DONE")
                .assignee(com.tntask.modules.auth.entity.User.builder().build()).build();
        subtask.getAssignee().setId(userId);
        subtask.setId(UUID.randomUUID());
        when(subtaskRepository.findById(subtask.getId())).thenReturn(Optional.of(subtask));
        return subtask;
    }

    @Test
    void updateTask_RemovedAssignee_Forbidden() {
        Task task = stubTaskOfRemovedAssignee("DONE");
        UpdateTaskRequest req = new UpdateTaskRequest();
        req.setTitle("Sửa");

        AppException ex = assertThrows(AppException.class, () -> taskService.updateTask(task.getId(), userId, req));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void updateTaskStatus_RemovedAssigneeOnDoneTask_Forbidden() {
        Task task = stubTaskOfRemovedAssignee("DONE");
        UpdateTaskStatusRequest req = new UpdateTaskStatusRequest();
        req.setStatus("TODO");

        AppException ex = assertThrows(AppException.class, () -> taskService.updateTaskStatus(task.getId(), userId, req));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    // ===== #8: tạm khóa / lưu trữ =====

    @Test
    void updateTaskStatus_NotWritable_RejectedBeforeSave() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        Task task = Task.builder().id(UUID.randomUUID()).projectId(projectId).title("T").status("TODO").build();
        when(taskRepository.findByIdAndDeletedAtIsNull(task.getId())).thenReturn(Optional.of(task));
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doThrow(new AppException("x", HttpStatus.FORBIDDEN)).when(projectSecurityService).requireWritable(project);
        UpdateTaskStatusRequest req = new UpdateTaskStatusRequest();
        req.setStatus("DONE");

        AppException ex = assertThrows(AppException.class, () -> taskService.updateTaskStatus(task.getId(), userId, req));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void createSubtask_RemovedAssignee_Forbidden() {
        Task task = stubTaskOfRemovedAssignee("DONE");
        CreateSubtaskRequest req = new CreateSubtaskRequest();
        req.setTitle("S");

        AppException ex = assertThrows(AppException.class, () -> taskService.createSubtask(task.getId(), userId, req));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(subtaskRepository, never()).save(any());
    }

    @Test
    void updateSubtask_RemovedSubtaskAssignee_Forbidden() {
        Subtask subtask = stubSubtaskOfRemovedAssignee();
        UpdateSubtaskRequest req = new UpdateSubtaskRequest();
        req.setStatus("TODO");

        AppException ex = assertThrows(AppException.class, () -> taskService.updateSubtask(subtask.getId(), userId, req));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(subtaskRepository, never()).save(any());
    }

    @Test
    void deleteSubtask_RemovedAssignee_Forbidden() {
        Subtask subtask = stubSubtaskOfRemovedAssignee();

        AppException ex = assertThrows(AppException.class, () -> taskService.deleteSubtask(subtask.getId(), userId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(subtaskRepository, never()).delete(any());
    }

    // ===== #113: sự kiện Kanban chỉ phát sau commit =====

    @Test
    void broadcastTaskEvent_RolledBack_DoesNotSend() {
        org.springframework.messaging.simp.SimpMessagingTemplate template =
                mock(org.springframework.messaging.simp.SimpMessagingTemplate.class);
        org.springframework.test.util.ReflectionTestUtils.setField(taskService, "messagingTemplate", template);
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            taskService.broadcastTaskEvent(taskEvent());

            verify(template, never()).convertAndSend(anyString(), any(Object.class));
            org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations().forEach(
                    s -> s.afterCompletion(org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK));
            verify(template, never()).convertAndSend(anyString(), any(Object.class));
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void broadcastTaskEvent_Committed_SendsAfterCommitOnly() {
        org.springframework.messaging.simp.SimpMessagingTemplate template =
                mock(org.springframework.messaging.simp.SimpMessagingTemplate.class);
        org.springframework.test.util.ReflectionTestUtils.setField(taskService, "messagingTemplate", template);
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            com.tntask.modules.task.dto.TaskWebSocketEvent event = taskEvent();
            taskService.broadcastTaskEvent(event);

            verify(template, never()).convertAndSend(anyString(), any(Object.class));
            org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations().forEach(
                    org.springframework.transaction.support.TransactionSynchronization::afterCommit);
            verify(template).convertAndSend("/topic/projects/" + event.getProjectId() + "/tasks", event);
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private com.tntask.modules.task.dto.TaskWebSocketEvent taskEvent() {
        return com.tntask.modules.task.dto.TaskWebSocketEvent.builder()
                .eventType(com.tntask.modules.task.dto.TaskWebSocketEvent.EventType.TASK_UPDATED)
                .projectId(UUID.randomUUID())
                .taskId(UUID.randomUUID())
                .build();
    }
}
