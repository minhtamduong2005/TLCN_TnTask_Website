package com.tntask.modules.task.scheduler;

import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.service.EmailService;
import com.tntask.modules.notification.repository.NotificationRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.entity.TaskAssignee;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;
import java.util.UUID;
import java.util.Set;
import java.util.Map;
import java.util.HashMap;

/**
 * TaskDeadlineScheduler — Tự động quét và gửi cảnh báo hạn chót (Deadline) trước 24 giờ (SRS Mục 3.10, FR-NOTI-01).
 * Hỗ trợ đồng thời 2 kênh: Thông báo In-App (WebSocket) và Email thông báo qua SMTP.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaskDeadlineScheduler {

    private final TaskRepository taskRepository;
    private final TaskAssigneeRepository taskAssigneeRepository;
    private final ProjectRepository projectRepository;
    private final ProjectSecurityService projectSecurityService;
    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final EmailService emailService;

    @Value("${app.frontend.url:http://localhost:3000}")
    private String frontendUrl;

    @Value("${app.scheduling.deadline-reminder.enabled:true}")
    private boolean reminderEnabled;

    @Value("${app.scheduling.deadline-reminder.hours-ahead:24}")
    private int hoursAhead;

    @Value("${app.scheduling.deadline-reminder.cooldown-hours:24}")
    private int cooldownHours;

    /** #79: chỉ báo quá hạn cho task có hạn chót trong N ngày gần đây, để lần chạy đầu không báo hàng loạt task cũ. */
    @Value("${app.scheduling.deadline-reminder.overdue-lookback-days:2}")
    private int overdueLookbackDays = 2;

    /** Mỗi thông báo quá hạn chạy trong một giao dịch REQUIRES_NEW (#79). */
    @org.springframework.beans.factory.annotation.Autowired
    private PlatformTransactionManager txManager;

    /**
     * Chạy định kỳ để kiểm tra các task sắp đến hạn chót trong vòng 24 giờ.
     * Mặc định quét mỗi 1 tiếng ("0 0 * * * *").
     */
    // readOnly làm Hibernate không flush thông báo do createNotification lưu (tham gia giao dịch này)
    @Scheduled(cron = "${app.scheduling.deadline-reminder.cron:0 0 * * * *}")
    @Transactional
    public void scanAndRemindApproachingDeadlines() {
        if (!reminderEnabled) {
            log.debug("[DeadlineScheduler] Bộ quét hạn chót công việc đang tắt (disabled).");
            return;
        }

        log.info("[DeadlineScheduler] Bắt đầu quét các công việc sắp đến hạn chót trong vòng {} giờ...", hoursAhead);
        try {
            LocalDate today = LocalDate.now();
            int daysAhead = Math.max(1, (int) Math.ceil(hoursAhead / 24.0));
            LocalDate endDate = today.plusDays(daysAhead);

            List<Task> urgentTasks = taskRepository.findTasksApproachingDeadline(today, endDate);
            if (urgentTasks.isEmpty()) {
                log.info("[DeadlineScheduler] Không có công việc nào sắp đến hạn chót cần nhắc nhở.");
                return;
            }

            int remindedCount = 0;
            Instant cooldownThreshold = Instant.now().minus(cooldownHours, ChronoUnit.HOURS);

            // #58: query trên đã lọc project/workspace còn dùng được (#19); nạp project và assignee theo lô
            Map<UUID, Project> projects = new HashMap<>();
            for (Project p : projectRepository.findAllById(urgentTasks.stream().map(Task::getProjectId).collect(Collectors.toSet()))) {
                projects.put(p.getId(), p);
            }
            Map<UUID, List<TaskAssignee>> assigneesByTask = taskAssigneeRepository
                    .findByTaskIdInWithUser(urgentTasks.stream().map(Task::getId).toList())
                    .stream()
                    .collect(Collectors.groupingBy(ta -> ta.getTask().getId()));
            Map<UUID, Set<UUID>> accessByProject = new HashMap<>();

            for (Task task : urgentTasks) {
                Project project = projects.get(task.getProjectId());
                if (project == null) {
                    continue;
                }
                String projectName = project.getName();

                List<TaskAssignee> assignees = assigneesByTask.getOrDefault(task.getId(), List.of());
                for (TaskAssignee ta : assignees) {
                    User user = ta.getUser();
                    if (user == null || user.getId() == null) {
                        continue;
                    }
                    // #46: không nhắc tài khoản bị khóa
                    if (user.getStatus() == com.tntask.modules.auth.entity.UserStatus.LOCKED) {
                        continue;
                    }
                    // #19: không nhắc người không còn là thành viên project (Workspace OWNER vẫn được tính)
                    Set<UUID> allowed = accessByProject.computeIfAbsent(project.getId(),
                            id -> projectSecurityService.getUserIdsWithProjectAccess(project));
                    if (!allowed.contains(user.getId())) {
                        continue;
                    }

                    // Kiểm tra xem đã gửi thông báo loại TASK_DEADLINE_APPROACHING cho user đối với task này trong 24h qua chưa
                    boolean alreadyNotified = notificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter(
                            user.getId(), "TASK_DEADLINE_APPROACHING", task.getId(), cooldownThreshold
                    );

                    if (!alreadyNotified) {
                        // 1. Tạo thông báo thời gian thực In-App (WebSocket)
                        String title = "Hạn chót công việc sắp tới (còn ~" + hoursAhead + "h)";
                        String content = "Công việc: \"" + task.getTitle() + "\" thuộc dự án \"" + projectName + "\" sẽ đến hạn vào " + task.getDeadline() + ". Vui lòng kiểm tra và hoàn thành sớm!";
                        notificationService.createNotification(
                                user.getId(),
                                "TASK_DEADLINE_APPROACHING",
                                title,
                                content,
                                "TASK",
                                task.getId()
                        );

                        // 2. Gửi Email thông báo qua SMTP
                        if (user.getEmail() != null && !user.getEmail().isBlank()) {
                            String taskUrl = frontendUrl + "/workspace/projects/" + task.getProjectId();
                            emailService.sendTaskDeadlineReminderEmail(
                                    user.getEmail(),
                                    user.getFullName(),
                                    task.getTitle(),
                                    projectName,
                                    task.getDeadline() != null ? task.getDeadline().toString() : "Hôm nay",
                                    task.getPriority(),
                                    taskUrl
                            );
                        }

                        remindedCount++;
                    }
                }
            }

            log.info("[DeadlineScheduler] Hoàn tất quét hạn chót. Đã gửi nhắc nhở cho {} lượt phân công.", remindedCount);
        } catch (Exception e) {
            log.error("[DeadlineScheduler] Lỗi trong quá trình quét hạn chót: {}", e.getMessage(), e);
        }
    }

    /**
     * #45 (FR-NOTI-01): báo task đã quá hạn cho assignee còn quyền, mỗi (user, task) một lần; chỉ in-app.
     */
    @Scheduled(cron = "${app.scheduling.deadline-reminder.cron:0 0 * * * *}")
    @Transactional
    public void scanAndNotifyOverdue() {
        if (!reminderEnabled) {
            return;
        }
        try {
            LocalDate today = LocalDate.now();
            LocalDate earliest = today.minusDays(Math.max(1, overdueLookbackDays));
            List<Task> overdue = taskRepository.findOverdueTasks(today).stream()
                    .filter(t -> t.getDeadline() != null && !t.getDeadline().isBefore(earliest))
                    .toList();
            if (overdue.isEmpty()) {
                return;
            }
            Map<UUID, Project> projects = new HashMap<>();
            for (Project p : projectRepository.findAllById(overdue.stream().map(Task::getProjectId).collect(Collectors.toSet()))) {
                projects.put(p.getId(), p);
            }
            Map<UUID, List<TaskAssignee>> assigneesByTask = taskAssigneeRepository
                    .findByTaskIdInWithUser(overdue.stream().map(Task::getId).toList())
                    .stream()
                    .collect(Collectors.groupingBy(ta -> ta.getTask().getId()));
            Map<UUID, Set<UUID>> accessByProject = new HashMap<>();
            int sent = 0;

            for (Task task : overdue) {
                Project project = projects.get(task.getProjectId());
                if (project == null) {
                    continue;
                }
                Set<UUID> allowed = accessByProject.computeIfAbsent(project.getId(),
                        id -> projectSecurityService.getUserIdsWithProjectAccess(project));
                for (TaskAssignee ta : assigneesByTask.getOrDefault(task.getId(), List.of())) {
                    User user = ta.getUser();
                    if (user == null || user.getId() == null) {
                        continue;
                    }
                    if (user.getStatus() == com.tntask.modules.auth.entity.UserStatus.LOCKED) {
                        continue;
                    }
                    if (!allowed.contains(user.getId())) {
                        continue;
                    }
                    if (notificationRepository.existsByUserIdAndTypeAndResourceId(user.getId(), "TASK_OVERDUE", task.getId())) {
                        continue;
                    }
                    // #79: mỗi thông báo một giao dịch riêng; một lỗi không làm rollback-only cả lượt quét
                    String content = "Công việc \"" + task.getTitle() + "\" thuộc dự án \"" + project.getName() + "\" đã quá hạn từ " + task.getDeadline() + ".";
                    UUID userId = user.getId();
                    UUID taskId = task.getId();
                    try {
                        requiresNewTx().executeWithoutResult(status -> notificationService.createNotification(
                                userId, "TASK_OVERDUE", "Công việc đã quá hạn", content, "TASK", taskId));
                        sent++;
                    } catch (Exception e) {
                        log.warn("[DeadlineScheduler] Không gửi được TASK_OVERDUE cho user {} task {}: {}", userId, taskId, e.getMessage());
                    }
                }
            }
            log.info("[DeadlineScheduler] Đã gửi {} thông báo task quá hạn.", sent);
        } catch (Exception e) {
            log.error("[DeadlineScheduler] Lỗi khi quét task quá hạn: {}", e.getMessage(), e);
        }
    }

    private TransactionTemplate requiresNewTx() {
        TransactionTemplate template = new TransactionTemplate(txManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }
}
