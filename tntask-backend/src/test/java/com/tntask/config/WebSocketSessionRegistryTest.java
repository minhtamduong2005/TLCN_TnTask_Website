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
        registry.recordSubscription("s1", userA, projectP, workspaceW);
        registry.recordSubscription("s2", userA, projectQ, workspaceW);
        registry.recordSubscription("s3", userB, projectP, workspaceW);
    }

    private WebSocketSession session(String id) {
        WebSocketSession s = mock(WebSocketSession.class);
        lenient().when(s.getId()).thenReturn(id);
        lenient().when(s.isOpen()).thenReturn(true);
        registry.register(s);
        return s;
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
}
