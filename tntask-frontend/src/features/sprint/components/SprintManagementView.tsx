import React, { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { sprintApi } from '../api/sprintApi';
import { SprintDetail, SprintSummary, SprintTask } from '../types';
import { CreateSprintModal } from './CreateSprintModal';
import { EditSprintModal } from './EditSprintModal';
import { CompleteSprintModal } from './CompleteSprintModal';
import { SprintCard } from './SprintCard';
import { SprintProgressCard } from './SprintProgressCard';
import { TaskDetailModal } from '@/features/task/components/TaskDetailModal';
import { authApi } from '@/features/auth/api/authApi';
import { taskApi } from '@/features/task/api/taskApi';
import { TaskItem } from '@/features/task/types';

interface SprintManagementViewProps {
  projectId: string;
  isPM: boolean;
  isArchived: boolean;
  members?: Array<{ id: string; userId?: string; fullName: string; email: string; avatarUrl?: string | null }>;
  currentUserId?: string;
}

export const SprintManagementView: React.FC<SprintManagementViewProps> = ({
  projectId,
  isPM,
  isArchived,
  members = [],
  currentUserId,
}) => {
  const { t } = useTranslation(['sprint', 'common']);

  const [sprints, setSprints] = useState<SprintSummary[]>([]);
  const [backlogTasks, setBacklogTasks] = useState<SprintTask[]>([]);
  const [projectTasks, setProjectTasks] = useState<TaskItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Modals state
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [editingSprint, setEditingSprint] = useState<SprintSummary | null>(null);
  const [completingSprint, setCompletingSprint] = useState<SprintSummary | null>(null);
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);

  // Backlog quick task state
  const [quickBacklogTitle, setQuickBacklogTitle] = useState('');
  const [quickBacklogPriority, setQuickBacklogPriority] = useState<'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'>('MEDIUM');
  const [quickBacklogAssigneeId, setQuickBacklogAssigneeId] = useState('');
  const [quickBacklogDeadline, setQuickBacklogDeadline] = useState('');
  const [addingBacklogTask, setAddingBacklogTask] = useState(false);
  const [showCompleted, setShowCompleted] = useState(false);

  const loadData = useCallback(async () => {
    try {
      setLoading(true);
      setError(null);
      const [sprintList, backlog, allTasks] = await Promise.all([
        sprintApi.getProjectSprints(projectId),
        sprintApi.getProjectBacklog(projectId),
        taskApi.getProjectTasks(projectId).catch(() => []),
      ]);
      setSprints(sprintList);
      setBacklogTasks(backlog);
      setProjectTasks(allTasks || []);
    } catch (err: any) {
      setError(err?.message || 'Không thể tải dữ liệu Sprint');
    } finally {
      setLoading(false);
    }
  }, [projectId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  // Derived groups
  const activeSprint = sprints.find((s) => s.status === 'ACTIVE');
  const plannedSprints = sprints.filter((s) => s.status === 'PLANNED');
  const completedSprints = sprints.filter((s) => s.status === 'COMPLETED');

  // Handle Start Sprint (FR-SPR-05)
  const handleStartSprint = async (sprintId: string) => {
    if (activeSprint) {
      alert(
        t(
          'sprint:errors.cannotStartActiveExists',
          'Dự án đã có một Sprint đang diễn ra. Vui lòng hoàn thành Sprint hiện tại trước.'
        )
      );
      return;
    }

    try {
      await sprintApi.startSprint(sprintId);
      loadData();
    } catch (err: any) {
      alert(err?.message || 'Không thể bắt đầu Sprint');
    }
  };

  // Handle Delete Sprint (FR-SPR-07)
  const handleDeleteSprint = async (sprint: SprintSummary) => {
    if (
      !window.confirm(
        t('sprint:deleteSprintConfirm', {
          name: sprint.name,
          defaultValue: `Bạn có chắc muốn xóa Sprint "${sprint.name}"? Các công việc sẽ được đưa về Backlog.`,
        })
      )
    ) {
      return;
    }

    try {
      await sprintApi.deleteSprint(sprint.id);
      loadData();
    } catch (err: any) {
      alert(err?.message || 'Không thể xóa Sprint');
    }
  };

  // Handle quick create backlog task
  const handleAddBacklogTask = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!quickBacklogTitle.trim()) return;

    try {
      setAddingBacklogTask(true);
      const newTask = await sprintApi.quickCreateTask(projectId, null, {
        title: quickBacklogTitle.trim(),
        priority: quickBacklogPriority,
        deadline: quickBacklogDeadline || undefined,
        assigneeIds: quickBacklogAssigneeId ? [quickBacklogAssigneeId] : undefined,
      });
      setBacklogTasks((prev) => [newTask, ...prev]);
      setQuickBacklogTitle('');
      setQuickBacklogPriority('MEDIUM');
      setQuickBacklogAssigneeId('');
      setQuickBacklogDeadline('');
      taskApi.getProjectTasks(projectId).then(setProjectTasks).catch(() => {});
    } catch (err: any) {
      alert(err?.message || 'Không thể tạo task trong Backlog');
    } finally {
      setAddingBacklogTask(false);
    }
  };

  // Handle assign backlog task to sprint
  const handleAssignToSprint = async (taskId: string, targetSprintId: string) => {
    try {
      await sprintApi.assignTaskToSprint(targetSprintId, taskId);
      setBacklogTasks((prev) => prev.filter((t) => t.id !== taskId));
      loadData();
    } catch (err: any) {
      alert(err?.message || 'Không thể gán Task vào Sprint');
    }
  };

  if (loading) {
    return (
      <div className="py-16 flex flex-col items-center justify-center gap-3">
        <span className="w-8 h-8 border-3 border-primary border-t-transparent rounded-full animate-spin" />
        <span className="text-xs text-on-surface-variant font-medium">{t('sprint:loading', 'Đang tải kế hoạch Sprint...')}</span>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-8 animate-fade-in">
      {/* Top Action Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h2 className="text-lg font-bold text-on-surface tracking-tight">
            {t('sprint:title', 'Quản lý Sprint')}
          </h2>
          <p className="text-xs text-on-surface-variant mt-0.5">
            {t('sprint:subtitle', 'Tổ chức và theo dõi các chu kỳ phát triển của dự án theo Scrum.')}
          </p>
        </div>

        {isPM && !isArchived && (
          <button
            type="button"
            onClick={() => setIsCreateModalOpen(true)}
            className="px-4 py-2 rounded-xl bg-primary text-on-primary font-semibold text-xs hover:bg-primary/90 transition-all flex items-center gap-1.5 shadow-sm motion-press self-start sm:self-auto"
          >
            <span className="material-symbols-outlined text-[16px]">add</span>
            <span>{t('sprint:createSprint', 'Tạo Sprint mới')}</span>
          </button>
        )}
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-error/10 border border-error/20 text-error text-xs flex items-center gap-2">
          <span className="material-symbols-outlined text-[18px]">error</span>
          <span>{error}</span>
        </div>
      )}

      {/* SECTION 1: ACTIVE SPRINT */}
      <section className="flex flex-col gap-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse" />
            <h3 className="text-sm font-bold uppercase tracking-wider text-on-surface">
              {t('sprint:sections.active', 'Sprint đang diễn ra')}
            </h3>
          </div>
          <span className="text-xs text-on-surface-variant">
            {t('sprint:sections.activeDescription', 'Chu kỳ làm việc hiện tại của đội ngũ')}
          </span>
        </div>

        {activeSprint ? (
          <div className="flex flex-col gap-4">
            {/* Realtime Progress Tracking Card (FR-SPR-08) */}
            <SprintProgressCard sprintId={activeSprint.id} onRefresh={loadData} />

            {/* Active Sprint Detail Card */}
            <SprintCard
              sprint={activeSprint}
              isPM={isPM}
              isArchived={isArchived}
              members={members}
              onSelectTask={(id) => setSelectedTaskId(id)}
              onComplete={() => setCompletingSprint(activeSprint)}
              onEdit={() => setEditingSprint(activeSprint)}
              onRefresh={loadData}
            />
          </div>
        ) : (
          <div className="p-8 rounded-2xl border border-dashed border-outline-variant/60 bg-surface-container-lowest text-center flex flex-col items-center justify-center gap-2">
            <span className="material-symbols-outlined text-outline text-[32px]">timer</span>
            <span className="text-xs font-semibold text-on-surface">
              {t('sprint:empty.active', 'Chưa có Sprint nào đang diễn ra')}
            </span>
            <p className="text-xs text-on-surface-variant max-w-sm">
              {t('sprint:empty.activeTip', 'Bắt đầu một Sprint trong danh sách kế hoạch để đưa công việc vào chu kỳ làm việc.')}
            </p>
            {plannedSprints.length > 0 && isPM && !isArchived && (
              <button
                type="button"
                onClick={() => handleStartSprint(plannedSprints[0].id)}
                className="mt-2 px-3.5 py-1.5 rounded-xl bg-primary/10 text-primary hover:bg-primary/20 text-xs font-semibold transition-colors flex items-center gap-1"
              >
                <span className="material-symbols-outlined text-[16px]">play_arrow</span>
                <span>{t('sprint:startSprintWithName', { name: plannedSprints[0].name, defaultValue: `Bắt đầu "${plannedSprints[0].name}"` })}</span>
              </button>
            )}
          </div>
        )}
      </section>

      {/* SECTION 2: PLANNED SPRINTS */}
      <section className="flex flex-col gap-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px] text-primary">calendar_month</span>
            <h3 className="text-sm font-bold uppercase tracking-wider text-on-surface">
              {t('sprint:sections.planned', 'Các Sprint theo kế hoạch')} ({plannedSprints.length})
            </h3>
          </div>
          <span className="text-xs text-on-surface-variant">
            {t('sprint:sections.plannedDescription', 'Chuẩn bị cho các chu kỳ tiếp theo')}
          </span>
        </div>

        {plannedSprints.length === 0 ? (
          <div className="p-6 rounded-2xl border border-dashed border-outline-variant/40 bg-surface-container-lowest text-center text-xs text-on-surface-variant">
            {t('sprint:empty.planned', 'Chưa có Sprint nào trong kế hoạch.')}{' '}
            {isPM && !isArchived && t('sprint:empty.plannedTip', 'Hãy bấm "Tạo Sprint mới" để lên kế hoạch.')}
          </div>
        ) : (
          <div className="flex flex-col gap-3">
            {plannedSprints.map((sprint) => (
              <SprintCard
                key={sprint.id}
                sprint={sprint}
                isPM={isPM}
                isArchived={isArchived}
                members={members}
                onSelectTask={(id) => setSelectedTaskId(id)}
                onStart={() => handleStartSprint(sprint.id)}
                onEdit={() => setEditingSprint(sprint)}
                onDelete={() => handleDeleteSprint(sprint)}
                onRefresh={loadData}
              />
            ))}
          </div>
        )}
      </section>

      {/* SECTION 3: PROJECT BACKLOG */}
      <section className="flex flex-col gap-4 p-6 rounded-2xl border border-outline-variant/40 bg-surface">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
          <div>
            <h3 className="text-sm font-bold uppercase tracking-wider text-on-surface flex items-center gap-2">
              <span className="material-symbols-outlined text-[18px] text-secondary">inbox</span>
              <span>{t('sprint:sections.backlog', 'Danh sách Backlog')} ({backlogTasks.length})</span>
            </h3>
            <p className="text-xs text-on-surface-variant mt-0.5">
              {t('sprint:sections.backlogDescription', 'Các công việc chưa được gán vào Sprint nào')}
            </p>
          </div>
        </div>

        {/* Quick Add Task to Backlog */}
        {!isArchived && (
          <form
            onSubmit={handleAddBacklogTask}
            className="flex flex-col sm:flex-row items-stretch sm:items-center gap-2 p-3 rounded-xl bg-surface-container-low border border-outline-variant/40"
          >
            <div className="relative flex-1">
              <span className="absolute left-3 top-2.5 text-on-surface-variant material-symbols-outlined text-[16px]">
                add
              </span>
              <input
                type="text"
                value={quickBacklogTitle}
                onChange={(e) => setQuickBacklogTitle(e.target.value)}
                placeholder={t('sprint:tasks.quickAddPlaceholder', 'Nhập tiêu đề công việc mới...')}
                className="w-full pl-9 pr-3 py-1.5 rounded-xl border border-outline-variant/50 bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/20 focus:border-primary transition-all"
              />
            </div>

            {/* Priority Selector */}
            <select
              value={quickBacklogPriority}
              onChange={(e) => setQuickBacklogPriority(e.target.value as any)}
              className="w-full sm:w-28 px-2.5 py-1.5 rounded-xl border border-outline-variant/40 bg-surface text-on-surface text-xs font-medium focus:ring-2 focus:ring-primary/20"
            >
              <option value="LOW">🟢 {t('sprint:tasks.priority.LOW', 'Thấp')}</option>
              <option value="MEDIUM">🔵 {t('sprint:tasks.priority.MEDIUM', 'T.Bình')}</option>
              <option value="HIGH">🟡 {t('sprint:tasks.priority.HIGH', 'Cao')}</option>
              <option value="URGENT">🔴 {t('sprint:tasks.priority.URGENT', 'Khẩn')}</option>
            </select>

            {/* Assignee Selector */}
            {members.length > 0 && (
              <select
                value={quickBacklogAssigneeId}
                onChange={(e) => setQuickBacklogAssigneeId(e.target.value)}
                className="w-full sm:w-36 px-2.5 py-1.5 rounded-xl border border-outline-variant/40 bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/20"
              >
                <option value="">-- {t('sprint:tasks.unassigned', 'Chưa giao')} --</option>
                {members.map((m) => {
                  const uid = m.userId || m.id;
                  return (
                    <option key={uid} value={uid}>
                      {m.fullName}
                    </option>
                  );
                })}
              </select>
            )}

            {/* Deadline Selector */}
            <input
              type="date"
              value={quickBacklogDeadline}
              onChange={(e) => setQuickBacklogDeadline(e.target.value)}
              className="w-full sm:w-32 px-2 py-1.5 rounded-xl border border-outline-variant/40 bg-surface text-on-surface text-xs"
            />

            <button
              type="submit"
              disabled={addingBacklogTask || !quickBacklogTitle.trim()}
              className="w-full sm:w-auto px-4 py-1.5 rounded-xl bg-primary text-on-primary text-xs font-semibold hover:bg-primary/90 transition-colors disabled:opacity-50 shrink-0 shadow-sm motion-press"
            >
              {addingBacklogTask ? '...' : t('common:actions.add', 'Thêm vào Backlog')}
            </button>
          </form>
        )}

        {/* Backlog Tasks List */}
        {backlogTasks.length === 0 ? (
          <div className="py-6 text-center text-xs text-on-surface-variant italic">
            {t('sprint:empty.backlog', 'Backlog đang trống. Hãy tạo thêm tác vụ mới.')}
          </div>
        ) : (
          <div className="flex flex-col gap-2 max-h-96 overflow-y-auto pr-1">
            {backlogTasks.map((task) => {
              const priorityBadge = {
                LOW: { label: t('sprint:tasks.priority.LOW', 'Thấp'), color: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300' },
                MEDIUM: { label: t('sprint:tasks.priority.MEDIUM', 'T.Bình'), color: 'bg-blue-500/10 text-blue-700 dark:text-blue-300' },
                HIGH: { label: t('sprint:tasks.priority.HIGH', 'Cao'), color: 'bg-amber-500/10 text-amber-700 dark:text-amber-300' },
                URGENT: { label: t('sprint:tasks.priority.URGENT', 'Khẩn'), color: 'bg-rose-500/10 text-rose-700 dark:text-rose-300' },
              }[task.priority] || { label: task.priority, color: 'bg-surface-container text-on-surface-variant' };

              return (
                <div
                  key={task.id}
                  onClick={() => setSelectedTaskId(task.id)}
                  className="p-3 rounded-xl border border-outline-variant/40 bg-surface-container-low flex flex-col sm:flex-row sm:items-center justify-between gap-3 hover:border-primary/40 hover:shadow-2xs transition-all cursor-pointer group"
                >
                  <div className="flex items-center gap-2.5 min-w-0 flex-1">
                    <span className="w-2 h-2 rounded-full bg-outline shrink-0" />
                    <span className="text-xs font-medium text-on-surface truncate group-hover:text-primary transition-colors">
                      {task.title}
                    </span>
                    <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold shrink-0 ${priorityBadge.color}`}>
                      {priorityBadge.label}
                    </span>
                    {task.needsReassignment && (
                      <span
                        className="px-1.5 py-0.5 rounded text-[10px] font-semibold shrink-0 bg-rose-500/15 text-rose-700 dark:text-rose-300 flex items-center gap-0.5"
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

                    {/* Move to Sprint Dropdown */}
                    {isPM && !isArchived && sprints.filter((s) => s.status !== 'COMPLETED').length > 0 && (
                      <div className="flex items-center gap-2 shrink-0">
                        <span className="text-[11px] text-on-surface-variant font-medium">{t('sprint:tasks.moveToSprint', 'Gán vào')}:</span>
                        <select
                          defaultValue=""
                          onChange={(e) => {
                            if (e.target.value) {
                              handleAssignToSprint(task.id, e.target.value);
                              e.target.value = '';
                            }
                          }}
                          className="px-2.5 py-1 rounded-lg border border-outline-variant/60 bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/20"
                        >
                          <option value="" disabled>
                            -- {t('sprint:tasks.selectSprint', 'Chọn Sprint')} --
                          </option>
                          {activeSprint && (
                            <option value={activeSprint.id}>
                              ▶ {activeSprint.name} ({t('sprint:tasks.activeRunning', 'Đang chạy')})
                            </option>
                          )}
                          {plannedSprints.map((ps) => (
                            <option key={ps.id} value={ps.id}>
                              {ps.name}
                            </option>
                          ))}
                        </select>
                      </div>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* SECTION 4: COMPLETED SPRINTS (COLLAPSIBLE) */}
      {completedSprints.length > 0 && (
        <section className="flex flex-col gap-4">
          <button
            type="button"
            onClick={() => setShowCompleted(!showCompleted)}
            className="flex items-center justify-between p-4 rounded-xl border border-outline-variant/40 bg-surface-container-low hover:bg-surface-container transition-colors text-left"
          >
            <div className="flex items-center gap-2">
              <span className="material-symbols-outlined text-[20px] text-purple-600 dark:text-purple-400">
                history
              </span>
              <span className="text-sm font-bold text-on-surface">
                {t('sprint:sections.completed', 'Sprint đã hoàn thành')} ({completedSprints.length})
              </span>
            </div>
            <span className="material-symbols-outlined text-[20px] text-on-surface-variant">
              {showCompleted ? 'expand_less' : 'expand_more'}
            </span>
          </button>

          {showCompleted && (
            <div className="flex flex-col gap-3 animate-fade-in">
              {completedSprints.map((sprint) => (
                <SprintCard
                  key={sprint.id}
                  sprint={sprint}
                  isPM={isPM}
                  isArchived={isArchived}
                  members={members}
                  onSelectTask={(id) => setSelectedTaskId(id)}
                  onRefresh={loadData}
                />
              ))}
            </div>
          )}
        </section>
      )}

      {/* MODALS */}
      {isCreateModalOpen && (
        <CreateSprintModal
          isOpen={isCreateModalOpen}
          projectId={projectId}
          onClose={() => setIsCreateModalOpen(false)}
          onSprintCreated={(newSprint: SprintDetail) => {
            setSprints((prev) => [newSprint, ...prev]);
            loadData();
          }}
        />
      )}

      {editingSprint && (
        <EditSprintModal
          isOpen={!!editingSprint}
          sprint={editingSprint}
          onClose={() => setEditingSprint(null)}
          onSprintUpdated={(updated: SprintSummary) => {
            setSprints((prev) => prev.map((s) => (s.id === updated.id ? updated : s)));
            setEditingSprint(null);
          }}
        />
      )}

      {completingSprint && (
        <CompleteSprintModal
          isOpen={!!completingSprint}
          sprint={completingSprint}
          plannedSprints={plannedSprints}
          onClose={() => setCompletingSprint(null)}
          onSprintCompleted={(completed: SprintSummary) => {
            setSprints((prev) => prev.map((s) => (s.id === completed.id ? completed : s)));
            setCompletingSprint(null);
            loadData();
          }}
        />
      )}

      {/* Task Detail Drawer/Modal (Subtasks, checklist, assignees, dependencies) */}
      {selectedTaskId && (
        <TaskDetailModal
          taskId={selectedTaskId}
          isOpen={!!selectedTaskId}
          onClose={() => setSelectedTaskId(null)}
          isPM={isPM}
          currentUserId={currentUserId || authApi.getCurrentUser()?.id || ''}
          isArchived={isArchived}
          sprints={sprints.map((s) => ({ id: s.id, name: s.name, status: s.status }))}
          members={members.map((m) => ({
            id: m.userId || m.id,
            userId: m.userId || m.id,
            fullName: m.fullName,
            email: m.email,
            avatarUrl: m.avatarUrl,
          }))}
          allProjectTasks={projectTasks}
          onTaskUpdated={loadData}
          onTaskDeleted={() => {
            setSelectedTaskId(null);
            loadData();
          }}
        />
      )}
    </div>
  );
};
