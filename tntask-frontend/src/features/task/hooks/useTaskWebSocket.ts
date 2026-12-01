import { useEffect, useRef } from 'react';

export interface TaskWebSocketEvent {
  eventType: 'STATUS_UPDATED' | 'TASK_CREATED' | 'TASK_UPDATED' | 'TASK_DELETED' | 'ASSIGNEES_UPDATED';
  projectId: string;
  taskId: string;
  sprintId?: string | null;
  status?: string;
  task?: { title?: string; [key: string]: unknown };
  updatedByUserId?: string;
  warningMessage?: string | null;
  warningCode?: string | null;
  warningParams?: Record<string, string> | null;
  timestamp: string;
}

/**
 * Pure Native WebSocket STOMP client for real-time Kanban Board synchronization.
 * Zero external dependencies (avoids Vite / CommonJS global polyfill crashes).
 * Automatically connects to backend STOMP endpoint `/api/v1/ws-raw` and subscribes to `/topic/projects/{projectId}/tasks`.
 */
export function useTaskWebSocket(
  projectId: string | null | undefined,
  onEvent: (event: TaskWebSocketEvent) => void
) {
  const onEventRef = useRef(onEvent);
  onEventRef.current = onEvent;

  useEffect(() => {
    if (!projectId) return;

    let isMounted = true;
    let socket: WebSocket | null = null;
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
    let heartbeatTimer: ReturnType<typeof setInterval> | null = null;
    // Server gửi frame ERROR (vd. không có quyền nghe topic) -> dừng hẳn, không reconnect vô hạn
    let stopped = false;
    let attempt = 0;

    const scheduleReconnect = () => {
      if (!isMounted || stopped) return;
      // Backoff lũy thừa: 3,5s, 7s, 14s... tối đa 60s
      const delay = Math.min(3500 * 2 ** attempt, 60000);
      attempt += 1;
      reconnectTimer = setTimeout(connect, delay);
    };

    const connect = () => {
      try {
        const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const host = window.location.host;
        const wsUrl = `${protocol}//${host}/api/v1/ws-raw`;

        socket = new WebSocket(wsUrl);

        socket.onopen = () => {
          if (!isMounted || !socket) return;

          const token =
            localStorage.getItem('tntask_access_token') ||
            sessionStorage.getItem('tntask_access_token');

          // Send STOMP CONNECT frame
          let connectFrame = 'CONNECT\naccept-version:1.1,1.2\nheart-beat:10000,10000\n';
          if (token) {
            connectFrame += `Authorization:Bearer ${token}\n`;
          }
          connectFrame += '\n\0';

          socket.send(connectFrame);
        };

        socket.onmessage = (event) => {
          if (!isMounted) return;
          const data = event.data;
          if (typeof data !== 'string') return;

          // Split multiple frames or heartbeat newlines
          const rawFrames = data.split('\0');
          for (const rawFrame of rawFrames) {
            const trimmed = rawFrame.trim();
            if (!trimmed) continue;

            const splitIdx = trimmed.indexOf('\n\n') !== -1
              ? trimmed.indexOf('\n\n')
              : trimmed.indexOf('\r\n\r\n');

            let headerPart = trimmed;
            let bodyPart = '';

            if (splitIdx !== -1) {
              headerPart = trimmed.substring(0, splitIdx);
              bodyPart = trimmed.substring(splitIdx).trim();
            }

            const lines = headerPart.split(/\r?\n/);
            const command = lines[0].trim();

            if (command === 'ERROR') {
              stopped = true;
              console.warn('[WebSocket] Server rejected Kanban subscription:', trimmed);
            } else if (command === 'CONNECTED') {
              attempt = 0;
              // Successfully connected to STOMP broker -> subscribe to project tasks topic
              const subFrame = `SUBSCRIBE\nid:sub-${projectId}\ndestination:/topic/projects/${projectId}/tasks\n\n\0`;
              if (socket && socket.readyState === WebSocket.OPEN) {
                socket.send(subFrame);
              }

              // Start client heartbeat ping every 10s
              if (heartbeatTimer) clearInterval(heartbeatTimer);
              heartbeatTimer = setInterval(() => {
                if (socket && socket.readyState === WebSocket.OPEN) {
                  socket.send('\n');
                }
              }, 10000);
            } else if (command === 'MESSAGE') {
              if (bodyPart) {
                try {
                  const eventData = JSON.parse(bodyPart) as TaskWebSocketEvent;
                  onEventRef.current(eventData);
                } catch (parseErr) {
                  console.warn('[WebSocket] Cannot parse event payload:', parseErr, bodyPart);
                }
              }
            }
          }
        };

        socket.onerror = () => {
          // Handled in onclose
        };

        socket.onclose = () => {
          if (heartbeatTimer) {
            clearInterval(heartbeatTimer);
            heartbeatTimer = null;
          }
          scheduleReconnect();
        };
      } catch {
        scheduleReconnect();
      }
    };

    connect();

    return () => {
      isMounted = false;
      if (reconnectTimer) clearTimeout(reconnectTimer);
      if (heartbeatTimer) clearInterval(heartbeatTimer);

      if (socket) {
        try {
          if (socket.readyState === WebSocket.OPEN) {
            socket.send(`UNSUBSCRIBE\nid:sub-${projectId}\n\n\0`);
            socket.send('DISCONNECT\n\n\0');
          }
          socket.close();
        } catch {
          // socket đã đóng hoặc chưa mở: không còn gì để dọn
        }
      }
    };
  }, [projectId]);
}
