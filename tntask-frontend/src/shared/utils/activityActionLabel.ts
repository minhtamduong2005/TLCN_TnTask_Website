import { TFunction } from 'i18next';
import type { ActivityAction } from '@/features/activitylog/types';

// Mỗi action một key dịch; dùng chung cho badge nhật ký và bộ lọc action.
const ACTION_KEYS: Record<ActivityAction, string> = {
  TASK_CREATED: 'taskCreated',
  TASK_UPDATED: 'taskUpdated',
  TASK_STATUS_CHANGED: 'taskStatusChanged',
  TASK_ASSIGNED: 'taskAssigned',
  TASK_UNASSIGNED: 'taskUnassigned',
  TASK_DELETED: 'taskDeleted',
  SUBTASK_CREATED: 'subtaskCreated',
  SUBTASK_STATUS_CHANGED: 'subtaskStatusChanged',
  SUBTASK_DELETED: 'subtaskDeleted',
  SPRINT_CREATED: 'sprintCreated',
  SPRINT_UPDATED: 'sprintUpdated',
  SPRINT_STARTED: 'sprintStarted',
  SPRINT_COMPLETED: 'sprintCompleted',
  SPRINT_DELETED: 'sprintDeleted',
  MEMBER_ADDED: 'memberAdded',
  MEMBER_ROLE_CHANGED: 'memberRoleChanged',
  MEMBER_REMOVED: 'memberRemoved',
  AI_PROPOSAL_CONFIRMED: 'aiConfirmed',
  AI_PROPOSAL_REJECTED: 'aiRejected',
  PROJECT_CREATED: 'projectCreated',
  PROJECT_UPDATED: 'projectUpdated',
  PROJECT_ARCHIVED: 'projectArchived',
  PROJECT_UNARCHIVED: 'projectUnarchived',
  PROJECT_DELETED: 'projectDeleted',
  MEETING_CREATED: 'meetingCreated',
  MEETING_UPDATED: 'meetingUpdated',
  MEETING_STARTED: 'meetingStarted',
  MEETING_CANCELLED: 'meetingCancelled',
  MEETING_ENDED: 'meetingEnded',
  MEETING_TRANSCRIPT_SUBMITTED: 'transcriptSubmitted',
};

/**
 * Nhãn hiển thị của một action nhật ký hoạt động; action lạ → "Hoạt động".
 */
export const getActivityActionLabel = (action: string, t: TFunction): string => {
  const key = ACTION_KEYS[action as ActivityAction];
  return key
    ? t(`activitylog:actions.${key}`, { defaultValue: action })
    : t('activitylog:actions.fallback', 'Hoạt động');
};
