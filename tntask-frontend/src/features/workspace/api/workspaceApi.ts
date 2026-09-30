import { apiClient } from '@/shared/lib/api-client';
import { BaseResponse } from '@/features/auth/types';
import {
  ChangeRolePayload,
  CreateWorkspacePayload,
  InviteMemberPayload,
  PageResponse,
  UpdateWorkspacePayload,
  WorkspaceDetail,
  WorkspaceInvitation,
  WorkspaceMember,
  WorkspaceRole,
  WorkspaceSummary,
} from '../types';

export const workspaceApi = {
  // FR-WS-01: Tạo Workspace
  async createWorkspace(payload: CreateWorkspacePayload): Promise<WorkspaceDetail> {
    const res = await apiClient.post<BaseResponse<WorkspaceDetail>>('/workspaces', payload);
    return res.data.data;
  },

  // FR-WS-02: Lấy danh sách Workspace của tôi
  async getUserWorkspaces(): Promise<WorkspaceSummary[]> {
    const res = await apiClient.get<BaseResponse<WorkspaceSummary[]>>('/workspaces');
    return res.data.data;
  },

  // FR-WS-03: Xem chi tiết Workspace
  async getWorkspaceDetail(id: string): Promise<WorkspaceDetail> {
    const res = await apiClient.get<BaseResponse<WorkspaceDetail>>(`/workspaces/${id}`);
    return res.data.data;
  },

  // FR-WS-04: Cập nhật thông tin Workspace
  async updateWorkspace(id: string, payload: UpdateWorkspacePayload): Promise<WorkspaceDetail> {
    const res = await apiClient.put<BaseResponse<WorkspaceDetail>>(`/workspaces/${id}`, payload);
    return res.data.data;
  },

  // FR-WS-05: Xóa Workspace (Soft-delete)
  async deleteWorkspace(id: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/workspaces/${id}`);
  },

  // FR-WS-06: Mời thành viên vào Workspace
  async inviteMember(workspaceId: string, payload: InviteMemberPayload): Promise<WorkspaceInvitation> {
    const res = await apiClient.post<BaseResponse<WorkspaceInvitation>>(
      `/workspaces/${workspaceId}/invitations`,
      payload
    );
    return res.data.data;
  },

  // Xem danh sách lời mời trong Workspace (Owner/PM)
  async getWorkspaceInvitations(workspaceId: string): Promise<WorkspaceInvitation[]> {
    const res = await apiClient.get<BaseResponse<WorkspaceInvitation[]>>(
      `/workspaces/${workspaceId}/invitations`
    );
    return res.data.data;
  },

  // FR-WS-07: Xem danh sách lời mời gửi đến tôi
  async getMyPendingInvitations(): Promise<WorkspaceInvitation[]> {
    const res = await apiClient.get<BaseResponse<WorkspaceInvitation[]>>('/workspaces/invitations/me');
    return res.data.data;
  },

  // FR-WS-07: Chấp nhận lời mời
  async acceptInvitation(token: string): Promise<WorkspaceDetail> {
    const res = await apiClient.post<BaseResponse<WorkspaceDetail>>(
      `/workspaces/invitations/${token}/accept`
    );
    return res.data.data;
  },

  // FR-WS-07: Từ chối lời mời
  async rejectInvitation(token: string): Promise<void> {
    await apiClient.post<BaseResponse<void>>(`/workspaces/invitations/${token}/reject`);
  },

  // FR-WS-08: Quản lý danh sách thành viên
  async getMembers(
    workspaceId: string,
    params?: {
      page?: number;
      size?: number;
      keyword?: string;
      role?: WorkspaceRole;
    }
  ): Promise<PageResponse<WorkspaceMember>> {
    const res = await apiClient.get<BaseResponse<PageResponse<WorkspaceMember>>>(
      `/workspaces/${workspaceId}/members`,
      { params }
    );
    return res.data.data;
  },

  // FR-WS-09: Thay đổi vai trò thành viên
  async changeMemberRole(
    workspaceId: string,
    memberId: string,
    payload: ChangeRolePayload
  ): Promise<WorkspaceMember> {
    const res = await apiClient.patch<BaseResponse<WorkspaceMember>>(
      `/workspaces/${workspaceId}/members/${memberId}/role`,
      payload
    );
    return res.data.data;
  },

  // FR-WS-10: Loại bỏ thành viên khỏi Workspace
  async removeMember(workspaceId: string, memberId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/workspaces/${workspaceId}/members/${memberId}`);
  },

  // FR-WS-11: Rời khỏi Workspace
  async leaveWorkspace(workspaceId: string): Promise<void> {
    await apiClient.post<BaseResponse<void>>(`/workspaces/${workspaceId}/leave`);
  },
};
