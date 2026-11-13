import React from 'react';
import { useTranslation } from 'react-i18next';
import { NotificationItem } from '../types/notification.types';

interface NotificationItemViewProps {
  item: NotificationItem;
  onSelect: (item: NotificationItem) => void;
}

export const NotificationItemView: React.FC<NotificationItemViewProps> = ({ item, onSelect }) => {
  const { t } = useTranslation(['notification']);
  const getVisualConfig = () => {
    switch (item.type) {
      case 'TASK_ASSIGNED':
        return {
          icon: 'assignment_ind',
          iconBg: 'bg-blue-500/10 text-blue-600 dark:text-blue-400 border-blue-500/20',
          badgeText: 'Giao việc',
        };
      case 'TASK_STATUS_CHANGED':
        return {
          icon: 'published_with_changes',
          iconBg: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20',
          badgeText: 'Trạng thái',
        };
      case 'TASK_DEADLINE_APPROACHING':
        return {
          icon: 'alarm',
          iconBg: 'bg-rose-500/15 text-rose-600 dark:text-rose-400 border-rose-500/30 animate-pulse',
          badgeText: 'Gấp (24h)',
        };
      case 'CHAT_MENTION':
        return {
          icon: 'alternate_email',
          iconBg: 'bg-purple-500/10 text-purple-600 dark:text-purple-400 border-purple-500/20',
          badgeText: 'Nhắc tên',
        };
      case 'MEETING_INVITATION':
        return {
          icon: 'videocam',
          iconBg: 'bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 border-indigo-500/20',
          badgeText: 'Cuộc họp',
        };
      case 'PROJECT_MEMBER_ADDED':
        return {
          icon: 'group_add',
          iconBg: 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/20',
          badgeText: 'Dự án',
        };
      case 'PROJECT_ROLE_CHANGED':
        return {
          icon: 'admin_panel_settings',
          iconBg: 'bg-teal-500/10 text-teal-600 dark:text-teal-400 border-teal-500/20',
          badgeText: 'Vai trò',
        };
      case 'TASK_OVERDUE':
        return {
          icon: 'event_busy',
          iconBg: 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border-rose-500/20',
          badgeText: t('notification:badge.taskOverdue', 'Quá hạn'),
        };
      case 'MEETING_STARTING_SOON':
        return {
          icon: 'schedule',
          iconBg: 'bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 border-indigo-500/20',
          badgeText: t('notification:badge.meetingSoon', 'Sắp họp'),
        };
      case 'MEETING_CANCELLED':
        return {
          icon: 'event_busy',
          iconBg: 'bg-surface-container text-on-surface-variant border-outline-variant/30',
          badgeText: t('notification:badge.meetingCancelled', 'Hủy họp'),
        };
      case 'MEETING_ENDED':
        return {
          icon: 'videocam_off',
          iconBg: 'bg-surface-container text-on-surface-variant border-outline-variant/30',
          badgeText: t('notification:badge.meetingEnded', 'Kết thúc họp'),
        };
      case 'AI_SUGGESTION_PENDING':
        return {
          icon: 'auto_awesome',
          iconBg: 'bg-fuchsia-500/10 text-fuchsia-600 dark:text-fuchsia-400 border-fuchsia-500/20',
          badgeText: t('notification:badge.aiPending', 'Đề xuất AI'),
        };
      case 'WORKSPACE_INVITATION':
        return {
          icon: 'mail',
          iconBg: 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/20',
          badgeText: t('notification:badge.workspaceInvitation', 'Lời mời'),
        };
      case 'WORKSPACE_ROLE_CHANGED':
        return {
          icon: 'admin_panel_settings',
          iconBg: 'bg-teal-500/10 text-teal-600 dark:text-teal-400 border-teal-500/20',
          badgeText: t('notification:badge.workspaceRole', 'Vai trò'),
        };
      case 'SYSTEM_ROLE_CHANGED':
        return {
          icon: 'shield_person',
          iconBg: 'bg-teal-500/10 text-teal-600 dark:text-teal-400 border-teal-500/20',
          badgeText: t('notification:badge.systemRole', 'Vai trò hệ thống'),
        };
      case 'WORKSPACE_SUSPENDED':
        return {
          icon: 'block',
          iconBg: 'bg-red-500/10 text-red-600 dark:text-red-400 border-red-500/20',
          badgeText: t('notification:badge.suspended', 'Tạm đình chỉ'),
        };
      case 'PROJECT_SUSPENDED':
        return {
          icon: 'block',
          iconBg: 'bg-red-500/10 text-red-600 dark:text-red-400 border-red-500/20',
          badgeText: t('notification:badge.suspended', 'Tạm đình chỉ'),
        };
      case 'WORKSPACE_UNSUSPENDED':
        return {
          icon: 'lock_open',
          iconBg: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20',
          badgeText: t('notification:badge.reinstated', 'Mở lại'),
        };
      case 'PROJECT_UNSUSPENDED':
        return {
          icon: 'lock_open',
          iconBg: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20',
          badgeText: t('notification:badge.reinstated', 'Mở lại'),
        };
      case 'ACCOUNT_UNLOCKED':
        return {
          icon: 'lock_open',
          iconBg: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/20',
          badgeText: t('notification:badge.accountUnlocked', 'Tài khoản'),
        };
      default:
        return {
          icon: 'notifications',
          iconBg: 'bg-surface-container text-on-surface-variant border-outline-variant/30',
          badgeText: 'Thông báo',
        };
    }
  };

  const { icon, iconBg, badgeText } = getVisualConfig();

  const formatRelativeTime = (isoString?: string) => {
    if (!isoString) return '';
    const date = new Date(isoString);
    const now = new Date();
    const diffMs = now.getTime() - date.getTime();
    const diffSec = Math.floor(diffMs / 1000);
    const diffMin = Math.floor(diffSec / 60);
    const diffHour = Math.floor(diffMin / 60);
    const diffDay = Math.floor(diffHour / 24);

    if (diffSec < 45) return 'Vừa xong';
    if (diffMin < 60) return `${diffMin} phút trước`;
    if (diffHour < 24) return `${diffHour} giờ trước`;
    if (diffDay === 1) return 'Hôm qua';
    if (diffDay < 7) return `${diffDay} ngày trước`;
    return date.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit' });
  };

  return (
    <button
      type="button"
      onClick={() => onSelect(item)}
      className={`w-full text-left p-3 rounded-xl transition-all flex items-start gap-3 group relative ${!item.isRead
          ? 'bg-primary/5 hover:bg-primary/10 border border-primary/20 shadow-2xs'
          : 'hover:bg-surface-hover/80 border border-transparent'
        }`}
    >
      {/* Icon đại diện loại thông báo */}
      <div
        className={`w-9 h-9 rounded-xl flex items-center justify-center shrink-0 border ${iconBg} transition-transform group-hover:scale-105`}
      >
        <span className="material-symbols-outlined text-[18px]">{icon}</span>
      </div>

      {/* Nội dung thông báo */}
      <div className="flex-1 min-w-0 pr-4">
        <div className="flex items-center gap-1.5 mb-0.5">
          <span className="text-[10px] font-semibold uppercase px-1.5 py-0.2 rounded bg-surface-container-high/60 text-outline border border-outline-variant/20">
            {badgeText}
          </span>
          <span className="text-[10px] text-outline font-mono">
            {formatRelativeTime(item.createdAt)}
          </span>
        </div>

        <h4
          className={`text-xs truncate leading-snug ${!item.isRead ? 'font-bold text-on-surface' : 'font-medium text-on-surface-variant'
            }`}
        >
          {item.title}
        </h4>

        <p className="text-[11px] text-outline line-clamp-2 leading-relaxed mt-0.5">
          {item.content}
        </p>
      </div>

      {/* Dấu chấm xanh thông báo chưa đọc */}
      {!item.isRead && (
        <span
          className="absolute right-3 top-3.5 w-2 h-2 rounded-full bg-primary ring-4 ring-primary/20 shrink-0"
          title="Chưa đọc"
        />
      )}
    </button>
  );
};

