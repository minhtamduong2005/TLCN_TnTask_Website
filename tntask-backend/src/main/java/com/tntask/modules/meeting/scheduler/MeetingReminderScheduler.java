package com.tntask.modules.meeting.scheduler;

import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingParticipant;
import com.tntask.modules.meeting.repository.MeetingParticipantRepository;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.notification.repository.NotificationRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.project.service.ProjectSecurityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * #45 (FR-NOTI-01): nhắc "cuộc họp sắp diễn ra" cho người được mời, mỗi (user, cuộc họp) một lần.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MeetingReminderScheduler {

    static final String TYPE = "MEETING_STARTING_SOON";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")
            .withZone(ZoneId.systemDefault());

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final ProjectSecurityService projectSecurityService;

    @Value("${app.scheduling.meeting-reminder.enabled:true}")
    private boolean enabled;

    @Value("${app.scheduling.meeting-reminder.minutes-ahead:15}")
    private int minutesAhead;

    @Scheduled(cron = "${app.scheduling.meeting-reminder.cron:0 */5 * * * *}")
    @Transactional
    public void remindUpcomingMeetings() {
        if (!enabled) {
            return;
        }
        try {
            Instant now = Instant.now();
            Map<UUID, Set<UUID>> accessByProject = new HashMap<>();
            int sent = 0;
            for (Meeting meeting : meetingRepository.findUpcomingScheduled(now, now.plus(minutesAhead, ChronoUnit.MINUTES))) {
                Set<UUID> allowed = accessByProject.computeIfAbsent(meeting.getProject().getId(),
                        id -> projectSecurityService.getUserIdsWithProjectAccess(meeting.getProject()));
                for (MeetingParticipant p : meetingParticipantRepository.findByMeetingIdWithUser(meeting.getId())) {
                    if (p.getUser() == null) {
                        continue;
                    }
                    UUID userId = p.getUser().getId();
                    // Người đã bị loại khỏi project không nhận nhắc (người bị khóa do createNotification bỏ qua)
                    if (!allowed.contains(userId)) {
                        continue;
                    }
                    if (notificationRepository.existsByUserIdAndTypeAndResourceId(userId, TYPE, meeting.getId())) {
                        continue;
                    }
                    try {
                        notificationService.createNotification(userId, TYPE, "Cuộc họp sắp diễn ra",
                                "Cuộc họp \"" + meeting.getTitle() + "\" bắt đầu lúc " + TIME_FORMAT.format(meeting.getScheduledTime()) + ".",
                                "MEETING", meeting.getId());
                        sent++;
                    } catch (Exception e) {
                        log.warn("[MeetingReminder] Không gửi được nhắc họp {} cho user {}: {}", meeting.getId(), userId, e.getMessage());
                    }
                }
            }
            if (sent > 0) {
                log.info("[MeetingReminder] Đã gửi {} nhắc cuộc họp sắp diễn ra", sent);
            }
        } catch (Exception e) {
            log.error("[MeetingReminder] Lỗi khi quét cuộc họp sắp diễn ra: {}", e.getMessage(), e);
        }
    }
}
