import React, { useState, useEffect, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import { adminApi } from '../api/adminApi';
import {
  AdminWorkspaceSummary,
  AdminProjectSummary,
  PageResponse,
} from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

export const AdminWorkspacesPage: React.FC = () => {
  const { t, i18n } = useTranslation('admin');

  // Active Tab: 'workspaces' | 'projects'
  const [activeTab, setActiveTab] = useState<'workspaces' | 'projects'>('workspaces');

  // Workspaces State
  const [workspacesPage, setWorkspacesPage] = useState<PageResponse<AdminWorkspaceSummary> | null>(null);
  const [wsKeyword, setWsKeyword] = useState('');
  const [wsSuspendedFilter, setWsSuspendedFilter] = useState<string>('all');
  const [wsCurrentPage, setWsCurrentPage] = useState(0);

  // Projects State
  const [projectsPage, setProjectsPage] = useState<PageResponse<AdminProjectSummary> | null>(null);
  const [prjKeyword, setPrjKeyword] = useState('');
  const [prjSuspendedFilter, setPrjSuspendedFilter] = useState<string>('all');
  const [prjCurrentPage, setPrjCurrentPage] = useState(0);

  // Common UI State
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const pageSize = 12;

  // Suspension Action Modal State
  const [suspensionModal, setSuspensionModal] = useState<{
    targetType: 'workspace' | 'project';
    targetId: string;
    targetName: string;
    isSuspending: boolean;
    reason: string;
  } | null>(null);
  const [isSubmittingSuspension, setIsSubmittingSuspension] = useState(false);

  // Auto dismiss success alert
  useEffect(() => {
    if (successMessage) {
      const timer = setTimeout(() => setSuccessMessage(null), 5000);
      return () => clearTimeout(timer);
    }
  }, [successMessage]);

  // Fetch Workspaces
  const fetchWorkspaces = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const suspended = wsSuspendedFilter === 'all' ? undefined : wsSuspendedFilter === 'true';
      const data = await adminApi.getWorkspaces({
        keyword: wsKeyword.trim() || undefined,
        suspended,
        page: wsCurrentPage,
        size: pageSize,
      });
      setWorkspacesPage(data);
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Không thể tải danh sách không gian làm việc');
    } finally {
      setIsLoading(false);
    }
  }, [wsKeyword, wsSuspendedFilter, wsCurrentPage]);

  // Fetch Projects
  const fetchProjects = useCallback(async () => {
    setIsLoading(true);
    setErrorMessage(null);
    try {
      const suspended = prjSuspendedFilter === 'all' ? undefined : prjSuspendedFilter === 'true';
      const data = await adminApi.getProjects({
        keyword: prjKeyword.trim() || undefined,
        suspended,
        page: prjCurrentPage,
        size: pageSize,
      });
      setProjectsPage(data);
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Không thể tải danh sách dự án');
    } finally {
      setIsLoading(false);
    }
  }, [prjKeyword, prjSuspendedFilter, prjCurrentPage]);

  useEffect(() => {
    if (activeTab === 'workspaces') {
      fetchWorkspaces();
    } else {
      fetchProjects();
    }
  }, [activeTab, fetchWorkspaces, fetchProjects]);

  const handleOpenSuspensionModal = (
    targetType: 'workspace' | 'project',
    targetId: string,
    targetName: string,
    currentlySuspended: boolean
  ) => {
    setSuspensionModal({
      targetType,
      targetId,
      targetName,
      isSuspending: !currentlySuspended,
      reason: !currentlySuspended ? 'Tạm đình chỉ để kiểm tra quy chế hoặc theo yêu cầu bảo mật' : '',
    });
  };

  const handleExecuteSuspension = async () => {
    if (!suspensionModal) return;
    const { targetType, targetId, isSuspending, reason } = suspensionModal;

    setIsSubmittingSuspension(true);
    try {
      if (targetType === 'workspace') {
        await adminApi.toggleWorkspaceSuspension(targetId, {
          suspended: isSuspending,
          reason: isSuspending ? reason : undefined,
        });
        setSuccessMessage(
          isSuspending
            ? `Đã tạm đình chỉ Không gian làm việc "${suspensionModal.targetName}"`
            : `Đã khôi phục hoạt động Không gian làm việc "${suspensionModal.targetName}"`
        );
        fetchWorkspaces();
      } else {
        await adminApi.toggleProjectSuspension(targetId, {
          suspended: isSuspending,
          reason: isSuspending ? reason : undefined,
        });
        setSuccessMessage(
          isSuspending
            ? `Đã tạm đình chỉ Dự án "${suspensionModal.targetName}"`
            : `Đã khôi phục hoạt động Dự án "${suspensionModal.targetName}"`
        );
        fetchProjects();
      }
      setSuspensionModal(null);
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Thao tác đình chỉ thất bại');
    } finally {
      setIsSubmittingSuspension(false);
    }
  };

  const formatDate = (isoString?: string | null) => {
    if (!isoString) return '—';
    try {
      return new Date(isoString).toLocaleDateString(i18n.language === 'vi' ? 'vi-VN' : 'en-US', {
        year: 'numeric',
        month: 'short',
        day: 'numeric',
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
            <span className="material-symbols-outlined text-[28px] text-primary">corporate_fare</span>
            <span>{t('admin:workspaces.title', 'Quản trị Không gian & Dự án')}</span>
          </h1>
          <p className="text-xs sm:text-sm text-outline mt-1">
            {t(
              'admin:workspaces.subtitle',
              'Xem xét tổng thể các không gian làm việc và dự án trên toàn hệ thống. Đình chỉ hoặc mở khóa truy cập khi phát hiện rủi ro an toàn.'
            )}
          </p>
        </div>

        {/* Tab switch pills */}
        <div className="flex items-center gap-1.5 p-1 bg-surface-card border border-crisp rounded-2xl self-start sm:self-auto shadow-xs">
          <button
            type="button"
            onClick={() => setActiveTab('workspaces')}
            className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-semibold transition-all ${
              activeTab === 'workspaces'
                ? 'bg-primary text-on-primary shadow-xs'
                : 'text-on-surface-variant hover:text-on-surface hover:bg-surface-hover'
            }`}
          >
            <span className="material-symbols-outlined text-[16px]">domain</span>
            <span>{t('admin:workspaces.tabs.workspaces', 'Không gian làm việc')}</span>
            {workspacesPage && (
              <span className={`px-1.5 py-0.2 rounded-full text-[10px] ${
                activeTab === 'workspaces' ? 'bg-white/20 text-white' : 'bg-surface text-outline'
              }`}>
                {workspacesPage.totalElements}
              </span>
            )}
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('projects')}
            className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-semibold transition-all ${
              activeTab === 'projects'
                ? 'bg-primary text-on-primary shadow-xs'
                : 'text-on-surface-variant hover:text-on-surface hover:bg-surface-hover'
            }`}
          >
            <span className="material-symbols-outlined text-[16px]">folder</span>
            <span>{t('admin:workspaces.tabs.projects', 'Dự án')}</span>
            {projectsPage && (
              <span className={`px-1.5 py-0.2 rounded-full text-[10px] ${
                activeTab === 'projects' ? 'bg-white/20 text-white' : 'bg-surface text-outline'
              }`}>
                {projectsPage.totalElements}
              </span>
            )}
          </button>
        </div>
      </div>

      {/* Alert Messages */}
      {errorMessage && (
        <div className="p-4 rounded-2xl bg-rose-500/10 border border-rose-500/20 text-rose-700 text-xs flex items-center justify-between gap-3 animate-fade-in">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[20px] shrink-0">error</span>
            <span>{errorMessage}</span>
          </div>
          <button
            type="button"
            onClick={() => setErrorMessage(null)}
            className="text-rose-700/60 hover:text-rose-700"
          >
            <span className="material-symbols-outlined text-[16px]">close</span>
          </button>
        </div>
      )}

      {successMessage && (
        <div className="p-4 rounded-2xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-700 text-xs flex items-center justify-between gap-3 animate-fade-in">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[20px] shrink-0">check_circle</span>
            <span>{successMessage}</span>
          </div>
          <button
            type="button"
            onClick={() => setSuccessMessage(null)}
            className="text-emerald-700/60 hover:text-emerald-700"
          >
            <span className="material-symbols-outlined text-[16px]">close</span>
          </button>
        </div>
      )}

      {/* Safety Notice Banner */}
      <div className="p-4 rounded-2xl bg-surface-card border border-crisp flex items-start gap-3 shadow-xs">
        <span className="material-symbols-outlined text-[22px] text-amber-500 shrink-0 mt-0.5">
          verified_user
        </span>
        <div className="text-xs space-y-1">
          <p className="font-semibold text-on-surface">
            {t('admin:workspaces.noticeTitle', 'Quyền lực đình chỉ an toàn & Tôn trọng quyền riêng tư')}
          </p>
          <p className="text-outline leading-relaxed">
            {t(
              'admin:workspaces.noticeDesc',
              'Khi đình chỉ Không gian hoặc Dự án, mọi tác vụ (Task/Sprint/Chat) bên trong sẽ bị vô hiệu hóa chỉnh sửa ngay lập tức nhằm bảo vệ an toàn hệ thống. Quản trị viên hệ thống tuyệt đối không xem được nội dung chi tiết bên trong dự án.'
            )}
          </p>
        </div>
      </div>

      {/* TAB 1: WORKSPACES */}
      {activeTab === 'workspaces' && (
        <div className="space-y-4">
          {/* Filters Bar */}
          <div className="p-4 rounded-2xl bg-surface-card border border-crisp shadow-xs flex flex-col md:flex-row gap-3 items-center justify-between">
            <div className="relative flex-1 w-full">
              <span className="material-symbols-outlined text-[18px] text-outline absolute left-3.5 top-1/2 -translate-y-1/2">
                search
              </span>
              <input
                type="text"
                value={wsKeyword}
                onChange={(e) => {
                  setWsKeyword(e.target.value);
                  setWsCurrentPage(0);
                }}
                placeholder={t('admin:workspaces.searchWsPlaceholder', 'Tìm theo tên không gian làm việc, mô tả...')}
                className="w-full pl-10 pr-4 py-2 bg-surface text-xs rounded-xl border border-crisp focus:outline-none focus:ring-1 focus:ring-primary text-on-surface"
              />
            </div>

            <div className="flex items-center gap-3 w-full md:w-auto">
              <select
                value={wsSuspendedFilter}
                onChange={(e) => {
                  setWsSuspendedFilter(e.target.value);
                  setWsCurrentPage(0);
                }}
                className="px-3 py-2 bg-surface text-xs rounded-xl border border-crisp text-on-surface focus:outline-none focus:ring-1 focus:ring-primary"
              >
                <option value="all">{t('admin:workspaces.filterAllStatus', 'Tất cả trạng thái')}</option>
                <option value="false">{t('admin:workspaces.filterActive', 'Đang hoạt động')}</option>
                <option value="true">{t('admin:workspaces.filterSuspended', 'Bị đình chỉ')}</option>
              </select>

              <button
                type="button"
                onClick={fetchWorkspaces}
                disabled={isLoading}
                className="p-2 bg-surface text-on-surface-variant hover:text-on-surface hover:bg-surface-hover rounded-xl border border-crisp transition-colors"
                title={t('admin:refresh', 'Làm mới')}
              >
                <span className={`material-symbols-outlined text-[18px] ${isLoading ? 'animate-spin' : ''}`}>
                  sync
                </span>
              </button>
            </div>
          </div>

          {/* Table Container */}
          <div className="bg-surface-card rounded-2xl border border-crisp shadow-xs overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse text-xs">
                <thead>
                  <tr className="border-b border-crisp bg-surface/50 text-outline font-semibold">
                    <th className="py-3 px-4">{t('admin:workspaces.colName', 'Không gian làm việc')}</th>
                    <th className="py-3 px-4">{t('admin:workspaces.colOwner', 'Chủ sở hữu (Owner)')}</th>
                    <th className="py-3 px-4 text-center">{t('admin:workspaces.colMembers', 'Thành viên')}</th>
                    <th className="py-3 px-4 text-center">{t('admin:workspaces.colProjects', 'Dự án')}</th>
                    <th className="py-3 px-4">{t('admin:workspaces.colStatus', 'Trạng thái')}</th>
                    <th className="py-3 px-4 text-right">{t('admin:workspaces.colActions', 'Thao tác')}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-crisp text-on-surface">
                  {isLoading && !workspacesPage ? (
                    <tr>
                      <td colSpan={6} className="text-center py-12 text-outline">
                        <span className="material-symbols-outlined animate-spin text-[28px] text-primary">progress_activity</span>
                        <p className="mt-2 text-xs">{t('admin:loading', 'Đang tải dữ liệu...')}</p>
                      </td>
                    </tr>
                  ) : workspacesPage?.content.length === 0 ? (
                    <tr>
                      <td colSpan={6} className="text-center py-12 text-outline">
                        <span className="material-symbols-outlined text-[36px]">inbox</span>
                        <p className="mt-2 text-xs">{t('admin:workspaces.empty', 'Không tìm thấy không gian làm việc nào')}</p>
                      </td>
                    </tr>
                  ) : (
                    workspacesPage?.content.map((ws) => (
                      <tr key={ws.id} className="hover:bg-surface-hover/50 transition-colors">
                        <td className="py-3.5 px-4">
                          <div className="flex items-center gap-3">
                            {ws.avatarUrl ? (
                              <img src={ws.avatarUrl} alt={ws.name} className="w-9 h-9 rounded-xl object-cover ring-1 ring-crisp" />
                            ) : (
                              <div className="w-9 h-9 rounded-xl bg-primary/10 text-primary font-bold flex items-center justify-center text-sm ring-1 ring-primary/20">
                                {ws.name.charAt(0).toUpperCase()}
                              </div>
                            )}
                            <div>
                              <div className="font-semibold text-on-surface">{ws.name}</div>
                              {ws.description && (
                                <p className="text-[11px] text-outline max-w-xs truncate">{ws.description}</p>
                              )}
                              <span className="text-[10px] text-outline/80">Tạo: {formatDate(ws.createdAt)}</span>
                            </div>
                          </div>
                        </td>

                        <td className="py-3.5 px-4">
                          {ws.ownerId ? (
                            <div>
                              <div className="font-medium text-on-surface">{ws.ownerName}</div>
                              <div className="text-[11px] font-mono text-outline">{ws.ownerEmail}</div>
                            </div>
                          ) : (
                            <span className="text-outline italic text-[11px]">Chưa gán</span>
                          )}
                        </td>

                        <td className="py-3.5 px-4 text-center">
                          <span className="inline-flex items-center gap-1 font-semibold text-on-surface">
                            <span className="material-symbols-outlined text-[14px] text-outline">group</span>
                            {ws.membersCount}
                          </span>
                        </td>

                        <td className="py-3.5 px-4 text-center">
                          <span className="inline-flex items-center gap-1 font-semibold text-on-surface">
                            <span className="material-symbols-outlined text-[14px] text-outline">folder</span>
                            {ws.projectsCount}
                          </span>
                        </td>

                        <td className="py-3.5 px-4">
                          {ws.suspended ? (
                            <div className="space-y-0.5">
                              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-rose-500/10 text-rose-700 border border-rose-500/20">
                                <span className="material-symbols-outlined text-[13px]">block</span>
                                <span>Đã đình chỉ</span>
                              </span>
                              {ws.suspensionReason && (
                                <p className="text-[10px] text-rose-600/90 italic max-w-xs truncate" title={ws.suspensionReason}>
                                  Lý do: {ws.suspensionReason}
                                </p>
                              )}
                            </div>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-500/10 text-emerald-700 border border-emerald-500/20">
                              <span className="material-symbols-outlined text-[13px]">check_circle</span>
                              <span>Đang hoạt động</span>
                            </span>
                          )}
                        </td>

                        <td className="py-3.5 px-4 text-right">
                          {ws.suspended ? (
                            <button
                              type="button"
                              onClick={() => handleOpenSuspensionModal('workspace', ws.id, ws.name, true)}
                              className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-emerald-500/10 text-emerald-700 hover:bg-emerald-500/20 border border-emerald-500/30 rounded-xl text-xs font-semibold transition-all shadow-xs"
                            >
                              <span className="material-symbols-outlined text-[15px]">lock_open</span>
                              <span>Khôi phục</span>
                            </button>
                          ) : (
                            <button
                              type="button"
                              onClick={() => handleOpenSuspensionModal('workspace', ws.id, ws.name, false)}
                              className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-rose-500/10 text-rose-700 hover:bg-rose-500/20 border border-rose-500/30 rounded-xl text-xs font-semibold transition-all shadow-xs"
                            >
                              <span className="material-symbols-outlined text-[15px]">block</span>
                              <span>Đình chỉ</span>
                            </button>
                          )}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>

            {/* Pagination */}
            {workspacesPage && workspacesPage.totalPages > 1 && (
              <div className="p-3 border-t border-crisp flex items-center justify-between text-xs text-outline">
                <span>
                  Trang {workspacesPage.number + 1} / {workspacesPage.totalPages} ({workspacesPage.totalElements} Không gian)
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    disabled={workspacesPage.first || isLoading}
                    onClick={() => setWsCurrentPage((p) => Math.max(0, p - 1))}
                    className="px-3 py-1 bg-surface border border-crisp rounded-lg hover:bg-surface-hover disabled:opacity-40"
                  >
                    Trước
                  </button>
                  <button
                    type="button"
                    disabled={workspacesPage.last || isLoading}
                    onClick={() => setWsCurrentPage((p) => p + 1)}
                    className="px-3 py-1 bg-surface border border-crisp rounded-lg hover:bg-surface-hover disabled:opacity-40"
                  >
                    Sau
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {/* TAB 2: PROJECTS */}
      {activeTab === 'projects' && (
        <div className="space-y-4">
          {/* Filters Bar */}
          <div className="p-4 rounded-2xl bg-surface-card border border-crisp shadow-xs flex flex-col md:flex-row gap-3 items-center justify-between">
            <div className="relative flex-1 w-full">
              <span className="material-symbols-outlined text-[18px] text-outline absolute left-3.5 top-1/2 -translate-y-1/2">
                search
              </span>
              <input
                type="text"
                value={prjKeyword}
                onChange={(e) => {
                  setPrjKeyword(e.target.value);
                  setPrjCurrentPage(0);
                }}
                placeholder={t('admin:workspaces.searchPrjPlaceholder', 'Tìm theo tên dự án, mô tả...')}
                className="w-full pl-10 pr-4 py-2 bg-surface text-xs rounded-xl border border-crisp focus:outline-none focus:ring-1 focus:ring-primary text-on-surface"
              />
            </div>

            <div className="flex items-center gap-3 w-full md:w-auto">
              <select
                value={prjSuspendedFilter}
                onChange={(e) => {
                  setPrjSuspendedFilter(e.target.value);
                  setPrjCurrentPage(0);
                }}
                className="px-3 py-2 bg-surface text-xs rounded-xl border border-crisp text-on-surface focus:outline-none focus:ring-1 focus:ring-primary"
              >
                <option value="all">{t('admin:workspaces.filterAllStatus', 'Tất cả trạng thái')}</option>
                <option value="false">{t('admin:workspaces.filterActive', 'Đang hoạt động')}</option>
                <option value="true">{t('admin:workspaces.filterSuspended', 'Bị đình chỉ')}</option>
              </select>

              <button
                type="button"
                onClick={fetchProjects}
                disabled={isLoading}
                className="p-2 bg-surface text-on-surface-variant hover:text-on-surface hover:bg-surface-hover rounded-xl border border-crisp transition-colors"
                title={t('admin:refresh', 'Làm mới')}
              >
                <span className={`material-symbols-outlined text-[18px] ${isLoading ? 'animate-spin' : ''}`}>
                  sync
                </span>
              </button>
            </div>
          </div>

          {/* Table Container */}
          <div className="bg-surface-card rounded-2xl border border-crisp shadow-xs overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse text-xs">
                <thead>
                  <tr className="border-b border-crisp bg-surface/50 text-outline font-semibold">
                    <th className="py-3 px-4">{t('admin:workspaces.colProject', 'Dự án')}</th>
                    <th className="py-3 px-4">{t('admin:workspaces.colParentWorkspace', 'Không gian trực thuộc')}</th>
                    <th className="py-3 px-4 text-center">{t('admin:workspaces.colStatusInternal', 'Trạng thái dự án')}</th>
                    <th className="py-3 px-4 text-center">{t('admin:workspaces.colMembers', 'Thành viên')}</th>
                    <th className="py-3 px-4 text-center">{t('admin:workspaces.colTasks', 'Công việc')}</th>
                    <th className="py-3 px-4">{t('admin:workspaces.colPlatformStatus', 'Kiểm soát nền tảng')}</th>
                    <th className="py-3 px-4 text-right">{t('admin:workspaces.colActions', 'Thao tác')}</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-crisp text-on-surface">
                  {isLoading && !projectsPage ? (
                    <tr>
                      <td colSpan={7} className="text-center py-12 text-outline">
                        <span className="material-symbols-outlined animate-spin text-[28px] text-primary">progress_activity</span>
                        <p className="mt-2 text-xs">{t('admin:loading', 'Đang tải dữ liệu...')}</p>
                      </td>
                    </tr>
                  ) : projectsPage?.content.length === 0 ? (
                    <tr>
                      <td colSpan={7} className="text-center py-12 text-outline">
                        <span className="material-symbols-outlined text-[36px]">folder_off</span>
                        <p className="mt-2 text-xs">{t('admin:workspaces.emptyProjects', 'Không tìm thấy dự án nào')}</p>
                      </td>
                    </tr>
                  ) : (
                    projectsPage?.content.map((p) => (
                      <tr key={p.id} className="hover:bg-surface-hover/50 transition-colors">
                        <td className="py-3.5 px-4">
                          <div className="flex items-center gap-3">
                            <div className="w-8 h-8 rounded-lg bg-secondary/10 text-secondary font-bold flex items-center justify-center text-xs ring-1 ring-secondary/20">
                              <span className="material-symbols-outlined text-[18px]">folder</span>
                            </div>
                            <div>
                              <div className="font-semibold text-on-surface">{p.name}</div>
                              {p.description && (
                                <p className="text-[11px] text-outline max-w-xs truncate">{p.description}</p>
                              )}
                              <span className="text-[10px] text-outline/80">Tạo: {formatDate(p.createdAt)}</span>
                            </div>
                          </div>
                        </td>

                        <td className="py-3.5 px-4">
                          <div className="flex items-center gap-1.5 font-medium text-on-surface">
                            <span className="material-symbols-outlined text-[14px] text-outline">corporate_fare</span>
                            <span>{p.workspaceName}</span>
                          </div>
                        </td>

                        <td className="py-3.5 px-4 text-center">
                          <span
                            className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                              p.status === 'ACTIVE'
                                ? 'bg-blue-500/10 text-blue-700 border border-blue-500/20'
                                : 'bg-outline/10 text-outline border border-crisp'
                            }`}
                          >
                            {p.status === 'ACTIVE' ? 'Hoạt động' : 'Đã lưu trữ'}
                          </span>
                        </td>

                        <td className="py-3.5 px-4 text-center">
                          <span className="inline-flex items-center gap-1 font-semibold text-on-surface">
                            <span className="material-symbols-outlined text-[14px] text-outline">group</span>
                            {p.membersCount}
                          </span>
                        </td>

                        <td className="py-3.5 px-4 text-center">
                          <span className="inline-flex items-center gap-1 font-semibold text-on-surface">
                            <span className="material-symbols-outlined text-[14px] text-outline">task_alt</span>
                            {p.tasksCount}
                          </span>
                        </td>

                        <td className="py-3.5 px-4">
                          {p.suspended ? (
                            <div className="space-y-0.5">
                              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-rose-500/10 text-rose-700 border border-rose-500/20">
                                <span className="material-symbols-outlined text-[13px]">block</span>
                                <span>Bị đình chỉ</span>
                              </span>
                              {p.suspensionReason && (
                                <p className="text-[10px] text-rose-600/90 italic max-w-xs truncate" title={p.suspensionReason}>
                                  Lý do: {p.suspensionReason}
                                </p>
                              )}
                            </div>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-500/10 text-emerald-700 border border-emerald-500/20">
                              <span className="material-symbols-outlined text-[13px]">check_circle</span>
                              <span>Bình thường</span>
                            </span>
                          )}
                        </td>

                        <td className="py-3.5 px-4 text-right">
                          {p.suspended ? (
                            <button
                              type="button"
                              onClick={() => handleOpenSuspensionModal('project', p.id, p.name, true)}
                              className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-emerald-500/10 text-emerald-700 hover:bg-emerald-500/20 border border-emerald-500/30 rounded-xl text-xs font-semibold transition-all shadow-xs"
                            >
                              <span className="material-symbols-outlined text-[15px]">lock_open</span>
                              <span>Khôi phục</span>
                            </button>
                          ) : (
                            <button
                              type="button"
                              onClick={() => handleOpenSuspensionModal('project', p.id, p.name, false)}
                              className="inline-flex items-center gap-1.5 px-3 py-1.5 bg-rose-500/10 text-rose-700 hover:bg-rose-500/20 border border-rose-500/30 rounded-xl text-xs font-semibold transition-all shadow-xs"
                            >
                              <span className="material-symbols-outlined text-[15px]">block</span>
                              <span>Đình chỉ</span>
                            </button>
                          )}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>

            {/* Pagination */}
            {projectsPage && projectsPage.totalPages > 1 && (
              <div className="p-3 border-t border-crisp flex items-center justify-between text-xs text-outline">
                <span>
                  Trang {projectsPage.number + 1} / {projectsPage.totalPages} ({projectsPage.totalElements} Dự án)
                </span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    disabled={projectsPage.first || isLoading}
                    onClick={() => setPrjCurrentPage((p) => Math.max(0, p - 1))}
                    className="px-3 py-1 bg-surface border border-crisp rounded-lg hover:bg-surface-hover disabled:opacity-40"
                  >
                    Trước
                  </button>
                  <button
                    type="button"
                    disabled={projectsPage.last || isLoading}
                    onClick={() => setPrjCurrentPage((p) => p + 1)}
                    className="px-3 py-1 bg-surface border border-crisp rounded-lg hover:bg-surface-hover disabled:opacity-40"
                  >
                    Sau
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Suspension Confirmation / Reason Modal */}
      {suspensionModal && (
        <div
          className="fixed inset-0 z-60 flex items-center justify-center p-4 bg-black/50 backdrop-blur-xs animate-fade-in"
          onClick={() => !isSubmittingSuspension && setSuspensionModal(null)}
        >
          <div
            className="bg-surface rounded-3xl border border-crisp shadow-2xl w-full max-w-lg p-6 space-y-4 animate-scale-up"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start gap-4">
              <div
                className={`w-12 h-12 rounded-2xl flex items-center justify-center shrink-0 ${
                  suspensionModal.isSuspending
                    ? 'bg-rose-500/10 text-rose-600'
                    : 'bg-emerald-500/10 text-emerald-600'
                }`}
              >
                <span className="material-symbols-outlined text-[26px]">
                  {suspensionModal.isSuspending ? 'block' : 'lock_open'}
                </span>
              </div>
              <div className="flex-1">
                <h3 className="text-base font-bold text-on-surface">
                  {suspensionModal.isSuspending
                    ? `Đình chỉ ${suspensionModal.targetType === 'workspace' ? 'Không gian làm việc' : 'Dự án'}`
                    : `Khôi phục hoạt động ${suspensionModal.targetType === 'workspace' ? 'Không gian làm việc' : 'Dự án'}`}
                </h3>
                <p className="text-xs text-outline mt-1">
                  {suspensionModal.isSuspending
                    ? `Bạn đang chuẩn bị đình chỉ truy cập vào "${suspensionModal.targetName}". Mọi thao tác Task, Sprint, Chat trong tài nguyên này sẽ bị chặn chỉnh sửa.`
                    : `Bạn có chắc muốn khôi phục quyền truy cập bình thường cho "${suspensionModal.targetName}"?`}
                </p>
              </div>
            </div>

            {suspensionModal.isSuspending && (
              <div className="space-y-1.5 pt-2">
                <label className="text-xs font-semibold text-on-surface">
                  Lý do đình chỉ (Hiển thị cho thành viên và phục vụ nhật ký kiểm toán):
                </label>
                <textarea
                  rows={3}
                  value={suspensionModal.reason}
                  onChange={(e) =>
                    setSuspensionModal({
                      ...suspensionModal,
                      reason: e.target.value,
                    })
                  }
                  placeholder="Nhập lý do đình chỉ (vd: Vi phạm chính sách an toàn thông tin, yêu cầu từ ban quản trị...)"
                  className="w-full p-3 bg-surface-card text-xs rounded-xl border border-crisp focus:outline-none focus:ring-1 focus:ring-rose-500 text-on-surface placeholder:text-outline"
                />
              </div>
            )}

            <div className="pt-3 flex items-center justify-end gap-3 border-t border-crisp">
              <button
                type="button"
                disabled={isSubmittingSuspension}
                onClick={() => setSuspensionModal(null)}
                className="py-2 px-4 bg-surface text-on-surface text-xs font-semibold rounded-xl border border-crisp hover:bg-surface-hover transition-colors disabled:opacity-50"
              >
                Hủy bỏ
              </button>
              <button
                type="button"
                disabled={isSubmittingSuspension}
                onClick={handleExecuteSuspension}
                className={`py-2 px-4 text-xs font-semibold rounded-xl transition-all shadow-xs flex items-center gap-1.5 text-white disabled:opacity-50 ${
                  suspensionModal.isSuspending
                    ? 'bg-rose-600 hover:bg-rose-700'
                    : 'bg-emerald-600 hover:bg-emerald-700'
                }`}
              >
                {isSubmittingSuspension && (
                  <span className="material-symbols-outlined text-[16px] animate-spin">progress_activity</span>
                )}
                <span>
                  {suspensionModal.isSuspending ? 'Xác nhận đình chỉ' : 'Xác nhận khôi phục'}
                </span>
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

