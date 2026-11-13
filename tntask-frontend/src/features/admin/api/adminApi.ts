import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  AdminAuditLog,
  AdminAuditLogsFilterParams,
  AdminProjectSummary,
  AdminProjectsFilterParams,
  AdminSystemOverview,
  AdminUserDetail,
  AdminUserSummary,
  AdminUsersFilterParams,
  AdminWorkspaceSummary,
  AdminWorkspacesFilterParams,
  PageResponse,
  UpdateSuspensionPayload,
} from '../types';
import { UserStatus, SystemRole } from '@/features/auth/types';

export const adminApi = {
  /**
   * #46: Nhật ký thao tác của Quản trị viên hệ thống
   */
  async getAuditLogs(params?: AdminAuditLogsFilterParams): Promise<PageResponse<AdminAuditLog>> {
    const res = await apiClient.get<BaseResponse<PageResponse<AdminAuditLog>>>('/admin/audit-logs', { params });
    return res.data.data;
  },

  /**
   * FR-ADMIN-04: Lấy thống kê tổng quan hệ thống
   */
  async getSystemOverview(): Promise<AdminSystemOverview> {
    const res = await apiClient.get<BaseResponse<AdminSystemOverview>>('/admin/overview');
    return res.data.data;
  },

  /**
   * FR-ADMIN-01: Lấy danh sách người dùng toàn hệ thống có lọc và phân trang
   */
  async getUsers(params?: AdminUsersFilterParams): Promise<PageResponse<AdminUserSummary>> {
    const res = await apiClient.get<BaseResponse<PageResponse<AdminUserSummary>>>('/admin/users', {
      params,
    });
    return res.data.data;
  },

  /**
   * FR-ADMIN-01: Lấy chi tiết tài khoản kèm danh mục kiểm toán Workspace và Project
   */
  async getUserDetail(userId: string): Promise<AdminUserDetail> {
    const res = await apiClient.get<BaseResponse<AdminUserDetail>>(`/admin/users/${userId}`);
    return res.data.data;
  },

  /**
   * FR-ADMIN-02: Khóa / Mở khóa tài khoản người dùng
   */
  async updateUserStatus(userId: string, status: UserStatus): Promise<AdminUserDetail> {
    const res = await apiClient.patch<BaseResponse<AdminUserDetail>>(`/admin/users/${userId}/status`, {
      status,
    });
    return res.data.data;
  },

  /**
   * Cập nhật vai trò hệ thống (SYSTEM_ADMIN / USER)
   */
  async updateSystemRole(userId: string, systemRole: SystemRole): Promise<AdminUserDetail> {
    const res = await apiClient.patch<BaseResponse<AdminUserDetail>>(`/admin/users/${userId}/role`, {
      systemRole,
    });
    return res.data.data;
  },

  /**
   * FR-ADMIN-03: Xóa tài khoản người dùng
   */
  async deleteUser(userId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/admin/users/${userId}`);
  },

  /**
   * Lấy danh sách Không gian làm việc toàn hệ thống kèm trạng thái đình chỉ
   */
  async getWorkspaces(params?: AdminWorkspacesFilterParams): Promise<PageResponse<AdminWorkspaceSummary>> {
    const res = await apiClient.get<BaseResponse<PageResponse<AdminWorkspaceSummary>>>('/admin/workspaces', {
      params,
    });
    return res.data.data;
  },

  /**
   * Đình chỉ hoặc mở khóa Không gian làm việc
   */
  async toggleWorkspaceSuspension(workspaceId: string, payload: UpdateSuspensionPayload): Promise<AdminWorkspaceSummary> {
    const res = await apiClient.patch<BaseResponse<AdminWorkspaceSummary>>(
      `/admin/workspaces/${workspaceId}/suspension`,
      payload
    );
    return res.data.data;
  },

  /**
   * Lấy danh sách Dự án toàn hệ thống kèm trạng thái đình chỉ
   */
  async getProjects(params?: AdminProjectsFilterParams): Promise<PageResponse<AdminProjectSummary>> {
    const res = await apiClient.get<BaseResponse<PageResponse<AdminProjectSummary>>>('/admin/projects', {
      params,
    });
    return res.data.data;
  },

  /**
   * Đình chỉ hoặc mở khóa Dự án
   */
  async toggleProjectSuspension(projectId: string, payload: UpdateSuspensionPayload): Promise<AdminProjectSummary> {
    const res = await apiClient.patch<BaseResponse<AdminProjectSummary>>(
      `/admin/projects/${projectId}/suspension`,
      payload
    );
    return res.data.data;
  },
};
