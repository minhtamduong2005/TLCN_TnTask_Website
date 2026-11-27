package com.tntask.modules.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Kết quả upload một file ghi âm: id file và số file cuộc họp đã nhận. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingAudioUploadResponse {
    private UUID id;
    private long receivedCount;
}
