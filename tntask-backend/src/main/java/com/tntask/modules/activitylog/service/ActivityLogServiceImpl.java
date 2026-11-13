package com.tntask.modules.activitylog.service;

import com.tntask.modules.activitylog.dto.ActivityLogPageResponse;
import com.tntask.modules.activitylog.dto.ActivityLogResponse;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.entity.ActivityLog;
import com.tntask.common.tx.AfterCommit;
import com.tntask.modules.activitylog.repository.ActivityLogRepository;
import com.tntask.modules.activitylog.repository.ActivityLogSpecifications;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ActivityLogServiceImpl implements ActivityLogService {

    private final ActivityLogRepository activityLogRepository;
    private final ProjectSecurityService projectSecurityService;
    private final ActivityLogWriter activityLogWriter;
    private final Executor activityLogExecutor;

    public ActivityLogServiceImpl(ActivityLogRepository activityLogRepository,
                                  ProjectSecurityService projectSecurityService,
                                  ActivityLogWriter activityLogWriter,
                                  @Qualifier("activityLogExecutor") Executor activityLogExecutor) {
        this.activityLogRepository = activityLogRepository;
        this.projectSecurityService = projectSecurityService;
        this.activityLogWriter = activityLogWriter;
        this.activityLogExecutor = activityLogExecutor;
    }

    /**
     * #44: không ghi ngay — chỉ sau khi giao dịch của nơi gọi commit mới đẩy sang executor.
     * Rollback thì không có log; executor đầy thì CallerRunsPolicy ghi trên luồng gọi (đã sau commit).
     */
    @Override
    public void log(UUID userId, UUID projectId, ActivityAction action, String resourceType, UUID resourceId, String resourceName, String description) {
        ActivityLogCommand command = new ActivityLogCommand(userId, projectId, action, resourceType, resourceId, resourceName, description);
        AfterCommit.run(() -> {
            try {
                activityLogExecutor.execute(() -> activityLogWriter.write(command));
            } catch (RejectedExecutionException e) {
                log.warn("Bỏ qua nhật ký {} của project {}: executor từ chối ({})", action, projectId, e.getMessage());
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public ActivityLogPageResponse getProjectLogs(UUID projectId, UUID currentUserId, ActivityAction action, UUID userId, String resourceType, Instant fromTime, Instant toTime, Pageable pageable) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        Page<ActivityLog> logPage = activityLogRepository.findAll(
                ActivityLogSpecifications.projectLogs(projectId, action, userId, resourceType, fromTime, toTime), pageable);

        List<ActivityLogResponse> items = logPage.getContent().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        return ActivityLogPageResponse.builder()
                .items(items)
                .page(logPage.getNumber())
                .size(logPage.getSize())
                .totalElements(logPage.getTotalElements())
                .totalPages(logPage.getTotalPages())
                .hasNext(logPage.hasNext())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActivityLogResponse> getTaskLogs(UUID projectId, UUID taskId, UUID currentUserId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        List<ActivityLog> logs = activityLogRepository.findByProjectIdAndResourceIdOrderByTimestampDesc(projectId, taskId);

        return logs.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private ActivityLogResponse mapToResponse(ActivityLog log) {
        User user = log.getUser();
        return ActivityLogResponse.builder()
                .id(log.getId())
                .projectId(log.getProjectId())
                .action(log.getAction())
                .timestamp(log.getTimestamp())
                .resourceType(log.getResourceType())
                .resourceId(log.getResourceId())
                .resourceName(log.getResourceName())
                .description(log.getDescription())
                .userId(user != null ? user.getId() : null)
                .userName(user != null ? user.getFullName() : "Hệ thống")
                .userEmail(user != null ? user.getEmail() : null)
                .userAvatar(user != null ? user.getAvatarUrl() : null)
                .build();
    }

    private Project getProjectOrThrow(UUID projectId) {
        return projectSecurityService.getAccessibleProject(projectId);
    }
}
