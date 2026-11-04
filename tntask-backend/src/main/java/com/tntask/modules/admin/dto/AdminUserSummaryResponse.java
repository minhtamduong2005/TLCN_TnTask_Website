package com.tntask.modules.admin.dto;

import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.UserStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO tóm tắt người dùng cho danh sách quản trị (FR-ADMIN-01).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserSummaryResponse {

    private UUID id;
    private String email;
    private String fullName;
    private String avatarUrl;
    private UserStatus status;
    private SystemRole systemRole;
    private Instant createdAt;
    private long workspaceCount;
    private long projectCount;
}
