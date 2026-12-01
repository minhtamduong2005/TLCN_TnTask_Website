package com.tntask.modules.admin.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.admin.dto.AdminProjectSummaryResponse;
import com.tntask.modules.admin.dto.AdminWorkspaceSummaryResponse;
import com.tntask.modules.admin.dto.UpdateSuspensionRequest;
import com.tntask.modules.admin.dto.AdminSystemOverviewResponse;
import com.tntask.modules.admin.dto.AdminUserDetailResponse;
import com.tntask.modules.admin.dto.AdminUserSummaryResponse;
import com.tntask.modules.admin.dto.UpdateSystemRoleRequest;
import com.tntask.modules.admin.dto.UpdateUserStatusRequest;
import com.tntask.modules.admin.service.AdminService;
import com.tntask.modules.auth.entity.SystemRole;
import com.tntask.modules.auth.entity.UserStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST Controller cho phân hệ Quản trị hệ thống (Administration - SRS Mục 3.12).
 * Toàn bộ các API được bảo vệ nghiêm ngặt bằng quyền SYSTEM_ADMIN (RBAC hai tầng).
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Administration", description = "Các API dành riêng cho System Administrator (SRS Mục 3.12)")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/overview")
    @Operation(summary = "Xem tổng quan hệ thống (FR-ADMIN-04)", description = "Lấy các chỉ số thống kê tổng quan cấp hệ thống")
    public ResponseEntity<BaseResponse<AdminSystemOverviewResponse>> getSystemOverview() {
        AdminSystemOverviewResponse response = adminService.getSystemOverview();
        return ResponseEntity.ok(BaseResponse.ok("Lấy số liệu tổng quan hệ thống thành công", response));
    }

    @GetMapping("/users")
    @Operation(summary = "Xem danh sách người dùng hệ thống (FR-ADMIN-01)", description = "Lọc và tìm kiếm người dùng toàn hệ thống")
    public ResponseEntity<BaseResponse<Page<AdminUserSummaryResponse>>> getUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) SystemRole role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Page<AdminUserSummaryResponse> response = adminService.getUsers(keyword, status, role, page, size);
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách người dùng thành công", response));
    }

    @GetMapping("/users/{userId}")
    @Operation(summary = "Xem chi tiết người dùng và kiểm toán phân quyền (FR-ADMIN-01)", description = "Xem chi tiết tài khoản kèm danh mục Workspace và Project tham gia " +
            "ở chế độ Read-only Audit View")
    public ResponseEntity<BaseResponse<AdminUserDetailResponse>> getUserDetail(
            @PathVariable UUID userId
    ) {
        AdminUserDetailResponse response = adminService.getUserDetail(userId);
        return ResponseEntity.ok(BaseResponse.ok("Lấy chi tiết người dùng thành công", response));
    }

    @PatchMapping("/users/{userId}/status")
    @Operation(summary = "Khóa / Mở khóa tài khoản (FR-ADMIN-02)", description = "Vô hiệu hóa hoặc khôi phục khả năng đăng nhập của người dùng")
    public ResponseEntity<BaseResponse<AdminUserDetailResponse>> updateUserStatus(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UserPrincipal currentAdmin,
            @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        AdminUserDetailResponse response = adminService.updateUserStatus(currentAdmin.getId(), userId, request.getStatus());
        String msg = (request.getStatus() == UserStatus.LOCKED)
                ? "Đã khóa tài khoản người dùng thành công"
                : "Đã mở khóa tài khoản người dùng thành công";
        return ResponseEntity.ok(BaseResponse.ok(msg, response));
    }

    @PatchMapping("/users/{userId}/role")
    @Operation(summary = "Cập nhật vai trò hệ thống của tài khoản", description = "Gán vai trò SYSTEM_ADMIN hoặc USER")
    public ResponseEntity<BaseResponse<AdminUserDetailResponse>> updateSystemRole(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UserPrincipal currentAdmin,
            @Valid @RequestBody UpdateSystemRoleRequest request
    ) {
        AdminUserDetailResponse response = adminService.updateSystemRole(currentAdmin.getId(), userId, request.getSystemRole());
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật vai trò hệ thống thành công", response));
    }

    @DeleteMapping("/users/{userId}")
    @Operation(summary = "Xóa tài khoản người dùng (FR-ADMIN-03)", description = "Xóa vĩnh viễn tài khoản người dùng khỏi hệ thống")
    public ResponseEntity<BaseResponse<Void>> deleteUser(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UserPrincipal currentAdmin
    ) {
        adminService.deleteUser(currentAdmin.getId(), userId);
        return ResponseEntity.ok(BaseResponse.ok("Đã xóa tài khoản người dùng thành công", null));
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "Xem nhật ký thao tác quản trị", description = "Lọc theo loại thao tác, mới nhất trước")
    public ResponseEntity<BaseResponse<Page<com.tntask.modules.admin.dto.AdminAuditLogResponse>>> getAuditLogs(
            @RequestParam(required = false) com.tntask.modules.admin.entity.AdminAuditAction action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(BaseResponse.ok("Lấy nhật ký quản trị thành công", adminService.getAuditLogs(action, page, size)));
    }

    @GetMapping("/workspaces")
    @Operation(summary = "Xem danh sách Không gian làm việc toàn hệ thống", description = "Lấy danh sách toàn bộ Không gian làm việc có hỗ trợ tìm kiếm và phân trang")
    public ResponseEntity<BaseResponse<Page<AdminWorkspaceSummaryResponse>>> getWorkspaces(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean suspended,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Page<AdminWorkspaceSummaryResponse> response = adminService.getWorkspaces(keyword, suspended, page, size);
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách Không gian làm việc thành công", response));
    }

    @PatchMapping("/workspaces/{workspaceId}/suspension")
    @Operation(summary = "Đình chỉ / Mở khóa Không gian làm việc", description = "Tạm ngừng hoặc khôi phục hoạt động của một Không gian làm việc trên website")
    public ResponseEntity<BaseResponse<AdminWorkspaceSummaryResponse>> updateWorkspaceSuspension(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UserPrincipal currentAdmin,
            @Valid @RequestBody UpdateSuspensionRequest request
    ) {
        AdminWorkspaceSummaryResponse response = adminService.toggleWorkspaceSuspension(
                currentAdmin.getId(), workspaceId, Boolean.TRUE.equals(request.getSuspended()), request.getReason()
        );
        String msg = Boolean.TRUE.equals(request.getSuspended())
                ? "Đã đình chỉ Không gian làm việc thành công"
                : "Đã mở khóa Không gian làm việc thành công";
        return ResponseEntity.ok(BaseResponse.ok(msg, response));
    }

    @GetMapping("/projects")
    @Operation(summary = "Xem danh sách Dự án toàn hệ thống", description = "Lấy danh sách toàn bộ Dự án có hỗ trợ lọc theo Workspace và tìm kiếm")
    public ResponseEntity<BaseResponse<Page<AdminProjectSummaryResponse>>> getProjects(
            @RequestParam(required = false) UUID workspaceId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean suspended,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Page<AdminProjectSummaryResponse> response = adminService.getProjects(workspaceId, keyword, suspended, page, size);
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách Dự án thành công", response));
    }

    @PatchMapping("/projects/{projectId}/suspension")
    @Operation(summary = "Đình chỉ / Mở khóa Dự án", description = "Tạm ngừng hoặc khôi phục hoạt động của một Dự án trên website")
    public ResponseEntity<BaseResponse<AdminProjectSummaryResponse>> updateProjectSuspension(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentAdmin,
            @Valid @RequestBody UpdateSuspensionRequest request
    ) {
        AdminProjectSummaryResponse response = adminService.toggleProjectSuspension(
                currentAdmin.getId(), projectId, Boolean.TRUE.equals(request.getSuspended()), request.getReason()
        );
        String msg = Boolean.TRUE.equals(request.getSuspended())
                ? "Đã đình chỉ Dự án thành công"
                : "Đã mở khóa Dự án thành công";
        return ResponseEntity.ok(BaseResponse.ok(msg, response));
    }
}
