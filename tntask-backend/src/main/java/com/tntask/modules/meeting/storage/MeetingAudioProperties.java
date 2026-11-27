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

    /** Sau khi kết thúc cuộc họp, chờ tối đa bao nhiêu giây để mọi người kịp gửi file rồi mới tạo biên bản. */
    private int waitSeconds = 20;

    /** Giữ file ghi âm sau khi biên bản đã tạo xong (chỉ dùng lúc debug). */
    private boolean keepFiles = false;

    /** Job (bước tạo biên bản hoặc bước AI) chạy quá số phút này coi như treo và bị đánh FAILED. */
    private int staleMinutes = 10;

    /**
     * File ghi âm cũ hơn số ngày này mà không có job đang chờ/chạy thì bị xoá
     * (biên bản FAILED không ai chạy lại, cuộc họp không bao giờ kết thúc). 0 = tắt.
     */
    private int retentionDays = 7;
}
