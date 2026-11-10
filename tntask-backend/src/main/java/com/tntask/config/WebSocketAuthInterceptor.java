package com.tntask.config;

import com.tntask.common.exception.AppException;
import com.tntask.common.security.CustomUserDetailsService;
import com.tntask.common.security.JwtTokenProvider;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.repository.ProjectRepository;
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

    private static final Pattern PROJECT_TOPIC_PATTERN = Pattern.compile("^/topic/project/([a-fA-F0-9\\-]+)(/.*)?$");
    private static final Pattern TASK_TOPIC_PATTERN = Pattern.compile("^/topic/task/([a-fA-F0-9\\-]+)(/.*)?$");
    private static final Pattern THREAD_TOPIC_PATTERN = Pattern.compile("^/topic/message/([a-fA-F0-9\\-]+)/replies$");
    private static final Pattern PROJECT_TASKS_TOPIC_PATTERN = Pattern.compile("^/topic/projects/([a-fA-F0-9\\-]+)/tasks$");
    private static final Pattern USER_NOTIFICATION_TOPIC_PATTERN = Pattern.compile("^/topic/user/([a-fA-F0-9\\-]+)/notifications$");

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService customUserDetailsService;
    private final ProjectRepository projectRepository;
    private final ProjectSecurityService projectSecurityService;
    private final TaskRepository taskRepository;
    private final ChatMessageRepository chatMessageRepository;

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
            handleSubscribe(accessor);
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
        log.info("WebSocket user connected: userId={}, email={}", userId, userDetails.getUsername());
    }

    private void handleSubscribe(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        if (destination == null) {
            return;
        }

        UUID currentUserId = extractUserId(accessor);

        Matcher projectMatcher = PROJECT_TOPIC_PATTERN.matcher(destination);
        if (projectMatcher.matches()) {
            UUID projectId = UUID.fromString(projectMatcher.group(1));
            validateProjectAccess(projectId, currentUserId);
            return;
        }

        Matcher taskMatcher = TASK_TOPIC_PATTERN.matcher(destination);
        if (taskMatcher.matches()) {
            UUID taskId = UUID.fromString(taskMatcher.group(1));
            validateTaskAccess(taskId, currentUserId);
            return;
        }

        Matcher threadMatcher = THREAD_TOPIC_PATTERN.matcher(destination);
        if (threadMatcher.matches()) {
            UUID messageId = UUID.fromString(threadMatcher.group(1));
            validateThreadAccess(messageId, currentUserId);
            return;
        }

        // Topic Kanban /topic/projects/{id}/tasks (số nhiều) — BR-PRJ-05 (#16)
        Matcher projectTasksMatcher = PROJECT_TASKS_TOPIC_PATTERN.matcher(destination);
        if (projectTasksMatcher.matches()) {
            UUID projectId = UUID.fromString(projectTasksMatcher.group(1));
            validateProjectAccess(projectId, currentUserId);
            return;
        }

        // Thông báo cá nhân: chỉ được nghe topic của chính mình (#16)
        Matcher notificationMatcher = USER_NOTIFICATION_TOPIC_PATTERN.matcher(destination);
        if (notificationMatcher.matches()) {
            UUID topicUserId = UUID.fromString(notificationMatcher.group(1));
            if (!topicUserId.equals(currentUserId)) {
                throw new AppException("Không được nghe thông báo của người khác", HttpStatus.FORBIDDEN);
            }
            return;
        }

        // Mặc định từ chối mọi /topic/** không khớp pattern nào, để topic thêm sau không bị lộ
        if (destination.startsWith("/topic/")) {
            log.warn("WebSocket SUBSCRIBE rejected: unknown topic {}", destination);
            throw new AppException("Topic không được phép", HttpStatus.FORBIDDEN);
        }
    }

    private void validateProjectAccess(UUID projectId, UUID userId) {
        Project project = projectRepository.findByIdAndDeletedAtIsNull(projectId)
                .orElseThrow(() -> new AppException("Không tìm thấy Dự án", HttpStatus.NOT_FOUND));

        projectSecurityService.requireProjectMember(project, userId);
    }

    private void validateThreadAccess(UUID messageId, UUID userId) {
        ChatMessage message = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn", HttpStatus.NOT_FOUND));

        Project project = projectRepository.findByIdAndDeletedAtIsNull(message.getProject().getId())
                .orElseThrow(() -> new AppException("Không tìm thấy Dự án của tin nhắn", HttpStatus.NOT_FOUND));

        projectSecurityService.requireProjectMember(project, userId);
    }

    private void validateTaskAccess(UUID taskId, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new AppException("Không tìm thấy Task", HttpStatus.NOT_FOUND));

        Project project = projectRepository.findByIdAndDeletedAtIsNull(task.getProjectId())
                .orElseThrow(() -> new AppException("Không tìm thấy Dự án của Task", HttpStatus.NOT_FOUND));

        projectSecurityService.requireProjectMember(project, userId);
    }

    private UUID extractUserId(StompHeaderAccessor accessor) {
        Object userPrincipal = accessor.getUser();
        if (userPrincipal instanceof Authentication auth && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        throw new AppException("Chưa được xác thực danh tính trên phiên WebSocket", HttpStatus.UNAUTHORIZED);
    }
}
