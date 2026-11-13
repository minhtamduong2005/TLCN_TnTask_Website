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
import org.mockito.InOrder;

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
    @DisplayName("#46: CONNECT hợp lệ -> ghi chủ phiên vào registry để khóa tài khoản đóng được phiên")
    void connect_BindsUser() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);
        accessor.setSessionId("sess-9");
        accessor.addNativeHeader("Authorization", "Bearer valid-token");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        when(jwtTokenProvider.validateAccessToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.extractUserId("valid-token")).thenReturn(userId);
        when(customUserDetailsService.loadUserById(userId)).thenReturn(userPrincipal);

        interceptor.preSend(message, messageChannel);

        verify(webSocketSessionRegistry).bindUser("sess-9", userId);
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

        // #57: SUBSCRIBE bị từ chối thì bỏ frame, không ném lỗi (không có frame ERROR, kết nối giữ nguyên)
        assertNull(interceptor.preSend(message, messageChannel));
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
        assertNull(interceptor.preSend(message, messageChannel));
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
        assertNull(interceptor.preSend(message, messageChannel));
    }

    @Test
    @DisplayName("SUBSCRIBE: Topic lạ -> FORBIDDEN (mặc định từ chối)")
    void testSubscribe_UnknownTopic_Forbidden() {
        Message<byte[]> message = subscribeMessage("/topic/admin/x");
        assertNull(interceptor.preSend(message, messageChannel));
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

        assertNull(interceptor.preSend(subscribeMessage("/topic/message/" + messageId + "/replies"), messageChannel));
        verify(projectSecurityService, never()).requireProjectMember(any(), any());
    }

    @Test
    void testSubscribe_DeletedTaskTopic_NotFound() {
        UUID taskId = UUID.randomUUID();
        when(taskRepository.findByIdAndDeletedAtIsNull(taskId)).thenReturn(Optional.empty());

        assertNull(interceptor.preSend(subscribeMessage("/topic/task/" + taskId), messageChannel));
        verify(webSocketSessionRegistry, never()).recordSubscription(any(), any(), any(), any(), any());
    }

    // ===== Phiên 3 (#50): ghi subscription để đóng phiên khi mất quyền =====

    private Message<byte[]> subscribeMessageWithSession(String destination, String sessionId) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination(destination);
        accessor.setUser(authentication);
        accessor.setSessionId(sessionId);
        accessor.setSubscriptionId("sub-0");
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

        verify(webSocketSessionRegistry).recordSubscription("sess-1", "sub-0", userId, projectId, ws.getId());
    }

    @Test
    void testSubscribe_PermissionDenied_RemovesRecordedSubscription() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        when(webSocketSessionRegistry.recordSubscription("sess-1", "sub-0", userId, projectId, null)).thenReturn(true);
        doThrow(new AppException("Bạn không có quyền truy cập vào Dự án này", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(project, userId);

        assertNull(interceptor.preSend(subscribeMessageWithSession("/topic/project/" + projectId, "sess-1"), messageChannel));

        // #57b: ghi trước, kiểm quyền sau, lỗi thì gỡ — lệnh đóng chen giữa không bỏ sót subscription
        InOrder order = inOrder(webSocketSessionRegistry, projectSecurityService);
        order.verify(webSocketSessionRegistry).recordSubscription("sess-1", "sub-0", userId, projectId, null);
        order.verify(projectSecurityService).requireProjectMember(project, userId);
        order.verify(webSocketSessionRegistry).removeSubscription("sess-1", "sub-0");
    }

    @Test
    void testSubscribe_ProjectNotFound_DoesNotRecord() {
        UUID projectId = UUID.randomUUID();
        when(projectSecurityService.getAccessibleProject(projectId))
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));

        assertNull(interceptor.preSend(subscribeMessageWithSession("/topic/project/" + projectId, "sess-1"), messageChannel));

        verify(webSocketSessionRegistry, never()).recordSubscription(any(), any(), any(), any(), any());
    }

    @Test
    void testUnsubscribe_RemovesSubscription() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.UNSUBSCRIBE);
        accessor.setUser(authentication);
        accessor.setSessionId("sess-1");
        accessor.setSubscriptionId("sub-0");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertNotNull(interceptor.preSend(message, messageChannel));

        verify(webSocketSessionRegistry).removeSubscription("sess-1", "sub-0");
    }

    @Test
    void testSubscribe_NotificationTopic_DoesNotRecord() {
        interceptor.preSend(subscribeMessageWithSession("/topic/user/" + userId + "/notifications", "sess-1"), messageChannel);

        verify(webSocketSessionRegistry, never()).recordSubscription(any(), any(), any(), any(), any());
    }

    // ===== Review Phiên 4: SEND thẳng vào broker và subscription id trùng =====

    private Message<byte[]> sendMessage(String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination(destination);
        accessor.setUser(authentication);
        accessor.setSessionId("sess-1");
        return MessageBuilder.createMessage("{}".getBytes(), accessor.getMessageHeaders());
    }

    @Test
    void testSend_ToTopic_Dropped() {
        assertNull(interceptor.preSend(sendMessage("/topic/project/" + UUID.randomUUID()), messageChannel));
        assertNull(interceptor.preSend(sendMessage("/topic/user/" + UUID.randomUUID() + "/notifications"), messageChannel));
        assertNull(interceptor.preSend(sendMessage("/queue/x"), messageChannel));
        assertNull(interceptor.preSend(sendMessage("/user/" + UUID.randomUUID() + "/queue/errors"), messageChannel));
    }

    @Test
    void testSend_ToApp_Allowed() {
        assertNotNull(interceptor.preSend(sendMessage("/app/chat.send"), messageChannel));
    }

    @Test
    void testSubscribe_DuplicateSubscriptionIdDenied_KeepsEarlierRecord() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("Q").build();
        project.setId(projectId);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        // "sub-0" đã ghi cho project khác trong phiên này: registry không ghi đè
        when(webSocketSessionRegistry.recordSubscription("sess-1", "sub-0", userId, projectId, null)).thenReturn(false);
        doThrow(new AppException("Bạn không có quyền truy cập vào Dự án này", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(project, userId);

        assertNull(interceptor.preSend(subscribeMessageWithSession("/topic/project/" + projectId, "sess-1"), messageChannel));

        verify(webSocketSessionRegistry, never()).removeSubscription(any(), any());
    }

    // ===== #46: khe CONNECT =====

    @Test
    void connect_LockedBetweenCheckAndBind_Rejected() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setLeaveMutable(true);
        accessor.setSessionId("sess-race");
        accessor.addNativeHeader("Authorization", "Bearer valid-token");
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        com.tntask.modules.auth.entity.User lockedUser = com.tntask.modules.auth.entity.User.builder()
                .email(userPrincipal.getUsername()).fullName("X").passwordHash("x")
                .status(com.tntask.modules.auth.entity.UserStatus.LOCKED).build();
        lockedUser.setId(userId);
        UserPrincipal lockedPrincipal = UserPrincipal.create(lockedUser);

        when(jwtTokenProvider.validateAccessToken("valid-token")).thenReturn(true);
        when(jwtTokenProvider.extractUserId("valid-token")).thenReturn(userId);
        when(customUserDetailsService.loadUserById(userId)).thenReturn(userPrincipal, lockedPrincipal);

        AppException ex = assertThrows(AppException.class, () -> interceptor.preSend(message, messageChannel));

        assertEquals(org.springframework.http.HttpStatus.UNAUTHORIZED, ex.getStatus());
        verify(webSocketSessionRegistry).unbindUser("sess-race");
    }

    // ===== #61: SUBSCRIBE song song với xóa project =====

    @Test
    void subscribe_ProjectDeletedAfterRecord_RemovesSubscription() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        // Lần 1 (tra project) thấy còn; lần tra lại sau khi ghi subscription thấy đã xóa
        when(projectSecurityService.getAccessibleProject(projectId))
                .thenReturn(project)
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));
        when(webSocketSessionRegistry.recordSubscription("sess-1", "sub-0", userId, projectId, null)).thenReturn(true);

        assertNull(interceptor.preSend(subscribeMessageWithSession("/topic/project/" + projectId, "sess-1"), messageChannel));

        InOrder order = inOrder(webSocketSessionRegistry, projectSecurityService);
        order.verify(projectSecurityService).getAccessibleProject(projectId);
        order.verify(webSocketSessionRegistry).recordSubscription("sess-1", "sub-0", userId, projectId, null);
        order.verify(projectSecurityService).getAccessibleProject(projectId);
        order.verify(webSocketSessionRegistry).removeSubscription("sess-1", "sub-0");
    }

    @Test
    void subscribe_Ok_RechecksProject() {
        UUID projectId = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);

        assertNotNull(interceptor.preSend(subscribeMessageWithSession("/topic/project/" + projectId, "sess-1"), messageChannel));

        verify(projectSecurityService, times(2)).getAccessibleProject(projectId);
        verify(webSocketSessionRegistry, never()).removeSubscription(any(), any());
    }
}
