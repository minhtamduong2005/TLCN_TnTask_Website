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



        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);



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
        when(aiSuggestionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AiSuggestionResponse response = aiExtractionService.rejectSuggestion(suggestionId, userId);

        assertNotNull(response);
        assertEquals("REJECTED", response.getStatus());
        verify(projectSecurityService).requireProjectMember(testProject, userId);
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
                .when(projectSecurityService).requireProjectMember(testProject, userId);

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
        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);
        when(projectMemberRepository.findByProjectIdAndStatusWithUser(projectId, ProjectMemberStatus.ACTIVE))
                .thenReturn(List.of(pm1, pm2));

        org.mockito.ArgumentCaptor<com.tntask.modules.task.dto.CreateTaskRequest> captor =
                org.mockito.ArgumentCaptor.forClass(com.tntask.modules.task.dto.CreateTaskRequest.class);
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
        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);
        when(projectMemberRepository.findByProjectIdAndStatusWithUser(projectId, ProjectMemberStatus.ACTIVE))
                .thenReturn(List.of(pm1, pm2));

        org.mockito.ArgumentCaptor<com.tntask.modules.task.dto.CreateTaskRequest> captor =
                org.mockito.ArgumentCaptor.forClass(com.tntask.modules.task.dto.CreateTaskRequest.class);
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
        doThrow(notWritable()).when(projectSecurityService).requireWritable(testProject);

        AppException ex = assertThrows(AppException.class,
                () -> aiExtractionService.extractActionItemsFromMessage(messageId, userId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(geminiAiClient, never()).generate(any());
        verify(aiSuggestionRepository, never()).save(any());
    }

    @Test
    void extractSignalsFromMeeting_NotWritable_Rejected() {
        UUID meetingId = UUID.randomUUID();
        Meeting meeting = Meeting.builder().project(testProject).organizer(testUser).title("Họp").build();
        meeting.setId(meetingId);
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        doThrow(notWritable()).when(projectSecurityService).requireWritable(testProject);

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
}
