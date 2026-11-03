import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import { NotificationItem, NotificationListResponse } from '../types/notification.types';

export const notificationApi = {
  /**
   * Lấy danh sách thông báo của người dùng hiện tại (FR-NOTI-03).
   */
  async getNotifications(page = 0, size = 20): Promise<NotificationListResponse> {
    const res = await apiClient.get<BaseResponse<NotificationListResponse>>('/notifications', {
      params: { page, size },
    });
    return res.data.data;
  },

  /**
   * Đánh dấu một thông báo là đã đọc (FR-NOTI-04).
   */
  async markAsRead(notificationId: string): Promise<NotificationItem> {
    const res = await apiClient.patch<BaseResponse<NotificationItem>>(
      `/notifications/${notificationId}/read`
    );
    return res.data.data;
  },

  /**
   * Đánh dấu tất cả thông báo của người dùng là đã đọc (FR-NOTI-04).
   */
  async markAllAsRead(): Promise<void> {
    await apiClient.patch<BaseResponse<void>>('/notifications/read-all');
  },
};

