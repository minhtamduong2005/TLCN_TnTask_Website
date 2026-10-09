export type SprintStatus = 'PLANNED' | 'ACTIVE' | 'COMPLETED';

export interface SprintTaskStats {
  total: number;
  todo: number;
  inProgress: number;
  review: number;
  done: number;
  blocked: number;
  completionPercent: number;
}

export interface SprintSummary {
  id: string;
  projectId: string;
  name: string;
  goal: string | null;
  startDate: string;
  endDate: string;
  status: SprintStatus;
  stats: SprintTaskStats;
  createdAt: string;
  updatedAt: string;
}

export interface SprintTask {
  id: string;
  projectId: string;
  sprintId: string | null;
  title: string;
  description: string | null;
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
  status: 'TODO' | 'IN_PROGRESS' | 'REVIEW' | 'DONE' | 'BLOCKED';
  deadline: string | null;
  label: string | null;
  needsReassignment: boolean;
  assignees?: Array<{
    userId: string;
    fullName: string;
    email: string;
    avatarUrl?: string | null;
    assignedAt?: string;
  }>;
  createdAt: string;
}

export interface SprintDetail extends SprintSummary {
  tasks: SprintTask[];
}

export interface SprintProgress {
  sprintId: string;
  sprintName: string;
  status: SprintStatus;
  startDate: string;
  endDate: string;
  daysTotal: number;
  daysRemaining: number;
  isOverdue: boolean;
  stats: SprintTaskStats;
}

export interface CreateSprintPayload {
  name: string;
  goal?: string;
  startDate: string;
  endDate: string;
}

export interface UpdateSprintPayload {
  name: string;
  goal?: string;
  startDate: string;
  endDate: string;
}

export interface CompleteSprintPayload {
  moveToSprintId?: string | null;
}

export interface QuickCreateTaskPayload {
  title: string;
  description?: string;
  priority?: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
  status?: 'TODO' | 'IN_PROGRESS' | 'REVIEW' | 'DONE' | 'BLOCKED';
  deadline?: string;
  label?: string;
  assigneeIds?: string[];
}
