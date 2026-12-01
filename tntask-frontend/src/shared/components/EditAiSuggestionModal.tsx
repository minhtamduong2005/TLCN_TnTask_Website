import React, { useState, useEffect } from 'react';
import { createPortal } from 'react-dom';
import { useTranslation } from 'react-i18next';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectMember } from '@/features/project/types';
import { extractErrorText } from '@/shared/utils/uiMessage';

export interface EditableSuggestionData {
  id: string;
  title: string;
  description?: string | null;
  suggestedPriority?: string | null;
  suggestedDeadline?: string | null;
  suggestedAssignee?: string | null;
  sourceReference?: string | null;
}

export interface EditAiSuggestionSubmitData {
  title: string;
  description: string;
  priority: string;
  deadline: string;
  assigneeId?: string;
}

interface EditAiSuggestionModalProps {
  isOpen: boolean;
  onClose: () => void;
  suggestion: EditableSuggestionData | null;
  projectId: string;
  onSubmit: (data: EditAiSuggestionSubmitData) => Promise<void>;
  isSubmitting?: boolean;
}

export const EditAiSuggestionModal: React.FC<EditAiSuggestionModalProps> = ({
  isOpen,
  onClose,
  suggestion,
  projectId,
  onSubmit,
  isSubmitting = false,
}) => {
  const { t } = useTranslation(['common', 'task', 'chat', 'meeting']);

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [priority, setPriority] = useState('MEDIUM');
  const [deadline, setDeadline] = useState('');
  const [assigneeId, setAssigneeId] = useState<string>('');
  const [members, setMembers] = useState<ProjectMember[]>([]);
  const [error, setError] = useState<string | null>(null);

  // Sync state when suggestion opens
  useEffect(() => {
    if (suggestion && isOpen) {
      setTitle(suggestion.title || '');
      setDescription(suggestion.description || '');
      setPriority(suggestion.suggestedPriority?.toUpperCase() || 'MEDIUM');
      setDeadline(suggestion.suggestedDeadline || '');
      setError(null);
    }
  }, [suggestion, isOpen]);

  // Load project members
  useEffect(() => {
    if (isOpen && projectId) {
      projectApi
        .getProjectMembers(projectId)
        .then((mList) => {
          setMembers(mList || []);
          // Auto select if suggestedAssignee matches a member name
          if (suggestion?.suggestedAssignee && mList?.length) {
            const lower = suggestion.suggestedAssignee.toLowerCase();
            const matched = mList.find(
              (m) =>
                m.email.toLowerCase().includes(lower) ||
                lower.includes(m.fullName.toLowerCase()) ||
                m.fullName.toLowerCase().includes(lower)
            );
            if (matched) {
              setAssigneeId(matched.userId);
            }
          }
        })
        .catch((err) => console.warn('[EditAiSuggestion] Failed to load members', err));
    }
  }, [isOpen, projectId, suggestion]);

  // Handle ESC key
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen && !isSubmitting) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, isSubmitting, onClose]);

  if (!isOpen || !suggestion) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) {
      setError(t('chat:ai.titleRequired', 'Vui lòng nhập tiêu đề công việc'));
      return;
    }
    setError(null);
    try {
      await onSubmit({
        title: title.trim(),
        description: description.trim(),
        priority,
        deadline: deadline || '',
        assigneeId: assigneeId || undefined,
      });
      onClose();
    } catch (err) {
      setError(extractErrorText(err) ?? t('common:errorOccurred', 'Đã xảy ra lỗi'));
    }
  };

  const modalContent = (
    <div
      className="fixed inset-0 z-[9999] flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in"
      onClick={(e) => {
        if (e.target === e.currentTarget && !isSubmitting) {
          onClose();
        }
      }}
    >
      <div className="w-full max-w-lg bg-surface border border-outline-variant/40 rounded-3xl shadow-2xl overflow-hidden flex flex-col max-h-[90vh]">
        {/* Header */}
        <div className="px-6 py-5 border-b border-outline-variant/30 flex items-center justify-between bg-surface-container-lowest">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-primary/10 text-primary flex items-center justify-center border border-primary/20 shrink-0">
              <span className="material-symbols-outlined text-[20px]">auto_awesome</span>
            </div>
            <div>
              <h3 className="text-base font-bold text-on-surface">
                {t('chat:ai.editModalTitle', 'Chỉnh sửa & Tạo Task từ AI')}
              </h3>
              <p className="text-xs text-on-surface-variant">
                {t('chat:ai.editModalSubtitle', 'Xem lại và điều chỉnh trước khi chuyển thành công việc chính thức')}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={isSubmitting}
            className="w-8 h-8 rounded-full flex items-center justify-center text-on-surface-variant hover:bg-surface-container transition-colors disabled:opacity-50"
          >
            <span className="material-symbols-outlined text-[18px]">close</span>
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="flex-1 overflow-y-auto p-6 space-y-4">
          {error && (
            <div className="p-3 rounded-xl bg-error-container/20 border border-error/30 text-error text-xs flex items-center gap-2">
              <span className="material-symbols-outlined text-[16px]">error</span>
              <span>{error}</span>
            </div>
          )}

          {/* Title */}
          <div>
            <label className="block text-xs font-semibold text-on-surface mb-1.5">
              {t('chat:ai.taskTitle', 'Tiêu đề công việc')} <span className="text-error">*</span>
            </label>
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder={t('chat:ai.taskTitlePlaceholder', 'Nhập tiêu đề công việc...')}
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant/60 bg-surface-container-lowest text-xs text-on-surface focus:outline-hidden focus:border-primary transition-colors"
              required
            />
          </div>

          {/* Description */}
          <div>
            <label className="block text-xs font-semibold text-on-surface mb-1.5">
              {t('chat:ai.description', 'Mô tả chi tiết')}
            </label>
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder={t('chat:ai.descriptionPlaceholder', 'Nhập mô tả hoặc ghi chú...')}
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant/60 bg-surface-container-lowest text-xs text-on-surface focus:outline-hidden focus:border-primary transition-colors resize-none"
            />
          </div>

          {/* Priority & Deadline row */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-on-surface mb-1.5">
                {t('chat:ai.priority', 'Mức độ ưu tiên')}
              </label>
              <select
                value={priority}
                onChange={(e) => setPriority(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant/60 bg-surface-container-lowest text-xs text-on-surface focus:outline-hidden focus:border-primary transition-colors cursor-pointer"
              >
                <option value="LOW">{t('chat:ai.priorityLow', 'Thấp')}</option>
                <option value="MEDIUM">{t('chat:ai.priorityMedium', 'Trung bình')}</option>
                <option value="HIGH">{t('chat:ai.priorityHigh', 'Cao')}</option>
                <option value="URGENT">{t('chat:ai.priorityUrgent', 'Khẩn cấp')}</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-on-surface mb-1.5">
                {t('chat:ai.deadline', 'Hạn chót')}
              </label>
              <input
                type="date"
                value={deadline}
                onChange={(e) => setDeadline(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant/60 bg-surface-container-lowest text-xs text-on-surface focus:outline-hidden focus:border-primary transition-colors"
              />
            </div>
          </div>

          {/* Assignee */}
          <div>
            <label className="block text-xs font-semibold text-on-surface mb-1.5">
              {t('chat:ai.assignee', 'Người thực hiện')}
            </label>
            <select
              value={assigneeId}
              onChange={(e) => setAssigneeId(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant/60 bg-surface-container-lowest text-xs text-on-surface focus:outline-hidden focus:border-primary transition-colors cursor-pointer"
            >
              <option value="">{t('chat:ai.unassigned', '-- Chưa gán (Mặc định tự động nhận diện) --')}</option>
              {members.map((m) => (
                <option key={m.userId} value={m.userId}>
                  {m.fullName} ({m.email}) - {m.role}
                </option>
              ))}
            </select>
            {suggestion.suggestedAssignee && (
              <p className="mt-1 text-[11px] text-on-surface-variant flex items-center gap-1">
                <span className="material-symbols-outlined text-[13px] text-primary">person_search</span>
                <span>{t('chat:ai.aiSuggested', 'AI gợi ý: {{name}}', { name: suggestion.suggestedAssignee })}</span>
              </p>
            )}
          </div>

          {/* Source Reference Quote */}
          {suggestion.sourceReference && (
            <div className="p-3 rounded-xl bg-surface-container-low border border-outline-variant/20">
              <span className="text-[10px] font-bold text-on-surface-variant uppercase tracking-wider block mb-1">
                {t('chat:ai.sourceEvidence', 'Trích dẫn nguồn gốc')}
              </span>
              <p className="text-xs text-on-surface/80 italic line-clamp-2">
                "{suggestion.sourceReference}"
              </p>
            </div>
          )}

          {/* Footer Actions */}
          <div className="pt-3 border-t border-outline-variant/30 flex items-center justify-end gap-3">
            <button
              type="button"
              onClick={onClose}
              disabled={isSubmitting}
              className="px-4 py-2 rounded-xl text-xs font-semibold text-on-surface-variant hover:bg-surface-container transition-colors disabled:opacity-50"
            >
              {t('common:actions.cancel', 'Hủy')}
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="px-5 py-2 rounded-xl bg-primary hover:bg-primary/90 text-on-primary text-xs font-semibold flex items-center gap-2 shadow-xs transition-colors motion-press disabled:opacity-50"
            >
              {isSubmitting ? (
                <>
                  <span className="material-symbols-outlined text-[15px] animate-spin">
                    progress_activity
                  </span>
                  <span>{t('chat:ai.creating', 'Đang tạo...')}</span>
                </>
              ) : (
                <>
                  <span className="material-symbols-outlined text-[16px]">check_circle</span>
                  <span>{t('chat:ai.saveAndCreate', 'Lưu & Tạo Task')}</span>
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );

  return typeof document !== 'undefined'
    ? createPortal(modalContent, document.body)
    : modalContent;
};
