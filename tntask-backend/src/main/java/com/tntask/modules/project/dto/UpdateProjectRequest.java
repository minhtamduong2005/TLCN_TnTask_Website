package com.tntask.modules.project.dto;

import com.tntask.modules.project.entity.ProjectStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Yêu cầu cập nhật thông tin Project (FR-PRJ-04)")
public record UpdateProjectRequest(

        @NotBlank(message = "Tên dự án không được để trống")
        @Size(min = 2, max = 100, message = "Tên dự án phải từ 2 đến 100 ký tự")
        @Schema(description = "Tên dự án", example = "Core Platform V2 (Updated)")
        String name,

        @Size(max = 2000, message = "Mô tả không được vượt quá 2000 ký tự")
        @Schema(description = "Mô tả dự án", example = "Dự án phát triển nền tảng lõi cho TnTask")
        String description,

        @NotNull(message = "Ngày bắt đầu không được để trống")
        @Schema(description = "Ngày bắt đầu dự án", example = "2026-03-01")
        LocalDate startDate,

        @Schema(description = "Ngày kết thúc dự kiến", example = "2026-08-30")
        LocalDate endDate,

        @Schema(description = "Trạng thái dự án", example = "ACTIVE")
        ProjectStatus status
) {}
