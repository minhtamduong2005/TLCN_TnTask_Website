export type NotificationType =
  | 'TASK_ASSIGNED'
  | 'TASK_STATUS_CHANGED'
  | 'TASK_DEADLINE_APPROACHING'
  | 'CHAT_MENTION'
  | 'MEETING_INVITATION'
  | 'PROJECT_MEMBER_ADDED'
  | 'PROJECT_ROLE_CHANGED'
  | 'TASK_OVERDUE'
  | 'MEETING_STARTING_SOON'
  | 'MEETING_CANCELLED'
  | 'MEETING_ENDED'
  | 'AI_SUGGESTION_PENDING'
  | 'WORKSPACE_INVITATION'
  | 'WORKSPACE_ROLE_CHANGED'
  | 'WORKSPACE_SUSPENDED'
  | 'WORKSPACE_UNSUSPENDED'
  | 'PROJECT_SUSPENDED'
  | 'PROJECT_UNSUSPENDED'
  | 'SYSTEM_ROLE_CHANGED'
  | 'ACCOUNT_UNLOCKED'
  | 'SYSTEM'
  | string;

export type NotificationResourceType =
  | 'TASK'
  | 'CHAT_MESSAGE'
  | 'MEETING'
  | 'PROJECT'
  | 'WORKSPACE'
  | 'WORKSPACE_INVITATION'
  | 'USER'
  | string;

export interface NotificationItem {
  id: string;
  userId: string;
  type: NotificationType;
  title: string;
  content: string;
  isRead: boolean;
  createdAt: string;
  resourceType?: NotificationResourceType | null;
  resourceId?: string | null;
}

export interface NotificationListResponse {
  notifications: NotificationItem[];
  unreadCount: number;
}

