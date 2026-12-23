package com.tntask.modules.chat.service;



import com.tntask.common.exception.AppException;

import com.tntask.modules.auth.entity.SystemRole;

import com.tntask.modules.auth.entity.User;

import com.tntask.modules.auth.entity.UserStatus;

import com.tntask.modules.auth.repository.UserRepository;

import com.tntask.modules.chat.dto.ChatHistoryResponse;

import com.tntask.modules.chat.dto.ChatMessageResponse;

import com.tntask.modules.chat.dto.SendMessageRequest;

import com.tntask.modules.chat.entity.ChatMessage;

import com.tntask.modules.chat.repository.ChatMentionRepository;

import com.tntask.modules.chat.repository.ChatMessageRepository;

import com.tntask.modules.chat.entity.FileAttachment;
import com.tntask.modules.chat.repository.FileAttachmentRepository;

import com.tntask.modules.project.entity.Project;

import com.tntask.modules.project.repository.ProjectRepository;

import com.tntask.modules.project.service.ProjectSecurityService;

import com.tntask.modules.task.entity.Task;

import com.tntask.modules.task.repository.TaskRepository;

import org.junit.jupiter.api.BeforeEach;

import org.junit.jupiter.api.DisplayName;

import org.junit.jupiter.api.Test;

import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;

import org.mockito.Mock;

import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Slice;

import org.springframework.data.domain.SliceImpl;

import org.springframework.messaging.simp.SimpMessagingTemplate;



import java.time.Instant;

import java.util.Collections;

import java.util.List;

import java.util.Optional;

import java.util.UUID;



import static org.junit.jupiter.api.Assertions.*;

import static org.mockito.ArgumentMatchers.any;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;

import static org.mockito.Mockito.*;



@ExtendWith(MockitoExtension.class)

class ChatServiceTest {



    @Mock

    private ChatMessageRepository chatMessageRepository;



    @Mock

    private ChatMentionRepository chatMentionRepository;



    @Mock

    private FileAttachmentRepository fileAttachmentRepository;



    @Mock

    private ProjectRepository projectRepository;



    @Mock

    private ProjectSecurityService projectSecurityService;



    @Mock

    private TaskRepository taskRepository;



    @Mock

    private UserRepository userRepository;



    @Mock

    private SimpMessagingTemplate messagingTemplate;



    @Mock

    private com.tntask.modules.auth.service.CloudinaryService cloudinaryService;



    @Mock

    private com.tntask.modules.notification.service.NotificationService notificationService;



    @InjectMocks

    private ChatServiceImpl chatService;



    private UUID userId;

    private UUID projectId;

    private User testUser;

    private Project testProject;



    @BeforeEach

    void setUp() {

        userId = UUID.randomUUID();

        projectId = UUID.randomUUID();



        testUser = User.builder()

                .email("member@tntask.com")

                .fullName("Project Member")

                .status(UserStatus.ACTIVE)

                .systemRole(SystemRole.USER)

                .build();

        testUser.setId(userId);



        testProject = Project.builder()

                .name("Core System Project")

                .build();

        testProject.setId(projectId);

    }



    @Test

    @DisplayName("Gửi tin nhắn kênh Dự án thành công và broadcast qua WebSocket")

    void testSendMessage_ProjectChannel_Success() {

        SendMessageRequest request = SendMessageRequest.builder()

                .projectId(projectId)

                .content("Chào cả team, tiến độ sprint này thế nào?")

                .build();



        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);

        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);

        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));



        ChatMessage savedEntity = ChatMessage.builder()

                .id(UUID.randomUUID())

                .project(testProject)

                .sender(testUser)

                .content(request.getContent())

                .sentAt(Instant.now())

                .build();



        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(savedEntity);



        ChatMessageResponse response = chatService.sendMessage(userId, request);



        assertNotNull(response);

        assertEquals(request.getContent(), response.getContent());

        assertEquals(projectId, response.getProjectId());

        assertNull(response.getTaskId());



        // Kiểm tra broadcast qua STOMP

        verify(messagingTemplate).convertAndSend(eq("/topic/project/" + projectId), any(ChatMessageResponse.class));

    }



    @Test

    @DisplayName("Gửi tin nhắn thảo luận trong Task thành công")

    void testSendMessage_TaskDiscussion_Success() {

        UUID taskId = UUID.randomUUID();

        Task testTask = Task.builder()

                .title("Tích hợp WebSocket")

                .projectId(projectId)

                .build();

        testTask.setId(taskId);



        SendMessageRequest request = SendMessageRequest.builder()

                .projectId(projectId)

                .taskId(taskId)

                .content("Đã hoàn thành cấu hình STOMP broker!")

                .build();



        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);

        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);

        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));

        when(taskRepository.findByIdAndDeletedAtIsNull(taskId)).thenReturn(Optional.of(testTask));



        ChatMessage savedEntity = ChatMessage.builder()

                .id(UUID.randomUUID())

                .project(testProject)

                .task(testTask)

                .sender(testUser)

                .content(request.getContent())

                .sentAt(Instant.now())

                .build();



        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(savedEntity);



        ChatMessageResponse response = chatService.sendMessage(userId, request);



        assertNotNull(response);

        assertEquals(taskId, response.getTaskId());



        // Broadcast cả kênh project và kênh task

        verify(messagingTemplate).convertAndSend(eq("/topic/project/" + projectId), any(ChatMessageResponse.class));

        verify(messagingTemplate).convertAndSend(eq("/topic/task/" + taskId), any(ChatMessageResponse.class));

    }



    @Test

    @DisplayName("Lấy lịch sử tin nhắn kênh Dự án hỗ trợ phân trang cursor")

    void testGetProjectMessages_Success() {

        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);

        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);



        ChatMessage msg1 = ChatMessage.builder()

                .id(UUID.randomUUID())

                .project(testProject)

                .sender(testUser)

                .content("Tin nhắn 1")

                .sentAt(Instant.now())

                .build();



        Slice<ChatMessage> slice = new SliceImpl<>(List.of(msg1));

        when(chatMessageRepository.findByProjectIdAndTaskIdIsNullAndParentMessageIsNullOrderBySentAtDesc(

                eq(projectId), any(Pageable.class)

        )).thenReturn(slice);



        ChatHistoryResponse history = chatService.getProjectMessages(projectId, userId, null, 20);



        assertNotNull(history);

        assertEquals(1, history.getTotalReturned());

        assertEquals("Tin nhắn 1", history.getMessages().get(0).getContent());

    }



    @Test

    @DisplayName("Lấy chuỗi câu trả lời trong Thread theo thứ tự thời gian")

    void testGetThreadReplies_Success() {

        UUID parentId = UUID.randomUUID();

        ChatMessage parentMsg = ChatMessage.builder()

                .id(parentId)

                .project(testProject)

                .sender(testUser)

                .content("Tin nhắn gốc")

                .sentAt(Instant.now().minusSeconds(100))

                .build();



        ChatMessage reply1 = ChatMessage.builder()

                .id(UUID.randomUUID())

                .project(testProject)

                .parentMessage(parentMsg)

                .sender(testUser)

                .content("Câu trả lời 1")

                .sentAt(Instant.now().minusSeconds(50))

                .build();



        when(chatMessageRepository.findById(parentId)).thenReturn(Optional.of(parentMsg));
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);

        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);

        when(chatMessageRepository.findByParentMessageIdOrderBySentAtAsc(parentId)).thenReturn(List.of(reply1));



        List<ChatMessageResponse> replies = chatService.getThreadReplies(parentId, userId);



        assertEquals(1, replies.size());

        assertEquals("Câu trả lời 1", replies.get(0).getContent());

    }



    @Test

    @DisplayName("Tải tệp đính kèm chat thành công qua CloudinaryService")

    void testUploadChatAttachment_Success() {

        org.springframework.mock.web.MockMultipartFile mockFile = new org.springframework.mock.web.MockMultipartFile(

                "file", "report.pdf", "application/pdf", "test-content".getBytes()

        );



        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);

        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);

        when(cloudinaryService.uploadFile(any(), eq("tntask/chat/" + projectId)))

                .thenReturn("https://res.cloudinary.com/tntask/image/upload/v123/report.pdf");





        com.tntask.modules.chat.dto.FileAttachmentResponse response = chatService.uploadChatAttachment(projectId, userId, mockFile);



        assertNotNull(response);

        assertEquals("report.pdf", response.getFileName());

        assertEquals("https://res.cloudinary.com/tntask/image/upload/v123/report.pdf", response.getFileUrl());

        assertEquals("application/pdf", response.getFileType());

        verify(cloudinaryService).uploadFile(mockFile, "tntask/chat/" + projectId);

    }



    @Test
    @DisplayName("Gửi tin nhắn chỉ có tệp đính kèm (nội dung rỗng) thành công")
    void testSendMessage_OnlyAttachment_Success() {
        com.tntask.modules.chat.dto.FileAttachmentRequest attReq = com.tntask.modules.chat.dto.FileAttachmentRequest.builder()
                .fileName("image.png")
                .fileUrl("https://res.cloudinary.com/test/image.png")
                .fileType("image/png")
                .fileSize(1024L)
                .build();

        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId)
                .content("")
                .attachments(List.of(attReq))
                .build();

        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(cloudinaryService.isTrustedFileUrl("https://res.cloudinary.com/test/image.png")).thenReturn(true);
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });
        when(fileAttachmentRepository.save(any(com.tntask.modules.chat.entity.FileAttachment.class))).thenAnswer(inv -> {
            com.tntask.modules.chat.entity.FileAttachment a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        ChatMessageResponse response = chatService.sendMessage(userId, request);

        assertNotNull(response);
        assertEquals("", response.getContent());
        assertEquals(1, response.getAttachments().size());
        assertEquals("image.png", response.getAttachments().get(0).getFileName());
        verify(messagingTemplate).convertAndSend(eq("/topic/project/" + projectId), any(ChatMessageResponse.class));
    }

    @Test
    @DisplayName("Gửi tin nhắn có fileUrl không đáng tin -> 400, không lưu tin nhắn")
    void sendMessage_UntrustedAttachmentUrl_BadRequest() {
        com.tntask.modules.chat.dto.FileAttachmentRequest attReq = com.tntask.modules.chat.dto.FileAttachmentRequest.builder()
                .fileName("env")
                .fileUrl("/uploads/../../.env")
                .fileType("text/plain")
                .fileSize(10L)
                .build();

        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId)
                .content("xem file")
                .attachments(List.of(attReq))
                .build();

        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(cloudinaryService.isTrustedFileUrl(any())).thenReturn(false);

        AppException ex = assertThrows(AppException.class, () -> chatService.sendMessage(userId, request));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(chatMessageRepository, never()).save(any());
        verify(fileAttachmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Gửi tin nhắn thất bại khi cả nội dung và tệp đính kèm đều rỗng")
    void testSendMessage_EmptyContentAndNoAttachments_ThrowsBadRequest() {
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId)
                .content("   ")
                .build();

        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));

        AppException ex = assertThrows(AppException.class, () -> chatService.sendMessage(userId, request));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        assertTrue(ex.getMessage().contains("không được để trống"));
    }

    // ===== Phiên 2 (#31): chặn project/task đã xóa =====

    private AppException notFound() {
        return new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", org.springframework.http.HttpStatus.NOT_FOUND);
    }

    @Test
    void getThreadReplies_DeletedProject_NotFound() {
        UUID parentId = UUID.randomUUID();
        ChatMessage parentMsg = ChatMessage.builder().id(parentId).project(testProject).sender(testUser).content("x").build();
        when(chatMessageRepository.findById(parentId)).thenReturn(Optional.of(parentMsg));
        when(projectSecurityService.getAccessibleProject(projectId)).thenThrow(notFound());

        AppException ex = assertThrows(AppException.class, () -> chatService.getThreadReplies(parentId, userId));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
        verify(chatMessageRepository, never()).findByParentMessageIdOrderBySentAtAsc(any());
    }

    @Test
    void getTaskMessages_DeletedTask_NotFound() {
        UUID taskId = UUID.randomUUID();
        when(taskRepository.findByIdAndDeletedAtIsNull(taskId)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class, () -> chatService.getTaskMessages(taskId, userId, null, 30));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void getAttachment_TaskOfDeletedProject_NotFound() {
        UUID attId = UUID.randomUUID();
        Task task = Task.builder().id(UUID.randomUUID()).projectId(projectId).title("T").build();
        FileAttachment att = FileAttachment.builder().id(attId).task(task).fileUrl("/uploads/a.txt").build();
        when(fileAttachmentRepository.findById(attId)).thenReturn(Optional.of(att));
        when(projectSecurityService.getAccessibleProject(projectId)).thenThrow(notFound());

        AppException ex = assertThrows(AppException.class, () -> chatService.getAttachment(attId, userId));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void getAttachment_NoProject_NotFound() {
        UUID attId = UUID.randomUUID();
        FileAttachment att = FileAttachment.builder().id(attId).fileUrl("/uploads/a.txt").build();
        when(fileAttachmentRepository.findById(attId)).thenReturn(Optional.of(att));

        AppException ex = assertThrows(AppException.class, () -> chatService.getAttachment(attId, userId));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void sendMessage_DeletedWorkspace_NotFound() {
        SendMessageRequest request = SendMessageRequest.builder().projectId(projectId).content("Xin chào").build();
        when(projectSecurityService.getAccessibleProject(projectId)).thenThrow(notFound());

        AppException ex = assertThrows(AppException.class, () -> chatService.sendMessage(userId, request));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
        verify(chatMessageRepository, never()).save(any());
    }

    // ===== Phiên 4 (#8): tạm khóa / lưu trữ chặn thao tác ghi =====

    @Test
    void sendMessage_NotWritable_Rejected() {
        SendMessageRequest request = SendMessageRequest.builder().projectId(projectId).content("Xin chào").build();
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        doThrow(new AppException("tạm đình chỉ", org.springframework.http.HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireWritable(testProject);

        AppException ex = assertThrows(AppException.class, () -> chatService.sendMessage(userId, request));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, ex.getStatus());
        verify(chatMessageRepository, never()).save(any());
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
    }

    @Test
    void uploadChatAttachment_NotWritable_Rejected() {
        org.springframework.mock.web.MockMultipartFile file = new org.springframework.mock.web.MockMultipartFile(
                "file", "a.txt", "text/plain", "abc".getBytes());
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        doThrow(new AppException("lưu trữ", org.springframework.http.HttpStatus.BAD_REQUEST))
                .when(projectSecurityService).requireWritable(testProject);

        assertThrows(AppException.class, () -> chatService.uploadChatAttachment(projectId, userId, file));

        verifyNoInteractions(cloudinaryService);
        verify(fileAttachmentRepository, never()).save(any());
    }

    // ===== Phiên 6 (#30): mention chỉ thành viên ACTIVE =====

    private void stubSendBasics() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });
    }

    @Test
    void sendMessage_MentionNonMember_SkippedWithoutNotification() {
        UUID outsiderId = UUID.randomUUID();
        stubSendBasics();
        when(projectSecurityService.getCurrentUserRole(testProject, outsiderId)).thenReturn(null);
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId).content("@ai đó xem giúp").mentionedUserIds(List.of(outsiderId)).build();
        ChatMessageResponse response = chatService.sendMessage(userId, request);
        verify(chatMentionRepository, never()).save(any());
        verify(notificationService, never()).createNotification(eq(outsiderId), any(), any(), any(), any(), any());
        assertTrue(response.getMentions() == null || response.getMentions().isEmpty());
    }

    @Test
    void sendMessage_MentionMember_SavedAndNotified() {
        UUID memberId = UUID.randomUUID();
        User member = User.builder().email("m2@tntask.com").fullName("Member Two").build();
        member.setId(memberId);
        stubSendBasics();
        when(projectSecurityService.getCurrentUserRole(testProject, memberId))
                .thenReturn(com.tntask.modules.project.entity.ProjectRole.PROJECT_MEMBER);
        when(userRepository.findById(memberId)).thenReturn(Optional.of(member));
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId).content("@Member Two xem giúp").mentionedUserIds(List.of(memberId, memberId)).build();
        ChatMessageResponse response = chatService.sendMessage(userId, request);
        verify(chatMentionRepository, times(1)).save(any());
        verify(notificationService, times(1)).createNotification(eq(memberId), eq("CHAT_MENTION"), any(), any(), any(), any());
        assertEquals(1, response.getMentions().size());
    }

    // ===== Phiên 7 (#32): clientMessageId để client ghép tin lạc quan =====

    @Test
    void sendMessage_EchoesClientMessageId() {
        stubSendBasics();
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId).content("xin chào").clientMessageId("temp-abc").build();
        ChatMessageResponse response = chatService.sendMessage(userId, request);
        assertEquals("temp-abc", response.getClientMessageId());
    }

    // ===== Phiên 6 (#33): thread một cấp, tìm kiếm theo phạm vi =====

    private ChatMessage parentMessage(Task task, ChatMessage grandParent) {
        return ChatMessage.builder().id(UUID.randomUUID()).project(testProject).sender(testUser)
                .task(task).parentMessage(grandParent).content("gốc").sentAt(Instant.now()).build();
    }

    private Task taskOfProject() {
        Task t = Task.builder().title("T").projectId(projectId).build();
        t.setId(UUID.randomUUID());
        return t;
    }

    @Test
    void sendMessage_ReplyToReply_BadRequest() {
        ChatMessage reply = parentMessage(null, parentMessage(null, null));
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(chatMessageRepository.findById(reply.getId())).thenReturn(Optional.of(reply));
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId).parentMessageId(reply.getId()).content("trả lời").build();
        AppException ex = assertThrows(AppException.class, () -> chatService.sendMessage(userId, request));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(chatMessageRepository, never()).save(any());
    }

    @Test
    void sendMessage_ReplyTaskMismatch_BadRequest() {
        ChatMessage parent = parentMessage(taskOfProject(), null);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(chatMessageRepository.findById(parent.getId())).thenReturn(Optional.of(parent));
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId).parentMessageId(parent.getId()).taskId(UUID.randomUUID()).content("trả lời").build();
        AppException ex = assertThrows(AppException.class, () -> chatService.sendMessage(userId, request));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(chatMessageRepository, never()).save(any());
    }

    @Test
    void sendMessage_ReplyWithoutTaskId_InheritsParentTask() {
        Task parentTask = taskOfProject();
        ChatMessage parent = parentMessage(parentTask, null);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(chatMessageRepository.findById(parent.getId())).thenReturn(Optional.of(parent));
        org.mockito.ArgumentCaptor<ChatMessage> captor = org.mockito.ArgumentCaptor.forClass(ChatMessage.class);
        when(chatMessageRepository.save(captor.capture())).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId).parentMessageId(parent.getId()).content("trả lời").build();
        chatService.sendMessage(userId, request);
        assertSame(parentTask, captor.getValue().getTask());
    }

    @Test
    void sendMessage_ReplyToMessageOfDeletedTask_BadRequest() {
        // #70: tin gốc gắn với task đã xóa mềm thì không trả lời vào thread được
        Task deletedTask = taskOfProject();
        deletedTask.setDeletedAt(Instant.now());
        ChatMessage parent = parentMessage(deletedTask, null);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        when(chatMessageRepository.findById(parent.getId())).thenReturn(Optional.of(parent));
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId).parentMessageId(parent.getId()).content("trả lời").build();
        AppException ex = assertThrows(AppException.class, () -> chatService.sendMessage(userId, request));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Công việc của tin nhắn gốc đã bị xóa", ex.getMessage());
        verify(chatMessageRepository, never()).save(any());
    }

    @Test
    void searchMessages_EscapesWildcards() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        when(chatMessageRepository.searchChannelMessages(eq(projectId), anyString(), any(Pageable.class)))
                .thenReturn(new SliceImpl<>(Collections.emptyList()));
        chatService.searchMessages(projectId, userId, " 50%_a! ", null, 20);
        verify(chatMessageRepository).searchChannelMessages(eq(projectId), eq("50!%!_a!!"), any(Pageable.class));
    }

    @Test
    void searchMessages_TaskOfOtherProject_BadRequest() {
        Task other = Task.builder().title("T").projectId(UUID.randomUUID()).build();
        other.setId(UUID.randomUUID());
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        when(taskRepository.findByIdAndDeletedAtIsNull(other.getId())).thenReturn(Optional.of(other));
        AppException ex = assertThrows(AppException.class,
                () -> chatService.searchMessages(projectId, userId, "abc", other.getId(), 20));
        assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(chatMessageRepository, never()).searchTaskMessages(any(), any(), any(), any());
    }

    // ===== #34: lịch sử chat nạp theo lô =====

    record IdCount(UUID getId, long getCount) implements com.tntask.common.base.IdCountProjection {}

    @Test
    void getProjectMessages_BatchesPerPage() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        ChatMessage m1 = ChatMessage.builder().id(UUID.randomUUID()).project(testProject).sender(testUser).content("1").sentAt(Instant.now()).build();
        ChatMessage m2 = ChatMessage.builder().id(UUID.randomUUID()).project(testProject).sender(testUser).content("2").sentAt(Instant.now()).build();
        ChatMessage m3 = ChatMessage.builder().id(UUID.randomUUID()).project(testProject).sender(testUser).content("3").sentAt(Instant.now()).build();
        when(chatMessageRepository.findByProjectIdAndTaskIdIsNullAndParentMessageIsNullOrderBySentAtDesc(eq(projectId), any(Pageable.class)))
                .thenReturn(new SliceImpl<>(List.of(m1, m2, m3)));
        when(chatMessageRepository.countRepliesGroupedByParentIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(new IdCount(m1.getId(), 2)));
        com.tntask.modules.chat.entity.ChatMention mention = com.tntask.modules.chat.entity.ChatMention.builder()
                .chatMessage(m2).user(testUser).build();
        when(chatMentionRepository.findByChatMessageIdInWithUser(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(mention));
        com.tntask.modules.chat.entity.FileAttachment att = com.tntask.modules.chat.entity.FileAttachment.builder()
                .id(UUID.randomUUID()).chatMessage(m3).fileName("a.png").build();
        when(fileAttachmentRepository.findByChatMessageIdIn(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(att));

        ChatHistoryResponse history = chatService.getProjectMessages(projectId, userId, null, 20);

        var msgs = history.getMessages();
        assertEquals(2, msgs.get(0).getReplyCount());
        assertEquals(0, msgs.get(1).getReplyCount());
        assertEquals(1, msgs.get(1).getMentions().size());
        assertTrue(msgs.get(0).getMentions().isEmpty());
        assertEquals("a.png", msgs.get(2).getAttachments().get(0).getFileName());
        assertTrue(msgs.get(1).getAttachments().isEmpty());
        verify(chatMessageRepository, times(1)).countRepliesGroupedByParentIdIn(org.mockito.ArgumentMatchers.anyCollection());
        verify(chatMentionRepository, times(1)).findByChatMessageIdInWithUser(org.mockito.ArgumentMatchers.anyCollection());
        verify(fileAttachmentRepository, times(1)).findByChatMessageIdIn(org.mockito.ArgumentMatchers.anyCollection());
        verify(chatMessageRepository, never()).countByParentMessageId(any());
        verify(chatMentionRepository, never()).findByChatMessageId(any());
        verify(fileAttachmentRepository, never()).findByChatMessageId(any());
    }

    @Test
    void getThreadReplies_EmptyThread_NoBatchQueries() {
        ChatMessage parent = ChatMessage.builder().id(UUID.randomUUID()).project(testProject).sender(testUser).content("p").sentAt(Instant.now()).build();
        when(chatMessageRepository.findById(parent.getId())).thenReturn(Optional.of(parent));
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        when(chatMessageRepository.findByParentMessageIdOrderBySentAtAsc(parent.getId())).thenReturn(List.of());

        assertTrue(chatService.getThreadReplies(parent.getId(), userId).isEmpty());
        verify(chatMessageRepository, never()).countRepliesGroupedByParentIdIn(any());
        verifyNoInteractions(chatMentionRepository, fileAttachmentRepository);
    }

    // ===== #113: tin nhắn chỉ phát qua WebSocket sau commit =====

    private SendMessageRequest stubSendProjectMessage() {
        SendMessageRequest request = SendMessageRequest.builder()
                .projectId(projectId)
                .content("Tin nhắn thử sau commit")
                .build();
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(testProject);
        doNothing().when(projectSecurityService).requireProjectMember(testProject, userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(testUser));
        ChatMessage savedEntity = ChatMessage.builder()
                .id(UUID.randomUUID())
                .project(testProject)
                .sender(testUser)
                .content(request.getContent())
                .sentAt(Instant.now())
                .build();
        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(savedEntity);
        return request;
    }

    @Test
    @DisplayName("#113: giao dịch bị hoàn tác thì không phát tin nhắn qua WebSocket")
    void sendMessage_RolledBack_DoesNotBroadcast() {
        SendMessageRequest request = stubSendProjectMessage();
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            chatService.sendMessage(userId, request);

            verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
            org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations().forEach(
                    s -> s.afterCompletion(org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK));
            verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("#113: tin nhắn chỉ được phát sau khi giao dịch commit")
    void sendMessage_Committed_BroadcastsOnlyAfterCommit() {
        SendMessageRequest request = stubSendProjectMessage();
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            chatService.sendMessage(userId, request);

            verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
            org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations().forEach(
                    org.springframework.transaction.support.TransactionSynchronization::afterCommit);
            verify(messagingTemplate).convertAndSend(eq("/topic/project/" + projectId), any(ChatMessageResponse.class));
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
