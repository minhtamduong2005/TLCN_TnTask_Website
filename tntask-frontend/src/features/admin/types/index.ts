import { UserStatus, SystemRole } from '@/features/auth/types';

export interface AdminSystemOverview {
  totalUsers: number;
  activeUsers: number;
  lockedUsers: number;
  systemAdmins: number;
  totalWorkspaces: number;
  totalProjects: number;
  activeProjects: number;
  archivedProjects: number;
  totalTasks: number;
}

export interface AdminUserSummary {
  id: string;
  email: string;
  fullName: string;
  avatarUrl: string | null;
  status: UserStatus;
  systemRole: SystemRole;
  createdAt: string;
  workspaceCount: number;
  projectCount: number;
}

export interface AdminWorkspaceAudit {
  workspaceId: string;
  workspaceName: string;
  workspaceAvatarUrl: string | null;
  role: 'OWNER' | 'PROJECT_MANAGER' | 'PROJECT_MEMBER';
  status: 'ACTIVE' | 'REMOVED';
  joinedAt: string;
}

export interface AdminProjectAudit {
  projectId: string;
  projectName: string;
  workspaceId: string;
  workspaceName: string;
  role: 'PROJECT_MANAGER' | 'PROJECT_MEMBER';
  status: 'ACTIVE' | 'REMOVED';
  joinedAt: string;
}

export interface AdminUserDetail {
  id: string;
  email: string;
  fullName: string;
  avatarUrl: string | null;
  status: UserStatus;
  systemRole: SystemRole;
  createdAt: string;
  updatedAt: string;
  workspaces: AdminWorkspaceAudit[];
  projects: AdminProjectAudit[];
}

export interface AdminUsersFilterParams {
  keyword?: string;
  status?: UserStatus;
  role?: SystemRole;
  page?: number;
  size?: number;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  first: boolean;
  last: boolean;
  empty: boolean;
}
