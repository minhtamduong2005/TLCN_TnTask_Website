import React, { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectDetail, ProjectSummary } from '@/features/project/types';
import { sprintApi } from '@/features/sprint/api/sprintApi';
import { SprintSummary } from '@/features/sprint/types';
import { taskApi } from '../api/taskApi';
import { TaskDetail, TaskPriority } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface WorkspaceQuickCreateTaskModalProps {
  isOpen: boolean;
  onClose: () => void;
  workspaceId: string;
  currentUserId?: string;
  onTaskCreated?: (createdTask: TaskDetail) => void;
}

export const WorkspaceQuickCreateTaskModal: React.FC<WorkspaceQuickCreateTaskModalProps> = ({
  isOpen,
  onClose,
  workspaceId,
  currentUserId,
  onTaskCreated,
}) => {
  const { t } = useTranslation(['task', 'common', 'project']);

  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [selectedProjectId, setSelectedProjectId] = useState<string>('');
  const [isLoadingProjects, setIsLoadingProjects] = useState(false);

  const [projectDetail, setProjectDetail] = useState<ProjectDetail | null>(null);
  const [sprints, setSprints] = useState<SprintSummary[]>([]);
  const [isLoadingProjectData, setIsLoadingProjectData] = useState(false);

  // Task form fields
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [sprintId, setSprintId] = useState<string>('');
  const [priority, setPriority] = useState<TaskPriority>('MEDIUM');
  const [deadline, setDeadline] = useState('');
  const [label, setLabel] = useState('');
  const [selectedAssigneeIds, setSelectedAssigneeIds] = useState<string[]>([]);

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // 1. Fetch accessible active projects when modal opens
  useEffect(() => {
    if (!isOpen || !workspaceId) return;

    let isMounted = true;
    setIsLoadingProjects(true);
    setError(null);

    projectApi.getWorkspaceProjects(workspaceId, 'ACTIVE')
      .then((data) => {
        if (!isMounted) return;
        setProjects(data);
        if (data.length > 0) {
          setSelectedProjectId(data[0].id);
        } else {
          setSelectedProjectId('');
        }
      })
      .catch((err: any) => {
        if (!isMounted) return;
        setError(extractErrorText(err) ?? 'Không thể tải danh sách dự án');
      })
      .finally(() => {
        if (isMounted) setIsLoadingProjects(false);
      });

    return () => {
      isMounted = false;
    };
  }, [isOpen, workspaceId]);

  // 2. Fetch project detail and sprints when selectedProjectId changes
  useEffect(() => {
    if (!selectedProjectId) {
      setProjectDetail(null);
      setSprints([]);
      return;
    }

    let isMounted = true;
    setIsLoadingProjectData(true);

    Promise.all([
      projectApi.getProjectDetail(selectedProjectId),
      sprintApi.getProjectSprints(selectedProjectId),
    ])
      .then(([detail, sprintList]) => {
        if (!isMounted) return;
        setProjectDetail(detail);
        setSprints(sprintList);

        // Reset assignee list
        const isPM = detail.currentUserRole === 'PROJECT_MANAGER';
        if (isPM) {
          setSelectedAssigneeIds([]);
        } else if (currentUserId) {
          setSelectedAssigneeIds([currentUserId]);
        }
      })
      .catch((err: any) => {
        console.error('Error fetching project detail for task modal:', err);
      })
      .finally(() => {
        if (isMounted) setIsLoadingProjectData(false);
      });

    return () => {
      isMounted = false;
    };
  }, [selectedProjectId, currentUserId]);

  if (!isOpen) return null;

  const isPM = projectDetail ? projectDetail.currentUserRole === 'PROJECT_MANAGER' : false;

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
    if (!selectedProjectId) {
      setError('Vui lòng chọn một dự án để tạo công việc.');
      return;
    }

    if (!title.trim()) {
      setError(t('task:modal.titleLabel', 'Tiêu đề công việc không được để trống'));
      return;
    }

    setIsSubmitting(true);
    setError(null);

    try {
      const created = await taskApi.createTask(selectedProjectId, {
        title: title.trim(),
        description: description.trim() || undefined,
        sprintId: sprintId || undefined,
        priority,
        deadline: deadline || undefined,
        label: label.trim() || undefined,
        assigneeIds: selectedAssigneeIds.length > 0 ? selectedAssigneeIds : undefined,
      });

      onTaskCreated?.(created);
      onClose();
    } catch (err) {
      setError(
        extractErrorText(err) ?? t('task:errors.createFailed', 'Lỗi khi tạo công việc')
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-inverse-surface/40 backdrop-blur-xs transition-opacity duration-300">
      <div className="w-full max-w-lg bg-surface-container-lowest rounded-2xl p-6 shadow-2xl border border-outline-variant/40 animate-scale-in max-h-[90vh] flex flex-col">
        {/* Header */}
        <div className="flex items-center justify-between pb-4 border-b border-outline-variant/30 shrink-0">
          <div className="flex items-center gap-2">
            <div className="w-8 h-8 rounded-lg bg-primary/10 text-primary flex items-center justify-center">
              <span className="material-symbols-outlined text-[20px]">add_task</span>
            </div>
            <div>
              <h3 className="text-base font-semibold text-on-surface">Tạo công việc mới</h3>
              <p className="text-xs text-on-surface-variant">Thêm công việc vào dự án trong Workspace</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="text-outline hover:text-on-surface p-1 rounded-lg hover:bg-surface-container transition-colors motion-press"
          >
            <span className="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        {/* Form Body */}
        {isLoadingProjects ? (
          <div className="py-16 flex flex-col items-center justify-center gap-2 text-on-surface-variant">
            <span className="material-symbols-outlined text-[28px] animate-spin text-primary">
              progress_activity
            </span>
            <span className="text-xs">Đang tải danh sách dự án...</span>
          </div>
        ) : projects.length === 0 ? (
          <div className="py-12 text-center space-y-3">
            <div className="w-12 h-12 rounded-xl bg-amber-500/10 text-amber-600 flex items-center justify-center mx-auto">
              <span className="material-symbols-outlined text-[28px]">folder_off</span>
            </div>
            <p className="text-sm font-semibold text-on-surface">Không gian làm việc chưa có dự án</p>
            <p className="text-xs text-outline max-w-sm mx-auto">
              Công việc bắt buộc phải gắn với một dự án cụ thể. Vui lòng tạo dự án trước khi tạo công việc.
            </p>
            <button
              type="button"
              onClick={onClose}
              className="mt-2 px-4 py-2 rounded-xl bg-surface-container-high text-xs font-medium text-on-surface hover:bg-surface-container-highest transition-colors"
            >
              Đóng
            </button>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="flex flex-col gap-4 mt-4 overflow-y-auto pr-1 flex-1">
            {error && (
              <div className="p-3 rounded-xl bg-error-container/20 border border-error/30 text-error text-xs flex items-center gap-2">
                <span className="material-symbols-outlined text-[18px]">error</span>
                <span>{error}</span>
              </div>
            )}

            {/* Select Project */}
            <div>
              <label className="block text-xs font-semibold text-on-surface mb-1">
                Dự án áp dụng <span className="text-error">*</span>
              </label>
              <select
                value={selectedProjectId}
                onChange={(e) => setSelectedProjectId(e.target.value)}
                className="w-full h-10 px-3 bg-surface text-on-surface text-xs rounded-xl border border-outline-variant/60 focus:outline-none focus:border-primary transition-colors"
              >
                {projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            </div>

            {/* Title */}
            <div>
              <label className="block text-xs font-semibold text-on-surface mb-1">
                Tiêu đề công việc <span className="text-error">*</span>
              </label>
              <input
                type="text"
                required
                autoFocus
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Ví dụ: Thiết kế giao diện luồng đăng nhập"
                className="w-full h-10 px-3 bg-surface text-on-surface text-xs rounded-xl border border-outline-variant/60 focus:outline-none focus:border-primary transition-colors"
              />
            </div>

            {/* Description */}
            <div>
              <label className="block text-xs font-semibold text-on-surface mb-1">
                Mô tả chi tiết
              </label>
              <textarea
                rows={3}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Mô tả mục tiêu, yêu cầu hoặc ghi chú thêm cho công việc..."
                className="w-full p-3 bg-surface text-on-surface text-xs rounded-xl border border-outline-variant/60 focus:outline-none focus:border-primary transition-colors resize-none"
              />
            </div>

            {/* Priority & Sprint */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-semibold text-on-surface mb-1">
                  Mức độ ưu tiên
                </label>
                <select
                  value={priority}
                  onChange={(e) => setPriority(e.target.value as TaskPriority)}
                  className="w-full h-10 px-3 bg-surface text-on-surface text-xs rounded-xl border border-outline-variant/60 focus:outline-none focus:border-primary transition-colors"
                >
                  <option value="LOW">🟢 Thấp (Low)</option>
                  <option value="MEDIUM">🟡 Trung bình (Medium)</option>
                  <option value="HIGH">🟠 Cao (High)</option>
                  <option value="URGENT">🔴 Khẩn cấp (Urgent)</option>
                </select>
              </div>

              <div>
                <label className="block text-xs font-semibold text-on-surface mb-1">
                  Gắn vào Sprint
                </label>
                <select
                  disabled={isLoadingProjectData}
                  value={sprintId}
                  onChange={(e) => setSprintId(e.target.value)}
                  className="w-full h-10 px-3 bg-surface text-on-surface text-xs rounded-xl border border-outline-variant/60 focus:outline-none focus:border-primary transition-colors disabled:opacity-50"
                >
                  <option value="">(Không gắn - Để ở Backlog)</option>
                  {sprints.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name} ({s.status})
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {/* Deadline & Label */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-semibold text-on-surface mb-1">
                  Hạn chót hoàn thành
                </label>
                <input
                  type="date"
                  value={deadline}
                  onChange={(e) => setDeadline(e.target.value)}
                  className="w-full h-10 px-3 bg-surface text-on-surface text-xs rounded-xl border border-outline-variant/60 focus:outline-none focus:border-primary transition-colors"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-on-surface mb-1">
                  Nhãn phân loại (Label)
                </label>
                <input
                  type="text"
                  value={label}
                  onChange={(e) => setLabel(e.target.value)}
                  placeholder="UI, Backend, Bug, v.v."
                  className="w-full h-10 px-3 bg-surface text-on-surface text-xs rounded-xl border border-outline-variant/60 focus:outline-none focus:border-primary transition-colors"
                />
              </div>
            </div>

            {/* Assignees */}
            {projectDetail && projectDetail.members.length > 0 && (
              <div>
                <label className="block text-xs font-semibold text-on-surface mb-1">
                  Người thực hiện ({selectedAssigneeIds.length} đã chọn)
                </label>
                <div className="max-h-32 overflow-y-auto p-2 rounded-xl bg-surface border border-outline-variant/40 space-y-1">
                  {projectDetail.members.map((m) => {
                    const isSelected = selectedAssigneeIds.includes(m.userId);
                    const isSelf = m.userId === currentUserId;
                    const canSelect = isPM || isSelf;

                    return (
                      <div
                        key={m.id}
                        onClick={() => canSelect && handleToggleAssignee(m.userId)}
                        className={`flex items-center justify-between p-2 rounded-lg text-xs cursor-pointer transition-colors ${
                          isSelected
                            ? 'bg-primary/10 text-primary font-medium'
                            : 'hover:bg-surface-container text-on-surface'
                        } ${!canSelect ? 'opacity-50 cursor-not-allowed' : ''}`}
                      >
                        <div className="flex items-center gap-2">
                          <div className="w-6 h-6 rounded-full bg-surface-container-high text-primary flex items-center justify-center font-bold text-[10px]">
                            {m.fullName.charAt(0).toUpperCase()}
                          </div>
                          <span>
                            {m.fullName} {isSelf && '(Bạn)'}
                          </span>
                        </div>
                        <input
                          type="checkbox"
                          checked={isSelected}
                          disabled={!canSelect}
                          onChange={() => {}}
                          className="w-4 h-4 rounded text-primary"
                        />
                      </div>
                    );
                  })}
                </div>
              </div>
            )}

            {/* Footer Buttons */}
            <div className="flex items-center justify-end gap-2 pt-4 border-t border-outline-variant/30 shrink-0">
              <button
                type="button"
                onClick={onClose}
                className="px-4 py-2 rounded-xl text-xs font-medium text-outline hover:text-on-surface hover:bg-surface-container transition-colors motion-press"
              >
                Huỷ bỏ
              </button>
              <button
                type="submit"
                disabled={isSubmitting}
                className="px-5 py-2 rounded-xl bg-primary text-on-primary text-xs font-semibold hover:bg-primary-container transition-all motion-press shadow-sm flex items-center gap-1.5 disabled:opacity-50"
              >
                {isSubmitting && (
                  <span className="material-symbols-outlined text-[16px] animate-spin">
                    progress_activity
                  </span>
                )}
                <span>Tạo công việc</span>
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
};
