import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { sprintApi } from '../api/sprintApi';
import { SprintDetail, SprintSummary, SprintTask } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface SprintCardProps {
  sprint: SprintSummary;
  isPM: boolean;
  isArchived: boolean;
  members?: Array<{ id: string; userId?: string; fullName: string; email: string; avatarUrl?: string | null }>;
  onStart?: () => void;
  onComplete?: () => void;
  onEdit?: () => void;
  onDelete?: () => void;
  onRefresh?: () => void;
  onSelectTask?: (taskId: string) => void;
}

export const SprintCard: React.FC<SprintCardProps> = ({
  sprint,
  isPM,
  isArchived,
  members,
  onStart,
  onComplete,
  onEdit,
  onDelete,
  onRefresh,
  onSelectTask,
}) => {
  const { t } = useTranslation(['sprint', 'common']);

  const [expanded, setExpanded] = useState(sprint.status === 'ACTIVE');
  const [tasks, setTasks] = useState<SprintTask[]>([]);
  const [loadingTasks, setLoadingTasks] = useState(false);
  const [quickTitle, setQuickTitle] = useState('');
  const [quickPriority, setQuickPriority] = useState<'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'>('MEDIUM');
  const [quickAssigneeId, setQuickAssigneeId] = useState('');
  const [quickDeadline, setQuickDeadline] = useState('');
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

  useEffect(() => {
    if (expanded) {
      fetchSprintTasks();
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [expanded, sprint.id, sprint.updatedAt, sprint.stats?.total, sprint.stats?.done, sprint.stats?.inProgress]);

  const handleToggleExpand = () => {
    setExpanded((prev) => !prev);
  };

  const handleQuickAddTask = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!quickTitle.trim()) return;

    try {
      setAddingTask(true);
      const newTask = await sprintApi.quickCreateTask(sprint.projectId, sprint.id, {
        title: quickTitle.trim(),
        priority: quickPriority,
        deadline: quickDeadline || undefined,
        assigneeIds: quickAssigneeId ? [quickAssigneeId] : undefined,
      });
      setTasks((prev) => [newTask, ...prev]);
      setQuickTitle('');
      setQuickPriority('MEDIUM');
      setQuickAssigneeId('');
      setQuickDeadline('');
      onRefresh?.();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể tạo task');
    } finally {
      setAddingTask(false);
    }
  };

  const handleRemoveTask = async (taskId: string) => {
    try {
      await sprintApi.removeTaskFromSprint(sprint.id, taskId);
      setTasks((prev) => prev.filter((t) => t.id !== taskId));
      onRefresh?.();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể đưa Task về Backlog');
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
            title={expanded ? t('common:actions.collapse', 'Thu gọn') : t('common:actions.expand', 'Mở rộng')}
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
                <span className="font-semibold text-on-surface">{t('sprint:goal', 'Mục tiêu')}:</span> {sprint.goal}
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

              {sprint.status === 'PLANNED' && onDelete && (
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
              {t('sprint:tasks.title', 'Công việc trong Sprint')} ({loadingTasks ? '...' : tasks.length})
            </span>
          </div>

          {/* Quick Add Task Input (for PM/Member if active or planned) */}
          {!isArchived && sprint.status !== 'COMPLETED' && (
            <form onSubmit={handleQuickAddTask} className="flex flex-col sm:flex-row items-center gap-2 p-2.5 rounded-xl bg-surface-container-low/50 border border-outline-variant/30">
              <div className="relative flex-1 w-full">
                <span className="absolute left-3 top-2.5 text-on-surface-variant material-symbols-outlined text-[16px]">
                  add_task
                </span>
                <input
                  type="text"
                  value={quickTitle}
                  onChange={(e) => setQuickTitle(e.target.value)}
                  placeholder={t('sprint:tasks.quickAddPlaceholder', 'Nhập tên công việc mới...')}
                  className="w-full pl-9 pr-3 py-1.5 rounded-xl border border-outline-variant/40 bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/20 focus:border-primary transition-all"
                />
              </div>

              <select
                value={quickPriority}
                onChange={(e) => setQuickPriority(e.target.value as typeof quickPriority)}
                className="w-full sm:w-28 px-2 py-1.5 rounded-xl border border-outline-variant/40 bg-surface text-on-surface text-xs font-medium"
              >
                <option value="LOW">🟢 {t('sprint:tasks.priority.LOW', 'Thấp')}</option>
                <option value="MEDIUM">🔵 {t('sprint:tasks.priority.MEDIUM', 'Trung bình')}</option>
                <option value="HIGH">🟠 {t('sprint:tasks.priority.HIGH', 'Cao')}</option>
                <option value="URGENT">🔴 {t('sprint:tasks.priority.URGENT', 'Khẩn cấp')}</option>
              </select>

              {members && members.length > 0 && (
                <select
                  value={quickAssigneeId}
                  onChange={(e) => setQuickAssigneeId(e.target.value)}
                  className="w-full sm:w-36 px-2 py-1.5 rounded-xl border border-outline-variant/40 bg-surface text-on-surface text-xs font-medium"
                >
                  <option value="">-- {t('sprint:tasks.assigneePlaceholder', 'Gán người')} --</option>
                  {members.map((m) => {
                    const memberUserId = m.userId || m.id;
                    return (
                      <option key={memberUserId} value={memberUserId}>
                        {m.fullName}
                      </option>
                    );
                  })}
                </select>
              )}

              <input
                type="date"
                value={quickDeadline}
                onChange={(e) => setQuickDeadline(e.target.value)}
                className="w-full sm:w-32 px-2 py-1.5 rounded-xl border border-outline-variant/40 bg-surface text-on-surface text-xs"
              />

              <button
                type="submit"
                disabled={addingTask || !quickTitle.trim()}
                className="w-full sm:w-auto px-4 py-1.5 rounded-xl bg-primary text-on-primary text-xs font-medium hover:bg-primary/90 transition-colors disabled:opacity-50 shrink-0 shadow-sm"
              >
                {addingTask ? '...' : t('common:actions.add', 'Thêm')}
              </button>
            </form>
          )}

          {/* Tasks List */}
          {loadingTasks ? (
            <div className="py-4 text-center text-xs text-on-surface-variant">
              <span className="inline-block w-4 h-4 border-2 border-primary border-t-transparent rounded-full animate-spin mr-2" />
              {t('sprint:tasks.loading', 'Đang tải danh sách công việc...')}
            </div>
          ) : tasks.length === 0 ? (
            <div className="py-4 text-center text-xs text-on-surface-variant italic">
              {t('sprint:tasks.emptyInSprint', 'Sprint này chưa có công việc nào. Bạn có thể thêm nhanh ở trên hoặc gán từ Backlog bên dưới.')}
            </div>
          ) : (
            <div className="flex flex-col gap-1.5">
              {tasks.map((task) => {
                const priorityBadge = {
                  LOW: { label: t('sprint:tasks.priority.LOW', 'Thấp'), color: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300' },
                  MEDIUM: { label: t('sprint:tasks.priority.MEDIUM', 'T.Bình'), color: 'bg-blue-500/10 text-blue-700 dark:text-blue-300' },
                  HIGH: { label: t('sprint:tasks.priority.HIGH', 'Cao'), color: 'bg-amber-500/10 text-amber-700 dark:text-amber-300' },
                  URGENT: { label: t('sprint:tasks.priority.URGENT', 'Khẩn'), color: 'bg-rose-500/10 text-rose-700 dark:text-rose-300' },
                }[task.priority] || { label: task.priority, color: 'bg-surface-container text-on-surface-variant' };

                return (
                  <div
                    key={task.id}
                    onClick={() => onSelectTask?.(task.id)}
                    className="p-2.5 rounded-xl bg-surface border border-outline-variant/30 flex items-center justify-between gap-3 hover:border-primary/40 hover:shadow-2xs transition-all cursor-pointer group"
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
                        className={`text-xs text-on-surface truncate group-hover:text-primary transition-colors ${
                          task.status === 'DONE' ? 'line-through text-on-surface-variant' : 'font-medium'
                        }`}
                      >
                        {task.title}
                      </span>
                      <span className={`px-1.5 py-0.2 rounded text-[10px] font-semibold shrink-0 ${priorityBadge.color}`}>
                        {priorityBadge.label}
                      </span>
                      {task.needsReassignment && (
                        <span
                          className="px-1.5 py-0.2 rounded text-[10px] font-semibold shrink-0 bg-rose-500/15 text-rose-700 dark:text-rose-300 flex items-center gap-0.5"
                          title={t('task:warnings.needsReassignment', 'Người thực hiện trước đây đã rời dự án. Cần Trưởng dự án phân công lại!')}
                        >
                          <span className="material-symbols-outlined text-[12px]">person_alert</span>
                          <span>{t('task:warnings.needsReassignmentBadge', 'Cần gán lại')}</span>
                        </span>
                      )}
                    </div>

                    <div className="flex items-center gap-2.5 shrink-0" onClick={(e) => e.stopPropagation()}>
                      {task.deadline && (
                        <span className="text-[10px] text-on-surface-variant flex items-center gap-0.5">
                          <span className="material-symbols-outlined text-[13px]">calendar_today</span>
                          <span>{task.deadline}</span>
                        </span>
                      )}

                      {task.assignees && task.assignees.length > 0 ? (
                        <div className="flex items-center -space-x-1">
                          {task.assignees.map((a) => (
                            <div
                              key={a.userId}
                              title={a.fullName}
                              className="w-5 h-5 rounded-full ring-1 ring-surface bg-primary/20 text-primary text-[9px] font-bold flex items-center justify-center overflow-hidden"
                            >
                              {a.avatarUrl ? (
                                <img src={a.avatarUrl} alt={a.fullName} className="w-full h-full object-cover" />
                              ) : (
                                a.fullName.charAt(0).toUpperCase()
                              )}
                            </div>
                          ))}
                        </div>
                      ) : (
                        <span className="text-[10px] text-outline italic">
                          {t('task:fields.noAssignee', 'Chưa gán')}
                        </span>
                      )}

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
                );
              })}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
