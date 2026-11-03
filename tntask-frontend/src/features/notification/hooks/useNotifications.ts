import { useState, useEffect, useCallback, useMemo } from 'react';
import { notificationApi } from '../api/notificationApi';
import { NotificationItem } from '../types/notification.types';
import { useSubscription } from '@/shared/hooks/useWebSocket';
import { authApi } from '@/features/auth/api/authApi';

export function useNotifications() {
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [unreadCount, setUnreadCount] = useState<number>(0);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isError, setIsError] = useState<boolean>(false);

  const currentUser = useMemo(() => authApi.getStoredUser(), []);
  const userId = currentUser?.id;

  // Lấy danh sách thông báo ban đầu
  const fetchNotifications = useCallback(async () => {
    if (!authApi.isAuthenticated()) {
      setIsLoading(false);
      return;
    }

    try {
      setIsLoading(true);
      setIsError(false);
      const data = await notificationApi.getNotifications(0, 30);
      setNotifications(data.notifications || []);
      setUnreadCount(data.unreadCount || 0);
    } catch (err) {
      console.error('[Notification] Lỗi khi tải danh sách thông báo:', err);
      setIsError(true);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchNotifications();
  }, [fetchNotifications]);

  // Lắng nghe thông báo thời gian thực qua WebSocket (STOMP topic)
  const notificationTopic = userId ? `/topic/user/${userId}/notifications` : null;

  useSubscription<NotificationItem>(notificationTopic, (incoming) => {
    if (!incoming || !incoming.id) return;

    setNotifications((prev) => {
      // Tránh trùng lặp nếu nhận lại cùng ID
      if (prev.some((n) => n.id === incoming.id)) {
        return prev;
      }
      return [incoming, ...prev];
    });

    if (!incoming.isRead) {
      setUnreadCount((prev) => prev + 1);
    }
  });

  // Đánh dấu 1 thông báo đã đọc
  const markAsRead = useCallback(async (notificationId: string) => {
    // Optimistic UI update
    setNotifications((prev) =>
      prev.map((n) => (n.id === notificationId ? { ...n, isRead: true } : n))
    );
    setUnreadCount((prev) => Math.max(0, prev - 1));

    try {
      await notificationApi.markAsRead(notificationId);
    } catch (err) {
      console.warn('[Notification] Lỗi khi đánh dấu đã đọc:', err);
    }
  }, []);

  // Đánh dấu tất cả thông báo đã đọc
  const markAllAsRead = useCallback(async () => {
    // Optimistic UI update
    setNotifications((prev) => prev.map((n) => ({ ...n, isRead: true })));
    setUnreadCount(0);

    try {
      await notificationApi.markAllAsRead();
    } catch (err) {
      console.warn('[Notification] Lỗi khi đánh dấu tất cả đã đọc:', err);
    }
  }, []);

  return {
    notifications,
    unreadCount,
    isLoading,
    isError,
    markAsRead,
    markAllAsRead,
    refresh: fetchNotifications,
  };
}

