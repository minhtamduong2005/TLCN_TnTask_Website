package com.tntask.modules.admin.service;

import com.tntask.modules.admin.dto.AdminSystemOverviewResponse;
import com.tntask.modules.admin.dto.AdminUserDetailResponse;
import com.tntask.modules.admin.dto.AdminUserSummaryResponse;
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
}
