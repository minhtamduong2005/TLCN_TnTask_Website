package com.tntask.modules.dashboard.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.dashboard.dto.AiDashboardInsightsResponse;
import com.tntask.modules.dashboard.dto.MemberWorkloadResponse;
import com.tntask.modules.dashboard.dto.ProjectDashboardOverviewResponse;
import com.tntask.modules.dashboard.dto.SprintComparisonResponse;
import com.tntask.modules.dashboard.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/projects/{projectId}/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard & Reporting", description = "API Bảng điều khiển và Báo cáo tổng hợp dự án (SRS Mục 3.11, FR-DASH-01 -> FR-DASH-04)")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/overview")
    @Operation(
            summary = "Xem Dashboard tổng quan Project (FR-DASH-01, FR-DASH-04)",
            description = "Trả về số liệu tổng quan gồm các trạng thái Task, số Task quá hạn, số Sprint active, hỗ trợ lọc theo sprintId"
    )
    public ResponseEntity<BaseResponse<ProjectDashboardOverviewResponse>> getProjectOverview(
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID sprintId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        ProjectDashboardOverviewResponse response = dashboardService.getProjectOverview(
                projectId, currentUser.getId(), sprintId
        );
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/member-workload")
    @Operation(
            summary = "Thống kê Task theo thành viên (FR-DASH-02)",
            description = "Trả về khối lượng công việc của thành viên trong dự án. PM xem tất cả, Member chỉ xem bản thân (SRS 3.11.3)"
    )
    public ResponseEntity<BaseResponse<List<MemberWorkloadResponse>>> getMemberWorkload(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<MemberWorkloadResponse> response = dashboardService.getMemberWorkload(
                projectId, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/sprint-comparison")
    @Operation(
            summary = "Thống kê tiến độ theo Sprint (FR-DASH-03)",
            description = "So sánh hiệu suất và tiến độ hoàn thành Task giữa các Sprint đã và đang chạy trong dự án"
    )
    public ResponseEntity<BaseResponse<List<SprintComparisonResponse>>> getSprintComparison(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<SprintComparisonResponse> response = dashboardService.getSprintComparison(
                projectId, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/ai-insights")
    @Operation(
            summary = "Lấy bản phân tích tiến độ AI gần nhất đã lưu",
            description = "Trả về bản phân tích AI gần nhất theo phạm vi Project hoặc Sprint và ngôn ngữ lang = vi | en (null nếu chưa từng phân tích)"
    )
    public ResponseEntity<BaseResponse<AiDashboardInsightsResponse>> getLatestAiInsights(
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID sprintId,
            @RequestParam(required = false, defaultValue = "vi") String lang,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        AiDashboardInsightsResponse response = dashboardService.getLatestAiInsights(
                projectId, currentUser.getId(), sprintId, lang
        );
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @PostMapping("/ai-insights")
    @Operation(
            summary = "AI tổng hợp nhận xét báo cáo tiến độ (FR-AI-25)",
            description = "AI phân tích số liệu định lượng của dự án/sprint bằng ngôn ngữ lang = vi | en, lưu bản gần nhất của ngôn ngữ đó và trả về kết quả"
    )
    public ResponseEntity<BaseResponse<AiDashboardInsightsResponse>> generateAiInsights(
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID sprintId,
            @RequestParam(required = false, defaultValue = "vi") String lang,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        AiDashboardInsightsResponse response = dashboardService.generateAiInsights(
                projectId, currentUser.getId(), sprintId, lang
        );
        return ResponseEntity.ok(BaseResponse.ok("Phân tích tiến độ bằng AI thành công", response));
    }
}
