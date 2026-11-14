import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { NotificationItem } from '../types/notification.types';
import { NotificationItemView } from './NotificationItemView';

interface NotificationPopoverProps {
  notifications: NotificationItem[];
  unreadCount: number;
  isLoading: boolean;
  onSelect: (item: NotificationItem) => void;
  onMarkAllAsRead: () => void;
  onClose: () => void;
}

export const NotificationPopover: React.FC<NotificationPopoverProps> = ({
  notifications,
  unreadCount,
  isLoading,
  onSelect,
  onMarkAllAsRead,
  onClose,
}) => {
  const { t } = useTranslation(['notification', 'common']);
  const [filter, setFilter] = useState<'all' | 'unread'>('all');

  const displayedNotifications = notifications.filter((n) => {
    if (filter === 'unread') return !n.isRead;
    return true;
  });

  return (
    <div className="w-[360px] sm:w-[400px] max-h-[520px] bg-surface-card border border-crisp rounded-2xl shadow-xl flex flex-col overflow-hidden animate-in fade-in zoom-in-95 duration-150 z-50">
      {/* Header */}
      <div className="p-3.5 border-b border-crisp flex items-center justify-between gap-3 bg-surface-container-lowest/50">
        <div className="flex items-center gap-2">
          <div className="w-7 h-7 rounded-lg bg-primary/10 text-primary flex items-center justify-center">
            <span className="material-symbols-outlined text-[18px]">notifications</span>
          </div>
          <div>
            <h3 className="text-xs font-bold text-on-surface leading-none">{t('notification:popover.title', 'Thông báo')}</h3>
            <span className="text-[10px] text-outline font-medium">
              {unreadCount > 0
                ? t('notification:popover.unreadCount', '{{count}} chưa đọc', { count: unreadCount })
                : t('notification:popover.allRead', 'Đã xem hết')}
            </span>
          </div>
        </div>

        <div className="flex items-center gap-1.5">
          {unreadCount > 0 && (
            <button
              type="button"
              onClick={onMarkAllAsRead}
              className="text-[11px] text-primary hover:text-primary/80 font-medium px-2 py-1 rounded-lg hover:bg-primary/10 transition-colors flex items-center gap-1"
              title={t('notification:popover.markAllRead', 'Đánh dấu tất cả là đã đọc')}
            >
              <span className="material-symbols-outlined text-[14px]">done_all</span>
              <span className="hidden sm:inline">{t('notification:popover.markAllReadShort', 'Đã đọc tất cả')}</span>
            </button>
          )}

          <button
            type="button"
            onClick={onClose}
            className="w-7 h-7 rounded-lg flex items-center justify-center text-outline hover:text-on-surface hover:bg-surface-hover transition-colors"
            title={t('common:actions.close', 'Đóng')}
          >
            <span className="material-symbols-outlined text-[16px]">close</span>
          </button>
        </div>
      </div>

      {/* Filter Tabs */}
      <div className="px-3 pt-2 pb-1 border-b border-crisp flex items-center gap-2 text-xs bg-surface-container-lowest/20">
        <button
          type="button"
          onClick={() => setFilter('all')}
          className={`px-2.5 py-1 rounded-lg font-medium transition-all ${filter === 'all'
              ? 'bg-surface-hover text-primary font-bold shadow-2xs'
              : 'text-outline hover:text-on-surface'
            }`}
        >
          {t('notification:popover.tabAll', 'Tất cả ({{count}})', { count: notifications.length })}
        </button>
        <button
          type="button"
          onClick={() => setFilter('unread')}
          className={`px-2.5 py-1 rounded-lg font-medium transition-all ${filter === 'unread'
              ? 'bg-surface-hover text-primary font-bold shadow-2xs'
              : 'text-outline hover:text-on-surface'
            }`}
        >
          {t('notification:popover.tabUnread', 'Chưa đọc ({{count}})', { count: unreadCount })}
        </button>
      </div>

      {/* Notification List */}
      <div className="flex-1 overflow-y-auto p-2 space-y-1 divide-y divide-crisp/40 max-h-[380px] custom-scrollbar">
        {isLoading && notifications.length === 0 ? (
          <div className="py-12 flex flex-col items-center justify-center gap-2 text-outline">
            <span className="material-symbols-outlined text-[28px] animate-spin">progress_activity</span>
            <span className="text-xs">{t('notification:popover.loading', 'Đang tải thông báo...')}</span>
          </div>
        ) : displayedNotifications.length === 0 ? (
          <div className="py-12 flex flex-col items-center justify-center gap-2 text-outline text-center px-4">
            <div className="w-12 h-12 rounded-full bg-surface-container flex items-center justify-center text-outline">
              <span className="material-symbols-outlined text-[24px]">notifications_paused</span>
            </div>
            <p className="text-xs font-semibold text-on-surface">
              {filter === 'unread'
                ? t('notification:popover.emptyUnread', 'Không có thông báo chưa đọc nào')
                : t('notification:popover.empty', 'Bạn chưa có thông báo nào')}
            </p>
            <p className="text-[11px] text-outline max-w-[240px]">
              {t(
                'notification:popover.emptyHint',
                'Các thông báo khi có công việc mới, cập nhật tiến độ hoặc cuộc họp sẽ xuất hiện tại đây.'
              )}
            </p>
          </div>
        ) : (
          displayedNotifications.map((item) => (
            <div key={item.id} className="pt-1">
              <NotificationItemView item={item} onSelect={onSelect} />
            </div>
          ))
        )}
      </div>

      {/* Footer Info */}
      <div className="p-2 border-t border-crisp text-center text-[10px] text-outline bg-surface-container-lowest/30">
        {t('notification:popover.footer', 'Trung tâm thông báo thời gian thực TnTask')}
      </div>
    </div>
  );
};

