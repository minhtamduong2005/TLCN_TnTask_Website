package com.tntask.modules.meeting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Thông tin vào phòng họp trả về từ API join (#36): frontend nhúng đúng domain, tên phòng và JWT
 * thay vì tự cắt chuỗi roomUrl.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingJoinResponse {
    private MeetingParticipantDto participant;
    /** 8x8.vc khi bật JaaS, meet.jit.si khi dev. */
    private String domain;
    /** Tên phòng truyền cho JitsiMeetExternalAPI ({appId}/{room} với JaaS). */
    private String roomName;
    /** JWT RS256 của JaaS; null khi JaaS tắt. */
    private String jwt;
    private String externalApiUrl;
    private String roomUrl;
}
