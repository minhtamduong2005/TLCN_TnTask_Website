import { useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { adminApi } from '../api/adminApi';
import { ADMIN_AUDIT_ACTIONS, AdminAuditAction, AdminAuditLog, PageResponse } from '../types';

const PAGE_SIZE = 20;

/** #46: nhật ký thao tác của Quản trị viên hệ thống (chỉ đọc). */
export const AdminAuditLogPage = () => {
  const { t, i18n } = useTranslation('admin');
  const [actionFilter, setActionFilter] = useState<AdminAuditAction | ''>('');
  const [currentPage, setCurrentPage] = useState(0);
  const [logsPage, setLogsPage] = useState<PageResponse<AdminAuditLog> | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [hasError, setHasError] = useState(false);

  const load = useCallback(async () => {
    setIsLoading(true);
    setHasError(false);
    try {
      const data = await adminApi.getAuditLogs({
        action: actionFilter || undefined,
        page: currentPage,
        size: PAGE_SIZE,
      });
      setLogsPage(data);
    } catch {
      setHasError(true);
    } finally {
      setIsLoading(false);
    }
  }, [actionFilter, currentPage]);

  useEffect(() => {
    load();
  }, [load]);

  const formatDateTime = (iso: string) => {
    try {
      return new Date(iso).toLocaleString(i18n.language === 'en' ? 'en-US' : 'vi-VN');
    } catch {
      return iso;
    }
  };

  const actionLabel = (action: AdminAuditAction) => t(`audit.actions.${action}`, action);

  return (
    <div className="space-y-5">
      <div className="flex flex-col md:flex-row md:items-end md:justify-between gap-3">
        <div>
          <h1 className="text-lg font-semibold text-on-surface">{t('audit.title', 'Nhật ký quản trị')}</h1>
          <p className="text-xs text-outline">
            {t('audit.subtitle', 'Các thao tác khóa, đổi vai trò, xóa tài khoản và tạm đình chỉ của Quản trị viên hệ thống')}
          </p>
        </div>
        <div className="w-full md:w-56">
          <select
            value={actionFilter}
            onChange={(e) => {
              setActionFilter(e.target.value as AdminAuditAction | '');
              setCurrentPage(0);
            }}
            className="w-full px-3 py-2 bg-surface text-on-surface text-xs rounded-xl border border-crisp focus:outline-hidden focus:ring-1 focus:ring-primary transition-all"
          >
            <option value="">{t('audit.filterAll', 'Tất cả thao tác')}</option>
            {ADMIN_AUDIT_ACTIONS.map((a) => (
              <option key={a} value={a}>
                {actionLabel(a)}
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="bg-surface-card border border-crisp rounded-2xl overflow-hidden">
        {isLoading ? (
          <div className="py-20 flex flex-col items-center justify-center text-outline gap-2">
            <span className="material-symbols-outlined text-[32px] animate-spin text-primary">progress_activity</span>
            <span className="text-xs">{t('audit.loading', 'Đang tải nhật ký...')}</span>
          </div>
        ) : hasError ? (
          <div className="py-16 text-center text-xs text-error">
            {t('audit.loadError', 'Không tải được nhật ký quản trị. Vui lòng thử lại.')}
          </div>
        ) : logsPage && logsPage.content.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-surface/80 border-b border-crisp text-outline uppercase font-semibold text-[10px] tracking-wider">
                <tr>
                  <th className="px-5 py-3.5">{t('audit.table.time', 'Thời gian')}</th>
                  <th className="px-4 py-3.5">{t('audit.table.admin', 'Quản trị viên')}</th>
                  <th className="px-4 py-3.5">{t('audit.table.action', 'Thao tác')}</th>
                  <th className="px-4 py-3.5">{t('audit.table.target', 'Đối tượng')}</th>
                  <th className="px-5 py-3.5">{t('audit.table.detail', 'Chi tiết')}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-crisp">
                {logsPage.content.map((log) => (
                  <tr key={log.id} className="hover:bg-surface-hover/50 transition-colors">
                    <td className="px-5 py-3.5 whitespace-nowrap text-on-surface-variant">{formatDateTime(log.createdAt)}</td>
                    <td className="px-4 py-3.5 text-on-surface">{log.adminEmail}</td>
                    <td className="px-4 py-3.5 font-medium text-on-surface">{actionLabel(log.action)}</td>
                    <td className="px-4 py-3.5 text-on-surface">
                      <span className="text-outline">{t(`audit.targetTypes.${log.targetType}`, log.targetType)}:</span>{' '}
                      {log.targetName || log.targetId}
                    </td>
                    <td className="px-5 py-3.5 text-on-surface-variant break-words">{log.detail || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="py-16 text-center text-xs text-outline">{t('audit.empty', 'Chưa có thao tác quản trị nào')}</div>
        )}

        {logsPage && logsPage.totalPages > 1 && (
          <div className="flex items-center justify-between px-5 py-3 border-t border-crisp text-xs text-outline">
            <span>
              {t('audit.pageInfo', 'Trang {{page}} / {{total}}', {
                page: logsPage.number + 1,
                total: logsPage.totalPages,
              })}
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={logsPage.first || isLoading}
                onClick={() => setCurrentPage((p) => Math.max(0, p - 1))}
                className="px-3 py-1.5 rounded-lg border border-crisp disabled:opacity-40 hover:bg-surface-hover"
              >
                {t('audit.prev', 'Trước')}
              </button>
              <button
                type="button"
                disabled={logsPage.last || isLoading}
                onClick={() => setCurrentPage((p) => p + 1)}
                className="px-3 py-1.5 rounded-lg border border-crisp disabled:opacity-40 hover:bg-surface-hover"
              >
                {t('audit.next', 'Sau')}
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
