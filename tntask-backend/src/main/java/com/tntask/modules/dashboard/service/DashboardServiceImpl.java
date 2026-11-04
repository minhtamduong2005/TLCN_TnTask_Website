package com.tntask.modules.dashboard.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.dashboard.dto.MemberTaskStatsProjection;
import com.tntask.modules.dashboard.dto.MemberWorkloadResponse;
import com.tntask.modules.dashboard.dto.ProjectDashboardOverviewResponse;
import com.tntask.modules.dashboard.dto.SprintComparisonResponse;
import com.tntask.modules.dashboard.dto.SprintTaskStatsProjection;
import com.tntask.modules.project.dto.ProjectTaskStatsResponse;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ Dashboard & Báo cáo (SRS Mục 3.11, FR-DASH-01 -> FR-DASH-04).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectSecurityService projectSecurityService;
    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;

    @Override
    @Transactional(readOnly = true)
    public ProjectDashboardOverviewResponse getProjectOverview(UUID projectId, UUID currentUserId, UUID sprintId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        LocalDate today = LocalDate.now();
        long total;
        long todo;
        long inProgress;
        long review;
        long done;
        long blocked;
        long overdue;

        if (sprintId != null) {
            // Kiểm tra Sprint có thuộc Project không (FR-DASH-04)
            sprintRepository.findByIdAndProjectId(sprintId, projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Sprint trong Dự án này"));

            total = taskRepository.countBySprintIdAndDeletedAtIsNull(sprintId);
            todo = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "TODO");
            inProgress = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "IN_PROGRESS");
            review = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "REVIEW");
            done = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "DONE");
            blocked = taskRepository.countBySprintIdAndStatusAndDeletedAtIsNull(sprintId, "BLOCKED");
            overdue = taskRepository.countOverdueTasksBySprintId(sprintId, today);
        } else {
            // Tổng quan toàn bộ Project
            total = taskRepository.countByProjectIdAndDeletedAtIsNull(projectId);
            todo = taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "TODO");
            inProgress = taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "IN_PROGRESS");
            review = taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "REVIEW");
            done = taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "DONE");
            blocked = taskRepository.countByProjectIdAndStatusAndDeletedAtIsNull(projectId, "BLOCKED");
            overdue = taskRepository.countOverdueTasksByProjectId(projectId, today);
        }

        ProjectTaskStatsResponse stats = ProjectTaskStatsResponse.of(total, todo, inProgress, review, done, blocked, overdue);
        long activeSprintsCount = sprintRepository.countByProjectIdAndStatus(projectId, SprintStatus.ACTIVE);
        long totalMembersCount = projectMemberRepository.countByProjectIdAndStatus(projectId, ProjectMemberStatus.ACTIVE);

        return new ProjectDashboardOverviewResponse(
                project.getId(),
                project.getName(),
                sprintId,
                stats,
                activeSprintsCount,
                overdue,
                totalMembersCount,
                stats.completionPercent()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<MemberWorkloadResponse> getMemberWorkload(UUID projectId, UUID currentUserId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        ProjectRole currentRole = projectSecurityService.getCurrentUserRole(project, currentUserId);
        boolean isPM = currentRole == ProjectRole.PROJECT_MANAGER;
        LocalDate today = LocalDate.now();

        // SRS 3.11.3: PM xem tất cả thành viên, Member chỉ xem số liệu của bản thân
        if (isPM) {
            List<ProjectMember> members = projectMemberRepository.findByProjectIdAndStatusWithUser(
                    projectId, ProjectMemberStatus.ACTIVE
            );

            List<MemberTaskStatsProjection> statsList = taskRepository.getMemberTaskStatsByProjectId(projectId, today);
            Map<UUID, MemberTaskStatsProjection> statsMap = statsList.stream()
                    .collect(Collectors.toMap(MemberTaskStatsProjection::getUserId, s -> s, (s1, s2) -> s1));

            return members.stream()
                    .map(m -> mapToMemberWorkload(m, statsMap.get(m.getUser().getId())))
                    .sorted(Comparator.comparingLong(MemberWorkloadResponse::totalTasks).reversed()
                            .thenComparing(MemberWorkloadResponse::fullName))
                    .toList();
        } else {
            ProjectMember currentMember = projectMemberRepository.findByProjectIdAndUserIdAndStatus(
                    projectId, currentUserId, ProjectMemberStatus.ACTIVE
            ).orElseThrow(() -> new AppException("Không tìm thấy thông tin thành viên của bạn trong dự án", HttpStatus.FORBIDDEN));

            Optional<MemberTaskStatsProjection> statOpt = taskRepository.getMemberTaskStatsByProjectIdAndUserId(
                    projectId, currentUserId, today
            );

            return List.of(mapToMemberWorkload(currentMember, statOpt.orElse(null)));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SprintComparisonResponse> getSprintComparison(UUID projectId, UUID currentUserId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        List<Sprint> sprints = sprintRepository.findByProjectIdOrderByStartDateAscCreatedAtDesc(projectId);
        LocalDate today = LocalDate.now();

        List<SprintTaskStatsProjection> statsList = taskRepository.getSprintTaskStatsByProjectId(projectId, today);
        Map<UUID, SprintTaskStatsProjection> statsMap = statsList.stream()
                .collect(Collectors.toMap(SprintTaskStatsProjection::getSprintId, s -> s, (s1, s2) -> s1));

        return sprints.stream()
                .map(s -> {
                    SprintTaskStatsProjection stat = statsMap.get(s.getId());
                    long total = stat != null ? stat.getTotal() : 0;
                    long todo = stat != null ? stat.getTodo() : 0;
                    long inProgress = stat != null ? stat.getInProgress() : 0;
                    long review = stat != null ? stat.getReview() : 0;
                    long done = stat != null ? stat.getDone() : 0;
                    long blocked = stat != null ? stat.getBlocked() : 0;
                    long overdue = stat != null ? stat.getOverdue() : 0;
                    long incomplete = total - done;
                    int percent = total > 0 ? (int) Math.round(((double) done / total) * 100) : 0;

                    return new SprintComparisonResponse(
                            s.getId(),
                            s.getName(),
                            s.getGoal(),
                            s.getStartDate(),
                            s.getEndDate(),
                            s.getStatus(),
                            total,
                            done,
                            incomplete,
                            todo,
                            inProgress,
                            review,
                            blocked,
                            overdue,
                            percent
                    );
                })
                .toList();
    }

    private Project getProjectOrThrow(UUID projectId) {
        return projectRepository.findByIdAndDeletedAtIsNull(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Dự án hoặc dự án đã bị xóa"));
    }

    private MemberWorkloadResponse mapToMemberWorkload(ProjectMember member, MemberTaskStatsProjection stat) {
        long total = stat != null ? stat.getTotal() : 0;
        long todo = stat != null ? stat.getTodo() : 0;
        long inProgress = stat != null ? stat.getInProgress() : 0;
        long review = stat != null ? stat.getReview() : 0;
        long done = stat != null ? stat.getDone() : 0;
        long blocked = stat != null ? stat.getBlocked() : 0;
        long overdue = stat != null ? stat.getOverdue() : 0;
        int percent = total > 0 ? (int) Math.round(((double) done / total) * 100) : 0;

        return new MemberWorkloadResponse(
                member.getUser().getId(),
                member.getUser().getFullName(),
                member.getUser().getEmail(),
                member.getUser().getAvatarUrl(),
                member.getRole(),
                total,
                todo,
                inProgress,
                review,
                done,
                blocked,
                overdue,
                percent
        );
    }
}

