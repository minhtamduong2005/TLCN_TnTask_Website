package com.tntask.config;

import com.tntask.common.exception.AppException;
import com.tntask.common.security.CustomUserDetailsService;
import com.tntask.common.security.JwtTokenProvider;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.chat.entity.ChatMessage;
import com.tntask.modules.chat.repository.ChatMessageRepository;
import com.tntask.modules.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * WebSocketAuthInterceptor — xác thực JWT tại sự kiện CONNECT và kiểm soát RBAC
 * ranh giới Project/Task khi client gửi lệnh SUBSCRIBE (TnTask Chat WBS 1.2).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private static final String APP_DESTINATION_PREFIX = "/app/";
    private static final Pattern PROJECT_TOPIC_PATTERN = Pattern.compile("^/topic/project/([a-fA-F0-9\\-]+)(/.*)?$");
    private static final Pattern TASK_TOPIC_PATTERN = Pattern.compile("^/topic/task/([a-fA-F0-9\\-]+)(/.*)?$");
    private static final Pattern THREAD_TOPIC_PATTERN = Pattern.compile("^/topic/message/([a-fA-F0-9\\-]+)/replies$");
    private static final Pattern PROJECT_TASKS_TOPIC_PATTERN = Pattern.compile("^/topic/projects/([a-fA-F0-9\\-]+)/tasks$");
    private static final Pattern USER_NOTIFICATION_TOPIC_PATTERN = Pattern.compile("^/topic/user/([a-fA-F0-9\\-]+)/notifications$");

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService customUserDetailsService;
    private final ProjectSecurityService projectSecurityService;
    private final TaskRepository taskRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();

        if (StompCommand.CONNECT.equals(command)) {
            handleConnect(accessor);
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            // #57: SUBSCRIBE bị từ chối thì bỏ frame (trả null) thay vì ném lỗi. Ném lỗi khiến Spring gửi frame ERROR
            // và đóng kết nối, làm tab mất mọi realtime khác (thông báo) và client lặp kết nối lại.
            if (!handleSubscribe(accessor)) {
                return null;
            }
        } else if (StompCommand.SEND.equals(command)) {
            // Client chỉ được SEND tới @MessageMapping (/app/**). SEND thẳng vào /topic, /queue, /user sẽ được
            // broker phát lại cho mọi subscriber mà không qua kiểm tra quyền nào (giả tin chat, giả thông báo).
            String destination = accessor.getDestination();
            if (destination == null || !destination.startsWith(APP_DESTINATION_PREFIX)) {
                log.warn("WebSocket SEND rejected: destination {} không thuộc {}", destination, APP_DESTINATION_PREFIX);
                return null;
            }
        } else if (StompCommand.UNSUBSCRIBE.equals(command)) {
            webSocketSessionRegistry.removeSubscription(accessor.getSessionId(), accessor.getSubscriptionId());
        }

        return message;
    }

    private void handleConnect(StompHeaderAccessor accessor) {
        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("WebSocket CONNECT rejected: Missing or invalid Authorization header");
            throw new AppException("Yêu cầu mã xác thực Bearer token trên kết nối WebSocket", HttpStatus.UNAUTHORIZED);
        }

        String token = authHeader.substring(7);
        if (!jwtTokenProvider.validateAccessToken(token)) {
            log.warn("WebSocket CONNECT rejected: Token is expired or invalid");
            throw new AppException("Token JWT không hợp lệ hoặc đã hết hạn", HttpStatus.UNAUTHORIZED);
        }

        UUID userId = jwtTokenProvider.extractUserId(token);
        UserDetails userDetails = customUserDetailsService.loadUserById(userId);
        if (!userDetails.isAccountNonLocked() || !userDetails.isEnabled()) {
            log.warn("WebSocket CONNECT rejected: User {} account is locked or disabled", userId);
            throw new AppException("Tài khoản của bạn đã bị khóa hoặc vô hiệu hóa", HttpStatus.UNAUTHORIZED);
        }
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities()
        );

        accessor.setUser(authentication);
        // #46: ghi chủ phiên để khóa tài khoản đóng được phiên đang mở
        webSocketSessionRegistry.bindUser(accessor.getSessionId(), userId);
        // #46: khóa/xóa có thể commit giữa bước kiểm ở trên và bindUser (lệnh đóng chạy sau commit nên bỏ sót phiên này).
        // Kiểm lại sau khi bind: nếu giờ đã khóa hoặc không còn thì gỡ chủ phiên và từ chối.
        if (!isStillActive(userId)) {
            webSocketSessionRegistry.unbindUser(accessor.getSessionId());
            log.warn("WebSocket CONNECT rejected: User {} was locked or deleted during connect", userId);
            throw new AppException("Tài khoản của bạn đã bị khóa hoặc vô hiệu hóa", HttpStatus.UNAUTHORIZED);
        }
        log.info("WebSocket user connected: userId={}, email={}", userId, userDetails.getUsername());
    }

    private boolean isStillActive(UUID userId) {
        try {
            UserDetails reloaded = customUserDetailsService.loadUserById(userId);
            return reloaded.isAccountNonLocked() && reloaded.isEnabled();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * @return true nếu cho phép SUBSCRIBE, false nếu từ chối (frame bị bỏ).
     */
    private boolean handleSubscribe(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (destination == null) {
            return true;
        }

        UUID currentUserId = extractUserId(accessor);

        Matcher projectMatcher = PROJECT_TOPIC_PATTERN.matcher(destination);
        if (projectMatcher.matches()) {
            UUID projectId = UUID.fromString(projectMatcher.group(1));
            return authorizeProjectTopic(accessor, currentUserId, destination,
                    () -> projectSecurityService.getAccessibleProject(projectId));
        }

        Matcher taskMatcher = TASK_TOPIC_PATTERN.matcher(destination);
        if (taskMatcher.matches()) {
            UUID taskId = UUID.fromString(taskMatcher.group(1));
            return authorizeProjectTopic(accessor, currentUserId, destination, () -> resolveTaskProject(taskId));
        }

        Matcher threadMatcher = THREAD_TOPIC_PATTERN.matcher(destination);
        if (threadMatcher.matches()) {
            UUID messageId = UUID.fromString(threadMatcher.group(1));
            return authorizeProjectTopic(accessor, currentUserId, destination, () -> resolveThreadProject(messageId));
        }

        // Topic Kanban /topic/projects/{id}/tasks (số nhiều) — BR-PRJ-05 (#16)
        Matcher projectTasksMatcher = PROJECT_TASKS_TOPIC_PATTERN.matcher(destination);
        if (projectTasksMatcher.matches()) {
            UUID projectId = UUID.fromString(projectTasksMatcher.group(1));
            return authorizeProjectTopic(accessor, currentUserId, destination,
                    () -> projectSecurityService.getAccessibleProject(projectId));
        }

        // Thông báo cá nhân: chỉ được nghe topic của chính mình (#16)
        Matcher notificationMatcher = USER_NOTIFICATION_TOPIC_PATTERN.matcher(destination);
        if (notificationMatcher.matches()) {
            UUID topicUserId = UUID.fromString(notificationMatcher.group(1));
            if (!topicUserId.equals(currentUserId)) {
                log.warn("WebSocket SUBSCRIBE rejected: user {} nghe thông báo của người khác {}", currentUserId, destination);
                return false;
            }
            return true;
        }

        // Mặc định từ chối mọi /topic/** không khớp pattern nào, để topic thêm sau không bị lộ
        if (destination.startsWith("/topic/")) {
            log.warn("WebSocket SUBSCRIBE rejected: unknown topic {}", destination);
            return false;
        }
        return true;
    }

    /**
     * #50/#57/#61: (1) tra project, (2) ghi subscription, (3) kiểm tra thành viên, (4) tra lại project;
     * lỗi thì gỡ subscription. Ghi trước khi kiểm: lệnh đóng phiên (loại thành viên, xóa project) chạy sau commit
     * nên hoặc thấy subscription này, hoặc bước (3)/(4) đã thấy dữ liệu đã commit.
     */
    private boolean authorizeProjectTopic(StompHeaderAccessor accessor, UUID userId, String destination,
                                          Supplier<Project> projectResolver) {
        String sessionId = accessor.getSessionId();
        String subscriptionId = accessor.getSubscriptionId();
        boolean recorded = false;
        try {
            Project project = projectResolver.get();
            UUID workspaceId = project.getWorkspace() != null ? project.getWorkspace().getId() : null;
            // Chỉ gỡ khi chính lần này đã ghi: id trùng thì bản ghi cũ (topic đang nghe thật) phải được giữ
            recorded = webSocketSessionRegistry.recordSubscription(sessionId, subscriptionId, userId, project.getId(), workspaceId);
            projectSecurityService.requireProjectMember(project, userId);
            // #61: project có thể vừa bị xóa (và closeProjectSessions đã chạy) giữa bước (1) và (2)
            projectSecurityService.getAccessibleProject(project.getId());
            return true;
        } catch (AppException e) {
            if (recorded) {
                webSocketSessionRegistry.removeSubscription(sessionId, subscriptionId);
            }
            log.warn("WebSocket SUBSCRIBE rejected: user {} topic {}: {}", userId, destination, e.getMessage());
            return false;
        }
    }

    private Project resolveThreadProject(UUID messageId) {
        ChatMessage message = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn", HttpStatus.NOT_FOUND));
        return projectSecurityService.getAccessibleProject(message.getProject().getId());
    }

    private Project resolveTaskProject(UUID taskId) {
        Task task = taskRepository.findByIdAndDeletedAtIsNull(taskId)
                .orElseThrow(() -> new AppException("Không tìm thấy Task", HttpStatus.NOT_FOUND));
        return projectSecurityService.getAccessibleProject(task.getProjectId());
    }

    private UUID extractUserId(StompHeaderAccessor accessor) {
        Object userPrincipal = accessor.getUser();
        if (userPrincipal instanceof Authentication auth && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        throw new AppException("Chưa được xác thực danh tính trên phiên WebSocket", HttpStatus.UNAUTHORIZED);
    }
}
