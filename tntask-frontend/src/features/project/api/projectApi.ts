import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  AddProjectMemberPayload,
  CreateProjectPayload,
  ProjectDetail,
  ProjectMember,
  ProjectStatus,
  ProjectSummary,
  UpdateProjectMemberRolePayload,
  UpdateProjectPayload,
} from '../types';

export const projectApi = {
  // FR-PRJ-01: Tạo Project mới trong Workspace
  async createProject(workspaceId: string, payload: CreateProjectPayload): Promise<ProjectDetail> {
    const res = await apiClient.post<BaseResponse<ProjectDetail>>(
      `/workspaces/${workspaceId}/projects`,
      payload
    );
    return res.data.data;
  },

  // FR-PRJ-02: Lấy danh sách Project trong Workspace
  async getWorkspaceProjects(workspaceId: string, status?: ProjectStatus): Promise<ProjectSummary[]> {
    const res = await apiClient.get<BaseResponse<ProjectSummary[]>>(
      `/workspaces/${workspaceId}/projects`,
      { params: status ? { status } : undefined }
    );
    return res.data.data;
  },

  // FR-PRJ-03, FR-PRJ-10: Xem chi tiết Project & tiến độ
  async getProjectDetail(id: string): Promise<ProjectDetail> {
    const res = await apiClient.get<BaseResponse<ProjectDetail>>(`/projects/${id}`);
    return res.data.data;
  },

  // FR-PRJ-04: Cập nhật thông tin Project
  async updateProject(id: string, payload: UpdateProjectPayload): Promise<ProjectDetail> {
    const res = await apiClient.put<BaseResponse<ProjectDetail>>(`/projects/${id}`, payload);
    return res.data.data;
  },

  // FR-PRJ-05: Lưu trữ Project
  async archiveProject(id: string): Promise<ProjectDetail> {
    const res = await apiClient.patch<BaseResponse<ProjectDetail>>(`/projects/${id}/archive`);
    return res.data.data;
  },

  // Khôi phục Project đã lưu trữ
  async unarchiveProject(id: string): Promise<ProjectDetail> {
    const res = await apiClient.patch<BaseResponse<ProjectDetail>>(`/projects/${id}/unarchive`);
    return res.data.data;
  },

  // FR-PRJ-06: Xóa mềm Project
  async deleteProject(id: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/projects/${id}`);
  },

  // Xem danh sách thành viên Project
  async getProjectMembers(id: string): Promise<ProjectMember[]> {
    const res = await apiClient.get<BaseResponse<ProjectMember[]>>(`/projects/${id}/members`);
    return res.data.data;
  },

  // FR-PRJ-07, BR-PRJ-02: Thêm thành viên vào Project từ Workspace
  async addProjectMember(id: string, payload: AddProjectMemberPayload): Promise<ProjectMember> {
    const res = await apiClient.post<BaseResponse<ProjectMember>>(
      `/projects/${id}/members`,
      payload
    );
    return res.data.data;
  },

  // FR-PRJ-08, BR-PRJ-01: Thay đổi vai trò thành viên trong Project
  async updateProjectMemberRole(
    id: string,
    memberId: string,
    payload: UpdateProjectMemberRolePayload
  ): Promise<ProjectMember> {
    const res = await apiClient.patch<BaseResponse<ProjectMember>>(
      `/projects/${id}/members/${memberId}/role`,
      payload
    );
    return res.data.data;
  },

  // FR-PRJ-09, BR-PRJ-03: Loại bỏ thành viên khỏi Project
  async removeProjectMember(id: string, memberId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/projects/${id}/members/${memberId}`);
  },
};
