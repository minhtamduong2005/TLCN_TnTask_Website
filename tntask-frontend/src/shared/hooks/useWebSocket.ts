import { useEffect, useState, useCallback, useRef } from 'react';
import { wsManager, WebSocketStatus } from '../lib/websocket-client';

/**
 * Hook kết nối WebSocket dùng chung cho toàn ứng dụng.
 */
export function useWebSocket() {
  const [status, setStatus] = useState<WebSocketStatus>(() => wsManager.getStatus());

  useEffect(() => {
    // Đăng ký lắng nghe thay đổi trạng thái kết nối
    const unsubscribe = wsManager.addStatusListener((newStatus) => {
      setStatus(newStatus);
    });

    // Tự động kết nối nếu có token và đang ngắt kết nối hoặc gặp lỗi
    if (wsManager.getStatus() === 'DISCONNECTED' || wsManager.getStatus() === 'ERROR') {
      wsManager.connect();
    }

    return () => {
      unsubscribe();
    };
  }, []);

  const sendMessage = useCallback((destination: string, body: unknown, headers?: Record<string, string>) => {
    return wsManager.sendMessage(destination, body, headers);
  }, []);

  const subscribe = useCallback((topic: string, handler: (data: unknown) => void) => {
    return wsManager.subscribe(topic, handler);
  }, []);

  return {
    status,
    isConnected: status === 'CONNECTED',
    sendMessage,
    subscribe,
    connect: () => wsManager.connect(),
    disconnect: () => wsManager.disconnect(),
  };
}

/**
 * Hook tiện ích để tự động subscribe vào một topic và unsubscribe khi unmount hoặc topic thay đổi.
 */
export function useSubscription<T = unknown>(
  topic: string | null | undefined,
  onMessage: (data: T) => void
) {
  const savedHandler = useRef(onMessage);

  useEffect(() => {
    savedHandler.current = onMessage;
  }, [onMessage]);

  useEffect(() => {
    if (!topic) return;

    const unsubscribe = wsManager.subscribe(topic, (data) => {
      if (savedHandler.current) {
        savedHandler.current(data as T);
      }
    });

    return () => {
      unsubscribe();
    };
  }, [topic]);
}
