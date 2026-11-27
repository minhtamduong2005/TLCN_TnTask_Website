package com.tntask.modules.meeting.entity;

/**
 * Trạng thái xử lý của biên bản / transcript cuộc họp (SRS Mục 3.8.2, FR-MEET-05, Mục 3.9.3, FR-AI-06).
 * NO_DATA: cuộc họp không có ghi âm nào để tạo biên bản (FR-AI-07).
 */
public enum TranscriptStatus {
    PROCESSING,
    COMPLETED,
    FAILED,
    NO_DATA
}
