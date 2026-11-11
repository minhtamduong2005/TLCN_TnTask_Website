export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'REVIEW' | 'DONE' | 'BLOCKED';
export type SubtaskStatus = 'TODO' | 'DONE';

export interface TaskAssignee {
  userId: string;
  fullName: string;
  email: string;
  avatarUrl?: string | null;
  assignedAt: string;
}

export interface TaskDependency {
  taskId: string;
  dependsOnTaskId: string;
  dependsOnTaskTitle: string;
  dependsOnTaskStatus: string;
}

export interface Subtask {
  id: string;
  taskId: string;
  title: string;
  status: SubtaskStatus;
  deadline?: string | null;
  assignee?: TaskAssignee | null;
  createdAt: string;
}

export interface TaskItem {
  id: string;
  projectId: string;
  sprintId?: string | null;
  sprintName?: string | null;
  title: string;
  description?: string | null;
  priority: TaskPriority;
  status: TaskStatus;
  deadline?: string | null;
  label?: string | null;
  needsReassignment: boolean;
  isOverdue?: boolean;
  overdue?: boolean;
  assignees: TaskAssignee[];
  totalSubtasks: number;
  doneSubtasks: number;
  dependencyCount: number;
  createdAt: string;
  updatedAt: string;
}

export function isTaskOverdue(task?: {
  isOverdue?: boolean;
  overdue?: boolean;
  deadline?: string | null;
  status?: TaskStatus | string;
}): boolean {
  if (!task || task.status === 'DONE') return false;
  if (task.isOverdue === true || (task as any).overdue === true) return true;
  if (task.deadline) {
    const d = new Date();
    const year = d.getFullYear();
    const month = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    const today = `${year}-${month}-${day}`;
    return task.deadline < today;
  }
  return false;
}

export interface TaskDetail extends TaskItem {
  subtasks: Subtask[];
  dependencies: TaskDependency[];
  dependents: TaskDependency[];
  warningMessage?: string | null;
  // #23: mã cảnh báo mềm để dịch qua i18n (warningMessage chỉ là fallback)
  warningCode?: string | null;
  warningParams?: Record<string, string> | null;
}

export interface CreateTaskPayload {
  title: string;
  description?: string;
  sprintId?: string | null;
  priority?: TaskPriority;
  deadline?: string;
  label?: string;
  assigneeIds?: string[];
}

export interface UpdateTaskPayload {
  title?: string;
  /** null = xóa; bỏ trường = giữ nguyên */
  description?: string | null;
  priority?: TaskPriority;
  deadline?: string | null;
  label?: string | null;
  sprintId?: string | null;
}

export interface UpdateTaskStatusPayload {
  status: TaskStatus;
}

export interface AssignTaskPayload {
  assigneeIds: string[];
}

export interface CreateSubtaskPayload {
  title: string;
  deadline?: string;
  assigneeId?: string;
}

export interface UpdateSubtaskPayload {
  title?: string;
  deadline?: string;
  status?: SubtaskStatus;
  assigneeId?: string;
}

export interface TaskFilterParams {
  sprintId?: string;
  isBacklog?: boolean;
  status?: TaskStatus | '';
  priority?: TaskPriority | '';
  assigneeId?: string;
  search?: string;
}
