package com.tntask.modules.workspace.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateWorkspaceRequest(
    @NotBlank(message = "Tên không gian làm việc không được để trống")
    @Size(min = 2, max = 255, message = "Tên không gian làm việc phải từ 2 đến 255 ký tự")
    String name,

    @Size(max = 10000, message = "Mô tả tối đa 10000 ký tự")
    String description,

    @Size(max = 500, message = "URL ảnh đại diện tối đa 500 ký tự")
    @Pattern(regexp = "^\\s*(https?://\\S+)?\\s*$", message = "URL ảnh đại diện phải bắt đầu bằng http:// hoặc https://")
    String avatarUrl
) {}
