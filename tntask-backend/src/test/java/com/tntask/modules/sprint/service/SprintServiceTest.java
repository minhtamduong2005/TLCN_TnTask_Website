package com.tntask.modules.sprint.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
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
class SprintServiceTest {

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @InjectMocks
    private SprintService sprintService;

    private UUID sprintId;
    private UUID projectId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        sprintId = UUID.randomUUID();
        projectId = UUID.randomUUID();
        userId = UUID.randomUUID();

        Project project = Project.builder().name("P").build();
        project.setId(projectId);
        Sprint sprint = Sprint.builder().name("S1").status(SprintStatus.PLANNED).project(project).build();
        sprint.setId(sprintId);

        when(sprintRepository.findById(sprintId)).thenReturn(Optional.of(sprint));
        lenient().when(projectSecurityService.getAccessibleProject(projectId))
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));
    }

    @Test
    void getSprintDetail_DeletedProject_NotFound() {
        AppException ex = assertThrows(AppException.class, () -> sprintService.getSprintDetail(sprintId, userId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(projectSecurityService, never()).requireProjectMember(any(), any());
    }

    @Test
    void startSprint_DeletedProject_NotFound() {
        AppException ex = assertThrows(AppException.class, () -> sprintService.startSprint(sprintId, userId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(sprintRepository, never()).save(any());
    }

    // #8: tạm khóa / lưu trữ chặn trước khi lưu
    @Test
    void startSprint_NotWritable_RejectedBeforeSave() {
        doReturn(null).when(projectSecurityService).getAccessibleProject(projectId);
        doThrow(new AppException("x", HttpStatus.FORBIDDEN)).when(projectSecurityService).requireWritable(any());

        AppException ex = assertThrows(AppException.class, () -> sprintService.startSprint(sprintId, userId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(sprintRepository, never()).save(any());
    }
}
