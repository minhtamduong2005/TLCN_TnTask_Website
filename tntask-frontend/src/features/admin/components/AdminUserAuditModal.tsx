import React, { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { adminApi } from '../api/adminApi';
import { AdminUserDetail } from '../types';
import { authApi } from '@/features/auth/api/authApi';
import { AdminStatusFeedbackModal, AdminFeedbackData } from './AdminStatusFeedbackModal';
import { AdminConfirmModal } from './AdminConfirmModal';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface AdminUserAuditModalProps {
  userId: string;
  isOpen: boolean;
  onClose: () => void;
  onUserUpdated?: () => void;
}

export const AdminUserAuditModal: React.FC<AdminUserAuditModalProps> = ({
  userId,
  isOpen,
  onClose,
  onUserUpdated,
}) => {
  const { t, i18n } = useTranslation('admin');
  const currentAdmin = authApi.getStoredUser();
  const [userDetail, setUserDetail] = useState<AdminUserDetail | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [isActionLoading, setIsActionLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<'workspaces' | 'projects'>('workspaces');
  const [feedbackData, setFeedbackData] = useState<AdminFeedbackData | null>(null);

  // Confirmation Modal state
  const [confirmData, setConfirmData] = useState<{
    type: 'lock' | 'unlock' | 'role';
    title: string;
    description: string;
    confirmLabel?: string;
  } | null>(null);

  const fetchUserDetail = async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await adminApi.getUserDetail(userId);
      setUserDetail(data);
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Không thể tải chi tiết người dùng');
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (isOpen && userId) {
      fetchUserDetail();
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [isOpen, userId]);

  if (!isOpen) return null;

  const isSelf = currentAdmin?.id === userId;

  const handleInitiateToggleLock = () => {
    if (!userDetail || isSelf) return;
    const newStatus = userDetail.status === 'ACTIVE' ? 'LOCKED' : 'ACTIVE';
    setConfirmData({
      type: newStatus === 'LOCKED' ? 'lock' : 'unlock',
      title:
        newStatus === 'LOCKED'
          ? t('confirmModal.lockTitle', 'Xác nhận khóa tài khoản?')
          : t('confirmModal.unlockTitle', 'Xác nhận mở khóa tài khoản?'),
      description:
        newStatus === 'LOCKED'
          ? t('confirmModal.lockDesc', {
              email: userDetail.email,
              defaultValue: `Bạn có chắc chắn muốn khóa tài khoản "${userDetail.email}"? Tài khoản này sẽ bị vô hiệu hóa quyền đăng nhập ngay lập tức.`,
            })
          : t('confirmModal.unlockDesc', {
              email: userDetail.email,
              defaultValue: `Bạn có chắc chắn muốn mở khóa tài khoản "${userDetail.email}"? Người dùng sẽ có thể đăng nhập lại vào hệ thống.`,
            }),
      confirmLabel:
        newStatus === 'LOCKED'
          ? t('confirmModal.lockButton', 'Khóa tài khoản')
          : t('confirmModal.unlockButton', 'Mở khóa tài khoản'),
    });
  };

  const handleInitiateToggleRole = () => {
    if (!userDetail || isSelf) return;
    const newRole = userDetail.systemRole === 'SYSTEM_ADMIN' ? 'USER' : 'SYSTEM_ADMIN';
    const roleLabel = newRole === 'SYSTEM_ADMIN' ? 'System Administrator' : 'Standard User';
    setConfirmData({
      type: 'role',
      title: t('confirmModal.roleTitle', 'Xác nhận đổi vai trò hệ thống?'),
      description: t('confirmModal.roleDesc', {
        name: userDetail.fullName,
        role: roleLabel,
        defaultValue: `Bạn có chắc chắn muốn đổi vai trò của "${userDetail.fullName}" thành ${roleLabel}?`,
      }),
      confirmLabel: t('confirmModal.roleButton', 'Xác nhận đổi'),
    });
  };

  const handleExecuteConfirm = async () => {
    if (!confirmData || !userDetail) return;
    const actionType = confirmData.type;
    setConfirmData(null);

    if (actionType === 'lock' || actionType === 'unlock') {
      const newStatus = actionType === 'lock' ? 'LOCKED' : 'ACTIVE';
      const actionName = newStatus === 'LOCKED' ? 'khóa' : 'mở khóa';
      const oldStatus = userDetail.status;
      setUserDetail({ ...userDetail, status: newStatus });
      setIsActionLoading(true);
      setErrorMessage(null);
      setSuccessMessage(null);
      try {
        const updated = await adminApi.updateUserStatus(userId, newStatus);
        setUserDetail(updated);
        setSuccessMessage(t('users.successAction', { action: actionName }));
        setFeedbackData({
          type: newStatus === 'LOCKED' ? 'lock' : 'unlock',
          email: userDetail.email,
        });
        if (onUserUpdated) onUserUpdated();
      } catch (err) {
        setUserDetail((prev) => (prev ? { ...prev, status: oldStatus } : prev));
        setErrorMessage(extractErrorText(err) ?? `Thao tác ${actionName} thất bại`);
      } finally {
        setIsActionLoading(false);
      }
    } else if (actionType === 'role') {
      const newRole = userDetail.systemRole === 'SYSTEM_ADMIN' ? 'USER' : 'SYSTEM_ADMIN';
      setIsActionLoading(true);
      setErrorMessage(null);
      setSuccessMessage(null);
      try {
        const updated = await adminApi.updateSystemRole(userId, newRole);
        setUserDetail(updated);
        setSuccessMessage(`Đã cập nhật vai trò thành công!`);
        setFeedbackData({
          type: 'role',
          email: userDetail.email,
        });
        if (onUserUpdated) onUserUpdated();
      } catch (err) {
        setErrorMessage(extractErrorText(err) ?? 'Cập nhật vai trò thất bại');
      } finally {
        setIsActionLoading(false);
      }
    }
  };

  const formatDate = (isoString?: string) => {
    if (!isoString) return '—';
    try {
      const locale = i18n.language === 'en' ? 'en-US' : 'vi-VN';
      return new Date(isoString).toLocaleDateString(locale, {
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
      });
    } catch {
      return isoString;
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs animate-fade-in">
      <div className="bg-surface rounded-3xl border border-crisp shadow-2xl w-full max-w-3xl max-h-[90vh] flex flex-col overflow-hidden animate-scale-up">
        {/* Modal Header */}
        <div className="p-6 border-b border-crisp flex items-start justify-between bg-surface-card">
          <div className="flex items-center gap-4">
            {userDetail?.avatarUrl ? (
              <img
                src={userDetail.avatarUrl}
                alt={userDetail.fullName}
                className="w-14 h-14 rounded-2xl object-cover ring-2 ring-primary/20 shadow-xs"
              />
            ) : (
              <div className="w-14 h-14 rounded-2xl bg-primary/10 text-primary flex items-center justify-center font-bold text-xl">
                {userDetail ? userDetail.fullName.charAt(0).toUpperCase() : '?'}
              </div>
            )}

            <div>
              <div className="flex items-center gap-2 flex-wrap">
                <h2 className="text-lg font-bold text-on-surface">
                  {userDetail?.fullName || t('auditModal.title', 'Đang tải thông tin...')}
                </h2>

                {userDetail && (
                  <>
                    <span
                      className={`inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold ${
                        userDetail.status === 'ACTIVE'
                          ? 'bg-emerald-500/10 text-emerald-700 border border-emerald-500/20'
                          : 'bg-rose-500/10 text-rose-700 border border-rose-500/20'
                      }`}
                    >
                      {userDetail.status === 'ACTIVE'
                        ? t('auditModal.active', 'Đang hoạt động')
                        : t('auditModal.locked', 'Đã bị khóa')}
                    </span>

                    <span
                      className={`inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold ${
                        userDetail.systemRole === 'SYSTEM_ADMIN'
                          ? 'bg-purple-500/10 text-purple-700 border border-purple-500/20'
                          : 'bg-blue-500/10 text-blue-700 border border-blue-500/20'
                      }`}
                    >
                      {userDetail.systemRole === 'SYSTEM_ADMIN' ? 'System Admin' : 'User'}
                    </span>
                  </>
                )}
              </div>

              <p className="text-xs font-mono text-outline mt-0.5">{userDetail?.email}</p>
              <p className="text-[11px] text-outline mt-1">
                {t('auditModal.createdAt', { date: formatDate(userDetail?.createdAt) })}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-xl text-outline hover:text-on-surface hover:bg-surface transition-colors"
          >
            <span className="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        {/* Modal Alerts */}
        <div className="px-6 pt-4 space-y-2">
          {errorMessage && (
            <div className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/20 text-rose-700 text-xs flex items-center gap-2">
              <span className="material-symbols-outlined text-[16px]">error</span>
              <span>{errorMessage}</span>
            </div>
          )}

          {successMessage && (
            <div className="p-3 rounded-xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-700 text-xs flex items-center gap-2">
              <span className="material-symbols-outlined text-[16px]">check_circle</span>
              <span>{successMessage}</span>
            </div>
          )}

          {/* Audit Rule Notice */}
          <div className="p-3.5 rounded-2xl bg-amber-500/10 border border-amber-500/20 text-amber-900 text-xs flex items-start gap-2.5">
            <span className="material-symbols-outlined text-[18px] text-amber-600 shrink-0 mt-0.5">
              security
            </span>
            <div>
              <strong className="font-semibold">{t('auditModal.noticeTitle', 'Chế độ kiểm toán chỉ đọc (Read-only Audit View):')}</strong>
              <p className="text-amber-800/90 mt-0.5 leading-relaxed text-[11px]">
                {t('auditModal.noticeDesc', 'Dữ liệu phân quyền bên dưới phục vụ mục đích kiểm toán an toàn thông tin và bàn giao tài khoản (Offboarding). Quản trị viên hệ thống có thể đối chiếu vai trò nhưng không truy cập nội dung công việc nội bộ.')}
              </p>
            </div>
          </div>
        </div>

        {/* Tabs Selection */}
        <div className="px-6 pt-4 border-b border-crisp flex items-center gap-4">
          <button
            type="button"
            onClick={() => setActiveTab('workspaces')}
            className={`pb-2 text-xs font-semibold flex items-center gap-1.5 transition-all border-b-2 ${
              activeTab === 'workspaces'
                ? 'border-primary text-primary'
                : 'border-transparent text-outline hover:text-on-surface'
            }`}
          >
            <span className="material-symbols-outlined text-[16px]">corporate_fare</span>
            <span>{t('auditModal.tabs.workspaces', { count: userDetail?.workspaces.length || 0 })}</span>
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('projects')}
            className={`pb-2 text-xs font-semibold flex items-center gap-1.5 transition-all border-b-2 ${
              activeTab === 'projects'
                ? 'border-primary text-primary'
                : 'border-transparent text-outline hover:text-on-surface'
            }`}
          >
            <span className="material-symbols-outlined text-[16px]">folder</span>
            <span>{t('auditModal.tabs.projects', { count: userDetail?.projects.length || 0 })}</span>
          </button>
        </div>

        {/* Modal Body / Tab Content */}
        <div className="p-6 flex-1 overflow-y-auto">
          {isLoading ? (
            <div className="py-12 flex flex-col items-center justify-center text-outline gap-2">
              <span className="material-symbols-outlined text-[32px] animate-spin text-primary">
                progress_activity
              </span>
              <span className="text-xs">{t('auditModal.loading', 'Đang tải hồ sơ phân quyền...')}</span>
            </div>
          ) : activeTab === 'workspaces' ? (
            /* Workspaces List */
            userDetail?.workspaces && userDetail.workspaces.length > 0 ? (
              <div className="border border-crisp rounded-2xl overflow-hidden shadow-2xs">
                <table className="w-full text-left text-xs">
                  <thead className="bg-surface-card border-b border-crisp text-outline uppercase font-semibold text-[10px] tracking-wider">
                    <tr>
                      <th className="px-4 py-3">{t('auditModal.th.workspaceName', 'Tên Workspace')}</th>
                      <th className="px-4 py-3">{t('auditModal.th.role', 'Vai trò')}</th>
                      <th className="px-4 py-3">{t('auditModal.th.status', 'Trạng thái')}</th>
                      <th className="px-4 py-3">{t('auditModal.th.joinedAt', 'Ngày gia nhập')}</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-crisp">
                    {userDetail.workspaces.map((ws) => (
                      <tr key={ws.workspaceId} className="hover:bg-surface-hover/50 transition-colors">
                        <td className="px-4 py-3 font-medium text-on-surface flex items-center gap-2">
                          <span className="material-symbols-outlined text-[16px] text-primary">domain</span>
                          <span>{ws.workspaceName}</span>
                        </td>
                        <td className="px-4 py-3">
                          <span
                            className={`inline-flex items-center px-2 py-0.5 rounded-md text-[10px] font-semibold ${
                              ws.role === 'OWNER'
                                ? 'bg-amber-500/10 text-amber-700 border border-amber-500/20'
                                : ws.role === 'PROJECT_MANAGER'
                                ? 'bg-indigo-500/10 text-indigo-700 border border-indigo-500/20'
                                : 'bg-slate-500/10 text-slate-700 border border-slate-500/20'
                            }`}
                          >
                            {ws.role}
                          </span>
                        </td>
                        <td className="px-4 py-3">
                          <span
                            className={`text-[11px] font-medium ${
                              ws.status === 'ACTIVE' ? 'text-emerald-600' : 'text-rose-600'
                            }`}
                          >
                            {ws.status === 'ACTIVE' ? t('auditModal.statusActive', 'Hoạt động') : t('auditModal.statusRemoved', 'Đã rời')}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-outline text-[11px]">
                          {formatDate(ws.joinedAt)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="py-10 text-center text-outline text-xs">
                {t('auditModal.emptyWorkspaces', 'Người dùng này chưa tham gia Workspace nào.')}
              </div>
            )
          ) : (
            /* Projects List */
            userDetail?.projects && userDetail.projects.length > 0 ? (
              <div className="border border-crisp rounded-2xl overflow-hidden shadow-2xs">
                <table className="w-full text-left text-xs">
                  <thead className="bg-surface-card border-b border-crisp text-outline uppercase font-semibold text-[10px] tracking-wider">
                    <tr>
                      <th className="px-4 py-3">{t('auditModal.th.projectName', 'Tên Dự án')}</th>
                      <th className="px-4 py-3">{t('auditModal.th.belongToWs', 'Thuộc Workspace')}</th>
                      <th className="px-4 py-3">{t('auditModal.th.role', 'Vai trò dự án')}</th>
                      <th className="px-4 py-3">{t('auditModal.th.status', 'Trạng thái')}</th>
                      <th className="px-4 py-3">{t('auditModal.th.joinedAt', 'Ngày gia nhập')}</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-crisp">
                    {userDetail.projects.map((prj) => (
                      <tr key={prj.projectId} className="hover:bg-surface-hover/50 transition-colors">
                        <td className="px-4 py-3 font-medium text-on-surface flex items-center gap-2">
                          <span className="material-symbols-outlined text-[16px] text-teal-600">folder</span>
                          <span>{prj.projectName}</span>
                        </td>
                        <td className="px-4 py-3 text-outline text-[11px]">
                          {prj.workspaceName}
                        </td>
                        <td className="px-4 py-3">
                          <span
                            className={`inline-flex items-center px-2 py-0.5 rounded-md text-[10px] font-semibold ${
                              prj.role === 'PROJECT_MANAGER'
                                ? 'bg-indigo-500/10 text-indigo-700 border border-indigo-500/20'
                                : 'bg-slate-500/10 text-slate-700 border border-slate-500/20'
                            }`}
                          >
                            {prj.role}
                          </span>
                        </td>
                        <td className="px-4 py-3">
                          <span
                            className={`text-[11px] font-medium ${
                              prj.status === 'ACTIVE' ? 'text-emerald-600' : 'text-rose-600'
                            }`}
                          >
                            {prj.status === 'ACTIVE' ? t('auditModal.statusActive', 'Hoạt động') : t('auditModal.statusRemoved', 'Đã rời')}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-outline text-[11px]">
                          {formatDate(prj.joinedAt)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="py-10 text-center text-outline text-xs">
                {t('auditModal.emptyProjects', 'Người dùng này chưa được phân công vào Dự án nào.')}
              </div>
            )
          )}
        </div>

        {/* Modal Footer / Action Controls */}
        <div className="p-4 px-6 bg-surface-card border-t border-crisp flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            {!isSelf && userDetail && (
              <>
                {/* Lock / Unlock Button */}
                <button
                  type="button"
                  onClick={handleInitiateToggleLock}
                  disabled={isActionLoading}
                  className={`inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold rounded-xl border transition-all ${
                    userDetail.status === 'ACTIVE'
                      ? 'border-rose-500/30 text-rose-700 bg-rose-500/10 hover:bg-rose-500/20'
                      : 'border-emerald-500/30 text-emerald-700 bg-emerald-500/10 hover:bg-emerald-500/20'
                  }`}
                >
                  <span className="material-symbols-outlined text-[16px]">
                    {userDetail.status === 'ACTIVE' ? 'lock' : 'lock_open'}
                  </span>
                  <span>{userDetail.status === 'ACTIVE' ? t('auditModal.lockAccount', 'Khóa tài khoản') : t('auditModal.unlockAccount', 'Mở khóa tài khoản')}</span>
                </button>

                {/* Change Role Button */}
                <button
                  type="button"
                  onClick={handleInitiateToggleRole}
                  disabled={isActionLoading}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-xl border border-crisp bg-surface hover:bg-surface-hover text-on-surface transition-colors"
                >
                  <span className="material-symbols-outlined text-[16px] text-purple-600">
                    admin_panel_settings
                  </span>
                  <span>
                    {userDetail.systemRole === 'SYSTEM_ADMIN'
                      ? t('auditModal.demoteUser', 'Hạ quyền xuống User')
                      : t('auditModal.promoteAdmin', 'Nâng lên System Admin')}
                  </span>
                </button>
              </>
            )}

            {isSelf && (
              <span className="text-[11px] text-outline italic">
                {t('auditModal.selfNotice', '* Đây là tài khoản của bạn, một số thao tác quản trị bản thân bị giới hạn để đảm bảo an toàn.')}
              </span>
            )}
          </div>

          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 bg-surface text-on-surface text-xs font-semibold rounded-xl border border-crisp hover:bg-surface-hover transition-colors"
          >
            {t('auditModal.close', 'Đóng')}
          </button>
        </div>
      </div>

      {/* Confirmation Modal */}
      <AdminConfirmModal
        isOpen={!!confirmData}
        type={confirmData?.type}
        title={confirmData?.title || ''}
        description={confirmData?.description || ''}
        confirmLabel={confirmData?.confirmLabel}
        isLoading={isActionLoading}
        onConfirm={handleExecuteConfirm}
        onCancel={() => {
          if (!isActionLoading) setConfirmData(null);
        }}
      />

      {/* Center Screen Feedback Modal */}
      <AdminStatusFeedbackModal
        feedback={feedbackData}
        onClose={() => setFeedbackData(null)}
      />
    </div>
  );
};
