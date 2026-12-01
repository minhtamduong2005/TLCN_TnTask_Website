package com.tntask.modules.admin.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSuspensionRequest {

    @NotNull(message = "Trạng thái đình chỉ không được để trống")
    private Boolean suspended;

    @Size(max = 255, message = "Lý do tối đa 255 ký tự")
    private String reason;
}

