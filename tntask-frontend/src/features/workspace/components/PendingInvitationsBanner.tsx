import React, { useState, useEffect, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import { workspaceApi } from '../api/workspaceApi';
import { useWorkspace } from '../hooks/useWorkspace';
import { WorkspaceInvitation } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

export const PendingInvitationsBanner: React.FC = () => {
  const { t } = useTranslation(['workspace', 'common']);
  const { refreshWorkspaces, setActiveWorkspaceId } = useWorkspace();
  const [invitations, setInvitations] = useState<WorkspaceInvitation[]>([]);
  const [loadingToken, setLoadingToken] = useState<string | null>(null);

  const fetchInvitations = useCallback(async () => {
    try {
      const data = await workspaceApi.getMyPendingInvitations();
      setInvitations(data);
    } catch {
      // Ignore if not logged in
    }
  }, []);

  useEffect(() => {
    fetchInvitations();
  }, [fetchInvitations]);

  if (invitations.length === 0) return null;

  const handleAccept = async (token: string) => {
    setLoadingToken(token);
    try {
      const workspace = await workspaceApi.acceptInvitation(token);
      await refreshWorkspaces();
      setActiveWorkspaceId(workspace.id);
      fetchInvitations();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể chấp nhận lời mời');
    } finally {
      setLoadingToken(null);
    }
  };

  const handleReject = async (token: string) => {
    setLoadingToken(token);
    try {
      await workspaceApi.rejectInvitation(token);
      fetchInvitations();
    } catch (err) {
      alert(extractErrorText(err) ?? 'Không thể từ chối lời mời');
    } finally {
      setLoadingToken(null);
    }
  };

  return (
    <div className="w-full flex flex-col gap-2 mb-4 animate-fade-in">
      {invitations.map((inv) => (
        <div
          key={inv.id}
          className="p-3 sm:p-4 rounded-xl border border-secondary/30 bg-secondary-container/10 flex flex-col sm:flex-row sm:items-center justify-between gap-3 shadow-xs"
        >
          <div className="flex items-center gap-3">
            <div className="w-9 h-9 rounded-xl bg-secondary/15 text-secondary flex items-center justify-center shrink-0">
              <span className="material-symbols-outlined text-[20px]">mark_email_unread</span>
            </div>
            <div>
              <div className="text-xs font-semibold text-on-surface">
                {t('workspace:invitationsBanner.title', 'Lời mời tham gia Không gian làm việc')}
              </div>
              <div className="text-xs text-on-surface-variant">
                {t('workspace:invitationsBanner.from', {
                  inviter: inv.invitedByName,
                  workspace: inv.workspaceName,
                  role: t(`workspace:switcher.role.${inv.role}`, inv.role),
                })}
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2 self-end sm:self-center">
            <button
              type="button"
              disabled={loadingToken === inv.token}
              onClick={() => handleReject(inv.token)}
              className="px-3 py-1.5 text-xs text-on-surface-variant hover:text-error hover:bg-error-container/20 rounded-lg transition-colors"
            >
              {t('workspace:invitationsBanner.reject', 'Từ chối')}
            </button>
            <button
              type="button"
              disabled={loadingToken === inv.token}
              onClick={() => handleAccept(inv.token)}
              className="px-4 py-1.5 text-xs font-medium bg-primary text-on-primary rounded-lg hover:opacity-90 active:scale-[0.98] transition-all shadow-2xs flex items-center gap-1"
            >
              {loadingToken === inv.token && (
                <span className="material-symbols-outlined text-[14px] animate-spin">
                  progress_activity
                </span>
              )}
              <span>{t('workspace:invitationsBanner.accept', 'Chấp nhận')}</span>
            </button>
          </div>
        </div>
      ))}
    </div>
  );
};
