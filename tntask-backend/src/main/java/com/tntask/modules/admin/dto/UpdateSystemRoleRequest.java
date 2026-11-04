package com.tntask.modules.admin.dto;

import com.tntask.modules.auth.entity.SystemRole;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request cập nhật vai trò hệ thống của tài khoản.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSystemRoleRequest {

    @NotNull(message = "Vai trò hệ thống không được để trống")
    private SystemRole systemRole;
}
