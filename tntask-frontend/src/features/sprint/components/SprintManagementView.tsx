import React, { useCallback, useEffect, useState, useMemo } from 'react';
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
import { useConfirmDialog } from '@/shared/components/ConfirmModal';
import { extractErrorText } from '@/shared/utils/uiMessage';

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
  const { confirm, ConfirmDialog } = useConfirmDialog();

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
  const [backlogSearchQuery, setBacklogSearchQuery] = useState('');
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
    } catch (err) {
      setError(extractErrorText(err) ?? 'Không thể tải dữ liệu Sprint');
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

  // Filtered backlog tasks based on search
  const filteredBacklogTasks = useMemo(() => {
    if (!backlogSearchQuery.trim()) return backlogTasks;
    const q = backlogSearchQuery.toLowerCase();
    return backlogTasks.filter((t) => t.title.toLowerCase().includes(q));
  }, [backlogTasks, backlogSearchQuery]);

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
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể bắt đầu Sprint');
    }
  };

  // Handle Delete Sprint (FR-SPR-07)
  const handleDeleteSprint = async (sprint: SprintSummary) => {
    const ok = await confirm({
      title: t('sprint:deleteSprint', 'Xóa Sprint'),
      description: t('sprint:deleteSprintConfirm', {
        name: sprint.name,
        defaultValue: `Bạn có chắc muốn xóa Sprint "${sprint.name}"? Các công việc sẽ được đưa về Backlog.`,
      }),
      type: 'danger',
      confirmLabel: t('common:actions.delete', 'Xóa'),
    });
    if (!ok) return;

    try {
      await sprintApi.deleteSprint(sprint.id);
      loadData();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể xóa Sprint');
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
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể tạo task trong Backlog');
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
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể gán Task vào Sprint');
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

      {/* Split Workstation Layout (65% Sprints : 35% Backlog Staging Area) */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Left Workstation: Active, Planned, & Completed Sprints (lg:col-span-8) */}
        <div className="lg:col-span-8 flex flex-col gap-6">
          {/* SECTION 1: ACTIVE SPRINT */}
          <section className="flex flex-col gap-3.5">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse" />
                <h3 className="text-sm font-bold uppercase tracking-wider text-on-surface">
                  {t('sprint:sections.active', 'Sprint đang diễn ra')}
                </h3>
              </div>
              <span className="text-xs text-on-surface-variant">
                {t('sprint:sections.activeDescription', 'Chu kỳ làm việc hiện tại')}
              </span>
            </div>

            {activeSprint ? (
              <div className="flex flex-col gap-4">
                {/* Realtime Progress Tracking Card (FR-SPR-08) */}
                <SprintProgressCard sprintId={activeSprint.id} projectId={projectId} onRefresh={loadData} />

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
                    className="mt-2 px-3.5 py-1.5 rounded-xl bg-primary/10 text-primary hover:bg-primary/20 text-xs font-semibold transition-colors flex items-center gap-1 motion-press"
                  >
                    <span className="material-symbols-outlined text-[16px]">play_arrow</span>
                    <span>{t('sprint:startSprintWithName', { name: plannedSprints[0].name, defaultValue: `Bắt đầu "${plannedSprints[0].name}"` })}</span>
                  </button>
                )}
              </div>
            )}
          </section>

          {/* SECTION 2: PLANNED SPRINTS */}
          <section className="flex flex-col gap-3.5">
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

          {/* SECTION 3: COMPLETED SPRINTS (COLLAPSIBLE) */}
          {completedSprints.length > 0 && (
            <section className="flex flex-col gap-3.5">
              <button
                type="button"
                onClick={() => setShowCompleted(!showCompleted)}
                className="flex items-center justify-between p-4 rounded-xl border border-outline-variant/40 bg-surface-container-low hover:bg-surface-container transition-colors text-left cursor-pointer"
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
        </div>

        {/* Right Workstation: Backlog Staging Area (lg:col-span-4, Sticky) */}
        <div className="lg:col-span-4 lg:sticky lg:top-16 flex flex-col gap-4">
          <section className="p-4 sm:p-5 rounded-2xl border border-outline-variant/50 bg-surface shadow-xs flex flex-col gap-3.5">
            {/* Backlog Header */}
            <div className="flex items-center justify-between pb-2 border-b border-outline-variant/30">
              <div className="flex items-center gap-2">
                <span className="material-symbols-outlined text-[18px] text-secondary">inbox</span>
                <h3 className="text-sm font-bold uppercase tracking-wider text-on-surface">
                  {t('sprint:sections.backlog', 'Backlog')}
                </h3>
              </div>
              <span className="text-xs font-bold px-2 py-0.5 rounded-full bg-secondary-container/40 text-secondary">
                {backlogTasks.length} {t('common:tasks', 'tác vụ')}
              </span>
            </div>

            {/* Backlog Search Filter */}
            <div className="relative">
              <span className="material-symbols-outlined text-[15px] text-outline absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none">
                search
              </span>
              <input
                type="text"
                value={backlogSearchQuery}
                onChange={(e) => setBacklogSearchQuery(e.target.value)}
                placeholder={t('sprint:tasks.searchBacklog', 'Tìm việc trong Backlog...')}
                className="w-full pl-8 pr-7 py-1.5 rounded-xl border border-outline-variant/50 bg-surface-container-low/40 text-on-surface text-xs placeholder:text-outline/70 focus:ring-2 focus:ring-primary/20"
              />
              {backlogSearchQuery && (
                <button
                  type="button"
                  onClick={() => setBacklogSearchQuery('')}
                  className="absolute right-2 top-1/2 -translate-y-1/2 text-outline hover:text-on-surface p-0.5"
                >
                  <span className="material-symbols-outlined text-[13px]">close</span>
                </button>
              )}
            </div>

            {/* Quick Add Task to Backlog Form */}
            {!isArchived && (
              <form
                onSubmit={handleAddBacklogTask}
                className="p-3 rounded-xl bg-surface-container-low/50 border border-outline-variant/40 flex flex-col gap-2"
              >
                <div className="relative">
                  <input
                    type="text"
                    value={quickBacklogTitle}
                    onChange={(e) => setQuickBacklogTitle(e.target.value)}
                    placeholder={t('sprint:tasks.quickAddPlaceholder', 'Nhập tiêu đề công việc mới...')}
                    className="w-full px-3 py-1.5 rounded-lg border border-outline-variant/50 bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/20"
                  />
                </div>

                <div className="grid grid-cols-2 gap-2">
                  {/* Priority */}
                  <select
                    value={quickBacklogPriority}
                    onChange={(e) => setQuickBacklogPriority(e.target.value as typeof quickBacklogPriority)}
                    className="px-2 py-1 rounded-lg border border-outline-variant/40 bg-surface text-on-surface text-[11px] font-medium"
                  >
                    <option value="LOW">🟢 {t('sprint:tasks.priority.LOW', 'Thấp')}</option>
                    <option value="MEDIUM">🔵 {t('sprint:tasks.priority.MEDIUM', 'T.Bình')}</option>
                    <option value="HIGH">🟡 {t('sprint:tasks.priority.HIGH', 'Cao')}</option>
                    <option value="URGENT">🔴 {t('sprint:tasks.priority.URGENT', 'Khẩn')}</option>
                  </select>

                  {/* Deadline */}
                  <input
                    type="date"
                    value={quickBacklogDeadline}
                    onChange={(e) => setQuickBacklogDeadline(e.target.value)}
                    className="px-2 py-1 rounded-lg border border-outline-variant/40 bg-surface text-on-surface text-[11px]"
                  />
                </div>

                {/* Assignee & Submit */}
                <div className="flex items-center gap-2">
                  {members.length > 0 && (
                    <select
                      value={quickBacklogAssigneeId}
                      onChange={(e) => setQuickBacklogAssigneeId(e.target.value)}
                      className="flex-1 px-2 py-1 rounded-lg border border-outline-variant/40 bg-surface text-on-surface text-[11px]"
                    >
                      <option value="">{t('sprint:tasks.unassigned', 'Chưa giao')}</option>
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

                  <button
                    type="submit"
                    disabled={addingBacklogTask || !quickBacklogTitle.trim()}
                    className="px-3 py-1 rounded-lg bg-primary text-on-primary text-[11px] font-semibold hover:bg-primary/90 transition-colors disabled:opacity-50 shrink-0 shadow-2xs motion-press"
                  >
                    {addingBacklogTask ? '...' : t('common:actions.add', '+ Thêm')}
                  </button>
                </div>
              </form>
            )}

            {/* Backlog Tasks List (Scrollable) */}
            <div className="flex flex-col gap-2 max-h-[calc(100vh-320px)] overflow-y-auto pr-1">
              {filteredBacklogTasks.length === 0 ? (
                <div className="py-8 text-center text-xs text-outline/80 italic">
                  {backlogSearchQuery
                    ? t('sprint:empty.searchNoMatch', 'Không tìm thấy tác vụ phù hợp')
                    : t('sprint:empty.backlog', 'Backlog đang trống. Hãy tạo thêm tác vụ mới.')}
                </div>
              ) : (
                filteredBacklogTasks.map((task) => {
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
                      className="p-3 rounded-xl border border-outline-variant/40 bg-surface-container-low/40 hover:bg-surface hover:border-primary/40 hover:shadow-2xs transition-all cursor-pointer group flex flex-col gap-2"
                    >
                      <div className="flex items-start justify-between gap-2">
                        <span className="text-xs font-semibold text-on-surface line-clamp-2 leading-relaxed group-hover:text-primary transition-colors flex-1">
                          {task.title}
                        </span>
                        <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold shrink-0 ${priorityBadge.color}`}>
                          {priorityBadge.label}
                        </span>
                      </div>

                      {task.needsReassignment && (
                        <span
                          className="px-1.5 py-0.5 rounded text-[10px] font-semibold bg-rose-500/15 text-rose-700 dark:text-rose-300 flex items-center gap-1 self-start"
                          title={t('task:warnings.needsReassignment', 'Người thực hiện trước đây đã rời dự án. Cần phân công lại!')}
                        >
                          <span className="material-symbols-outlined text-[12px]">person_alert</span>
                          <span>{t('task:warnings.needsReassignmentBadge', 'Cần gán lại')}</span>
                        </span>
                      )}

                      <div className="flex items-center justify-between pt-1 border-t border-outline-variant/30 text-[11px]" onClick={(e) => e.stopPropagation()}>
                        <div className="flex items-center gap-2">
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
                            <span className="text-[10px] text-outline/70 italic">
                              {t('task:fields.noAssignee', 'Chưa gán')}
                            </span>
                          )}

                          {task.deadline && (
                            <span className="text-[10px] text-on-surface-variant flex items-center gap-0.5">
                              <span className="material-symbols-outlined text-[12px]">calendar_today</span>
                              <span>{task.deadline}</span>
                            </span>
                          )}
                        </div>

                        {/* Move to Sprint Quick Dropdown */}
                        {isPM && !isArchived && sprints.filter((s) => s.status !== 'COMPLETED').length > 0 && (
                          <select
                            defaultValue=""
                            onChange={(e) => {
                              if (e.target.value) {
                                handleAssignToSprint(task.id, e.target.value);
                                e.target.value = '';
                              }
                            }}
                            className="px-2 py-0.5 rounded-md border border-outline-variant/60 bg-surface text-on-surface text-[10px] focus:ring-1 focus:ring-primary/30"
                          >
                            <option value="" disabled>
                              + {t('sprint:tasks.moveToSprint', 'Gán Sprint')}
                            </option>
                            {activeSprint && (
                              <option value={activeSprint.id}>
                                ▶ {activeSprint.name}
                              </option>
                            )}
                            {plannedSprints.map((ps) => (
                              <option key={ps.id} value={ps.id}>
                                {ps.name}
                              </option>
                            ))}
                          </select>
                        )}
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          </section>
        </div>
      </div>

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
          displayMode="drawer"
          isPM={isPM}
          currentUserId={currentUserId || authApi.getStoredUser()?.id || ''}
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

      {/* Confirmation Dialog */}
      <ConfirmDialog />
    </div>
  );
};
