package com.tntask.modules.dashboard.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.ai.client.GeminiAiClient;
import com.tntask.modules.dashboard.dto.AiDashboardInsightsResponse;
import com.tntask.modules.task.dto.MemberTaskStatsProjection;
import com.tntask.modules.dashboard.dto.MemberWorkloadResponse;
import com.tntask.modules.dashboard.dto.ProjectDashboardOverviewResponse;
import com.tntask.modules.dashboard.dto.SprintComparisonResponse;
import com.tntask.modules.task.dto.SprintTaskStatsProjection;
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
                    int percent = total > 0 ? (int) Math.round((double) done / total * 100) : 0;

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
        int percent = total > 0 ? (int) Math.round((double) done / total * 100) : 0;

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
    public AiDashboardInsightsResponse getLatestAiInsights(UUID projectId, UUID currentUserId, UUID sprintId, String language) {
        Project project = getProjectOrThrow(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        if (sprintId != null) {
            sprintRepository.findByIdAndProjectId(sprintId, projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Sprint trong Dự án này"));
        }

        return findSavedInsight(projectId, sprintId, normalizeLanguage(language))
                .map(this::toInsightsResponse)
                .orElse(null);
    }

    @Override
    public AiDashboardInsightsResponse generateAiInsights(UUID projectId, UUID currentUserId, UUID sprintId, String language) {
        String lang = normalizeLanguage(language);
        // Đọc số liệu trong giao dịch ngắn để không giữ kết nối DB trong lúc chờ Gemini phản hồi
        InsightsContext context = prepareInsightsContext(projectId, currentUserId, sprintId, lang);

        String aiResponse = null;
        try {
            aiResponse = geminiAiClient.generate(context.prompt());
        } catch (Exception e) {
            log.warn("[AI Dashboard Insights] Gọi Gemini thất bại, chuyển sang chế độ quy tắc: {}", e.getMessage());
        }

        AiDashboardInsightsResponse result = parseAiInsightsOrFallback(aiResponse, context.overview(), lang);
        return saveLatestInsight(projectId, sprintId, currentUserId, lang, result);
    }

    private record InsightsContext(ProjectDashboardOverviewResponse overview, String prompt) {}

    private InsightsContext prepareInsightsContext(UUID projectId, UUID currentUserId, UUID sprintId, String lang) {
        return transactionTemplate.execute(status -> {
            Project project = getProjectOrThrow(projectId);
            projectSecurityService.requireProjectMember(project, currentUserId);

            ProjectDashboardOverviewResponse overview = getProjectOverview(projectId, currentUserId, sprintId);
            List<MemberWorkloadResponse> workloads = getMemberWorkload(projectId, currentUserId);

            String scopeName = pick(lang, "Toàn bộ công việc trong Dự án", "All tasks in the project");
            if (sprintId != null) {
                scopeName = sprintRepository.findByIdAndProjectId(sprintId, projectId)
                        .map(s -> "Sprint: " + s.getName())
                        .orElse(pick(lang, "Sprint đã chọn", "The selected Sprint"));
            }

            String prompt = buildAiInsightsPrompt(lang, project.getName(), scopeName, overview, workloads);
            return new InsightsContext(overview, prompt);
        });
    }

    private AiDashboardInsightsResponse parseAiInsightsOrFallback(
            String aiResponse,
            ProjectDashboardOverviewResponse overview,
            String lang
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
                        summary != null && !summary.isBlank() ? summary : pick(lang, "Đã hoàn thành phân tích dữ liệu dự án.", "Project data analysis completed."),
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
        return buildFallbackInsights(overview, lang);
    }

    private AiDashboardInsightsResponse saveLatestInsight(
            UUID projectId,
            UUID sprintId,
            UUID currentUserId,
            String lang,
            AiDashboardInsightsResponse result
    ) {
        try {
            return upsertInsightInTx(projectId, sprintId, currentUserId, lang, result);
        } catch (DataIntegrityViolationException ex) {
            // Hai request cùng tạo lần đầu cho cùng phạm vi và ngôn ngữ -> thử cập nhật lại bản ghi vừa được commit
            return upsertInsightInTx(projectId, sprintId, currentUserId, lang, result);
        }
    }

    private AiDashboardInsightsResponse upsertInsightInTx(
            UUID projectId,
            UUID sprintId,
            UUID currentUserId,
            String lang,
            AiDashboardInsightsResponse result
    ) {
        return transactionTemplate.execute(status -> {
            AiDashboardInsight entity = findSavedInsight(projectId, sprintId, lang)
                    .orElseGet(() -> AiDashboardInsight.builder()
                            .projectId(projectId)
                            .sprintId(sprintId)
                            .language(lang)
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

    private Optional<AiDashboardInsight> findSavedInsight(UUID projectId, UUID sprintId, String lang) {
        return sprintId == null
                ? aiDashboardInsightRepository.findByProjectIdAndSprintIdIsNullAndLanguage(projectId, lang)
                : aiDashboardInsightRepository.findByProjectIdAndSprintIdAndLanguage(projectId, sprintId, lang);
    }

    /** Chỉ hỗ trợ "vi" và "en"; giá trị khác hoặc trống thì dùng tiếng Việt. */
    private static String normalizeLanguage(String language) {
        return language != null && language.trim().toLowerCase(java.util.Locale.ROOT).startsWith("en") ? "en" : "vi";
    }

    private static String pick(String lang, String vi, String en) {
        return "en".equals(lang) ? en : vi;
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

    private String buildAiInsightsPrompt(String lang, String projectName, String scopeName, ProjectDashboardOverviewResponse o, List<MemberWorkloadResponse> workloads) {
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
        sb.append(pick(lang,
                "Bạn là một chuyên gia Quản lý Dự án Agile và Scrum Master dày dặn kinh nghiệm. Hãy phân tích tình hình tiến độ của dự án phần mềm dựa trên các số liệu định lượng sau:\n",
                "You are an experienced Agile project management expert and Scrum Master. Analyze the progress of the software project based on the following quantitative data:\n"));
        sb.append(pick(lang, "- Tên dự án: ", "- Project name: ")).append(projectName).append("\n");
        sb.append(pick(lang, "- Phạm vi thống kê: ", "- Scope: ")).append(scopeName).append("\n");
        sb.append(String.format(pick(lang,
                "- Tổng số Task: %d (To Do: %d, In Progress: %d, In Review: %d, Done: %d, Blocked: %d)\n",
                "- Total tasks: %d (To Do: %d, In Progress: %d, In Review: %d, Done: %d, Blocked: %d)\n"),
                total, todo, inProgress, review, done, blocked));
        sb.append(String.format(pick(lang, "- Số Task quá hạn (Overdue): %d\n", "- Overdue tasks: %d\n"), overdue));
        sb.append(String.format(pick(lang, "- Tỷ lệ hoàn thành: %d%%\n", "- Completion rate: %d%%\n"), completionPercent));
        sb.append(pick(lang, "- Số thành viên: ", "- Number of members: ")).append(workloads.size()).append("\n\n");
        sb.append(pick(lang,
                "Hãy trả về kết quả dưới dạng JSON duy nhất (không bọc markdown) có cấu trúc sau:\n",
                "Return the result as a single JSON object (no markdown wrapping) with this structure:\n"));
        sb.append("{\n");
        sb.append(pick(lang,
                "  \"summary\": \"Đoạn văn súc tích từ 2-3 câu đánh giá khách quan về nhịp độ thực hiện và tình hình tiến độ hiện tại\",\n",
                "  \"summary\": \"A concise 2-3 sentence objective assessment of the delivery pace and current progress\",\n"));
        sb.append(pick(lang,
                "  \"evaluationTone\": \"ON_TRACK hoặc AT_RISK hoặc CRITICAL\",\n",
                "  \"evaluationTone\": \"ON_TRACK or AT_RISK or CRITICAL\",\n"));
        sb.append(pick(lang,
                "  \"strengths\": [\"Điểm tích cực 1\", \"Điểm tích cực 2\"],\n",
                "  \"strengths\": [\"Positive point 1\", \"Positive point 2\"],\n"));
        sb.append(pick(lang,
                "  \"risks\": [\"Rủi ro/Điểm nghẽn 1\", \"Rủi ro 2\"],\n",
                "  \"risks\": [\"Risk/Bottleneck 1\", \"Risk 2\"],\n"));
        sb.append(pick(lang,
                "  \"recommendations\": [\"Khuyến nghị hành động 1\", \"Khuyến nghị 2\"]\n",
                "  \"recommendations\": [\"Recommended action 1\", \"Recommendation 2\"]\n"));
        sb.append("}\n");
        sb.append(pick(lang,
                "Quy tắc: Viết bằng tiếng Việt tự nhiên, chuẩn mực quản trị dự án, các gạch đầu dòng ngắn gọn và thiết thực.",
                "Rules: Write ALL text values in natural English, using project management terminology, with short and practical bullet points. Keep evaluationTone as one of the exact codes above."));
        return sb.toString();
    }

    private AiDashboardInsightsResponse buildFallbackInsights(ProjectDashboardOverviewResponse o, String lang) {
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
            strengths.add(pick(lang,
                    "Đã hoàn thành " + done + " công việc, đạt tỷ lệ " + completionPercent + "% khối lượng đề ra.",
                    "Completed " + done + " tasks, reaching " + completionPercent + "% of the planned workload."));
        }
        if (inProgress > 0) {
            strengths.add(pick(lang,
                    "Có " + inProgress + " công việc đang được các thành viên tích cực triển khai.",
                    inProgress + " tasks are actively being worked on by team members."));
        }
        if (review > 0) {
            strengths.add(pick(lang,
                    "Có " + review + " công việc đang trong giai đoạn Review nghiệm thu chất lượng.",
                    review + " tasks are in the Review stage for quality acceptance."));
        }
        if (strengths.isEmpty()) {
            strengths.add(pick(lang,
                    "Dự án đã thiết lập " + total + " đầu việc cụ thể và phân bổ kế hoạch thực hiện.",
                    "The project has " + total + " defined tasks and an execution plan in place."));
        }

        if (overdue > 0) {
            risks.add(pick(lang,
                    "Đang có " + overdue + " công việc bị quá hạn deadline cần xử lý ngay.",
                    overdue + " tasks are past their deadline and need immediate attention."));
        }
        if (blocked > 0) {
            risks.add(pick(lang,
                    "Có " + blocked + " công việc đang ở trạng thái Bị chặn (Blocked) do vướng mắc kỹ thuật/nghiệp vụ.",
                    blocked + " tasks are Blocked by technical or business issues."));
        }
        if (risks.isEmpty()) {
            risks.add(pick(lang,
                    "Chưa ghi nhận điểm nghẽn hoặc công việc quá hạn nào trong phạm vi đang xem.",
                    "No bottlenecks or overdue tasks recorded in the current scope."));
        }

        if (blocked > 0) {
            recs.add(pick(lang,
                    "Tổ chức trao đổi ngắn giải quyết dứt điểm các vướng mắc của " + blocked + " công việc bị Blocked.",
                    "Hold a short sync to resolve the issues behind the " + blocked + " Blocked tasks."));
        }
        if (overdue > 0) {
            recs.add(pick(lang,
                    "Ưu tiên tái phân công hoặc gia hạn khả thi cho các công việc đã quá hạn.",
                    "Prioritize reassigning or realistically extending the overdue tasks."));
        }
        recs.add(pick(lang,
                "Duy trì nhịp độ cập nhật trạng thái trên Kanban Board để phản ánh chính xác tiến độ thực tế.",
                "Keep task statuses on the Kanban board up to date so progress is reflected accurately."));

        String toneText = "ON_TRACK".equals(tone)
                ? pick(lang, "Đang tiến triển thuận lợi", "On track")
                : "AT_RISK".equals(tone)
                ? pick(lang, "Cần lưu ý một số điểm trễ hạn", "At risk: some items are running late")
                : pick(lang, "Cần can thiệp gỡ vướng khẩn cấp", "Critical: urgent intervention needed");
        String summary = String.format(pick(lang,
                "Dự án hiện có tổng cộng %d công việc, với %d việc đã hoàn thành (đạt %d%%). Trạng thái tiến độ chung được đánh giá ở mức: %s.",
                "The project has %d tasks in total, with %d completed (%d%%). Overall progress status: %s."),
                total, done, completionPercent, toneText);

        return new AiDashboardInsightsResponse(
                summary,
                tone,
                strengths,
                risks,
                recs,
                LocalDateTime.now()
        );
    }
}
