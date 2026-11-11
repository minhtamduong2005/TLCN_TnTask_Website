import { TaskItem } from '../types';
import { TaskWebSocketEvent } from '../hooks/useTaskWebSocket';

/** #23: bộ lọc đang chọn của Kanban / danh sách task (khớp tham số gửi lên backend) */
export interface TaskListFilters {
  /** 'ALL' | 'BACKLOG' | sprintId */
  sprint: string;
  status?: string;
  priority?: string;
  /** userId của người thực hiện */
  assigneeId?: string;
  search?: string;
}

/** Cùng ngữ nghĩa với TaskService.getProjectTasks: search chỉ so tiêu đề, không phân biệt hoa thường. */
export const taskMatchesFilters = (task: TaskItem, f: TaskListFilters): boolean => {
  if (f.sprint === 'BACKLOG' && task.sprintId) return false;
  if (f.sprint !== 'ALL' && f.sprint !== 'BACKLOG' && task.sprintId !== f.sprint) return false;
  if (f.status && task.status !== f.status) return false;
  if (f.priority && task.priority !== f.priority) return false;
  if (f.assigneeId && !(task.assignees || []).some((a) => a.userId === f.assigneeId)) return false;
  const keyword = f.search?.trim().toLowerCase();
  if (keyword && !(task.title || '').toLowerCase().includes(keyword)) return false;
  return true;
};

/**
 * #23: Áp sự kiện WebSocket lên danh sách task theo bộ lọc đang chọn.
 * Task khớp bộ lọc thì thêm/cập nhật, không khớp thì gỡ khỏi danh sách.
 * Trả null khi sự kiện không kèm task -> view cần tải lại.
 */
export const applyTaskEvent = (
  prev: TaskItem[],
  event: TaskWebSocketEvent,
  f: TaskListFilters
): TaskItem[] | null => {
  if (event.eventType === 'TASK_DELETED') {
    return prev.filter((t) => t.id !== event.taskId);
  }
  const task = event.task as TaskItem | undefined;
  if (!task) return null;

  const without = prev.filter((t) => t.id !== task.id);
  if (!taskMatchesFilters(task, f)) return without;

  const index = prev.findIndex((t) => t.id === task.id);
  if (index === -1) return [task, ...prev];
  const next = [...prev];
  next[index] = task;
  return next;
};
