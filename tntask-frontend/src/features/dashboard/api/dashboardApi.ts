import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  MemberWorkload,
  ProjectDashboardOverview,
  SprintComparison,
} from '../types';

export const dashboardApi = {
  /**
   * FR-DASH-01, FR-DASH-04: Lấy thống kê tổng quan Project (hỗ trợ lọc theo sprintId).
   */
  async getOverview(projectId: string, sprintId?: string): Promise<ProjectDashboardOverview> {
    const res = await apiClient.get<BaseResponse<ProjectDashboardOverview>>(
      `/projects/${projectId}/dashboard/overview`,
      { params: sprintId ? { sprintId } : undefined }
    );
    return res.data.data;
  },

  /**
   * FR-DASH-02: Lấy thống kê khối lượng công việc theo thành viên (PM xem hết, Member chỉ xem mình).
   */
  async getMemberWorkload(projectId: string): Promise<MemberWorkload[]> {
    const res = await apiClient.get<BaseResponse<MemberWorkload[]>>(
      `/projects/${projectId}/dashboard/member-workload`
    );
    return res.data.data;
  },

  /**
   * FR-DASH-03: Lấy danh sách so sánh tiến độ & hiệu suất các Sprint.
   */
  async getSprintComparison(projectId: string): Promise<SprintComparison[]> {
    const res = await apiClient.get<BaseResponse<SprintComparison[]>>(
      `/projects/${projectId}/dashboard/sprint-comparison`
    );
    return res.data.data;
  },
};

