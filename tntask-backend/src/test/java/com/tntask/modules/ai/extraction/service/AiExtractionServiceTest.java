package com.tntask.modules.ai.extraction.service;

import com.tntask.modules.ai.suggestion.dto.AiSuggestionResponse;
import com.tntask.modules.ai.suggestion.entity.AiSuggestion;
import com.tntask.modules.ai.suggestion.repository.AiSuggestionRepository;
import com.tntask.modules.ai.trace.entity.AiTraceLink;
import com.tntask.modules.ai.trace.repository.AiTraceLinkRepository;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.chat.entity.ChatMessage;
import com.tntask.modules.chat.repository.ChatMessageRepository;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.chat.entity.ChatMention;
import com.tntask.modules.chat.entity.ChatMentionId;
import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingTranscript;
import com.tntask.modules.meeting.entity.TranscriptStatus;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.task.dto.TaskDetailResponse;
import com.tntask.modules.task.entity.TaskPriority;
import com.tntask.modules.task.entity.TaskStatus;
import com.tntask.modules.task.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import com.tntask.common.exception.AppException;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiExtractionServiceTest {

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingTranscriptRepository meetingTranscriptRepository;

    @Mock
    private AiSuggestionRepository aiSuggestionRepository;

    @Mock
    private AiTraceLinkRepository aiTraceLinkRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private TaskService taskService;

    @Mock
    private com.tntask.modules.ai.client.GeminiAiClient geminiAiClient;

    @Mock
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Mock
    private com.tntask.modules.activitylog.service.ActivityLogService activityLogService;

    @Mock
    private com.tntask.modules.notification.service.NotificationService notificationService;

    @Mock
    private com.tntask.modules.auth.repository.UserRepository userRepository;

    @InjectMocks
    private AiExtractionServiceImpl aiExtractionService;

    private UUID userId;
    private UUID projectId;
    private UUID messageId;
    private User testUser;
    private Project testProject;
    private ChatMessage testMessage;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        messageId = UUID.randomUUID();

        testUser = User.builder()
                .email("leader@tntask.com")
                .fullName("Team Leader")
                .systemRole(SystemRole.USER)
                .status(UserStatus.ACTIVE)
                .build();
        testUser.setId(userId);

        testProject = Project.builder()
                .name("TnTask System")
                .status(ProjectStatus.ACTIVE)
                .build();
        testProject.setId(projectId);
        // Phiên 2: mọi đường tra project đi qua getAccessibleProject
        lenient().when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);

        testMessage = ChatMessage.builder()
                .id(messageId)
                .project(testProject)
                .sender(testUser)
                .content("Chào cả team, ta cần hoàn thiện các mục sau:\n- Fix lỗi tải ảnh lên Cloudinary\n- Viết tài liệu API cho Chatting")
                .sentAt(Instant.now())
                .build();
    }

    @Test
    @DisplayName("Trích xuất các Action Items từ nội dung tin nhắn thành công")
    void testExtractActionItemsFromMessage_Success() {
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId)).thenReturn(Collections.emptyList());
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<AiSuggestionResponse> suggestions = aiExtractionService.extractActionItemsFromMessage(messageId, userId);

        assertNotNull(suggestions);
        assertEquals(2, suggestions.size());
        assertTrue(suggestions.stream().anyMatch(s -> s.getTitle().contains("Fix lỗi tải ảnh lên Cloudinary")));
        assertTrue(suggestions.stream().anyMatch(s -> s.getTitle().contains("Viết tài liệu API cho Chatting")));
        assertEquals("PENDING", suggestions.get(0).getStatus());
        assertEquals("CHAT", suggestions.get(0).getSource());
    }

    @Test
    @DisplayName("Chuyển đổi gợi ý AI thành Task thực thụ và ghi nhận vết ai_trace_link")
    void testConvertSuggestionToTask_Success() {
        UUID suggestionId = UUID.randomUUID();
        UUID createdTaskId = UUID.randomUUID();

        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId)
                .chatMessageId(messageId)
                .type("ACTION_ITEM")
                .title("Fix lỗi tải ảnh lên Cloudinary")
                .description("Mô tả chi tiết")
                .source("CHAT")
                .sourceReference("Fix lỗi tải ảnh lên Cloudinary")
                .status("PENDING")
                .suggestedPriority("HIGH")
                .suggestedDeadline(LocalDate.now().plusDays(2))
                .build();

        TaskDetailResponse createdTaskResponse = TaskDetailResponse.builder()
                .id(createdTaskId)
                .projectId(projectId)
                .title("Fix lỗi tải ảnh lên Cloudinary")
                .status("TODO")
                .priority("HIGH")
                .build();

        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doNothing().when(projectSecurityService).requireProjectManager(testProject, userId);
        when(aiSuggestionRepository.markAcceptedIfPending(any())).thenReturn(1);
        when(taskService.createTask(eq(projectId), eq(userId), any())).thenReturn(createdTaskResponse);
        when(aiSuggestionRepository.save(any())).thenReturn(suggestion);
        when(aiTraceLinkRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        TaskDetailResponse result = aiExtractionService.convertSuggestionToTask(suggestionId, userId);

        assertNotNull(result);
        assertEquals(createdTaskId, result.getId());
        assertEquals("ACCEPTED", suggestion.getStatus());
        assertEquals(createdTaskId, suggestion.getRelatedTaskId());

        verify(aiTraceLinkRepository).save(any(AiTraceLink.class));
    }

    @Test
    @DisplayName("Từ chối gợi ý AI")
    void testRejectSuggestion_Success() {
        UUID suggestionId = UUID.randomUUID();
        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId)
                .chatMessageId(messageId)
                .title("Task không cần thiết")
                .status("PENDING")
                .build();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(aiSuggestionRepository.markRejectedIfPending(any())).thenReturn(1);
        when(aiSuggestionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AiSuggestionResponse response = aiExtractionService.rejectSuggestion(suggestionId, userId);

        assertNotNull(response);
        assertEquals("REJECTED", response.getStatus());
        verify(projectSecurityService).requireProjectManager(testProject, userId);
    }

    @Test
    @DisplayName("Từ chối gợi ý chat khi không phải thành viên dự án -> FORBIDDEN, không lưu")
    void testRejectSuggestion_NonMember_Forbidden() {
        UUID suggestionId = UUID.randomUUID();
        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId)
                .chatMessageId(messageId)
                .title("Gợi ý")
                .status("PENDING")
                .build();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doThrow(new AppException("Bạn không phải thành viên", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectManager(testProject, userId);

        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.rejectSuggestion(suggestionId, userId));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Từ chối gợi ý từ cuộc họp khi chỉ là thành viên -> FORBIDDEN (BR-AI-02)")
    void testRejectSuggestion_MeetingSuggestion_MemberForbidden() {
        UUID suggestionId = UUID.randomUUID();
        UUID transcriptId = UUID.randomUUID();
        Meeting meeting = Meeting.builder().project(testProject).organizer(testUser).title("Họp").build();
        meeting.setId(UUID.randomUUID());
        MeetingTranscript transcript = MeetingTranscript.builder().meeting(meeting).content("x").build();
        transcript.setId(transcriptId);
        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId)
                .meetingTranscriptId(transcriptId)
                .title("Gợi ý họp")
                .status("PENDING")
                .build();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(meetingTranscriptRepository.findById(transcriptId)).thenReturn(Optional.of(transcript));
        doThrow(new AppException("Chỉ PM được duyệt", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectManager(testProject, userId);

        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.rejectSuggestion(suggestionId, userId));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Từ chối gợi ý đã ACCEPTED -> BAD_REQUEST")
    void testRejectSuggestion_AlreadyAccepted_BadRequest() {
        UUID suggestionId = UUID.randomUUID();
        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId)
                .chatMessageId(messageId)
                .title("Gợi ý")
                .status("ACCEPTED")
                .build();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));

        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.rejectSuggestion(suggestionId, userId));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Trích xuất 6 nhóm tín hiệu từ Meeting Transcript thành công (FR-AI-06 -> FR-AI-09)")
    void testExtractSignalsFromMeeting_Success() {
        UUID meetingId = UUID.randomUUID();
        Meeting meeting = Meeting.builder()
                .project(testProject)
                .organizer(testUser)
                .title("Họp Kiến trúc Hệ thống")
                .build();
        meeting.setId(meetingId);

        MeetingTranscript transcript = MeetingTranscript.builder()
                .meeting(meeting)
                .content("""
                        [00:10] PM: Bắt đầu cuộc họp kiến trúc sprint 3
                        [02:30] Nam: Chúng ta thống nhất chọn mô hình Monolith Modular (DECISION)
                        [05:45] Minh: Cần hoàn thành API Meeting trước thứ Sáu (ACTION_ITEM)
                        [10:15] Lan: Thư viện WebSocket đang bị lỗi handshake kết nối (BLOCKER)
                        [14:00] PM: Cảnh báo rủi ro quota của dịch vụ bên ngoài (RISK)
                        [18:20] Hoà: Phụ thuộc vào phân hệ Auth cần xong trước (DEPENDENCY)
                        [22:00] Khách: Yêu cầu bổ sung xuất file Excel (REQUIREMENT)
                        """)
                .processingStatus(TranscriptStatus.COMPLETED)
                .build();
        transcript.setId(UUID.randomUUID());

        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingTranscriptRepository.findByMeetingId(meetingId)).thenReturn(Optional.of(transcript));
        when(aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(transcript.getId()))
                .thenReturn(Collections.emptyList());
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<AiSuggestionResponse> responses = aiExtractionService.extractSignalsFromMeeting(meetingId, userId);

        assertNotNull(responses);
        assertFalse(responses.isEmpty());
        assertTrue(responses.size() >= 6);

        // Kiểm tra nhận diện đúng các loại tín hiệu nghiệp vụ
        assertTrue(responses.stream().anyMatch(r -> "DECISION".equals(r.getType())));
        assertTrue(responses.stream().anyMatch(r -> "ACTION_ITEM".equals(r.getType())));
        assertTrue(responses.stream().anyMatch(r -> "BLOCKER".equals(r.getType())));
        assertTrue(responses.stream().anyMatch(r -> "RISK".equals(r.getType())));
        assertTrue(responses.stream().anyMatch(r -> "DEPENDENCY".equals(r.getType())));
        assertTrue(responses.stream().anyMatch(r -> "REQUIREMENT".equals(r.getType())));

        // Kiểm tra mốc thời gian timestamp
        assertTrue(responses.stream().allMatch(r -> r.getSourceReference() != null && r.getSourceReference().startsWith("[")));
        assertEquals("MEETING", responses.get(0).getSource());
    }

    @Test
    @DisplayName("Chuyển đổi gợi ý AI từ Meeting thành Task chính thức kèm liên kết Traceability (Human-in-the-loop, BR-AI-01, BR-AI-06)")
    void testConvertSuggestionToTask_FromMeeting_Success() {
        UUID suggestionId = UUID.randomUUID();
        UUID transcriptId = UUID.randomUUID();
        UUID createdTaskId = UUID.randomUUID();

        Meeting meeting = Meeting.builder()
                .project(testProject)
                .organizer(testUser)
                .title("Sprint Planning")
                .build();
        meeting.setId(UUID.randomUUID());

        MeetingTranscript transcript = MeetingTranscript.builder()
                .meeting(meeting)
                .content("Transcript content")
                .build();
        transcript.setId(transcriptId);

        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId)
                .meetingTranscriptId(transcriptId)
                .type("ACTION_ITEM")
                .title("Hoàn thiện API Meeting")
                .description("Minh làm xong API trong hôm nay")
                .source("MEETING")
                .sourceReference("[05:45] Minh: Cần hoàn thành API")
                .status("PENDING")
                .build();

        TaskDetailResponse taskResponse = TaskDetailResponse.builder()
                .id(createdTaskId)
                .projectId(projectId)
                .title("Hoàn thiện API Meeting")
                .status("TODO")
                .priority("MEDIUM")
                .build();

        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(meetingTranscriptRepository.findById(transcriptId)).thenReturn(Optional.of(transcript));
        doNothing().when(projectSecurityService).requireProjectManager(testProject, userId);
        when(aiSuggestionRepository.markAcceptedIfPending(any())).thenReturn(1);
        when(taskService.createTask(eq(projectId), eq(userId), any())).thenReturn(taskResponse);
        when(aiSuggestionRepository.save(any())).thenReturn(suggestion);
        when(aiTraceLinkRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        TaskDetailResponse result = aiExtractionService.convertSuggestionToTask(suggestionId, userId);

        assertNotNull(result);
        assertEquals(createdTaskId, result.getId());
        assertEquals("ACCEPTED", suggestion.getStatus());
        assertEquals(createdTaskId, suggestion.getRelatedTaskId());

        verify(aiTraceLinkRepository).save(argThat(link ->
                "MEETING".equals(link.getSourceType()) &&
                link.getSourceReference().contains("[05:45]")
        ));
    }


    @Test
    @DisplayName("Trích xuất Action Items từ tin nhắn bằng Gemini AI thành công")
    void testExtractActionItemsFromMessage_WithGemini_Success() throws Exception {
        String geminiJson = """
                [
                  {
                    "title": "Cấu hình Redis Sentinel",
                    "description": "Thiết lập cluster dự phòng cho Redis",
                    "suggestedAssignee": "Minh Tam",
                    "suggestedPriority": "URGENT",
                    "suggestedDeadline": "2026-11-15"
                  }
                ]
                """;

        java.util.Map<String, Object> itemMap = java.util.Map.of(
                "title", "Cấu hình Redis Sentinel",
                "description", "Thiết lập cluster dự phòng cho Redis",
                "suggestedAssignee", "Minh Tam",
                "suggestedPriority", "URGENT",
                "suggestedDeadline", "2026-11-15"
        );

        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId)).thenReturn(Collections.emptyList());
        when(geminiAiClient.generate(anyString())).thenReturn(geminiJson);
        when(objectMapper.readValue(eq(geminiJson.trim()), any(com.fasterxml.jackson.core.type.TypeReference.class)))
                .thenReturn(List.of(itemMap));
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<AiSuggestionResponse> suggestions = aiExtractionService.extractActionItemsFromMessage(messageId, userId);

        assertNotNull(suggestions);
        assertEquals(1, suggestions.size());
        assertEquals("Cấu hình Redis Sentinel", suggestions.get(0).getTitle());
        assertEquals("URGENT", suggestions.get(0).getSuggestedPriority());
        assertEquals("Minh Tam", suggestions.get(0).getSuggestedAssignee());
        assertEquals(LocalDate.parse("2026-11-15"), suggestions.get(0).getSuggestedDeadline());
        assertEquals("CHAT", suggestions.get(0).getSource());
    }


    @Test

    @DisplayName("Lớp chặn Guardrail loại bỏ 100% các tin nhắn rủ rê ăn uống, đời sống không liên quan công việc")

    void testExtractActionItemsFromMessage_NonWorkMessage_IsBlockedByGuardrail() {

        ChatMessage casualMessage = ChatMessage.builder()

                .id(UUID.randomUUID())

                .project(testProject)

                .sender(testUser)

                .content("đi ăn tối với tôi không Ara")

                .sentAt(java.time.Instant.now())

                .build();
        when(chatMessageRepository.findById(casualMessage.getId())).thenReturn(Optional.of(casualMessage));

        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);

        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(casualMessage.getId())).thenReturn(Collections.emptyList());

        when(geminiAiClient.generate(anyString())).thenReturn("[]");
        List<AiSuggestionResponse> suggestions = aiExtractionService.extractActionItemsFromMessage(casualMessage.getId(), userId);
        assertNotNull(suggestions);

        assertTrue(suggestions.isEmpty(), "Các câu rủ rê, ăn uống cá nhân bắt buộc phải bị chặn hoàn toàn");

    }
    @Test

    @DisplayName("Lớp chặn Guardrail chặn câu rủ ăn uống kể cả khi chạy qua regex fallback có từ khóa mệnh lệnh")

    void testExtractActionItemsFromMessage_CasualWithCommandKeyword_IsBlocked() {

        ChatMessage casualWithCommand = ChatMessage.builder()

                .id(UUID.randomUUID())

                .project(testProject)

                .sender(testUser)

                .content("Cần đi ăn tối với tôi không Ara")

                .sentAt(java.time.Instant.now())

                .build();
        when(chatMessageRepository.findById(casualWithCommand.getId())).thenReturn(Optional.of(casualWithCommand));

        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);

        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(casualWithCommand.getId())).thenReturn(Collections.emptyList());

        // Giả lập Gemini offline để test regex fallback

        when(geminiAiClient.generate(anyString())).thenReturn(null);
        List<AiSuggestionResponse> suggestions = aiExtractionService.extractActionItemsFromMessage(casualWithCommand.getId(), userId);
        assertNotNull(suggestions);

        assertTrue(suggestions.isEmpty(), "Kể cả khi câu chứa từ 'Cần' nhưng mang nội dung ăn uống phi công việc thì Guardrail vẫn phải chặn đứng");

    }

    @Test
    @DisplayName("Gợi ý có 2 thành viên trùng tên (Dương Minh Tâm vs Duong Minh Tam): Phân giải chuẩn xác theo email")
    void testConvertSuggestionToTask_DisambiguateAssignee_ByEmail() {
        UUID suggestionId = UUID.randomUUID();
        UUID user1Id = UUID.randomUUID();
        UUID user2Id = UUID.randomUUID();

        User user1 = User.builder()
                .fullName("Dương Minh Tâm")
                .email("duongminhtam199@gmail.com")
                .build();
        user1.setId(user1Id);

        User user2 = User.builder()
                .fullName("Duong Minh Tam")
                .email("23110311@student.hcmute.edu.vn")
                .build();
        user2.setId(user2Id);

        ProjectMember pm1 = ProjectMember.builder().project(testProject).user(user1).build();
        ProjectMember pm2 = ProjectMember.builder().project(testProject).user(user2).build();

        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId)
                .chatMessageId(messageId)
                .type("ACTION_ITEM")
                .title("Kiểm thử module AI")
                .description("Mô tả")
                .source("CHAT")
                .sourceReference("tham chiếu")
                .status("PENDING")
                .suggestedAssignee("Duong Minh Tam (23110311@student.hcmute.edu.vn)")
                .build();

        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doNothing().when(projectSecurityService).requireProjectManager(testProject, userId);
        when(projectMemberRepository.findByProjectIdAndStatusWithUser(projectId, ProjectMemberStatus.ACTIVE))
                .thenReturn(List.of(pm1, pm2));

        org.mockito.ArgumentCaptor<com.tntask.modules.task.dto.CreateTaskRequest> captor =
                org.mockito.ArgumentCaptor.forClass(com.tntask.modules.task.dto.CreateTaskRequest.class);
        when(aiSuggestionRepository.markAcceptedIfPending(any())).thenReturn(1);
        when(taskService.createTask(eq(projectId), eq(userId), captor.capture()))
                .thenReturn(TaskDetailResponse.builder().id(UUID.randomUUID()).projectId(projectId).title("Kiểm thử module AI").build());
        when(aiSuggestionRepository.save(any())).thenReturn(suggestion);
        when(aiTraceLinkRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        aiExtractionService.convertSuggestionToTask(suggestionId, userId);

        assertEquals(List.of(user2Id), captor.getValue().getAssigneeIds(), "Phải gán đúng user2 (student) thay vì user1 (PM)");
    }

    @Test
    @DisplayName("Gợi ý từ Chat có @Mention: Phân giải chuẩn xác theo người được nhắc tên")
    void testConvertSuggestionToTask_DisambiguateAssignee_ByChatMention() {
        UUID suggestionId = UUID.randomUUID();
        UUID user1Id = UUID.randomUUID();
        UUID user2Id = UUID.randomUUID();

        User user1 = User.builder().fullName("Dương Minh Tâm").email("duongminhtam199@gmail.com").build();
        user1.setId(user1Id);
        User user2 = User.builder().fullName("Duong Minh Tam").email("23110311@student.hcmute.edu.vn").build();
        user2.setId(user2Id);

        ProjectMember pm1 = ProjectMember.builder().project(testProject).user(user1).build();
        ProjectMember pm2 = ProjectMember.builder().project(testProject).user(user2).build();

        ChatMessage chatWithMention = ChatMessage.builder()
                .id(messageId)
                .project(testProject)
                .sender(user1)
                .content("@Duong Minh Tam làm xong báo mình nhé")
                .mentions(List.of(ChatMention.builder().chatMessage(testMessage).user(user2).build()))
                .build();

        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId)
                .chatMessageId(messageId)
                .type("ACTION_ITEM")
                .title("Làm xong báo mình")
                .description("Mô tả")
                .source("CHAT")
                .sourceReference("tham chiếu")
                .status("PENDING")
                .suggestedAssignee("Duong Minh Tam")
                .build();

        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(chatWithMention));
        doNothing().when(projectSecurityService).requireProjectManager(testProject, userId);
        when(projectMemberRepository.findByProjectIdAndStatusWithUser(projectId, ProjectMemberStatus.ACTIVE))
                .thenReturn(List.of(pm1, pm2));

        org.mockito.ArgumentCaptor<com.tntask.modules.task.dto.CreateTaskRequest> captor =
                org.mockito.ArgumentCaptor.forClass(com.tntask.modules.task.dto.CreateTaskRequest.class);
        when(aiSuggestionRepository.markAcceptedIfPending(any())).thenReturn(1);
        when(taskService.createTask(eq(projectId), eq(userId), captor.capture()))
                .thenReturn(TaskDetailResponse.builder().id(UUID.randomUUID()).projectId(projectId).title("Làm xong báo mình").build());
        when(aiSuggestionRepository.save(any())).thenReturn(suggestion);
        when(aiTraceLinkRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        aiExtractionService.convertSuggestionToTask(suggestionId, userId);

        assertEquals(List.of(user2Id), captor.getValue().getAssigneeIds(), "Phải ưu tiên người được @mention trong ChatMessage");
    }

    // ===== Phiên 2 (#31): chặn project đã xóa =====

    private AppException deletedProject() {
        return new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", org.springframework.http.HttpStatus.NOT_FOUND);
    }

    @Test
    void extractActionItemsFromMessage_DeletedProject_NotFound() {
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(projectSecurityService.getAccessibleProject(projectId)).thenThrow(deletedProject());

        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.extractActionItemsFromMessage(messageId, userId));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    void extractSignalsFromMeeting_DeletedProject_NotFound() {
        UUID meetingId = UUID.randomUUID();
        Meeting meeting = Meeting.builder().project(testProject).organizer(testUser).title("Họp").build();
        meeting.setId(meetingId);
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(projectSecurityService.getAccessibleProject(projectId)).thenThrow(deletedProject());

        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.extractSignalsFromMeeting(meetingId, userId));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    void rejectSuggestion_DeletedProject_NotFound() {
        UUID suggestionId = UUID.randomUUID();
        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId).chatMessageId(messageId).title("x").status("PENDING").build();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(projectSecurityService.getAccessibleProject(projectId)).thenThrow(deletedProject());

        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.rejectSuggestion(suggestionId, userId));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
        verify(aiSuggestionRepository, never()).save(any());
    }

    // ===== Phiên 4 (#8): tạm khóa / lưu trữ chặn thao tác ghi =====

    private AppException notWritable() {
        return new AppException("Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: x", HttpStatus.FORBIDDEN);
    }

    @Test
    void extractActionItemsFromMessage_NotWritable_Rejected() {
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doThrow(notWritable()).when(projectSecurityService).precheckWritable(testProject);

        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.extractActionItemsFromMessage(messageId, userId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(geminiAiClient, never()).generate(any());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    void extractFromMessage_RequireWritableAfterAi() {
        // #62: không giữ khóa hàng trong lúc chờ Gemini; khóa + kiểm tra lại ngay trước khi lưu
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId)).thenReturn(Collections.emptyList());
        when(geminiAiClient.generate(anyString())).thenReturn(null);
        lenient().when(aiSuggestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        aiExtractionService.extractActionItemsFromMessage(messageId, userId);

        org.mockito.InOrder order = inOrder(projectSecurityService, geminiAiClient, aiSuggestionRepository);
        order.verify(projectSecurityService).precheckWritable(testProject);
        order.verify(geminiAiClient).generate(anyString());
        order.verify(projectSecurityService).requireWritable(testProject);
        order.verify(aiSuggestionRepository).saveAll(any());
    }

    @Test
    void extractFromMessage_SuspendedDuringAi_NotSaved() {
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId)).thenReturn(Collections.emptyList());
        when(geminiAiClient.generate(anyString())).thenReturn(null);
        doThrow(notWritable()).when(projectSecurityService).requireWritable(testProject);

        assertThrows(AppException.class, () -> aiExtractionService.extractActionItemsFromMessage(messageId, userId));

        verify(aiSuggestionRepository, never()).saveAll(any());
    }

    @Test
    void extractSignalsFromMeeting_NotWritable_Rejected() {
        UUID meetingId = UUID.randomUUID();
        Meeting meeting = Meeting.builder().project(testProject).organizer(testUser).title("Họp").build();
        meeting.setId(meetingId);
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        doThrow(notWritable()).when(projectSecurityService).precheckWritable(testProject);

        assertThrows(AppException.class, () -> aiExtractionService.extractSignalsFromMeeting(meetingId, userId));

        verify(geminiAiClient, never()).generate(any());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    void rejectSuggestion_NotWritable_Rejected() {
        UUID suggestionId = UUID.randomUUID();
        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId).chatMessageId(messageId).title("x").status("PENDING").build();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doThrow(notWritable()).when(projectSecurityService).requireWritable(testProject);

        assertThrows(AppException.class, () -> aiExtractionService.rejectSuggestion(suggestionId, userId));

        assertEquals("PENDING", suggestion.getStatus());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    void convertSuggestionToTask_NotWritable_Rejected() {
        UUID suggestionId = UUID.randomUUID();
        AiSuggestion suggestion = AiSuggestion.builder()
                .id(suggestionId).chatMessageId(messageId).title("x").status("PENDING").build();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doThrow(notWritable()).when(projectSecurityService).requireWritable(testProject);

        assertThrows(AppException.class, () -> aiExtractionService.convertSuggestionToTask(suggestionId, userId));

        verify(taskService, never()).createTask(any(), any(), any());
        assertEquals("PENDING", suggestion.getStatus());
    }

    // ===== Phiên 6 (#27): BR-AI-02 cho mọi nguồn, canReview =====

    private AiSuggestion pendingChatSuggestion(UUID id) {
        return AiSuggestion.builder()
                .id(id).chatMessageId(messageId).type("ACTION_ITEM").title("Fix lỗi tải ảnh")
                .description("Mô tả").source("CHAT").sourceReference("ref").status("PENDING").build();
    }

    @Test
    void convertSuggestionToTask_ChatSuggestion_MemberForbidden() {
        UUID suggestionId = UUID.randomUUID();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(pendingChatSuggestion(suggestionId)));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doThrow(new AppException("Chỉ PM", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectManager(testProject, userId);
        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.convertSuggestionToTask(suggestionId, userId));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(taskService, never()).createTask(any(), any(), any());
    }

    @Test
    void rejectSuggestion_ChatSuggestion_MemberForbidden() {
        UUID suggestionId = UUID.randomUUID();
        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(pendingChatSuggestion(suggestionId)));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        doThrow(new AppException("Chỉ PM", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectManager(testProject, userId);
        assertThrows(AppException.class, () -> aiExtractionService.rejectSuggestion(suggestionId, userId));
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    void getSuggestionsForMessage_Member_CanReviewFalse() {
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(projectSecurityService.getCurrentUserRole(testProject, userId)).thenReturn(ProjectRole.PROJECT_MEMBER);
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId))
                .thenReturn(List.of(pendingChatSuggestion(UUID.randomUUID())));
        List<AiSuggestionResponse> result = aiExtractionService.getSuggestionsForMessage(messageId, userId);
        assertEquals(1, result.size());
        assertFalse(result.get(0).isCanReview());
    }

    @Test
    void getSuggestionsForMeeting_Manager_CanReviewTrue() {
        UUID meetingId = UUID.randomUUID();
        Meeting meeting = Meeting.builder().project(testProject).organizer(testUser).title("Họp").build();
        meeting.setId(meetingId);
        MeetingTranscript transcript = MeetingTranscript.builder().meeting(meeting).content("x").build();
        transcript.setId(UUID.randomUUID());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingTranscriptRepository.findByMeetingId(meetingId)).thenReturn(Optional.of(transcript));
        when(projectSecurityService.getCurrentUserRole(testProject, userId)).thenReturn(ProjectRole.PROJECT_MANAGER);
        when(aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(transcript.getId()))
                .thenReturn(List.of(AiSuggestion.builder().id(UUID.randomUUID()).meetingTranscriptId(transcript.getId())
                        .type("ACTION_ITEM").title("Việc").status("PENDING").build()));
        List<AiSuggestionResponse> result = aiExtractionService.getSuggestionsForMeeting(meetingId, userId);
        assertTrue(result.get(0).isCanReview());
    }

    // ===== Phiên 6 (#28): chỉ chuyển gợi ý PENDING, chống đồng thời, giới hạn loại =====

    private void stubChatSource(AiSuggestion s) {
        when(aiSuggestionRepository.findById(s.getId())).thenReturn(Optional.of(s));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
    }

    @Test
    void convertSuggestionToTask_Rejected_BadRequest() {
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setStatus("REJECTED");
        when(aiSuggestionRepository.findById(s.getId())).thenReturn(Optional.of(s));
        AppException ex = assertThrows(AppException.class, () -> aiExtractionService.convertSuggestionToTask(s.getId(), userId));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskService, never()).createTask(any(), any(), any());
    }

    @Test
    void convertSuggestionToTask_Edited_BadRequest() {
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setStatus("EDITED");
        when(aiSuggestionRepository.findById(s.getId())).thenReturn(Optional.of(s));
        AppException ex = assertThrows(AppException.class, () -> aiExtractionService.convertSuggestionToTask(s.getId(), userId));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(taskService, never()).createTask(any(), any(), any());
    }

    @Test
    void convertSuggestionToTask_DecisionType_BadRequest() {
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setType("DECISION");
        stubChatSource(s);
        AppException ex = assertThrows(AppException.class, () -> aiExtractionService.convertSuggestionToTask(s.getId(), userId));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(aiSuggestionRepository, never()).markAcceptedIfPending(any());
        verify(taskService, never()).createTask(any(), any(), any());
    }

    @Test
    void convertSuggestionToTask_ConcurrentConvert_Conflict() {
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        stubChatSource(s);
        when(aiSuggestionRepository.markAcceptedIfPending(s.getId())).thenReturn(0);
        AppException ex = assertThrows(AppException.class, () -> aiExtractionService.convertSuggestionToTask(s.getId(), userId));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(taskService, never()).createTask(any(), any(), any());
    }

    @Test
    void convertSuggestionToTask_Success_SavesAcceptedAndRelatedTask() {
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        stubChatSource(s);
        UUID taskId = UUID.randomUUID();
        when(aiSuggestionRepository.markAcceptedIfPending(s.getId())).thenReturn(1);
        when(taskService.createTask(eq(projectId), eq(userId), any()))
                .thenReturn(TaskDetailResponse.builder().id(taskId).projectId(projectId).title("x").build());
        org.mockito.ArgumentCaptor<AiSuggestion> captor = org.mockito.ArgumentCaptor.forClass(AiSuggestion.class);
        when(aiSuggestionRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));
        aiExtractionService.convertSuggestionToTask(s.getId(), userId);
        assertEquals("ACCEPTED", captor.getValue().getStatus());
        assertEquals(taskId, captor.getValue().getRelatedTaskId());
        org.mockito.InOrder inOrder = inOrder(aiSuggestionRepository, taskService);
        inOrder.verify(aiSuggestionRepository).markAcceptedIfPending(s.getId());
        inOrder.verify(taskService).createTask(eq(projectId), eq(userId), any());
    }

    // ===== Phiên 6 (#28, #29): trích xuất lại, guardrail, chuẩn hóa Gemini =====

    private Meeting meetingWithTranscript(UUID meetingId, MeetingTranscript[] out, String content) {
        Meeting meeting = Meeting.builder().project(testProject).organizer(testUser).title("Họp").build();
        meeting.setId(meetingId);
        MeetingTranscript transcript = MeetingTranscript.builder().meeting(meeting).content(content)
                .processingStatus(TranscriptStatus.COMPLETED).build();
        transcript.setId(UUID.randomUUID());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingTranscriptRepository.findByMeetingId(meetingId)).thenReturn(Optional.of(transcript));
        out[0] = transcript;
        return meeting;
    }

    private java.util.Map<String, Object> geminiItem(String type, String title, String description, String sourceRef) {
        java.util.Map<String, Object> m = new java.util.HashMap<>();
        if (type != null) m.put("type", type);
        m.put("title", title);
        m.put("description", description);
        m.put("sourceReference", sourceRef);
        return m;
    }

    @SuppressWarnings("unchecked")
    private void stubGemini(List<java.util.Map<String, Object>> items) throws Exception {
        when(geminiAiClient.generate(anyString())).thenReturn("[{}]");
        when(objectMapper.readValue(anyString(), any(com.fasterxml.jackson.core.type.TypeReference.class))).thenReturn(items);
    }

    @Test
    void extractActionItemsFromMessage_MultilineNonWork_Blocked() throws Exception {
        ChatMessage casual = ChatMessage.builder().id(UUID.randomUUID()).project(testProject).sender(testUser)
                .content("Tối nay\nđi nhậu cả nhóm nhé").sentAt(Instant.now()).build();
        when(chatMessageRepository.findById(casual.getId())).thenReturn(Optional.of(casual));
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(casual.getId())).thenReturn(Collections.emptyList());
        stubGemini(List.of(geminiItem(null, "Đặt bàn tối nay", "Tối nay\nđi nhậu cả nhóm", null)));
        List<AiSuggestionResponse> result = aiExtractionService.extractActionItemsFromMessage(casual.getId(), userId);
        assertTrue(result.isEmpty());
        verify(aiSuggestionRepository, never()).saveAll(any());
    }

    @Test
    void extractSignalsFromMeeting_SavesOnlyGuardrailFiltered() {
        UUID meetingId = UUID.randomUUID();
        MeetingTranscript[] t = new MeetingTranscript[1];
        meetingWithTranscript(meetingId, t, "[01:00] Cafe Team: cần sửa form đăng nhập trước thứ Sáu");
        when(aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(t[0].getId())).thenReturn(Collections.emptyList());
        aiExtractionService.extractSignalsFromMeeting(meetingId, userId);
        verify(aiSuggestionRepository, never()).saveAll(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void extractSignalsFromMeeting_Rerun_KeepsProcessedDeletesPending() throws Exception {
        UUID meetingId = UUID.randomUUID();
        MeetingTranscript[] t = new MeetingTranscript[1];
        meetingWithTranscript(meetingId, t, "[00:10] Minh: cần viết API meeting");
        UUID tid = t[0].getId();
        // Sau câu DELETE có điều kiện chỉ còn các gợi ý đã xử lý (#68)
        List<AiSuggestion> processed = List.of(
                AiSuggestion.builder().id(UUID.randomUUID()).meetingTranscriptId(tid).type("ACTION_ITEM").title("Đã nhận").status("ACCEPTED").build(),
                AiSuggestion.builder().id(UUID.randomUUID()).meetingTranscriptId(tid).type("ACTION_ITEM").title("Việc cần làm: sửa lỗi đăng nhập").status("REJECTED").build(),
                AiSuggestion.builder().id(UUID.randomUUID()).meetingTranscriptId(tid).type("RISK").title("Đã sửa tay").status("EDITED").build());
        when(aiSuggestionRepository.findPendingKeysByMeetingTranscriptId(tid)).thenReturn(List.of(keyView("ACTION_ITEM", "Cũ đang chờ")));
        when(aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(tid)).thenReturn(processed);
        stubGemini(List.of(
                geminiItem("ACTION_ITEM", "VIỆC CẦN LÀM: SỬA LỖI ĐĂNG NHẬP", "Sửa lỗi đăng nhập", "[00:10] Minh: sửa lỗi"),
                geminiItem("ACTION_ITEM", "Viết API meeting", "Viết API cho module meeting", "[00:10] Minh: cần viết API meeting")));
        org.mockito.ArgumentCaptor<List<AiSuggestion>> saved = org.mockito.ArgumentCaptor.forClass(List.class);
        when(aiSuggestionRepository.saveAll(saved.capture())).thenAnswer(inv -> inv.getArgument(0));
        List<AiSuggestionResponse> result = aiExtractionService.extractSignalsFromMeeting(meetingId, userId);
        verify(aiSuggestionRepository).deletePendingByMeetingTranscriptId(tid);
        verify(aiSuggestionRepository, never()).deleteAll(any());
        assertEquals(1, saved.getValue().size());
        assertEquals("Viết API meeting", saved.getValue().get(0).getTitle());
        assertEquals(4, result.size()); // 1 mới + 3 đã xử lý
    }

    @Test
    void extractSignalsFromMeeting_GeminiMissingAndOversizedFields_Normalized() throws Exception {
        UUID meetingId = UUID.randomUUID();
        MeetingTranscript[] t = new MeetingTranscript[1];
        meetingWithTranscript(meetingId, t, "[00:10] Minh: cần viết API meeting");
        when(aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(t[0].getId())).thenReturn(Collections.emptyList());
        java.util.Map<String, Object> item = geminiItem("ACTION_ITEM", "Viết API meeting", null, "[00:10] " + "a".repeat(600));
        item.put("suggestedPriority", "critical");
        item.put("suggestedAssignee", "b".repeat(300));
        stubGemini(List.of(item));
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        List<AiSuggestionResponse> result = aiExtractionService.extractSignalsFromMeeting(meetingId, userId);
        assertEquals(1, result.size());
        AiSuggestionResponse r = result.get(0);
        assertEquals("Viết API meeting", r.getDescription());
        assertEquals(500, r.getSourceReference().length());
        assertTrue(List.of("URGENT", "HIGH", "MEDIUM", "LOW").contains(r.getSuggestedPriority()));
        assertTrue(r.getSuggestedAssignee().length() <= 255);
    }

    @Test
    void extractActionItemsFromMessage_GeminiNullDescription_Normalized() throws Exception {
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId)).thenReturn(Collections.emptyList());
        stubGemini(List.of(geminiItem(null, "Cấu hình Redis Sentinel", null, null)));
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        List<AiSuggestionResponse> result = aiExtractionService.extractActionItemsFromMessage(messageId, userId);
        assertEquals(1, result.size());
        assertEquals("Cấu hình Redis Sentinel", result.get(0).getDescription());
    }

    // ===== Phiên 6 (#30): assignee chỉ là thành viên ACTIVE =====

    private List<UUID> convertAndCaptureAssignees(AiSuggestion s, ChatMessage source, List<ProjectMember> activeMembers) {
        when(aiSuggestionRepository.findById(s.getId())).thenReturn(Optional.of(s));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(source));
        when(aiSuggestionRepository.markAcceptedIfPending(s.getId())).thenReturn(1);
        when(projectMemberRepository.findByProjectIdAndStatusWithUser(projectId, ProjectMemberStatus.ACTIVE)).thenReturn(activeMembers);
        org.mockito.ArgumentCaptor<com.tntask.modules.task.dto.CreateTaskRequest> captor =
                org.mockito.ArgumentCaptor.forClass(com.tntask.modules.task.dto.CreateTaskRequest.class);
        when(taskService.createTask(eq(projectId), eq(userId), captor.capture()))
                .thenReturn(TaskDetailResponse.builder().id(UUID.randomUUID()).projectId(projectId).title("x").build());
        when(aiSuggestionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        aiExtractionService.convertSuggestionToTask(s.getId(), userId);
        return captor.getValue().getAssigneeIds();
    }

    @Test
    void resolveAssignee_MentionedNonMember_FallsBackToConverter() {
        User outsider = User.builder().fullName("Người Ngoài").email("outsider@x.com").build();
        outsider.setId(UUID.randomUUID());
        User other = User.builder().fullName("Thành Viên Khác").email("other@x.com").build();
        other.setId(UUID.randomUUID());
        ChatMessage msg = ChatMessage.builder().id(messageId).project(testProject).sender(testUser)
                .content("@Người Ngoài làm nhé")
                .mentions(List.of(ChatMention.builder().user(outsider).build())).build();
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setSuggestedAssignee("Người Ngoài");
        List<UUID> ids = convertAndCaptureAssignees(s, msg,
                List.of(ProjectMember.builder().project(testProject).user(other).build()));
        assertEquals(List.of(userId), ids);
    }

    @Test
    void resolveAssignee_SenderNoLongerMember_FallsBackToConverter() {
        User formerSender = User.builder().fullName("Cựu Thành Viên").email("former@x.com").build();
        formerSender.setId(UUID.randomUUID());
        User other = User.builder().fullName("Thành Viên Khác").email("other@x.com").build();
        other.setId(UUID.randomUUID());
        ChatMessage msg = ChatMessage.builder().id(messageId).project(testProject).sender(formerSender)
                .content("Tôi sẽ sửa lỗi đăng nhập").build();
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setSuggestedAssignee("Cựu Thành Viên");
        List<UUID> ids = convertAndCaptureAssignees(s, msg,
                List.of(ProjectMember.builder().project(testProject).user(other).build()));
        assertEquals(List.of(userId), ids);
    }

    // ===== Phiên 10a (#71): owner workspace là ứng viên assignee =====

    @Test
    void resolveAssignee_WorkspaceOwnerWithoutMemberRow_Matched() {
        User other = User.builder().fullName("Thành Viên Khác").email("other@x.com").build();
        other.setId(UUID.randomUUID());
        User owner = User.builder().fullName("Chủ Workspace").email("owner@x.com").build();
        owner.setId(UUID.randomUUID());
        when(projectSecurityService.getUserIdsWithProjectAccess(testProject)).thenReturn(java.util.Set.of(other.getId(), owner.getId()));
        when(userRepository.findAllById(argThat(ids -> {
            List<UUID> list = new java.util.ArrayList<>();
            ids.forEach(list::add);
            return list.equals(List.of(owner.getId()));
        }))).thenReturn(List.of(owner));
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setSuggestedAssignee("Chủ Workspace");
        List<UUID> ids = convertAndCaptureAssignees(s, testMessage,
                List.of(ProjectMember.builder().project(testProject).user(other).build()));
        assertEquals(List.of(owner.getId()), ids);
    }

    @Test
    void resolveAssignee_LockedOwner_FallsBackToConverter() {
        User other = User.builder().fullName("Thành Viên Khác").email("other@x.com").build();
        other.setId(UUID.randomUUID());
        User owner = User.builder().fullName("Chủ Workspace").email("owner@x.com")
                .status(com.tntask.modules.auth.entity.UserStatus.LOCKED).build();
        owner.setId(UUID.randomUUID());
        when(projectSecurityService.getUserIdsWithProjectAccess(testProject)).thenReturn(java.util.Set.of(other.getId(), owner.getId()));
        when(userRepository.findAllById(any())).thenReturn(List.of(owner));
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setSuggestedAssignee("Chủ Workspace");
        List<UUID> ids = convertAndCaptureAssignees(s, testMessage,
                List.of(ProjectMember.builder().project(testProject).user(other).build()));
        assertEquals(List.of(userId), ids);
    }

    @Test
    void resolveAssignee_OwnerAlsoMember_NotLoadedTwice() {
        User other = User.builder().fullName("Thành Viên Khác").email("other@x.com").build();
        other.setId(UUID.randomUUID());
        when(projectSecurityService.getUserIdsWithProjectAccess(testProject)).thenReturn(java.util.Set.of(other.getId()));
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setSuggestedAssignee("Thành Viên Khác");
        List<UUID> ids = convertAndCaptureAssignees(s, testMessage,
                List.of(ProjectMember.builder().project(testProject).user(other).build()));
        assertEquals(List.of(other.getId()), ids);
        verify(userRepository, never()).findAllById(any());
    }

    // ===== Phiên 6, review cuối: guardrail theo từng gợi ý, từ chối nguyên tử =====

    @Test
    void extractActionItemsFromMessage_WorkListWithCasualLine_KeepsWorkItems() {
        ChatMessage msg = ChatMessage.builder().id(UUID.randomUUID()).project(testProject).sender(testUser)
                .content("Việc tuần này:\n- Viết báo cáo tiến độ\n- Chuẩn bị slide demo\nXong cả nhóm đi ăn trưa nhé")
                .sentAt(Instant.now()).build();
        when(chatMessageRepository.findById(msg.getId())).thenReturn(Optional.of(msg));
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(msg.getId())).thenReturn(Collections.emptyList());
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        List<AiSuggestionResponse> result = aiExtractionService.extractActionItemsFromMessage(msg.getId(), userId);
        assertTrue(result.stream().anyMatch(r -> r.getTitle().contains("Viết báo cáo tiến độ")));
        assertTrue(result.stream().anyMatch(r -> r.getTitle().contains("Chuẩn bị slide demo")));
        assertTrue(result.stream().noneMatch(r -> r.getTitle().contains("ăn trưa")));
    }

    @Test
    void rejectSuggestion_ConcurrentlyProcessed_Conflict() {
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        stubChatSource(s);
        when(aiSuggestionRepository.markRejectedIfPending(s.getId())).thenReturn(0);
        AppException ex = assertThrows(AppException.class, () -> aiExtractionService.rejectSuggestion(s.getId(), userId));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(aiSuggestionRepository, never()).save(any());
    }

    // ===== #46 =====

    @Test
    void resolveAssignee_SkipsLockedCandidate() {
        User locked = User.builder().fullName("Bị Khóa").email("locked@x.com")
                .status(com.tntask.modules.auth.entity.UserStatus.LOCKED).build();
        locked.setId(UUID.randomUUID());
        ChatMessage msg = ChatMessage.builder().id(messageId).project(testProject).sender(testUser)
                .content("Bị Khóa làm báo cáo nhé").build();
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        s.setSuggestedAssignee("Bị Khóa");
        List<UUID> ids = convertAndCaptureAssignees(s, msg,
                List.of(ProjectMember.builder().project(testProject).user(locked).build()));
        assertEquals(List.of(userId), ids);
    }

    // ===== #44 =====

    @Test
    void convertSuggestionToTask_LogsTaskIdAsResource() {
        UUID taskId = UUID.randomUUID();
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        when(aiSuggestionRepository.findById(s.getId())).thenReturn(Optional.of(s));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(aiSuggestionRepository.markAcceptedIfPending(any())).thenReturn(1);
        when(taskService.createTask(eq(projectId), eq(userId), any()))
                .thenReturn(TaskDetailResponse.builder().id(taskId).projectId(projectId).title("Fix lỗi tải ảnh").build());
        when(aiSuggestionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        aiExtractionService.convertSuggestionToTask(s.getId(), userId);

        verify(activityLogService).log(eq(userId), eq(projectId), eq(com.tntask.modules.activitylog.entity.ActivityAction.AI_PROPOSAL_CONFIRMED), eq("AI_SUGGESTION"),
                eq(taskId), any(), contains(s.getId().toString()));
    }

    @Test
    void rejectSuggestion_Logs() {
        AiSuggestion s = pendingChatSuggestion(UUID.randomUUID());
        when(aiSuggestionRepository.findById(s.getId())).thenReturn(Optional.of(s));
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(aiSuggestionRepository.markRejectedIfPending(any())).thenReturn(1);
        when(aiSuggestionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        aiExtractionService.rejectSuggestion(s.getId(), userId);

        verify(activityLogService).log(eq(userId), eq(projectId), eq(com.tntask.modules.activitylog.entity.ActivityAction.AI_PROPOSAL_REJECTED), eq("AI_SUGGESTION"),
                eq(s.getId()), eq(s.getTitle()), any());
    }

    // ===== #45: AI_SUGGESTION_PENDING =====

    @Test
    void extract_NotifiesManagersExceptActor() {
        UUID pm2 = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(testMessage));
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId)).thenReturn(Collections.emptyList());
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(projectSecurityService.getManagerUserIds(testProject)).thenReturn(java.util.Set.of(userId, pm2, owner));

        List<AiSuggestionResponse> saved = aiExtractionService.extractActionItemsFromMessage(messageId, userId);

        assertTrue(saved.size() >= 2);
        verify(notificationService).createNotification(eq(pm2), eq("AI_SUGGESTION_PENDING"), any(), any(), eq("CHAT_MESSAGE"), eq(messageId));
        verify(notificationService).createNotification(eq(owner), eq("AI_SUGGESTION_PENDING"), any(), any(), eq("CHAT_MESSAGE"), eq(messageId));
        verify(notificationService, never()).createNotification(eq(userId), any(), any(), any(), any(), any());
    }

    @Test
    void extract_NoPendingSaved_NoNotification() {
        ChatMessage casual = ChatMessage.builder().id(UUID.randomUUID()).project(testProject).sender(testUser)
                .content("đi ăn tối với tôi không Ara").sentAt(java.time.Instant.now()).build();
        when(chatMessageRepository.findById(casual.getId())).thenReturn(Optional.of(casual));
        when(aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(casual.getId())).thenReturn(Collections.emptyList());
        lenient().when(projectSecurityService.getManagerUserIds(testProject)).thenReturn(java.util.Set.of(UUID.randomUUID()));

        aiExtractionService.extractActionItemsFromMessage(casual.getId(), userId);

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
    }

    @Test
    void extractMeeting_NotifiesManagers() {
        UUID pm2 = UUID.randomUUID();
        UUID meetingId = UUID.randomUUID();
        Meeting meeting = Meeting.builder().project(testProject).organizer(testUser).title("Họp").build();
        meeting.setId(meetingId);
        MeetingTranscript transcript = MeetingTranscript.builder().meeting(meeting)
                .content("[05:45] Minh: Cần hoàn thành API Meeting trước thứ Sáu")
                .processingStatus(com.tntask.modules.meeting.entity.TranscriptStatus.COMPLETED).build();
        transcript.setId(UUID.randomUUID());
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        when(meetingTranscriptRepository.findByMeetingId(meetingId)).thenReturn(Optional.of(transcript));
        lenient().when(aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(transcript.getId())).thenReturn(Collections.emptyList());
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(projectSecurityService.getManagerUserIds(testProject)).thenReturn(java.util.Set.of(pm2));

        aiExtractionService.extractSignalsFromMeeting(meetingId, userId);

        verify(notificationService).createNotification(eq(pm2), eq("AI_SUGGESTION_PENDING"), any(), any(), eq("MEETING"), eq(meetingId));
    }

    // ===== Phiên 10a (#68, #78): trích xuất lại cuộc họp =====

    private com.tntask.modules.ai.suggestion.repository.AiSuggestionKeyView keyView(String type, String title) {
        return new com.tntask.modules.ai.suggestion.repository.AiSuggestionKeyView() {
            @Override public String getType() { return type; }
            @Override public String getTitle() { return title; }
        };
    }

    @Test
    void extractSignalsFromMeeting_DeletesPendingBeforeReadingProcessed() throws Exception {
        UUID meetingId = UUID.randomUUID();
        MeetingTranscript[] t = new MeetingTranscript[1];
        meetingWithTranscript(meetingId, t, "[00:10] Minh: cần viết API meeting");
        UUID tid = t[0].getId();
        // PM vừa chấp nhận gợi ý ngay trước câu DELETE: hàng còn lại, trạng thái ACCEPTED
        AiSuggestion accepted = AiSuggestion.builder().id(UUID.randomUUID()).meetingTranscriptId(tid)
                .type("ACTION_ITEM").title("Viết API meeting").status("ACCEPTED").build();
        when(aiSuggestionRepository.findPendingKeysByMeetingTranscriptId(tid)).thenReturn(List.of(keyView("ACTION_ITEM", "Viết API meeting")));
        when(aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(tid)).thenReturn(List.of(accepted));
        stubGemini(List.of(geminiItem("ACTION_ITEM", "Viết API meeting", "Viết API cho module meeting", "[00:10] Minh: cần viết API meeting")));

        List<AiSuggestionResponse> result = aiExtractionService.extractSignalsFromMeeting(meetingId, userId);

        org.mockito.InOrder order = inOrder(aiSuggestionRepository);
        order.verify(aiSuggestionRepository).findPendingKeysByMeetingTranscriptId(tid);
        order.verify(aiSuggestionRepository).deletePendingByMeetingTranscriptId(tid);
        order.verify(aiSuggestionRepository).findByMeetingTranscriptIdOrderByCreatedAtDesc(tid);
        verify(aiSuggestionRepository, never()).saveAll(any());
        verify(aiSuggestionRepository, never()).deleteAll(any());
        assertEquals(1, result.size());
        assertEquals("ACCEPTED", result.get(0).getStatus());
    }

    @Test
    void extractSignalsFromMeeting_DeletesPendingOnlyAfterGeminiCall() throws Exception {
        // Review cuối 10a: không giữ khóa hàng gợi ý PENDING trong lúc chờ Gemini (convert/reject sẽ bị treo)
        UUID meetingId = UUID.randomUUID();
        MeetingTranscript[] t = new MeetingTranscript[1];
        meetingWithTranscript(meetingId, t, "[00:10] Minh: cần viết API meeting");
        UUID tid = t[0].getId();
        stubGemini(List.of(geminiItem("ACTION_ITEM", "Viết API meeting", "Viết API cho module meeting", "[00:10] Minh: cần viết API meeting")));
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        aiExtractionService.extractSignalsFromMeeting(meetingId, userId);

        org.mockito.InOrder order = inOrder(geminiAiClient, aiSuggestionRepository);
        order.verify(geminiAiClient).generate(anyString());
        order.verify(aiSuggestionRepository).findPendingKeysByMeetingTranscriptId(tid);
        order.verify(aiSuggestionRepository).deletePendingByMeetingTranscriptId(tid);
    }

    @Test
    void extractSignalsFromMeeting_LocksTranscriptBeforeDeleting() throws Exception {
        // Review cuối 10a: hai lần trích xuất đồng thời phải chạy lần lượt, không lưu gợi ý trùng
        UUID meetingId = UUID.randomUUID();
        MeetingTranscript[] t = new MeetingTranscript[1];
        meetingWithTranscript(meetingId, t, "[00:10] Minh: cần viết API meeting");
        UUID tid = t[0].getId();
        stubGemini(List.of(geminiItem("ACTION_ITEM", "Viết API meeting", "Viết API cho module meeting", "[00:10] Minh: cần viết API meeting")));
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        aiExtractionService.extractSignalsFromMeeting(meetingId, userId);

        org.mockito.InOrder order = inOrder(projectSecurityService, meetingTranscriptRepository, aiSuggestionRepository);
        order.verify(projectSecurityService).requireWritable(testProject);
        order.verify(meetingTranscriptRepository).lockById(tid);
        order.verify(aiSuggestionRepository).findPendingKeysByMeetingTranscriptId(tid);
        order.verify(aiSuggestionRepository).deletePendingByMeetingTranscriptId(tid);
        order.verify(aiSuggestionRepository).findByMeetingTranscriptIdOrderByCreatedAtDesc(tid);
    }

    @Test
    void extractSignalsFromMeeting_SameSuggestionsAsBefore_NoNotification() throws Exception {
        UUID meetingId = UUID.randomUUID();
        MeetingTranscript[] t = new MeetingTranscript[1];
        meetingWithTranscript(meetingId, t, "[00:10] Minh: cần viết API meeting");
        UUID tid = t[0].getId();
        when(aiSuggestionRepository.findPendingKeysByMeetingTranscriptId(tid)).thenReturn(List.of(keyView("ACTION_ITEM", "Viết API meeting")));
        stubGemini(List.of(geminiItem("ACTION_ITEM", "Viết API meeting", "Viết API cho module meeting", "[00:10] Minh: cần viết API meeting")));
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(projectSecurityService.getManagerUserIds(testProject)).thenReturn(java.util.Set.of(UUID.randomUUID()));

        List<AiSuggestionResponse> result = aiExtractionService.extractSignalsFromMeeting(meetingId, userId);

        assertEquals(1, result.size());
        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
    }

    @Test
    void extractSignalsFromMeeting_OneNewSuggestion_NotifiesCountOne() throws Exception {
        UUID meetingId = UUID.randomUUID();
        UUID pm2 = UUID.randomUUID();
        MeetingTranscript[] t = new MeetingTranscript[1];
        meetingWithTranscript(meetingId, t, "[00:10] Minh: cần viết API meeting");
        UUID tid = t[0].getId();
        when(aiSuggestionRepository.findPendingKeysByMeetingTranscriptId(tid)).thenReturn(List.of(keyView("ACTION_ITEM", "Viết API meeting")));
        stubGemini(List.of(
                geminiItem("ACTION_ITEM", "Viết API meeting", "Viết API cho module meeting", "[00:10] Minh: cần viết API meeting"),
                geminiItem("ACTION_ITEM", "Sửa lỗi đăng nhập", "Sửa lỗi đăng nhập của API", "[00:20] Minh: sửa lỗi đăng nhập")));
        when(aiSuggestionRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(projectSecurityService.getManagerUserIds(testProject)).thenReturn(java.util.Set.of(pm2));

        List<AiSuggestionResponse> result = aiExtractionService.extractSignalsFromMeeting(meetingId, userId);

        assertEquals(2, result.size());
        verify(notificationService).createNotification(eq(pm2), eq("AI_SUGGESTION_PENDING"), any(),
                argThat(c -> c != null && c.startsWith("1 đề xuất AI mới")), eq("MEETING"), eq(meetingId));
    }
}
