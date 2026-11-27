package com.tntask.modules.meeting.scheduler;

import com.tntask.modules.meeting.repository.MeetingAudioRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.meeting.service.MeetingRecordingProcessor;
import com.tntask.modules.meeting.storage.MeetingAudioProperties;
import com.tntask.modules.meeting.storage.MeetingAudioStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MeetingRecordingWatchdogTest {

    @Mock MeetingTranscriptRepository transcriptRepository;
    @Mock MeetingRecordingProcessor recordingProcessor;
    @Mock TransactionTemplate transactionTemplate;
    @Mock MeetingAudioRepository audioRepository;
    @Mock MeetingAudioStorage storage;

    private MeetingAudioProperties properties;
    private MeetingRecordingWatchdog watchdog;

    @BeforeEach
    void setUp() {
        properties = new MeetingAudioProperties();
        watchdog = new MeetingRecordingWatchdog(transcriptRepository, recordingProcessor, properties,
                transactionTemplate, audioRepository, storage);
    }

    @SuppressWarnings("unchecked")
    private void runTransactionsInline() {
        when(transactionTemplate.execute(any())).thenAnswer(inv ->
                ((TransactionCallback<Object>) inv.getArgument(0)).doInTransaction(null));
    }

    @Test
    @DisplayName("Xoá ghi âm quá hạn (dòng DB + thư mục), mốc cắt = bây giờ - retention-days")
    void cleanup_DeletesExpiredAudio() {
        UUID meetingId = UUID.randomUUID();
        runTransactionsInline();
        when(audioRepository.findMeetingIdsWithExpiredAudio(any())).thenReturn(List.of(meetingId));
        when(audioRepository.deleteByMeetingIdUnlessProcessing(meetingId)).thenReturn(2);
        when(storage.listMeetingDirs()).thenReturn(List.of());

        watchdog.cleanupExpiredAudio();

        ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
        verify(audioRepository).findMeetingIdsWithExpiredAudio(cutoff.capture());
        long days = Duration.between(cutoff.getValue(), Instant.now()).toDays();
        assertEquals(7, days);
        verify(storage).deleteMeetingDir(meetingId);
    }

    @Test
    @DisplayName("Job vừa được chạy lại (xoá có điều kiện trả 0) thì giữ thư mục")
    void cleanup_KeepsFilesWhenJobStartedMeanwhile() {
        UUID meetingId = UUID.randomUUID();
        runTransactionsInline();
        when(audioRepository.findMeetingIdsWithExpiredAudio(any())).thenReturn(List.of(meetingId));
        when(audioRepository.deleteByMeetingIdUnlessProcessing(meetingId)).thenReturn(0);
        when(storage.listMeetingDirs()).thenReturn(List.of());

        watchdog.cleanupExpiredAudio();

        verify(storage, never()).deleteMeetingDir(any());
    }

    @Test
    @DisplayName("Thư mục mồ côi: chỉ xoá khi không còn dòng DB và đã cũ hơn thời gian chờ upload commit")
    void cleanup_DeletesOnlyOldOrphanDirs() {
        UUID oldOrphan = UUID.randomUUID();
        UUID freshOrphan = UUID.randomUUID();
        UUID stillUsed = UUID.randomUUID();
        Instant old = Instant.now().minusSeconds(MeetingRecordingWatchdog.ORPHAN_GRACE_SECONDS + 60);
        when(audioRepository.findMeetingIdsWithExpiredAudio(any())).thenReturn(List.of());
        when(storage.listMeetingDirs()).thenReturn(List.of(
                new MeetingAudioStorage.MeetingDir(oldOrphan, old),
                new MeetingAudioStorage.MeetingDir(freshOrphan, Instant.now()),
                new MeetingAudioStorage.MeetingDir(stillUsed, old)));
        when(audioRepository.countByMeetingId(oldOrphan)).thenReturn(0L);
        when(audioRepository.countByMeetingId(stillUsed)).thenReturn(1L);

        watchdog.cleanupExpiredAudio();

        verify(storage).deleteMeetingDir(oldOrphan);
        verify(storage, never()).deleteMeetingDir(freshOrphan);
        verify(storage, never()).deleteMeetingDir(stillUsed);
    }

    @Test
    @DisplayName("keep-files (debug) hoặc retention-days = 0 thì không dọn gì")
    void cleanup_DisabledByConfig() {
        properties.setKeepFiles(true);
        watchdog.cleanupExpiredAudio();

        properties.setKeepFiles(false);
        properties.setRetentionDays(0);
        watchdog.cleanupExpiredAudio();

        verifyNoInteractions(audioRepository, storage);
    }
}
