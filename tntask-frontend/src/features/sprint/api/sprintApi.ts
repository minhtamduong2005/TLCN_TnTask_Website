import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  CompleteSprintPayload,
  CreateSprintPayload,
  QuickCreateTaskPayload,
  SprintDetail,
  SprintProgress,
  SprintStatus,
  SprintSummary,
  SprintTask,
  UpdateSprintPayload,
} from '../types';

export const sprintApi = {
  // FR-SPR-01: Tạo Sprint mới trong Project
  async createSprint(projectId: string, payload: CreateSprintPayload): Promise<SprintDetail> {
    const res = await apiClient.post<BaseResponse<SprintDetail>>(
      `/projects/${projectId}/sprints`,
      payload
    );
    return res.data.data;
  },

  // FR-SPR-02: Lấy danh sách Sprint của Project
  async getProjectSprints(projectId: string, status?: SprintStatus): Promise<SprintSummary[]> {
    const res = await apiClient.get<BaseResponse<SprintSummary[]>>(
      `/projects/${projectId}/sprints`,
      { params: status ? { status } : undefined }
    );
    return res.data.data;
  },

  // FR-SPR-03: Xem chi tiết Sprint
  async getSprintDetail(sprintId: string): Promise<SprintDetail> {
    const res = await apiClient.get<BaseResponse<SprintDetail>>(`/sprints/${sprintId}`);
    return res.data.data;
  },

  // FR-SPR-04: Cập nhật thông tin Sprint
  async updateSprint(sprintId: string, payload: UpdateSprintPayload): Promise<SprintSummary> {
    const res = await apiClient.put<BaseResponse<SprintSummary>>(
      `/sprints/${sprintId}`,
      payload
    );
    return res.data.data;
  },

  // FR-SPR-05: Bắt đầu Sprint (PLANNED -> ACTIVE)
  async startSprint(sprintId: string): Promise<SprintSummary> {
    const res = await apiClient.patch<BaseResponse<SprintSummary>>(`/sprints/${sprintId}/start`);
    return res.data.data;
  },

  // FR-SPR-06: Kết thúc Sprint (ACTIVE -> COMPLETED)
  async completeSprint(sprintId: string, payload?: CompleteSprintPayload): Promise<SprintSummary> {
    const res = await apiClient.patch<BaseResponse<SprintSummary>>(
      `/sprints/${sprintId}/complete`,
      payload || {}
    );
    return res.data.data;
  },

  // FR-SPR-07: Xóa Sprint (Task chuyển về Backlog)
  async deleteSprint(sprintId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/sprints/${sprintId}`);
  },

  // FR-SPR-08: Theo dõi tiến độ Sprint thời gian thực
  async getSprintProgress(sprintId: string): Promise<SprintProgress> {
    const res = await apiClient.get<BaseResponse<SprintProgress>>(`/sprints/${sprintId}/progress`);
    return res.data.data;
  },

  // Lấy danh sách Task trong Backlog
  async getProjectBacklog(projectId: string): Promise<SprintTask[]> {
    const res = await apiClient.get<BaseResponse<SprintTask[]>>(`/projects/${projectId}/backlog`);
    return res.data.data;
  },

  // Gán Task vào Sprint
  async assignTaskToSprint(sprintId: string, taskId: string): Promise<void> {
    await apiClient.post<BaseResponse<void>>(`/sprints/${sprintId}/tasks/${taskId}`);
  },

  // Đưa Task ra khỏi Sprint về Backlog
  async removeTaskFromSprint(sprintId: string, taskId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/sprints/${sprintId}/tasks/${taskId}`);
  },

  // Tạo nhanh Task vào Sprint hoặc Backlog
  async quickCreateTask(
    projectId: string,
    sprintId?: string | null,
    payload?: QuickCreateTaskPayload
  ): Promise<SprintTask> {
    const res = await apiClient.post<BaseResponse<SprintTask>>(
      `/projects/${projectId}/tasks/quick`,
      payload,
      { params: sprintId ? { sprintId } : undefined }
    );
    return res.data.data;
  },
};
