export type ActivityAction =
  | 'TASK_CREATED'
  | 'TASK_UPDATED'
  | 'TASK_STATUS_CHANGED'
  | 'TASK_ASSIGNED'
  | 'TASK_UNASSIGNED'
  | 'TASK_DELETED'
  | 'SUBTASK_CREATED'
  | 'SUBTASK_STATUS_CHANGED'
  | 'SUBTASK_DELETED'
  | 'SPRINT_CREATED'
  | 'SPRINT_UPDATED'
  | 'SPRINT_STARTED'
  | 'SPRINT_COMPLETED'
  | 'SPRINT_DELETED'
  | 'MEMBER_ADDED'
  | 'MEMBER_ROLE_CHANGED'
  | 'MEMBER_REMOVED'
  | 'AI_PROPOSAL_CONFIRMED'
  | 'AI_PROPOSAL_REJECTED'
  | 'PROJECT_CREATED'
  | 'PROJECT_UPDATED'
  | 'PROJECT_ARCHIVED'
  | 'PROJECT_UNARCHIVED'
  | 'PROJECT_DELETED'
  | 'MEETING_CREATED'
  | 'MEETING_UPDATED'
  | 'MEETING_STARTED'
  | 'MEETING_CANCELLED'
  | 'MEETING_ENDED'
  | 'MEETING_TRANSCRIPT_SUBMITTED';

export interface ActivityLogItem {
  id: string;
  projectId: string;
  action: ActivityAction;
  timestamp: string;
  resourceType: string;
  resourceId: string;
  resourceName?: string;
  description: string;
  userId?: string;
  userName?: string;
  userEmail?: string;
  userAvatar?: string;
}

export interface ActivityLogPageResponse {
  items: ActivityLogItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export interface ActivityLogFilter {
  action?: ActivityAction;
  userId?: string;
  resourceType?: string;
  fromTime?: string;
  toTime?: string;
  page?: number;
  size?: number;
}
