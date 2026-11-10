package com.tntask.modules.project.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectSecurityServiceTest {

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private WorkspaceSecurityService workspaceSecurityService;

    @Mock
    private ProjectRepository projectRepository;

    @InjectMocks
    private ProjectSecurityService projectSecurityService;

    @Test
    void getAccessibleProject_Found_ReturnsProject() {
        UUID id = UUID.randomUUID();
        Project project = Project.builder().name("P").build();
        when(projectRepository.findAccessibleById(id)).thenReturn(Optional.of(project));

        assertSame(project, projectSecurityService.getAccessibleProject(id));
    }

    @Test
    void getAccessibleProject_NotFound_Throws404() {
        UUID id = UUID.randomUUID();
        when(projectRepository.findAccessibleById(id)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class, () -> projectSecurityService.getAccessibleProject(id));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void getAccessibleProject_UsesFetchQuery() {
        UUID id = UUID.randomUUID();
        when(projectRepository.findAccessibleById(id)).thenReturn(Optional.of(Project.builder().build()));

        projectSecurityService.getAccessibleProject(id);

        verify(projectRepository).findAccessibleById(id);
        verify(projectRepository, never()).findByIdAndDeletedAtIsNull(any());
    }
}
