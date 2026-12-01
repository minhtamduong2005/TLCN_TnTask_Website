import React, { useEffect, useState } from 'react';
import { Trans, useTranslation } from 'react-i18next';
import {
  Activity,
  Filter,
  History,
  Info,
  Loader2,
  RefreshCw,
  Sparkles,
} from 'lucide-react';
import { activityLogApi } from '../api/activityLogApi';
import { ActivityAction, ActivityLogItem } from '../types';
import { ActivityTimelineItem } from './ActivityTimelineItem';
import type { ProjectMember } from '@/features/project/types';
import { getActivityActionLabel } from '@/shared/utils/activityActionLabel';
import { UiMessage, formatUiMessage, uiError } from '@/shared/utils/uiMessage';

interface ProjectActivityLogViewProps {
  projectId: string;
  /** #54: thành viên project để lọc theo người thực hiện */
  members?: ProjectMember[];
}

type CategoryFilter = 'ALL' | 'TASK' | 'SPRINT' | 'MEMBER' | 'AI' | 'PROJECT' | 'MEETING';

// Nhóm action cho bộ lọc; nhãn dịch lúc render để đổi ngôn ngữ là đổi theo.
const ACTION_GROUPS: { category: Exclude<CategoryFilter, 'ALL'>; actions: ActivityAction[] }[] = [
  {
    category: 'TASK',
    actions: [
      'TASK_CREATED',
      'TASK_UPDATED',
      'TASK_STATUS_CHANGED',
      'TASK_ASSIGNED',
      'TASK_UNASSIGNED',
      'TASK_DELETED',
      'SUBTASK_CREATED',
      'SUBTASK_STATUS_CHANGED',
      'SUBTASK_DELETED',
    ],
  },
  {
    category: 'SPRINT',
    actions: ['SPRINT_CREATED', 'SPRINT_UPDATED', 'SPRINT_STARTED', 'SPRINT_COMPLETED', 'SPRINT_DELETED'],
  },
  { category: 'MEMBER', actions: ['MEMBER_ADDED', 'MEMBER_ROLE_CHANGED', 'MEMBER_REMOVED'] },
  { category: 'AI', actions: ['AI_PROPOSAL_CONFIRMED', 'AI_PROPOSAL_REJECTED'] },
  { category: 'PROJECT', actions: ['PROJECT_CREATED', 'PROJECT_UPDATED', 'PROJECT_ARCHIVED', 'PROJECT_UNARCHIVED'] },
  {
    category: 'MEETING',
    actions: [
      'MEETING_CREATED',
      'MEETING_UPDATED',
      'MEETING_STARTED',
      'MEETING_CANCELLED',
      'MEETING_ENDED',
      'MEETING_TRANSCRIPT_SUBMITTED',
    ],
  },
];

/** #54: 'yyyy-mm-dd' (giờ local) -> ISO đầu ngày hoặc cuối ngày */
const toIsoBoundary = (date: string, endOfDay: boolean): string => {
  const [y, m, d] = date.split('-').map(Number);
  const local = endOfDay ? new Date(y, m - 1, d, 23, 59, 59, 999) : new Date(y, m - 1, d, 0, 0, 0, 0);
  return local.toISOString();
};

export const ProjectActivityLogView: React.FC<ProjectActivityLogViewProps> = ({
  projectId,
  members = [],
}) => {
  const { t } = useTranslation(['activitylog', 'common']);
  const getCategoryLabel = (c: CategoryFilter): string => {
    switch (c) {
      case 'TASK':
        return t('activitylog:categories.task', 'Công việc');
      case 'SPRINT':
        return t('activitylog:categories.sprint', 'Sprint');
      case 'MEMBER':
        return t('activitylog:categories.member', 'Thành viên');
      case 'AI':
        return t('activitylog:categories.ai', 'AI Đề xuất');
      case 'PROJECT':
        return t('activitylog:categories.project', 'Dự án');
      case 'MEETING':
        return t('activitylog:categories.meeting', 'Cuộc họp');
      default:
        return t('activitylog:categories.all', 'Tất cả');
    }
  };
  const [logs, setLogs] = useState<ActivityLogItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isLoadingMore, setIsLoadingMore] = useState(false);
  const [error, setError] = useState<UiMessage | null>(null);

  // Filters
  const [category, setCategory] = useState<CategoryFilter>('ALL');
  const [selectedAction, setSelectedAction] = useState<ActivityAction | ''>('');
  const [selectedUserId, setSelectedUserId] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [totalElements, setTotalElements] = useState(0);

  const fetchLogs = async (pageNum = 0, append = false) => {
    try {
      if (append) {
        setIsLoadingMore(true);
      } else {
        setIsLoading(true);
      }
      setError(null);

      let resourceTypeFilter: string | undefined = undefined;
      if (category === 'TASK') resourceTypeFilter = 'TASK';
      else if (category === 'SPRINT') resourceTypeFilter = 'SPRINT';
      else if (category === 'MEMBER') resourceTypeFilter = 'MEMBER';
      else if (category === 'AI') resourceTypeFilter = 'AI_SUGGESTION';
      else if (category === 'PROJECT') resourceTypeFilter = 'PROJECT';
      else if (category === 'MEETING') resourceTypeFilter = 'MEETING';
      // #54: action đã xác định loại tài nguyên -> không gửi resourceType để tránh tổ hợp rỗng
      if (selectedAction) resourceTypeFilter = undefined;

      // #54: chọn ngược khoảng ngày thì đổi chỗ
      let from = fromDate;
      let to = toDate;
      if (from && to && from > to) [from, to] = [to, from];

      const response = await activityLogApi.getProjectLogs(projectId, {
        page: pageNum,
        size: 20,
        resourceType: resourceTypeFilter,
        action: selectedAction || undefined,
        userId: selectedUserId || undefined,
        fromTime: from ? toIsoBoundary(from, false) : undefined,
        toTime: to ? toIsoBoundary(to, true) : undefined,
      });

      if (append) {
        setLogs((prev) => [...prev, ...response.items]);
      } else {
        setLogs(response.items);
      }

      setPage(response.page);
      setHasNext(response.hasNext);
      setTotalElements(response.totalElements);
    } catch (err) {
      setError(uiError(err, 'activitylog:view.loadFailed', 'Không thể tải nhật ký hoạt động của dự án'));
    } finally {
      setIsLoading(false);
      setIsLoadingMore(false);
    }
  };

  useEffect(() => {
    fetchLogs(0, false);
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [projectId, category, selectedAction, selectedUserId, fromDate, toDate]);

  return (
    <div className="flex flex-col gap-6 animate-fade-in max-w-5xl mx-auto">
      {/* Header and Filter Banner */}
      <div className="flex flex-col md:flex-row items-start md:items-center justify-between gap-4 p-5 rounded-2xl bg-surface border border-outline-variant/30 shadow-xs">
        <div>
          <div className="flex items-center gap-2">
            <div className="p-2 rounded-xl bg-primary/10 text-primary">
              <History className="w-5 h-5" />
            </div>
            <div>
              <h2 className="text-base font-bold text-on-surface">
                {t('activitylog:view.title', 'Nhật ký hoạt động')}
              </h2>
              <p className="text-xs text-on-surface-variant">
                {t('activitylog:view.subtitle', 'Theo dõi đầy đủ, minh bạch lịch sử thay đổi của dự án')}
              </p>
            </div>
          </div>
        </div>

        {/* Refresh and total count */}
        <div className="flex items-center gap-3 self-end md:self-auto">
          <span className="text-xs font-medium text-outline">
            <Trans
              i18nKey="activitylog:view.total"
              defaults="Tổng cộng: <b>{{count}}</b> sự kiện"
              count={totalElements}
              values={{ count: totalElements }}
              components={{ b: <strong className="text-on-surface" /> }}
            />
          </span>
          <button
            type="button"
            onClick={() => fetchLogs(0, false)}
            disabled={isLoading}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface transition-colors"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
            <span>{t('activitylog:view.refresh', 'Làm mới')}</span>
          </button>
        </div>
      </div>

      {/* Category Pills & Action Filters */}
      <div className="flex flex-wrap items-center justify-between gap-3 p-4 rounded-xl bg-surface border border-outline-variant/30 shadow-xs">
        {/* Category switcher */}
        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            onClick={() => {
              setCategory('ALL');
              setSelectedAction('');
            }}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
              category === 'ALL'
                ? 'bg-primary text-white shadow-xs'
                : 'bg-surface-container hover:bg-surface-container-high text-on-surface-variant'
            }`}
          >
            {getCategoryLabel('ALL')}
          </button>
          <button
            type="button"
            onClick={() => {
              setCategory('TASK');
              setSelectedAction('');
            }}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
              category === 'TASK'
                ? 'bg-primary text-white shadow-xs'
                : 'bg-surface-container hover:bg-surface-container-high text-on-surface-variant'
            }`}
          >
            {getCategoryLabel('TASK')}
          </button>
          <button
            type="button"
            onClick={() => {
              setCategory('SPRINT');
              setSelectedAction('');
            }}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
              category === 'SPRINT'
                ? 'bg-primary text-white shadow-xs'
                : 'bg-surface-container hover:bg-surface-container-high text-on-surface-variant'
            }`}
          >
            {getCategoryLabel('SPRINT')}
          </button>
          <button
            type="button"
            onClick={() => {
              setCategory('MEMBER');
              setSelectedAction('');
            }}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
              category === 'MEMBER'
                ? 'bg-primary text-white shadow-xs'
                : 'bg-surface-container hover:bg-surface-container-high text-on-surface-variant'
            }`}
          >
            {getCategoryLabel('MEMBER')}
          </button>
          <button
            type="button"
            onClick={() => {
              setCategory('AI');
              setSelectedAction('');
            }}
            className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-all flex items-center gap-1 ${
              category === 'AI'
                ? 'bg-primary text-white shadow-xs'
                : 'bg-surface-container hover:bg-surface-container-high text-on-surface-variant'
            }`}
          >
            <Sparkles className="w-3.5 h-3.5" />
            <span>{getCategoryLabel('AI')}</span>
          </button>
          {(['PROJECT', 'MEETING'] as const).map((c) => (
            <button
              key={c}
              type="button"
              onClick={() => {
                setCategory(c);
                setSelectedAction('');
              }}
              className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition-all ${
                category === c
                  ? 'bg-primary text-white shadow-xs'
                  : 'bg-surface-container hover:bg-surface-container-high text-on-surface-variant'
              }`}
            >
              {getCategoryLabel(c)}
            </button>
          ))}
        </div>

        {/* #54: Lọc theo người thực hiện và khoảng thời gian (FR-LOG-02) */}
        <div className="flex flex-wrap items-center gap-2">
          <select
            value={selectedUserId}
            onChange={(e) => setSelectedUserId(e.target.value)}
            className="text-xs bg-surface-container border border-outline-variant/40 rounded-lg px-2.5 py-1.5 text-on-surface focus:outline-hidden focus:border-primary"
          >
            <option value="">{t('activitylog:filters.allUsers', 'Tất cả thành viên')}</option>
            {members.map((m) => (
              <option key={m.userId} value={m.userId}>
                {m.fullName}
              </option>
            ))}
          </select>
          <label className="flex items-center gap-1 text-xs text-on-surface-variant">
            <span>{t('activitylog:filters.from', 'Từ ngày')}</span>
            <input
              type="date"
              value={fromDate}
              onChange={(e) => setFromDate(e.target.value)}
              className="text-xs bg-surface-container border border-outline-variant/40 rounded-lg px-2 py-1 text-on-surface focus:outline-hidden focus:border-primary"
            />
          </label>
          <label className="flex items-center gap-1 text-xs text-on-surface-variant">
            <span>{t('activitylog:filters.to', 'Đến ngày')}</span>
            <input
              type="date"
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
              className="text-xs bg-surface-container border border-outline-variant/40 rounded-lg px-2 py-1 text-on-surface focus:outline-hidden focus:border-primary"
            />
          </label>
          {(fromDate || toDate) && (
            <button
              type="button"
              onClick={() => {
                setFromDate('');
                setToDate('');
              }}
              className="text-xs font-semibold text-primary hover:underline"
            >
              {t('activitylog:filters.clearDates', 'Xóa khoảng ngày')}
            </button>
          )}
        </div>

        {/* Action specific dropdown */}
        <div className="flex items-center gap-2">
          <Filter className="w-4 h-4 text-outline" />
          <select
            value={selectedAction}
            onChange={(e) => setSelectedAction(e.target.value as ActivityAction | '')}
            className="text-xs bg-surface-container border border-outline-variant/40 rounded-lg px-2.5 py-1.5 text-on-surface focus:outline-hidden focus:border-primary"
          >
            <option value="">{t('activitylog:filters.allActions', 'Tất cả hành động')}</option>
            {ACTION_GROUPS.filter((g) => category === 'ALL' || category === g.category).map((g) => (
              <optgroup key={g.category} label={getCategoryLabel(g.category)}>
                {g.actions.map((a) => (
                  <option key={a} value={a}>
                    {getActivityActionLabel(a, t)}
                  </option>
                ))}
              </optgroup>
            ))}
          </select>
        </div>
      </div>

      {/* Append-only disclaimer badge */}
      <div className="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-surface-container-low border border-outline-variant/30 text-xs text-on-surface-variant">
        <Info className="w-4 h-4 text-primary shrink-0" />
        <span>
          <strong>{t('activitylog:view.appendOnlyTitle', 'Ràng buộc hệ thống:')}</strong>{' '}
          {t(
            'activitylog:view.appendOnlyBody',
            'Dữ liệu nhật ký là chỉ ghi (Append-Only), không cho phép chỉnh sửa hoặc xóa nhằm bảo đảm tính toàn vẹn và minh bạch.'
          )}
        </span>
      </div>

      {/* Main Timeline Card */}
      <div className="p-6 rounded-2xl bg-surface border border-outline-variant/30 shadow-xs">
        {isLoading ? (
          <div className="flex flex-col items-center justify-center py-16 text-outline">
            <Loader2 className="w-8 h-8 animate-spin mb-3 text-primary" />
            <p className="text-sm font-medium">{t('activitylog:view.loading', 'Đang tải nhật ký hoạt động...')}</p>
          </div>
        ) : error ? (
          <div className="p-4 rounded-xl bg-error-container/20 border border-error/20 text-error text-sm">
            {formatUiMessage(t, error)}
          </div>
        ) : logs.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-16 text-center text-outline">
            <Activity className="w-12 h-12 opacity-30 mb-3" />
            <p className="text-sm font-medium text-on-surface">
              {t('activitylog:view.empty', 'Chưa có hoạt động nào phù hợp')}
            </p>
            <p className="text-xs text-outline max-w-sm mt-1">
              {t(
                'activitylog:view.emptyHint',
                'Các thao tác của thành viên trong dự án sẽ được tự động ghi nhận tại đây theo thời gian thực.'
              )}
            </p>
          </div>
        ) : (
          <div className="relative pl-3">
            {/* Continuous timeline line */}
            <div className="absolute left-[23px] top-6 bottom-6 w-0.5 bg-outline-variant/30 dark:bg-white/10" />

            <div className="divide-y divide-outline-variant/15 dark:divide-white/5">
              {logs.map((log) => (
                <ActivityTimelineItem key={log.id} item={log} />
              ))}
            </div>

            {/* Load More Button */}
            {hasNext && (
              <div className="pt-6 flex justify-center">
                <button
                  type="button"
                  onClick={() => fetchLogs(page + 1, true)}
                  disabled={isLoadingMore}
                  className="flex items-center gap-2 px-5 py-2 text-xs font-semibold rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface border border-outline-variant/30 transition-all shadow-xs"
                >
                  {isLoadingMore ? (
                    <>
                      <Loader2 className="w-4 h-4 animate-spin text-primary" />
                      <span>{t('activitylog:view.loadingMore', 'Đang tải thêm...')}</span>
                    </>
                  ) : (
                    <span>{t('activitylog:view.loadMore', 'Xem thêm hoạt động cũ hơn')}</span>
                  )}
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
};
