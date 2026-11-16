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

export interface AdminWorkspaceSummary {
  id: string;
  name: string;
  description: string | null;
  avatarUrl: string | null;
  createdAt: string;
  ownerId: string | null;
  ownerName: string | null;
  ownerEmail: string | null;
  membersCount: number;
  projectsCount: number;
  suspended: boolean;
  suspendedAt: string | null;
  suspensionReason: string | null;
}

export interface AdminProjectSummary {
  id: string;
  name: string;
  description: string | null;
  workspaceId: string;
  workspaceName: string;
  status: 'ACTIVE' | 'ARCHIVED';
  startDate: string | null;
  endDate: string | null;
  createdAt: string;
  membersCount: number;
  tasksCount: number;
  suspended: boolean;
  suspendedAt: string | null;
  suspensionReason: string | null;
}

export interface UpdateSuspensionPayload {
  suspended: boolean;
  reason?: string;
}

export interface AdminWorkspacesFilterParams {
  keyword?: string;
  suspended?: boolean;
  page?: number;
  size?: number;
}

export interface AdminProjectsFilterParams {
  workspaceId?: string;
  keyword?: string;
  suspended?: boolean;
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

// #46: nhật ký thao tác admin
export const ADMIN_AUDIT_ACTIONS = [
  'USER_LOCKED',
  'USER_UNLOCKED',
  'USER_ROLE_CHANGED',
  'USER_DELETED',
  'WORKSPACE_SUSPENDED',
  'WORKSPACE_UNSUSPENDED',
  'PROJECT_SUSPENDED',
  'PROJECT_UNSUSPENDED',
] as const;

export type AdminAuditAction = (typeof ADMIN_AUDIT_ACTIONS)[number];

export interface AdminAuditLog {
  id: string;
  adminId: string | null;
  adminEmail: string;
  action: AdminAuditAction;
  targetType: 'USER' | 'WORKSPACE' | 'PROJECT';
  targetId: string;
  targetName: string | null;
  detail: string | null;
  createdAt: string;
}

export interface AdminAuditLogsFilterParams {
  action?: AdminAuditAction;
  page?: number;
  size?: number;
}
