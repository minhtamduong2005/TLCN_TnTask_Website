package com.tntask.modules.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO đại diện cho thông tin thành viên tham gia cuộc họp.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingParticipantDto {

    private UUID id;
    private UUID userId;
    private String fullName;
    private String email;
    private String avatarUrl;
    private String status;
    private Instant joinedAt;
    private Instant leftAt;
}
