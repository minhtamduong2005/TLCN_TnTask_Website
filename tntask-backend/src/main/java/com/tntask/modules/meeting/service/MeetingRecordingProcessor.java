package com.tntask.modules.meeting.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Job nền tạo biên bản từ ghi âm rồi chạy AI (FR-MEET-05, FR-AI-06).
 * Phiên R1 chỉ có hook; job thật làm ở phiên R2.
 */
@Slf4j
@Service
public class MeetingRecordingProcessor {

    /**
     * Gọi sau khi một file ghi âm đã commit. R2: nếu cuộc họp đã ENDED và mọi người từng vào phòng
     * đều đã gửi file thì chạy job ngay, không chờ hết thời gian chờ.
     */
    public void onAudioUploaded(UUID meetingId) {
        log.debug("Đã nhận ghi âm cho cuộc họp {}", meetingId);
    }
}
