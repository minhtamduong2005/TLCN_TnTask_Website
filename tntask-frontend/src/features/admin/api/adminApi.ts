import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  AdminSystemOverview,
  AdminUserDetail,
  AdminUserSummary,
  AdminUsersFilterParams,
  PageResponse,
} from '../types';
import { UserStatus, SystemRole } from '@/features/auth/types';

export const adminApi = {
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
};
