export type NotificationType =
  | 'TASK_ASSIGNED'
  | 'TASK_STATUS_CHANGED'
  | 'TASK_DEADLINE_APPROACHING'
  | 'CHAT_MENTION'
  | 'MEETING_INVITATION'
  | 'PROJECT_MEMBER_ADDED'
  | 'PROJECT_ROLE_CHANGED'
  | 'SYSTEM'
  | string;

export type NotificationResourceType =
  | 'TASK'
  | 'CHAT_MESSAGE'
  | 'MEETING'
  | 'PROJECT'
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

