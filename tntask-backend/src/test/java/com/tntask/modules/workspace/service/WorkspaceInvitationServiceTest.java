package com.tntask.modules.workspace.service;

import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.auth.service.EmailService;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.workspace.dto.InviteMemberRequest;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.workspace.entity.WorkspaceInvitation;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.repository.WorkspaceInvitationRepository;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import com.tntask.modules.workspace.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkspaceInvitationServiceTest {

    @Mock
    private WorkspaceInvitationRepository workspaceInvitationRepository;
    @Mock
    private WorkspaceRepository workspaceRepository;
    @Mock
    private WorkspaceMemberRepository workspaceMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private WorkspaceSecurityService workspaceSecurityService;
    @Mock
    private EmailService emailService;
    @Mock
    private NotificationService notificationService;
    @InjectMocks
    private WorkspaceInvitationService service;

    private final UUID workspaceId = UUID.randomUUID();
    private final UUID inviterId = UUID.randomUUID();
    private final UUID invitationId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        Workspace ws = Workspace.builder().name("W").build();
        ws.setId(workspaceId);
        User inviter = User.builder().fullName("Inviter").email("i@x").build();
        inviter.setId(inviterId);
        WorkspaceMember inviterMember = WorkspaceMember.builder().workspace(ws).user(inviter).role(WorkspaceRole.OWNER).build();
        when(workspaceSecurityService.requireOwnerOrManager(workspaceId, inviterId)).thenReturn(inviterMember);
        when(workspaceInvitationRepository.findByWorkspaceIdAndEmailAndStatus(eq(workspaceId), any(), any())).thenReturn(Optional.empty());
        when(workspaceInvitationRepository.save(any())).thenAnswer(inv -> {
            WorkspaceInvitation i = inv.getArgument(0);
            i.setId(invitationId);
            return i;
        });
    }

    @Test
    void inviteMember_RegisteredUser_Notified() {
        User invitee = User.builder().fullName("Invitee").email("new@x").build();
        invitee.setId(UUID.randomUUID());
        when(userRepository.findByEmail("new@x")).thenReturn(Optional.of(invitee));

        service.inviteMember(workspaceId, inviterId, new InviteMemberRequest("new@x", WorkspaceRole.PROJECT_MEMBER));

        verify(notificationService).createNotification(eq(invitee.getId()), eq("WORKSPACE_INVITATION"), any(), any(),
                eq("WORKSPACE_INVITATION"), eq(invitationId));
    }

    @Test
    void inviteMember_UnregisteredEmail_NoNotification() {
        when(userRepository.findByEmail("ghost@x")).thenReturn(Optional.empty());

        service.inviteMember(workspaceId, inviterId, new InviteMemberRequest("ghost@x", WorkspaceRole.PROJECT_MEMBER));

        verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
    }
}
