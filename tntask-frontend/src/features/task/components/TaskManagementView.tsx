import React, { useEffect, useState, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { taskApi } from '../api/taskApi';
import { sprintApi } from '@/features/sprint/api/sprintApi';
import { SprintSummary } from '@/features/sprint/types';
import {
  TaskItem,
  TaskPriority,
  TaskStatus,
} from '../types';
import { CreateTaskModal } from './CreateTaskModal';
import { TaskDetailModal } from './TaskDetailModal';

interface ProjectMember {
  id: string;
  userId?: string;
  fullName: string;
  email: string;
  avatarUrl?: string | null;
  role: string;
}

interface TaskManagementViewProps {
  projectId: string;
  isPM: boolean;
  isArchived: boolean;
  members: ProjectMember[];
  currentUserId?: string;
}

export const TaskManagementView: React.FC<TaskManagementViewProps> = ({
  projectId,
  isPM,
  isArchived,
  members,
  currentUserId,
}) => {
  const { t } = useTranslation(['task', 'common', 'sprint']);

  const [tasks, setTasks] = useState<TaskItem[]>([]);
  const [sprints, setSprints] = useState<SprintSummary[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Filters
  const [selectedSprintFilter, setSelectedSprintFilter] = useState<string>('ALL'); // 'ALL' | 'BACKLOG' | sprintId
  const [selectedStatus, setSelectedStatus] = useState<TaskStatus | ''>('');
  const [selectedPriority, setSelectedPriority] = useState<TaskPriority | ''>('');
  const [selectedAssigneeId, setSelectedAssigneeId] = useState<string>('');
  const [searchQuery, setSearchQuery] = useState('');

  // Modals
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);

  const fetchTasksAndSprints = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [sprintList, taskList] = await Promise.all([
        sprintApi.getProjectSprints(projectId),
        taskApi.getProjectTasks(projectId, {
          sprintId: selectedSprintFilter !== 'ALL' && selectedSprintFilter !== 'BACKLOG' ? selectedSprintFilter : undefined,
          isBacklog: selectedSprintFilter === 'BACKLOG' ? true : undefined,
          status: selectedStatus || undefined,
          priority: selectedPriority || undefined,
          assigneeId: selectedAssigneeId || undefined,
          search: searchQuery.trim() || undefined,
        }),
      ]);
      setSprints(sprintList);
      setTasks(taskList);
    } catch (err: any) {
      setError(err?.response?.data?.message || err?.message || 'Không thể tải danh sách công việc');
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (projectId) {
      fetchTasksAndSprints();
    }
  }, [projectId, selectedSprintFilter, selectedStatus, selectedPriority, selectedAssigneeId, searchQuery]);

  // Quick stats
  const stats = useMemo(() => {
    const total = tasks.length;
    const inProgress = tasks.filter((t) => t.status === 'IN_PROGRESS').length;
    const done = tasks.filter((t) => t.status === 'DONE').length;
    const overdue = tasks.filter((t) => t.isOverdue && t.status !== 'DONE').length;
    const needsReassignment = tasks.filter((t) => t.needsReassignment).length;
    return { total, inProgress, done, overdue, needsReassignment };
  }, [tasks]);

  const priorityBadges: Record<TaskPriority, { label: string; color: string }> = {
    LOW: { label: t('task:priority.low', 'Thấp'), color: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300' },
    MEDIUM: { label: t('task:priority.medium', 'Trung bình'), color: 'bg-blue-500/10 text-blue-700 dark:text-blue-300' },
    HIGH: { label: t('task:priority.high', 'Cao'), color: 'bg-amber-500/10 text-amber-700 dark:text-amber-300' },
    URGENT: { label: t('task:priority.urgent', 'Khẩn cấp'), color: 'bg-rose-500/10 text-rose-700 dark:text-rose-300' },
  };

  const statusBadges: Record<TaskStatus, { label: string; color: string; icon: string }> = {
    TODO: { label: t('task:status.todo', 'Cần làm'), color: 'bg-surface-container-high text-on-surface-variant', icon: 'radio_button_unchecked' },
    IN_PROGRESS: { label: t('task:status.in_progress', 'Đang làm'), color: 'bg-blue-500/10 text-blue-700 dark:text-blue-300', icon: 'timelapse' },
    REVIEW: { label: t('task:status.review', 'Đang duyệt'), color: 'bg-amber-500/10 text-amber-700 dark:text-amber-300', icon: 'rate_review' },
    DONE: { label: t('task:status.done', 'Hoàn thành'), color: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300', icon: 'check_circle' },
    BLOCKED: { label: t('task:status.blocked', 'Bị chặn'), color: 'bg-rose-500/10 text-rose-700 dark:text-rose-300', icon: 'block' },
  };

  const memberOptions = members.map((m) => ({
    id: m.userId || m.id,
    userId: m.userId || m.id,
    fullName: m.fullName,
    email: m.email,
    avatarUrl: m.avatarUrl,
  }));

  const sprintOptions = sprints.map((s) => ({
    id: s.id,
    name: s.name,
    status: s.status,
  }));

  return (
    <div className="flex flex-col gap-6 animate-fade-in">
      {/* Header bar */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-semibold text-on-surface">
            {t('task:title', 'Quản lý công việc')}
          </h2>
          <p className="text-xs text-on-surface-variant mt-0.5">
            {t('task:subtitle', 'Theo dõi, phân công và kiểm soát tiến độ các công việc trong dự án')}
          </p>
        </div>

        {!isArchived && (
          <button
            type="button"
            onClick={() => setIsCreateModalOpen(true)}
            className="px-4 py-2 rounded-xl bg-primary text-on-primary font-medium text-xs hover:bg-primary/90 transition-colors flex items-center gap-1.5 self-start sm:self-auto shadow-sm motion-press"
          >
            <span className="material-symbols-outlined text-[16px]">add</span>
            <span>{t('task:actions.newTask', 'Tạo công việc')}</span>
          </button>
        )}
      </div>

      {/* Stats row */}
      <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
        <div className="p-3.5 rounded-xl border border-outline-variant/30 bg-surface-container-low/40">
          <span className="text-[11px] font-semibold text-outline uppercase tracking-wider">
            {t('task:stats.total', 'Tổng số')}
          </span>
          <p className="text-xl font-bold text-on-surface mt-1">{stats.total}</p>
        </div>

        <div className="p-3.5 rounded-xl border border-outline-variant/30 bg-surface-container-low/40">
          <span className="text-[11px] font-semibold text-blue-600 dark:text-blue-400 uppercase tracking-wider">
            {t('task:stats.inProgress', 'Đang làm')}
          </span>
          <p className="text-xl font-bold text-blue-600 dark:text-blue-400 mt-1">{stats.inProgress}</p>
        </div>

        <div className="p-3.5 rounded-xl border border-outline-variant/30 bg-surface-container-low/40">
          <span className="text-[11px] font-semibold text-emerald-600 dark:text-emerald-400 uppercase tracking-wider">
            {t('task:stats.done', 'Đã xong')}
          </span>
          <p className="text-xl font-bold text-emerald-600 dark:text-emerald-400 mt-1">{stats.done}</p>
        </div>

        <div className="p-3.5 rounded-xl border border-outline-variant/30 bg-surface-container-low/40">
          <span className="text-[11px] font-semibold text-rose-600 dark:text-rose-400 uppercase tracking-wider">
            {t('task:stats.overdue', 'Quá hạn')}
          </span>
          <p className="text-xl font-bold text-rose-600 dark:text-rose-400 mt-1">{stats.overdue}</p>
        </div>

        <div
          className={`p-3.5 rounded-xl border transition-colors ${
            stats.needsReassignment > 0
              ? 'border-rose-500/40 bg-rose-500/10'
              : 'border-outline-variant/30 bg-surface-container-low/40'
          }`}
        >
          <span
            className={`text-[11px] font-semibold uppercase tracking-wider ${
              stats.needsReassignment > 0 ? 'text-rose-600 dark:text-rose-400' : 'text-outline'
            }`}
          >
            {t('task:stats.needsReassignment', 'Cần phân công lại')}
          </span>
          <p
            className={`text-xl font-bold mt-1 ${
              stats.needsReassignment > 0 ? 'text-rose-600 dark:text-rose-400' : 'text-on-surface'
            }`}
          >
            {stats.needsReassignment}
          </p>
        </div>
      </div>

      {/* Filter Toolbar */}
      <div className="p-3.5 rounded-2xl border border-outline-variant/40 bg-surface-container-low/30 space-y-3">
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-5 gap-2.5">
          {/* Search */}
          <div className="relative md:col-span-2">
            <span className="material-symbols-outlined text-[16px] text-outline absolute left-3 top-1/2 -translate-y-1/2">
              search
            </span>
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={t('task:filters.searchPlaceholder', 'Tìm kiếm theo tiêu đề, mô tả, nhãn...')}
              className="w-full pl-8 pr-3 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/40"
            />
          </div>

          {/* Sprint Filter */}
          <div>
            <select
              value={selectedSprintFilter}
              onChange={(e) => setSelectedSprintFilter(e.target.value)}
              className="w-full px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium"
            >
              <option value="ALL">{t('task:filters.allSprints', 'Tất cả Sprint')}</option>
              <option value="BACKLOG">{t('task:filters.backlogOnly', 'Backlog (Chưa vào Sprint)')}</option>
              {sprints.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name} ({s.status})
                </option>
              ))}
            </select>
          </div>

          {/* Status Filter */}
          <div>
            <select
              value={selectedStatus}
              onChange={(e) => setSelectedStatus(e.target.value as TaskStatus | '')}
              className="w-full px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium"
            >
              <option value="">{t('task:filters.allStatuses', 'Tất cả trạng thái')}</option>
              <option value="TODO">{t('task:status.todo', 'Cần làm')}</option>
              <option value="IN_PROGRESS">{t('task:status.in_progress', 'Đang làm')}</option>
              <option value="REVIEW">{t('task:status.review', 'Đang duyệt')}</option>
              <option value="DONE">{t('task:status.done', 'Hoàn thành')}</option>
              <option value="BLOCKED">{t('task:status.blocked', 'Bị chặn')}</option>
            </select>
          </div>

          {/* Priority Filter */}
          <div>
            <select
              value={selectedPriority}
              onChange={(e) => setSelectedPriority(e.target.value as TaskPriority | '')}
              className="w-full px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium"
            >
              <option value="">{t('task:filters.allPriorities', 'Tất cả mức độ')}</option>
              <option value="LOW">{t('task:priority.low', 'Thấp')}</option>
              <option value="MEDIUM">{t('task:priority.medium', 'Trung bình')}</option>
              <option value="HIGH">{t('task:priority.high', 'Cao')}</option>
              <option value="URGENT">{t('task:priority.urgent', 'Khẩn cấp')}</option>
            </select>
          </div>
        </div>

        {/* Assignee Filter row */}
        <div className="flex items-center gap-2 overflow-x-auto pt-1 text-xs">
          <span className="text-[11px] font-semibold text-outline uppercase tracking-wider shrink-0">
            {t('task:fields.assignees')}:
          </span>
          <button
            type="button"
            onClick={() => setSelectedAssigneeId('')}
            className={`px-3 py-1 rounded-full text-xs font-medium transition-colors shrink-0 ${
              selectedAssigneeId === ''
                ? 'bg-primary text-on-primary font-semibold shadow-2xs'
                : 'bg-surface-container text-on-surface-variant hover:bg-surface-container-high'
            }`}
          >
            {t('task:filters.allAssignees', 'Tất cả')}
          </button>
          {members.map((m) => {
            const memberUserId = m.userId || m.id;
            const isSelected = selectedAssigneeId === memberUserId;
            return (
              <button
                key={memberUserId}
                type="button"
                onClick={() => setSelectedAssigneeId(isSelected ? '' : memberUserId)}
                className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium transition-colors shrink-0 ${
                  isSelected
                    ? 'bg-primary text-on-primary font-semibold shadow-2xs'
                    : 'bg-surface-container text-on-surface-variant hover:bg-surface-container-high'
                }`}
              >
                <div className="w-4 h-4 rounded-full bg-primary/20 text-[9px] font-bold flex items-center justify-center overflow-hidden">
                  {m.avatarUrl ? (
                    <img src={m.avatarUrl} alt={m.fullName} className="w-full h-full object-cover" />
                  ) : (
                    m.fullName.charAt(0).toUpperCase()
                  )}
                </div>
                <span>{m.fullName}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Task List / Cards */}
      {isLoading ? (
        <div className="py-16 flex flex-col items-center justify-center gap-3 text-on-surface-variant">
          <span className="material-symbols-outlined text-[32px] animate-spin text-primary">
            progress_activity
          </span>
          <span className="text-xs font-medium">Đang tải danh sách công việc...</span>
        </div>
      ) : error ? (
        <div className="py-12 text-center text-error space-y-2">
          <span className="material-symbols-outlined text-[32px]">error</span>
          <p className="text-xs font-medium">{error}</p>
        </div>
      ) : tasks.length === 0 ? (
        <div className="py-16 text-center rounded-2xl border border-dashed border-outline-variant/60 bg-surface-container-lowest/40 space-y-3">
          <span className="material-symbols-outlined text-[40px] text-outline">assignment_late</span>
          <p className="text-sm font-medium text-on-surface">
            {t('task:empty.noTasksFound', 'Không tìm thấy công việc nào phù hợp với bộ lọc.')}
          </p>
          {!isArchived && (
            <button
              type="button"
              onClick={() => setIsCreateModalOpen(true)}
              className="px-4 py-2 rounded-xl bg-primary text-on-primary text-xs font-medium hover:bg-primary/90 transition-colors inline-flex items-center gap-1 shadow-sm"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span>{t('task:actions.newTask', 'Tạo công việc ngay')}</span>
            </button>
          )}
        </div>
      ) : (
        <div className="space-y-2.5">
          {tasks.map((task) => {
            const priorityBadge = priorityBadges[task.priority];
            const statusBadge = statusBadges[task.status];

            return (
              <div
                key={task.id}
                onClick={() => setSelectedTaskId(task.id)}
                className={`p-4 rounded-2xl border transition-all duration-200 cursor-pointer motion-card bg-surface hover:shadow-sm ${
                  task.needsReassignment
                    ? 'border-rose-500/50 bg-rose-500/5'
                    : 'border-outline-variant/40 hover:border-primary/40'
                }`}
              >
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  {/* Left: Priority, Title, Sprint, Label */}
                  <div className="space-y-1.5 min-w-0 flex-1">
                    <div className="flex items-center gap-2 flex-wrap text-[11px]">
                      <span className={`px-2 py-0.5 rounded-md font-semibold ${priorityBadge.color}`}>
                        {priorityBadge.label}
                      </span>

                      <span className="px-2 py-0.5 rounded-md font-medium bg-surface-container text-on-surface-variant">
                        {task.sprintName ? `Sprint: ${task.sprintName}` : 'Backlog'}
                      </span>

                      {task.label && (
                        <span className="px-2 py-0.5 rounded-md font-medium bg-surface-container-high text-on-surface-variant">
                          #{task.label}
                        </span>
                      )}

                      {task.needsReassignment && (
                        <span
                          className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md font-semibold bg-rose-500/15 text-rose-700 dark:text-rose-300"
                          title={t('task:warnings.needsReassignment')}
                        >
                          <span className="material-symbols-outlined text-[14px]">person_alert</span>
                          <span>{t('task:warnings.needsReassignmentBadge', 'Cần gán lại')}</span>
                        </span>
                      )}

                      {task.isOverdue && task.status !== 'DONE' && (
                        <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md font-semibold bg-rose-500/10 text-rose-600 dark:text-rose-400">
                          <span className="material-symbols-outlined text-[14px]">alarm</span>
                          <span>{t('task:warnings.overdue')}</span>
                        </span>
                      )}
                    </div>

                    <h3 className="text-sm font-semibold text-on-surface leading-tight hover:text-primary transition-colors">
                      {task.title}
                    </h3>

                    {task.description && (
                      <p className="text-xs text-on-surface-variant line-clamp-1">
                        {task.description}
                      </p>
                    )}
                  </div>

                  {/* Right: Subtasks, Dependencies, Assignees, Status */}
                  <div className="flex items-center gap-3 shrink-0 flex-wrap sm:flex-nowrap justify-between sm:justify-end">
                    {/* Subtasks counter */}
                    {task.totalSubtasks > 0 && (
                      <div
                        className="flex items-center gap-1 text-[11px] font-medium text-on-surface-variant px-2 py-1 rounded-lg bg-surface-container-low"
                        title="Tiến độ công việc con"
                      >
                        <span className="material-symbols-outlined text-[15px]">checklist</span>
                        <span>
                          {task.doneSubtasks}/{task.totalSubtasks}
                        </span>
                      </div>
                    )}

                    {/* Dependencies counter */}
                    {task.dependencyCount > 0 && (
                      <div
                        className="flex items-center gap-1 text-[11px] font-medium text-amber-700 dark:text-amber-300 px-2 py-1 rounded-lg bg-amber-500/10"
                        title="Số công việc phụ thuộc"
                      >
                        <span className="material-symbols-outlined text-[15px]">link</span>
                        <span>{task.dependencyCount}</span>
                      </div>
                    )}

                    {/* Deadline */}
                    {task.deadline && (
                      <div className="flex items-center gap-1 text-[11px] text-on-surface-variant shrink-0">
                        <span className="material-symbols-outlined text-[14px]">calendar_today</span>
                        <span>{task.deadline}</span>
                      </div>
                    )}

                    {/* Assignee avatars */}
                    <div className="flex items-center -space-x-1.5 shrink-0">
                      {task.assignees.length === 0 ? (
                        <span className="text-[11px] text-outline italic">{t('task:fields.noAssignee', 'Chưa gán')}</span>
                      ) : (
                        task.assignees.map((a) => (
                          <div
                            key={a.userId}
                            title={a.fullName}
                            className="w-6 h-6 rounded-full ring-2 ring-surface bg-primary/20 text-primary text-[10px] font-bold flex items-center justify-center overflow-hidden"
                          >
                            {a.avatarUrl ? (
                              <img src={a.avatarUrl} alt={a.fullName} className="w-full h-full object-cover" />
                            ) : (
                              a.fullName.charAt(0).toUpperCase()
                            )}
                          </div>
                        ))
                      )}
                    </div>

                    {/* Status Pill */}
                    <span
                      className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold shrink-0 ${statusBadge.color}`}
                    >
                      <span className="material-symbols-outlined text-[14px]">
                        {statusBadge.icon}
                      </span>
                      <span>{statusBadge.label}</span>
                    </span>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Modals */}
      {isCreateModalOpen && (
        <CreateTaskModal
          isOpen={isCreateModalOpen}
          onClose={() => setIsCreateModalOpen(false)}
          projectId={projectId}
          sprints={sprintOptions}
          members={memberOptions}
          isPM={isPM}
          currentUserId={currentUserId || ''}
          onTaskCreated={() => {
            fetchTasksAndSprints();
          }}
        />
      )}

      {selectedTaskId && (
        <TaskDetailModal
          taskId={selectedTaskId}
          isOpen={!!selectedTaskId}
          onClose={() => setSelectedTaskId(null)}
          isPM={isPM}
          currentUserId={currentUserId || ''}
          isArchived={isArchived}
          sprints={sprintOptions}
          members={memberOptions}
          allProjectTasks={tasks}
          onTaskUpdated={() => {
            fetchTasksAndSprints();
          }}
          onTaskDeleted={() => {
            fetchTasksAndSprints();
          }}
        />
      )}
    </div>
  );
};
