package com.tntask.modules.meeting.scheduler;

import com.tntask.common.tx.AfterCommit;
import com.tntask.modules.meeting.repository.MeetingAudioRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.meeting.service.MeetingRecordingProcessor;
import com.tntask.modules.meeting.storage.MeetingAudioProperties;
import com.tntask.modules.meeting.storage.MeetingAudioStorage;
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
 *   <li>Định kỳ (mặc định mỗi giờ): xoá file ghi âm quá {@code retention-days} ngày mà không có job đang chờ/chạy,
 *       và thư mục ghi âm không còn dòng nào trong DB.</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MeetingRecordingWatchdog {

    static final String INTERRUPTED_MESSAGE = "Bị gián đoạn, hãy chạy lại";
    /** Thư mục mồ côi phải cũ hơn chừng này mới xoá: upload ghi file trước rồi mới commit dòng meeting_audio. */
    static final long ORPHAN_GRACE_SECONDS = 3600;

    private final MeetingTranscriptRepository transcriptRepository;
    private final MeetingRecordingProcessor recordingProcessor;
    private final MeetingAudioProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final MeetingAudioRepository audioRepository;
    private final MeetingAudioStorage storage;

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

    /**
     * Dọn ghi âm bị bỏ lại: biên bản FAILED không ai chạy lại, cuộc họp không bao giờ kết thúc, file sót trên đĩa.
     * File chỉ là dữ liệu tạm để tạo biên bản, không được nằm trên server vô thời hạn.
     */
    @Scheduled(fixedDelayString = "${app.meeting-audio.cleanup-interval-ms:3600000}",
            initialDelayString = "${app.meeting-audio.cleanup-interval-ms:3600000}")
    public void cleanupExpiredAudio() {
        if (properties.isKeepFiles() || properties.getRetentionDays() <= 0) {
            return;
        }
        Instant cutoff = Instant.now().minusSeconds(properties.getRetentionDays() * 86_400L);
        int meetings = 0;
        for (UUID meetingId : audioRepository.findMeetingIdsWithExpiredAudio(cutoff)) {
            try {
                Integer deleted = transactionTemplate.execute(status -> {
                    int n = audioRepository.deleteByMeetingIdUnlessProcessing(meetingId);
                    if (n > 0) {
                        AfterCommit.run(() -> storage.deleteMeetingDir(meetingId));
                    }
                    return n;
                });
                if (deleted != null && deleted > 0) {
                    meetings++;
                }
            } catch (RuntimeException e) {
                log.error("[Recording] Không dọn được ghi âm quá hạn của cuộc họp {}: {}", meetingId, e.getMessage(), e);
            }
        }

        Instant orphanCutoff = Instant.now().minusSeconds(ORPHAN_GRACE_SECONDS);
        int orphans = 0;
        for (MeetingAudioStorage.MeetingDir dir : storage.listMeetingDirs()) {
            if (dir.lastModified().isBefore(orphanCutoff) && audioRepository.countByMeetingId(dir.meetingId()) == 0) {
                storage.deleteMeetingDir(dir.meetingId());
                orphans++;
            }
        }
        if (meetings > 0 || orphans > 0) {
            log.info("[Recording] Đã xoá ghi âm quá {} ngày của {} cuộc họp và {} thư mục mồ côi",
                    properties.getRetentionDays(), meetings, orphans);
        }
    }
}
