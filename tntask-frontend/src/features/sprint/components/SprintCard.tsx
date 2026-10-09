import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { sprintApi } from '../api/sprintApi';
import { SprintDetail, SprintSummary, SprintTask } from '../types';

interface SprintCardProps {
  sprint: SprintSummary;
  isPM: boolean;
  isArchived: boolean;
  onStart?: () => void;
  onComplete?: () => void;
  onEdit?: () => void;
  onDelete?: () => void;
  onRefresh?: () => void;
}

export const SprintCard: React.FC<SprintCardProps> = ({
  sprint,
  isPM,
  isArchived,
  onStart,
  onComplete,
  onEdit,
  onDelete,
  onRefresh,
}) => {
  const { t } = useTranslation(['sprint', 'common']);

  const [expanded, setExpanded] = useState(sprint.status === 'ACTIVE');
  const [tasks, setTasks] = useState<SprintTask[]>([]);
  const [loadingTasks, setLoadingTasks] = useState(false);
  const [quickTitle, setQuickTitle] = useState('');
  const [addingTask, setAddingTask] = useState(false);

  const fetchSprintTasks = async () => {
    try {
      setLoadingTasks(true);
      const detail: SprintDetail = await sprintApi.getSprintDetail(sprint.id);
      setTasks(detail.tasks || []);
    } catch (err) {
      console.error('Failed to load tasks for sprint', err);
    } finally {
      setLoadingTasks(false);
    }
  };

  const handleToggleExpand = () => {
    if (!expanded && tasks.length === 0) {
      fetchSprintTasks();
    }
    setExpanded(!expanded);
  };

  const handleQuickAddTask = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!quickTitle.trim()) return;

    try {
      setAddingTask(true);
      const newTask = await sprintApi.quickCreateTask(sprint.projectId, sprint.id, {
        title: quickTitle.trim(),
      });
      setTasks((prev) => [newTask, ...prev]);
      setQuickTitle('');
      onRefresh?.();
    } catch (err: any) {
      alert(err?.message || 'Không thể tạo task');
    } finally {
      setAddingTask(false);
    }
  };

  const handleRemoveTask = async (taskId: string) => {
    try {
      await sprintApi.removeTaskFromSprint(sprint.id, taskId);
      setTasks((prev) => prev.filter((t) => t.id !== taskId));
      onRefresh?.();
    } catch (err: any) {
      alert(err?.message || 'Không thể đưa Task về Backlog');
    }
  };

  const stats = sprint.stats;
  const percent = stats?.completionPercent || 0;

  // Status badge config
  const statusConfig = {
    PLANNED: {
      label: t('sprint:status.PLANNED', 'Chưa bắt đầu'),
      classes: 'bg-surface-container-high text-on-surface-variant border-outline-variant/50',
      icon: 'schedule',
    },
    ACTIVE: {
      label: t('sprint:status.ACTIVE', 'Đang diễn ra'),
      classes: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
      icon: 'play_arrow',
    },
    COMPLETED: {
      label: t('sprint:status.COMPLETED', 'Đã hoàn thành'),
      classes: 'bg-purple-500/10 text-purple-700 dark:text-purple-300 border-purple-500/30',
      icon: 'task_alt',
    },
  }[sprint.status];

  return (
    <div
      className={`rounded-2xl border transition-all ${
        sprint.status === 'ACTIVE'
          ? 'border-primary/40 bg-surface shadow-sm'
          : 'border-outline-variant/40 bg-surface hover:border-outline-variant/70'
      }`}
    >
      {/* Card Header & Summary */}
      <div className="p-5 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex items-start gap-3.5 flex-1 min-w-0">
          <button
            type="button"
            onClick={handleToggleExpand}
            className="w-8 h-8 mt-0.5 rounded-lg border border-outline-variant/40 flex items-center justify-center text-on-surface-variant hover:text-on-surface hover:bg-surface-container-high transition-colors shrink-0"
            title={expanded ? 'Thu gọn' : 'Mở rộng công việc'}
          >
            <span className="material-symbols-outlined text-[18px]">
              {expanded ? 'expand_less' : 'expand_more'}
            </span>
          </button>

          <div className="flex flex-col gap-1 min-w-0 flex-1">
            <div className="flex items-center gap-2 flex-wrap">
              <h4 className="text-base font-bold text-on-surface tracking-tight truncate">
                {sprint.name}
              </h4>
              <span
                className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold border ${statusConfig.classes}`}
              >
                <span className="material-symbols-outlined text-[14px]">
                  {statusConfig.icon}
                </span>
                <span>{statusConfig.label}</span>
              </span>
            </div>

            {sprint.goal && (
              <p className="text-xs text-on-surface-variant line-clamp-2 mt-0.5">
                <span className="font-semibold text-on-surface">Mục tiêu:</span> {sprint.goal}
              </p>
            )}

            <div className="flex items-center gap-3 text-xs text-on-surface-variant mt-1 flex-wrap">
              <span className="flex items-center gap-1">
                <span className="material-symbols-outlined text-[15px]">calendar_today</span>
                <span>
                  {sprint.startDate} → {sprint.endDate}
                </span>
              </span>

              <span>•</span>

              <span className="flex items-center gap-1 font-medium">
                <span className="material-symbols-outlined text-[15px]">check_circle</span>
                <span>
                  {stats?.done || 0} / {stats?.total || 0} Task ({percent}%)
                </span>
              </span>
            </div>
          </div>
        </div>

        {/* Action Buttons */}
        <div className="flex items-center gap-2 shrink-0 self-start md:self-center">
          {isPM && !isArchived && (
            <>
              {sprint.status === 'PLANNED' && onStart && (
                <button
                  type="button"
                  onClick={onStart}
                  className="px-3.5 py-1.5 rounded-xl bg-primary text-on-primary text-xs font-semibold hover:bg-primary/90 transition-all flex items-center gap-1.5 shadow-2xs motion-press"
                  title="Bắt đầu chu kỳ làm việc này"
                >
                  <span className="material-symbols-outlined text-[16px]">play_arrow</span>
                  <span>{t('sprint:startSprint', 'Bắt đầu Sprint')}</span>
                </button>
              )}

              {sprint.status === 'ACTIVE' && onComplete && (
                <button
                  type="button"
                  onClick={onComplete}
                  className="px-3.5 py-1.5 rounded-xl bg-emerald-600 text-white text-xs font-semibold hover:bg-emerald-700 transition-all flex items-center gap-1.5 shadow-2xs motion-press"
                  title="Kết thúc và tổng kết kết quả"
                >
                  <span className="material-symbols-outlined text-[16px]">check_circle</span>
                  <span>{t('sprint:completeSprint', 'Kết thúc Sprint')}</span>
                </button>
              )}

              {sprint.status !== 'COMPLETED' && onEdit && (
                <button
                  type="button"
                  onClick={onEdit}
                  className="p-1.5 rounded-lg border border-outline-variant/50 text-on-surface-variant hover:text-on-surface hover:bg-surface-container transition-colors"
                  title={t('sprint:editSprint', 'Chỉnh sửa Sprint')}
                >
                  <span className="material-symbols-outlined text-[18px]">edit</span>
                </button>
              )}

              {sprint.status !== 'ACTIVE' && onDelete && (
                <button
                  type="button"
                  onClick={onDelete}
                  className="p-1.5 rounded-lg border border-outline-variant/50 text-on-surface-variant hover:text-error hover:bg-error/10 hover:border-error/20 transition-colors"
                  title={t('sprint:deleteSprint', 'Xóa Sprint')}
                >
                  <span className="material-symbols-outlined text-[18px]">delete</span>
                </button>
              )}
            </>
          )}
        </div>
      </div>

      {/* Progress Bar under header */}
      <div className="px-5 pb-3">
        <div className="w-full h-1.5 rounded-full bg-surface-container-high overflow-hidden">
          <div
            className={`h-full transition-all duration-500 rounded-full ${
              sprint.status === 'ACTIVE' ? 'bg-primary' : 'bg-surface-tint'
            }`}
            style={{ width: `${percent}%` }}
          />
        </div>
      </div>

      {/* Expandable Task Section */}
      {expanded && (
        <div className="px-5 py-4 border-t border-outline-variant/30 bg-surface-container-lowest/60 rounded-b-2xl flex flex-col gap-3 animate-fade-in">
          <div className="flex items-center justify-between text-xs">
            <span className="font-semibold text-on-surface">
              {t('sprint:tasks.title', 'Công việc trong Sprint')} ({tasks.length})
            </span>
          </div>

          {/* Quick Add Task Input (for PM/Member if active or planned) */}
          {!isArchived && sprint.status !== 'COMPLETED' && (
            <form onSubmit={handleQuickAddTask} className="flex items-center gap-2">
              <div className="relative flex-1">
                <span className="absolute left-3 top-2.5 text-on-surface-variant material-symbols-outlined text-[16px]">
                  add_task
                </span>
                <input
                  type="text"
                  value={quickTitle}
                  onChange={(e) => setQuickTitle(e.target.value)}
                  placeholder={t('sprint:tasks.quickAddPlaceholder', 'Nhập tên công việc mới rồi nhấn Enter...')}
                  className="w-full pl-9 pr-3 py-1.5 rounded-xl border border-outline-variant/40 bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/20 focus:border-primary transition-all"
                />
              </div>
              <button
                type="submit"
                disabled={addingTask || !quickTitle.trim()}
                className="px-3 py-1.5 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-medium transition-colors disabled:opacity-50 shrink-0"
              >
                {addingTask ? '...' : t('common:actions.add', 'Thêm')}
              </button>
            </form>
          )}

          {/* Tasks List */}
          {loadingTasks ? (
            <div className="py-4 text-center text-xs text-on-surface-variant">
              <span className="inline-block w-4 h-4 border-2 border-primary border-t-transparent rounded-full animate-spin mr-2" />
              Đang tải danh sách công việc...
            </div>
          ) : tasks.length === 0 ? (
            <div className="py-4 text-center text-xs text-on-surface-variant italic">
              Sprint này chưa có công việc nào. Bạn có thể thêm nhanh ở trên hoặc gán từ Backlog bên dưới.
            </div>
          ) : (
            <div className="flex flex-col gap-1.5">
              {tasks.map((task) => (
                <div
                  key={task.id}
                  className="p-2.5 rounded-xl bg-surface border border-outline-variant/30 flex items-center justify-between gap-3 hover:border-outline-variant/60 transition-colors"
                >
                  <div className="flex items-center gap-2.5 min-w-0 flex-1">
                    <span
                      className={`w-2 h-2 rounded-full shrink-0 ${
                        task.status === 'DONE'
                          ? 'bg-emerald-500'
                          : task.status === 'IN_PROGRESS'
                          ? 'bg-secondary'
                          : task.status === 'REVIEW'
                          ? 'bg-purple-500'
                          : task.status === 'BLOCKED'
                          ? 'bg-amber-500'
                          : 'bg-outline-variant'
                      }`}
                    />
                    <span
                      className={`text-xs text-on-surface truncate ${
                        task.status === 'DONE' ? 'line-through text-on-surface-variant' : 'font-medium'
                      }`}
                    >
                      {task.title}
                    </span>
                  </div>

                  <div className="flex items-center gap-2 shrink-0">
                    <span
                      className={`px-2 py-0.5 rounded text-[10px] font-medium ${
                        task.status === 'DONE'
                          ? 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300'
                          : 'bg-surface-container-high text-on-surface-variant'
                      }`}
                    >
                      {t(`sprint:tasks.status.${task.status}`, task.status)}
                    </span>

                    {/* Move to Backlog action */}
                    {isPM && !isArchived && sprint.status !== 'COMPLETED' && (
                      <button
                        type="button"
                        onClick={() => handleRemoveTask(task.id)}
                        className="text-on-surface-variant hover:text-error p-1 rounded hover:bg-error/10 transition-colors"
                        title={t('sprint:tasks.moveToBacklog', 'Chuyển về Backlog')}
                      >
                        <span className="material-symbols-outlined text-[15px]">arrow_downward</span>
                      </button>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
