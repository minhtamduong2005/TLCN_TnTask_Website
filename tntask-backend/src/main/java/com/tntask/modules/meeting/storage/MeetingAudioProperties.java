package com.tntask.modules.meeting.storage;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Cấu hình ghi âm cuộc họp (app.meeting-audio.*, env MEETING_AUDIO_*).
 * Thư mục lưu file phải nằm ngoài uploads/ (uploads/** được phục vụ công khai).
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.meeting-audio")
public class MeetingAudioProperties {

    /** Bật nhận ghi âm và tạo biên bản tự động. */
    private boolean enabled = true;

    /** Thư mục lưu file ghi âm (prod: volume riêng /app/data/meeting-audio). */
    private String dir = "data/meeting-audio";

    /** Kích thước tối đa một file (mặc định 15 MB). */
    private long maxBytes = 15L * 1024 * 1024;

    /** Độ dài tối đa một file (mặc định 30 phút). */
    private long maxDurationMs = 30L * 60 * 1000;

    /** Số file tối đa một người được gửi cho một cuộc họp (mỗi lần vào lại phòng = một file). */
    private int maxFilesPerUser = 10;
}
