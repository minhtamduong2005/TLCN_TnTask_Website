import React, { useState, useEffect, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Header } from '@/shared/components/Header';
import { Footer } from '@/shared/components/Footer';
import { useWorkspace } from '../hooks/useWorkspace';
import { workspaceApi } from '../api/workspaceApi';
import {
  WorkspaceDetail,
  WorkspaceInvitation,
  WorkspaceMember,
  WorkspaceRole,
} from '../types';
import { InviteMemberModal } from './InviteMemberModal';
import { useConfirmDialog } from '@/shared/components/ConfirmModal';
import { extractErrorText } from '@/shared/utils/uiMessage';

export const WorkspaceSettingsPage: React.FC = () => {
  const { t } = useTranslation(['workspace', 'common']);
  const navigate = useNavigate();
  const { activeWorkspace, activeWorkspaceId, refreshWorkspaces, isOwner, isManager } = useWorkspace();
  const { confirm, ConfirmDialog } = useConfirmDialog();

  const [activeTab, setActiveTab] = useState<'general' | 'members' | 'invitations'>('general');
  const [workspaceDetail, setWorkspaceDetail] = useState<WorkspaceDetail | null>(null);

  // Form states for general tab
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [avatarUrl, setAvatarUrl] = useState('');
  const [isSavingGeneral, setIsSavingGeneral] = useState(false);
  const [generalSuccess, setGeneralSuccess] = useState(false);
  const [generalError, setGeneralError] = useState<string | null>(null);

  // Delete modal
  const [isDeleteModalOpen, setIsDeleteModalOpen] = useState(false);
  const [deleteConfirmText, setDeleteConfirmText] = useState('');
  const [isDeleting, setIsDeleting] = useState(false);

  // Members tab states
  const [members, setMembers] = useState<WorkspaceMember[]>([]);
  const [isLoadingMembers, setIsLoadingMembers] = useState(false);
  const [searchKeyword, setSearchKeyword] = useState('');
  const [filterRole, setFilterRole] = useState<WorkspaceRole | ''>('');
  const [isInviteModalOpen, setIsInviteModalOpen] = useState(false);

  // Invitations tab states
  const [invitations, setInvitations] = useState<WorkspaceInvitation[]>([]);
  const [isLoadingInvitations, setIsLoadingInvitations] = useState(false);
  const [copiedToken, setCopiedToken] = useState<string | null>(null);

  // Fetch workspace details
  const loadDetail = useCallback(async () => {
    if (!activeWorkspaceId) return;
    try {
      const data = await workspaceApi.getWorkspaceDetail(activeWorkspaceId);
      setWorkspaceDetail(data);
      setName(data.name);
      setDescription(data.description || '');
      setAvatarUrl(data.avatarUrl || '');
    } catch (err) {
      console.error(err);
    }
  }, [activeWorkspaceId]);

  // Fetch members
  const loadMembers = useCallback(async () => {
    if (!activeWorkspaceId) return;
    setIsLoadingMembers(true);
    try {
      const data = await workspaceApi.getMembers(activeWorkspaceId, {
        keyword: searchKeyword || undefined,
        role: filterRole || undefined,
        size: 50,
      });
      setMembers(data.content);
    } catch (err) {
      console.error(err);
    } finally {
      setIsLoadingMembers(false);
    }
  }, [activeWorkspaceId, searchKeyword, filterRole]);

  // Fetch invitations
  const loadInvitations = useCallback(async () => {
    if (!activeWorkspaceId || !isManager) return;
    setIsLoadingInvitations(true);
    try {
      const data = await workspaceApi.getWorkspaceInvitations(activeWorkspaceId);
      setInvitations(data);
    } catch (err) {
      console.error(err);
    } finally {
      setIsLoadingInvitations(false);
    }
  }, [activeWorkspaceId, isManager]);

  useEffect(() => {
    loadDetail();
  }, [loadDetail]);

  useEffect(() => {
    if (activeTab === 'members') {
      loadMembers();
    } else if (activeTab === 'invitations') {
      loadInvitations();
    }
  }, [activeTab, loadMembers, loadInvitations]);

  const handleSaveGeneral = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeWorkspaceId || !name.trim()) return;

    setIsSavingGeneral(true);
    setGeneralError(null);
    setGeneralSuccess(false);
    try {
      await workspaceApi.updateWorkspace(activeWorkspaceId, {
        name: name.trim(),
        description: description.trim() || undefined,
        // #51: gửi chuỗi rỗng để backend xóa ảnh (undefined = giữ nguyên)
        avatarUrl: avatarUrl.trim(),
      });
      setGeneralSuccess(true);
      await refreshWorkspaces();
      setTimeout(() => setGeneralSuccess(false), 3000);
    } catch (err) {
      setGeneralError(extractErrorText(err) ?? t('workspace:settings.general.updateError', 'Lỗi khi lưu thông tin'));
    } finally {
      setIsSavingGeneral(false);
    }
  };

  const handleDeleteWorkspace = async () => {
    if (!activeWorkspaceId || !isOwner) return;
    setIsDeleting(true);
    try {
      await workspaceApi.deleteWorkspace(activeWorkspaceId);
      await refreshWorkspaces();
      navigate('/workspace');
    } catch (err) {
      alert(extractErrorText(err) ?? t('workspace:settings.general.deleteError', 'Không thể xóa Không gian làm việc'));
    } finally {
      setIsDeleting(false);
      setIsDeleteModalOpen(false);
    }
  };

  const handleChangeRole = async (memberId: string, newRole: WorkspaceRole) => {
    if (!activeWorkspaceId || !isOwner) return;
    try {
      await workspaceApi.changeMemberRole(activeWorkspaceId, memberId, { role: newRole });
      loadMembers();
    } catch (err) {
      alert(extractErrorText(err) ?? t('workspace:settings.members.changeRoleError', 'Không thể đổi vai trò'));
    }
  };

  const handleRemoveMember = async (memberId: string) => {
    if (!activeWorkspaceId) return;
    const confirmed = await confirm({
      title: t('workspace:settings.members.removeTitle', 'Loại bỏ thành viên'),
      description: t(
        'workspace:settings.members.confirmRemoveDetailed',
        'Bạn có chắc muốn loại bỏ thành viên này?\n\nLưu ý: Các công việc (Task) chưa hoàn thành mà thành viên này đang đảm nhận sẽ được gỡ phân công (chuyển về Chưa gán) và đánh dấu "Cần phân công lại" để quản lý có thể giao cho người khác.'
      ),
      type: 'danger',
      confirmLabel: t('workspace:settings.members.remove', 'Loại bỏ khỏi nhóm'),
    });
    if (!confirmed) return;
    try {
      await workspaceApi.removeMember(activeWorkspaceId, memberId);
      loadMembers();
    } catch (err) {
      alert(extractErrorText(err) ?? t('workspace:settings.members.removeMemberError', 'Không thể loại bỏ thành viên'));
    }
  };

  const handleLeaveWorkspace = async () => {
    if (!activeWorkspaceId) return;
    const confirmed = await confirm({
      title: t('workspace:settings.members.leaveTitle', 'Rời khỏi Không gian làm việc'),
      description: t(
        'workspace:settings.members.confirmLeaveDetailed',
        'Bạn có chắc muốn rời khỏi Không gian làm việc?\n\nLưu ý: Các công việc (Task) chưa hoàn thành mà bạn đang đảm nhận sẽ được đánh dấu "Cần phân công lại".'
      ),
      type: 'warning',
      confirmLabel: t('workspace:settings.members.leaveWorkspace', 'Rời khỏi không gian làm việc'),
    });
    if (!confirmed) return;
    try {
      await workspaceApi.leaveWorkspace(activeWorkspaceId);
      await refreshWorkspaces();
      navigate('/workspace');
    } catch (err) {
      alert(extractErrorText(err) ?? t('workspace:settings.members.leaveError', 'Không thể rời khỏi Không gian làm việc'));
    }
  };

  const handleCopyLink = (token: string) => {
    const acceptUrl = `${window.location.origin}/workspace/invitations/${token}/accept`;
    navigator.clipboard.writeText(acceptUrl);
    setCopiedToken(token);
    setTimeout(() => setCopiedToken(null), 2500);
  };

  return (
    <div className="bg-surface font-sans text-on-surface min-h-screen flex flex-col justify-between selection:bg-secondary-container selection:text-on-secondary-fixed-variant">
      <Header />

      <main className="w-full flex-1 max-w-[1080px] mx-auto px-gutter-sm lg:px-gutter-lg py-space-lg">
        {/* Breadcrumb / Navigation back */}
        <div className="flex items-center justify-between mb-6">
          <button
            type="button"
            onClick={() => navigate('/workspace')}
            className="flex items-center gap-1.5 text-xs text-on-surface-variant hover:text-on-surface transition-colors"
          >
            <span className="material-symbols-outlined text-[16px]">arrow_back</span>
            <span>{t('workspace:settings.backToWorkspace', 'Quay lại không gian làm việc')}</span>
          </button>
        </div>

        {/* Title */}
        <div className="mb-6">
          <h1 className="text-2xl font-bold tracking-tight text-on-surface">
            {t('workspace:settings.title', 'Cài đặt Không gian làm việc')}
          </h1>
          <p className="text-xs text-on-surface-variant mt-0.5">
            {t('workspace:settings.subtitle', 'Quản lý thông tin chung, thành viên và phân quyền')}
          </p>
        </div>

        {!activeWorkspaceId ? (
          <div className="p-8 text-center bg-surface-container-low rounded-2xl border border-outline-variant/30 my-8 max-w-lg mx-auto">
            <span className="material-symbols-outlined text-[48px] text-outline mb-2">workspaces</span>
            <h3 className="text-base font-semibold text-on-surface">Chưa chọn Không gian làm việc</h3>
            <p className="text-xs text-on-surface-variant mt-1 mb-4">
              Vui lòng đăng nhập hoặc chọn một không gian làm việc để quản lý cài đặt.
            </p>
            <button
              type="button"
              onClick={() => navigate('/workspace')}
              className="px-4 py-2 bg-primary text-on-primary rounded-lg text-xs font-medium hover:bg-primary-container transition-colors"
            >
              Về trang Không gian làm việc
            </button>
          </div>
        ) : !isManager ? (
          <div className="p-8 text-center bg-surface-container-low rounded-2xl border border-outline-variant/30 my-8 max-w-lg mx-auto animate-fade-in shadow-sm">
            <div className="w-16 h-16 rounded-2xl bg-error-container/20 text-error flex items-center justify-center mx-auto mb-3">
              <span className="material-symbols-outlined text-[36px]">shield_person</span>
            </div>
            <h3 className="text-base font-bold text-on-surface">Không có quyền truy cập (403)</h3>
            <p className="text-xs text-on-surface-variant mt-2 mb-6 max-w-md mx-auto leading-relaxed">
              Chỉ <strong>Chủ sở hữu (Owner)</strong> hoặc <strong>Quản lý dự án (Project Manager)</strong> mới có quyền quản lý và thiết lập Không gian làm việc.
            </p>
            <button
              type="button"
              onClick={() => navigate('/workspace')}
              className="px-5 py-2.5 bg-primary text-on-primary rounded-xl text-xs font-semibold hover:bg-primary-container transition-all shadow-sm flex items-center gap-2 mx-auto motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">arrow_back</span>
              <span>Quay lại trang Không gian làm việc</span>
            </button>
          </div>
        ) : (
          <>
            {/* Tabs Header */}
            <div className="flex items-center gap-1 border-b border-outline-variant/30 mb-6">
              <button
                type="button"
                onClick={() => setActiveTab('general')}
                className={`px-4 py-2.5 text-xs font-medium border-b-2 transition-all flex items-center gap-1.5 ${
                  activeTab === 'general'
                    ? 'border-primary text-primary font-semibold'
                    : 'border-transparent text-on-surface-variant hover:text-on-surface'
                }`}
              >
                <span className="material-symbols-outlined text-[16px]">settings</span>
                <span>{t('workspace:settings.tabs.general', 'Cài đặt chung')}</span>
              </button>

          <button
            type="button"
            onClick={() => setActiveTab('members')}
            className={`px-4 py-2.5 text-xs font-medium border-b-2 transition-all flex items-center gap-1.5 ${
              activeTab === 'members'
                ? 'border-primary text-primary font-semibold'
                : 'border-transparent text-on-surface-variant hover:text-on-surface'
            }`}
          >
            <span className="material-symbols-outlined text-[16px]">group</span>
            <span>{t('workspace:settings.tabs.members', 'Thành viên & Phân quyền')}</span>
          </button>

          {isManager && (
            <button
              type="button"
              onClick={() => setActiveTab('invitations')}
              className={`px-4 py-2.5 text-xs font-medium border-b-2 transition-all flex items-center gap-1.5 ${
                activeTab === 'invitations'
                  ? 'border-primary text-primary font-semibold'
                  : 'border-transparent text-on-surface-variant hover:text-on-surface'
              }`}
            >
              <span className="material-symbols-outlined text-[16px]">mail</span>
              <span>{t('workspace:settings.tabs.invitations', 'Lời mời đang chờ')}</span>
            </button>
          )}
        </div>

        {/* Tab 1: General Settings */}
        {activeTab === 'general' && (
          <div className="flex flex-col gap-8 max-w-2xl">
            <div className="p-6 rounded-2xl bg-surface-container-lowest border border-outline-variant/30 shadow-sm">
              <h2 className="text-sm font-bold text-on-surface mb-4">
                {t('workspace:settings.general.header', 'Thông tin cơ bản')}
              </h2>

              <form onSubmit={handleSaveGeneral} className="flex flex-col gap-4">
                <div>
                  <label className="block text-xs font-medium text-on-surface mb-1">
                    {t('workspace:createModal.nameLabel', 'Tên Không gian làm việc')}
                  </label>
                  <input
                    type="text"
                    required
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
                  />
                </div>

                <div>
                  <label className="block text-xs font-medium text-on-surface mb-1">
                    {t('workspace:createModal.descriptionLabel', 'Mô tả')}
                  </label>
                  <textarea
                    rows={3}
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    className="w-full p-3 rounded-lg border border-outline-variant/60 bg-surface text-on-surface text-sm focus:outline-none focus:border-primary transition-colors resize-none"
                  />
                </div>

                {workspaceDetail?.createdAt && (
                  <div className="flex items-center gap-1.5 text-xs text-on-surface-variant">
                    <span className="material-symbols-outlined text-[16px]">calendar_today</span>
                    <span>
                      {t('workspace:settings.general.createdAt', 'Được tạo ngày:')}{' '}
                      {new Date(workspaceDetail.createdAt).toLocaleDateString()}
                    </span>
                  </div>
                )}

                {generalError && (
                  <div className="p-2.5 rounded-lg bg-error-container text-on-error-container text-xs flex items-center gap-2">
                    <span className="material-symbols-outlined text-[16px]">error</span>
                    <span>{generalError}</span>
                  </div>
                )}

                {generalSuccess && (
                  <div className="p-2.5 rounded-lg bg-primary/10 text-primary text-xs flex items-center gap-2">
                    <span className="material-symbols-outlined text-[16px]">check_circle</span>
                    <span>{t('workspace:settings.general.success', 'Cập nhật thông tin thành công!')}</span>
                  </div>
                )}

                {isManager && (
                  <div className="flex justify-end pt-2">
                    <button
                      type="submit"
                      disabled={isSavingGeneral}
                      className="px-5 py-2 text-xs font-medium bg-primary text-on-primary rounded-lg hover:opacity-90 active:scale-[0.98] transition-all shadow-sm flex items-center gap-1.5"
                    >
                      {isSavingGeneral && (
                        <span className="material-symbols-outlined text-[16px] animate-spin">
                          progress_activity
                        </span>
                      )}
                      <span>{isSavingGeneral ? t('workspace:settings.general.saving', 'Đang lưu...') : t('workspace:settings.general.save', 'Lưu thay đổi')}</span>
                    </button>
                  </div>
                )}
              </form>
            </div>

            {/* Danger Zone (Owner only) */}
            {isOwner && (
              <div className="p-6 rounded-2xl bg-error-container/10 border border-error/20">
                <h3 className="text-sm font-bold text-error mb-1">
                  {t('workspace:settings.general.dangerZone', 'Vùng nguy hiểm')}
                </h3>
                <p className="text-xs text-on-surface-variant mb-4 leading-relaxed">
                  {t('workspace:settings.general.deleteDesc')}
                </p>
                <button
                  type="button"
                  onClick={() => setIsDeleteModalOpen(true)}
                  className="px-4 py-2 bg-error text-on-error text-xs font-semibold rounded-lg hover:opacity-90 active:scale-[0.98] transition-all"
                >
                  {t('workspace:settings.general.deleteButton', 'Xóa Không gian làm việc')}
                </button>
              </div>
            )}
          </div>
        )}

        {/* Tab 2: Members & Roles */}
        {activeTab === 'members' && (
          <div className="flex flex-col gap-4">
            <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3">
              <div className="flex items-center gap-2 flex-1 max-w-md">
                <div className="relative flex-1">
                  <span className="material-symbols-outlined absolute left-3 top-2.5 text-on-surface-variant text-[18px]">
                    search
                  </span>
                  <input
                    type="text"
                    value={searchKeyword}
                    onChange={(e) => setSearchKeyword(e.target.value)}
                    placeholder={t('workspace:settings.members.searchPlaceholder', 'Tìm kiếm theo tên hoặc email...')}
                    className="w-full h-9 pl-9 pr-3 rounded-lg border border-outline-variant/60 bg-surface text-on-surface text-xs focus:outline-none focus:border-primary transition-colors"
                  />
                </div>

                <select
                  value={filterRole}
                  onChange={(e) => setFilterRole(e.target.value as WorkspaceRole | '')}
                  className="h-9 px-2.5 rounded-lg border border-outline-variant/60 bg-surface text-on-surface text-xs focus:outline-none focus:border-primary transition-colors cursor-pointer"
                >
                  <option value="">{t('workspace:settings.members.filterRoleAll', 'Tất cả vai trò')}</option>
                  <option value="OWNER">{t('workspace:switcher.role.OWNER', 'Chủ sở hữu')}</option>
                  <option value="PROJECT_MANAGER">{t('workspace:switcher.role.PROJECT_MANAGER', 'Quản lý dự án')}</option>
                  <option value="PROJECT_MEMBER">{t('workspace:switcher.role.PROJECT_MEMBER', 'Thành viên')}</option>
                </select>
              </div>

              <div className="flex items-center gap-2">
                {isManager && (
                  <button
                    type="button"
                    onClick={() => setIsInviteModalOpen(true)}
                    className="px-4 py-2 bg-primary text-on-primary text-xs font-medium rounded-lg hover:opacity-90 active:scale-[0.98] transition-all flex items-center gap-1.5 shadow-sm"
                  >
                    <span className="material-symbols-outlined text-[16px]">person_add</span>
                    <span>{t('workspace:settings.members.inviteButton', 'Mời thành viên')}</span>
                  </button>
                )}
                <button
                  type="button"
                  onClick={handleLeaveWorkspace}
                  className="px-3 py-2 text-error hover:bg-error-container/20 text-xs font-medium rounded-lg transition-colors border border-error/20"
                >
                  {t('workspace:settings.members.leaveWorkspace', 'Rời khỏi không gian')}
                </button>
              </div>
            </div>

            {/* Members Table */}
            <div className="rounded-2xl border border-outline-variant/30 overflow-hidden bg-surface-container-lowest shadow-sm">
              <table className="w-full text-left border-collapse text-xs">
                <thead>
                  <tr className="bg-surface-container/50 border-b border-outline-variant/30 text-on-surface-variant font-medium">
                    <th className="py-3 px-4">{t('workspace:settings.members.thUser', 'Thành viên')}</th>
                    <th className="py-3 px-4">{t('workspace:settings.members.thRole', 'Vai trò')}</th>
                    <th className="py-3 px-4 hidden sm:table-cell">{t('workspace:settings.members.thJoinedAt', 'Ngày tham gia')}</th>
                    <th className="py-3 px-4 text-right">{t('workspace:settings.members.thActions', 'Thao tác')}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-outline-variant/20">
                  {members.map((member) => (
                    <tr key={member.id} className="hover:bg-surface-variant/20 transition-colors">
                      <td className="py-3 px-4">
                        <div className="flex items-center gap-2.5">
                          <div className="w-8 h-8 rounded-full bg-primary/20 text-primary font-bold flex items-center justify-center shrink-0 text-xs">
                            {member.fullName.charAt(0).toUpperCase()}
                          </div>
                          <div>
                            <div className="font-semibold text-on-surface">{member.fullName}</div>
                            <div className="text-[11px] text-on-surface-variant">{member.email}</div>
                          </div>
                        </div>
                      </td>

                      <td className="py-3 px-4">
                        {isOwner && member.role !== 'OWNER' ? (
                          <select
                            value={member.role}
                            onChange={(e) => handleChangeRole(member.id, e.target.value as WorkspaceRole)}
                            className="px-2 py-1 rounded border border-outline-variant/60 bg-surface text-xs text-on-surface cursor-pointer focus:outline-none focus:border-primary"
                          >
                            <option value="PROJECT_MEMBER">{t('workspace:switcher.role.PROJECT_MEMBER', 'Thành viên')}</option>
                            <option value="PROJECT_MANAGER">{t('workspace:switcher.role.PROJECT_MANAGER', 'Quản lý dự án')}</option>
                            <option value="OWNER">{t('workspace:switcher.role.OWNER', 'Chủ sở hữu')}</option>
                          </select>
                        ) : (
                          <span
                            className={`px-2 py-0.5 rounded-full border text-[10px] font-medium ${
                              member.role === 'OWNER'
                                ? 'bg-primary/10 text-primary border-primary/20'
                                : member.role === 'PROJECT_MANAGER'
                                ? 'bg-secondary/10 text-secondary border-secondary/20'
                                : 'bg-surface-variant/40 text-on-surface-variant border-outline-variant/30'
                            }`}
                          >
                            {t(`workspace:switcher.role.${member.role}`, member.role)}
                          </span>
                        )}
                      </td>

                      <td className="py-3 px-4 text-on-surface-variant text-[11px] hidden sm:table-cell">
                        {new Date(member.joinedAt).toLocaleDateString()}
                      </td>

                      <td className="py-3 px-4 text-right">
                        {isManager && member.role !== 'OWNER' && (
                          <button
                            type="button"
                            onClick={() => handleRemoveMember(member.id)}
                            className="p-1 text-on-surface-variant hover:text-error hover:bg-error-container/20 rounded transition-colors"
                            title={t('workspace:settings.members.remove', 'Loại bỏ khỏi nhóm')}
                          >
                            <span className="material-symbols-outlined text-[18px]">person_remove</span>
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                  {members.length === 0 && !isLoadingMembers && (
                    <tr>
                      <td colSpan={4} className="py-8 text-center text-on-surface-variant text-xs">
                        {t('workspace:settings.members.empty', 'Không tìm thấy thành viên nào')}
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {/* Tab 3: Invitations */}
        {activeTab === 'invitations' && (
          <div className="flex flex-col gap-4">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-on-surface">
                {t('workspace:settings.invitations.header', 'Lời mời tham gia đang chờ')}
              </h2>
              <button
                type="button"
                onClick={() => setIsInviteModalOpen(true)}
                className="px-4 py-2 bg-primary text-on-primary text-xs font-medium rounded-lg hover:opacity-90 transition-all flex items-center gap-1.5 shadow-sm"
              >
                <span className="material-symbols-outlined text-[16px]">add</span>
                <span>{t('workspace:settings.members.inviteButton', 'Mời thành viên')}</span>
              </button>
            </div>

            <div className="rounded-2xl border border-outline-variant/30 overflow-hidden bg-surface-container-lowest shadow-sm">
              <table className="w-full text-left border-collapse text-xs">
                <thead>
                  <tr className="bg-surface-container/50 border-b border-outline-variant/30 text-on-surface-variant font-medium">
                    <th className="py-3 px-4">{t('workspace:settings.invitations.thEmail', 'Email')}</th>
                    <th className="py-3 px-4">{t('workspace:settings.invitations.thRole', 'Vai trò dự kiến')}</th>
                    <th className="py-3 px-4">{t('workspace:settings.invitations.thInvitedBy', 'Người mời')}</th>
                    <th className="py-3 px-4">{t('workspace:settings.invitations.thExpiresAt', 'Hạn hiệu lực')}</th>
                    <th className="py-3 px-4 text-right">{t('workspace:settings.invitations.thLink', 'Liên kết')}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-outline-variant/20">
                  {invitations.map((inv) => (
                    <tr key={inv.id} className="hover:bg-surface-variant/20 transition-colors">
                      <td className="py-3 px-4 font-medium text-on-surface">{inv.email}</td>
                      <td className="py-3 px-4">
                        <span className="px-2 py-0.5 rounded-full border text-[10px] bg-secondary/10 text-secondary border-secondary/20">
                          {t(`workspace:switcher.role.${inv.role}`, inv.role)}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-on-surface-variant">{inv.invitedByName}</td>
                      <td className="py-3 px-4 text-on-surface-variant text-[11px]">
                        {new Date(inv.expiresAt).toLocaleDateString()}
                      </td>
                      <td className="py-3 px-4 text-right">
                        <button
                          type="button"
                          onClick={() => handleCopyLink(inv.token)}
                          className="px-2.5 py-1 text-xs bg-surface-variant/40 hover:bg-primary hover:text-on-primary rounded-lg transition-colors inline-flex items-center gap-1"
                        >
                          <span className="material-symbols-outlined text-[14px]">
                            {copiedToken === inv.token ? 'done' : 'content_copy'}
                          </span>
                          <span>{copiedToken === inv.token ? t('workspace:settings.invitations.copied', 'Đã chép') : t('workspace:settings.invitations.copyLink', 'Sao chép link')}</span>
                        </button>
                      </td>
                    </tr>
                  ))}
                  {invitations.length === 0 && !isLoadingInvitations && (
                    <tr>
                      <td colSpan={5} className="py-8 text-center text-on-surface-variant text-xs">
                        {t('workspace:settings.invitations.empty', 'Không có lời mời nào đang chờ')}
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}
          </>
        )}
      </main>

      {/* Delete Confirmation Modal */}
      {isDeleteModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in">
          <div className="w-full max-w-md bg-surface text-on-surface rounded-2xl border border-error/30 shadow-2xl p-6">
            <h3 className="text-base font-bold text-error mb-2">
              {t('workspace:settings.general.confirmDeleteTitle', 'Xác nhận xóa Không gian làm việc')}
            </h3>
            <p className="text-xs text-on-surface-variant mb-4">
              {t('workspace:settings.general.confirmDeleteDesc', { name: activeWorkspace?.name })}
            </p>
            <input
              type="text"
              value={deleteConfirmText}
              onChange={(e) => setDeleteConfirmText(e.target.value)}
              placeholder={activeWorkspace?.name}
              className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm mb-4 focus:outline-none focus:border-error"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => {
                  setIsDeleteModalOpen(false);
                  setDeleteConfirmText('');
                }}
                className="px-4 py-2 text-xs font-medium text-on-surface-variant hover:bg-surface-variant/40 rounded-lg"
              >
                {t('common:actions.cancel', 'Hủy')}
              </button>
              <button
                type="button"
                disabled={isDeleting || deleteConfirmText !== activeWorkspace?.name}
                onClick={handleDeleteWorkspace}
                className="px-4 py-2 text-xs font-semibold bg-error text-on-error rounded-lg disabled:opacity-40"
              >
                {isDeleting ? t('workspace:settings.general.deleting', 'Đang xóa...') : t('workspace:settings.general.confirmDeleteButton', 'Xóa')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Invite Member Modal */}
      {activeWorkspaceId && (
        <InviteMemberModal
          workspaceId={activeWorkspaceId}
          isOpen={isInviteModalOpen}
          onClose={() => setIsInviteModalOpen(false)}
          onSuccess={() => {
            loadMembers();
            loadInvitations();
          }}
        />
      )}

      <ConfirmDialog />
      <Footer />
    </div>
  );
};
