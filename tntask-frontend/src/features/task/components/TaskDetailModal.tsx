import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { taskApi } from '../api/taskApi';
import {
  Subtask,
  TaskDetail,
  TaskItem,
  TaskPriority,
  TaskStatus,
  isTaskOverdue,
  UpdateTaskPayload,
} from '../types';
import { TaskDiscussionTab } from '@/features/chat/components/TaskDiscussionTab';
import { TaskActivityHistoryTab } from '@/features/activitylog/components/TaskActivityHistoryTab';
import { canTransition } from '@/shared/utils/taskStatusTransitions';
import { taskWarningLabel } from '@/shared/utils/taskWarningLabel';
import { useConfirmDialog } from '@/shared/components/ConfirmModal';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface MemberOption {
  id: string;
  userId?: string;
  fullName: string;
  email: string;
  avatarUrl?: string | null;
}

interface SprintOption {
  id: string;
  name: string;
  status: string;
}

interface TaskDetailModalProps {
  taskId: string;
  isOpen: boolean;
  onClose: () => void;
  isPM: boolean;
  currentUserId: string;
  isArchived: boolean;
  sprints: SprintOption[];
  members: MemberOption[];
  allProjectTasks: TaskItem[];
  displayMode?: 'drawer' | 'modal';
  onTaskUpdated: () => void;
  onTaskDeleted?: () => void;
}

export const TaskDetailModal: React.FC<TaskDetailModalProps> = ({
  taskId,
  isOpen,
  onClose,
  isPM,
  currentUserId,
  isArchived,
  sprints,
  members,
  allProjectTasks,
  displayMode = 'drawer',
  onTaskUpdated,
  onTaskDeleted,
}) => {
  const { t } = useTranslation(['task', 'common', 'sprint']);
  const { confirm, ConfirmDialog } = useConfirmDialog();

  const [currentMode, setCurrentMode] = useState<'drawer' | 'modal'>(displayMode);
  const [task, setTask] = useState<TaskDetail | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [warningMsg, setWarningMsg] = useState<string | null>(null);
  const [modalTab, setModalTab] = useState<'details' | 'discussion' | 'history'>('details');

  // Edit fields
  const [isEditing, setIsEditing] = useState(false);
  const [editTitle, setEditTitle] = useState('');
  const [editDescription, setEditDescription] = useState('');
  const [editPriority, setEditPriority] = useState<TaskPriority>('MEDIUM');
  const [editDeadline, setEditDeadline] = useState('');
  const [editLabel, setEditLabel] = useState('');
  const [editSprintId, setEditSprintId] = useState<string>('');
  const [isSaving, setIsSaving] = useState(false);

  // Assignee editing mode (PM only)
  const [isEditingAssignees, setIsEditingAssignees] = useState(false);
  const [selectedAssigneeIds, setSelectedAssigneeIds] = useState<string[]>([]);
  const [isSavingAssignees, setIsSavingAssignees] = useState(false);

  // Subtask form
  const [newSubtaskTitle, setNewSubtaskTitle] = useState('');
  const [newSubtaskDeadline, setNewSubtaskDeadline] = useState('');
  const [newSubtaskAssigneeId, setNewSubtaskAssigneeId] = useState('');
  const [isAddingSubtask, setIsAddingSubtask] = useState(false);

  // Dependency selection (PM only)
  const [selectedDependencyTaskId, setSelectedDependencyTaskId] = useState('');
  const [isAddingDependency, setIsAddingDependency] = useState(false);

  const fetchTaskDetail = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await taskApi.getTaskDetail(taskId);
      setTask(data);
      setEditTitle(data.title);
      setEditDescription(data.description || '');
      setEditPriority(data.priority);
      setEditDeadline(data.deadline || '');
      setEditLabel(data.label || '');
      setEditSprintId(data.sprintId || '');

      const activeMemberUserIds = new Set(members.map((m) => m.userId || m.id));
      const validAssigneeIds = data.needsReassignment
        ? []
        : data.assignees
            .map((a) => a.userId)
            .filter((id) => activeMemberUserIds.has(id));
      setSelectedAssigneeIds(validAssigneeIds);

      if (taskWarningLabel(t, data)) {
        setWarningMsg(taskWarningLabel(t, data));
      }
    } catch (err) {
      setError(extractErrorText(err) ?? 'Không thể tải chi tiết công việc');
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen && taskId) {
      fetchTaskDetail();
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [isOpen, taskId]);

  if (!isOpen) return null;

  const isAssignee = task?.assignees.some((a) => a.userId === currentUserId) || false;
  const canEdit = !isArchived && (isPM || isAssignee);

  // Status transitions
  const handleStatusChange = async (newStatus: TaskStatus) => {
    if (!task || isArchived || (!isPM && !isAssignee)) return;

    try {
      const updated = await taskApi.updateTaskStatus(task.id, { status: newStatus });
      setTask(updated);
      if (taskWarningLabel(t, updated)) {
        setWarningMsg(taskWarningLabel(t, updated));
      } else {
        setWarningMsg(null);
      }
      onTaskUpdated();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Lỗi khi cập nhật trạng thái');
    }
  };

  // Save Task general fields
  const handleSaveGeneral = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!task || !editTitle.trim()) return;

    setIsSaving(true);
    try {
      const payload: UpdateTaskPayload = {
        title: editTitle.trim(),
        // null tường minh = xóa giá trị (backend dùng JsonNullable, #18)
        description: editDescription.trim() || null,
        deadline: editDeadline || null,
        label: editLabel.trim() || null,
      };

      if (isPM) {
        payload.priority = editPriority;
        payload.sprintId = editSprintId ? editSprintId : null;
      }

      const updated = await taskApi.updateTask(task.id, payload);
      setTask(updated);
      setIsEditing(false);
      onTaskUpdated();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Lỗi khi lưu thông tin');
    } finally {
      setIsSaving(false);
    }
  };

  // Save Assignees (PM only)
  const handleSaveAssignees = async () => {
    if (!task || !isPM) return;

    setIsSavingAssignees(true);
    try {
      const activeMemberUserIds = new Set(members.map((m) => m.userId || m.id));
      const sanitizedIds = selectedAssigneeIds.filter((id) => activeMemberUserIds.has(id));

      const updated = await taskApi.updateTaskAssignees(task.id, {
        assigneeIds: sanitizedIds,
      });
      setTask(updated);
      setSelectedAssigneeIds(updated.assignees.map((a) => a.userId));
      setIsEditingAssignees(false);
      onTaskUpdated();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Lỗi khi phân công lại');
    } finally {
      setIsSavingAssignees(false);
    }
  };

  // Delete Task (PM only)
  const handleDeleteTask = async () => {
    if (!task || !isPM) return;
    const ok = await confirm({
      title: t('task:actions.deleteTask', 'Xóa công việc'),
      description: t('task:actions.confirmDeleteTask', 'Bạn có chắc chắn muốn xóa công việc này không? Dữ liệu công việc sẽ không thể khôi phục sau khi xóa.'),
      type: 'danger',
      confirmLabel: t('common:actions.delete', 'Xóa'),
    });
    if (!ok) return;

    try {
      await taskApi.deleteTask(task.id);
      onTaskDeleted?.();
      onClose();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Lỗi khi xóa công việc');
    }
  };

  // Subtask: Toggle status
  const handleToggleSubtask = async (subtask: Subtask) => {
    if (!task || isArchived || (!isPM && !isAssignee)) return;

    const newStatus = subtask.status === 'DONE' ? 'TODO' : 'DONE';
    try {
      const updatedSubtask = await taskApi.updateSubtask(subtask.id, { status: newStatus });
      setTask((prev) => {
        if (!prev) return null;
        const newSubtasks = prev.subtasks.map((s) => (s.id === subtask.id ? updatedSubtask : s));
        const doneCount = newSubtasks.filter((s) => s.status === 'DONE').length;
        return {
          ...prev,
          subtasks: newSubtasks,
          doneSubtasks: doneCount,
        };
      });
      onTaskUpdated();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Lỗi cập nhật việc con');
    }
  };

  // Subtask: Add new
  const handleAddSubtask = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!task || !newSubtaskTitle.trim() || isArchived || (!isPM && !isAssignee)) return;

    setIsAddingSubtask(true);
    try {
      const created = await taskApi.createSubtask(task.id, {
        title: newSubtaskTitle.trim(),
        deadline: newSubtaskDeadline || undefined,
        assigneeId: newSubtaskAssigneeId || undefined,
      });

      setTask((prev) => {
        if (!prev) return null;
        const newSubtasks = [...prev.subtasks, created];
        return {
          ...prev,
          subtasks: newSubtasks,
          totalSubtasks: newSubtasks.length,
        };
      });

      setNewSubtaskTitle('');
      setNewSubtaskDeadline('');
      setNewSubtaskAssigneeId('');
      onTaskUpdated();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Lỗi khi tạo việc con');
    } finally {
      setIsAddingSubtask(false);
    }
  };

  // Subtask: Delete
  const handleDeleteSubtask = async (subtaskId: string) => {
    if (!task || isArchived || (!isPM && !isAssignee)) return;
    const ok = await confirm({
      title: t('task:subtask.deleteTitle', 'Xóa công việc con'),
      description: t('task:subtask.confirmDelete', 'Bạn có chắc chắn muốn xóa công việc con này không?'),
      type: 'danger',
      confirmLabel: t('common:actions.delete', 'Xóa'),
    });
    if (!ok) return;

    try {
      await taskApi.deleteSubtask(subtaskId);
      setTask((prev) => {
        if (!prev) return null;
        const newSubtasks = prev.subtasks.filter((s) => s.id !== subtaskId);
        const doneCount = newSubtasks.filter((s) => s.status === 'DONE').length;
        return {
          ...prev,
          subtasks: newSubtasks,
          totalSubtasks: newSubtasks.length,
          doneSubtasks: doneCount,
        };
      });
      onTaskUpdated();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Lỗi khi xóa việc con');
    }
  };

  // Dependency: Add
  const handleAddDependency = async () => {
    if (!task || !selectedDependencyTaskId || !isPM) return;

    setIsAddingDependency(true);
    try {
      await taskApi.addDependency(task.id, selectedDependencyTaskId);
      setSelectedDependencyTaskId('');
      await fetchTaskDetail();
      onTaskUpdated();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể thiết lập phụ thuộc');
    } finally {
      setIsAddingDependency(false);
    }
  };

  // Dependency: Remove
  const handleRemoveDependency = async (dependsOnTaskId: string) => {
    if (!task || !isPM) return;
    const ok = await confirm({
      title: t('task:dependency.deleteTitle', 'Xóa ràng buộc phụ thuộc'),
      description: t('task:dependency.confirmDelete', 'Bạn có chắc chắn muốn xóa ràng buộc phụ thuộc này không?'),
      type: 'danger',
      confirmLabel: t('common:actions.delete', 'Xóa'),
    });
    if (!ok) return;

    try {
      await taskApi.removeDependency(task.id, dependsOnTaskId);
      await fetchTaskDetail();
      onTaskUpdated();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Lỗi khi xóa phụ thuộc');
    }
  };

  const statusList: Array<{ value: TaskStatus; label: string; icon: string; color: string }> = [
    { value: 'TODO', label: t('task:status.todo', 'Cần làm'), icon: 'radio_button_unchecked', color: 'text-outline border-outline-variant' },
    { value: 'IN_PROGRESS', label: t('task:status.in_progress', 'Đang làm'), icon: 'timelapse', color: 'text-blue-600 dark:text-blue-400 border-blue-500/40 bg-blue-500/5' },
    { value: 'REVIEW', label: t('task:status.review', 'Đang duyệt'), icon: 'rate_review', color: 'text-amber-600 dark:text-amber-400 border-amber-500/40 bg-amber-500/5' },
    { value: 'DONE', label: t('task:status.done', 'Hoàn thành'), icon: 'check_circle', color: 'text-emerald-600 dark:text-emerald-400 border-emerald-500/40 bg-emerald-500/5' },
    { value: 'BLOCKED', label: t('task:status.blocked', 'Bị chặn'), icon: 'block', color: 'text-rose-600 dark:text-rose-400 border-rose-500/40 bg-rose-500/5' },
  ];

  const priorityBadges: Record<TaskPriority, { label: string; color: string }> = {
    LOW: { label: t('task:priority.low', 'Thấp'), color: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300' },
    MEDIUM: { label: t('task:priority.medium', 'Trung bình'), color: 'bg-blue-500/10 text-blue-700 dark:text-blue-300' },
    HIGH: { label: t('task:priority.high', 'Cao'), color: 'bg-amber-500/10 text-amber-700 dark:text-amber-300' },
    URGENT: { label: t('task:priority.urgent', 'Khẩn cấp'), color: 'bg-rose-500/10 text-rose-700 dark:text-rose-300' },
  };

  const totalSubtasks = task?.subtasks ? task.subtasks.length : 0;
  const doneSubtasks = task?.subtasks ? task.subtasks.filter((s) => s.status === 'DONE').length : 0;

  return (
    <div
      className={`fixed inset-0 z-50 bg-black/40 backdrop-blur-xs animate-fade-in ${
        currentMode === 'drawer' ? 'flex justify-end' : 'flex items-center justify-center p-3 sm:p-4'
      }`}
      onClick={onClose}
    >
      <div
        className={`bg-white dark:bg-[#1c1816] text-on-surface border border-outline-variant/30 dark:border-white/10 shadow-2xl overflow-hidden flex flex-col ${
          currentMode === 'drawer'
            ? 'w-full sm:w-[580px] lg:w-[680px] h-full border-l animate-slide-in-right'
            : 'w-full max-w-3xl rounded-2xl max-h-[92vh] animate-scale-in'
        }`}
        onClick={(e) => e.stopPropagation()}
      >
        {/* Top Header */}
        <div className="flex items-center justify-between px-6 py-3.5 border-b border-outline-variant/20 dark:border-white/10 bg-surface-container-low/50 dark:bg-white/5">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-primary text-[20px]">task_alt</span>
            <span className="text-xs font-semibold text-on-surface uppercase tracking-wider">
              {task?.sprintName ? t('task:sprintLabel', { name: task.sprintName, defaultValue: `Sprint: ${task.sprintName}` }) : t('task:filters.backlogOnly', 'Backlog')}
            </span>
          </div>

          <div className="flex items-center gap-1.5">
            {/* Mode toggle: Drawer vs Centered Modal */}
            <button
              type="button"
              onClick={() => setCurrentMode((prev) => (prev === 'drawer' ? 'modal' : 'drawer'))}
              className="p-1.5 rounded-lg text-outline hover:text-on-surface hover:bg-surface-container transition-colors hidden sm:inline-flex"
              title={currentMode === 'drawer' ? 'Mở rộng hộp thoại' : 'Thu về dạng thanh trượt bên (Inspector Sheet)'}
            >
              <span className="material-symbols-outlined text-[18px]">
                {currentMode === 'drawer' ? 'open_in_full' : 'dock_to_right'}
              </span>
            </button>

            {isPM && !isArchived && (
              <button
                type="button"
                onClick={handleDeleteTask}
                className="p-1.5 rounded-lg text-error hover:bg-error-container/20 transition-colors"
                title={t('task:actions.deleteTask', 'Xóa công việc')}
              >
                <span className="material-symbols-outlined text-[18px]">delete</span>
              </button>
            )}
            <button
              type="button"
              onClick={onClose}
              className="p-1.5 rounded-lg text-outline hover:text-on-surface hover:bg-surface-container transition-colors"
            >
              <span className="material-symbols-outlined text-[20px]">close</span>
            </button>
          </div>
        </div>

        {/* Tab Switcher */}
        {task && !isLoading && !error && (
          <div className="flex items-center gap-2 px-6 pt-2 border-b border-outline-variant/20 dark:border-white/10 bg-surface-container-low/30 dark:bg-white/5">
            <button
              type="button"
              onClick={() => setModalTab('details')}
              className={`flex items-center gap-1.5 pb-2.5 px-3 text-xs font-semibold border-b-2 transition-all ${
                modalTab === 'details'
                  ? 'border-primary text-primary'
                  : 'border-transparent text-outline hover:text-on-surface'
              }`}
            >
              <span className="material-symbols-outlined text-[16px]">description</span>
              <span>{t('task:tabs.details', 'Chi tiết')}</span>
            </button>
            <button
              type="button"
              onClick={() => setModalTab('discussion')}
              className={`flex items-center gap-1.5 pb-2.5 px-3 text-xs font-semibold border-b-2 transition-all ${
                modalTab === 'discussion'
                  ? 'border-primary text-primary'
                  : 'border-transparent text-outline hover:text-on-surface'
              }`}
            >
              <span className="material-symbols-outlined text-[16px]">forum</span>
              <span>{t('task:tabs.discussion', 'Thảo luận')}</span>
            </button>
            <button
              type="button"
              onClick={() => setModalTab('history')}
              className={`flex items-center gap-1.5 pb-2.5 px-3 text-xs font-semibold border-b-2 transition-all ${
                modalTab === 'history'
                  ? 'border-primary text-primary'
                  : 'border-transparent text-outline hover:text-on-surface'
              }`}
            >
              <span className="material-symbols-outlined text-[16px]">history</span>
              <span>{t('task:tabs.history', 'Lịch sử')}</span>
            </button>
          </div>
        )}

        {/* Loading / Error States */}
        {isLoading ? (
          <div className="flex-1 p-12 flex flex-col items-center justify-center gap-3 text-on-surface-variant bg-white dark:bg-[#1c1816]">
            <span className="material-symbols-outlined text-[32px] animate-spin text-primary">
              progress_activity
            </span>
            <span className="text-xs font-medium">{t('task:loading', 'Đang tải chi tiết công việc...')}</span>
          </div>
        ) : error || !task ? (
          <div className="flex-1 p-8 text-center text-error space-y-2 bg-white dark:bg-[#1c1816]">
            <span className="material-symbols-outlined text-[32px]">error</span>
            <p className="text-xs font-medium">{error || t('task:empty.notFound', 'Không tìm thấy công việc')}</p>
          </div>
        ) : modalTab === 'discussion' ? (
          <div className="flex-1 p-5 overflow-hidden flex flex-col bg-white dark:bg-[#1c1816]">
            <TaskDiscussionTab
              projectId={task.projectId}
              taskId={task.id}
              members={members.map((m) => ({
                id: m.userId || m.id,
                fullName: m.fullName,
                avatarUrl: m.avatarUrl,
              }))}
            />
          </div>
        ) : modalTab === 'history' ? (
          <TaskActivityHistoryTab
            projectId={task.projectId}
            taskId={task.id}
          />
        ) : (
          <div className="flex-1 overflow-y-auto p-6 space-y-6 text-xs bg-white dark:bg-[#1c1816]">
            {/* Soft Warning Banner (BR-TASK-03, BR-TASK-04) */}
            {warningMsg && (
              <div className="p-3 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-700 dark:text-amber-300 flex items-start gap-2 animate-fade-in">
                <span className="material-symbols-outlined text-[18px] shrink-0 mt-0.5">warning</span>
                <span className="font-medium text-xs leading-relaxed">{warningMsg}</span>
              </div>
            )}

            {/* Reassignment Warning Banner (BR-TASK-02, BR-PRJ-05) */}
            {task.needsReassignment && (
              <div className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-700 dark:text-rose-300 flex items-start justify-between gap-3 animate-fade-in">
                <div className="flex items-start gap-2">
                  <span className="material-symbols-outlined text-[18px] shrink-0 mt-0.5">person_alert</span>
                  <div className="space-y-0.5">
                    <p className="font-semibold text-xs">{t('task:warnings.needsReassignment')}</p>
                    <p className="text-[11px] opacity-90">
                      {t('task:warnings.assigneeRemoved', 'Người thực hiện trước đây đã rời khỏi dự án.')}
                    </p>
                  </div>
                </div>
                {isPM && !isArchived && (
                  <button
                    type="button"
                    onClick={() => {
                      const activeMemberUserIds = new Set(members.map((m) => m.userId || m.id));
                      setSelectedAssigneeIds((prev) => prev.filter((id) => activeMemberUserIds.has(id)));
                      setIsEditingAssignees(true);
                    }}
                    className="px-2.5 py-1 rounded-lg bg-rose-600 text-white font-medium text-[11px] shrink-0 hover:bg-rose-700 transition-colors"
                  >
                    {t('task:actions.reassignNow', 'Phân công lại ngay')}
                  </button>
                )}
              </div>
            )}

            {/* Overdue Warning */}
            {isTaskOverdue(task) && (
              <div className="p-2.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-600 dark:text-rose-400 flex items-center gap-2">
                <span className="material-symbols-outlined text-[16px]">alarm</span>
                <span className="font-medium text-xs">{t('task:warnings.overdue')}</span>
              </div>
            )}

            {/* Status Switcher (Kanban quick switch) */}
            <div className="space-y-1.5">
              <label className="font-semibold text-on-surface">
                {t('task:fields.status', 'Trạng thái')}
              </label>
              <div className="grid grid-cols-2 sm:grid-cols-5 gap-1.5">
                {statusList.map((st) => {
                  const isActive = task.status === st.value;
                  return (
                    <button
                      key={st.value}
                      type="button"
                      disabled={isArchived || (!isPM && !isAssignee) || !canTransition(task.status, st.value)}
                      onClick={() => handleStatusChange(st.value)}
                      className={`flex items-center justify-center gap-1.5 py-2 px-2.5 rounded-xl border text-xs font-semibold transition-all motion-press ${
                        isActive
                          ? `${st.color} shadow-xs ring-1 ring-primary/30`
                          : 'border-outline-variant/40 bg-surface text-on-surface-variant hover:bg-surface-container'
                      } ${!canEdit ? 'opacity-60 cursor-not-allowed' : ''} disabled:opacity-40 disabled:cursor-not-allowed`}
                    >
                      <span className="material-symbols-outlined text-[16px]">{st.icon}</span>
                      <span>{st.label}</span>
                    </button>
                  );
                })}
              </div>
            </div>

            {/* General Info / Editing Mode */}
            {isEditing ? (
              <form onSubmit={handleSaveGeneral} className="p-4 rounded-xl border border-primary/20 bg-surface-container-low/40 space-y-3">
                <div>
                  <label className="block font-medium text-on-surface mb-1">
                    {t('task:fields.title', 'Tiêu đề')} <span className="text-error">*</span>
                  </label>
                  <input
                    type="text"
                    required
                    value={editTitle}
                    onChange={(e) => setEditTitle(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/40"
                  />
                </div>

                <div>
                  <label className="block font-medium text-on-surface mb-1">
                    {t('task:fields.description', 'Mô tả chi tiết')}
                  </label>
                  <textarea
                    rows={3}
                    value={editDescription}
                    onChange={(e) => setEditDescription(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/40 resize-none"
                  />
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className="block font-medium text-on-surface mb-1">
                      {t('task:fields.deadline', 'Hạn hoàn thành')}
                    </label>
                    <input
                      type="date"
                      value={editDeadline}
                      onChange={(e) => setEditDeadline(e.target.value)}
                      className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs"
                    />
                  </div>

                  <div>
                    <label className="block font-medium text-on-surface mb-1">
                      {t('task:fields.label', 'Nhãn (Label)')}
                    </label>
                    <input
                      type="text"
                      value={editLabel}
                      onChange={(e) => setEditLabel(e.target.value)}
                      className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs"
                    />
                  </div>
                </div>

                {isPM && (
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-1">
                    <div>
                      <label className="block font-medium text-on-surface mb-1">
                        {t('task:fields.priority', 'Mức độ ưu tiên')} (PM)
                      </label>
                      <select
                        value={editPriority}
                        onChange={(e) => setEditPriority(e.target.value as TaskPriority)}
                        className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs"
                      >
                        <option value="LOW">{t('task:priority.low', 'Thấp')}</option>
                        <option value="MEDIUM">{t('task:priority.medium', 'Trung bình')}</option>
                        <option value="HIGH">{t('task:priority.high', 'Cao')}</option>
                        <option value="URGENT">{t('task:priority.urgent', 'Khẩn cấp')}</option>
                      </select>
                    </div>

                    <div>
                      <label className="block font-medium text-on-surface mb-1">
                        {t('task:fields.sprint', 'Sprint')} (PM)
                      </label>
                      <select
                        value={editSprintId}
                        onChange={(e) => setEditSprintId(e.target.value)}
                        className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs"
                      >
                        <option value="">{t('task:filters.backlogOnly', 'Backlog')}</option>
                        {sprints
                          .filter((s) => s.status !== 'COMPLETED' || s.id === task.sprintId)
                          .map((s) => (
                            <option key={s.id} value={s.id}>
                              {s.name} ({s.status})
                            </option>
                          ))}
                      </select>
                    </div>
                  </div>
                )}

                <div className="flex items-center justify-end gap-2 pt-2">
                  <button
                    type="button"
                    onClick={() => setIsEditing(false)}
                    className="px-3 py-1.5 rounded-lg bg-surface-container-high text-on-surface font-medium hover:bg-surface-container-highest transition-colors"
                  >
                    {t('common:actions.cancel', 'Hủy')}
                  </button>
                  <button
                    type="submit"
                    disabled={isSaving}
                    className="px-4 py-1.5 rounded-lg bg-primary text-on-primary font-medium hover:bg-primary/90 transition-colors flex items-center gap-1 shadow-sm"
                  >
                    {isSaving && <span className="material-symbols-outlined text-[14px] animate-spin">progress_activity</span>}
                    <span>{t('task:actions.saveChanges', 'Lưu thay đổi')}</span>
                  </button>
                </div>
              </form>
            ) : (
              <div className="space-y-3">
                <div className="flex items-start justify-between gap-4">
                  <div className="space-y-1">
                    <div className="flex items-center gap-2 flex-wrap">
                      <span className={`px-2 py-0.5 rounded-md font-semibold text-[11px] ${priorityBadges[task.priority].color}`}>
                        {priorityBadges[task.priority].label}
                      </span>
                      {task.label && (
                        <span className="px-2 py-0.5 rounded-md font-medium text-[11px] bg-surface-container-high text-on-surface-variant">
                          #{task.label}
                        </span>
                      )}
                      {task.deadline && (
                        <span className="inline-flex items-center gap-1 text-[11px] text-on-surface-variant">
                          <span className="material-symbols-outlined text-[14px]">calendar_today</span>
                          <span>{t('task:fields.deadline', 'Hạn')}: {task.deadline}</span>
                        </span>
                      )}
                    </div>
                    <h2 className="text-base font-semibold text-on-surface leading-snug">
                      {task.title}
                    </h2>
                  </div>

                  {canEdit && (
                    <button
                      type="button"
                      onClick={() => setIsEditing(true)}
                      className="px-3 py-1.5 rounded-xl border border-outline-variant/60 bg-surface-container-low hover:bg-surface-container text-on-surface font-medium text-xs flex items-center gap-1 shrink-0 motion-press"
                    >
                      <span className="material-symbols-outlined text-[16px]">edit</span>
                      <span>{t('task:actions.editTask', 'Sửa')}</span>
                    </button>
                  )}
                </div>

                {task.description ? (
                  <p className="text-xs text-on-surface-variant leading-relaxed whitespace-pre-wrap bg-surface-container-low/30 p-3 rounded-xl border border-outline-variant/20">
                    {task.description}
                  </p>
                ) : (
                  <p className="text-xs text-outline italic">
                    {t('task:fields.noDescription', 'Chưa có mô tả chi tiết cho công việc này.')}
                  </p>
                )}
              </div>
            )}

            {/* Assignees Section */}
            <div className="p-4 rounded-2xl border border-outline-variant/30 bg-surface-container-low/20 space-y-2">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <span className="material-symbols-outlined text-[18px] text-secondary">group</span>
                  <span className="font-semibold text-on-surface">
                    {t('task:fields.assignees', 'Người thực hiện')} ({task.assignees.length})
                  </span>
                </div>

                {isPM && !isArchived && !isEditingAssignees && (
                  <button
                    type="button"
                    onClick={() => setIsEditingAssignees(true)}
                    className="text-primary hover:underline font-medium text-xs flex items-center gap-0.5"
                  >
                    <span className="material-symbols-outlined text-[14px]">edit</span>
                    <span>{t('task:actions.assignMember', 'Gán thành viên')}</span>
                  </button>
                )}
              </div>

              {isEditingAssignees ? (
                <div className="space-y-2 pt-2">
                  <div className="max-h-40 overflow-y-auto p-2 rounded-xl border border-outline-variant/60 bg-surface space-y-1">
                    {members.map((m) => {
                      const memberUserId = m.userId || m.id;
                      const isSelected = selectedAssigneeIds.includes(memberUserId);
                      return (
                        <button
                          key={m.id}
                          type="button"
                          onClick={() =>
                            setSelectedAssigneeIds((prev) =>
                              prev.includes(memberUserId)
                                ? prev.filter((id) => id !== memberUserId)
                                : [...prev, memberUserId]
                            )
                          }
                          className={`w-full flex items-center justify-between p-2 rounded-lg text-left transition-colors ${
                            isSelected ? 'bg-primary/10 text-primary font-medium' : 'hover:bg-surface-container'
                          }`}
                        >
                          <div className="flex items-center gap-2">
                            <div className="w-6 h-6 rounded-full bg-primary/15 text-primary text-[10px] font-semibold flex items-center justify-center overflow-hidden">
                              {m.avatarUrl ? (
                                <img src={m.avatarUrl} alt={m.fullName} className="w-full h-full object-cover" />
                              ) : (
                                m.fullName.charAt(0).toUpperCase()
                              )}
                            </div>
                            <span>{m.fullName}</span>
                          </div>
                          <span className="material-symbols-outlined text-[16px]">
                            {isSelected ? 'check_box' : 'check_box_outline_blank'}
                          </span>
                        </button>
                      );
                    })}
                  </div>

                  <div className="flex items-center justify-end gap-2">
                    <button
                      type="button"
                      onClick={() => setIsEditingAssignees(false)}
                      className="px-3 py-1 rounded-lg bg-surface-container-high text-on-surface font-medium"
                    >
                      {t('common:actions.cancel', 'Hủy')}
                    </button>
                    <button
                      type="button"
                      disabled={isSavingAssignees}
                      onClick={handleSaveAssignees}
                      className="px-4 py-1 rounded-lg bg-primary text-on-primary font-medium hover:bg-primary/90 flex items-center gap-1 shadow-sm"
                    >
                      {isSavingAssignees && (
                        <span className="material-symbols-outlined text-[14px] animate-spin">progress_activity</span>
                      )}
                      <span>{t('task:actions.saveAssignees', 'Lưu phân công')}</span>
                    </button>
                  </div>
                </div>
              ) : task.needsReassignment || task.assignees.length === 0 ? (
                <p className="text-outline italic text-[11px]">{t('task:fields.noAssignee', 'Chưa có người nhận việc')}</p>
              ) : (
                <div className="flex flex-wrap gap-2 pt-1">
                  {task.assignees.map((assignee) => (
                    <div
                      key={assignee.userId}
                      className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-surface border border-outline-variant/40 shadow-2xs"
                    >
                      <div className="w-5 h-5 rounded-full bg-primary/20 text-primary font-semibold text-[10px] flex items-center justify-center overflow-hidden">
                        {assignee.avatarUrl ? (
                          <img src={assignee.avatarUrl} alt={assignee.fullName} className="w-full h-full object-cover" />
                        ) : (
                          assignee.fullName.charAt(0).toUpperCase()
                        )}
                      </div>
                      <span className="font-medium text-on-surface text-xs">{assignee.fullName}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* Subtasks Section (FR-SUBTASK-01 -> 05, BR-TASK-05) */}
            <div className="p-4 rounded-2xl border border-outline-variant/30 bg-surface-container-low/20 space-y-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <span className="material-symbols-outlined text-[18px] text-primary">checklist</span>
                  <span className="font-semibold text-on-surface">
                    {t('task:subtask.title', 'Công việc con')} ({doneSubtasks}/{totalSubtasks})
                  </span>
                </div>
                {totalSubtasks > 0 && (
                  <span className="text-[11px] font-medium text-secondary">
                    {Math.round((doneSubtasks / totalSubtasks) * 100)}% {t('task:subtask.completed', 'hoàn thành')}
                  </span>
                )}
              </div>

              {/* Progress bar */}
              {totalSubtasks > 0 && (
                <div className="w-full bg-surface-container-high h-1.5 rounded-full overflow-hidden">
                  <div
                    className="bg-primary h-full rounded-full transition-all duration-300"
                    style={{
                      width: `${(doneSubtasks / totalSubtasks) * 100}%`,
                    }}
                  />
                </div>
              )}

              {/* Subtask list */}
              <div className="space-y-1.5">
                {task.subtasks.map((st) => {
                  const isDone = st.status === 'DONE';
                  return (
                    <div
                      key={st.id}
                      className="flex items-center justify-between p-2 rounded-xl bg-surface border border-outline-variant/30 hover:border-outline-variant transition-colors group"
                    >
                      <div className="flex items-center gap-2.5 min-w-0 flex-1">
                        <button
                          type="button"
                          disabled={!canEdit}
                          onClick={() => handleToggleSubtask(st)}
                          className={`text-outline hover:text-primary transition-colors ${
                            !canEdit ? 'cursor-not-allowed opacity-60' : ''
                          }`}
                        >
                          <span
                            className={`material-symbols-outlined text-[18px] ${
                              isDone ? 'text-emerald-600 dark:text-emerald-400' : ''
                            }`}
                          >
                            {isDone ? 'check_box' : 'check_box_outline_blank'}
                          </span>
                        </button>
                        <span
                          className={`truncate text-xs ${
                            isDone ? 'line-through text-outline' : 'text-on-surface font-medium'
                          }`}
                        >
                          {st.title}
                        </span>
                      </div>

                      <div className="flex items-center gap-2 shrink-0">
                        {st.deadline && (
                          <span className="text-[10px] text-on-surface-variant flex items-center gap-0.5">
                            <span className="material-symbols-outlined text-[12px]">calendar_today</span>
                            <span>{st.deadline}</span>
                          </span>
                        )}
                        {st.assignee && (
                          <span className="text-[10px] px-2 py-0.5 rounded-full bg-surface-container font-medium text-on-surface-variant">
                            {st.assignee.fullName}
                          </span>
                        )}
                        {canEdit && (
                          <button
                            type="button"
                            onClick={() => handleDeleteSubtask(st.id)}
                            className="text-outline hover:text-error opacity-0 group-hover:opacity-100 transition-opacity p-0.5"
                          >
                            <span className="material-symbols-outlined text-[16px]">close</span>
                          </button>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>

              {/* Add subtask input */}
              {canEdit && (
                <form onSubmit={handleAddSubtask} className="pt-2 flex flex-col sm:flex-row items-center gap-2">
                  <input
                    type="text"
                    required
                    value={newSubtaskTitle}
                    onChange={(e) => setNewSubtaskTitle(e.target.value)}
                    placeholder={t('task:subtask.addPlaceholder', 'Nhập tên việc con cần làm...')}
                    className="flex-1 w-full px-3 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/40"
                  />
                  <input
                    type="date"
                    value={newSubtaskDeadline}
                    onChange={(e) => setNewSubtaskDeadline(e.target.value)}
                    className="w-full sm:w-36 px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs"
                  />
                  <select
                    value={newSubtaskAssigneeId}
                    onChange={(e) => setNewSubtaskAssigneeId(e.target.value)}
                    className="w-full sm:w-36 px-2 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs"
                  >
                    <option value="">{t('task:subtask.assignee', 'Gán người')}</option>
                    {members.map((m) => (
                      <option key={m.id} value={m.userId || m.id}>
                        {m.fullName}
                      </option>
                    ))}
                  </select>
                  <button
                    type="submit"
                    disabled={isAddingSubtask}
                    className="w-full sm:w-auto px-4 py-1.5 rounded-xl bg-primary text-on-primary font-medium hover:bg-primary/90 transition-colors flex items-center justify-center gap-1 shrink-0 shadow-sm"
                  >
                    {isAddingSubtask ? (
                      <span className="material-symbols-outlined text-[14px] animate-spin">progress_activity</span>
                    ) : (
                      <span className="material-symbols-outlined text-[16px]">add</span>
                    )}
                    <span>{t('common:actions.add', 'Thêm')}</span>
                  </button>
                </form>
              )}

              <p className="text-[10px] text-outline italic">
                {t('task:subtask.maxLevelNote', 'Hệ thống hỗ trợ phân cấp tối đa 2 tầng: Công việc cha → Việc con.')}
              </p>
            </div>

            {/* Task Dependencies Section (FR-TASK-09, BR-TASK-02, BR-TASK-04) */}
            <div className="p-4 rounded-2xl border border-outline-variant/30 bg-surface-container-low/20 space-y-3">
              <div className="flex items-center gap-2">
                <span className="material-symbols-outlined text-[18px] text-amber-600 dark:text-amber-400">link</span>
                <span className="font-semibold text-on-surface">
                  {t('task:dependency.title', 'Ràng buộc phụ thuộc')}
                </span>
              </div>

              {/* Tasks this task depends on */}
              <div className="space-y-1.5">
                <div className="font-medium text-xs text-on-surface-variant">
                  {t('task:dependency.dependsOn', 'Cần hoàn thành trước')} ({task.dependencies.length}):
                </div>
                {task.dependencies.length === 0 ? (
                  <p className="text-outline text-[11px] italic">
                    {t('task:dependency.noDependencies', 'Không phụ thuộc vào công việc nào.')}
                  </p>
                ) : (
                  <div className="space-y-1">
                    {task.dependencies.map((dep) => {
                      const isDepDone = dep.dependsOnTaskStatus === 'DONE';
                      return (
                        <div
                          key={dep.dependsOnTaskId}
                          className="flex items-center justify-between p-2 rounded-xl bg-surface border border-outline-variant/30 text-xs"
                        >
                          <div className="flex items-center gap-2 min-w-0">
                            <span
                              className={`material-symbols-outlined text-[16px] ${
                                isDepDone ? 'text-emerald-500' : 'text-amber-500'
                              }`}
                            >
                              {isDepDone ? 'check_circle' : 'pending'}
                            </span>
                            <span className="truncate font-medium text-on-surface">
                              {dep.dependsOnTaskTitle}
                            </span>
                          </div>

                          <div className="flex items-center gap-2 shrink-0">
                            <span
                              className={`text-[10px] px-2 py-0.5 rounded-full font-medium ${
                                isDepDone
                                  ? 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300'
                                  : 'bg-amber-500/10 text-amber-700 dark:text-amber-300'
                              }`}
                            >
                              {dep.dependsOnTaskStatus}
                            </span>
                            {isPM && !isArchived && (
                              <button
                                type="button"
                                onClick={() => handleRemoveDependency(dep.dependsOnTaskId)}
                                className="text-outline hover:text-error p-0.5"
                                title={t('task:dependency.remove', 'Xóa phụ thuộc')}
                              >
                                <span className="material-symbols-outlined text-[16px]">close</span>
                              </button>
                            )}
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>

              {/* Tasks that depend on this task */}
              {task.dependents.length > 0 && (
                <div className="space-y-1.5 pt-2 border-t border-outline-variant/20">
                  <div className="font-medium text-xs text-on-surface-variant">
                    {t('task:dependency.dependedBy', 'Đang chờ công việc này hoàn thành')} ({task.dependents.length}):
                  </div>
                  <div className="space-y-1">
                    {task.dependents.map((dep) => (
                      <div
                        key={dep.taskId}
                        className="flex items-center justify-between p-2 rounded-xl bg-surface border border-outline-variant/30 text-xs"
                      >
                        <span className="truncate font-medium text-on-surface">{dep.dependsOnTaskTitle}</span>
                        <span className="text-[10px] px-2 py-0.5 rounded-full font-medium bg-surface-container text-on-surface-variant">
                          {dep.dependsOnTaskStatus}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Add Dependency (PM only) */}
              {isPM && !isArchived && (
                <div className="pt-2 flex items-center gap-2">
                  <select
                    value={selectedDependencyTaskId}
                    onChange={(e) => setSelectedDependencyTaskId(e.target.value)}
                    className="flex-1 px-3 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs"
                  >
                    <option value="">{t('task:dependency.selectTask', 'Chọn công việc cần xong trước...')}</option>
                    {allProjectTasks
                      .filter((t) => t.id !== task.id && !task.dependencies.some((d) => d.dependsOnTaskId === t.id))
                      .map((t) => (
                        <option key={t.id} value={t.id}>
                          {t.title} ({t.status})
                        </option>
                      ))}
                  </select>
                  <button
                    type="button"
                    disabled={!selectedDependencyTaskId || isAddingDependency}
                    onClick={handleAddDependency}
                    className="px-3.5 py-1.5 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface font-medium text-xs flex items-center gap-1 shrink-0 disabled:opacity-40"
                  >
                    {isAddingDependency ? (
                      <span className="material-symbols-outlined text-[14px] animate-spin">progress_activity</span>
                    ) : (
                      <span className="material-symbols-outlined text-[16px]">add_link</span>
                    )}
                    <span>{t('task:dependency.addBtn', 'Thêm phụ thuộc')}</span>
                  </button>
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      {/* Confirmation Dialog */}
      <ConfirmDialog />
    </div>
  );
};
