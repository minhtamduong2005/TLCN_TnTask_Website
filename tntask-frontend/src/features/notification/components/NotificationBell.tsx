import React, { useState, useRef, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { useNotifications } from '../hooks/useNotifications';
import { NotificationPopover } from './NotificationPopover';
import { NotificationItem } from '../types/notification.types';

export interface NotificationBellProps {
  onNavigate?: (resourceType: string, resourceId?: string | null) => void;
  className?: string;
}

export const NotificationBell: React.FC<NotificationBellProps> = ({ onNavigate, className = '' }) => {
  const { t } = useTranslation(['notification']);
  const [isOpen, setIsOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  const {
    notifications,
    unreadCount,
    isLoading,
    markAsRead,
    markAllAsRead,
  } = useNotifications();

  // Đóng popover khi nhấp ra ngoài
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    };

    if (isOpen) {
      document.addEventListener('mousedown', handleClickOutside);
    }
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [isOpen]);

  const handleSelectItem = (item: NotificationItem) => {
    // 1. Đánh dấu đã đọc
    if (!item.isRead) {
      markAsRead(item.id);
    }

    // 2. Tự động đóng popover
    setIsOpen(false);

    // 3. Thực hiện điều hướng thông minh (FR-NOTI-05)
    if (onNavigate && item.resourceType) {
      onNavigate(item.resourceType, item.resourceId);
    }
  };

  return (
    <div className={`relative ${className}`} ref={containerRef}>
      {/* Nút Chuông Thông Báo */}
      <button
        type="button"
        onClick={() => setIsOpen((prev) => !prev)}
        className={`relative w-8 h-8 rounded-xl flex items-center justify-center transition-all ${isOpen
            ? 'bg-primary/10 text-primary border border-primary/30'
            : 'text-outline hover:text-on-surface hover:bg-surface-hover border border-crisp'
          }`}
        title={t('notification:bell.title', 'Thông báo')}
      >
        <span
          className={`material-symbols-outlined text-[18px] transition-transform ${unreadCount > 0 ? 'text-primary' : ''
            }`}
        >
          notifications
        </span>

        {/* Huy hiệu số lượng chưa đọc */}
        {unreadCount > 0 && (
          <span className="absolute -top-1 -right-1 min-w-[18px] h-[18px] px-1 rounded-full bg-rose-600 text-white font-mono text-[10px] font-bold flex items-center justify-center shadow-xs border-2 border-surface animate-in zoom-in duration-150">
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}
      </button>

      {/* Popover danh sách thông báo */}
      {isOpen && (
        <div className="absolute right-0 top-full mt-2 z-50">
          <NotificationPopover
            notifications={notifications}
            unreadCount={unreadCount}
            isLoading={isLoading}
            onSelect={handleSelectItem}
            onMarkAllAsRead={markAllAsRead}
            onClose={() => setIsOpen(false)}
          />
        </div>
      )}
    </div>
  );
};

