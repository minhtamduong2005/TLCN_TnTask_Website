package com.tntask.modules.dashboard.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.ai.client.GeminiAiClient;
import com.tntask.modules.dashboard.dto.AiDashboardInsightsResponse;
import com.tntask.modules.dashboard.dto.MemberTaskStatsProjection;
import com.tntask.modules.dashboard.dto.MemberWorkloadResponse;
import com.tntask.modules.dashboard.dto.ProjectDashboardOverviewResponse;
import com.tntask.modules.dashboard.dto.SprintComparisonResponse;
import com.tntask.modules.dashboard.dto.SprintTaskStatsProjection;
import com.tntask.modules.dashboard.entity.AiDashboardInsight;
import com.tntask.modules.dashboard.repository.AiDashboardInsightRepository;
import com.tntask.modules.project.dto.ProjectTaskStatsResponse;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.sprint.entity.Sprint;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.repository.SprintRepository;
import com.tntask.modules.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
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

    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectSecurityService projectSecurityService;
    private final SprintRepository sprintRepository;
    private final TaskRepository taskRepository;
    private final AiDashboardInsightRepository aiDashboardInsightRepository;
    private final GeminiAiClient geminiAiClient;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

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
        return projectSecurityService.getAccessibleProject(projectId);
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

    @Override
    @Transactional(readOnly = true)
    public AiDashboardInsightsResponse getLatestAiInsights(UUID projectId, UUID currentUserId, UUID sprintId) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        if (sprintId != null) {
            sprintRepository.findByIdAndProjectId(sprintId, projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Sprint trong Dự án này"));
        }

        return findSavedInsight(projectId, sprintId)
                .map(this::toInsightsResponse)
                .orElse(null);
    }

    @Override
    public AiDashboardInsightsResponse generateAiInsights(UUID projectId, UUID currentUserId, UUID sprintId) {
        // Đọc số liệu trong giao dịch ngắn để không giữ kết nối DB trong lúc chờ Gemini phản hồi
        InsightsContext context = prepareInsightsContext(projectId, currentUserId, sprintId);

        String aiResponse = null;
        try {
            aiResponse = geminiAiClient.generate(context.prompt());
        } catch (Exception e) {
            log.warn("[AI Dashboard Insights] Gọi Gemini thất bại, chuyển sang chế độ quy tắc: {}", e.getMessage());
        }

        AiDashboardInsightsResponse result = parseAiInsightsOrFallback(aiResponse, context.overview());
        return saveLatestInsight(projectId, sprintId, currentUserId, result);
    }

    private record InsightsContext(ProjectDashboardOverviewResponse overview, String prompt) {}

    private InsightsContext prepareInsightsContext(UUID projectId, UUID currentUserId, UUID sprintId) {
        return transactionTemplate.execute(status -> {
            Project project = getProjectOrThrow(projectId);
            projectSecurityService.requireProjectMember(project, currentUserId);

            ProjectDashboardOverviewResponse overview = getProjectOverview(projectId, currentUserId, sprintId);
            List<MemberWorkloadResponse> workloads = getMemberWorkload(projectId, currentUserId);

            String scopeName = "Toàn bộ công việc trong Dự án";
            if (sprintId != null) {
                scopeName = sprintRepository.findByIdAndProjectId(sprintId, projectId)
                        .map(s -> "Sprint: " + s.getName())
                        .orElse("Sprint đã chọn");
            }

            String prompt = buildAiInsightsPrompt(project.getName(), scopeName, overview, workloads);
            return new InsightsContext(overview, prompt);
        });
    }

    private AiDashboardInsightsResponse parseAiInsightsOrFallback(
            String aiResponse,
            ProjectDashboardOverviewResponse overview
    ) {
        if (aiResponse != null && !aiResponse.isBlank()) {
            try {
                String cleanJson = aiResponse.trim();
                if (cleanJson.startsWith("```json")) {
                    cleanJson = cleanJson.substring(7);
                } else if (cleanJson.startsWith("```")) {
                    cleanJson = cleanJson.substring(3);
                }
                if (cleanJson.endsWith("```")) {
                    cleanJson = cleanJson.substring(0, cleanJson.length() - 3);
                }
                cleanJson = cleanJson.trim();

                JsonNode root = objectMapper.readTree(cleanJson);
                String summary = root.path("summary").asText("");
                String tone = root.path("evaluationTone").asText("ON_TRACK");
                List<String> strengths = objectMapper.convertValue(root.path("strengths"), new TypeReference<List<String>>() {});
                List<String> risks = objectMapper.convertValue(root.path("risks"), new TypeReference<List<String>>() {});
                List<String> recommendations = objectMapper.convertValue(root.path("recommendations"), new TypeReference<List<String>>() {});

                return new AiDashboardInsightsResponse(
                        summary != null && !summary.isBlank() ? summary : "Đã hoàn thành phân tích dữ liệu dự án.",
                        tone != null && !tone.isBlank() ? tone : "ON_TRACK",
                        strengths != null ? strengths : List.of(),
                        risks != null ? risks : List.of(),
                        recommendations != null ? recommendations : List.of(),
                        LocalDateTime.now()
                );
            } catch (Exception e) {
                log.warn("[AI Dashboard Insights] Lỗi phân tích JSON từ Gemini: {}. Chuyển sang fallback quy tắc.", e.getMessage());
            }
        }

        // Chế độ dự phòng (Rule-based Fallback)
        return buildFallbackInsights(overview);
    }

    private AiDashboardInsightsResponse saveLatestInsight(
            UUID projectId,
            UUID sprintId,
            UUID currentUserId,
            AiDashboardInsightsResponse result
    ) {
        try {
            return upsertInsightInTx(projectId, sprintId, currentUserId, result);
        } catch (DataIntegrityViolationException ex) {
            // Hai request cùng tạo lần đầu cho cùng phạm vi -> thử cập nhật lại bản ghi vừa được commit
            return upsertInsightInTx(projectId, sprintId, currentUserId, result);
        }
    }

    private AiDashboardInsightsResponse upsertInsightInTx(
            UUID projectId,
            UUID sprintId,
            UUID currentUserId,
            AiDashboardInsightsResponse result
    ) {
        return transactionTemplate.execute(status -> {
            AiDashboardInsight entity = findSavedInsight(projectId, sprintId)
                    .orElseGet(() -> AiDashboardInsight.builder()
                            .projectId(projectId)
                            .sprintId(sprintId)
                            .build());

            entity.setSummary(result.summary());
            entity.setEvaluationTone(result.evaluationTone());
            entity.setStrengthsJson(writeJsonList(result.strengths()));
            entity.setRisksJson(writeJsonList(result.risks()));
            entity.setRecommendationsJson(writeJsonList(result.recommendations()));
            entity.setGeneratedBy(currentUserId);
            entity.setGeneratedAt(Instant.now());

            AiDashboardInsight saved = aiDashboardInsightRepository.saveAndFlush(entity);
            return toInsightsResponse(saved);
        });
    }

    private Optional<AiDashboardInsight> findSavedInsight(UUID projectId, UUID sprintId) {
        return sprintId == null
                ? aiDashboardInsightRepository.findByProjectIdAndSprintIdIsNull(projectId)
                : aiDashboardInsightRepository.findByProjectIdAndSprintId(projectId, sprintId);
    }

    private AiDashboardInsightsResponse toInsightsResponse(AiDashboardInsight entity) {
        LocalDateTime generatedAt = LocalDateTime.ofInstant(entity.getGeneratedAt(), ZoneId.systemDefault());
        return new AiDashboardInsightsResponse(
                entity.getSummary(),
                entity.getEvaluationTone(),
                readJsonList(entity.getStrengthsJson()),
                readJsonList(entity.getRisksJson()),
                readJsonList(entity.getRecommendationsJson()),
                generatedAt
        );
    }

    private String writeJsonList(List<String> items) {
        try {
            return objectMapper.writeValueAsString(items != null ? items : List.of());
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> readJsonList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() {});
            return list != null ? list : List.of();
        } catch (Exception e) {
            return List.of();
        }
    }

    private String buildAiInsightsPrompt(String projectName, String scopeName, ProjectDashboardOverviewResponse o, List<MemberWorkloadResponse> workloads) {
        ProjectTaskStatsResponse stats = o.taskStats();
        long total = stats != null ? stats.total() : 0;
        long todo = stats != null ? stats.todo() : 0;
        long inProgress = stats != null ? stats.inProgress() : 0;
        long review = stats != null ? stats.review() : 0;
        long done = stats != null ? stats.done() : 0;
        long blocked = stats != null ? stats.blocked() : 0;
        long overdue = o.overdueTasksCount();
        int completionPercent = o.completionPercent();

        StringBuilder sb = new StringBuilder();
        sb.append("Bạn là một chuyên gia Quản lý Dự án Agile và Scrum Master dày dặn kinh nghiệm. Hãy phân tích tình hình tiến độ của dự án phần mềm dựa trên các số liệu định lượng sau:\n");
        sb.append("- Tên dự án: ").append(projectName).append("\n");
        sb.append("- Phạm vi thống kê: ").append(scopeName).append("\n");
        sb.append(String.format("- Tổng số Task: %d (To Do: %d, In Progress: %d, In Review: %d, Done: %d, Blocked: %d)\n",
                total, todo, inProgress, review, done, blocked));
        sb.append(String.format("- Số Task quá hạn (Overdue): %d\n", overdue));
        sb.append(String.format("- Tỷ lệ hoàn thành: %d%%\n", completionPercent));
        sb.append("- Số thành viên: ").append(workloads.size()).append("\n\n");
        sb.append("Hãy trả về kết quả dưới dạng JSON duy nhất (không bọc markdown) có cấu trúc sau:\n");
        sb.append("{\n");
        sb.append("  \"summary\": \"Đoạn văn súc tích từ 2-3 câu đánh giá khách quan về nhịp độ thực hiện và tình hình tiến độ hiện tại\",\n");
        sb.append("  \"evaluationTone\": \"ON_TRACK hoặc AT_RISK hoặc CRITICAL\",\n");
        sb.append("  \"strengths\": [\"Điểm tích cực 1\", \"Điểm tích cực 2\"],\n");
        sb.append("  \"risks\": [\"Rủi ro/Điểm nghẽn 1\", \"Rủi ro 2\"],\n");
        sb.append("  \"recommendations\": [\"Khuyến nghị hành động 1\", \"Khuyến nghị 2\"]\n");
        sb.append("}\n");
        sb.append("Quy tắc: Viết bằng tiếng Việt tự nhiên, chuẩn mực quản trị dự án, các gạch đầu dòng ngắn gọn và thiết thực.");
        return sb.toString();
    }

    private AiDashboardInsightsResponse buildFallbackInsights(ProjectDashboardOverviewResponse o) {
        ProjectTaskStatsResponse stats = o.taskStats();
        long total = stats != null ? stats.total() : 0;
        long inProgress = stats != null ? stats.inProgress() : 0;
        long review = stats != null ? stats.review() : 0;
        long done = stats != null ? stats.done() : 0;
        long blocked = stats != null ? stats.blocked() : 0;
        long overdue = o.overdueTasksCount();
        int completionPercent = o.completionPercent();

        String tone;
        List<String> strengths = new java.util.ArrayList<>();
        List<String> risks = new java.util.ArrayList<>();
        List<String> recs = new java.util.ArrayList<>();

        if (overdue > 2 || blocked > 2) {
            tone = "CRITICAL";
        } else if (overdue > 0 || blocked > 0 || completionPercent < 40) {
            tone = "AT_RISK";
        } else {
            tone = "ON_TRACK";
        }

        if (done > 0) {
            strengths.add("Đã hoàn thành " + done + " công việc, đạt tỷ lệ " + completionPercent + "% khối lượng đề ra.");
        }
        if (inProgress > 0) {
            strengths.add("Có " + inProgress + " công việc đang được các thành viên tích cực triển khai.");
        }
        if (review > 0) {
            strengths.add("Có " + review + " công việc đang trong giai đoạn Review nghiệm thu chất lượng.");
        }
        if (strengths.isEmpty()) {
            strengths.add("Dự án đã thiết lập " + total + " đầu việc cụ thể và phân bổ kế hoạch thực hiện.");
        }

        if (overdue > 0) {
            risks.add("Đang có " + overdue + " công việc bị quá hạn deadline cần xử lý ngay.");
        }
        if (blocked > 0) {
            risks.add("Có " + blocked + " công việc đang ở trạng thái Bị chặn (Blocked) do vướng mắc kỹ thuật/nghiệp vụ.");
        }
        if (risks.isEmpty()) {
            risks.add("Chưa ghi nhận điểm nghẽn hoặc công việc quá hạn nào trong phạm vi đang xem.");
        }

        if (blocked > 0) {
            recs.add("Tổ chức trao đổi ngắn giải quyết dứt điểm các vướng mắc của " + blocked + " công việc bị Blocked.");
        }
        if (overdue > 0) {
            recs.add("Ưu tiên tái phân công hoặc gia hạn khả thi cho các công việc đã quá hạn.");
        }
        recs.add("Duy trì nhịp độ cập nhật trạng thái trên Kanban Board để phản ánh chính xác tiến độ thực tế.");

        String summary = String.format(
                "Dự án hiện có tổng cộng %d công việc, với %d việc đã hoàn thành (đạt %d%%). Trạng thái tiến độ chung được đánh giá ở mức: %s.",
                total, done, completionPercent,
                "ON_TRACK".equals(tone) ? "Đang tiến triển thuận lợi" : ("AT_RISK".equals(tone) ? "Cần lưu ý một số điểm trễ hạn" : "Cần can thiệp gỡ vướng khẩn cấp")
        );

        return new AiDashboardInsightsResponse(
                summary,
                tone,
                strengths,
                risks,
                recs,
                java.time.LocalDateTime.now()
        );
    }
}

