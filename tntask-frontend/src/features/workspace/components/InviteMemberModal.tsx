import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { workspaceApi } from '../api/workspaceApi';
import { WorkspaceInvitation, WorkspaceRole } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface InviteMemberModalProps {
  workspaceId: string;
  isOpen: boolean;
  onClose: () => void;
  onSuccess?: (invitation: WorkspaceInvitation) => void;
}

export const InviteMemberModal: React.FC<InviteMemberModalProps> = ({
  workspaceId,
  isOpen,
  onClose,
  onSuccess,
}) => {
  const { t } = useTranslation(['workspace', 'common']);
  const [email, setEmail] = useState('');
  const [role, setRole] = useState<WorkspaceRole>('PROJECT_MEMBER');
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successResult, setSuccessResult] = useState<WorkspaceInvitation | null>(null);
  const [copied, setCopied] = useState(false);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!email.trim()) return;

    setIsLoading(true);
    setError(null);
    try {
      const invitation = await workspaceApi.inviteMember(workspaceId, {
        email: email.trim(),
        role,
      });
      setSuccessResult(invitation);
      onSuccess?.(invitation);
    } catch (err) {
      setError(extractErrorText(err) ?? t('workspace:inviteModal.inviteError', 'Không thể gửi lời mời'));
    } finally {
      setIsLoading(false);
    }
  };

  const handleCopyLink = () => {
    if (!successResult) return;
    const acceptUrl = `${window.location.origin}/workspace/invitations/${successResult.token}/accept`;
    navigator.clipboard.writeText(acceptUrl);
    setCopied(true);
    setTimeout(() => setCopied(false), 2500);
  };

  const handleResetAndClose = () => {
    setEmail('');
    setRole('PROJECT_MEMBER');
    setError(null);
    setSuccessResult(null);
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in">
      <div className="w-full max-w-md bg-surface text-on-surface rounded-2xl border border-outline-variant/30 shadow-2xl p-6 relative overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between mb-4 pb-3 border-b border-outline-variant/30">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-secondary/10 text-secondary flex items-center justify-center">
              <span className="material-symbols-outlined text-[22px]">person_add</span>
            </div>
            <div>
              <h3 className="text-lg font-semibold text-on-surface">
                {t('workspace:inviteModal.title', 'Mời thành viên vào Không gian làm việc')}
              </h3>
              <p className="text-xs text-on-surface-variant">
                {t('workspace:inviteModal.subtitle', 'Gửi lời mời qua email để thành viên gia nhập đội ngũ')}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={handleResetAndClose}
            className="p-1 rounded-lg hover:bg-surface-variant/40 text-on-surface-variant transition-colors"
          >
            <span className="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        {/* Success View */}
        {successResult ? (
          <div className="flex flex-col gap-4 py-2">
            <div className="p-3 bg-primary/10 rounded-xl border border-primary/20 text-xs text-primary flex items-start gap-2">
              <span className="material-symbols-outlined text-[18px] shrink-0">check_circle</span>
              <div>
                <p className="font-semibold">{t('workspace:inviteModal.success', 'Đã tạo và gửi lời mời thành công!')}</p>
                <p className="text-[11px] text-on-surface-variant mt-0.5">
                  {t('workspace:inviteModal.emailNotice', 'Email nhận lời mời:')}{' '}
                  <span className="font-medium text-on-surface">{successResult.email}</span>
                </p>
              </div>
            </div>

            <div className="flex flex-col gap-1.5">
              <label className="text-xs font-medium text-on-surface">
                {t('workspace:inviteModal.directLinkNotice', 'Liên kết chấp nhận lời mời trực tiếp:')}
              </label>
              <div className="flex items-center gap-2">
                <input
                  type="text"
                  readOnly
                  value={`${window.location.origin}/workspace/invitations/${successResult.token}/accept`}
                  className="w-full h-9 px-2.5 text-xs bg-surface-container-lowest border border-outline-variant/50 rounded-lg text-on-surface select-all"
                />
                <button
                  type="button"
                  onClick={handleCopyLink}
                  className="px-3 h-9 bg-primary text-on-primary text-xs rounded-lg hover:opacity-90 transition-opacity shrink-0 flex items-center gap-1"
                >
                  <span className="material-symbols-outlined text-[14px]">
                    {copied ? 'done' : 'content_copy'}
                  </span>
                  <span>{copied ? t('workspace:settings.invitations.copied', 'Đã sao chép') : t('workspace:settings.invitations.copyLink', 'Sao chép')}</span>
                </button>
              </div>
            </div>

            <div className="flex justify-end pt-2">
              <button
                type="button"
                onClick={handleResetAndClose}
                className="px-4 py-2 bg-surface-variant/40 hover:bg-surface-variant/70 text-on-surface text-xs font-medium rounded-lg transition-colors"
              >
                {t('common:actions.close', 'Đóng')}
              </button>
            </div>
          </div>
        ) : (
          /* Input Form */
          <form onSubmit={handleSubmit} className="flex flex-col gap-4">
            <div>
              <label className="block text-xs font-medium text-on-surface mb-1">
                {t('workspace:inviteModal.emailLabel', 'Địa chỉ Email')}{' '}
                <span className="text-primary">*</span>
              </label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder={t('workspace:inviteModal.emailPlaceholder', 'colleague@company.com')}
                className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-on-surface mb-1">
                {t('workspace:inviteModal.roleLabel', 'Vai trò dự kiến')}{' '}
                <span className="text-primary">*</span>
              </label>
              <div className="grid grid-cols-2 gap-2">
                <button
                  type="button"
                  onClick={() => setRole('PROJECT_MEMBER')}
                  className={`p-3 rounded-xl border text-left text-xs transition-all ${
                    role === 'PROJECT_MEMBER'
                      ? 'border-primary bg-primary/10 text-primary font-medium'
                      : 'border-outline-variant/60 hover:bg-surface-variant/30 text-on-surface'
                  }`}
                >
                  <div className="font-semibold">{t('workspace:switcher.role.PROJECT_MEMBER', 'Thành viên')}</div>
                  <div className="text-[10px] text-on-surface-variant mt-0.5">
                    {t('workspace:inviteModal.memberRoleDesc', 'Tham gia thực hiện công việc')}
                  </div>
                </button>

                <button
                  type="button"
                  onClick={() => setRole('PROJECT_MANAGER')}
                  className={`p-3 rounded-xl border text-left text-xs transition-all ${
                    role === 'PROJECT_MANAGER'
                      ? 'border-secondary bg-secondary/10 text-secondary font-medium'
                      : 'border-outline-variant/60 hover:bg-surface-variant/30 text-on-surface'
                  }`}
                >
                  <div className="font-semibold">{t('workspace:switcher.role.PROJECT_MANAGER', 'Quản lý dự án')}</div>
                  <div className="text-[10px] text-on-surface-variant mt-0.5">
                    {t('workspace:inviteModal.managerRoleDesc', 'Quản lý dự án & mời thành viên')}
                  </div>
                </button>
              </div>
            </div>

            {error && (
              <div className="p-2.5 rounded-lg bg-error-container text-on-error-container text-xs flex items-center gap-2">
                <span className="material-symbols-outlined text-[16px]">error</span>
                <span>{error}</span>
              </div>
            )}

            <div className="flex items-center justify-end gap-2 pt-2">
              <button
                type="button"
                disabled={isLoading}
                onClick={handleResetAndClose}
                className="px-4 py-2 text-xs font-medium text-on-surface-variant hover:bg-surface-variant/40 rounded-lg transition-colors"
              >
                {t('common:actions.cancel', 'Hủy')}
              </button>
              <button
                type="submit"
                disabled={isLoading || !email.trim()}
                className="px-5 py-2 text-xs font-medium bg-primary text-on-primary rounded-lg hover:opacity-90 active:scale-[0.98] transition-all shadow-sm flex items-center gap-1.5 disabled:opacity-50"
              >
                {isLoading && (
                  <span className="material-symbols-outlined text-[16px] animate-spin">
                    progress_activity
                  </span>
                )}
                <span>
                  {isLoading
                    ? t('workspace:inviteModal.submitting', 'Đang gửi...')
                    : t('workspace:inviteModal.submit', 'Gửi lời mời')}
                </span>
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
};
