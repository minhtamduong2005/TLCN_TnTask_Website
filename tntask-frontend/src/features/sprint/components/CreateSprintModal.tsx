import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { sprintApi } from '../api/sprintApi';
import { SprintDetail } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface CreateSprintModalProps {
  isOpen: boolean;
  projectId: string;
  onClose: () => void;
  onSprintCreated: (newSprint: SprintDetail) => void;
}

export const CreateSprintModal: React.FC<CreateSprintModalProps> = ({
  isOpen,
  projectId,
  onClose,
  onSprintCreated,
}) => {
  const { t } = useTranslation(['sprint', 'common']);

  // Default dates: today and 14 days later
  const todayStr = new Date().toISOString().split('T')[0];
  const defaultEnd = new Date(Date.now() + 14 * 24 * 60 * 60 * 1000).toISOString().split('T')[0];

  const [name, setName] = useState('');
  const [goal, setGoal] = useState('');
  const [startDate, setStartDate] = useState(todayStr);
  const [endDate, setEndDate] = useState(defaultEnd);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    if (!name.trim()) {
      setError(t('sprint:errors.nameRequired', 'Vui lòng nhập tên Sprint'));
      return;
    }

    if (!startDate || !endDate) {
      setError(t('sprint:errors.datesRequired', 'Vui lòng chọn ngày bắt đầu và kết thúc'));
      return;
    }

    if (endDate <= startDate) {
      setError(t('sprint:errors.dateOrder', 'Ngày kết thúc phải sau ngày bắt đầu'));
      return;
    }

    try {
      setIsSubmitting(true);
      const created = await sprintApi.createSprint(projectId, {
        name: name.trim(),
        goal: goal.trim() || undefined,
        startDate,
        endDate,
      });

      onSprintCreated(created);
      onClose();
    } catch (err) {
      setError(extractErrorText(err) ?? 'Không thể tạo Sprint');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-scrim/40 backdrop-blur-xs animate-fade-in">
      <div className="w-full max-w-md bg-surface rounded-2xl border border-outline-variant/60 shadow-xl overflow-hidden animate-scale-up">
        {/* Header */}
        <div className="px-6 py-5 border-b border-outline-variant/30 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-primary/10 text-primary flex items-center justify-center">
              <span className="material-symbols-outlined text-[20px]">flag</span>
            </div>
            <div>
              <h2 className="text-base font-semibold text-on-surface">
                {t('sprint:createSprint', 'Tạo Sprint mới')}
              </h2>
              <p className="text-xs text-on-surface-variant">
                {t('sprint:subtitle', 'Tổ chức chu kỳ phát triển cho dự án')}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="w-8 h-8 rounded-lg flex items-center justify-center text-on-surface-variant hover:text-on-surface hover:bg-surface-container transition-colors"
          >
            <span className="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="p-6 flex flex-col gap-4">
          {error && (
            <div className="p-3 rounded-xl bg-error/10 border border-error/20 text-error text-xs flex items-center gap-2">
              <span className="material-symbols-outlined text-[16px]">error</span>
              <span>{error}</span>
            </div>
          )}

          {/* Name Field */}
          <div className="flex flex-col gap-1.5">
            <label className="text-xs font-medium text-on-surface">
              {t('sprint:sprintName', 'Tên Sprint')} <span className="text-error">*</span>
            </label>
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t('sprint:sprintNamePlaceholder', 'Ví dụ: Sprint 1 - Core Features')}
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant/60 bg-surface-container-low text-on-surface text-sm focus:outline-none focus:ring-2 focus:ring-primary/20 focus:border-primary transition-all"
            />
          </div>

          {/* Goal Field */}
          <div className="flex flex-col gap-1.5">
            <label className="text-xs font-medium text-on-surface">
              {t('sprint:goal', 'Mục tiêu Sprint')}
            </label>
            <textarea
              rows={3}
              value={goal}
              onChange={(e) => setGoal(e.target.value)}
              placeholder={t('sprint:goalPlaceholder', 'Mục tiêu chính cần hoàn thành...')}
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant/60 bg-surface-container-low text-on-surface text-sm focus:outline-none focus:ring-2 focus:ring-primary/20 focus:border-primary transition-all resize-none"
            />
          </div>

          {/* Date Grid */}
          <div className="grid grid-cols-2 gap-3">
            <div className="flex flex-col gap-1.5">
              <label className="text-xs font-medium text-on-surface">
                {t('sprint:startDate', 'Ngày bắt đầu')} <span className="text-error">*</span>
              </label>
              <input
                type="date"
                required
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-outline-variant/60 bg-surface-container-low text-on-surface text-xs focus:outline-none focus:ring-2 focus:ring-primary/20 focus:border-primary transition-all"
              />
            </div>

            <div className="flex flex-col gap-1.5">
              <label className="text-xs font-medium text-on-surface">
                {t('sprint:endDate', 'Ngày kết thúc')} <span className="text-error">*</span>
              </label>
              <input
                type="date"
                required
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-outline-variant/60 bg-surface-container-low text-on-surface text-xs focus:outline-none focus:ring-2 focus:ring-primary/20 focus:border-primary transition-all"
              />
            </div>
          </div>

          {/* Actions */}
          <div className="mt-2 flex items-center justify-end gap-2.5 pt-4 border-t border-outline-variant/30">
            <button
              type="button"
              onClick={onClose}
              disabled={isSubmitting}
              className="px-4 py-2 rounded-xl text-xs font-medium text-on-surface-variant hover:text-on-surface hover:bg-surface-container transition-colors"
            >
              {t('common:actions.cancel', 'Hủy')}
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="px-5 py-2 rounded-xl bg-primary text-on-primary text-xs font-semibold hover:bg-primary/90 transition-all flex items-center gap-1.5 shadow-sm disabled:opacity-50"
            >
              {isSubmitting ? (
                <span className="inline-block w-3.5 h-3.5 border-2 border-on-primary border-t-transparent rounded-full animate-spin" />
              ) : (
                <span className="material-symbols-outlined text-[16px]">add</span>
              )}
              <span>{t('common:actions.save', 'Lưu')}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
