import React, { useEffect } from 'react';
import { useTranslation } from 'react-i18next';

export interface AdminFeedbackData {
  type: 'lock' | 'unlock' | 'role' | 'error';
  email?: string;
  customTitle?: string;
  customMessage?: string;
}

interface AdminStatusFeedbackModalProps {
  feedback: AdminFeedbackData | null;
  onClose: () => void;
  autoCloseMs?: number;
}

export const AdminStatusFeedbackModal: React.FC<AdminStatusFeedbackModalProps> = ({
  feedback,
  onClose,
  autoCloseMs = 3500,
}) => {
  const { t } = useTranslation('admin');

  useEffect(() => {
    if (!feedback) return;
    const timer = setTimeout(() => {
      onClose();
    }, autoCloseMs);
    return () => clearTimeout(timer);
  }, [feedback, autoCloseMs, onClose]);

  if (!feedback) return null;

  const isLock = feedback.type === 'lock';
  const isUnlock = feedback.type === 'unlock';
  const isError = feedback.type === 'error';

  const title =
    feedback.customTitle ||
    (isLock
      ? t('feedbackModal.lockTitle', 'Đã khóa tài khoản thành công!')
      : isUnlock
      ? t('feedbackModal.unlockTitle', 'Đã mở khóa tài khoản thành công!')
      : feedback.type === 'role'
      ? t('feedbackModal.roleTitle', 'Cập nhật vai trò thành công!')
      : 'Thông báo');

  const message =
    feedback.customMessage ||
    (isLock
      ? t('feedbackModal.lockDesc', {
          email: feedback.email || '',
          defaultValue: `Tài khoản "${feedback.email}" đã bị chuyển sang trạng thái Bị khóa. Mọi phiên đăng nhập sẽ bị vô hiệu hóa ngay lập tức.`,
        })
      : isUnlock
      ? t('feedbackModal.unlockDesc', {
          email: feedback.email || '',
          defaultValue: `Tài khoản "${feedback.email}" đã được kích hoạt lại. Người dùng có thể đăng nhập và tiếp tục công việc bình thường.`,
        })
      : feedback.type === 'role'
      ? t('feedbackModal.roleDesc', {
          email: feedback.email || '',
          defaultValue: `Tài khoản "${feedback.email}" đã được cập nhật vai trò mới.`,
        })
      : '');

  return (
    <div
      className="fixed inset-0 z-60 flex items-center justify-center p-4 bg-black/45 backdrop-blur-xs animate-fade-in"
      onClick={onClose}
    >
      <div
        className="bg-surface rounded-3xl border border-crisp shadow-2xl w-full max-w-sm p-6 text-center space-y-4 animate-scale-up"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Status Icon with soft glow */}
        <div className="flex justify-center">
          <div
            className={`w-16 h-16 rounded-3xl flex items-center justify-center transition-all ${
              isLock
                ? 'bg-rose-500/10 text-rose-600 ring-8 ring-rose-500/10'
                : isUnlock
                ? 'bg-emerald-500/10 text-emerald-600 ring-8 ring-emerald-500/10'
                : isError
                ? 'bg-amber-500/10 text-amber-600 ring-8 ring-amber-500/10'
                : 'bg-primary/10 text-primary ring-8 ring-primary/10'
            }`}
          >
            <span className="material-symbols-outlined text-[34px]">
              {isLock ? 'lock' : isUnlock ? 'lock_open' : isError ? 'error' : 'check_circle'}
            </span>
          </div>
        </div>

        {/* Text Content */}
        <div className="space-y-1.5">
          <h3 className="text-base font-bold text-on-surface tracking-tight">{title}</h3>
          <p className="text-xs text-outline leading-relaxed px-2">{message}</p>
        </div>

        {/* Action Button */}
        <div className="pt-2">
          <button
            type="button"
            onClick={onClose}
            className={`w-full py-2.5 px-4 rounded-xl text-xs font-semibold shadow-xs transition-all ${
              isLock
                ? 'bg-rose-600 text-white hover:bg-rose-700'
                : isUnlock
                ? 'bg-emerald-600 text-white hover:bg-emerald-700'
                : 'bg-primary text-on-primary hover:bg-primary/90'
            }`}
          >
            {t('feedbackModal.gotIt', 'Đã hiểu')}
          </button>
        </div>
      </div>
    </div>
  );
};
