import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  AssignTaskPayload,
  CreateSubtaskPayload,
  CreateTaskPayload,
  Subtask,
  TaskDetail,
  TaskFilterParams,
  TaskItem,
  UpdateSubtaskPayload,
  UpdateTaskPayload,
  UpdateTaskStatusPayload,
} from '../types';

export const taskApi = {
  // FR-TASK-01: Tạo Task mới trong Project
  async createTask(projectId: string, payload: CreateTaskPayload): Promise<TaskDetail> {
    const res = await apiClient.post<BaseResponse<TaskDetail>>(
      `/projects/${projectId}/tasks`,
      payload
    );
    return res.data.data;
  },

  // FR-TASK-02: Lấy danh sách Task của Project với bộ lọc
  async getProjectTasks(projectId: string, params?: TaskFilterParams): Promise<TaskItem[]> {
    const cleanParams: Record<string, unknown> = {};
    if (params) {
      if (params.sprintId) cleanParams.sprintId = params.sprintId;
      if (params.isBacklog !== undefined) cleanParams.isBacklog = params.isBacklog;
      if (params.status) cleanParams.status = params.status;
      if (params.priority) cleanParams.priority = params.priority;
      if (params.assigneeId) cleanParams.assigneeId = params.assigneeId;
      if (params.search?.trim()) cleanParams.search = params.search.trim();
    }

    const res = await apiClient.get<BaseResponse<TaskItem[]>>(
      `/projects/${projectId}/tasks`,
      { params: cleanParams }
    );
    return res.data.data;
  },

  // FR-TASK-03: Xem chi tiết Task
  async getTaskDetail(taskId: string): Promise<TaskDetail> {
    const res = await apiClient.get<BaseResponse<TaskDetail>>(`/tasks/${taskId}`);
    return res.data.data;
  },

  // FR-TASK-04: Cập nhật thông tin Task
  async updateTask(taskId: string, payload: UpdateTaskPayload): Promise<TaskDetail> {
    const res = await apiClient.put<BaseResponse<TaskDetail>>(`/tasks/${taskId}`, payload);
    return res.data.data;
  },

  // FR-TASK-08: Cập nhật trạng thái Task (hỗ trợ Kanban kéo-thả hoặc nút bấm)
  async updateTaskStatus(taskId: string, payload: UpdateTaskStatusPayload): Promise<TaskDetail> {
    const res = await apiClient.patch<BaseResponse<TaskDetail>>(
      `/tasks/${taskId}/status`,
      payload
    );
    return res.data.data;
  },

  // FR-TASK-05, BR-TASK-02: Gán / Thay đổi người thực hiện
  async updateTaskAssignees(taskId: string, payload: AssignTaskPayload): Promise<TaskDetail> {
    const res = await apiClient.put<BaseResponse<TaskDetail>>(
      `/tasks/${taskId}/assignees`,
      payload
    );
    return res.data.data;
  },

  // FR-TASK-10: Xóa Task (xóa mềm)
  async deleteTask(taskId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/tasks/${taskId}`);
  },

  // FR-TASK-09: Thiết lập quan hệ phụ thuộc giữa 2 Task
  async addDependency(taskId: string, dependsOnTaskId: string): Promise<void> {
    await apiClient.post<BaseResponse<void>>(
      `/tasks/${taskId}/dependencies/${dependsOnTaskId}`
    );
  },

  // Xóa quan hệ phụ thuộc
  async removeDependency(taskId: string, dependsOnTaskId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(
      `/tasks/${taskId}/dependencies/${dependsOnTaskId}`
    );
  },

  // FR-SUBTASK-01: Tạo việc con (Subtask)
  async createSubtask(taskId: string, payload: CreateSubtaskPayload): Promise<Subtask> {
    const res = await apiClient.post<BaseResponse<Subtask>>(
      `/tasks/${taskId}/subtasks`,
      payload
    );
    return res.data.data;
  },

  // FR-SUBTASK-02: Lấy danh sách việc con theo Task
  async getSubtasks(taskId: string): Promise<Subtask[]> {
    const res = await apiClient.get<BaseResponse<Subtask>>(`/tasks/${taskId}/subtasks`);
    return (res.data.data as unknown) as Subtask[];
  },

  // FR-SUBTASK-03, FR-SUBTASK-05: Cập nhật Subtask
  async updateSubtask(subtaskId: string, payload: UpdateSubtaskPayload): Promise<Subtask> {
    const res = await apiClient.put<BaseResponse<Subtask>>(
      `/subtasks/${subtaskId}`,
      payload
    );
    return res.data.data;
  },

  // FR-SUBTASK-04: Xóa Subtask
  async deleteSubtask(subtaskId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/subtasks/${subtaskId}`);
  },
};
