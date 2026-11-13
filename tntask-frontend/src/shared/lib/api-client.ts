import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';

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

/** Một lần refresh dùng chung cho mọi request 401 đồng thời. */
let refreshPromise: Promise<string> | null = null;

function refreshAccessToken(): Promise<string> {
  if (!refreshPromise) {
    // Storage đang giữ refresh token là storage của phiên (ghi nhớ đăng nhập hay không)
    const storage = localStorage.getItem(REFRESH_TOKEN_KEY) ? localStorage : sessionStorage;
    const refreshToken = storage.getItem(REFRESH_TOKEN_KEY);
    refreshPromise = (async () => {
      if (!refreshToken) {
        throw new Error('missing refresh token');
      }
      // axios trần, không qua apiClient, để 401 của chính lần refresh không lặp lại interceptor
      const res = await axios.post('/api/v1/auth/refresh', { refreshToken }, { timeout: 15000 });
      const accessToken: string | undefined = res.data?.data?.accessToken;
      if (!accessToken) {
        throw new Error('refresh returned no access token');
      }
      storage.setItem(ACCESS_TOKEN_KEY, accessToken);
      return accessToken;
    })().finally(() => {
      refreshPromise = null;
    });
  }
  return refreshPromise;
}

function forceLogout(message: string): Error {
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
        try {
          const accessToken = await refreshAccessToken();
          original.headers.Authorization = `Bearer ${accessToken}`;
          return apiClient(original);
        } catch {
          return Promise.reject(forceLogout(customMessage));
        }
      }

      return Promise.reject(forceLogout(customMessage));
    }

    const customMessage =
      error.response?.data?.message ||
      error.message ||
      'Đã xảy ra lỗi khi kết nối tới máy chủ';
    return Promise.reject(new Error(customMessage));
  }
);
