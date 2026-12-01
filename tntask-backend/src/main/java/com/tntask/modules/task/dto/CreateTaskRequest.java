package com.tntask.modules.task.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTaskRequest {

    @NotBlank(message = "Tiêu đề công việc không được để trống")
    @Size(max = 255, message = "Tiêu đề tối đa 255 ký tự")
    private String title;

    @Size(max = 10000, message = "Mô tả tối đa 10000 ký tự")
    private String description;

    private UUID sprintId;

    @Builder.Default
    private String priority = "MEDIUM";

    private LocalDate deadline;

    @Size(max = 100, message = "Nhãn tối đa 100 ký tự")
    private String label;

    @Size(max = 50, message = "Tối đa 50 người được giao")
    private List<UUID> assigneeIds;
}
