import { ProjectRole, ProjectTaskStats } from '@/features/project/types';

export interface MemberWorkload {
  userId: string;
  fullName: string;
  email: string;
  avatarUrl: string | null;
  role: ProjectRole;
  totalTasks: number;
  todoTasks: number;
  inProgressTasks: number;
  reviewTasks: number;
  doneTasks: number;
  blockedTasks: number;
  overdueTasks: number;
  completionPercent: number;
}

export interface SprintComparison {
  sprintId: string;
  sprintName: string;
  goal: string | null;
  startDate: string;
  endDate: string;
  status: 'PLANNED' | 'ACTIVE' | 'COMPLETED';
  totalTasks: number;
  completedTasks: number;
  incompleteTasks: number;
  todoTasks: number;
  inProgressTasks: number;
  reviewTasks: number;
  blockedTasks: number;
  overdueTasks: number;
  completionPercent: number;
}

export interface ProjectDashboardOverview {
  projectId: string;
  projectName: string;
  selectedSprintId: string | null;
  taskStats: ProjectTaskStats;
  activeSprintsCount: number;
  overdueTasksCount: number;
  totalMembersCount: number;
  completionPercent: number;
}

export interface AiDashboardInsights {
  summary: string;
  evaluationTone: 'ON_TRACK' | 'AT_RISK' | 'CRITICAL' | string;
  strengths: string[];
  risks: string[];
  recommendations: string[];
  generatedAt: string;
}


