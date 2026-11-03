import React from 'react';
import { useTranslation } from 'react-i18next';
import { SprintSummary } from '@/features/sprint/types';
import { TaskItem } from '@/features/task/types';

interface SprintPulseWidgetProps {
  activeSprint: SprintSummary | null;
  tasks: TaskItem[];
  projectName?: string;
  onGoToSprints: () => void;
  onGoToBoard: () => void;
}

export const SprintPulseWidget: React.FC<SprintPulseWidgetProps> = ({
  activeSprint,
  tasks,
  projectName,
  onGoToSprints,
  onGoToBoard,
}) => {
  const { t } = useTranslation(['workspace', 'common', 'sprint', 'task']);

  // Calculate task distribution in active sprint
  const sprintTasks = activeSprint
    ? tasks.filter((t) => t.sprintId === activeSprint.id)
    : [];

  const total = sprintTasks.length;
  const doneCount = sprintTasks.filter((t) => t.status === 'DONE').length;
  const inProgressCount = sprintTasks.filter((t) => t.status === 'IN_PROGRESS' || t.status === 'REVIEW').length;
  const todoCount = sprintTasks.filter((t) => t.status === 'TODO').length;
  const blockedCount = sprintTasks.filter((t) => t.status === 'BLOCKED').length;

  const percentage = total > 0 ? Math.round((doneCount / total) * 100) : 0;

  // Days left calculation
  const getDaysLeft = () => {
    if (!activeSprint || !activeSprint.endDate) return null;
    const end = new Date(activeSprint.endDate).getTime();
    const now = Date.now();
    const diff = Math.ceil((end - now) / (1000 * 60 * 60 * 24));
    return diff;
  };

  const daysLeft = getDaysLeft();

  // SVG ring parameters
  const radius = 38;
  const circumference = 2 * Math.PI * radius;
  const strokeDashoffset = circumference - (percentage / 100) * circumference;

  return (
    <div className="bento-card p-5 flex flex-col justify-between h-full relative overflow-hidden group">
      {/* Subtle ambient accent glow in corner */}
      <div
        aria-hidden="true"
        className="absolute -top-12 -right-12 w-32 h-32 rounded-full bg-primary/10 blur-xl pointer-events-none transition-transform group-hover:scale-125"
      />

      {/* Header */}
      <div>
        <div className="flex items-center justify-between mb-3">
          <div className="flex items-center gap-2">
            <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse" />
            <span className="text-xs font-mono font-semibold tracking-wider text-outline uppercase">
              {activeSprint
                ? t('workspace:bento.sprintPulse.activeTitle', 'Sprint Đang Chạy')
                : t('workspace:bento.sprintPulse.idleTitle', 'Chu Kỳ Sprint')}
            </span>
          </div>
          {projectName && (
            <span className="text-[11px] px-2 py-0.5 rounded-full bg-surface-container font-medium text-outline truncate max-w-[120px]">
              {projectName}
            </span>
          )}
        </div>

        {activeSprint ? (
          <div>
            <h3 className="text-lg font-bold text-on-surface tracking-tight group-hover:text-primary transition-colors">
              {activeSprint.name}
            </h3>
            {activeSprint.goal && (
              <p className="text-xs text-outline line-clamp-2 mt-1 leading-relaxed">
                {activeSprint.goal}
              </p>
            )}
          </div>
        ) : (
          <div>
            <h3 className="text-base font-bold text-on-surface">
              {t('workspace:bento.sprintPulse.noActiveTitle', 'Chưa kích hoạt Sprint')}
            </h3>
            <p className="text-xs text-outline mt-1 leading-relaxed">
              {t('workspace:bento.sprintPulse.noActiveDesc', 'Hãy lên kế hoạch từ Backlog và bắt đầu Sprint để theo dõi tiến độ thời gian thực.')}
            </p>
          </div>
        )}
      </div>

      {/* Metric Circle & Breakdown */}
      {activeSprint ? (
        <div className="my-4 flex items-center justify-between gap-4">
          {/* Radial Gauge */}
          <div className="relative w-24 h-24 shrink-0 flex items-center justify-center">
            <svg className="w-full h-full -rotate-90" viewBox="0 0 100 100">
              {/* Background Track */}
              <circle
                cx="50"
                cy="50"
                r={radius}
                className="stroke-surface-container"
                strokeWidth="7"
                fill="none"
              />
              {/* Progress Value */}
              <circle
                cx="50"
                cy="50"
                r={radius}
                className="stroke-primary transition-all duration-700 ease-out"
                strokeWidth="7"
                strokeDasharray={circumference}
                strokeDashoffset={strokeDashoffset}
                strokeLinecap="round"
                fill="none"
              />
            </svg>
            <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
              <span className="text-xl font-bold font-mono text-on-surface leading-none">
                {percentage}%
              </span>
              <span className="text-[10px] text-outline mt-0.5">
                {t('workspace:bento.sprintPulse.progress', 'Tiến độ')}
              </span>
            </div>
          </div>

          {/* Detailed Counts */}
          <div className="flex-1 space-y-1.5 text-xs">
            <div className="flex items-center justify-between">
              <span className="flex items-center gap-1.5 text-outline">
                <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
                {t('workspace:bento.sprintPulse.completed', 'Hoàn thành')}
              </span>
              <span className="font-mono font-semibold text-on-surface">
                {doneCount} / {total}
              </span>
            </div>

            <div className="flex items-center justify-between">
              <span className="flex items-center gap-1.5 text-outline">
                <span className="w-1.5 h-1.5 rounded-full bg-blue-500" />
                {t('workspace:bento.sprintPulse.inProgress', 'Đang xử lý')}
              </span>
              <span className="font-mono font-medium text-on-surface">{inProgressCount}</span>
            </div>

            <div className="flex items-center justify-between">
              <span className="flex items-center gap-1.5 text-outline">
                <span className="w-1.5 h-1.5 rounded-full bg-outline-variant" />
                {t('workspace:bento.sprintPulse.todo', 'Cần làm')}
              </span>
              <span className="font-mono font-medium text-on-surface">{todoCount}</span>
            </div>

            {blockedCount > 0 && (
              <div className="flex items-center justify-between text-rose-600 font-medium">
                <span className="flex items-center gap-1.5">
                  <span className="w-1.5 h-1.5 rounded-full bg-rose-500" />
                  {t('workspace:bento.sprintPulse.blocked', 'Tắc nghẽn')}
                </span>
                <span className="font-mono">{blockedCount}</span>
              </div>
            )}
          </div>
        </div>
      ) : (
        <div className="my-5 p-4 rounded-xl bg-surface-container-low/60 border border-outline-variant/20 text-center">
          <span className="material-symbols-outlined text-[28px] text-primary/60 mb-1 block">
            flag
          </span>
          <span className="text-xs text-outline block">
            {t('sprint:sections.backlogDescription', 'Các công việc chưa được gán vào Sprint nào')}
          </span>
        </div>
      )}

      {/* Footer Actions */}
      <div className="pt-3 border-t border-outline-variant/20 flex items-center justify-between text-xs">
        {daysLeft !== null ? (
          <span className="font-mono text-outline">
            {daysLeft > 0
              ? t('workspace:bento.sprintPulse.daysLeft', { count: daysLeft, defaultValue: `Còn ${daysLeft} ngày` })
              : daysLeft === 0
              ? t('workspace:bento.myFocus.today', 'Hôm nay')
              : t('workspace:bento.sprintPulse.daysOverdue', { count: Math.abs(daysLeft), defaultValue: `Quá hạn ${Math.abs(daysLeft)} ngày` })}
          </span>
        ) : (
          <span className="text-outline">Scrum Board</span>
        )}

        <div className="flex items-center gap-2">
          {activeSprint ? (
            <button
              type="button"
              onClick={onGoToBoard}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-primary/10 text-primary font-medium hover:bg-primary/20 transition-colors motion-press"
            >
              <span>{t('workspace:bento.sprintPulse.boardCta', 'Xem Kanban')}</span>
              <span className="material-symbols-outlined text-[14px]">arrow_forward</span>
            </button>
          ) : (
            <button
              type="button"
              onClick={onGoToSprints}
              className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-primary text-on-primary font-medium hover:bg-primary/90 transition-colors shadow-2xs motion-press"
            >
              <span>{t('workspace:bento.sprintPulse.sprintCta', 'Quản lý Sprint')}</span>
              <span className="material-symbols-outlined text-[14px]">arrow_forward</span>
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
