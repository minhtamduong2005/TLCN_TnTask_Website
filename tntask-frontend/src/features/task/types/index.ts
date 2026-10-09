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
  isOverdue: boolean;
  assignees: TaskAssignee[];
  totalSubtasks: number;
  doneSubtasks: number;
  dependencyCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface TaskDetail extends TaskItem {
  subtasks: Subtask[];
  dependencies: TaskDependency[];
  dependents: TaskDependency[];
  warningMessage?: string | null;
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
  description?: string;
  priority?: TaskPriority;
  deadline?: string;
  label?: string;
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
