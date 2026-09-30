package com.tntask.modules.workspace.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateWorkspaceRequest(
    @NotBlank(message = "Tên không gian làm việc không được để trống")
    @Size(min = 2, max = 255, message = "Tên không gian làm việc phải từ 2 đến 255 ký tự")
    String name,

    String description,

    String avatarUrl
) {}
