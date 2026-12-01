import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { sprintApi } from '../api/sprintApi';
import { SprintSummary } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface CompleteSprintModalProps {
  isOpen: boolean;
  sprint: SprintSummary;
  plannedSprints: SprintSummary[];
  onClose: () => void;
  onSprintCompleted: (completedSprint: SprintSummary) => void;
}

export const CompleteSprintModal: React.FC<CompleteSprintModalProps> = ({
  isOpen,
  sprint,
  plannedSprints,
  onClose,
  onSprintCompleted,
}) => {
  const { t } = useTranslation(['sprint', 'common']);

  const [destination, setDestination] = useState<'BACKLOG' | 'NEXT_SPRINT'>('BACKLOG');
  const [selectedTargetSprintId, setSelectedTargetSprintId] = useState<string>(
    plannedSprints.length > 0 ? plannedSprints[0].id : ''
  );
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const incompleteCount = (sprint.stats?.total || 0) - (sprint.stats?.done || 0);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);

    const moveToSprintId =
      destination === 'NEXT_SPRINT' && selectedTargetSprintId ? selectedTargetSprintId : null;

    try {
      setIsSubmitting(true);
      const res = await sprintApi.completeSprint(sprint.id, {
        moveToSprintId,
      });

      onSprintCompleted(res);
      onClose();
    } catch (err) {
      setError(extractErrorText(err) ?? 'Không thể hoàn thành Sprint');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-scrim/40 backdrop-blur-xs animate-fade-in">
      <div className="w-full max-w-lg bg-surface rounded-2xl border border-outline-variant/60 shadow-xl overflow-hidden animate-scale-up">
        {/* Header */}
        <div className="px-6 py-5 border-b border-outline-variant/30 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 flex items-center justify-center">
              <span className="material-symbols-outlined text-[20px]">check_circle</span>
            </div>
            <div>
              <h2 className="text-base font-semibold text-on-surface">
                {t('sprint:completeModal.title', { name: sprint.name, defaultValue: `Kết thúc Sprint: ${sprint.name}` })}
              </h2>
              <p className="text-xs text-on-surface-variant">
                {t('sprint:completeModal.description', 'Tổng kết kết quả và xử lý công việc dở dang')}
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

        {/* Modal Body */}
        <form onSubmit={handleSubmit} className="p-6 flex flex-col gap-5">
          {error && (
            <div className="p-3 rounded-xl bg-error/10 border border-error/20 text-error text-xs flex items-center gap-2">
              <span className="material-symbols-outlined text-[16px]">error</span>
              <span>{error}</span>
            </div>
          )}

          {/* Outcome Summary Cards */}
          <div className="grid grid-cols-2 gap-3">
            <div className="p-4 rounded-xl border border-emerald-500/20 bg-emerald-500/5 flex flex-col gap-1">
              <span className="text-[11px] font-medium text-emerald-700 dark:text-emerald-300">
                {t('sprint:completeModal.completedTasks', 'Đã hoàn thành')}
              </span>
              <span className="text-2xl font-bold text-emerald-600 dark:text-emerald-400">
                {sprint.stats?.done || 0} Task
              </span>
            </div>

            <div className="p-4 rounded-xl border border-amber-500/20 bg-amber-500/5 flex flex-col gap-1">
              <span className="text-[11px] font-medium text-amber-700 dark:text-amber-300">
                {t('sprint:completeModal.incompleteTasks', 'Chưa hoàn thành')}
              </span>
              <span className="text-2xl font-bold text-amber-600 dark:text-amber-400">
                {incompleteCount} Task
              </span>
            </div>
          </div>

          {/* Handling incomplete tasks if any */}
          {incompleteCount > 0 ? (
            <div className="flex flex-col gap-3 p-4 rounded-xl border border-outline-variant/40 bg-surface-container-lowest">
              <label className="text-xs font-semibold text-on-surface flex items-center gap-1.5">
                <span className="material-symbols-outlined text-[16px] text-primary">move_down</span>
                <span>
                  {t('sprint:completeModal.incompleteHandling', 'Chuyển các công việc chưa hoàn thành đến:')}
                </span>
              </label>

              {/* Radio 1: Backlog */}
              <label className="flex items-start gap-3 p-3 rounded-xl border border-outline-variant/30 hover:bg-surface-container/40 cursor-pointer transition-colors">
                <input
                  type="radio"
                  name="destination"
                  checked={destination === 'BACKLOG'}
                  onChange={() => setDestination('BACKLOG')}
                  className="mt-0.5 text-primary focus:ring-primary"
                />
                <div className="flex flex-col">
                  <span className="text-xs font-semibold text-on-surface">
                    {t('sprint:completeModal.moveToBacklog', 'Đưa về Backlog (Khuyên dùng)')}
                  </span>
                  <span className="text-[11px] text-on-surface-variant">
                    {t('sprint:sections.backlogDescription', 'Các công việc sẽ trở lại danh sách chờ của dự án')}
                  </span>
                </div>
              </label>

              {/* Radio 2: Next Planned Sprint */}
              {plannedSprints.length > 0 && (
                <label className="flex flex-col gap-2 p-3 rounded-xl border border-outline-variant/30 hover:bg-surface-container/40 cursor-pointer transition-colors">
                  <div className="flex items-start gap-3">
                    <input
                      type="radio"
                      name="destination"
                      checked={destination === 'NEXT_SPRINT'}
                      onChange={() => setDestination('NEXT_SPRINT')}
                      className="mt-0.5 text-primary focus:ring-primary"
                    />
                    <div className="flex flex-col">
                      <span className="text-xs font-semibold text-on-surface">
                        {t('sprint:completeModal.moveToNextSprint', 'Chuyển sang Sprint kế tiếp (Planned)')}
                      </span>
                      <span className="text-[11px] text-on-surface-variant">
                        {t('sprint:sections.plannedDescription', 'Chuẩn bị cho chu kỳ phát triển tiếp theo')}
                      </span>
                    </div>
                  </div>

                  {destination === 'NEXT_SPRINT' && (
                    <div className="ml-7 mt-1">
                      <select
                        value={selectedTargetSprintId}
                        onChange={(e) => setSelectedTargetSprintId(e.target.value)}
                        className="w-full px-3 py-1.5 rounded-lg border border-outline-variant/60 bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/20"
                      >
                        {plannedSprints.map((ps) => (
                          <option key={ps.id} value={ps.id}>
                            {ps.name} ({ps.startDate} → {ps.endDate})
                          </option>
                        ))}
                      </select>
                    </div>
                  )}
                </label>
              )}
            </div>
          ) : (
            <div className="p-3.5 rounded-xl bg-emerald-500/10 text-emerald-800 dark:text-emerald-200 text-xs flex items-center gap-2">
              <span className="material-symbols-outlined text-[18px]">verified</span>
              <span>{t('sprint:completeModal.allCompleted', 'Tuyệt vời! Toàn bộ công việc trong Sprint này đều đã hoàn thành 100%.')}</span>
            </div>
          )}

          {/* Action Buttons */}
          <div className="flex items-center justify-end gap-2.5 pt-4 border-t border-outline-variant/30">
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
              className="px-5 py-2 rounded-xl bg-emerald-600 text-white text-xs font-semibold hover:bg-emerald-700 transition-all flex items-center gap-1.5 shadow-sm disabled:opacity-50"
            >
              {isSubmitting ? (
                <span className="inline-block w-3.5 h-3.5 border-2 border-white border-t-transparent rounded-full animate-spin" />
              ) : (
                <span className="material-symbols-outlined text-[16px]">check</span>
              )}
              <span>{t('sprint:completeModal.confirmComplete', 'Xác nhận kết thúc Sprint')}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
