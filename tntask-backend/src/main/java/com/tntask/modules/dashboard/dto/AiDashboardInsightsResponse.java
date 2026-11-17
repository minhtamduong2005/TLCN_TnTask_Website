package com.tntask.modules.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Kết quả phân tích tiến độ tự nhiên từ Trí tuệ Nhân tạo (SRS Mục 3.9.7, FR-AI-25)")
public record AiDashboardInsightsResponse(
        @Schema(description = "Tóm tắt tổng quan về tiến độ dự án/sprint bằng ngôn ngữ tự nhiên")
        String summary,

        @Schema(description = "Đánh giá trạng thái chung: ON_TRACK, AT_RISK, hoặc CRITICAL")
        String evaluationTone,

        @Schema(description = "Các điểm tích cực / việc đã làm tốt")
        List<String> strengths,

        @Schema(description = "Các rủi ro, task quá hạn hoặc điểm nghẽn (blockers)")
        List<String> risks,

        @Schema(description = "Các khuyến nghị hành động cụ thể cho PM và nhóm")
        List<String> recommendations,

        @Schema(description = "Thời điểm AI tạo bản phân tích")
        LocalDateTime generatedAt
) {}
