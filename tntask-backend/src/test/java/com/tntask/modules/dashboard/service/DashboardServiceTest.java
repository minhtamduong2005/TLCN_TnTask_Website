package com.tntask.modules.dashboard.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.dashboard.dto.MemberTaskStatsProjection;
import com.tntask.modules.dashboard.dto.MemberWorkloadResponse;
import com.tntask.modules.dashboard.dto.ProjectDashboardOverviewResponse;
import com.tntask.modules.dashboard.dto.SprintComparisonResponse;
import com.tntask.modules.dashboard.dto.SprintTaskStatsProjection;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private ProjectSecurityService projectSecurityService;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    private UUID projectId;
    private UUID pmUserId;
    private UUID memberUserId;
    private Project project;
    private User pmUser;
    private User memberUser;
    private ProjectMember pmMember;
    private ProjectMember regularMember;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        pmUserId = UUID.randomUUID();
        memberUserId = UUID.randomUUID();

        project = Project.builder()
                .name("TnTask Core")
                .status(ProjectStatus.ACTIVE)
                .startDate(LocalDate.now().minusDays(10))
                .endDate(LocalDate.now().plusDays(20))
                .build();
        project.setId(projectId);

        pmUser = User.builder()
                .fullName("Trưởng dự án")
                .email("pm@tntask.dev")
                .build();
        pmUser.setId(pmUserId);

        memberUser = User.builder()
                .fullName("Thành viên dự án")
                .email("member@tntask.dev")
                .build();
        memberUser.setId(memberUserId);

        pmMember = ProjectMember.builder()
                .project(project)
                .user(pmUser)
                .role(ProjectRole.PROJECT_MANAGER)
                .status(ProjectMemberStatus.ACTIVE)
                .build();
        pmMember.setId(UUID.randomUUID());

        regularMember = ProjectMember.builder()
                .project(project)
                .user(memberUser)
                .role(ProjectRole.PROJECT_MEMBER)
                .status(ProjectMemberStatus.ACTIVE)
                .build();
        regularMember.setId(UUID.randomUUID());
    }

    @Test
    @DisplayName("FR-DASH-01: Lấy overview toàn bộ project thành công")
    void testGetProjectOverview_EntireProject() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        when(taskRepository.countByProjectIdAndDeletedAtIsNull(projectId)).thenReturn(10L);
        when(taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "TODO")).thenReturn(3L);
        when(taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "IN_PROGRESS")).thenReturn(3L);
        when(taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "REVIEW")).thenReturn(1L);
        when(taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "DONE")).thenReturn(3L);
        when(taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "BLOCKED")).thenReturn(0L);
        when(taskRepository.countOverdueTasksByProjectId(eq(projectId), any(LocalDate.class))).thenReturn(2L);
        when(sprintRepository.countByProjectIdAndStatus(projectId, SprintStatus.ACTIVE)).thenReturn(1L);
        when(projectMemberRepository.countByProjectIdAndStatus(projectId, ProjectMemberStatus.ACTIVE)).thenReturn(2L);

        ProjectDashboardOverviewResponse response = dashboardService.getProjectOverview(projectId, pmUserId, null);

        assertNotNull(response);
        assertEquals(projectId, response.projectId());
        assertEquals("TnTask Core", response.projectName());
        assertNull(response.selectedSprintId());
        assertEquals(10L, response.taskStats().total());
        assertEquals(3L, response.taskStats().done());
        assertEquals(2L, response.overdueTasksCount());
        assertEquals(1L, response.activeSprintsCount());
        assertEquals(2L, response.totalMembersCount());
        assertEquals(30, response.completionPercent()); // 3/10 = 30%
        verify(projectSecurityService).requireProjectMember(project, pmUserId);
    }

    @Test
    @DisplayName("FR-DASH-04: Lấy overview có bộ lọc sprintId cụ thể")
    void testGetProjectOverview_WithSprintFilter() {
        UUID sprintId = UUID.randomUUID();
        Sprint sprint = Sprint.builder()
                .project(project)
                .name("Sprint 1")
                .status(SprintStatus.ACTIVE)
                .build();
        sprint.setId(sprintId);

        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        when(sprintRepository.findByIdAndProjectId(sprintId, projectId)).thenReturn(Optional.of(sprint));
        when(taskRepository.countBySprintIdAndDeletedAtIsNull(sprintId)).thenReturn(5L);
        when(taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "TODO")).thenReturn(1L);
        when(taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "IN_PROGRESS")).thenReturn(2L);
        when(taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "REVIEW")).thenReturn(0L);
        when(taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "DONE")).thenReturn(2L);
        when(taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "BLOCKED")).thenReturn(0L);
        when(taskRepository.countOverdueTasksBySprintId(eq(sprintId), any(LocalDate.class))).thenReturn(1L);
        when(sprintRepository.countByProjectIdAndStatus(projectId, SprintStatus.ACTIVE)).thenReturn(1L);
        when(projectMemberRepository.countByProjectIdAndStatus(projectId, ProjectMemberStatus.ACTIVE)).thenReturn(2L);

        ProjectDashboardOverviewResponse response = dashboardService.getProjectOverview(projectId, pmUserId, sprintId);

        assertNotNull(response);
        assertEquals(sprintId, response.selectedSprintId());
        assertEquals(5L, response.taskStats().total());
        assertEquals(2L, response.taskStats().done());
        assertEquals(1L, response.overdueTasksCount());
        assertEquals(40, response.completionPercent()); // 2/5 = 40%
    }

    @Test
    @DisplayName("FR-DASH-02 & SRS 3.11.3: PM xem thống kê Task của tất cả thành viên trong dự án")
    void testGetMemberWorkload_AsProjectManager() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        when(projectSecurityService.getCurrentUserRole(project, pmUserId)).thenReturn(ProjectRole.PROJECT_MANAGER);
        when(projectMemberRepository.findByProjectIdAndStatusWithUser(projectId, ProjectMemberStatus.ACTIVE))
                .thenReturn(List.of(pmMember, regularMember));

        MemberTaskStatsProjection pmStats = mock(MemberTaskStatsProjection.class);
        when(pmStats.getUserId()).thenReturn(pmUserId);
        when(pmStats.getTotal()).thenReturn(6L);
        when(pmStats.getTodo()).thenReturn(1L);
        when(pmStats.getInProgress()).thenReturn(2L);
        when(pmStats.getReview()).thenReturn(1L);
        when(pmStats.getDone()).thenReturn(2L);
        when(pmStats.getBlocked()).thenReturn(0L);
        when(pmStats.getOverdue()).thenReturn(1L);

        MemberTaskStatsProjection memberStats = mock(MemberTaskStatsProjection.class);
        when(memberStats.getUserId()).thenReturn(memberUserId);
        when(memberStats.getTotal()).thenReturn(4L);
        when(memberStats.getTodo()).thenReturn(1L);
        when(memberStats.getInProgress()).thenReturn(1L);
        when(memberStats.getReview()).thenReturn(0L);
        when(memberStats.getDone()).thenReturn(2L);
        when(memberStats.getBlocked()).thenReturn(0L);
        when(memberStats.getOverdue()).thenReturn(0L);

        when(taskRepository.getMemberTaskStatsByProjectId(eq(projectId), any(LocalDate.class)))
                .thenReturn(List.of(pmStats, memberStats));

        List<MemberWorkloadResponse> workload = dashboardService.getMemberWorkload(projectId, pmUserId);

        assertNotNull(workload);
        assertEquals(2, workload.size());
        assertEquals(pmUserId, workload.get(0).userId());
        assertEquals(6L, workload.get(0).totalTasks());
        assertEquals(33, workload.get(0).completionPercent()); // 2/6 = 33%

        assertEquals(memberUserId, workload.get(1).userId());
        assertEquals(4L, workload.get(1).totalTasks());
        assertEquals(50, workload.get(1).completionPercent()); // 2/4 = 50%
    }

    @Test
    @DisplayName("FR-DASH-02 & SRS 3.11.3: Project Member chỉ xem thống kê của bản thân")
    void testGetMemberWorkload_AsProjectMember() {
        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        when(projectSecurityService.getCurrentUserRole(project, memberUserId)).thenReturn(ProjectRole.PROJECT_MEMBER);
        when(projectMemberRepository.findByProjectIdAndUserIdAndStatus(projectId, memberUserId, ProjectMemberStatus.ACTIVE))
                .thenReturn(Optional.of(regularMember));

        MemberTaskStatsProjection memberStats = mock(MemberTaskStatsProjection.class);
        when(memberStats.getTotal()).thenReturn(4L);
        when(memberStats.getTodo()).thenReturn(1L);
        when(memberStats.getInProgress()).thenReturn(1L);
        when(memberStats.getReview()).thenReturn(0L);
        when(memberStats.getDone()).thenReturn(2L);
        when(memberStats.getBlocked()).thenReturn(0L);
        when(memberStats.getOverdue()).thenReturn(1L);

        when(taskRepository.getMemberTaskStatsByProjectIdAndUserId(eq(projectId), eq(memberUserId), any(LocalDate.class)))
                .thenReturn(Optional.of(memberStats));

        List<MemberWorkloadResponse> workload = dashboardService.getMemberWorkload(projectId, memberUserId);

        assertNotNull(workload);
        assertEquals(1, workload.size(), "Member thông thường chỉ nhận được số liệu của chính họ");
        assertEquals(memberUserId, workload.get(0).userId());
        assertEquals("Thành viên dự án", workload.get(0).fullName());
        assertEquals(4L, workload.get(0).totalTasks());
        assertEquals(1L, workload.get(0).overdueTasks());
        assertEquals(50, workload.get(0).completionPercent());
    }

    @Test
    @DisplayName("FR-DASH-03: So sánh các Sprint đã/đang chạy thành công")
    void testGetSprintComparison() {
        UUID sprint1Id = UUID.randomUUID();
        UUID sprint2Id = UUID.randomUUID();

        Sprint sprint1 = Sprint.builder()
                .project(project)
                .name("Sprint 1 (Hoàn thành)")
                .goal("Xây dựng xác thực")
                .startDate(LocalDate.now().minusDays(30))
                .endDate(LocalDate.now().minusDays(16))
                .status(SprintStatus.COMPLETED)
                .build();
        sprint1.setId(sprint1Id);

        Sprint sprint2 = Sprint.builder()
                .project(project)
                .name("Sprint 2 (Đang chạy)")
                .goal("Xây dựng Kanban & Dashboard")
                .startDate(LocalDate.now().minusDays(15))
                .endDate(LocalDate.now().plusDays(5))
                .status(SprintStatus.ACTIVE)
                .build();
        sprint2.setId(sprint2Id);

        when(projectSecurityService.getAccessibleProject(projectId)).thenReturn(project);
        when(sprintRepository.findByProjectIdOrderByStartDateAscCreatedAtDesc(projectId))
                .thenReturn(List.of(sprint1, sprint2));

        SprintTaskStatsProjection s1Stats = mock(SprintTaskStatsProjection.class);
        when(s1Stats.getSprintId()).thenReturn(sprint1Id);
        when(s1Stats.getTotal()).thenReturn(8L);
        when(s1Stats.getDone()).thenReturn(8L);
        when(s1Stats.getTodo()).thenReturn(0L);
        when(s1Stats.getInProgress()).thenReturn(0L);
        when(s1Stats.getReview()).thenReturn(0L);
        when(s1Stats.getBlocked()).thenReturn(0L);
        when(s1Stats.getOverdue()).thenReturn(0L);

        SprintTaskStatsProjection s2Stats = mock(SprintTaskStatsProjection.class);
        when(s2Stats.getSprintId()).thenReturn(sprint2Id);
        when(s2Stats.getTotal()).thenReturn(10L);
        when(s2Stats.getDone()).thenReturn(4L);
        when(s2Stats.getTodo()).thenReturn(2L);
        when(s2Stats.getInProgress()).thenReturn(3L);
        when(s2Stats.getReview()).thenReturn(1L);
        when(s2Stats.getBlocked()).thenReturn(0L);
        when(s2Stats.getOverdue()).thenReturn(2L);

        when(taskRepository.getSprintTaskStatsByProjectId(eq(projectId), any(LocalDate.class)))
                .thenReturn(List.of(s1Stats, s2Stats));

        List<SprintComparisonResponse> comparison = dashboardService.getSprintComparison(projectId, pmUserId);

        assertNotNull(comparison);
        assertEquals(2, comparison.size());

        // Sprint 1
        SprintComparisonResponse r1 = comparison.get(0);
        assertEquals(sprint1Id, r1.sprintId());
        assertEquals(8L, r1.totalTasks());
        assertEquals(8L, r1.completedTasks());
        assertEquals(0L, r1.incompleteTasks());
        assertEquals(100, r1.completionPercent());

        // Sprint 2
        SprintComparisonResponse r2 = comparison.get(1);
        assertEquals(sprint2Id, r2.sprintId());
        assertEquals(10L, r2.totalTasks());
        assertEquals(4L, r2.completedTasks());
        assertEquals(6L, r2.incompleteTasks());
        assertEquals(2L, r2.overdueTasks());
        assertEquals(40, r2.completionPercent()); // 4/10 = 40%
    }

    @Test
    @DisplayName("Phiên 2 (#3): project hoặc workspace đã xóa thì trả 404")
    void testGetProjectOverview_DeletedProject_NotFound() {
        when(projectSecurityService.getAccessibleProject(projectId))
                .thenThrow(new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", org.springframework.http.HttpStatus.NOT_FOUND));

        AppException ex = assertThrows(AppException.class,
                () -> dashboardService.getProjectOverview(projectId, pmUserId, null));
        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, ex.getStatus());
        verify(taskRepository, never()).countByProjectIdAndDeletedAtIsNull(any());
    }
}
