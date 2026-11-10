package com.tntask.config;

import com.tntask.common.exception.AppException;
import com.tntask.common.security.CustomUserDetailsService;
import com.tntask.common.security.JwtTokenProvider;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.entity.UserStatus;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.chat.entity.ChatMessage;
import com.tntask.modules.chat.repository.ChatMessageRepository;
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
import org.springframework.http.HttpStatus;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebSocketAuthInterceptorTest {

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private CustomUserDetailsService customUserDetailsService;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private MessageChannel messageChannel;

    @Mock
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private WebSocketAuthInterceptor interceptor;

    private UUID userId;
    private User testUser;
    private UserPrincipal userPrincipal;
    private Authentication authentication;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        testUser = User.builder()
                .email("test@tntask.com")
                .fullName("Test User")
                .status(UserStatus.ACTIVE)
                .systemRole(SystemRole.USER)
                .build();
        testUser.setId(userId);

        userPrincipal = UserPrincipal.create(testUser);
        authentication = new UsernamePasswordAuthenticationToken(userPrincipal, null, userPrincipal.getAuthorities());
    }

    @Test
    @DisplayName("CONNECT: Hợp lệ với Bearer token -> Gán Authentication vào accessor thành công")
    void testConnect_ValidToken_Success() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);
        accessor.addNativeHeader("Authorization", "Bearer valid-token");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        when(jwtTokenProvider.validateAccessToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.extractUserId("valid-token")).thenReturn(userId);
        when(customUserDetailsService.loadUserById(userId)).thenReturn(userPrincipal);

        Message<?> result = interceptor.preSend(message, messageChannel);

        assertNotNull(result);
        StompHeaderAccessor resultAccessor = StompHeaderAccessor.wrap(result);
        assertNotNull(resultAccessor.getUser());
        assertEquals(userPrincipal.getUsername(), resultAccessor.getUser().getName());
    }

    @Test
    @DisplayName("CONNECT: Thiếu header Authorization -> Báo lỗi UNAUTHORIZED")
    void testConnect_MissingAuthHeader_ThrowsException() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        AppException ex = assertThrows(AppException.class, () -> interceptor.preSend(message, messageChannel));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }

    @Test
    @DisplayName("CONNECT: Token không hợp lệ hoặc hết hạn -> Báo lỗi UNAUTHORIZED")
    void testConnect_InvalidToken_ThrowsException() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.addNativeHeader("Authorization", "Bearer expired-token");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        when(jwtTokenProvider.validateAccessToken("expired-token")).thenReturn(false);

        AppException ex = assertThrows(AppException.class, () -> interceptor.preSend(message, messageChannel));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }

    @Test
    @DisplayName("CONNECT: Dùng refresh token -> Báo lỗi UNAUTHORIZED")
    void testConnect_RefreshToken_Unauthorized() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.addNativeHeader("Authorization", "Bearer refresh-token");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        when(jwtTokenProvider.validateAccessToken("refresh-token")).thenReturn(false);

        AppException ex = assertThrows(AppException.class, () -> interceptor.preSend(message, messageChannel));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        verify(customUserDetailsService, never()).loadUserById(any());
    }

    @Test
    @DisplayName("SUBSCRIBE: Đăng ký nhận tin Dự án hợp lệ -> Cho phép thành công")
    void testSubscribe_ProjectTopic_MemberAllowed() {
        UUID projectId = UUID.randomUUID();
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/project/" + projectId);
        accessor.setUser(authentication);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Project project = Project.builder().name("Test Project").build();
        project.setId(projectId);

        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doNothing().when(projectSecurityService).requireProjectMember(project, userId);

        Message<?> result = interceptor.preSend(message, messageChannel);
        assertNotNull(result);
        verify(projectSecurityService).requireProjectMember(project, userId);
    }

    @Test
    @DisplayName("SUBSCRIBE: Đăng ký nhận tin Dự án nhưng không phải thành viên -> Bị từ chối")
    void testSubscribe_ProjectTopic_NonMemberForbidden() {
        UUID projectId = UUID.randomUUID();
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/project/" + projectId);
        accessor.setUser(authentication);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Project project = Project.builder().name("Test Project").build();
        project.setId(projectId);

        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doThrow(new AppException("Bạn không có quyền truy cập vào Dự án này", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(project, userId);

        assertThrows(AppException.class, () -> interceptor.preSend(message, messageChannel));
    }

    @Test
    @DisplayName("SUBSCRIBE: Đăng ký nhận tin Task hợp lệ -> Cho phép thành công")
    void testSubscribe_TaskTopic_MemberAllowed() {
        UUID projectId = UUID.randomUUID();
        UUID taskId = UUID.randomUUID();
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/task/" + taskId);
        accessor.setUser(authentication);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Task task = Task.builder().title("Test Task").projectId(projectId).build();
        task.setId(taskId);

        Project project = Project.builder().name("Test Project").build();
        project.setId(projectId);

        when(taskRepository.findByIdAndDeletedAtIsNull(taskId)).thenReturn(Optional.of(task));
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doNothing().when(projectSecurityService).requireProjectMember(project, userId);

        Message<?> result = interceptor.preSend(message, messageChannel);
        assertNotNull(result);
        verify(projectSecurityService).requireProjectMember(project, userId);
    }

    private Message<byte[]> subscribeMessage(String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setUser(authentication);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    @DisplayName("SUBSCRIBE: Topic Kanban của project không phải thành viên -> FORBIDDEN")
    void testSubscribe_ProjectTasksTopic_NonMemberForbidden() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doThrow(new AppException("Bạn không có quyền truy cập vào Dự án này", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(project, userId);

        Message<byte[]> message = subscribeMessage("/topic/projects/" + projectId + "/tasks");
        AppException ex = assertThrows(AppException.class, () -> interceptor.preSend(message, messageChannel));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    @DisplayName("SUBSCRIBE: Topic Kanban của project là thành viên -> Cho phép")
    void testSubscribe_ProjectTasksTopic_MemberAllowed() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);

        assertNotNull(interceptor.preSend(subscribeMessage("/topic/projects/" + projectId + "/tasks"), messageChannel));
        verify(projectSecurityService).requireProjectMember(project, userId);
    }

    @Test
    @DisplayName("SUBSCRIBE: Topic thông báo của chính mình -> Cho phép")
    void testSubscribe_OwnNotificationTopic_Allowed() {
        assertNotNull(interceptor.preSend(subscribeMessage("/topic/user/" + userId + "/notifications"), messageChannel));
    }

    @Test
    @DisplayName("SUBSCRIBE: Topic thông báo của người khác -> FORBIDDEN")
    void testSubscribe_OtherUserNotificationTopic_Forbidden() {
        Message<byte[]> message = subscribeMessage("/topic/user/" + UUID.randomUUID() + "/notifications");
        AppException ex = assertThrows(AppException.class, () -> interceptor.preSend(message, messageChannel));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    @DisplayName("SUBSCRIBE: Topic lạ -> FORBIDDEN (mặc định từ chối)")
    void testSubscribe_UnknownTopic_Forbidden() {
        Message<byte[]> message = subscribeMessage("/topic/admin/x");
        AppException ex = assertThrows(AppException.class, () -> interceptor.preSend(message, messageChannel));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    @DisplayName("SUBSCRIBE: Hàng đợi riêng /user/queue/... -> giữ hành vi cũ (cho phép)")
    void testSubscribe_UserQueue_Allowed() {
        assertNotNull(interceptor.preSend(subscribeMessage("/user/queue/errors"), messageChannel));
    }

    // ===== Phiên 2 (#31): SUBSCRIBE vào topic của project/task đã xóa =====

    @Test
    void testSubscribe_ThreadOfDeletedProject_NotFound() {
        UUID projectId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        ChatMessage msg = ChatMessage.builder().id(messageId).project(project).content("x").build();
        when(chatMessageRepository.findById(messageId)).thenReturn(Optional.of(msg));
        when(projectSecurityService.getAccessibleProject(projectId))
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));

        AppException ex = assertThrows(AppException.class,
                () -> interceptor.preSend(subscribeMessage("/topic/message/" + messageId + "/replies"), messageChannel));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(projectSecurityService, never()).requireProjectMember(any(), any());
    }

    @Test
    void testSubscribe_DeletedTaskTopic_NotFound() {
        UUID taskId = UUID.randomUUID();
        when(taskRepository.findByIdAndDeletedAtIsNull(taskId)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class,
                () -> interceptor.preSend(subscribeMessage("/topic/task/" + taskId), messageChannel));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    // ===== Phiên 3 (#50): ghi subscription để đóng phiên khi mất quyền =====

    private Message<byte[]> subscribeMessageWithSession(String destination, String sessionId) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setUser(authentication);
        accessor.setSessionId(sessionId);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void testSubscribe_ProjectTopic_RecordsSubscription() {
        UUID projectId = UUID.randomUUID();
        com.tntask.modules.workspace.entity.Workspace ws = com.tntask.modules.workspace.entity.Workspace.builder().name("W").build();
        ws.setId(UUID.randomUUID());
        Project project = Project.builder().name("P").workspace(ws).build();
        project.setId(projectId);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);

        interceptor.preSend(subscribeMessageWithSession("/topic/project/" + projectId, "sess-1"), messageChannel);

        verify(webSocketSessionRegistry).recordSubscription("sess-1", userId, projectId, ws.getId());
    }

    @Test
    void testSubscribe_ForbiddenTopic_DoesNotRecord() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        doThrow(new AppException("Bạn không có quyền truy cập vào Dự án này", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(project, userId);

        assertThrows(AppException.class, () -> interceptor.preSend(
                subscribeMessageWithSession("/topic/project/" + projectId, "sess-1"), messageChannel));

        verify(webSocketSessionRegistry, never()).recordSubscription(any(), any(), any(), any());
    }

    @Test
    void testSubscribe_NotificationTopic_DoesNotRecord() {
        interceptor.preSend(subscribeMessageWithSession("/topic/user/" + userId + "/notifications", "sess-1"), messageChannel);

        verify(webSocketSessionRegistry, never()).recordSubscription(any(), any(), any(), any());
    }
}
