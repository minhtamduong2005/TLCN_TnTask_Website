package com.tntask.modules.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO tổng quan số liệu thống kê cấp hệ thống (FR-ADMIN-04).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminSystemOverviewResponse {

    private long totalUsers;
    private long activeUsers;
    private long lockedUsers;
    private long systemAdmins;
    private long totalWorkspaces;
    private long totalProjects;
    private long activeProjects;
    private long archivedProjects;
    private long totalTasks;
}
