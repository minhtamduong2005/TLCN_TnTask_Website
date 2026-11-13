package com.tntask.modules.project.dto;

import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.entity.ProjectStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Schema(description = "Thông tin chi tiết của Project (FR-PRJ-03, FR-DASH-01)")
public record ProjectDetailResponse(
        @Schema(description = "ID của Project")
        UUID id,

        @Schema(description = "ID của Workspace")
        UUID workspaceId,

        @Schema(description = "Tên Workspace")
        String workspaceName,

        @Schema(description = "Tên dự án")
        String name,

        @Schema(description = "Mô tả dự án")
        String description,

        @Schema(description = "Ngày bắt đầu")
        LocalDate startDate,

        @Schema(description = "Ngày kết thúc dự kiến")
        LocalDate endDate,

        @Schema(description = "Trạng thái dự án")
        ProjectStatus status,

        @Schema(description = "Vai trò của người dùng hiện tại trong dự án")
        ProjectRole currentUserRole,

        @Schema(description = "Danh sách thành viên dự án")
        List<ProjectMemberResponse> members,

        @Schema(description = "Thống kê tiến độ Task")
        ProjectTaskStatsResponse taskStats,

        @Schema(description = "Số lượng Sprint đang hoạt động (ACTIVE)")
        long activeSprintsCount,

        @Schema(description = "Số lượng Task quá hạn")
        long overdueTasksCount,

        @Schema(description = "Thời điểm tạo")
        Instant createdAt,

        @Schema(description = "Thời điểm cập nhật gần nhất")
        Instant updatedAt,

        @Schema(description = "#8: Dự án hoặc Workspace chứa nó đang bị Quản trị viên hệ thống tạm đình chỉ (chỉ đọc)")
        boolean suspended,

        @Schema(description = "#8: Lý do tạm đình chỉ (của dự án nếu dự án bị khóa, ngược lại của Workspace); null nếu không bị khóa")
        String suspensionReason
) {}
