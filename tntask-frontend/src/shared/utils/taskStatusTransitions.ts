import type { TaskStatus } from '@/features/task/types';

/**
 * Máy trạng thái task theo SRS 3.5.4 — phải khớp ALLOWED_STATUS_TRANSITIONS ở TaskService (backend).
 */
export const ALLOWED_STATUS_TRANSITIONS: Record<TaskStatus, TaskStatus[]> = {
  TODO: ['IN_PROGRESS', 'BLOCKED'],
  IN_PROGRESS: ['TODO', 'REVIEW', 'BLOCKED'],
  REVIEW: ['IN_PROGRESS', 'DONE'],
  DONE: ['IN_PROGRESS'],
  BLOCKED: ['IN_PROGRESS'],
};

export function canTransition(from: TaskStatus, to: TaskStatus): boolean {
  if (from === to) return true;
  return ALLOWED_STATUS_TRANSITIONS[from]?.includes(to) ?? false;
}

/**
 * Trạng thái kế tiếp cho nút "đổi nhanh" (widget Focus) — luôn là một bước hợp lệ của máy trạng thái.
 */
export const NEXT_QUICK_STATUS: Record<TaskStatus, TaskStatus> = {
  TODO: 'IN_PROGRESS',
  IN_PROGRESS: 'REVIEW',
  REVIEW: 'DONE',
  DONE: 'IN_PROGRESS',
  BLOCKED: 'IN_PROGRESS',
};
