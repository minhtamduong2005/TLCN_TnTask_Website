package com.tntask.modules.sprint.dto;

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
public class QuickCreateTaskRequest {

    @NotBlank(message = "Tiêu đề Task không được để trống")
    @Size(max = 255, message = "Tiêu đề tối đa 255 ký tự")
    private String title;

    private String description;

    @Builder.Default
    private String priority = "MEDIUM";

    @Builder.Default
    private String status = "TODO";

    private LocalDate deadline;

    private String label;

    private List<UUID> assigneeIds;
}
