import React, { useState, useCallback, useEffect } from 'react';
import { createPortal } from 'react-dom';
import { useTranslation } from 'react-i18next';

export interface ConfirmModalProps {
  isOpen: boolean;
  type?: 'danger' | 'warning' | 'info';
  title?: string;
  description: string;
  confirmLabel?: string;
  cancelLabel?: string;
  isLoading?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

export const ConfirmModal: React.FC<ConfirmModalProps> = ({
  isOpen,
  type = 'danger',
  title,
  description,
  confirmLabel,
  cancelLabel,
  isLoading = false,
  onConfirm,
  onCancel,
}) => {
  const { t } = useTranslation('common');

  // Close on Escape key
  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !isLoading) {
        onCancel();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, isLoading, onCancel]);

  if (!isOpen) return null;

  const isDanger = type === 'danger';
  const isWarning = type === 'warning';

  const defaultTitle = isDanger
    ? t('common:actions.confirmDelete', 'Xác nhận xóa')
    : isWarning
    ? t('common:actions.confirmAction', 'Cảnh báo xác nhận')
    : t('common:actions.confirm', 'Xác nhận');

  const defaultConfirmText = confirmLabel || (
    isDanger ? t('common:actions.delete', 'Xóa') : t('common:actions.confirm', 'Xác nhận')
  );

  const defaultCancelText = cancelLabel || t('common:actions.cancel', 'Hủy');

  const modalContent = (
    <div
      className="fixed inset-0 z-[9999] flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in"
      onClick={!isLoading ? onCancel : undefined}
      role="dialog"
      aria-modal="true"
    >
      <div
        className="bg-surface rounded-3xl border border-outline-variant/40 shadow-2xl w-full max-w-md p-6 text-center space-y-4 animate-scale-up"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Icon */}
        <div className="flex justify-center">
          <div
            className={`w-16 h-16 rounded-3xl flex items-center justify-center transition-all ${
              isDanger
                ? 'bg-rose-500/10 text-rose-600 ring-8 ring-rose-500/10'
                : isWarning
                ? 'bg-amber-500/10 text-amber-600 ring-8 ring-amber-500/10'
                : 'bg-primary/10 text-primary ring-8 ring-primary/10'
            }`}
          >
            <span className="material-symbols-outlined text-[32px]">
              {isDanger ? 'delete_forever' : isWarning ? 'warning' : 'help'}
            </span>
          </div>
        </div>

        {/* Text Content */}
        <div className="space-y-1.5">
          <h3 className="text-base sm:text-lg font-bold text-on-surface tracking-tight">
            {title || defaultTitle}
          </h3>
          <p className="text-xs sm:text-sm text-outline leading-relaxed px-2">
            {description}
          </p>
        </div>

        {/* Action Buttons */}
        <div className="pt-2 flex items-center justify-center gap-3">
          <button
            type="button"
            onClick={onCancel}
            disabled={isLoading}
            className="flex-1 py-2.5 px-4 bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs sm:text-sm font-semibold rounded-2xl border border-outline-variant/40 transition-colors disabled:opacity-50 motion-press cursor-pointer"
          >
            {defaultCancelText}
          </button>
          <button
            type="button"
            onClick={onConfirm}
            disabled={isLoading}
            className={`flex-1 py-2.5 px-4 text-xs sm:text-sm font-semibold rounded-2xl transition-all shadow-xs flex items-center justify-center gap-1.5 disabled:opacity-50 motion-press cursor-pointer ${
              isDanger
                ? 'bg-rose-600 hover:bg-rose-700 text-white'
                : isWarning
                ? 'bg-amber-600 hover:bg-amber-700 text-white'
                : 'bg-primary hover:bg-primary/90 text-on-primary'
            }`}
          >
            {isLoading ? (
              <span className="material-symbols-outlined text-[16px] animate-spin">
                progress_activity
              </span>
            ) : isDanger ? (
              <span className="material-symbols-outlined text-[16px]">delete</span>
            ) : null}
            <span>{defaultConfirmText}</span>
          </button>
        </div>
      </div>
    </div>
  );

  return typeof document !== 'undefined'
    ? createPortal(modalContent, document.body)
    : modalContent;
};

export interface ConfirmDialogOptions {
  title?: string;
  description: string;
  type?: 'danger' | 'warning' | 'info';
  confirmLabel?: string;
  cancelLabel?: string;
}

export function useConfirmDialog() {
  const [dialogState, setDialogState] = useState<{
    isOpen: boolean;
    title?: string;
    description: string;
    type?: 'danger' | 'warning' | 'info';
    confirmLabel?: string;
    cancelLabel?: string;
    resolve?: (value: boolean) => void;
  }>({
    isOpen: false,
    description: '',
  });

  const confirm = useCallback((options: ConfirmDialogOptions): Promise<boolean> => {
    return new Promise<boolean>((resolve) => {
      setDialogState({
        isOpen: true,
        ...options,
        resolve,
      });
    });
  }, []);

  const handleConfirm = useCallback(() => {
    dialogState.resolve?.(true);
    setDialogState((prev) => ({ ...prev, isOpen: false }));
  }, [dialogState]);

  const handleCancel = useCallback(() => {
    dialogState.resolve?.(false);
    setDialogState((prev) => ({ ...prev, isOpen: false }));
  }, [dialogState]);

  const ConfirmDialog = useCallback(() => {
    return (
      <ConfirmModal
        isOpen={dialogState.isOpen}
        title={dialogState.title}
        description={dialogState.description}
        type={dialogState.type}
        confirmLabel={dialogState.confirmLabel}
        cancelLabel={dialogState.cancelLabel}
        onConfirm={handleConfirm}
        onCancel={handleCancel}
      />
    );
  }, [dialogState, handleConfirm, handleCancel]);

  return { confirm, ConfirmDialog };
}
