package com.tntask.modules.meeting.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.meeting.dto.CreateMeetingRequest;
import com.tntask.modules.meeting.dto.MeetingDetailResponse;
import com.tntask.modules.meeting.dto.MeetingParticipantDto;
import com.tntask.modules.meeting.dto.MeetingResponse;
import com.tntask.modules.meeting.dto.MeetingTranscriptDto;
import com.tntask.modules.meeting.dto.SubmitTranscriptRequest;
import com.tntask.modules.meeting.dto.UpdateMeetingRequest;
import com.tntask.modules.meeting.service.MeetingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MeetingControllerTest {

    private MockMvc mockMvc;

    @Mock
    private MeetingService meetingService;

    @Mock
    private com.tntask.modules.meeting.service.MeetingAudioService meetingAudioService;

    @InjectMocks
    private MeetingController meetingController;

    private ObjectMapper objectMapper;
    private UUID testUserId;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

        mockMvc = MockMvcBuilders.standaloneSetup(meetingController)
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return UserPrincipal.builder()
                                .id(testUserId)
                                .email("test@tntask.com")
                                .fullName("Test Controller User")
                                .systemRole(SystemRole.USER)
                                .build();
                    }
                })
                .build();
    }

    @Test
    @DisplayName("POST /projects/{projectId}/meetings - Tạo cuộc họp thành công (201 Created)")
    void createMeeting_Success() throws Exception {
        UUID projectId = UUID.randomUUID();
        CreateMeetingRequest request = CreateMeetingRequest.builder()
                .title("Sprint Retrospective")
                .scheduledTime(Instant.now().plusSeconds(3600))
                .build();

        MeetingResponse mockResponse = MeetingResponse.builder()
                .id(UUID.randomUUID())
                .projectId(projectId)
                .projectName("TnTask Core")
                .title("Sprint Retrospective")
                .scheduledTime(request.getScheduledTime())
                .status("SCHEDULED")
                .roomUrl("https://meet.jit.si/tntask-room-123")
                .participantCount(1)
                .build();

        when(meetingService.createMeeting(eq(projectId), any(CreateMeetingRequest.class), eq(testUserId)))
                .thenReturn(mockResponse);

        mockMvc.perform(post("/projects/{projectId}/meetings", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Sprint Retrospective"))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"));

        verify(meetingService).createMeeting(eq(projectId), any(CreateMeetingRequest.class), eq(testUserId));
    }

    @Test
    @DisplayName("GET /projects/{projectId}/meetings - Lấy danh sách cuộc họp theo dự án (200 OK)")
    void getProjectMeetings_Success() throws Exception {
        UUID projectId = UUID.randomUUID();
        MeetingResponse response = MeetingResponse.builder()
                .id(UUID.randomUUID())
                .projectId(projectId)
                .projectName("TnTask Core")
                .title("Daily Standup")
                .scheduledTime(Instant.now())
                .status("ONGOING")
                .roomUrl("https://meet.jit.si/daily")
                .build();

        when(meetingService.getProjectMeetings(eq(projectId), any(), eq(testUserId)))
                .thenReturn(List.of(response));

        mockMvc.perform(get("/projects/{projectId}/meetings", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].title").value("Daily Standup"))
                .andExpect(jsonPath("$.data[0].status").value("ONGOING"));
    }

    @Test
    @DisplayName("GET /workspaces/{workspaceId}/meetings - Lấy danh sách cuộc họp theo Workspace (200 OK)")
    void getWorkspaceMeetings_Success() throws Exception {
        UUID workspaceId = UUID.randomUUID();
        MeetingResponse response = MeetingResponse.builder()
                .id(UUID.randomUUID())
                .projectId(UUID.randomUUID())
                .projectName("TnTask")
                .workspaceId(workspaceId)
                .title("Workspace All Hands")
                .scheduledTime(Instant.now())
                .status("SCHEDULED")
                .roomUrl("https://meet.jit.si/all-hands")
                .build();

        when(meetingService.getWorkspaceMeetings(eq(workspaceId), any(), eq(testUserId)))
                .thenReturn(List.of(response));

        mockMvc.perform(get("/workspaces/{workspaceId}/meetings", workspaceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].title").value("Workspace All Hands"));
    }

    @Test
    @DisplayName("GET /meetings/{meetingId} - Lấy chi tiết cuộc họp và transcript (200 OK)")
    void getMeetingDetail_Success() throws Exception {
        UUID meetingId = UUID.randomUUID();
        MeetingDetailResponse detail = MeetingDetailResponse.builder()
                .id(meetingId)
                .title("Architecture Review")
                .status("ENDED")
                .roomUrl("https://meet.jit.si/arch")
                .participants(List.of(
                        MeetingParticipantDto.builder()
                                .userId(testUserId)
                                .fullName("Test Controller User")
                                .status("JOINED")
                                .build()
                ))
                .transcript(MeetingTranscriptDto.builder()
                        .content("[00:10] Leader: Chốt kiến trúc hệ thống")
                        .processingStatus("COMPLETED")
                        .build())
                .build();

        when(meetingService.getMeetingDetail(eq(meetingId), eq(testUserId)))
                .thenReturn(detail);

        mockMvc.perform(get("/meetings/{meetingId}", meetingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Architecture Review"))
                .andExpect(jsonPath("$.data.transcript.content").value("[00:10] Leader: Chốt kiến trúc hệ thống"));
    }

    @Test
    @DisplayName("POST /meetings/{meetingId}/join - Người dùng tham gia cuộc họp (200 OK)")
    void joinMeeting_Success() throws Exception {
        UUID meetingId = UUID.randomUUID();
        MeetingParticipantDto participant = MeetingParticipantDto.builder()
                .id(UUID.randomUUID())
                .userId(testUserId)
                .fullName("Test Controller User")
                .status("JOINED")
                .joinedAt(Instant.now())
                .build();

        when(meetingService.joinMeeting(eq(meetingId), eq(testUserId)))
                .thenReturn(com.tntask.modules.meeting.dto.MeetingJoinResponse.builder()
                        .participant(participant)
                        .domain("8x8.vc")
                        .roomName("vpaas-magic-cookie-abc/tntask-x")
                        .jwt("signed-jwt")
                        .build());

        mockMvc.perform(post("/meetings/{meetingId}/join", meetingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.participant.status").value("JOINED"))
                .andExpect(jsonPath("$.data.domain").value("8x8.vc"))
                .andExpect(jsonPath("$.data.jwt").value("signed-jwt"));
    }

    @Test
    @DisplayName("POST /meetings/{meetingId}/leave - Rời phòng họp (200 OK)")
    void leaveMeeting_Success() throws Exception {
        UUID meetingId = UUID.randomUUID();
        MeetingParticipantDto participant = MeetingParticipantDto.builder()
                .userId(testUserId)
                .status("JOINED")
                .leftAt(Instant.now())
                .build();
        when(meetingService.leaveMeeting(eq(meetingId), eq(testUserId))).thenReturn(participant);

        mockMvc.perform(post("/meetings/{meetingId}/leave", meetingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.leftAt").exists());
    }

    @Test
    @DisplayName("POST /meetings/{meetingId}/end - Kết thúc cuộc họp thành công (200 OK)")
    void endMeeting_Success() throws Exception {
        UUID meetingId = UUID.randomUUID();
        MeetingResponse ended = MeetingResponse.builder()
                .id(meetingId)
                .title("Quick Scrum")
                .status("ENDED")
                .endedAt(Instant.now())
                .build();

        when(meetingService.endMeeting(eq(meetingId), eq(testUserId)))
                .thenReturn(ended);

        mockMvc.perform(post("/meetings/{meetingId}/end", meetingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ENDED"));
    }

    @Test
    @DisplayName("POST /meetings/{meetingId}/transcript - Lưu biên bản thoại cuộc họp (200 OK)")
    void submitTranscript_Success() throws Exception {
        UUID meetingId = UUID.randomUUID();
        SubmitTranscriptRequest request = SubmitTranscriptRequest.builder()
                .content("[01:00] Member: Hoàn thành thiết kế UI")
                .build();

        MeetingTranscriptDto transcriptDto = MeetingTranscriptDto.builder()
                .meetingId(meetingId)
                .content(request.getContent())
                .processingStatus("PROCESSING")
                .build();

        when(meetingService.submitTranscript(eq(meetingId), any(SubmitTranscriptRequest.class), eq(testUserId)))
                .thenReturn(transcriptDto);

        mockMvc.perform(post("/meetings/{meetingId}/transcript", meetingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").value("[01:00] Member: Hoàn thành thiết kế UI"));
    }

    @Test
    @DisplayName("DELETE /meetings/{meetingId} - Hủy cuộc họp thành công (200 OK)")
    void cancelMeeting_Success() throws Exception {
        UUID meetingId = UUID.randomUUID();

        mockMvc.perform(delete("/meetings/{meetingId}", meetingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(meetingService).cancelMeeting(eq(meetingId), eq(testUserId));
    }

    @Test
    void removeParticipant_Delegates() throws Exception {
        UUID meetingId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        mockMvc.perform(delete("/meetings/{meetingId}/participants/{userId}", meetingId, userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(meetingService).removeParticipant(meetingId, userId, testUserId);
    }
}
