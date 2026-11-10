package com.tntask.modules.task.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.service.ProjectSecurityService;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private SubtaskRepository subtaskRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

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
}
