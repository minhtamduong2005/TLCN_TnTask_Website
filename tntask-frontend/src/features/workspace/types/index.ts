export type WorkspaceRole = 'OWNER' | 'PROJECT_MANAGER' | 'PROJECT_MEMBER';
export type MemberStatus = 'ACTIVE' | 'REMOVED';
export type InvitationStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'EXPIRED';

export interface WorkspaceSummary {
  id: string;
  name: string;
  description: string | null;
  avatarUrl: string | null;
  myRole: WorkspaceRole;
  memberCount: number;
  projectCount: number;
  createdAt: string;
}

export interface WorkspaceDetail {
  id: string;
  name: string;
  description: string | null;
  avatarUrl: string | null;
  myRole: WorkspaceRole;
  memberCount: number;
  projectCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface WorkspaceMember {
  id: string;
  userId: string;
  fullName: string;
  email: string;
  avatarUrl: string | null;
  role: WorkspaceRole;
  status: MemberStatus;
  joinedAt: string;
}

export interface WorkspaceInvitation {
  id: string;
  workspaceId: string;
  workspaceName: string;
  workspaceAvatarUrl: string | null;
  email: string;
  role: WorkspaceRole;
  status: InvitationStatus;
  token: string;
  invitedByName: string;
  expiresAt: string;
  createdAt: string;
}

export interface CreateWorkspacePayload {
  name: string;
  description?: string;
  avatarUrl?: string;
}

export interface UpdateWorkspacePayload {
  name: string;
  description?: string;
  avatarUrl?: string;
}

export interface InviteMemberPayload {
  email: string;
  role: WorkspaceRole;
}

export interface ChangeRolePayload {
  role: WorkspaceRole;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  empty: boolean;
}
