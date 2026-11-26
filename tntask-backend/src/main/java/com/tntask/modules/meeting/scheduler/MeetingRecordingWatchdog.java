package com.tntask.modules.meeting.scheduler;

import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.meeting.service.MeetingRecordingProcessor;
import com.tntask.modules.meeting.storage.MeetingAudioProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Phiên R2.6: dọn job ghi âm bị gián đoạn do server khởi động lại.
 * <ul>
 *   <li>Bước tạo biên bản hoặc bước AI đã nhận việc quá {@code stale-minutes} phút → FAILED ("Bị gián đoạn").</li>
 *   <li>Lúc khởi động: transcript AUDIO đang chờ mà chưa ai nhận (lịch hẹn nằm trong bộ nhớ đã mất) → hẹn lại.</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MeetingRecordingWatchdog {

    static final String INTERRUPTED_MESSAGE = "Bị gián đoạn, hãy chạy lại";

    private final MeetingTranscriptRepository transcriptRepository;
    private final MeetingRecordingProcessor recordingProcessor;
    private final MeetingAudioProperties properties;
    private final TransactionTemplate transactionTemplate;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        failStaleJobs();
        List<UUID> waiting = transcriptRepository.findMeetingIdsAwaitingTranscription();
        for (UUID meetingId : waiting) {
            recordingProcessor.scheduleTranscription(meetingId);
        }
        if (!waiting.isEmpty()) {
            log.info("[Recording] Hẹn lại {} biên bản đang chờ tạo từ ghi âm", waiting.size());
        }
    }

    /** Chạy định kỳ (mặc định 5 phút) để job treo không nằm PROCESSING/RUNNING mãi. */
    @Scheduled(fixedDelayString = "${app.meeting-audio.watchdog-interval-ms:300000}",
            initialDelayString = "${app.meeting-audio.watchdog-interval-ms:300000}")
    public void failStaleJobs() {
        Instant cutoff = Instant.now().minusSeconds(Math.max(1, properties.getStaleMinutes()) * 60L);
        Integer total = transactionTemplate.execute(status ->
                transcriptRepository.failStaleTranscriptions(cutoff, INTERRUPTED_MESSAGE)
                        + transcriptRepository.failStaleAi(cutoff, INTERRUPTED_MESSAGE));
        if (total != null && total > 0) {
            log.warn("[Recording] Đánh FAILED {} job ghi âm/AI bị treo quá {} phút", total, properties.getStaleMinutes());
        }
    }
}
