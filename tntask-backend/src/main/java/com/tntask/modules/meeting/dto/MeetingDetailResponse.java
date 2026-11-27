package com.tntask.modules.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response DTO chi tiết cuộc họp (bao gồm danh sách người tham dự và biên bản transcript).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingDetailResponse {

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
    private Instant createdAt;

    private List<MeetingParticipantDto> participants;
    private MeetingTranscriptDto transcript;
    private boolean hasTranscript;
    private String transcriptStatus;
    private String transcriptSource;
    private String aiStatus;
    private long audioCount;
    private int aiSuggestionCount;
    /** Người xem là người tổ chức (còn trong dự án), Trưởng dự án hoặc OWNER: được sửa biên bản, phân tích lại. */
    private boolean canManage;
}
