package com.tntask.modules.activitylog.service;

import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.entity.ActivityLog;
import com.tntask.modules.activitylog.repository.ActivityLogRepository;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivityLogWriterTest {

    @Mock
    private ActivityLogRepository activityLogRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private ActivityLogWriter writer;

    private final UUID userId = UUID.randomUUID();
    private final UUID projectId = UUID.randomUUID();

    @Test
    void write_Success() {
        User user = User.builder().email("a@tntask.com").fullName("A").build();
        user.setId(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        UUID taskId = UUID.randomUUID();

        writer.write(new ActivityLogCommand(userId, projectId, ActivityAction.TASK_CREATED, "TASK", taskId, "Lập trình", "Tạo task"));

        ArgumentCaptor<ActivityLog> captor = ArgumentCaptor.forClass(ActivityLog.class);
        verify(activityLogRepository).save(captor.capture());
        ActivityLog saved = captor.getValue();
        assertThat(saved.getProjectId()).isEqualTo(projectId);
        assertThat(saved.getUser().getId()).isEqualTo(userId);
        assertThat(saved.getAction()).isEqualTo(ActivityAction.TASK_CREATED);
        assertThat(saved.getResourceType()).isEqualTo("TASK");
        assertThat(saved.getResourceId()).isEqualTo(taskId);
        assertThat(saved.getResourceName()).isEqualTo("Lập trình");
        assertThat(saved.getDescription()).isEqualTo("Tạo task");
    }

    @Test
    void write_UserNotFound_DoesNotSave() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());
        writer.write(new ActivityLogCommand(userId, projectId, ActivityAction.TASK_CREATED, "TASK", UUID.randomUUID(), "T", "D"));
        verify(activityLogRepository, never()).save(any());
    }

    @Test
    void write_MissingIdentifiers_DoesNotSave() {
        writer.write(new ActivityLogCommand(null, projectId, ActivityAction.TASK_CREATED, "TASK", null, "T", "D"));
        writer.write(new ActivityLogCommand(userId, null, ActivityAction.TASK_CREATED, "TASK", null, "T", "D"));
        writer.write(new ActivityLogCommand(userId, projectId, null, "TASK", null, "T", "D"));
        verify(activityLogRepository, never()).save(any());
    }

    @Test
    void write_RepositoryThrows_Swallowed() {
        User user = User.builder().email("a@tntask.com").fullName("A").build();
        user.setId(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(activityLogRepository.save(any())).thenThrow(new RuntimeException("db"));
        assertThatCode(() -> writer.write(new ActivityLogCommand(userId, projectId, ActivityAction.TASK_CREATED, null, null, "T", "D")))
                .doesNotThrowAnyException();
    }
}
