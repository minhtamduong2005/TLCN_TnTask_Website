package com.tntask.modules.activitylog.service;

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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityLogServiceImpl implements ActivityLogService {

    private final ActivityLogRepository activityLogRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectSecurityService projectSecurityService;

    @Override
    @Async("activityLogExecutor")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(UUID userId, UUID projectId, ActivityAction action, String resourceType, UUID resourceId, String resourceName, String description) {
        try {
            if (userId == null || projectId == null || action == null) {
                log.warn("Cannot record activity log: missing mandatory identifiers (userId={}, projectId={}, action={})", userId, projectId, action);
                return;
            }

            User user = userRepository.findById(userId).orElse(null);
            if (user == null) {
                log.warn("Cannot record activity log: User {} not found", userId);
                return;
            }

            ActivityLog activityLog = ActivityLog.builder()
                    .user(user)
                    .projectId(projectId)
                    .action(action)
                    .resourceType(resourceType != null ? resourceType : "UNKNOWN")
                    .resourceId(resourceId != null ? resourceId : projectId)
                    .resourceName(resourceName)
                    .description(description)
                    .build();

            activityLogRepository.save(activityLog);
        } catch (Exception e) {
            log.error("Failed to asynchronously record activity log for project {}: {}", projectId, e.getMessage(), e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ActivityLogPageResponse getProjectLogs(UUID projectId, UUID currentUserId, ActivityAction action, UUID userId, String resourceType, Instant fromTime, Instant toTime, Pageable pageable) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        Page<ActivityLog> logPage = activityLogRepository.findProjectLogs(projectId, action, userId, resourceType, fromTime, toTime, pageable);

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
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy dự án với id: " + projectId));
    }
}
