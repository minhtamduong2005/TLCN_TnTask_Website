package com.tntask.modules.project.service;

import com.tntask.common.exception.AppException;
import com.tntask.config.WebSocketSessionRegistry;
import com.tntask.modules.activitylog.service.ActivityLogService;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.task.repository.SubtaskRepository;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock private ProjectMemberRepository projectMemberRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private TaskAssigneeRepository taskAssigneeRepository;
    @Mock private SubtaskRepository subtaskRepository;
    @Mock private ProjectSecurityService projectSecurityService;
    @Mock private ActivityLogService activityLogService;
    @Mock private WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private ProjectService projectService;

    private final UUID projectId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private Project project;
    private User removedUser;

    @BeforeEach
    void setUp() {
        project = Project.builder().name("P").build();
        project.setId(projectId);
        removedUser = User.builder().fullName("B").build();
        removedUser.setId(UUID.randomUUID());
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
    }

    private ProjectMember member(ProjectRole role) {
        ProjectMember m = ProjectMember.builder().project(project).user(removedUser)
                .role(role).status(ProjectMemberStatus.ACTIVE).build();
        m.setId(UUID.randomUUID());
        when(projectMemberRepository.findById(m.getId())).thenReturn(Optional.of(m));
        return m;
    }

    @Test
    void removeMember_ClosesUserProjectSessions() {
        ProjectMember m = member(ProjectRole.PROJECT_MEMBER);

        projectService.removeMember(projectId, actorId, m.getId());

        verify(webSocketSessionRegistry).closeUserProjectSessions(removedUser.getId(), projectId);
    }

    @Test
    void removeMember_LastManager_DoesNotCloseSessions() {
        ProjectMember m = member(ProjectRole.PROJECT_MANAGER);
        when(projectMemberRepository.countByProjectIdAndRoleAndStatus(projectId, ProjectRole.PROJECT_MANAGER, ProjectMemberStatus.ACTIVE))
                .thenReturn(1L);
        when(projectSecurityService.isWorkspaceOwner(project, actorId)).thenReturn(false);

        assertThrows(AppException.class, () -> projectService.removeMember(projectId, actorId, m.getId()));

        verify(webSocketSessionRegistry, never()).closeUserProjectSessions(any(), any());
    }
}
