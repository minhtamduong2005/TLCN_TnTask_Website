import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  AiDashboardInsights,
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

  /**
   * Lấy bản phân tích tiến độ AI gần nhất đã lưu theo phạm vi Project hoặc Sprint.
   */
  async getLatestAiInsights(projectId: string, sprintId?: string, lang: string = 'vi'): Promise<AiDashboardInsights | null> {
    const res = await apiClient.get<BaseResponse<AiDashboardInsights | null>>(
      `/projects/${projectId}/dashboard/ai-insights`,
      { params: { ...(sprintId ? { sprintId } : {}), lang } }
    );
    return res.data.data ?? null;
  },

  /**
   * FR-AI-25: Yêu cầu AI tổng hợp phân tích và đánh giá tiến độ dự án/sprint.
   */
  async getAiInsights(projectId: string, sprintId?: string, lang: string = 'vi'): Promise<AiDashboardInsights> {
    const res = await apiClient.post<BaseResponse<AiDashboardInsights>>(
      `/projects/${projectId}/dashboard/ai-insights`,
      null,
      {
        params: { ...(sprintId ? { sprintId } : {}), lang },
        timeout: 60000,
      }
    );
    return res.data.data;
  },
};

