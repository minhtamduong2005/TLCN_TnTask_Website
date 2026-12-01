import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { taskApi } from '../api/taskApi';
import { TaskDetail, TaskPriority } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface MemberOption {
  id: string;
  fullName: string;
  email: string;
  avatarUrl?: string | null;
}

interface SprintOption {
  id: string;
  name: string;
  status: string;
}

interface CreateTaskModalProps {
  isOpen: boolean;
  onClose: () => void;
  projectId: string;
  sprints: SprintOption[];
  members: MemberOption[];
  isPM: boolean;
  currentUserId: string;
  defaultSprintId?: string | null;
  defaultDeadline?: string | null;
  onTaskCreated: (createdTask: TaskDetail) => void;
}

export const CreateTaskModal: React.FC<CreateTaskModalProps> = ({
  isOpen,
  onClose,
  projectId,
  sprints,
  members,
  isPM,
  currentUserId,
  defaultSprintId,
  defaultDeadline,
  onTaskCreated,
}) => {
  const { t } = useTranslation(['task', 'common']);

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [sprintId, setSprintId] = useState<string>(defaultSprintId || '');
  const [priority, setPriority] = useState<TaskPriority>('MEDIUM');
  const [deadline, setDeadline] = useState(defaultDeadline || '');
  const [label, setLabel] = useState('');
  const [selectedAssigneeIds, setSelectedAssigneeIds] = useState<string[]>(
    isPM ? [] : [currentUserId]
  );

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  React.useEffect(() => {
    if (isOpen) {
      setTitle('');
      setDescription('');
      setSprintId(defaultSprintId || '');
      setPriority('MEDIUM');
      setDeadline(defaultDeadline || '');
      setLabel('');
      setSelectedAssigneeIds(isPM ? [] : [currentUserId]);
      setError(null);
    }
  }, [isOpen, defaultSprintId, defaultDeadline, isPM, currentUserId]);

  if (!isOpen) return null;

  const handleToggleAssignee = (userId: string) => {
    if (!isPM && userId !== currentUserId) {
      return; // Non-PM members can only assign themselves (BR-TASK-01)
    }
    setSelectedAssigneeIds((prev) =>
      prev.includes(userId) ? prev.filter((id) => id !== userId) : [...prev, userId]
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) {
      setError(t('task:modal.titleLabel', 'Tiêu đề công việc không được để trống'));
      return;
    }

    setIsSubmitting(true);
    setError(null);

    try {
      const created = await taskApi.createTask(projectId, {
        title: title.trim(),
        description: description.trim() || undefined,
        sprintId: sprintId ? sprintId : null,
        priority,
        deadline: deadline || undefined,
        label: label.trim() || undefined,
        assigneeIds: selectedAssigneeIds.length > 0 ? selectedAssigneeIds : undefined,
      });

      onTaskCreated(created);
      onClose();
    } catch (err) {
      setError(extractErrorText(err) ?? 'Không thể tạo công việc');
    } finally {
      setIsSubmitting(false);
    }
  };

  const priorityOptions: Array<{ value: TaskPriority; label: string; color: string }> = [
    { value: 'LOW', label: t('task:priority.low', 'Thấp'), color: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300' },
    { value: 'MEDIUM', label: t('task:priority.medium', 'Trung bình'), color: 'bg-blue-500/10 text-blue-700 dark:text-blue-300' },
    { value: 'HIGH', label: t('task:priority.high', 'Cao'), color: 'bg-amber-500/10 text-amber-700 dark:text-amber-300' },
    { value: 'URGENT', label: t('task:priority.urgent', 'Khẩn cấp'), color: 'bg-rose-500/10 text-rose-700 dark:text-rose-300' },
  ];

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-inverse-surface/40 backdrop-blur-xs animate-fade-in">
      <div className="w-full max-w-xl bg-surface-container-lowest rounded-2xl shadow-xl border border-outline-variant/40 overflow-hidden flex flex-col max-h-[90vh]">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-outline-variant/20 bg-surface-container-low/50">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-primary text-[22px]">add_task</span>
            <h3 className="text-base font-semibold text-on-surface">
              {t('task:modal.newTitle', 'Tạo công việc mới')}
            </h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded-lg text-outline hover:text-on-surface hover:bg-surface-container-high transition-colors"
          >
            <span className="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto p-6 space-y-4 text-xs">
          {error && (
            <div className="p-3 rounded-xl bg-error-container/20 border border-error/30 text-error flex items-center gap-2">
              <span className="material-symbols-outlined text-[18px]">error</span>
              <span>{error}</span>
            </div>
          )}

          {/* Title */}
          <div>
            <label className="block font-medium text-on-surface mb-1">
              {t('task:fields.title', 'Tiêu đề công việc')} <span className="text-error">*</span>
            </label>
            <input
              type="text"
              required
              maxLength={255}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder={t('task:fields.titlePlaceholder', 'Ví dụ: Thiết kế giao diện trang Đăng nhập')}
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant bg-surface text-on-surface focus:outline-none focus:ring-2 focus:ring-primary/40 focus:border-primary text-xs"
            />
          </div>

          {/* Description */}
          <div>
            <label className="block font-medium text-on-surface mb-1">
              {t('task:fields.description', 'Mô tả chi tiết')}
            </label>
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder={t('task:fields.descriptionPlaceholder', 'Mô tả chi tiết yêu cầu, tiêu chí nghiệm thu...')}
              className="w-full px-3.5 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface focus:outline-none focus:ring-2 focus:ring-primary/40 focus:border-primary text-xs resize-none"
            />
          </div>

          {/* Sprint & Priority Grid */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            {/* Sprint Selection */}
            <div>
              <label className="block font-medium text-on-surface mb-1">
                {t('task:fields.sprint', 'Sprint')}
              </label>
              <select
                value={sprintId}
                onChange={(e) => setSprintId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface focus:outline-none focus:ring-2 focus:ring-primary/40 focus:border-primary text-xs"
              >
                <option value="">{t('task:filters.backlogOnly', 'Backlog (Chưa vào Sprint)')}</option>
                {sprints
                  .filter((s) => s.status !== 'COMPLETED')
                  .map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name} ({s.status})
                    </option>
                  ))}
              </select>
            </div>

            {/* Priority */}
            <div>
              <label className="block font-medium text-on-surface mb-1">
                {t('task:fields.priority', 'Mức độ ưu tiên')}
              </label>
              <div className="grid grid-cols-2 gap-1.5">
                {priorityOptions.map((opt) => (
                  <button
                    type="button"
                    key={opt.value}
                    onClick={() => setPriority(opt.value)}
                    className={`py-1.5 px-2 rounded-lg font-medium text-center transition-all ${
                      priority === opt.value
                        ? `${opt.color} ring-2 ring-primary/40 font-semibold shadow-xs`
                        : 'bg-surface-container-low text-on-surface-variant hover:bg-surface-container'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            </div>
          </div>

          {/* Deadline & Label Grid */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block font-medium text-on-surface mb-1">
                {t('task:fields.deadline', 'Hạn hoàn thành')}
              </label>
              <input
                type="date"
                value={deadline}
                onChange={(e) => setDeadline(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface focus:outline-none focus:ring-2 focus:ring-primary/40 focus:border-primary text-xs"
              />
            </div>

            <div>
              <label className="block font-medium text-on-surface mb-1">
                {t('task:fields.label', 'Nhãn (Label)')}
              </label>
              <input
                type="text"
                maxLength={100}
                value={label}
                onChange={(e) => setLabel(e.target.value)}
                placeholder={t('task:fields.labelPlaceholder', 'Frontend, API, Bug, Design...')}
                className="w-full px-3 py-2 rounded-xl border border-outline-variant bg-surface text-on-surface focus:outline-none focus:ring-2 focus:ring-primary/40 focus:border-primary text-xs"
              />
            </div>
          </div>

          {/* Assignees (Multi-select) */}
          <div>
            <div className="flex items-center justify-between mb-1">
              <label className="font-medium text-on-surface">
                {t('task:fields.assignees', 'Người thực hiện')}
              </label>
              {!isPM && (
                <span className="text-[11px] text-on-surface-variant">
                  {t('task:fields.selfAssignOnly', '(Thành viên chỉ được tự gán cho bản thân)')}
                </span>
              )}
            </div>

            <div className="max-h-36 overflow-y-auto p-2 rounded-xl border border-outline-variant/60 bg-surface-container-low/30 space-y-1">
              {members.length === 0 ? (
                <p className="text-on-surface-variant text-[11px] p-2">
                  {t('task:fields.noMembers', 'Không có thành viên trong dự án')}
                </p>
              ) : (
                members.map((m) => {
                  const isSelected = selectedAssigneeIds.includes(m.id);
                  const isSelf = m.id === currentUserId;
                  const canSelect = isPM || isSelf;

                  return (
                    <button
                      key={m.id}
                      type="button"
                      disabled={!canSelect}
                      onClick={() => handleToggleAssignee(m.id)}
                      className={`w-full flex items-center justify-between p-2 rounded-lg text-left transition-colors ${
                        isSelected
                          ? 'bg-primary/10 text-primary font-medium'
                          : canSelect
                          ? 'hover:bg-surface-container text-on-surface'
                          : 'opacity-40 cursor-not-allowed text-on-surface-variant'
                      }`}
                    >
                      <div className="flex items-center gap-2 min-w-0">
                        <div className="w-6 h-6 rounded-full bg-primary/15 text-primary text-[10px] font-semibold flex items-center justify-center shrink-0 overflow-hidden">
                          {m.avatarUrl ? (
                            <img src={m.avatarUrl} alt={m.fullName} className="w-full h-full object-cover" />
                          ) : (
                            m.fullName.charAt(0).toUpperCase()
                          )}
                        </div>
                        <span className="truncate">{m.fullName}</span>
                        {isSelf && <span className="text-[10px] text-outline">({t('task:fields.you', 'Bạn')})</span>}
                      </div>
                      <span className="material-symbols-outlined text-[16px]">
                        {isSelected ? 'check_box' : 'check_box_outline_blank'}
                      </span>
                    </button>
                  );
                })
              )}
            </div>
          </div>

          {/* Footer Actions */}
          <div className="pt-4 border-t border-outline-variant/20 flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface font-medium transition-colors motion-press"
            >
              {t('common:actions.cancel', 'Hủy')}
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="px-5 py-2 rounded-xl bg-primary text-on-primary font-medium hover:bg-primary/90 transition-colors flex items-center gap-1.5 shadow-sm motion-press disabled:opacity-50"
            >
              {isSubmitting ? (
                <span className="material-symbols-outlined text-[16px] animate-spin">progress_activity</span>
              ) : (
                <span className="material-symbols-outlined text-[16px]">check</span>
              )}
              <span>{t('task:actions.newTask', 'Tạo công việc')}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
