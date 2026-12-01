import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { adminApi } from '../api/adminApi';
import { AdminSystemOverview } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

export const AdminOverviewPage: React.FC = () => {
  const { t } = useTranslation('admin');
  const [overview, setOverview] = useState<AdminSystemOverview | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const fetchOverview = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await adminApi.getSystemOverview();
      setOverview(data);
    } catch (err) {
      setError(extractErrorText(err) ?? 'Không thể tải số liệu thống kê hệ thống');
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchOverview();
  }, []);

  return (
    <div className="space-y-6 animate-fade-in-up">
      {/* Header title */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 pb-2 border-b border-crisp">
        <div>
          <h1 className="text-xl sm:text-2xl font-bold text-on-surface flex items-center gap-2">
            <span className="material-symbols-outlined text-[28px] text-primary">dashboard</span>
            <span>{t('overview.title', 'Tổng quan hệ thống')}</span>
          </h1>
          <p className="text-xs sm:text-sm text-outline mt-1">
            {t('overview.subtitle', 'Báo cáo số liệu toàn diện và tình trạng tài nguyên ở cấp toàn hệ thống.')}
          </p>
        </div>

        <button
          type="button"
          onClick={fetchOverview}
          disabled={isLoading}
          className="self-start sm:self-auto inline-flex items-center gap-1.5 px-3 py-1.5 bg-surface-card hover:bg-surface-hover text-on-surface text-xs font-medium rounded-xl border border-crisp transition-colors shadow-xs"
        >
          <span className={`material-symbols-outlined text-[16px] ${isLoading ? 'animate-spin' : ''}`}>
            sync
          </span>
          <span>{t('overview.refresh', 'Làm mới số liệu')}</span>
        </button>
      </div>

      {error && (
        <div className="p-4 rounded-2xl bg-rose-500/10 border border-rose-500/20 text-rose-700 text-xs flex items-center gap-2">
          <span className="material-symbols-outlined text-[18px]">error</span>
          <span>{error}</span>
        </div>
      )}

      {/* Metric Cards Grid */}
      {isLoading ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {[...Array(4)].map((_, i) => (
            <div key={i} className="h-32 rounded-2xl bg-surface-card border border-crisp animate-pulse" />
          ))}
        </div>
      ) : overview ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {/* Card 1: Users */}
          <div className="p-5 rounded-2xl bg-surface-card border border-crisp shadow-xs flex flex-col justify-between">
            <div className="flex items-center justify-between">
              <span className="text-xs font-medium text-outline">{t('overview.cards.totalUsers', 'Tổng số người dùng')}</span>
              <div className="w-9 h-9 rounded-xl bg-blue-500/10 text-blue-600 flex items-center justify-center">
                <span className="material-symbols-outlined text-[20px]">group</span>
              </div>
            </div>
            <div className="mt-3">
              <div className="text-2xl font-bold text-on-surface">{overview.totalUsers}</div>
              <div className="flex items-center gap-2 mt-2 text-[11px] text-outline">
                <span className="inline-flex items-center gap-1 text-emerald-600 font-medium">
                  <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                  {overview.activeUsers} {t('overview.cards.activeUsers', 'Hoạt động')}
                </span>
                <span>•</span>
                <span className="inline-flex items-center gap-1 text-rose-600 font-medium">
                  <span className="w-1.5 h-1.5 rounded-full bg-rose-500"></span>
                  {overview.lockedUsers} {t('overview.cards.lockedUsers', 'Bị khóa')}
                </span>
              </div>
            </div>
          </div>

          {/* Card 2: Workspaces */}
          <div className="p-5 rounded-2xl bg-surface-card border border-crisp shadow-xs flex flex-col justify-between">
            <div className="flex items-center justify-between">
              <span className="text-xs font-medium text-outline">{t('overview.cards.totalWorkspaces', 'Không gian làm việc')}</span>
              <div className="w-9 h-9 rounded-xl bg-purple-500/10 text-purple-600 flex items-center justify-center">
                <span className="material-symbols-outlined text-[20px]">corporate_fare</span>
              </div>
            </div>
            <div className="mt-3">
              <div className="text-2xl font-bold text-on-surface">{overview.totalWorkspaces}</div>
              <p className="mt-2 text-[11px] text-outline">
                {t('overview.cards.workspacesDesc', 'Tổng số Workspace đang hoạt động trên hệ thống')}
              </p>
            </div>
          </div>

          {/* Card 3: Projects */}
          <div className="p-5 rounded-2xl bg-surface-card border border-crisp shadow-xs flex flex-col justify-between">
            <div className="flex items-center justify-between">
              <span className="text-xs font-medium text-outline">{t('overview.cards.totalProjects', 'Dự án toàn hệ thống')}</span>
              <div className="w-9 h-9 rounded-xl bg-amber-500/10 text-amber-600 flex items-center justify-center">
                <span className="material-symbols-outlined text-[20px]">folder</span>
              </div>
            </div>
            <div className="mt-3">
              <div className="text-2xl font-bold text-on-surface">{overview.totalProjects}</div>
              <div className="flex items-center gap-2 mt-2 text-[11px] text-outline">
                <span className="text-emerald-600 font-medium">{overview.activeProjects} {t('overview.cards.activeProjects', 'Đang chạy')}</span>
                <span>•</span>
                <span className="text-outline font-medium">{overview.archivedProjects} {t('overview.cards.archivedProjects', 'Đã lưu trữ')}</span>
              </div>
            </div>
          </div>

          {/* Card 4: Tasks */}
          <div className="p-5 rounded-2xl bg-surface-card border border-crisp shadow-xs flex flex-col justify-between">
            <div className="flex items-center justify-between">
              <span className="text-xs font-medium text-outline">{t('overview.cards.totalTasks', 'Công việc (Tasks)')}</span>
              <div className="w-9 h-9 rounded-xl bg-teal-500/10 text-teal-600 flex items-center justify-center">
                <span className="material-symbols-outlined text-[20px]">task_alt</span>
              </div>
            </div>
            <div className="mt-3">
              <div className="text-2xl font-bold text-on-surface">{overview.totalTasks}</div>
              <p className="mt-2 text-[11px] text-outline">
                {t('overview.cards.tasksDesc', 'Tổng số tác vụ được quản lý trong mọi dự án')}
              </p>
            </div>
          </div>
        </div>
      ) : null}

      {/* Administration Highlights & Governance Sections */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 mt-6">
        {/* Governance & RBAC Notice */}
        <div className="p-6 rounded-2xl bg-surface-card border border-crisp shadow-xs space-y-4">
          <div className="flex items-center gap-2.5 text-primary">
            <span className="material-symbols-outlined text-[22px]">policy</span>
            <h2 className="text-sm font-semibold text-on-surface">
              {t('overview.governance.title', 'Chính sách kiểm soát truy cập (RBAC hai tầng)')}
            </h2>
          </div>

          <p className="text-xs text-outline leading-relaxed">
            {t('overview.governance.desc', 'Hệ thống áp dụng mô hình phân quyền hai tầng nghiêm ngặt nhằm đảm bảo tính bảo mật và riêng tư:')}
          </p>

          <div className="space-y-2 text-xs">
            <div className="p-3 rounded-xl bg-surface border border-crisp flex items-start gap-2.5">
              <span className="material-symbols-outlined text-[18px] text-emerald-600 shrink-0 mt-0.5">
                verified_user
              </span>
              <div>
                <strong className="text-on-surface">{t('overview.governance.auditTitle', 'Kiểm toán siêu dữ liệu (Read-only Audit View):')}</strong>
                <p className="text-outline mt-0.5">
                  {t('overview.governance.auditDesc', 'System Admin được phép xem danh mục Workspace và Project mà người dùng tham gia kèm vai trò tương ứng để phục vụ bàn giao và kiểm toán tài khoản.')}
                </p>
              </div>
            </div>

            <div className="p-3 rounded-xl bg-surface border border-crisp flex items-start gap-2.5">
              <span className="material-symbols-outlined text-[18px] text-amber-600 shrink-0 mt-0.5">
                lock
              </span>
              <div>
                <strong className="text-on-surface">{t('overview.governance.isolationTitle', 'Cách ly nội dung dữ liệu nghiệp vụ:')}</strong>
                <p className="text-outline mt-0.5">
                  {t('overview.governance.isolationDesc', 'System Admin không có quyền mặc định truy cập nội dung Task, Chat, Cuộc họp hoặc Đề xuất AI bên trong Project trừ khi được mời làm thành viên chính thức.')}
                </p>
              </div>
            </div>
          </div>
        </div>

        {/* Quick Management CTA */}
        <div className="p-6 rounded-2xl bg-surface-card border border-crisp shadow-xs flex flex-col justify-between space-y-4">
          <div>
            <div className="flex items-center gap-2.5 text-primary">
              <span className="material-symbols-outlined text-[22px]">manage_accounts</span>
              <h2 className="text-sm font-semibold text-on-surface">
                {t('overview.quickManage.title', 'Quản lý tài khoản & Kiểm toán dự án')}
              </h2>
            </div>
            <p className="text-xs text-outline mt-2 leading-relaxed">
              {t('overview.quickManage.desc', 'Truy cập danh sách tất cả tài khoản trong hệ thống để tìm kiếm, kiểm tra trạng thái hoạt động, khóa/mở khóa tài khoản khi có vi phạm, hoặc kiểm toán vai trò của nhân sự trước khi thu hồi quyền (Offboarding).')}
            </p>
          </div>

          <div className="pt-2 flex flex-wrap gap-2.5">
            <Link
              to="/admin/users"
              className="inline-flex items-center gap-2 px-4 py-2 bg-primary text-on-primary text-xs font-semibold rounded-xl hover:bg-primary/90 transition-all shadow-xs"
            >
              <span>{t('overview.quickManage.button', 'Quản lý người dùng & Kiểm toán')}</span>
              <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
            </Link>
            <Link
              to="/admin/workspaces"
              className="inline-flex items-center gap-2 px-4 py-2 bg-surface hover:bg-surface-hover text-on-surface text-xs font-semibold rounded-xl border border-crisp transition-all shadow-xs"
            >
              <span className="material-symbols-outlined text-[16px] text-primary">corporate_fare</span>
              <span>{t('overview.quickManage.workspacesButton', 'Quản trị Không gian & Dự án')}</span>
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
};
