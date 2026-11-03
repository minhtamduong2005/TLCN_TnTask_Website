import React from 'react';
import { useTranslation } from 'react-i18next';
import { TaskItem, TaskPriority } from '@/features/task/types';

interface MyFocusTasksWidgetProps {
  tasks: TaskItem[];
  currentUserId?: string;
  onSelectTask: (taskId: string) => void;
  onQuickToggleStatus?: (task: TaskItem) => void;
  onGoToTasks: () => void;
  onCreateTask: () => void;
}

export const MyFocusTasksWidget: React.FC<MyFocusTasksWidgetProps> = ({
  tasks,
  currentUserId,
  onSelectTask,
  onQuickToggleStatus,
  onGoToTasks,
  onCreateTask,
}) => {
  const { t } = useTranslation(['workspace', 'common', 'task']);

  // Filter tasks assigned to current user and not yet DONE
  const myTasks = tasks
    .filter((task) => {
      if (task.status === 'DONE') return false;
      if (!currentUserId) return true; // fallback
      return task.assignees?.some((a) => a.userId === currentUserId);
    })
    .slice(0, 4);

  const getPriorityBadge = (p: TaskPriority) => {
    switch (p) {
      case 'URGENT':
        return <span className="px-1.5 py-0.5 rounded text-[10px] font-semibold bg-rose-500/15 text-rose-700">{t('workspace:bento.myFocus.priorityUrgent', 'Gấp')}</span>;
      case 'HIGH':
        return <span className="px-1.5 py-0.5 rounded text-[10px] font-semibold bg-amber-500/15 text-amber-700">{t('workspace:bento.myFocus.priorityHigh', 'Cao')}</span>;
      case 'LOW':
        return <span className="px-1.5 py-0.5 rounded text-[10px] font-medium bg-surface-container text-outline">{t('workspace:bento.myFocus.priorityLow', 'Thấp')}</span>;
      default:
        return <span className="px-1.5 py-0.5 rounded text-[10px] font-medium bg-blue-500/10 text-blue-700">{t('workspace:bento.myFocus.priorityMedium', 'Vừa')}</span>;
    }
  };

  const getDeadlineBadge = (deadline?: string | null) => {
    if (!deadline) return null;
    const now = new Date();
    const d = new Date(deadline);
    const diffDays = Math.ceil((d.getTime() - now.getTime()) / (1000 * 60 * 60 * 24));

    if (diffDays < 0) {
      return (
        <span className="text-[10px] font-mono font-medium text-rose-600 flex items-center gap-0.5">
          <span className="material-symbols-outlined text-[12px]">warning</span>
          {t('workspace:bento.myFocus.overdue', 'Quá hạn')}
        </span>
      );
    }
    if (diffDays === 0) {
      return (
        <span className="text-[10px] font-mono font-medium text-amber-600 flex items-center gap-0.5">
          <span className="material-symbols-outlined text-[12px]">schedule</span>
          {t('workspace:bento.myFocus.today', 'Hôm nay')}
        </span>
      );
    }
    return (
      <span className="text-[10px] font-mono text-outline">
        {t('workspace:bento.myFocus.daysAhead', { count: diffDays, defaultValue: `${diffDays} ngày tới` })}
      </span>
    );
  };

  return (
    <div className="bento-card p-5 flex flex-col justify-between h-full group">
      {/* Header */}
      <div>
        <div className="flex items-center justify-between mb-3">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px] text-primary">target</span>
            <span className="text-xs font-mono font-semibold tracking-wider text-outline uppercase">
              {t('workspace:bento.myFocus.tag', 'Tiêu Điểm Cá Nhân (My Focus)')}
            </span>
          </div>
          <button
            type="button"
            onClick={onCreateTask}
            className="text-[11px] font-semibold text-primary hover:underline flex items-center gap-1 cursor-pointer motion-press"
          >
            <span className="material-symbols-outlined text-[14px]">add</span>
            <span>{t('workspace:bento.myFocus.createAction', 'Tạo việc')}</span>
          </button>
        </div>

        <h3 className="text-lg font-bold text-on-surface tracking-tight">
          {t('workspace:bento.myFocus.title', 'Cần thực hiện ngay')}
        </h3>
        <p className="text-xs text-outline mt-0.5">
          {t('workspace:bento.myFocus.subtitle', 'Các công việc ưu tiên phân công trực tiếp cho bạn')}
        </p>
      </div>

      {/* Task List */}
      <div className="my-3 space-y-2 flex-1">
        {myTasks.length === 0 ? (
          <div className="h-full min-h-[140px] flex flex-col items-center justify-center p-4 rounded-xl bg-surface-container-low/40 border border-outline-variant/20 text-center">
            <span className="material-symbols-outlined text-[28px] text-emerald-600 mb-1">
              task_alt
            </span>
            <p className="text-xs font-medium text-on-surface">
              {t('workspace:bento.myFocus.empty', 'Tuyệt vời! Bạn không còn tác vụ tồn đọng nào.')}
            </p>
            <p className="text-[11px] text-outline mt-0.5">
              {t('workspace:bento.myFocus.emptyCta', 'Khám phá danh sách công việc')}
            </p>
          </div>
        ) : (
          myTasks.map((task) => (
            <div
              key={task.id}
              onClick={() => onSelectTask(task.id)}
              className="flex items-center justify-between gap-3 p-2.5 rounded-xl bg-surface-container-low/50 hover:bg-surface-container border border-outline-variant/20 hover:border-primary/30 transition-all cursor-pointer motion-press group/item"
            >
              <div className="flex items-center gap-2.5 min-w-0 flex-1">
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onQuickToggleStatus?.(task);
                  }}
                  title="Nhấn để chuyển trạng thái"
                  className={`w-5 h-5 rounded-md flex items-center justify-center border transition-all ${
                    task.status === 'IN_PROGRESS'
                      ? 'border-blue-500 bg-blue-500/10 text-blue-600'
                      : task.status === 'BLOCKED'
                      ? 'border-rose-500 bg-rose-500/10 text-rose-600'
                      : 'border-outline-variant hover:border-primary text-transparent hover:text-primary/40'
                  }`}
                >
                  <span className="material-symbols-outlined text-[14px]">
                    {task.status === 'IN_PROGRESS' ? 'timelapse' : task.status === 'BLOCKED' ? 'block' : 'check'}
                  </span>
                </button>

                <div className="min-w-0 flex-1">
                  <div className="text-xs font-medium text-on-surface truncate group-hover/item:text-primary transition-colors">
                    {task.title}
                  </div>
                  <div className="flex items-center gap-2 mt-0.5">
                    {getPriorityBadge(task.priority)}
                    {getDeadlineBadge(task.deadline)}
                  </div>
                </div>
              </div>

              <span className="material-symbols-outlined text-[16px] text-outline opacity-0 group-hover/item:opacity-100 transition-opacity">
                arrow_forward
              </span>
            </div>
          ))
        )}
      </div>

      {/* Footer link */}
      <div className="pt-3 border-t border-outline-variant/20 flex items-center justify-between text-xs">
        <span className="text-outline font-mono">
          {myTasks.length} {t('common:tasks', 'tác vụ')}
        </span>
        <button
          type="button"
          onClick={onGoToTasks}
          className="text-primary font-medium hover:underline inline-flex items-center gap-1 cursor-pointer motion-press"
        >
          <span>{t('workspace:bento.myFocus.viewAll', 'Xem tất cả việc của tôi')}</span>
          <span className="material-symbols-outlined text-[14px]">east</span>
        </button>
      </div>
    </div>
  );
};
