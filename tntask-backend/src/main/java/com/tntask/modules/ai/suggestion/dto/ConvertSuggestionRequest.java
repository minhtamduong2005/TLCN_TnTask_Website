package com.tntask.modules.ai.suggestion.dto;

import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Yêu cầu chỉnh sửa đề xuất AI trước khi chuyển thành Task (SRS Mục 3.9.5, FR-AI-18)")
public record ConvertSuggestionRequest(
        @Schema(description = "Tiêu đề công việc đã chỉnh sửa (tùy chọn, nếu trống sẽ dùng tiêu đề gốc của gợi ý)")
        @Size(max = 255, message = "Tiêu đề tối đa 255 ký tự")
        String title,

        @Schema(description = "Mô tả công việc đã chỉnh sửa (tùy chọn)")
        @Size(max = 10000, message = "Mô tả tối đa 10000 ký tự")
        String description,

        @Schema(description = "Độ ưu tiên đã chỉnh sửa (LOW, MEDIUM, HIGH, URGENT)")
        @Size(max = 20, message = "Độ ưu tiên tối đa 20 ký tự")
        String priority,

        @Schema(description = "Hạn chót đã chỉnh sửa")
        LocalDate deadline,

        @Schema(description = "ID của thành viên được chỉ định làm việc (tùy chọn)")
        UUID assigneeId
) {}
