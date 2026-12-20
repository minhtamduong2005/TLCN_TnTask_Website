package com.tntask.modules.dashboard.service;

import com.tntask.modules.dashboard.dto.AiDashboardInsightsResponse;
import com.tntask.modules.dashboard.dto.MemberWorkloadResponse;
import com.tntask.modules.dashboard.dto.ProjectDashboardOverviewResponse;
import com.tntask.modules.dashboard.dto.SprintComparisonResponse;

import java.util.List;
import java.util.UUID;

/**
 * Service xử lý Bảng điều khiển và Báo cáo (SRS Mục 3.11, FR-DASH-01 -> FR-DASH-04; FR-AI-25).
 */
public interface DashboardService {

    /**
     * FR-DASH-01, FR-DASH-04: Lấy số liệu tổng quan dự án (hỗ trợ lọc theo Sprint cụ thể).
     */
    ProjectDashboardOverviewResponse getProjectOverview(UUID projectId, UUID currentUserId, UUID sprintId);

    /**
     * FR-DASH-02: Thống kê khối lượng công việc theo thành viên (SRS 3.11.3: PM xem hết, Member chỉ xem mình).
     */
    List<MemberWorkloadResponse> getMemberWorkload(UUID projectId, UUID currentUserId);

    /**
     * FR-DASH-03: Thống kê so sánh hiệu suất qua các Sprint đã/đang chạy trong Project.
     */
    List<SprintComparisonResponse> getSprintComparison(UUID projectId, UUID currentUserId);

    /**
     * Lấy bản phân tích tiến độ AI gần nhất đã lưu cho phạm vi Project hoặc Sprint.
     * Trả về null nếu phạm vi này chưa từng được phân tích.
     */
    AiDashboardInsightsResponse getLatestAiInsights(UUID projectId, UUID currentUserId, UUID sprintId, String language);

    /**
     * FR-AI-25: AI tổng hợp nhận xét, đánh giá tiến độ và lưu lại bản phân tích gần nhất.
     */
    AiDashboardInsightsResponse generateAiInsights(UUID projectId, UUID currentUserId, UUID sprintId, String language);
}

