import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { History, Loader2, RefreshCw } from 'lucide-react';
import { activityLogApi } from '../api/activityLogApi';
import { ActivityLogItem } from '../types';
import { ActivityTimelineItem } from './ActivityTimelineItem';
import { UiMessage, formatUiMessage, uiError } from '@/shared/utils/uiMessage';

interface TaskActivityHistoryTabProps {
  projectId: string;
  taskId: string;
}

export const TaskActivityHistoryTab: React.FC<TaskActivityHistoryTabProps> = ({
  projectId,
  taskId,
}) => {
  const { t } = useTranslation(['activitylog']);
  const [logs, setLogs] = useState<ActivityLogItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<UiMessage | null>(null);

  const fetchLogs = async () => {
    try {
      setIsLoading(true);
      setError(null);
      const data = await activityLogApi.getTaskLogs(projectId, taskId);
      setLogs(data);
    } catch (err) {
      setError(uiError(err, 'activitylog:taskHistory.loadFailed', 'Không thể tải lịch sử hoạt động của công việc'));
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchLogs();
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [projectId, taskId]);

  return (
    <div className="flex-1 p-5 overflow-y-auto flex flex-col bg-surface dark:bg-[#1c1816]">
      {/* Header bar */}
      <div className="flex items-center justify-between pb-3 mb-3 border-b border-outline-variant/20 dark:border-white/10">
        <div className="flex items-center gap-2 text-xs font-semibold text-on-surface">
          <History className="w-4 h-4 text-primary" />
          <span>{t('activitylog:taskHistory.title', 'Lịch sử thay đổi ({{count}})', { count: logs.length })}</span>
        </div>
        <button
          type="button"
          onClick={fetchLogs}
          disabled={isLoading}
          className="p-1.5 text-outline hover:text-on-surface hover:bg-surface-container rounded-lg transition-colors"
          title={t('activitylog:taskHistory.reload', 'Tải lại')}
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
        </button>
      </div>

      {isLoading ? (
        <div className="flex-1 flex flex-col items-center justify-center py-10 text-outline">
          <Loader2 className="w-6 h-6 animate-spin mb-2 text-primary" />
          <p className="text-xs">{t('activitylog:taskHistory.loading', 'Đang tải lịch sử hoạt động...')}</p>
        </div>
      ) : error ? (
        <div className="p-4 rounded-xl bg-error-container/20 border border-error/20 text-error text-xs">
          {formatUiMessage(t, error)}
        </div>
      ) : logs.length === 0 ? (
        <div className="flex-1 flex flex-col items-center justify-center py-12 text-center text-outline">
          <History className="w-8 h-8 opacity-40 mb-2" />
          <p className="text-xs font-medium">{t('activitylog:taskHistory.empty', 'Chưa có bản ghi hoạt động nào')}</p>
          <p className="text-[11px] text-outline/80 mt-0.5">
            {t(
              'activitylog:taskHistory.emptyHint',
              'Các thao tác tạo, gán người thực hiện, sửa đổi trạng thái sẽ được ghi nhận tại đây'
            )}
          </p>
        </div>
      ) : (
        <div className="relative pl-2">
          {/* Timeline continuous vertical line */}
          <div className="absolute left-[19px] top-4 bottom-4 w-0.5 bg-outline-variant/30 dark:bg-white/10" />

          <div className="divide-y divide-outline-variant/15 dark:divide-white/5">
            {logs.map((log) => (
              <ActivityTimelineItem key={log.id} item={log} compact />
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
