import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { dashboardApi } from '../api/dashboardApi';
import { MemberWorkload } from '../types';
import { extractServerMessage } from '@/shared/utils/uiMessage';

interface MemberWorkloadSectionProps {
  projectId: string;
  isPM: boolean;
  onNavigateToTasks?: (memberId?: string) => void;
}

export const MemberWorkloadSection: React.FC<MemberWorkloadSectionProps> = ({
  projectId,
  isPM,
  onNavigateToTasks,
}) => {
  const { t } = useTranslation(['project', 'common', 'task']);
  const [workloads, setWorkloads] = useState<MemberWorkload[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<{ message?: string } | null>(null);

  useEffect(() => {
    let isMounted = true;
    setLoading(true);
    setError(null);

    dashboardApi
      .getMemberWorkload(projectId)
      .then((data) => {
        if (isMounted) setWorkloads(data);
      })
      .catch((err) => {
        console.error('Lỗi khi tải thống kê khối lượng công việc thành viên:', err);
        if (isMounted) setError({ message: extractServerMessage(err) });
      })
      .finally(() => {
        if (isMounted) setLoading(false);
      });

    return () => {
      isMounted = false;
    };
  }, [projectId]);

  if (loading) {
    return (
      <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex items-center justify-center min-h-[160px]">
        <div className="flex items-center gap-2.5 text-on-surface-variant text-xs font-medium">
          <span className="w-4 h-4 border-2 border-primary border-t-transparent rounded-full animate-spin" />
          <span>{t('project:dashboard.loadingMembers', 'Đang tải dữ liệu phân bổ công việc...')}</span>
        </div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-5 rounded-2xl border border-outline-variant/40 bg-surface flex items-center gap-3 text-error text-xs">
        <span className="material-symbols-outlined text-[20px]">error</span>
        <span>{error.message || t('project:dashboard.loadMembersError', 'Không thể tải thống kê thành viên')}</span>
      </div>
    );
  }

  return (
    <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col gap-5 shadow-xs">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex items-start gap-3">
          <div className="w-10 h-10 rounded-xl bg-purple-500/10 text-purple-600 dark:text-purple-400 flex items-center justify-center shrink-0">
            <span className="material-symbols-outlined text-[22px]">badge</span>
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-sm font-semibold text-on-surface">
                {isPM
                  ? t('project:dashboard.memberWorkloadTitle', 'Khối lượng công việc theo thành viên')
                  : t('project:dashboard.myWorkloadTitle', 'Khối lượng công việc của bạn')}
              </h3>
              <span className="px-2 py-0.5 rounded-full text-[10px] font-medium bg-surface-container-high text-on-surface-variant">
                {isPM
                  ? t('project:membersCount', { count: workloads.length, defaultValue: '{{count}} thành viên' })
                  : t('project:personalStats', 'Cá nhân')}
              </span>
            </div>
            <p className="text-xs text-on-surface-variant mt-0.5">
              {isPM
                ? t(
                    'project:dashboard.memberWorkloadSubtitle',
                    'Thống kê số lượng công việc đang làm, đã hoàn thành và quá hạn để cân đối phân công'
                  )
                : t(
                    'project:dashboard.myWorkloadSubtitle',
                    'Theo dõi tiến độ các đầu việc được giao cho bạn trong dự án này'
                  )}
            </p>
          </div>
        </div>

        {onNavigateToTasks && (
          <button
            type="button"
            onClick={() => onNavigateToTasks()}
            className="text-xs text-primary font-medium hover:underline self-start sm:self-auto shrink-0 flex items-center gap-1"
          >
            <span>{t('task:viewAll', 'Xem danh sách công việc')}</span>
            <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
          </button>
        )}
      </div>

      {/* Content Grid */}
      {workloads.length === 0 ? (
        <div className="py-8 text-center text-on-surface-variant text-xs">
          {t('project:dashboard.noMemberWorkload', 'Chưa có phân công công việc nào cho thành viên')}
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3.5">
          {workloads.map((w) => {
            const hasOverdue = w.overdueTasks > 0;
            return (
              <div
                key={w.userId}
                className={`p-4 rounded-xl border transition-all flex flex-col justify-between gap-3 ${
                  hasOverdue
                    ? 'border-error/30 bg-error-container/5 hover:border-error/50'
                    : 'border-outline-variant/30 bg-surface-container-lowest hover:border-outline-variant/60'
                }`}
              >
                {/* Top info */}
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 rounded-full bg-primary/10 text-primary font-bold flex items-center justify-center text-xs overflow-hidden shrink-0">
                    {w.avatarUrl ? (
                      <img src={w.avatarUrl} alt={w.fullName} className="w-full h-full object-cover" />
                    ) : (
                      w.fullName.charAt(0).toUpperCase()
                    )}
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-1.5">
                      <p className="text-xs font-semibold text-on-surface truncate">{w.fullName}</p>
                      {w.role === 'PROJECT_MANAGER' && (
                        <span className="px-1.5 py-0.2 rounded text-[9px] font-semibold bg-amber-500/10 text-amber-600 dark:text-amber-400 shrink-0">
                          PM
                        </span>
                      )}
                    </div>
                    <p className="text-[11px] text-on-surface-variant truncate">{w.email}</p>
                  </div>
                </div>

                {/* KPI metrics row */}
                <div className="grid grid-cols-4 gap-2 pt-1 border-t border-outline-variant/20 text-center">
                  <div className="flex flex-col">
                    <span className="text-[10px] text-on-surface-variant font-medium">{t('task:stats.total', 'Tổng')}</span>
                    <span className="text-xs font-bold text-on-surface">{w.totalTasks}</span>
                  </div>
                  <div className="flex flex-col">
                    <span className="text-[10px] text-secondary font-medium">{t('task:stats.inProgress', 'Đang làm')}</span>
                    <span className="text-xs font-bold text-secondary">{w.inProgressTasks}</span>
                  </div>
                  <div className="flex flex-col">
                    <span className="text-[10px] text-emerald-600 dark:text-emerald-400 font-medium">{t('task:stats.done', 'Đã xong')}</span>
                    <span className="text-xs font-bold text-emerald-600 dark:text-emerald-400">{w.doneTasks}</span>
                  </div>
                  <div className="flex flex-col">
                    <span className={`text-[10px] font-medium ${hasOverdue ? 'text-error font-bold' : 'text-on-surface-variant'}`}>
                      {t('task:stats.overdue', 'Quá hạn')}
                    </span>
                    <span className={`text-xs font-bold ${hasOverdue ? 'text-error' : 'text-on-surface-variant'}`}>
                      {w.overdueTasks}
                    </span>
                  </div>
                </div>

                {/* Progress bar */}
                <div className="flex flex-col gap-1 pt-0.5">
                  <div className="flex items-center justify-between text-[11px]">
                    <span className="text-on-surface-variant">{t('project:dashboard.personalProgress', 'Tiến độ cá nhân')}</span>
                    <span className="font-semibold text-primary">{w.completionPercent}%</span>
                  </div>
                  <div className="w-full h-1.5 rounded-full bg-surface-container-high overflow-hidden">
                    <div
                      className={`h-full transition-all duration-500 rounded-full ${
                        hasOverdue ? 'bg-amber-500' : 'bg-primary'
                      }`}
                      style={{ width: `${w.completionPercent}%` }}
                    />
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

