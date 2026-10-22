package com.tntask.modules.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO đại diện cho thông tin biên bản / transcript cuộc họp.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingTranscriptDto {

    private UUID id;
    private UUID meetingId;
    private String content;
    private String processingStatus;
    private Instant createdAt;
}
