import React, { useState, useEffect, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import { adminApi } from '../api/adminApi';
import { AdminUserSummary, PageResponse } from '../types';
import { UserStatus, SystemRole } from '@/features/auth/types';
import { AdminUserAuditModal } from './AdminUserAuditModal';
import { AdminStatusFeedbackModal, AdminFeedbackData } from './AdminStatusFeedbackModal';
import { AdminConfirmModal } from './AdminConfirmModal';
import { authApi } from '@/features/auth/api/authApi';
import { extractErrorText } from '@/shared/utils/uiMessage';

export const AdminUsersPage: React.FC = () => {
  const { t, i18n } = useTranslation('admin');
  const currentAdmin = authApi.getStoredUser();

  const [usersPage, setUsersPage] = useState<PageResponse<AdminUserSummary> | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // Filters
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState<UserStatus | ''>('');
  const [roleFilter, setRoleFilter] = useState<SystemRole | ''>('');
  const [currentPage, setCurrentPage] = useState(0);
  const pageSize = 15;

  // Selected User for Audit Modal
  const [selectedAuditUserId, setSelectedAuditUserId] = useState<string | null>(null);

  // Delete User Dialog
  const [userToDelete, setUserToDelete] = useState<AdminUserSummary | null>(null);
  const [isDeleting, setIsDeleting] = useState(false);

  // Center Screen Feedback Modal
  const [feedbackData, setFeedbackData] = useState<AdminFeedbackData | null>(null);

  const fetchUsers = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const data = await adminApi.getUsers({
        keyword: keyword || undefined,
        status: statusFilter || undefined,
        role: roleFilter || undefined,
        page: currentPage,
        size: pageSize,
      });
      setUsersPage(data);
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Không thể tải danh sách người dùng');
    } finally {
      setIsLoading(false);
    }
  }, [keyword, statusFilter, roleFilter, currentPage]);

  useEffect(() => {
    fetchUsers();
  }, [fetchUsers]);

  // Auto dismiss success alert
  useEffect(() => {
    if (successMessage) {
      const timer = setTimeout(() => setSuccessMessage(null), 5000);
      return () => clearTimeout(timer);
    }
  }, [successMessage]);

  // Quick Lock Confirmation Modal
  const [confirmLockData, setConfirmLockData] = useState<{
    type: 'lock' | 'unlock';
    user: AdminUserSummary;
  } | null>(null);
  const [isLockActionLoading, setIsLockActionLoading] = useState(false);

  const handleQuickToggleLock = (user: AdminUserSummary) => {
    if (user.id === currentAdmin?.id) {
      setErrorMessage(t('users.selfLockAlert', 'Bạn không thể tự khóa tài khoản của chính mình.'));
      return;
    }

    const newStatus: UserStatus = user.status === 'ACTIVE' ? 'LOCKED' : 'ACTIVE';
    setConfirmLockData({
      type: newStatus === 'LOCKED' ? 'lock' : 'unlock',
      user,
    });
  };

  const handleExecuteQuickToggleLock = async () => {
    if (!confirmLockData) return;
    const { user, type } = confirmLockData;
    const newStatus: UserStatus = type === 'lock' ? 'LOCKED' : 'ACTIVE';
    const actionName = newStatus === 'LOCKED' ? 'khóa' : 'mở khóa';

    setIsLockActionLoading(true);

    // Cập nhật giao diện tức thì (Optimistic UI update)
    setUsersPage((prev) => {
      if (!prev) return prev;
      return {
        ...prev,
        content: prev.content.map((item) =>
          item.id === user.id ? { ...item, status: newStatus } : item
        ),
      };
    });

    try {
      await adminApi.updateUserStatus(user.id, newStatus);
      const targetEmail = user.email;
      setConfirmLockData(null);
      setSuccessMessage(t('users.successAction', { action: actionName }));
      setFeedbackData({
        type: newStatus === 'LOCKED' ? 'lock' : 'unlock',
        email: targetEmail,
      });
      fetchUsers();
    } catch (err) {
      fetchUsers(); // Khôi phục lại nếu máy chủ báo lỗi
      setErrorMessage(extractErrorText(err) ?? `Thao tác ${actionName} tài khoản thất bại`);
      setConfirmLockData(null);
    } finally {
      setIsLockActionLoading(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!userToDelete) return;
    setIsDeleting(true);
    setErrorMessage(null);
    try {
      await adminApi.deleteUser(userToDelete.id);
      setSuccessMessage(`Đã xóa tài khoản "${userToDelete.email}" thành công.`);
      setUserToDelete(null);
      fetchUsers();
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Không thể xóa tài khoản người dùng.');
    } finally {
      setIsDeleting(false);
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
      });
    } catch {
      return isoString;
    }
  };

  return (
    <div className="space-y-6 animate-fade-in-up">
      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 pb-2 border-b border-crisp">
        <div>
          <h1 className="text-xl sm:text-2xl font-bold text-on-surface flex items-center gap-2">
            <span className="material-symbols-outlined text-[28px] text-primary">manage_accounts</span>
            <span>{t('users.title', 'Quản lý người dùng & Kiểm toán phân quyền')}</span>
          </h1>
          <p className="text-xs sm:text-sm text-outline mt-1">
            {t('users.subtitle', 'Xem danh sách tài khoản, kiểm toán vai trò dự án, khóa hoặc xóa tài khoản toàn hệ thống.')}
          </p>
        </div>

        <button
          type="button"
          onClick={() => fetchUsers()}
          disabled={isLoading}
          className="self-start sm:self-auto inline-flex items-center gap-1.5 px-3 py-1.5 bg-surface-card hover:bg-surface-hover text-on-surface text-xs font-medium rounded-xl border border-crisp transition-colors shadow-xs"
        >
          <span className={`material-symbols-outlined text-[16px] ${isLoading ? 'animate-spin' : ''}`}>
            sync
          </span>
          <span>{t('users.refresh', 'Làm mới')}</span>
        </button>
      </div>

      {/* Alerts */}
      {errorMessage && (
        <div className="p-3.5 rounded-2xl bg-rose-500/10 border border-rose-500/20 text-rose-700 text-xs flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px]">error</span>
            <span>{errorMessage}</span>
          </div>
          <button
            type="button"
            onClick={() => setErrorMessage(null)}
            className="text-rose-700/80 hover:text-rose-900"
          >
            <span className="material-symbols-outlined text-[16px]">close</span>
          </button>
        </div>
      )}

      {successMessage && (
        <div className="p-3.5 rounded-2xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-700 text-xs flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px]">check_circle</span>
            <span>{successMessage}</span>
          </div>
          <button
            type="button"
            onClick={() => setSuccessMessage(null)}
            className="text-emerald-700/80 hover:text-emerald-900"
          >
            <span className="material-symbols-outlined text-[16px]">close</span>
          </button>
        </div>
      )}

      {/* Filter and Search Bar */}
      <div className="p-4 rounded-2xl bg-surface-card border border-crisp shadow-xs flex flex-col md:flex-row items-stretch md:items-center gap-3">
        {/* Search Keyword */}
        <div className="relative flex-1">
          <span className="material-symbols-outlined absolute left-3 top-1/2 -translate-y-1/2 text-[18px] text-outline">
            search
          </span>
          <input
            type="text"
            placeholder={t('users.searchPlaceholder', 'Tìm theo họ tên hoặc email...')}
            value={keyword}
            onChange={(e) => {
              setKeyword(e.target.value);
              setCurrentPage(0);
            }}
            className="w-full pl-9 pr-4 py-2 bg-surface text-on-surface text-xs rounded-xl border border-crisp focus:outline-hidden focus:ring-1 focus:ring-primary transition-all placeholder:text-outline"
          />
        </div>

        {/* Status Filter */}
        <div className="w-full md:w-44">
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as UserStatus | '');
              setCurrentPage(0);
            }}
            className="w-full px-3 py-2 bg-surface text-on-surface text-xs rounded-xl border border-crisp focus:outline-hidden focus:ring-1 focus:ring-primary transition-all"
          >
            <option value="">{t('users.filterStatus.all', 'Tất cả trạng thái')}</option>
            <option value="ACTIVE">{t('users.filterStatus.active', 'Đang hoạt động')}</option>
            <option value="LOCKED">{t('users.filterStatus.locked', 'Đã bị khóa')}</option>
          </select>
        </div>

        {/* Role Filter */}
        <div className="w-full md:w-44">
          <select
            value={roleFilter}
            onChange={(e) => {
              setRoleFilter(e.target.value as SystemRole | '');
              setCurrentPage(0);
            }}
            className="w-full px-3 py-2 bg-surface text-on-surface text-xs rounded-xl border border-crisp focus:outline-hidden focus:ring-1 focus:ring-primary transition-all"
          >
            <option value="">{t('users.filterRole.all', 'Tất cả vai trò')}</option>
            <option value="SYSTEM_ADMIN">{t('users.filterRole.admin', 'System Admin')}</option>
            <option value="USER">{t('users.filterRole.user', 'User')}</option>
          </select>
        </div>

        {/* Reset Filters */}
        {(keyword || statusFilter || roleFilter) && (
          <button
            type="button"
            onClick={() => {
              setKeyword('');
              setStatusFilter('');
              setRoleFilter('');
              setCurrentPage(0);
            }}
            className="px-3 py-2 text-xs font-medium text-outline hover:text-on-surface bg-surface hover:bg-surface-hover rounded-xl border border-crisp transition-colors shrink-0 flex items-center justify-center gap-1"
          >
            <span className="material-symbols-outlined text-[16px]">clear_all</span>
            <span>{t('users.resetFilter', 'Đặt lại')}</span>
          </button>
        )}
      </div>

      {/* Users Table */}
      <div className="rounded-2xl bg-surface-card border border-crisp shadow-xs overflow-hidden">
        {isLoading ? (
          <div className="py-20 flex flex-col items-center justify-center text-outline gap-2">
            <span className="material-symbols-outlined text-[32px] animate-spin text-primary">
              progress_activity
            </span>
            <span className="text-xs">{t('users.table.loading', 'Đang tải danh sách người dùng...')}</span>
          </div>
        ) : usersPage && usersPage.content.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-surface/80 border-b border-crisp text-outline uppercase font-semibold text-[10px] tracking-wider">
                <tr>
                  <th className="px-5 py-3.5">{t('users.table.user', 'Người dùng')}</th>
                  <th className="px-4 py-3.5">{t('users.table.systemRole', 'Vai trò hệ thống')}</th>
                  <th className="px-4 py-3.5">{t('users.table.status', 'Trạng thái')}</th>
                  <th className="px-4 py-3.5 text-center">{t('users.table.workspace', 'Workspace')}</th>
                  <th className="px-4 py-3.5 text-center">{t('users.table.project', 'Dự án')}</th>
                  <th className="px-4 py-3.5">{t('users.table.createdAt', 'Ngày tạo')}</th>
                  <th className="px-5 py-3.5 text-right">{t('users.table.actions', 'Thao tác')}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-crisp">
                {usersPage.content.map((u) => {
                  const isSelf = u.id === currentAdmin?.id;
                  return (
                    <tr key={u.id} className="hover:bg-surface-hover/50 transition-colors">
                      {/* User Info */}
                      <td className="px-5 py-3.5">
                        <div className="flex items-center gap-3">
                          {u.avatarUrl ? (
                            <img
                              src={u.avatarUrl}
                              alt={u.fullName}
                              className="w-9 h-9 rounded-xl object-cover ring-1 ring-primary/20 shrink-0"
                            />
                          ) : (
                            <div className="w-9 h-9 rounded-xl bg-primary/10 text-primary flex items-center justify-center font-bold text-xs shrink-0">
                              {u.fullName.charAt(0).toUpperCase()}
                            </div>
                          )}
                          <div>
                            <div className="font-semibold text-on-surface flex items-center gap-1.5">
                              <span>{u.fullName}</span>
                              {isSelf && (
                                <span className="text-[10px] font-semibold px-1.5 py-0.2 rounded-md bg-primary/10 text-primary">
                                  {t('users.table.you', 'Bạn')}
                                </span>
                              )}
                            </div>
                            <div className="text-[11px] font-mono text-outline">{u.email}</div>
                          </div>
                        </div>
                      </td>

                      {/* System Role */}
                      <td className="px-4 py-3.5">
                        <span
                          className={`inline-flex items-center px-2 py-0.5 rounded-md text-[10px] font-semibold ${
                            u.systemRole === 'SYSTEM_ADMIN'
                              ? 'bg-purple-500/10 text-purple-700 border border-purple-500/20'
                              : 'bg-blue-500/10 text-blue-700 border border-blue-500/20'
                          }`}
                        >
                          {u.systemRole === 'SYSTEM_ADMIN' ? 'System Admin' : 'User'}
                        </span>
                      </td>

                      {/* Status */}
                      <td className="px-4 py-3.5">
                        <span
                          className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-md text-[10px] font-semibold ${
                            u.status === 'ACTIVE'
                              ? 'bg-emerald-500/10 text-emerald-700 border border-emerald-500/20'
                              : 'bg-rose-500/10 text-rose-700 border border-rose-500/20'
                          }`}
                        >
                          <span
                            className={`w-1.5 h-1.5 rounded-full ${
                              u.status === 'ACTIVE' ? 'bg-emerald-500' : 'bg-rose-500'
                            }`}
                          />
                          <span>{u.status === 'ACTIVE' ? t('users.table.active', 'Hoạt động') : t('users.table.locked', 'Bị khóa')}</span>
                        </span>
                      </td>

                      {/* Workspaces count */}
                      <td className="px-4 py-3.5 text-center font-medium text-on-surface">
                        <span className="px-2 py-0.5 rounded-lg bg-surface border border-crisp text-[11px]">
                          {u.workspaceCount}
                        </span>
                      </td>

                      {/* Projects count */}
                      <td className="px-4 py-3.5 text-center font-medium text-on-surface">
                        <span className="px-2 py-0.5 rounded-lg bg-surface border border-crisp text-[11px]">
                          {u.projectCount}
                        </span>
                      </td>

                      {/* Created At */}
                      <td className="px-4 py-3.5 text-outline text-[11px]">
                        {formatDate(u.createdAt)}
                      </td>

                      {/* Actions */}
                      <td className="px-5 py-3.5 text-right">
                        <div className="inline-flex items-center gap-1">
                          {/* Audit Details Button */}
                          <button
                            type="button"
                            onClick={() => setSelectedAuditUserId(u.id)}
                            className="p-1.5 rounded-lg text-primary hover:bg-primary/10 transition-colors"
                            title={t('users.actions.auditTooltip', 'Kiểm toán vai trò & Xem chi tiết (Read-only Audit View)')}
                          >
                            <span className="material-symbols-outlined text-[18px]">visibility</span>
                          </button>

                          {/* Quick Lock / Unlock */}
                          {!isSelf && (
                            <button
                              type="button"
                              onClick={() => handleQuickToggleLock(u)}
                              className={`p-1.5 rounded-lg transition-colors ${
                                u.status === 'ACTIVE'
                                  ? 'text-rose-600 hover:bg-rose-500/10'
                                  : 'text-emerald-600 hover:bg-emerald-500/10'
                              }`}
                              title={u.status === 'ACTIVE' ? t('users.actions.lockTooltip', 'Khóa tài khoản') : t('users.actions.unlockTooltip', 'Mở khóa tài khoản')}
                            >
                              <span className="material-symbols-outlined text-[18px]">
                                {u.status === 'ACTIVE' ? 'lock' : 'lock_open'}
                              </span>
                            </button>
                          )}

                          {/* Delete Account */}
                          {!isSelf && (
                            <button
                              type="button"
                              onClick={() => setUserToDelete(u)}
                              className="p-1.5 rounded-lg text-outline hover:text-rose-600 hover:bg-rose-500/10 transition-colors"
                              title={t('users.actions.deleteTooltip', 'Xóa tài khoản vĩnh viễn')}
                            >
                              <span className="material-symbols-outlined text-[18px]">delete</span>
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="py-16 text-center text-outline text-xs">
            {t('users.table.empty', 'Không tìm thấy tài khoản người dùng nào phù hợp với bộ lọc.')}
          </div>
        )}

        {/* Pagination Footer */}
        {usersPage && usersPage.totalPages > 1 && (
          <div className="p-4 border-t border-crisp flex flex-col sm:flex-row items-center justify-between gap-3 bg-surface/40">
            <span className="text-[11px] text-outline">
              {t('users.table.pagination', {
                current: usersPage.number + 1,
                total: usersPage.totalPages,
                count: usersPage.totalElements,
              })}
            </span>

            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => setCurrentPage((p) => Math.max(0, p - 1))}
                disabled={usersPage.first}
                className="p-1.5 rounded-xl border border-crisp bg-surface text-on-surface hover:bg-surface-hover disabled:opacity-40 disabled:cursor-not-allowed text-xs transition-colors"
              >
                <span className="material-symbols-outlined text-[16px]">chevron_left</span>
              </button>

              <span className="px-3 py-1 text-xs font-semibold text-primary bg-primary/10 rounded-xl">
                {usersPage.number + 1}
              </span>

              <button
                type="button"
                onClick={() => setCurrentPage((p) => Math.min(usersPage.totalPages - 1, p + 1))}
                disabled={usersPage.last}
                className="p-1.5 rounded-xl border border-crisp bg-surface text-on-surface hover:bg-surface-hover disabled:opacity-40 disabled:cursor-not-allowed text-xs transition-colors"
              >
                <span className="material-symbols-outlined text-[16px]">chevron_right</span>
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Audit Modal */}
      {selectedAuditUserId && (
        <AdminUserAuditModal
          userId={selectedAuditUserId}
          isOpen={true}
          onClose={() => setSelectedAuditUserId(null)}
          onUserUpdated={fetchUsers}
        />
      )}

      {/* Delete User Confirmation Dialog */}
      {userToDelete && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs animate-fade-in">
          <div className="bg-surface rounded-3xl border border-crisp shadow-2xl w-full max-w-md p-6 space-y-4 animate-scale-up">
            <div className="w-12 h-12 rounded-2xl bg-rose-500/10 text-rose-600 flex items-center justify-center">
              <span className="material-symbols-outlined text-[26px]">warning</span>
            </div>

            <div>
              <h3 className="text-base font-bold text-on-surface">
                {t('users.deleteModal.title', 'Xác nhận xóa tài khoản vĩnh viễn?')}
              </h3>
              <p className="text-xs text-outline mt-1 leading-relaxed">
                {t('users.deleteModal.desc', {
                  name: userToDelete.fullName,
                  email: userToDelete.email,
                })}
              </p>
            </div>

            <div className="p-3 rounded-xl bg-amber-500/10 border border-amber-500/20 text-amber-900 text-[11px] leading-relaxed">
              <strong>{t('users.deleteModal.warningTitle', 'Lưu ý an toàn:')}</strong>{' '}
              {t('users.deleteModal.warningDesc', 'Nếu tài khoản đã phát sinh dữ liệu lịch sử quan trọng (Task, Chat, Cuộc họp), hệ thống sẽ từ chối xóa cứng để bảo vệ tính toàn vẹn dữ liệu. Trong trường hợp đó, hãy sử dụng tính năng Khóa tài khoản.')}
            </div>

            <div className="flex items-center justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setUserToDelete(null)}
                disabled={isDeleting}
                className="px-4 py-2 bg-surface text-on-surface text-xs font-semibold rounded-xl border border-crisp hover:bg-surface-hover transition-colors"
              >
                {t('users.deleteModal.cancel', 'Hủy bỏ')}
              </button>
              <button
                type="button"
                onClick={handleConfirmDelete}
                disabled={isDeleting}
                className="px-4 py-2 bg-rose-600 text-white text-xs font-semibold rounded-xl hover:bg-rose-700 transition-colors shadow-xs flex items-center gap-1.5"
              >
                {isDeleting && (
                  <span className="material-symbols-outlined text-[14px] animate-spin">
                    progress_activity
                  </span>
                )}
                <span>{t('users.deleteModal.confirm', 'Xác nhận xóa')}</span>
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Quick Lock / Unlock Confirmation Modal */}
      <AdminConfirmModal
        isOpen={!!confirmLockData}
        type={confirmLockData?.type}
        title={
          confirmLockData?.type === 'lock'
            ? t('confirmModal.lockTitle', 'Xác nhận khóa tài khoản?')
            : t('confirmModal.unlockTitle', 'Xác nhận mở khóa tài khoản?')
        }
        description={
          confirmLockData?.type === 'lock'
            ? t('confirmModal.lockDesc', {
                email: confirmLockData.user.email,
                defaultValue: `Bạn có chắc chắn muốn khóa tài khoản "${confirmLockData.user.email}"? Tài khoản này sẽ bị vô hiệu hóa quyền đăng nhập ngay lập tức.`,
              })
            : t('confirmModal.unlockDesc', {
                email: confirmLockData ? confirmLockData.user.email : '',
                defaultValue: `Bạn có chắc chắn muốn mở khóa tài khoản "${confirmLockData?.user.email}"? Người dùng sẽ có thể đăng nhập lại vào hệ thống.`,
              })
        }
        isLoading={isLockActionLoading}
        onConfirm={handleExecuteQuickToggleLock}
        onCancel={() => {
          if (!isLockActionLoading) setConfirmLockData(null);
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
