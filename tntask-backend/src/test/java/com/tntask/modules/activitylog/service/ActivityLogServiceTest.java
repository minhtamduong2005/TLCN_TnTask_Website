package com.tntask.modules.activitylog.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.activitylog.dto.ActivityLogPageResponse;
import com.tntask.modules.activitylog.dto.ActivityLogResponse;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.entity.ActivityLog;
import com.tntask.modules.activitylog.repository.ActivityLogRepository;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivityLogServiceTest {

    @Mock
    private ActivityLogRepository activityLogRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @Mock
    private ActivityLogWriter activityLogWriter;

    private ActivityLogServiceImpl activityLogService;

    private UUID projectId;
    private UUID userId;
    private Project project;
    private User user;

    @AfterEach
    void clearSync() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @BeforeEach
    void setUp() {
        // Executor chạy đồng bộ để kiểm tra trong cùng luồng
        activityLogService = new ActivityLogServiceImpl(activityLogRepository, projectSecurityService,
                activityLogWriter, Runnable::run);
        projectId = UUID.randomUUID();
        userId = UUID.randomUUID();

        project = Project.builder()
                .name("TnTask System")
                .build();
        project.setId(projectId);

        user = User.builder()
                .email("user@tntask.com")
                .fullName("Nguyễn Văn A")
                .build();
        user.setId(userId);
    }

    @Test
    @DisplayName("log() - Chỉ ghi sau commit, đúng 7 trường")
    void log_WritesAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();
        UUID taskId = UUID.randomUUID();
        activityLogService.log(userId, projectId, ActivityAction.TASK_CREATED, "TASK", taskId, "Lập trình", "Tạo task");

        verifyNoInteractions(activityLogWriter);
        commitSynchronizations();

        verify(activityLogWriter).write(new ActivityLogCommand(
                userId, projectId, ActivityAction.TASK_CREATED, "TASK", taskId, "Lập trình", "Tạo task"));
    }

    @Test
    @DisplayName("log() - Rollback thì không ghi")
    void log_RollbackDoesNotWrite() {
        TransactionSynchronizationManager.initSynchronization();
        activityLogService.log(userId, projectId, ActivityAction.TASK_CREATED, "TASK", UUID.randomUUID(), "T", "D");

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verifyNoInteractions(activityLogWriter);
    }

    @Test
    @DisplayName("log() - Executor từ chối thì không ném về nơi gọi")
    void log_ExecutorRejects_DoesNotThrow() {
        ActivityLogServiceImpl rejecting = new ActivityLogServiceImpl(activityLogRepository, projectSecurityService,
                activityLogWriter, command -> { throw new TaskRejectedException("đầy"); });

        assertThatCode(() -> rejecting.log(userId, projectId, ActivityAction.TASK_CREATED, "TASK", null, "T", "D"))
                .doesNotThrowAnyException();
        verifyNoInteractions(activityLogWriter);
    }

    private static void commitSynchronizations() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    @Test
    @DisplayName("getProjectLogs() - Lấy danh sách nhật ký phân trang thành công")
    void testGetProjectLogs_Success() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doNothing().when(projectSecurityService).requireProjectMember(project, userId);

        ActivityLog logItem = ActivityLog.builder()
                .id(UUID.randomUUID())
                .projectId(projectId)
                .user(user)
                .action(ActivityAction.TASK_STATUS_CHANGED)
                .timestamp(Instant.now())
                .resourceType("TASK")
                .resourceId(UUID.randomUUID())
                .resourceName("Viết API")
                .description("Chuyển trạng thái sang DONE")
                .build();

        PageRequest pageRequest = PageRequest.of(0, 10);
        Page<ActivityLog> page = new PageImpl<>(List.of(logItem), pageRequest, 1);

        when(activityLogRepository.findAll(any(Specification.class), eq(pageRequest)))
                .thenReturn(page);

        ActivityLogPageResponse response = activityLogService.getProjectLogs(
                projectId, userId, ActivityAction.TASK_STATUS_CHANGED, null, null, null, null, pageRequest
        );

        assertThat(response.getItems()).hasSize(1);
        ActivityLogResponse item = response.getItems().get(0);
        assertThat(item.getAction()).isEqualTo(ActivityAction.TASK_STATUS_CHANGED);
        assertThat(item.getUserName()).isEqualTo("Nguyễn Văn A");
        assertThat(item.getResourceName()).isEqualTo("Viết API");
        assertThat(response.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("getProjectLogs() - Ném lỗi FORBIDDEN nếu không phải thành viên dự án")
    void testGetProjectLogs_NotMember_ThrowsException() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doThrow(new AppException("Bạn không có quyền truy cập dự án này", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(project, userId);

        PageRequest pageRequest = PageRequest.of(0, 10);

        assertThatThrownBy(() -> activityLogService.getProjectLogs(
                projectId, userId, null, null, null, null, null, pageRequest
        )).isInstanceOf(AppException.class)
                .hasMessageContaining("Bạn không có quyền truy cập dự án này");
    }

    @Test
    @DisplayName("getTaskLogs() - Lấy lịch sử thao tác của riêng một Task")
    void testGetTaskLogs_Success() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doNothing().when(projectSecurityService).requireProjectMember(project, userId);

        UUID taskId = UUID.randomUUID();
        ActivityLog logItem = ActivityLog.builder()
                .id(UUID.randomUUID())
                .projectId(projectId)
                .user(user)
                .action(ActivityAction.TASK_UPDATED)
                .timestamp(Instant.now())
                .resourceType("TASK")
                .resourceId(taskId)
                .resourceName("Thiết kế giao diện")
                .description("Cập nhật mô tả công việc")
                .build();

        when(activityLogRepository.findByProjectIdAndResourceIdOrderByTimestampDesc(projectId, taskId))
                .thenReturn(List.of(logItem));

        List<ActivityLogResponse> response = activityLogService.getTaskLogs(projectId, taskId, userId);

        assertThat(response).hasSize(1);
        assertThat(response.get(0).getResourceId()).isEqualTo(taskId);
        assertThat(response.get(0).getDescription()).isEqualTo("Cập nhật mô tả công việc");
    }

    @Test
    @DisplayName("Phiên 2 (#43): getProjectLogs() - project đã xóa trả 404")
    void getProjectLogs_DeletedProject_NotFound() {
        when(projectSecurityService.getAccessibleProject(projectId))
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> activityLogService.getProjectLogs(
                projectId, userId, null, null, null, null, null, PageRequest.of(0, 10)
        )).isInstanceOf(AppException.class)
                .hasMessageContaining("đã bị xóa");
        verify(projectSecurityService, never()).requireProjectMember(any(), any());
    }
}
