export type ProjectRole = 'PROJECT_MANAGER' | 'PROJECT_MEMBER';
export type ProjectStatus = 'ACTIVE' | 'ARCHIVED';
export type ProjectMemberStatus = 'ACTIVE' | 'REMOVED';

export interface ProjectTaskStats {
  total: number;
  todo: number;
  inProgress: number;
  review: number;
  done: number;
  blocked: number;
  overdue?: number;
  completionPercent: number;
}

export interface ProjectSummary {
  id: string;
  workspaceId: string;
  name: string;
  description: string | null;
  startDate: string;
  endDate: string | null;
  status: ProjectStatus;
  memberCount: number;
  taskStats: ProjectTaskStats;
  activeSprintsCount?: number;
  overdueTasksCount?: number;
  currentUserRole: ProjectRole | null;
  createdAt: string;
}

export interface ProjectMember {
  id: string;
  userId: string;
  fullName: string;
  email: string;
  avatarUrl: string | null;
  role: ProjectRole;
  status: ProjectMemberStatus;
  joinedAt: string;
}

export interface ProjectDetail {
  id: string;
  workspaceId: string;
  workspaceName: string;
  name: string;
  description: string | null;
  startDate: string;
  endDate: string | null;
  status: ProjectStatus;
  currentUserRole: ProjectRole | null;
  members: ProjectMember[];
  taskStats: ProjectTaskStats;
  activeSprintsCount?: number;
  overdueTasksCount?: number;
  createdAt: string;
  updatedAt: string;
  /** #8: dự án hoặc workspace đang bị Quản trị viên hệ thống tạm đình chỉ (chỉ đọc) */
  suspended?: boolean;
  suspensionReason?: string | null;
}

export interface CreateProjectPayload {
  name: string;
  description?: string;
  startDate: string;
  endDate?: string;
}

export interface UpdateProjectPayload {
  name: string;
  description?: string;
  startDate: string;
  endDate?: string;
  status?: ProjectStatus;
}

export interface AddProjectMemberPayload {
  userId: string;
  role?: ProjectRole;
}

export interface UpdateProjectMemberRolePayload {
  role: ProjectRole;
}
