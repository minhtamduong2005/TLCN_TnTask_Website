import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { sprintApi } from '../api/sprintApi';
import { useTaskWebSocket } from '@/features/task/hooks/useTaskWebSocket';
import { SprintProgress } from '../types';

interface SprintProgressCardProps {
  sprintId: string;
  /** #14: project để nghe sự kiện task qua WebSocket */
  projectId: string;
  onRefresh?: () => void;
}

export const SprintProgressCard: React.FC<SprintProgressCardProps> = ({
  sprintId,
  projectId,
}) => {
  const { t } = useTranslation(['sprint', 'common']);
  const [progress, setProgress] = useState<SprintProgress | null>(null);
  const [loading, setLoading] = useState(true);
  const isMountedRef = useRef(true);
  const reloadTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const load = useCallback(
    (showSpinner: boolean) => {
      if (showSpinner) setLoading(true);
      sprintApi
        .getSprintProgress(sprintId)
        .then((data) => {
          if (isMountedRef.current) setProgress(data);
        })
        .catch((err) => {
          console.error('Failed to load sprint progress', err);
        })
        .finally(() => {
          if (isMountedRef.current && showSpinner) setLoading(false);
        });
    },
    [sprintId]
  );

  useEffect(() => {
    isMountedRef.current = true;
    load(true);
    return () => {
      isMountedRef.current = false;
      if (reloadTimerRef.current) clearTimeout(reloadTimerRef.current);
    };
  }, [load]);

  // #14 (FR-SPR-08): tải lại tiến độ khi có sự kiện task của project (debounce 500 ms, không bật spinner).
  // Không lọc theo sprintId: task bị rút khỏi sprint chỉ mang sprintId mới.
  useTaskWebSocket(projectId, () => {
    if (reloadTimerRef.current) clearTimeout(reloadTimerRef.current);
    reloadTimerRef.current = setTimeout(() => load(false), 500);
  });

  if (loading) {
    return (
      <div className="p-6 rounded-2xl border border-outline-variant/30 bg-surface flex items-center justify-center min-h-[160px]">
        <span className="inline-block w-6 h-6 border-2 border-primary border-t-transparent rounded-full animate-spin" />
      </div>
    );
  }

  if (!progress) return null;

  const stats = progress.stats;
  const percent = stats.completionPercent;

  return (
    <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col gap-5 shadow-xs">
      {/* Top Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <div className="flex items-center gap-2">
            <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse" />
            <h3 className="text-base font-bold text-on-surface">
              {t('sprint:progress.title', 'Tiến độ Sprint')}: {progress.sprintName}
            </h3>
          </div>
          <p className="text-xs text-on-surface-variant mt-0.5">
            {progress.startDate} → {progress.endDate} ({t('sprint:progress.totalDays', { count: progress.daysTotal })})
          </p>
        </div>

        {/* Days remaining badge */}
        <div>
          {progress.status === 'COMPLETED' ? (
            <span className="px-3 py-1 rounded-full text-xs font-semibold bg-surface-container-high text-on-surface-variant">
              {t('sprint:progress.completed', 'Đã kết thúc')}
            </span>
          ) : (progress.isOverdue || (progress as any).overdue) ? (
            <span className="px-3 py-1 rounded-full text-xs font-semibold bg-error/10 text-error flex items-center gap-1">
              <span className="material-symbols-outlined text-[14px]">warning</span>
              {t('sprint:progress.overdue', { count: Math.abs(progress.daysRemaining) })}
            </span>
          ) : (
            <span className="px-3 py-1 rounded-full text-xs font-semibold bg-primary/10 text-primary flex items-center gap-1">
              <span className="material-symbols-outlined text-[14px]">schedule</span>
              {t('sprint:progress.daysRemaining', { count: progress.daysRemaining })}
            </span>
          )}
        </div>
      </div>

      {/* Progress Bar & Percentage */}
      <div className="flex flex-col gap-2">
        <div className="flex items-center justify-between text-xs">
          <span className="font-medium text-on-surface-variant">
            {t('sprint:progress.tasksCompleted', { done: stats.done, total: stats.total })}
          </span>
          <span className="text-lg font-bold text-primary">{percent}%</span>
        </div>
        <div className="w-full h-3 rounded-full bg-surface-container-high overflow-hidden">
          <div
            className="h-full bg-primary transition-all duration-700 ease-out rounded-full"
            style={{ width: `${percent}%` }}
          />
        </div>
      </div>

      {/* Breakdown Badges */}
      <div className="grid grid-cols-2 sm:grid-cols-5 gap-2 pt-1">
        <div className="p-3 rounded-xl bg-surface-container-low border border-outline-variant/30 flex flex-col items-center">
          <span className="text-[10px] uppercase font-semibold text-on-surface-variant">
            {t('sprint:tasks.status.TODO', 'Cần làm')}
          </span>
          <span className="text-lg font-bold text-on-surface mt-0.5">{stats.todo}</span>
        </div>

        <div className="p-3 rounded-xl bg-surface-container-low border border-outline-variant/30 flex flex-col items-center">
          <span className="text-[10px] uppercase font-semibold text-secondary">
            {t('sprint:tasks.status.IN_PROGRESS', 'Đang làm')}
          </span>
          <span className="text-lg font-bold text-secondary mt-0.5">{stats.inProgress}</span>
        </div>

        <div className="p-3 rounded-xl bg-surface-container-low border border-outline-variant/30 flex flex-col items-center">
          <span className="text-[10px] uppercase font-semibold text-purple-600 dark:text-purple-400">
            {t('sprint:tasks.status.REVIEW', 'Đang duyệt')}
          </span>
          <span className="text-lg font-bold text-purple-600 dark:text-purple-400 mt-0.5">{stats.review}</span>
        </div>

        <div className="p-3 rounded-xl bg-surface-container-low border border-outline-variant/30 flex flex-col items-center">
          <span className="text-[10px] uppercase font-semibold text-emerald-600 dark:text-emerald-400">
            {t('sprint:tasks.status.DONE', 'Hoàn thành')}
          </span>
          <span className="text-lg font-bold text-emerald-600 dark:text-emerald-400 mt-0.5">{stats.done}</span>
        </div>

        <div className="p-3 rounded-xl bg-surface-container-low border border-outline-variant/30 flex flex-col items-center col-span-2 sm:col-span-1">
          <span className="text-[10px] uppercase font-semibold text-amber-600 dark:text-amber-400">
            {t('sprint:tasks.status.BLOCKED', 'Bị nghẽn')}
          </span>
          <span className="text-lg font-bold text-amber-600 dark:text-amber-400 mt-0.5">{stats.blocked}</span>
        </div>
      </div>
    </div>
  );
};
