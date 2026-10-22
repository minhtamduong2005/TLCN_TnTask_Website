package com.tntask.modules.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO tóm tắt thông tin cuộc họp (dùng cho danh sách / thẻ cuộc họp).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingResponse {

    private UUID id;
    private UUID projectId;
    private String projectName;
    private UUID workspaceId;
    private UUID organizerId;
    private String organizerName;
    private String organizerAvatar;
    private String title;
    private Instant scheduledTime;
    private Instant startedAt;
    private Instant endedAt;
    private String status;
    private String roomUrl;
    private int participantCount;
    private boolean hasTranscript;
    private String transcriptStatus;
    private Instant createdAt;
}
