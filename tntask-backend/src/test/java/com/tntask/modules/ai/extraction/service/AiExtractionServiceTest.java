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
import com.tntask.modules.task.dto.TaskDetailResponse;
import com.tntask.modules.task.entity.TaskPriority;
import com.tntask.modules.task.entity.TaskStatus;
import com.tntask.modules.task.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
    private AiSuggestionRepository aiSuggestionRepository;

    @Mock
    private AiTraceLinkRepository aiTraceLinkRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @Mock
    private TaskService taskService;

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
                .title("Task không cần thiết")
                .status("PENDING")
                .build();

        when(aiSuggestionRepository.findById(suggestionId)).thenReturn(Optional.of(suggestion));
        when(aiSuggestionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AiSuggestionResponse response = aiExtractionService.rejectSuggestion(suggestionId, userId);

        assertNotNull(response);
        assertEquals("REJECTED", response.getStatus());
    }
}
