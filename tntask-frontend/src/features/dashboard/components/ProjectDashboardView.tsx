import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { dashboardApi } from '../api/dashboardApi';
import { ProjectDashboardOverview } from '../types';
import { ProjectTaskStats } from '@/features/project/types';
import { sprintApi } from '@/features/sprint/api/sprintApi';
import { SprintSummary } from '@/features/sprint/types';
import { MemberWorkloadSection } from './MemberWorkloadSection';
import { SprintComparisonSection } from './SprintComparisonSection';
import { AiInsightsSection } from './AiInsightsSection';

interface ProjectDashboardViewProps {
  projectId: string;
  isPM: boolean;
  initialStats?: ProjectTaskStats;
  activeSprintsCount?: number;
  overdueTasksCount?: number;
  onNavigateToTab: (tab: 'kanban' | 'tasks' | 'sprints' | 'chat' | 'meetings' | 'members' | 'settings') => void;
}

export const ProjectDashboardView: React.FC<ProjectDashboardViewProps> = ({
  projectId,
  isPM,
  initialStats,
  activeSprintsCount: initialActiveSprints,
  overdueTasksCount: initialOverdue,
  onNavigateToTab,
}) => {
  const { t } = useTranslation(['project', 'common', 'task', 'sprint']);
  const [selectedSprintId, setSelectedSprintId] = useState<string>('ALL');
  const [sprints, setSprints] = useState<SprintSummary[]>([]);
  const [overview, setOverview] = useState<ProjectDashboardOverview | null>(null);
  const [loading, setLoading] = useState(false);

  // Load available sprints for filter dropdown (FR-DASH-04)
  useEffect(() => {
    let isMounted = true;
    sprintApi
      .getProjectSprints(projectId)
      .then((data) => {
        if (isMounted) setSprints(data);
      })
      .catch((err) => {
        console.error('Lỗi khi tải danh sách Sprint cho bộ lọc Dashboard:', err);
      });

    return () => {
      isMounted = false;
    };
  }, [projectId]);

  // Load dashboard overview when selected sprint changes
  useEffect(() => {
    let isMounted = true;
    setLoading(true);

    const sprintFilter = selectedSprintId === 'ALL' ? undefined : selectedSprintId;
    dashboardApi
      .getOverview(projectId, sprintFilter)
      .then((data) => {
        if (isMounted) setOverview(data);
      })
      .catch((err) => {
        console.error('Lỗi khi tải Dashboard overview:', err);
      })
      .finally(() => {
        if (isMounted) setLoading(false);
      });

    return () => {
      isMounted = false;
    };
  }, [projectId, selectedSprintId]);

  // Fallback stats while loading or on initial render
  const stats: ProjectTaskStats = overview?.taskStats || initialStats || {
    total: 0,
    todo: 0,
    inProgress: 0,
    review: 0,
    done: 0,
    blocked: 0,
    overdue: 0,
    completionPercent: 0,
  };

  const overdueCount = overview?.overdueTasksCount ?? stats.overdue ?? initialOverdue ?? 0;
  const activeSprints = overview?.activeSprintsCount ?? initialActiveSprints ?? 0;
  const completionPercent = overview?.completionPercent ?? stats.completionPercent ?? 0;

  // Calculate percentages for multi-segmented distribution bar
  const total = stats.total || 1; // avoid division by zero
  const donePercent = Math.round((stats.done / total) * 100);
  const inProgressPercent = Math.round((stats.inProgress / total) * 100);
  const reviewPercent = Math.round((stats.review / total) * 100);
  const blockedPercent = Math.round((stats.blocked / total) * 100);
  const todoPercent = Math.max(0, 100 - (donePercent + inProgressPercent + reviewPercent + blockedPercent));

  return (
    <div className="flex flex-col gap-6 animate-fade-in">
      {/* Scope / Filter Bar (FR-DASH-04) */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 p-4 rounded-2xl bg-surface border border-outline-variant/40 shadow-xs">
        <div className="flex items-center gap-2.5">
          <span className="material-symbols-outlined text-[20px] text-primary">filter_alt</span>
          <span className="text-xs font-semibold text-on-surface">
            {t('project:dashboard.scopeFilter', 'Phạm vi thống kê:')}
          </span>
        </div>

        <div className="flex items-center gap-2">
          <select
            value={selectedSprintId}
            onChange={(e) => setSelectedSprintId(e.target.value)}
            className="px-3 py-1.5 rounded-xl border border-outline-variant/60 bg-surface-container-lowest text-xs font-medium text-on-surface focus:outline-hidden focus:border-primary transition-colors cursor-pointer"
          >
            <option value="ALL">🌐 {t('project:dashboard.allProjectTasks', 'Toàn bộ công việc trong Dự án')}</option>
            {sprints.map((s) => (
              <option key={s.id} value={s.id}>
                🏃 {s.name} ({t(`sprint:status.${s.status}`, s.status)})
              </option>
            ))}
          </select>

          {loading && (
            <span className="w-4 h-4 border-2 border-primary border-t-transparent rounded-full animate-spin shrink-0" />
          )}
        </div>
      </div>

      {/* KPI Cards Grid (FR-DASH-01) */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-8 gap-3">
        {/* Total */}
        <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1 shadow-xs">
          <span className="text-[11px] font-medium text-on-surface-variant">
            {t('project:taskStats.total', 'Tổng số Task')}
          </span>
          <span className="text-2xl font-bold text-on-surface">{stats.total}</span>
        </div>

        {/* Todo */}
        <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1 shadow-xs">
          <span className="text-[11px] font-medium text-on-surface-variant">
            {t('project:taskStats.todo', 'Cần làm')}
          </span>
          <span className="text-2xl font-bold text-on-surface">{stats.todo}</span>
        </div>

        {/* In Progress */}
        <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1 shadow-xs">
          <span className="text-[11px] font-medium text-secondary">
            {t('project:taskStats.inProgress', 'Đang làm')}
          </span>
          <span className="text-2xl font-bold text-secondary">{stats.inProgress}</span>
        </div>

        {/* Review */}
        <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1 shadow-xs">
          <span className="text-[11px] font-medium text-purple-600 dark:text-purple-400">
            {t('project:taskStats.review', 'Đang duyệt')}
          </span>
          <span className="text-2xl font-bold text-purple-600 dark:text-purple-400">{stats.review}</span>
        </div>

        {/* Done */}
        <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1 shadow-xs">
          <span className="text-[11px] font-medium text-emerald-600 dark:text-emerald-400">
            {t('project:taskStats.done', 'Hoàn thành')}
          </span>
          <span className="text-2xl font-bold text-emerald-600 dark:text-emerald-400">{stats.done}</span>
        </div>

        {/* Blocked */}
        <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1 shadow-xs">
          <span className="text-[11px] font-medium text-amber-600 dark:text-amber-400">
            {t('project:taskStats.blocked', 'Bị nghẽn')}
          </span>
          <span className="text-2xl font-bold text-amber-600 dark:text-amber-400">{stats.blocked}</span>
        </div>

        {/* Overdue (FR-DASH-01) */}
        <div
          className={`p-4 rounded-xl border flex flex-col gap-1 shadow-xs transition-colors ${
            overdueCount > 0
              ? 'border-error/40 bg-error-container/10'
              : 'border-outline-variant/40 bg-surface'
          }`}
        >
          <div className="flex items-center justify-between">
            <span
              className={`text-[11px] font-medium ${
                overdueCount > 0 ? 'text-error font-semibold' : 'text-on-surface-variant'
              }`}
            >
              {t('project:taskStats.overdue', 'Quá hạn')}
            </span>
            {overdueCount > 0 && (
              <span className="material-symbols-outlined text-[16px] text-error">warning</span>
            )}
          </div>
          <span className={`text-2xl font-bold ${overdueCount > 0 ? 'text-error' : 'text-on-surface'}`}>
            {overdueCount}
          </span>
        </div>

        {/* Active Sprints */}
        <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1 shadow-xs">
          <span className="text-[11px] font-medium text-on-surface-variant">
            {t('project:taskStats.activeSprints', 'Sprint đang chạy')}
          </span>
          <span className="text-2xl font-bold text-primary">{activeSprints}</span>
        </div>
      </div>

      {/* Overall Progress & Visual Distribution Breakdown (FR-DASH-01) */}
      <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col gap-4 shadow-xs">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
          <div>
            <h3 className="text-sm font-semibold text-on-surface">
              {t('project:completionRate', 'Tỷ lệ hoàn thành công việc')}
            </h3>
            <p className="text-xs text-on-surface-variant mt-0.5">
              {t('project:tasksCompletedMsg', '{{done}} / {{total}} Task đã được hoàn thành (Status: DONE)', {
                done: stats.done,
                total: stats.total,
              })}
            </p>
          </div>
          <span className="text-3xl font-bold text-primary">{completionPercent}%</span>
        </div>

        {/* Segmented Distribution Bar */}
        <div className="flex flex-col gap-2">
          <div className="w-full h-3.5 rounded-full bg-surface-container-high overflow-hidden flex shadow-inner">
            {stats.total > 0 ? (
              <>
                {donePercent > 0 && (
                  <div
                    title={`Done: ${stats.done} (${donePercent}%)`}
                    style={{ width: `${donePercent}%` }}
                    className="h-full bg-emerald-500 transition-all duration-500"
                  />
                )}
                {reviewPercent > 0 && (
                  <div
                    title={`Review: ${stats.review} (${reviewPercent}%)`}
                    style={{ width: `${reviewPercent}%` }}
                    className="h-full bg-purple-500 transition-all duration-500"
                  />
                )}
                {inProgressPercent > 0 && (
                  <div
                    title={`In Progress: ${stats.inProgress} (${inProgressPercent}%)`}
                    style={{ width: `${inProgressPercent}%` }}
                    className="h-full bg-blue-500 transition-all duration-500"
                  />
                )}
                {blockedPercent > 0 && (
                  <div
                    title={`Blocked: ${stats.blocked} (${blockedPercent}%)`}
                    style={{ width: `${blockedPercent}%` }}
                    className="h-full bg-amber-500 transition-all duration-500"
                  />
                )}
                {todoPercent > 0 && (
                  <div
                    title={`Todo: ${stats.todo} (${todoPercent}%)`}
                    style={{ width: `${todoPercent}%` }}
                    className="h-full bg-slate-300 dark:bg-slate-700 transition-all duration-500"
                  />
                )}
              </>
            ) : (
              <div className="h-full w-full bg-surface-container-highest" />
            )}
          </div>

          {/* Legend */}
          <div className="flex flex-wrap items-center gap-3.5 text-[11px] text-on-surface-variant pt-1">
            <span className="flex items-center gap-1.5">
              <span className="w-2.5 h-2.5 rounded-full bg-emerald-500" />
              <span>Done ({stats.done})</span>
            </span>
            <span className="flex items-center gap-1.5">
              <span className="w-2.5 h-2.5 rounded-full bg-purple-500" />
              <span>Review ({stats.review})</span>
            </span>
            <span className="flex items-center gap-1.5">
              <span className="w-2.5 h-2.5 rounded-full bg-blue-500" />
              <span>In Progress ({stats.inProgress})</span>
            </span>
            <span className="flex items-center gap-1.5">
              <span className="w-2.5 h-2.5 rounded-full bg-amber-500" />
              <span>Blocked ({stats.blocked})</span>
            </span>
            <span className="flex items-center gap-1.5">
              <span className="w-2.5 h-2.5 rounded-full bg-slate-300 dark:bg-slate-700" />
              <span>Todo ({stats.todo})</span>
            </span>
          </div>
        </div>
      </div>

      {/* AI Progress Insights & Intelligence (FR-AI-25) */}
      <AiInsightsSection
        projectId={projectId}
        selectedSprintId={selectedSprintId === 'ALL' ? undefined : selectedSprintId}
      />

      {/* Member Workload Section (FR-DASH-02) */}
      <MemberWorkloadSection
        projectId={projectId}
        isPM={isPM}
        onNavigateToTasks={() => onNavigateToTab('tasks')}
      />

      {/* Sprint Comparison Section (FR-DASH-03) */}
      <SprintComparisonSection
        projectId={projectId}
        onNavigateToSprints={() => onNavigateToTab('sprints')}
      />

      {/* Quick Navigation Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {/* Kanban Quick Nav */}
        <div className="p-5 rounded-2xl border border-outline-variant/40 bg-surface flex items-center justify-between gap-4">
          <div className="flex items-center gap-3.5">
            <div className="w-11 h-11 rounded-2xl bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 flex items-center justify-center shrink-0">
              <span className="material-symbols-outlined text-[26px]">view_kanban</span>
            </div>
            <div>
              <h4 className="text-xs font-semibold text-on-surface">{t('project:dashboard.kanbanCardTitle', 'Bảng Kanban kéo thả')}</h4>
              <p className="text-[11px] text-on-surface-variant">{t('project:dashboard.kanbanCardDesc', 'Tương tác và chuyển trạng thái tức thì theo luồng công việc')}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => onNavigateToTab('kanban')}
            className="px-3.5 py-1.5 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-semibold transition-colors flex items-center gap-1 shrink-0"
          >
            <span>{t('project:dashboard.kanbanCardAction', 'Mở bảng')}</span>
            <span className="material-symbols-outlined text-[15px]">arrow_forward</span>
          </button>
        </div>

        {/* Task List Quick Nav */}
        <div className="p-5 rounded-2xl border border-outline-variant/40 bg-surface flex items-center justify-between gap-4">
          <div className="flex items-center gap-3.5">
            <div className="w-11 h-11 rounded-2xl bg-blue-500/10 text-blue-600 dark:text-blue-400 flex items-center justify-center shrink-0">
              <span className="material-symbols-outlined text-[26px]">task_alt</span>
            </div>
            <div>
              <h4 className="text-xs font-semibold text-on-surface">{t('project:dashboard.taskListCardTitle', 'Danh sách Công việc')}</h4>
              <p className="text-[11px] text-on-surface-variant">{t('project:dashboard.taskListCardDesc', 'Xem chi tiết, gán người thực hiện, subtask và phụ thuộc')}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => onNavigateToTab('tasks')}
            className="px-3.5 py-1.5 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-semibold transition-colors flex items-center gap-1 shrink-0"
          >
            <span>{t('project:dashboard.taskListCardAction', 'Quản lý')}</span>
            <span className="material-symbols-outlined text-[15px]">arrow_forward</span>
          </button>
        </div>
      </div>
    </div>
  );
};

