package com.tntask.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WebSocketSessionRegistryTest {

    private WebSocketSessionRegistry registry;
    private WebSocketSession s1, s2, s3;
    private final UUID userA = UUID.randomUUID();
    private final UUID userB = UUID.randomUUID();
    private final UUID projectP = UUID.randomUUID();
    private final UUID projectQ = UUID.randomUUID();
    private final UUID workspaceW = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        registry = new WebSocketSessionRegistry();
        s1 = session("s1");
        s2 = session("s2");
        s3 = session("s3");
        registry.recordSubscription("s1", "sub-0", userA, projectP, workspaceW);
        registry.recordSubscription("s2", "sub-0", userA, projectQ, workspaceW);
        registry.recordSubscription("s3", "sub-0", userB, projectP, workspaceW);
    }

    private WebSocketSession session(String id) {
        WebSocketSession s = mock(WebSocketSession.class);
        lenient().when(s.getId()).thenReturn(id);
        lenient().when(s.isOpen()).thenReturn(true);
        registry.register(s);
        return s;
    }

    // ===== #46: khóa tài khoản đóng mọi phiên của user =====

    @Test
    void closeUserSessions_ClosesSessionWithoutProjectSubscription() throws Exception {
        WebSocketSession s4 = session("s4");
        registry.bindUser("s4", userA);

        registry.closeUserSessions(userA);

        verify(s4).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void closeUserSessions_LeavesOtherUsers() throws Exception {
        registry.bindUser("s1", userA);
        registry.bindUser("s3", userB);

        registry.closeUserSessions(userA);

        verify(s1).close(CloseStatus.POLICY_VIOLATION);
        verify(s2).close(CloseStatus.POLICY_VIOLATION); // phiên có subscription của userA cũng bị đóng
        verify(s3, never()).close(any());
    }

    @Test
    void unregister_RemovesUserBinding() throws Exception {
        WebSocketSession s4 = session("s4");
        registry.bindUser("s4", userA);
        registry.unregister("s4");

        registry.closeUserSessions(userA);

        verify(s4, never()).close(any());
    }

    @Test
    void bindUser_UnknownSession_Ignored() throws Exception {
        registry.bindUser("ghost", userB);
        WebSocketSession ghost = session("ghost");

        registry.closeUserSessions(userB);

        verify(ghost, never()).close(any());
        verify(s3).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void closeUserProjectSessions_ClosesOnlyMatchingSessions() throws Exception {
        registry.closeUserProjectSessions(userA, projectP);

        verify(s1).close(CloseStatus.POLICY_VIOLATION);
        verify(s2, never()).close(any());
        verify(s3, never()).close(any());
    }

    @Test
    void closeUserWorkspaceSessions_ClosesSessionsOfAnyProjectInWorkspace() throws Exception {
        registry.closeUserWorkspaceSessions(userA, workspaceW);

        verify(s1).close(CloseStatus.POLICY_VIOLATION);
        verify(s2).close(CloseStatus.POLICY_VIOLATION);
        verify(s3, never()).close(any());
    }

    @Test
    void close_InsideTransaction_DefersUntilAfterCommit() throws Exception {
        TransactionSynchronizationManager.initSynchronization();
        try {
            registry.closeUserProjectSessions(userA, projectP);
            verify(s1, never()).close(any());

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            verify(s1).close(CloseStatus.POLICY_VIOLATION);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void close_SessionThrowsRuntimeException_DoesNotPropagate() throws Exception {
        doThrow(new IllegalStateException("đang đóng")).when(s1).close(any());

        org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> registry.closeUserProjectSessions(userA, projectP));
    }

    @Test
    void unregister_RemovesSubscriptions() throws Exception {
        registry.unregister("s1");

        registry.closeUserProjectSessions(userA, projectP);

        verify(s1, never()).close(any());
    }

    // ===== Phiên 4 (#57): theo dõi UNSUBSCRIBE, bỏ entry rác =====

    @Test
    void removeSubscription_ThenClose_DoesNotCloseSession() throws Exception {
        registry.removeSubscription("s1", "sub-0");

        registry.closeUserProjectSessions(userA, projectP);

        verify(s1, never()).close(any());
    }

    @Test
    void removeSubscription_OtherSubStillMatches_Closes() throws Exception {
        registry.recordSubscription("s1", "sub-1", userA, projectP, workspaceW);
        registry.removeSubscription("s1", "sub-0");

        registry.closeUserProjectSessions(userA, projectP);

        verify(s1).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void recordSubscription_UnknownSession_Ignored() throws Exception {
        registry.unregister("s1");
        // SUBSCRIBE xử lý trễ sau khi phiên đã đóng
        registry.recordSubscription("s1", "sub-1", userA, projectP, workspaceW);
        registry.recordSubscription("ghost", "sub-0", userA, projectP, workspaceW);

        WebSocketSession again = session("s1");
        registry.closeUserProjectSessions(userA, projectP);

        verify(again, never()).close(any());
        verify(s1, never()).close(any());
    }

    @Test
    void closeUserWorkspaceSessions_NullWorkspaceId_NotMatched() throws Exception {
        WebSocketSession s4 = session("s4");
        registry.recordSubscription("s4", "sub-0", userA, UUID.randomUUID(), null);

        registry.closeUserWorkspaceSessions(userA, workspaceW);

        verify(s4, never()).close(any());
    }

    // ===== Phiên 4 (#50): xóa project/workspace đóng phiên của mọi user =====

    @Test
    void closeProjectSessions_ClosesAllUsersOfProject() throws Exception {
        registry.closeProjectSessions(projectP);

        verify(s1).close(CloseStatus.POLICY_VIOLATION);
        verify(s3).close(CloseStatus.POLICY_VIOLATION);
        verify(s2, never()).close(any());
    }

    @Test
    void closeWorkspaceSessions_ClosesAllUsersOfWorkspace() throws Exception {
        WebSocketSession s4 = session("s4");
        registry.recordSubscription("s4", "sub-0", userB, UUID.randomUUID(), UUID.randomUUID());

        registry.closeWorkspaceSessions(workspaceW);

        verify(s1).close(CloseStatus.POLICY_VIOLATION);
        verify(s2).close(CloseStatus.POLICY_VIOLATION);
        verify(s3).close(CloseStatus.POLICY_VIOLATION);
        verify(s4, never()).close(any());
    }

    @Test
    void closeProjectSessions_InsideTransaction_DefersUntilAfterCommit() throws Exception {
        TransactionSynchronizationManager.initSynchronization();
        try {
            registry.closeProjectSessions(projectP);
            verify(s1, never()).close(any());
            verify(s3, never()).close(any());

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            verify(s1).close(CloseStatus.POLICY_VIOLATION);
            verify(s3).close(CloseStatus.POLICY_VIOLATION);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    // ===== Review Phiên 4: subscription id trùng không ghi đè =====

    @Test
    void recordSubscription_DuplicateId_KeepsFirstAndReturnsFalse() throws Exception {
        boolean inserted = registry.recordSubscription("s1", "sub-0", userA, projectQ, workspaceW);

        org.junit.jupiter.api.Assertions.assertFalse(inserted);
        registry.closeUserProjectSessions(userA, projectP);
        verify(s1).close(CloseStatus.POLICY_VIOLATION);
    }

    @Test
    void recordSubscription_NewId_ReturnsTrue() {
        org.junit.jupiter.api.Assertions.assertTrue(
                registry.recordSubscription("s1", "sub-1", userA, projectQ, workspaceW));
    }

    // ===== #46 =====

    @Test
    void unbindUser_RemovesOwnerAndSubscriptions() throws Exception {
        WebSocketSession s4 = session("s4");
        registry.bindUser("s4", userA);
        registry.recordSubscription("s4", "sub-1", userA, projectP, workspaceW);

        registry.unbindUser("s4");
        registry.closeUserSessions(userA);

        verify(s4, never()).close(any());
    }
}
