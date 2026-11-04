import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  ActivityLogFilter,
  ActivityLogItem,
  ActivityLogPageResponse,
} from '../types';

export const activityLogApi = {
  /**
   * FR-LOG-02: Lấy danh sách nhật ký hoạt động của dự án theo phân trang và bộ lọc.
   */
  async getProjectLogs(
    projectId: string,
    filter?: ActivityLogFilter
  ): Promise<ActivityLogPageResponse> {
    const res = await apiClient.get<BaseResponse<ActivityLogPageResponse>>(
      `/projects/${projectId}/activity-logs`,
      { params: filter }
    );
    return res.data.data;
  },

  /**
   * FR-LOG-03: Lấy toàn bộ lịch sử hoạt động của một Task cụ thể.
   */
  async getTaskLogs(
    projectId: string,
    taskId: string
  ): Promise<ActivityLogItem[]> {
    const res = await apiClient.get<BaseResponse<ActivityLogItem[]>>(
      `/projects/${projectId}/tasks/${taskId}/activity-logs`
    );
    return res.data.data;
  },
};
<<<<<<< Updated upstream
=======

>>>>>>> Stashed changes
