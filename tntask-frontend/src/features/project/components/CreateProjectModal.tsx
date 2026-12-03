import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { projectApi } from '../api/projectApi';
import { ProjectDetail } from '../types';
import { formatUiMessage, uiError, uiKey, type UiMessage } from '@/shared/utils/uiMessage';

interface CreateProjectModalProps {
  isOpen: boolean;
  workspaceId: string;
  onClose: () => void;
  onSuccess?: (project: ProjectDetail) => void;
}

export const CreateProjectModal: React.FC<CreateProjectModalProps> = ({
  isOpen,
  workspaceId,
  onClose,
  onSuccess,
}) => {
  const { t } = useTranslation(['project', 'common']);

  // Format today as YYYY-MM-DD
  const todayStr = new Date().toISOString().split('T')[0];

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [startDate, setStartDate] = useState(todayStr);
  const [endDate, setEndDate] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<UiMessage | null>(null);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;

    if (endDate && endDate < startDate) {
      setError(uiKey('project:endDateBeforeStartDate', 'Ngày kết thúc không thể trước ngày bắt đầu'));
      return;
    }

    setIsLoading(true);
    setError(null);
    try {
      const created = await projectApi.createProject(workspaceId, {
        name: name.trim(),
        description: description.trim() || undefined,
        startDate,
        endDate: endDate || undefined,
      });

      setName('');
      setDescription('');
      setStartDate(todayStr);
      setEndDate('');
      onSuccess?.(created);
      onClose();
    } catch (err) {
      setError(uiError(err, 'project:errors.create', 'Có lỗi xảy ra khi tạo dự án'));
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in">
      <div className="w-full max-w-lg bg-surface text-on-surface rounded-2xl border border-outline-variant/30 shadow-2xl p-6 relative overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between mb-4 pb-3 border-b border-outline-variant/30">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-primary/10 text-primary flex items-center justify-center">
              <span className="material-symbols-outlined text-[22px]">folder_special</span>
            </div>
            <div>
              <h3 className="text-lg font-semibold text-on-surface">
                {t('project:createProject', 'Tạo dự án mới')}
              </h3>
              <p className="text-xs text-on-surface-variant">
                {t('project:subtitle', 'Tổ chức công việc theo từng dự án độc lập trong Không gian làm việc')}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded-lg hover:bg-surface-variant/40 text-on-surface-variant transition-colors"
          >
            <span className="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        {/* Form */}
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <div>
            <label className="block text-xs font-medium text-on-surface mb-1">
              {t('project:projectName', 'Tên dự án')} <span className="text-primary">*</span>
            </label>
            <input
              type="text"
              required
              minLength={2}
              maxLength={100}
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t('project:projectNamePlaceholder', 'Ví dụ: TnTask Web App 2.0')}
              className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-on-surface mb-1">
              {t('project:projectDescription', 'Mô tả dự án')}
            </label>
            <textarea
              rows={3}
              maxLength={2000}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder={t('project:projectDescriptionPlaceholder', 'Mô tả ngắn gọn về mục tiêu và phạm vi của dự án...')}
              className="w-full p-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors resize-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-on-surface mb-1">
                {t('project:startDate', 'Ngày bắt đầu')} <span className="text-primary">*</span>
              </label>
              <input
                type="date"
                required
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-on-surface mb-1">
                {t('project:endDate', 'Ngày kết thúc dự kiến')}
              </label>
              <input
                type="date"
                min={startDate}
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
              />
            </div>
          </div>

          {error && (
            <div className="p-3 rounded-lg bg-error-container/20 border border-error/30 text-error text-xs flex items-center gap-2">
              <span className="material-symbols-outlined text-[18px]">error</span>
              <span>{formatUiMessage(t, error)}</span>
            </div>
          )}

          {/* Action Buttons */}
          <div className="flex items-center justify-end gap-2 pt-2 border-t border-outline-variant/30">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-lg text-sm text-on-surface-variant hover:bg-surface-variant/40 transition-colors"
            >
              {t('common:actions.cancel', 'Hủy')}
            </button>
            <button
              type="submit"
              disabled={isLoading || !name.trim() || !startDate}
              className="px-5 py-2 rounded-lg text-sm font-medium bg-primary text-on-primary hover:bg-primary/90 disabled:opacity-50 transition-colors flex items-center gap-2"
            >
              {isLoading && (
                <span className="material-symbols-outlined text-[16px] animate-spin">
                  progress_activity
                </span>
              )}
              {t('common:actions.create', 'Tạo')}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
