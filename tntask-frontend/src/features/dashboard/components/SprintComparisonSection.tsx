import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { dashboardApi } from '../api/dashboardApi';
import { SprintComparison } from '../types';
import { getTaskStatusLabel } from '@/shared/utils/taskStatusLabel';
import { extractServerMessage } from '@/shared/utils/uiMessage';

interface SprintComparisonSectionProps {
  projectId: string;
  onNavigateToSprints?: () => void;
}

export const SprintComparisonSection: React.FC<SprintComparisonSectionProps> = ({
  projectId,
  onNavigateToSprints,
}) => {
  const { t } = useTranslation(['sprint', 'project', 'task', 'common']);
  const [sprints, setSprints] = useState<SprintComparison[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<{ message?: string } | null>(null);

  useEffect(() => {
    let isMounted = true;
    setLoading(true);
    setError(null);

    dashboardApi
      .getSprintComparison(projectId)
      .then((data) => {
        if (isMounted) setSprints(data);
      })
      .catch((err) => {
        console.error('Lỗi khi tải dữ liệu so sánh Sprint:', err);
        if (isMounted) setError({ message: extractServerMessage(err) });
      })
      .finally(() => {
        if (isMounted) setLoading(false);
      });

    return () => {
      isMounted = false;
    };
  }, [projectId]);

  if (loading) {
    return (
      <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex items-center justify-center min-h-[160px]">
        <div className="flex items-center gap-2.5 text-on-surface-variant text-xs font-medium">
          <span className="w-4 h-4 border-2 border-primary border-t-transparent rounded-full animate-spin" />
          <span>{t('project:dashboard.loadingSprints', 'Đang tải biểu đồ so sánh Sprint...')}</span>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-5 rounded-2xl border border-outline-variant/40 bg-surface flex items-center gap-3 text-error text-xs">
        <span className="material-symbols-outlined text-[20px]">error</span>
        <span>{error.message || t('project:dashboard.loadSprintsError', 'Không thể tải dữ liệu so sánh Sprint')}</span>
      </div>
    );
  }

  return (
    <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col gap-5 shadow-xs">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-start gap-3">
          <div className="w-10 h-10 rounded-xl bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 flex items-center justify-center shrink-0">
            <span className="material-symbols-outlined text-[22px]">bar_chart</span>
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-sm font-semibold text-on-surface">
                {t('project:dashboard.sprintComparisonTitle', 'Thống kê tiến độ theo Sprint')}
              </h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-medium bg-surface-container-high text-on-surface-variant">
                {t('sprint:sprintCount', { count: sprints.length, defaultValue: '{{count}} Sprint' })}
              </span>
            </div>
            <p className="text-xs text-on-surface-variant mt-0.5">
              {t(
                'project:dashboard.sprintComparisonSubtitle',
                'So sánh hiệu suất và tiến độ hoàn thành công việc qua các chu kỳ Sprint đã và đang thực hiện'
              )}
            </p>
          </div>
        </div>

        {onNavigateToSprints && (
          <button
            type="button"
            onClick={onNavigateToSprints}
            className="text-xs text-primary font-medium hover:underline self-start sm:self-auto shrink-0 flex items-center gap-1"
          >
            <span>{t('sprint:manage', 'Quản lý Sprint')}</span>
            <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
          </button>
        )}
      </div>

      {/* Content */}
      {sprints.length === 0 ? (
        <div className="py-8 text-center text-on-surface-variant text-xs flex flex-col items-center gap-2">
          <span className="material-symbols-outlined text-[32px] opacity-40">timeline</span>
          <p>{t('project:dashboard.noSprintsComparison', 'Dự án chưa có Sprint nào để so sánh')}</p>
          {onNavigateToSprints && (
            <button
              type="button"
              onClick={onNavigateToSprints}
              className="mt-1 px-3 py-1.5 rounded-lg bg-surface-container-high text-on-surface font-medium hover:bg-surface-container-highest transition-colors"
            >
              + {t('sprint:createFirstSprint', 'Tạo Sprint đầu tiên')}
            </button>
          )}
        </div>
      ) : (
        <div className="flex flex-col gap-3">
          {sprints.map((s) => {
            const isCompleted = s.status === 'COMPLETED';
            const isActive = s.status === 'ACTIVE';

            return (
              <div
                key={s.sprintId}
                className="p-4 rounded-xl border border-outline-variant/30 bg-surface-container-lowest flex flex-col gap-3 transition-colors hover:border-outline-variant/60"
              >
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                  <div className="flex items-center gap-2.5">
                    {isActive && <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse shrink-0" />}
                    <h4 className="text-xs font-bold text-on-surface">{s.sprintName}</h4>
                    {/* Status badge */}
                    {isCompleted ? (
                      <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-surface-container-high text-on-surface-variant">
                        {t('sprint:status.COMPLETED', 'Đã hoàn thành')}
                      </span>
                    ) : isActive ? (
                      <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
                        {t('sprint:status.ACTIVE', 'Đang diễn ra')}
                      </span>
                    ) : (
                      <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-slate-500/10 text-slate-600 dark:text-slate-400">
                        {t('sprint:status.PLANNED', 'Chưa bắt đầu')}
                      </span>
                    )}
                  </div>

                  <div className="text-[11px] text-on-surface-variant">
                    {s.startDate} → {s.endDate}
                  </div>
                </div>

                {s.goal && (
                  <p className="text-[11px] text-on-surface-variant italic line-clamp-1">
                    {t('project:dashboard.sprintGoal', { goal: s.goal, defaultValue: '🎯 Mục tiêu: {{goal}}' })}
                  </p>
                )}

                {/* Progress bar and metrics */}
                <div className="flex flex-col gap-1.5">
                  <div className="flex items-center justify-between text-xs">
                    <span className="text-on-surface-variant">
                      <strong className="text-on-surface font-semibold">{s.completedTasks}</strong> / {s.totalTasks} {t('project:dashboard.tasksDoneSuffix', 'công việc hoàn thành')}
                      {s.overdueTasks > 0 && (
                        <span className="ml-2 text-error font-medium">{t('project:dashboard.overdueCount', { count: s.overdueTasks, defaultValue: '({{count}} quá hạn)' })}</span>
                      )}
                    </span>
                    <span className="font-bold text-primary">{s.completionPercent}%</span>
                  </div>

                  <div className="w-full h-2.5 rounded-full bg-surface-container-high overflow-hidden">
                    <div
                      className={`h-full transition-all duration-700 rounded-full ${
                        isCompleted
                          ? 'bg-emerald-500'
                          : isActive
                          ? 'bg-primary'
                          : 'bg-slate-400'
                      }`}
                      style={{ width: `${s.completionPercent}%` }}
                    />
                  </div>
                </div>

                {/* Breakdown pills */}
                <div className="flex flex-wrap items-center gap-2 pt-1 text-[10px] text-on-surface-variant">
                  <span className="px-2 py-0.5 rounded-md bg-surface-container-high">
                    {getTaskStatusLabel('TODO', t)}: <strong>{s.todoTasks}</strong>
                  </span>
                  <span className="px-2 py-0.5 rounded-md bg-secondary/10 text-secondary">
                    {getTaskStatusLabel('IN_PROGRESS', t)}: <strong>{s.inProgressTasks}</strong>
                  </span>
                  <span className="px-2 py-0.5 rounded-md bg-purple-500/10 text-purple-600 dark:text-purple-400">
                    {getTaskStatusLabel('REVIEW', t)}: <strong>{s.reviewTasks}</strong>
                  </span>
                  <span className="px-2 py-0.5 rounded-md bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
                    {getTaskStatusLabel('DONE', t)}: <strong>{s.completedTasks}</strong>
                  </span>
                  {s.blockedTasks > 0 && (
                    <span className="px-2 py-0.5 rounded-md bg-amber-500/10 text-amber-600 dark:text-amber-400">
                      {getTaskStatusLabel('BLOCKED', t)}: <strong>{s.blockedTasks}</strong>
                    </span>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

