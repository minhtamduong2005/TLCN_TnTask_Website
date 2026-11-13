package com.tntask.modules.task.scheduler;

import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.service.EmailService;
import com.tntask.modules.notification.repository.NotificationRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.entity.TaskAssignee;
import com.tntask.modules.task.entity.TaskAssigneeId;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskDeadlineSchedulerTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskAssigneeRepository taskAssigneeRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @InjectMocks
    private TaskDeadlineScheduler taskDeadlineScheduler;

    private UUID projectId;
    private UUID taskId;
    private UUID userId;
    private Project testProject;
    private Task testTask;
    private User testUser;
    private TaskAssignee testAssignee;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(taskDeadlineScheduler, "frontendUrl", "http://localhost:3000");
        ReflectionTestUtils.setField(taskDeadlineScheduler, "reminderEnabled", true);
        ReflectionTestUtils.setField(taskDeadlineScheduler, "hoursAhead", 24);
        ReflectionTestUtils.setField(taskDeadlineScheduler, "cooldownHours", 24);

        projectId = UUID.randomUUID();
        taskId = UUID.randomUUID();
        userId = UUID.randomUUID();

        testProject = Project.builder()
                .name("Dự án TnTask")
                .build();
        testProject.setId(projectId);

        testTask = Task.builder()
                .id(taskId)
                .projectId(projectId)
                .title("Tích hợp API Notification")
                .status("IN_PROGRESS")
                .priority("HIGH")
                .deadline(LocalDate.now().plusDays(1))
                .build();

        testUser = User.builder()
                .fullName("Dương Minh Tâm")
                .email("duongminhtam@example.com")
                .build();
        testUser.setId(userId);

        testAssignee = TaskAssignee.builder()
                .id(new TaskAssigneeId(taskId, userId))
                .task(testTask)
                .user(testUser)
                .build();

        // Phiên 3 (#19): assignee mặc định còn là thành viên project
        lenient().when(projectSecurityService.getCurrentUserRole(testProject, userId)).thenReturn(ProjectRole.PROJECT_MEMBER);
    }

    @Test
    @DisplayName("Quét task sắp đến hạn (còn 24h): Gửi thành công thông báo In-App và Email")
    void testScanAndRemindApproachingDeadlines_SendsNotificationAndEmail() {
        when(taskRepository.findTasksApproachingDeadline(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(testTask));
        when(projectRepository.findAccessibleById(projectId)).thenReturn(Optional.of(testProject));
        when(taskAssigneeRepository.findByTaskIdWithUser(taskId)).thenReturn(List.of(testAssignee));
        when(notificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter(eq(userId), eq("TASK_DEADLINE_APPROACHING"), eq(taskId), any(Instant.class)))
                .thenReturn(false);

        taskDeadlineScheduler.scanAndRemindApproachingDeadlines();

        verify(notificationService, times(1)).createNotification(
                eq(userId),
                eq("TASK_DEADLINE_APPROACHING"),
                contains("Hạn chót công việc sắp tới"),
                contains("Tích hợp API Notification"),
                eq("TASK"),
                eq(taskId)
        );

        verify(emailService, times(1)).sendTaskDeadlineReminderEmail(
                eq("duongminhtam@example.com"),
                eq("Dương Minh Tâm"),
                eq("Tích hợp API Notification"),
                anyString(),
                anyString(),
                eq("HIGH"),
                contains("/workspace/projects/" + projectId)
        );
    }

    @Test
    @DisplayName("Quét task sắp đến hạn: Đã gửi thông báo trong 24h qua thì bỏ qua để tránh spam")
    void testScanAndRemindApproachingDeadlines_AlreadyReminded_Skips() {
        when(taskRepository.findTasksApproachingDeadline(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(testTask));
        when(projectRepository.findAccessibleById(projectId)).thenReturn(Optional.of(testProject));
        when(taskAssigneeRepository.findByTaskIdWithUser(taskId)).thenReturn(List.of(testAssignee));
        when(notificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter(eq(userId), eq("TASK_DEADLINE_APPROACHING"), eq(taskId), any(Instant.class)))
                .thenReturn(true);

        taskDeadlineScheduler.scanAndRemindApproachingDeadlines();

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
        verify(emailService, never()).sendTaskDeadlineReminderEmail(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Không có task nào sắp đến hạn: Không gửi bất kỳ thông báo hay email nào")
    void testScanAndRemindApproachingDeadlines_NoUrgentTasks_DoesNothing() {
        when(taskRepository.findTasksApproachingDeadline(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());

        taskDeadlineScheduler.scanAndRemindApproachingDeadlines();

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
        verify(emailService, never()).sendTaskDeadlineReminderEmail(any(), any(), any(), any(), any(), any(), any());
    }

    // ===== Phiên 3 (#19) =====

    @Test
    void scan_AssigneeNoLongerMember_NotReminded() {
        when(taskRepository.findTasksApproachingDeadline(any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of(testTask));
        when(projectRepository.findAccessibleById(projectId)).thenReturn(Optional.of(testProject));
        when(taskAssigneeRepository.findByTaskIdWithUser(taskId)).thenReturn(List.of(testAssignee));
        when(projectSecurityService.getCurrentUserRole(testProject, userId)).thenReturn(null);
        lenient().when(notificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter(any(), any(), any(), any())).thenReturn(false);

        taskDeadlineScheduler.scanAndRemindApproachingDeadlines();

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
        verify(emailService, never()).sendTaskDeadlineReminderEmail(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void scan_ProjectInaccessible_Skipped() {
        when(taskRepository.findTasksApproachingDeadline(any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of(testTask));
        when(projectRepository.findAccessibleById(projectId)).thenReturn(Optional.empty());
        lenient().when(projectRepository.findById(projectId)).thenReturn(Optional.of(testProject));
        lenient().when(taskAssigneeRepository.findByTaskIdWithUser(taskId)).thenReturn(List.of(testAssignee));
        lenient().when(notificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter(any(), any(), any(), any())).thenReturn(false);

        taskDeadlineScheduler.scanAndRemindApproachingDeadlines();

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
    }

    @Test
    void scan_WorkspaceOwnerAssignee_Reminded() {
        when(taskRepository.findTasksApproachingDeadline(any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of(testTask));
        when(projectRepository.findAccessibleById(projectId)).thenReturn(Optional.of(testProject));
        when(taskAssigneeRepository.findByTaskIdWithUser(taskId)).thenReturn(List.of(testAssignee));
        when(projectSecurityService.getCurrentUserRole(testProject, userId)).thenReturn(ProjectRole.PROJECT_MANAGER);
        when(notificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter(any(), any(), any(), any())).thenReturn(false);

        taskDeadlineScheduler.scanAndRemindApproachingDeadlines();

        verify(notificationService, times(1)).createNotification(eq(userId), eq("TASK_DEADLINE_APPROACHING"), any(), any(), eq("TASK"), eq(taskId));
    }
}
