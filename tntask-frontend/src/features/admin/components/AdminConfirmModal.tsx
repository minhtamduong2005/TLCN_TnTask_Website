import React from 'react';
import { useTranslation } from 'react-i18next';

export interface AdminConfirmModalProps {
  isOpen: boolean;
  type?: 'lock' | 'unlock' | 'role' | 'warning';
  title: string;
  description: string;
  confirmLabel?: string;
  cancelLabel?: string;
  isLoading?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

export const AdminConfirmModal: React.FC<AdminConfirmModalProps> = ({
  isOpen,
  type = 'lock',
  title,
  description,
  confirmLabel,
  cancelLabel,
  isLoading = false,
  onConfirm,
  onCancel,
}) => {
  const { t } = useTranslation('admin');

  if (!isOpen) return null;

  const isLock = type === 'lock';
  const isUnlock = type === 'unlock';
  const isRole = type === 'role';

  const defaultConfirmText = isLock
    ? t('confirmModal.lockButton', 'Khóa tài khoản')
    : isUnlock
    ? t('confirmModal.unlockButton', 'Mở khóa tài khoản')
    : isRole
    ? t('confirmModal.roleButton', 'Xác nhận đổi')
    : 'Xác nhận';

  const defaultCancelText = cancelLabel || t('confirmModal.cancel', 'Hủy bỏ');

  return (
    <div
      className="fixed inset-0 z-60 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs animate-fade-in"
      onClick={onCancel}
    >
      <div
        className="bg-surface rounded-3xl border border-crisp shadow-2xl w-full max-w-md p-6 text-center space-y-4 animate-scale-up"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Modal Icon */}
        <div className="flex justify-center">
          <div
            className={`w-16 h-16 rounded-3xl flex items-center justify-center transition-all ${
              isLock
                ? 'bg-rose-500/10 text-rose-600 ring-8 ring-rose-500/10'
                : isUnlock
                ? 'bg-emerald-500/10 text-emerald-600 ring-8 ring-emerald-500/10'
                : isRole
                ? 'bg-purple-500/10 text-purple-600 ring-8 ring-purple-500/10'
                : 'bg-amber-500/10 text-amber-600 ring-8 ring-amber-500/10'
            }`}
          >
            <span className="material-symbols-outlined text-[32px]">
              {isLock
                ? 'lock'
                : isUnlock
                ? 'lock_open'
                : isRole
                ? 'admin_panel_settings'
                : 'warning'}
            </span>
          </div>
        </div>

        {/* Modal Text Content */}
        <div className="space-y-1.5">
          <h3 className="text-base font-bold text-on-surface tracking-tight">{title}</h3>
          <p className="text-xs text-outline leading-relaxed px-2">{description}</p>
        </div>

        {/* Action Buttons */}
        <div className="pt-2 flex items-center justify-center gap-3">
          <button
            type="button"
            onClick={onCancel}
            disabled={isLoading}
            className="flex-1 py-2.5 px-4 bg-surface text-on-surface text-xs font-semibold rounded-xl border border-crisp hover:bg-surface-hover transition-colors disabled:opacity-50"
          >
            {defaultCancelText}
          </button>
          <button
            type="button"
            onClick={onConfirm}
            disabled={isLoading}
            className={`flex-1 py-2.5 px-4 text-xs font-semibold rounded-xl transition-all shadow-xs flex items-center justify-center gap-1.5 disabled:opacity-50 ${
              isLock
                ? 'bg-rose-600 text-white hover:bg-rose-700'
                : isUnlock
                ? 'bg-emerald-600 text-white hover:bg-emerald-700'
                : 'bg-primary text-on-primary hover:bg-primary/90'
            }`}
          >
            {isLoading && (
              <span className="material-symbols-outlined text-[14px] animate-spin">
                progress_activity
              </span>
            )}
            <span>{confirmLabel || defaultConfirmText}</span>
          </button>
        </div>
      </div>
    </div>
  );
};
