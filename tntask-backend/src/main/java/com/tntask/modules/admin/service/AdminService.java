package com.tntask.modules.admin.service;

import com.tntask.modules.admin.dto.AdminProjectSummaryResponse;
import com.tntask.modules.admin.dto.AdminSystemOverviewResponse;
import com.tntask.modules.admin.dto.AdminUserDetailResponse;
import com.tntask.modules.admin.dto.AdminUserSummaryResponse;
import com.tntask.modules.admin.dto.AdminWorkspaceSummaryResponse;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.UserStatus;
import org.springframework.data.domain.Page;

import java.util.UUID;

/**
 * Service quản trị hệ thống dành riêng cho System Administrator (SRS Mục 3.12).
 */
public interface AdminService {

    /**
     * FR-ADMIN-04: Thống kê số liệu tổng quan cấp hệ thống.
     */
    AdminSystemOverviewResponse getSystemOverview();

    /**
     * FR-ADMIN-01: Lấy danh sách người dùng toàn hệ thống có hỗ trợ tìm kiếm, lọc và phân trang.
     */
    Page<AdminUserSummaryResponse> getUsers(String keyword, UserStatus status, SystemRole role, int page, int size);

    /**
     * FR-ADMIN-01: Lấy thông tin chi tiết một tài khoản kèm Read-only Audit View về Workspace và Project.
     */
    AdminUserDetailResponse getUserDetail(UUID targetUserId);

    /**
     * FR-ADMIN-02: Khóa / Mở khóa tài khoản người dùng.
     */
    AdminUserDetailResponse updateUserStatus(UUID currentAdminId, UUID targetUserId, UserStatus newStatus);

    /**
     * Cập nhật vai trò cấp hệ thống (SYSTEM_ADMIN / USER).
     */
    AdminUserDetailResponse updateSystemRole(UUID currentAdminId, UUID targetUserId, SystemRole newRole);

    /**
     * FR-ADMIN-03: Xóa tài khoản người dùng khỏi hệ thống kèm kiểm tra an toàn dữ liệu.
     */
    void deleteUser(UUID currentAdminId, UUID targetUserId);

    /**
     * Lấy danh sách toàn bộ Không gian làm việc trên toàn hệ thống kèm phân trang và bộ lọc.
     */
    Page<AdminWorkspaceSummaryResponse> getWorkspaces(String keyword, Boolean suspended, int page, int size);

    /**
     * Đình chỉ hoặc mở khóa Không gian làm việc (Suspend / Unsuspend).
     */
    AdminWorkspaceSummaryResponse toggleWorkspaceSuspension(UUID currentAdminId, UUID workspaceId, boolean suspend, String reason);

    /**
     * Lấy danh sách toàn bộ Dự án trên toàn hệ thống kèm phân trang và bộ lọc.
     */
    Page<AdminProjectSummaryResponse> getProjects(UUID workspaceId, String keyword, Boolean suspended, int page, int size);

    /**
     * Đình chỉ hoặc mở khóa Dự án (Suspend / Unsuspend).
     */
    AdminProjectSummaryResponse toggleProjectSuspension(UUID currentAdminId, UUID projectId, boolean suspend, String reason);

    /**
     * #46: nhật ký thao tác admin, mới nhất trước; action null = mọi loại; size 1..100.
     */
    org.springframework.data.domain.Page<com.tntask.modules.admin.dto.AdminAuditLogResponse> getAuditLogs(
            com.tntask.modules.admin.entity.AdminAuditAction action, int page, int size);
}
