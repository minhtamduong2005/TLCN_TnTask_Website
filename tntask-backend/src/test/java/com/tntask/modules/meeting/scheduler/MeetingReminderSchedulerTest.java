package com.tntask.modules.meeting.scheduler;

import com.tntask.modules.auth.entity.User;
import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingParticipant;
import com.tntask.modules.meeting.entity.MeetingStatus;
import com.tntask.modules.meeting.entity.ParticipantStatus;
import com.tntask.modules.meeting.repository.MeetingParticipantRepository;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.notification.repository.NotificationRepository;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MeetingReminderSchedulerTest {

    @Mock
    private MeetingRepository meetingRepository;
    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private ProjectSecurityService projectSecurityService;
    @InjectMocks
    private MeetingReminderScheduler scheduler;

    private Project project;
    private Meeting meeting;
    private User participant;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(scheduler, "enabled", true);
        ReflectionTestUtils.setField(scheduler, "minutesAhead", 15);
        project = Project.builder().name("P").build();
        project.setId(UUID.randomUUID());
        meeting = Meeting.builder().project(project).title("Daily").status(MeetingStatus.SCHEDULED)
                .scheduledTime(Instant.now().plusSeconds(600)).build();
        meeting.setId(UUID.randomUUID());
        participant = User.builder().email("p@x").fullName("P").build();
        participant.setId(UUID.randomUUID());
    }

    private void stubOneMeeting() {
        when(meetingRepository.findUpcomingScheduled(any(), any())).thenReturn(List.of(meeting));
        when(meetingParticipantRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(
                MeetingParticipant.builder().meeting(meeting).user(participant).status(ParticipantStatus.INVITED).build()));
    }

    @Test
    void remind_NotifiesParticipants() {
        stubOneMeeting();
        when(projectSecurityService.getUserIdsWithProjectAccess(project)).thenReturn(Set.of(participant.getId()));
        when(notificationRepository.existsByUserIdAndTypeAndResourceId(participant.getId(), "MEETING_STARTING_SOON", meeting.getId()))
                .thenReturn(false);

        scheduler.remindUpcomingMeetings();

        verify(notificationService).createNotification(eq(participant.getId()), eq("MEETING_STARTING_SOON"), any(), any(),
                eq("MEETING"), eq(meeting.getId()));
    }

    @Test
    void remind_RemovedParticipant_Skipped() {
        stubOneMeeting();
        when(projectSecurityService.getUserIdsWithProjectAccess(project)).thenReturn(Set.of());

        scheduler.remindUpcomingMeetings();

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
    }

    @Test
    void remind_AlreadyNotified_Skipped() {
        stubOneMeeting();
        when(projectSecurityService.getUserIdsWithProjectAccess(project)).thenReturn(Set.of(participant.getId()));
        when(notificationRepository.existsByUserIdAndTypeAndResourceId(participant.getId(), "MEETING_STARTING_SOON", meeting.getId()))
                .thenReturn(true);

        scheduler.remindUpcomingMeetings();

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
    }

    @Test
    void remind_Disabled_NoQuery() {
        ReflectionTestUtils.setField(scheduler, "enabled", false);

        scheduler.remindUpcomingMeetings();

        verifyNoInteractions(meetingRepository);
    }
}
