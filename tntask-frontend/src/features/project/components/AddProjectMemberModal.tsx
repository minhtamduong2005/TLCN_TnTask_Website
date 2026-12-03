import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { workspaceApi } from '@/features/workspace/api/workspaceApi';
import { WorkspaceMember } from '@/features/workspace/types';
import { projectApi } from '../api/projectApi';
import { ProjectMember, ProjectRole } from '../types';
import { formatUiMessage, uiError, type UiMessage } from '@/shared/utils/uiMessage';

interface AddProjectMemberModalProps {
  isOpen: boolean;
  workspaceId: string;
  projectId: string;
  existingMembers: ProjectMember[];
  onClose: () => void;
  onSuccess: (newMember: ProjectMember) => void;
}

export const AddProjectMemberModal: React.FC<AddProjectMemberModalProps> = ({
  isOpen,
  workspaceId,
  projectId,
  existingMembers,
  onClose,
  onSuccess,
}) => {
  const { t } = useTranslation(['project', 'common']);

  const [availableWorkspaceMembers, setAvailableWorkspaceMembers] = useState<WorkspaceMember[]>([]);
  const [selectedUserId, setSelectedUserId] = useState<string>('');
  const [selectedRole, setSelectedRole] = useState<ProjectRole>('PROJECT_MEMBER');
  const [isLoadingList, setIsLoadingList] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<UiMessage | null>(null);

  useEffect(() => {
    if (!isOpen) return;

    const fetchWorkspaceMembers = async () => {
      setIsLoadingList(true);
      setError(null);
      try {
        const res = await workspaceApi.getMembers(workspaceId, { size: 100 });
        const existingUserIds = new Set(existingMembers.map((m) => m.userId));
        // Lọc những thành viên active trong workspace và chưa có trong project
        const eligible = (res.content || []).filter(
          (m) => m.status === 'ACTIVE' && !existingUserIds.has(m.userId)
        );
        setAvailableWorkspaceMembers(eligible);
        if (eligible.length > 0) {
          setSelectedUserId(eligible[0].userId);
        } else {
          setSelectedUserId('');
        }
      } catch (err) {
        setError(uiError(err, 'project:errors.loadWorkspaceMembers', 'Không thể tải danh sách thành viên workspace'));
      } finally {
        setIsLoadingList(false);
      }
    };

    fetchWorkspaceMembers();
  }, [isOpen, workspaceId, existingMembers]);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedUserId) return;

    setIsSubmitting(true);
    setError(null);
    try {
      const added = await projectApi.addProjectMember(projectId, {
        userId: selectedUserId,
        role: selectedRole,
      });
      onSuccess(added);
      onClose();
    } catch (err) {
      setError(uiError(err, 'project:errors.addMember', 'Lỗi khi thêm thành viên vào dự án'));
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in">
      <div className="w-full max-w-lg bg-surface text-on-surface rounded-2xl border border-outline-variant/30 shadow-2xl p-6 relative overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between mb-4 pb-3 border-b border-outline-variant/30">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-primary/10 text-primary flex items-center justify-center">
              <span className="material-symbols-outlined text-[22px]">person_add</span>
            </div>
            <div>
              <h3 className="text-lg font-semibold text-on-surface">
                {t('project:addMember', 'Thêm thành viên vào dự án')}
              </h3>
              <p className="text-xs text-on-surface-variant">
                {t('project:addMemberSubtitle', 'Chọn từ danh sách thành viên hiện có của Không gian làm việc')}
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

        {/* Content */}
        {isLoadingList ? (
          <div className="py-8 flex flex-col items-center justify-center gap-2 text-on-surface-variant">
            <span className="material-symbols-outlined text-[28px] animate-spin">progress_activity</span>
            <span className="text-xs">{t('project:loadingWorkspaceMembers', 'Đang tải danh sách thành viên Không gian làm việc...')}</span>
          </div>
        ) : availableWorkspaceMembers.length === 0 ? (
          <div className="py-8 text-center">
            <div className="w-12 h-12 rounded-full bg-surface-container-high mx-auto flex items-center justify-center text-on-surface-variant mb-2">
              <span className="material-symbols-outlined text-[24px]">group_off</span>
            </div>
            <p className="text-sm font-medium text-on-surface">{t('project:noAvailableMembers', 'Không có thành viên mới để thêm')}</p>
            <p className="text-xs text-on-surface-variant mt-1 max-w-sm mx-auto">
              {t('project:allMembersAlreadyAdded', 'Tất cả thành viên trong Không gian làm việc hiện đã được thêm vào Dự án này, hoặc chưa có thành viên nào khác.')}
            </p>
            <div className="mt-4">
              <button
                type="button"
                onClick={onClose}
                className="px-4 py-2 text-xs font-medium rounded-lg bg-surface-container-high text-on-surface hover:bg-surface-container-highest transition-colors"
              >
                {t('common:actions.close', 'Đóng')}
              </button>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="flex flex-col gap-4">
            <div>
              <label className="block text-xs font-medium text-on-surface mb-1">
                {t('project:availableWorkspaceMembers', 'Thành viên Không gian làm việc')} <span className="text-primary">*</span>
              </label>
              <select
                value={selectedUserId}
                onChange={(e) => setSelectedUserId(e.target.value)}
                className="w-full h-11 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors cursor-pointer"
              >
                {availableWorkspaceMembers.map((m) => (
                  <option key={m.userId} value={m.userId}>
                    {m.fullName} ({m.email})
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="block text-xs font-medium text-on-surface mb-1">
                {t('project:thRole', 'Vai trò trong dự án')} <span className="text-primary">*</span>
              </label>
              <div className="grid grid-cols-2 gap-3 mt-1">
                <label
                  className={`p-3 rounded-xl border flex flex-col gap-1 cursor-pointer transition-colors ${
                    selectedRole === 'PROJECT_MEMBER'
                      ? 'border-primary bg-primary/5 text-primary'
                      : 'border-outline-variant/40 bg-surface-container-lowest text-on-surface hover:border-outline-variant'
                  }`}
                >
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold">{t('project:roleProjectMember', 'Thành viên dự án')}</span>
                    <input
                      type="radio"
                      name="role"
                      value="PROJECT_MEMBER"
                      checked={selectedRole === 'PROJECT_MEMBER'}
                      onChange={() => setSelectedRole('PROJECT_MEMBER')}
                      className="accent-primary"
                    />
                  </div>
                  <span className="text-[11px] text-on-surface-variant font-normal">
                    {t('project:memberRoleDesc', 'Thực hiện task, tham gia chat & meeting')}
                  </span>
                </label>

                <label
                  className={`p-3 rounded-xl border flex flex-col gap-1 cursor-pointer transition-colors ${
                    selectedRole === 'PROJECT_MANAGER'
                      ? 'border-primary bg-primary/5 text-primary'
                      : 'border-outline-variant/40 bg-surface-container-lowest text-on-surface hover:border-outline-variant'
                  }`}
                >
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold">{t('project:roleProjectManager', 'Trưởng dự án (PM)')}</span>
                    <input
                      type="radio"
                      name="role"
                      value="PROJECT_MANAGER"
                      checked={selectedRole === 'PROJECT_MANAGER'}
                      onChange={() => setSelectedRole('PROJECT_MANAGER')}
                      className="accent-primary"
                    />
                  </div>
                  <span className="text-[11px] text-on-surface-variant font-normal">
                    {t('project:pmRoleDesc', 'Toàn quyền quản lý sprint, task, thành viên & AI')}
                  </span>
                </label>
              </div>
            </div>

            {error && (
              <div className="p-3 rounded-lg bg-error-container/20 border border-error/30 text-error text-xs flex items-center gap-2">
                <span className="material-symbols-outlined text-[18px]">error</span>
                <span>{formatUiMessage(t, error)}</span>
              </div>
            )}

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
                disabled={isSubmitting || !selectedUserId}
                className="px-5 py-2 rounded-lg text-sm font-medium bg-primary text-on-primary hover:bg-primary/90 disabled:opacity-50 transition-colors flex items-center gap-2"
              >
                {isSubmitting && (
                  <span className="material-symbols-outlined text-[16px] animate-spin">
                    progress_activity
                  </span>
                )}
                {t('project:addMember', 'Thêm vào dự án')}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
};
