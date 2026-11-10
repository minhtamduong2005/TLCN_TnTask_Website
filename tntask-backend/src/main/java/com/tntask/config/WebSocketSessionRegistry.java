package com.tntask.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * #50: Theo dõi phiên WebSocket và các project mà phiên đó đã SUBSCRIBE, để đóng phiên
 * của người bị loại khỏi project/workspace (quyền chỉ được kiểm tra lúc SUBSCRIBE).
 * Trạng thái nằm trong bộ nhớ của một instance.
 */
@Slf4j
@Component
public class WebSocketSessionRegistry {

    /** Subscription của một phiên: chủ phiên và map projectId → workspaceId. */
    private record SessionSubscriptions(UUID userId, Map<UUID, UUID> projectWorkspaces) {}

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, SessionSubscriptions> subscriptions = new ConcurrentHashMap<>();

    public void register(WebSocketSession session) {
        sessions.put(session.getId(), session);
    }

    public void unregister(String sessionId) {
        sessions.remove(sessionId);
        subscriptions.remove(sessionId);
    }

    public void recordSubscription(String sessionId, UUID userId, UUID projectId, UUID workspaceId) {
        if (sessionId == null || userId == null || projectId == null) {
            return;
        }
        SessionSubscriptions subs = subscriptions.computeIfAbsent(sessionId,
                id -> new SessionSubscriptions(userId, new ConcurrentHashMap<>()));
        // workspaceId có thể null trong dữ liệu thiếu; ConcurrentHashMap không nhận null nên dùng chính projectId làm giá trị giữ chỗ
        subs.projectWorkspaces().put(projectId, workspaceId != null ? workspaceId : projectId);
    }

    /** Đóng mọi phiên của user đã nghe topic thuộc project này. */
    public void closeUserProjectSessions(UUID userId, UUID projectId) {
        closeAfterCommit(userId, subs -> subs.projectWorkspaces().containsKey(projectId));
    }

    /** Đóng mọi phiên của user đã nghe topic thuộc bất kỳ project nào của workspace này. */
    public void closeUserWorkspaceSessions(UUID userId, UUID workspaceId) {
        closeAfterCommit(userId, subs -> subs.projectWorkspaces().containsValue(workspaceId));
    }

    private void closeAfterCommit(UUID userId, Predicate<SessionSubscriptions> matches) {
        Runnable action = () -> closeMatching(userId, matches);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            // Đóng sau commit: rollback thì không ngắt oan, và client kết nối lại sẽ thấy quyền đã mất
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private void closeMatching(UUID userId, Predicate<SessionSubscriptions> matches) {
        List<String> sessionIds = subscriptions.entrySet().stream()
                .filter(e -> e.getValue().userId().equals(userId) && matches.test(e.getValue()))
                .map(Map.Entry::getKey)
                .toList();
        for (String sessionId : sessionIds) {
            WebSocketSession session = sessions.get(sessionId);
            subscriptions.remove(sessionId);
            if (session == null || !session.isOpen()) {
                continue;
            }
            try {
                session.close(CloseStatus.POLICY_VIOLATION);
                log.info("[#50] Đã đóng phiên WebSocket {} của user {} do mất quyền", sessionId, userId);
            } catch (IOException | RuntimeException e) {
                // Không để lỗi đóng socket thoát khỏi afterCommit (giao dịch đã commit, không được trả 500)
                log.warn("[#50] Không đóng được phiên WebSocket {}: {}", sessionId, e.getMessage());
            }
        }
    }
}
