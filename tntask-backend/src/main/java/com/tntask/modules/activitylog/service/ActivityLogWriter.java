package com.tntask.modules.activitylog.service;

import com.tntask.modules.activitylog.entity.ActivityLog;
import com.tntask.modules.activitylog.repository.ActivityLogRepository;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ghi một dòng nhật ký trong giao dịch riêng. Chỉ được gọi sau khi giao dịch nghiệp vụ đã commit (#44).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActivityLogWriter {

    private final ActivityLogRepository activityLogRepository;
    private final UserRepository userRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(ActivityLogCommand cmd) {
        try {
            if (cmd.userId() == null || cmd.projectId() == null || cmd.action() == null) {
                log.warn("Cannot record activity log: missing mandatory identifiers (userId={}, projectId={}, action={})",
                        cmd.userId(), cmd.projectId(), cmd.action());
                return;
            }

            User user = userRepository.findById(cmd.userId()).orElse(null);
            if (user == null) {
                log.warn("Cannot record activity log: User {} not found", cmd.userId());
                return;
            }

            activityLogRepository.save(ActivityLog.builder()
                    .user(user)
                    .projectId(cmd.projectId())
                    .action(cmd.action())
                    .resourceType(cmd.resourceType() != null ? cmd.resourceType() : "UNKNOWN")
                    .resourceId(cmd.resourceId() != null ? cmd.resourceId() : cmd.projectId())
                    .resourceName(cmd.resourceName())
                    .description(cmd.description())
                    .build());
        } catch (Exception e) {
            log.error("Failed to record activity log for project {}: {}", cmd.projectId(), e.getMessage(), e);
        }
    }
}
