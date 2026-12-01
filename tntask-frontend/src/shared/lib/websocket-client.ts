import { Client, IFrame, StompSubscription } from '@stomp/stompjs';
import { forceLogout, getFreshAccessToken, isAuthRefreshFailure, refreshAccessToken } from './api-client';

export type WebSocketStatus = 'DISCONNECTED' | 'CONNECTING' | 'CONNECTED' | 'ERROR';

type MessageHandler = (data: unknown) => void;
type StatusListener = (status: WebSocketStatus) => void;

const getBrokerURL = (): string => {
  const isHttps = typeof window !== 'undefined' && window.location.protocol === 'https:';
  const host = typeof window !== 'undefined' ? window.location.host : 'localhost:3000';
  return `${isHttps ? 'wss:' : 'ws:'}//${host}/api/v1/ws`;
};

class WebSocketManager {
  private client: Client | null = null;
  private status: WebSocketStatus = 'DISCONNECTED';
  private subscriptions: Map<string, Set<MessageHandler>> = new Map();
  private activeStompSubs: Map<string, StompSubscription> = new Map();
  private statusListeners: Set<StatusListener> = new Set();
  private isExplicitlyClosed = false;
  // Server gửi frame ERROR (giờ chỉ còn khi CONNECT bị từ chối: token sai/hết hạn, tài khoản bị khóa;
  // SUBSCRIBE bị từ chối được server bỏ qua âm thầm, #57): dừng tự kết nối lại để không lặp vô hạn
  private stoppedByError = false;
  // #74: CONNECT bị từ chối thì refresh token một lần rồi kết nối lại; lần từ chối thứ hai liên tiếp thì dừng
  private authRetried = false;
  // #84: refresh lỗi không phải xác thực (5xx, timeout, mạng) thì thử kết nối lại, giãn cách 5 s · 2^n (tối đa 60 s)
  private refreshRetryTimer: ReturnType<typeof setTimeout> | null = null;
  private refreshRetryCount = 0;

  public getStatus(): WebSocketStatus {
    return this.status;
  }

  public isConnected(): boolean {
    return this.status === 'CONNECTED' && !!this.client?.connected;
  }

  public connect(): void {
    if (this.status === 'CONNECTED' || this.status === 'CONNECTING') {
      return;
    }

    const token =
      typeof window !== 'undefined'
        ? localStorage.getItem('tntask_access_token') ||
          sessionStorage.getItem('tntask_access_token')
        : null;

    if (!token) {
      console.warn('[WebSocket] Không tìm thấy JWT token trong storage. Huỷ kết nối.');
      this.setStatus('DISCONNECTED');
      return;
    }

    this.isExplicitlyClosed = false;
    this.stoppedByError = false;
    this.setStatus('CONNECTING');

    const brokerURL = getBrokerURL();
    console.warn('[WebSocket] Đang khởi tạo kết nối STOMP tới:', brokerURL);

    const stompClient = new Client({
      brokerURL,
      connectHeaders: {
        Authorization: `Bearer ${token}`,
      },
      // #74: mỗi lần (kết nối lại) dùng access token còn hạn, làm mới qua /auth/refresh nếu sắp hết hạn
      beforeConnect: async () => {
        const currentToken = await getFreshAccessToken();
        if (!currentToken) {
          // Phiên hết hiệu lực (đã đăng xuất): dừng hẳn, không thử lại
          this.stoppedByError = true;
          await stompClient.deactivate();
          // #85: chưa có socket nên không callback nào đổi trạng thái; về DISCONNECTED để
          // subscribe() sau khi đăng nhập lại (SPA, không tải lại trang) gọi được connect()
          if (this.client === stompClient) {
            this.client = null;
            this.setStatus('DISCONNECTED');
          }
          return;
        }
        stompClient.connectHeaders = {
          Authorization: `Bearer ${currentToken}`,
        };
      },
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      reconnectDelay: 5000,

      debug: (msg: string) => {
        console.warn('[STOMP Debug]', msg);
      },

      onConnect: () => {
        // Bỏ qua callback trễ của client cũ đã bị thay bằng client mới
        if (this.client !== stompClient) return;
        console.warn('[WebSocket] ✅ Kết nối STOMP thành công');
        this.authRetried = false;
        this.refreshRetryCount = 0;
        this.setStatus('CONNECTED');
        this.resubscribeAll();
      },

      onDisconnect: () => {
        // Bỏ qua callback trễ của client cũ đã bị thay bằng client mới
        if (this.client !== stompClient) return;
        console.warn('[WebSocket] STOMP ngắt kết nối');
        this.activeStompSubs.clear();
        if (this.stoppedByError) {
          this.setStatus('ERROR');
        } else if (!this.isExplicitlyClosed) {
          this.setStatus('CONNECTING');
        } else {
          this.setStatus('DISCONNECTED');
        }
      },

      onStompError: (frame: IFrame) => {
        // Bỏ qua callback trễ của client cũ đã bị thay bằng client mới
        if (this.client !== stompClient) return;
        console.error('[WebSocket] ❌ Lỗi STOMP frame:', frame.headers?.['message'], frame.body);
        // Tắt auto-reconnect của lần kết nối này; useWebSocket sẽ kết nối lại ở lần mount sau (status ERROR)
        this.stoppedByError = true;
        stompClient.deactivate().catch((err) => console.warn('[WebSocket] Lỗi khi deactivate:', err));
        this.setStatus('ERROR');

        // #74: token có thể vừa bị từ chối (hết hạn, lệch giờ) — refresh một lần rồi kết nối lại.
        // Refresh lỗi xác thực (refresh token hết hạn, tài khoản bị khóa) thì đăng xuất.
        if (!this.authRetried && !this.isExplicitlyClosed) {
          this.authRetried = true;
          refreshAccessToken()
            .then(() => {
              if (this.client === stompClient && !this.isExplicitlyClosed) {
                this.client = null;
                this.status = 'DISCONNECTED';
                this.connect();
              }
            })
            .catch((err) => {
              if (isAuthRefreshFailure(err)) {
                forceLogout(frame.headers?.['message'] || 'Unauthorized');
                return;
              }
              // #84: refresh lỗi mạng/5xx/timeout — không đăng xuất, lên lịch kết nối lại có giãn cách.
              // Đặt lại authRetried để lần CONNECT bị từ chối kế tiếp lại được refresh.
              if (this.client !== stompClient || this.isExplicitlyClosed) return;
              this.authRetried = false;
              const delay = Math.min(5000 * 2 ** this.refreshRetryCount, 60000);
              this.refreshRetryCount++;
              this.clearRefreshRetry();
              console.warn(`[WebSocket] Làm mới token lỗi, thử kết nối lại sau ${delay / 1000}s`);
              this.refreshRetryTimer = setTimeout(() => {
                this.refreshRetryTimer = null;
                if (this.client === stompClient && !this.isExplicitlyClosed) {
                  this.client = null;
                  this.status = 'DISCONNECTED';
                  this.connect();
                }
              }, delay);
            });
        }
      },

      onWebSocketError: (event: Event) => {
        // Bỏ qua callback trễ của client cũ đã bị thay bằng client mới
        if (this.client !== stompClient) return;
        console.error('[WebSocket] ❌ Lỗi WebSocket transport:', event);
        this.setStatus('ERROR');
      },

      onWebSocketClose: (event: CloseEvent) => {
        // Bỏ qua callback trễ của client cũ đã bị thay bằng client mới
        if (this.client !== stompClient) return;
        console.warn('[WebSocket] Đóng WebSocket connection:', event);
        this.activeStompSubs.clear();
        if (this.stoppedByError) {
          this.setStatus('ERROR');
        } else if (!this.isExplicitlyClosed) {
          this.setStatus('CONNECTING');
        } else {
          this.setStatus('DISCONNECTED');
        }
      },
    });

    this.client = stompClient;
    stompClient.activate();
  }

  public disconnect(): void {
    this.isExplicitlyClosed = true;
    this.clearRefreshRetry();
    this.activeStompSubs.clear();
    if (this.client) {
      try {
        this.client.deactivate();
      } catch (err) {
        console.warn('[WebSocket] Lỗi khi deactivate:', err);
      }
      this.client = null;
    }
    this.setStatus('DISCONNECTED');
  }

  public subscribe(topic: string, handler: MessageHandler): () => void {
    if (!this.subscriptions.has(topic)) {
      this.subscriptions.set(topic, new Set());
    }
    this.subscriptions.get(topic)!.add(handler);

    // Nếu STOMP đã kết nối và chưa đăng ký topic này, tạo STOMP subscription
    if (this.isConnected() && !this.activeStompSubs.has(topic)) {
      this.bindStompSubscription(topic);
    } else if (this.status === 'DISCONNECTED' || this.status === 'ERROR') {
      this.connect();
    }

    // Trả về hàm hủy đăng ký (unsubscribe)
    return () => {
      const handlers = this.subscriptions.get(topic);
      if (handlers) {
        handlers.delete(handler);
        if (handlers.size === 0) {
          this.subscriptions.delete(topic);
          const stompSub = this.activeStompSubs.get(topic);
          if (stompSub) {
            try {
              stompSub.unsubscribe();
            } catch {
              // bỏ qua
            }
            this.activeStompSubs.delete(topic);
          }
        }
      }
    };
  }

  public sendMessage(destination: string, body: unknown, headers: Record<string, string> = {}): boolean {
    if (!this.isConnected() || !this.client) {
      console.warn('[WebSocket] Không thể gửi tin nhắn vì chưa kết nối:', destination);
      return false;
    }

    try {
      this.client.publish({
        destination,
        headers,
        body: JSON.stringify(body),
      });
      return true;
    } catch (err) {
      console.error('[WebSocket] Lỗi khi gửi STOMP frame:', err);
      return false;
    }
  }

  public addStatusListener(listener: StatusListener): () => void {
    this.statusListeners.add(listener);
    listener(this.status);
    return () => {
      this.statusListeners.delete(listener);
    };
  }

  private setStatus(status: WebSocketStatus): void {
    if (this.status === status) return;
    this.status = status;
    this.statusListeners.forEach((listener) => {
      try {
        listener(status);
      } catch (e) {
        console.error(e);
      }
    });
  }

  private clearRefreshRetry(): void {
    if (this.refreshRetryTimer) {
      clearTimeout(this.refreshRetryTimer);
      this.refreshRetryTimer = null;
    }
  }

  private bindStompSubscription(topic: string): void {
    if (!this.client || !this.client.connected) return;

    try {
      console.warn(`[WebSocket] Đăng ký lắng nghe STOMP topic: ${topic}`);
      const stompSub = this.client.subscribe(topic, (message) => {
        try {
          const parsed = JSON.parse(message.body);
          const handlers = this.subscriptions.get(topic);
          if (handlers) {
            handlers.forEach((h) => h(parsed));
          }
        } catch {
          const handlers = this.subscriptions.get(topic);
          if (handlers) {
            handlers.forEach((h) => h(message.body));
          }
        }
      });

      this.activeStompSubs.set(topic, stompSub);
    } catch (err) {
      console.error(`[WebSocket] Lỗi khi đăng ký topic ${topic}:`, err);
    }
  }

  private resubscribeAll(): void {
    this.activeStompSubs.clear();
    for (const topic of this.subscriptions.keys()) {
      this.bindStompSubscription(topic);
    }
  }
}

export const wsManager = new WebSocketManager();
