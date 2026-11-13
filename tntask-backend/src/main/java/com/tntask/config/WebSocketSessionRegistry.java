package com.tntask.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * #50: Theo dõi phiên WebSocket và các project mà phiên đó đang SUBSCRIBE, để đóng phiên
 * của người bị loại khỏi project/workspace (quyền chỉ được kiểm tra lúc SUBSCRIBE).
 * #57: subscription lưu theo STOMP subscription id, UNSUBSCRIBE thì gỡ.
 * Trạng thái nằm trong bộ nhớ của một instance.
 */
@Slf4j
@Component
public class WebSocketSessionRegistry {

    /** Project mà một subscription đang nghe; workspaceId có thể null khi dữ liệu thiếu. */
    private record ProjectRef(UUID projectId, UUID workspaceId) {}

    /** Subscription của một phiên: chủ phiên và map subscriptionId → project. */
    private record SessionSubscriptions(UUID userId, Map<String, ProjectRef> bySubscription) {
        boolean listensToProject(UUID projectId) {
            return bySubscription.values().stream().anyMatch(ref -> ref.projectId().equals(projectId));
        }

        boolean listensToWorkspace(UUID workspaceId) {
            return bySubscription.values().stream().anyMatch(ref -> Objects.equals(ref.workspaceId(), workspaceId));
        }
    }

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, SessionSubscriptions> subscriptions = new ConcurrentHashMap<>();
    /** #46: chủ của mỗi phiên, ghi lúc CONNECT, để đóng cả phiên chưa nghe topic project nào (chỉ nghe thông báo). */
    private final Map<String, UUID> sessionUsers = new ConcurrentHashMap<>();

    public void register(WebSocketSession session) {
        sessions.put(session.getId(), session);
    }

    public void unregister(String sessionId) {
        // Gỡ trong khóa của khóa sessionId để không chen với recordSubscription đang chạy
        sessions.computeIfPresent(sessionId, (id, s) -> {
            subscriptions.remove(id);
            sessionUsers.remove(id);
            return null;
        });
        subscriptions.remove(sessionId);
        sessionUsers.remove(sessionId);
    }

    /** #46: ghi chủ phiên sau khi CONNECT xác thực xong. Bỏ qua nếu phiên chưa đăng ký hoặc đã đóng. */
    public void bindUser(String sessionId, UUID userId) {
        if (sessionId == null || userId == null) {
            return;
        }
        sessions.computeIfPresent(sessionId, (id, session) -> {
            sessionUsers.put(id, userId);
            return session;
        });
    }

    /** #46: tài khoản bị khóa — đóng mọi phiên của user, kể cả phiên chỉ nghe thông báo. */
    public void closeUserSessions(UUID userId) {
        runAfterCommit(() -> {
            Set<String> sessionIds = new HashSet<>();
            sessionUsers.forEach((id, owner) -> {
                if (owner.equals(userId)) {
                    sessionIds.add(id);
                }
            });
            subscriptions.forEach((id, subs) -> {
                if (subs.userId().equals(userId)) {
                    sessionIds.add(id);
                }
            });
            closeSessions(sessionIds);
        });
    }

    /**
     * Ghi subscription. Bỏ qua nếu phiên chưa đăng ký hoặc đã đóng (SUBSCRIBE xử lý trễ) để không để lại entry rác.
     * Subscription id đã có trong phiên thì giữ bản ghi cũ (broker của Spring cũng giữ subscription đầu tiên),
     * để client không xóa được dấu vết của topic đang nghe bằng cách SUBSCRIBE lại cùng id.
     *
     * @return true nếu đã ghi mới; false nếu bỏ qua (phiên không còn, tham số thiếu, hoặc id trùng)
     */
    public boolean recordSubscription(String sessionId, String subscriptionId, UUID userId, UUID projectId, UUID workspaceId) {
        if (sessionId == null || subscriptionId == null || userId == null || projectId == null) {
            return false;
        }
        boolean[] inserted = {false};
        sessions.computeIfPresent(sessionId, (id, session) -> {
            // Ghi trong khóa của subscriptions để không chen với removeSubscription đang dọn entry rỗng
            subscriptions.compute(id, (k, subs) -> {
                SessionSubscriptions holder = subs != null ? subs : new SessionSubscriptions(userId, new ConcurrentHashMap<>());
                inserted[0] = holder.bySubscription().putIfAbsent(subscriptionId, new ProjectRef(projectId, workspaceId)) == null;
                return holder;
            });
            return session;
        });
        return inserted[0];
    }

    /** #57: UNSUBSCRIBE (hoặc SUBSCRIBE bị từ chối) thì gỡ subscription đó. */
    public void removeSubscription(String sessionId, String subscriptionId) {
        if (sessionId == null || subscriptionId == null) {
            return;
        }
        subscriptions.computeIfPresent(sessionId, (id, subs) -> {
            subs.bySubscription().remove(subscriptionId);
            return subs.bySubscription().isEmpty() ? null : subs;
        });
    }

    /** Đóng mọi phiên của user đang nghe topic thuộc project này. */
    public void closeUserProjectSessions(UUID userId, UUID projectId) {
        closeAfterCommit(subs -> subs.userId().equals(userId) && subs.listensToProject(projectId));
    }

    /** Đóng mọi phiên của user đang nghe topic thuộc bất kỳ project nào của workspace này. */
    public void closeUserWorkspaceSessions(UUID userId, UUID workspaceId) {
        closeAfterCommit(subs -> subs.userId().equals(userId) && subs.listensToWorkspace(workspaceId));
    }

    /** #50: Project bị xóa — đóng phiên của mọi user đang nghe topic của project này. */
    public void closeProjectSessions(UUID projectId) {
        closeAfterCommit(subs -> subs.listensToProject(projectId));
    }

    /** #50: Workspace bị xóa — đóng phiên của mọi user đang nghe topic của bất kỳ project nào trong workspace. */
    public void closeWorkspaceSessions(UUID workspaceId) {
        closeAfterCommit(subs -> subs.listensToWorkspace(workspaceId));
    }

    private void closeAfterCommit(Predicate<SessionSubscriptions> matches) {
        runAfterCommit(() -> closeMatching(matches));
    }

    private void runAfterCommit(Runnable action) {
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

    private void closeMatching(Predicate<SessionSubscriptions> matches) {
        List<String> sessionIds = subscriptions.entrySet().stream()
                .filter(e -> matches.test(e.getValue()))
                .map(Map.Entry::getKey)
                .toList();
        closeSessions(sessionIds);
    }

    private void closeSessions(Collection<String> sessionIds) {
        for (String sessionId : sessionIds) {
            WebSocketSession session = sessions.get(sessionId);
            subscriptions.remove(sessionId);
            if (session == null || !session.isOpen()) {
                continue;
            }
            try {
                session.close(CloseStatus.POLICY_VIOLATION);
                log.info("[#50] Đã đóng phiên WebSocket {} do mất quyền", sessionId);
            } catch (IOException | RuntimeException e) {
                // Không để lỗi đóng socket thoát khỏi afterCommit (giao dịch đã commit, không được trả 500)
                log.warn("[#50] Không đóng được phiên WebSocket {}: {}", sessionId, e.getMessage());
            }
        }
    }
}
