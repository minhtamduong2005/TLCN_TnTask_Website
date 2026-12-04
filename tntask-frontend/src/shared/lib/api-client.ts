import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import i18n from '@/i18n';

const ACCESS_TOKEN_KEY = 'tntask_access_token';
const REFRESH_TOKEN_KEY = 'tntask_refresh_token';
const USER_KEY = 'tntask_user';

export const apiClient = axios.create({
  baseURL: '/api/v1',
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 15000,
});

// Request interceptor: attach bearer token if exists
apiClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token =
      localStorage.getItem(ACCESS_TOKEN_KEY) ||
      sessionStorage.getItem(ACCESS_TOKEN_KEY);
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

/** Endpoint công khai: 401 ở đây là sai thông tin đăng nhập, không phải hết hạn phiên (#7). */
const PUBLIC_AUTH_PATHS = [
  '/auth/login',
  '/auth/register',
  '/auth/google',
  '/auth/refresh',
  '/auth/forgot-password',
  '/auth/reset-password',
];

type RetriableConfig = InternalAxiosRequestConfig & { _retry?: boolean };

/** Một lần refresh dùng chung cho mọi request 401 đồng thời (và cho WebSocket, #74). */
let refreshPromise: Promise<string> | null = null;

/** Refresh thất bại vì phiên không còn hợp lệ (không phải lỗi mạng) — #75. */
export class RefreshAuthError extends Error {}

/**
 * #75: true khi refresh thất bại vì phiên hết hiệu lực — thiếu refresh token, response không có access token,
 * hoặc /auth/refresh trả 400/401/403. Lỗi mạng, timeout, 5xx → false (giữ phiên, thử lại sau).
 */
export function isAuthRefreshFailure(err: unknown): boolean {
  if (err instanceof RefreshAuthError) return true;
  if (axios.isAxiosError(err)) {
    const status = err.response?.status;
    return status === 400 || status === 401 || status === 403;
  }
  return false;
}

export function refreshAccessToken(): Promise<string> {
  if (!refreshPromise) {
    // Storage đang giữ refresh token là storage của phiên (ghi nhớ đăng nhập hay không)
    const storage = localStorage.getItem(REFRESH_TOKEN_KEY) ? localStorage : sessionStorage;
    const refreshToken = storage.getItem(REFRESH_TOKEN_KEY);
    refreshPromise = (async () => {
      if (!refreshToken) {
        throw new RefreshAuthError('missing refresh token');
      }
      // axios trần, không qua apiClient, để 401 của chính lần refresh không lặp lại interceptor
      const res = await axios.post('/api/v1/auth/refresh', { refreshToken }, { timeout: 15000 });
      const accessToken: string | undefined = res.data?.data?.accessToken;
      if (!accessToken) {
        throw new RefreshAuthError('refresh returned no access token');
      }
      storage.setItem(ACCESS_TOKEN_KEY, accessToken);
      return accessToken;
    })().finally(() => {
      refreshPromise = null;
    });
  }
  return refreshPromise;
}

/** Đọc `exp` (giây) trong payload JWT; lỗi giải mã → null (coi như hết hạn). */
function readJwtExp(token: string): number | null {
  try {
    const payload = token.split('.')[1];
    if (!payload) return null;
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
    const exp = JSON.parse(atob(padded))?.exp;
    return typeof exp === 'number' ? exp : null;
  } catch {
    return null;
  }
}

/**
 * #74: access token còn hạn ít nhất `minValiditySeconds` (mặc định 30 s), làm mới nếu cần.
 * Refresh lỗi xác thực → đăng xuất, trả null. Lỗi mạng → trả token cũ (kết nối sẽ thất bại và tự thử lại sau).
 */
export async function getFreshAccessToken(minValiditySeconds = 30): Promise<string | null> {
  const token = localStorage.getItem(ACCESS_TOKEN_KEY) || sessionStorage.getItem(ACCESS_TOKEN_KEY);
  if (token) {
    const exp = readJwtExp(token);
    if (exp !== null && exp - Date.now() / 1000 > minValiditySeconds) {
      return token;
    }
  }
  try {
    return await refreshAccessToken();
  } catch (err) {
    if (isAuthRefreshFailure(err)) {
      forceLogout(i18n.t('common:errors.sessionExpired', 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.'));
      return null;
    }
    return token;
  }
}

export function forceLogout(message: string): Error {
  localStorage.removeItem(ACCESS_TOKEN_KEY);
  localStorage.removeItem(REFRESH_TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
  sessionStorage.removeItem(ACCESS_TOKEN_KEY);
  sessionStorage.removeItem(REFRESH_TOKEN_KEY);
  sessionStorage.removeItem(USER_KEY);

  // Redirect to login if in browser and not on auth pages
  if (
    typeof window !== 'undefined' &&
    window.location.pathname !== '/login' &&
    window.location.pathname !== '/register'
  ) {
    window.location.href = '/login';
  }

  return new Error(message);
}

// Response interceptor: extract custom backend error message & handle session expiry
apiClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<{ message?: string; success?: boolean }>) => {
    const status = error.response?.status;

    if (status === 401) {
      const customMessage =
        error.response?.data?.message ||
        'Phiên đăng nhập đã hết hạn hoặc không hợp lệ. Vui lòng đăng nhập lại.';
      const original = error.config as RetriableConfig | undefined;
      const url = original?.url || '';
      const isPublicAuth = PUBLIC_AUTH_PATHS.some((p) => url.startsWith(p));

      if (isPublicAuth) {
        // Sai mật khẩu, token đặt lại hết hạn...: giữ nguyên trang, chỉ báo lỗi
        return Promise.reject(new Error(customMessage));
      }

      // #7: access token hết hạn → làm mới một lần rồi gửi lại request
      if (original && !original._retry) {
        original._retry = true;
        let accessToken: string;
        try {
          accessToken = await refreshAccessToken();
        } catch (refreshError) {
          // #75: chỉ đăng xuất khi phiên thật sự hết hiệu lực; lỗi mạng/timeout/5xx thì giữ phiên
          if (isAuthRefreshFailure(refreshError)) {
            return Promise.reject(forceLogout(customMessage));
          }
          return Promise.reject(
            new Error(i18n.t('common:errors.serverUnreachable', 'Không kết nối được máy chủ, vui lòng thử lại.'))
          );
        }
        original.headers.Authorization = `Bearer ${accessToken}`;
        return apiClient(original);
      }

      return Promise.reject(forceLogout(customMessage));
    }

    // 429 (giới hạn tần suất): lỗi thường, không refresh, không đăng xuất, không tự gửi lại
    if (status === 429) {
      const retryAfter = Number(error.response?.headers?.['retry-after']);
      const seconds = Number.isFinite(retryAfter) && retryAfter > 0 ? Math.ceil(retryAfter) : 60;
      return Promise.reject(
        new Error(
          error.response?.data?.message ||
            i18n.t(
              'common:errors.tooManyRequests',
              'Bạn thao tác quá nhanh, vui lòng thử lại sau {{seconds}} giây',
              { seconds }
            )
        )
      );
    }

    const customMessage =
      error.response?.data?.message ||
      error.message ||
      'Đã xảy ra lỗi khi kết nối tới máy chủ';
    return Promise.reject(new Error(customMessage));
  }
);
