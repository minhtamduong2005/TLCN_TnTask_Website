import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';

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
      localStorage.getItem('tntask_access_token') ||
      sessionStorage.getItem('tntask_access_token');
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// Response interceptor: extract custom backend error message & handle session expiry
apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<{ message?: string; success?: boolean }>) => {
    const status = error.response?.status;

    if (status === 401) {
      localStorage.removeItem('tntask_access_token');
      localStorage.removeItem('tntask_refresh_token');
      localStorage.removeItem('tntask_user');
      sessionStorage.removeItem('tntask_access_token');
      sessionStorage.removeItem('tntask_refresh_token');
      sessionStorage.removeItem('tntask_user');

      const customMessage =
        error.response?.data?.message ||
        'Phiên đăng nhập đã hết hạn hoặc không hợp lệ. Vui lòng đăng nhập lại.';

      // Redirect to login if in browser and not on auth pages
      if (
        typeof window !== 'undefined' &&
        window.location.pathname !== '/login' &&
        window.location.pathname !== '/register'
      ) {
        window.location.href = '/login';
      }

      return Promise.reject(new Error(customMessage));
    }

    const customMessage =
      error.response?.data?.message ||
      error.message ||
      'Đã xảy ra lỗi khi kết nối tới máy chủ';
    return Promise.reject(new Error(customMessage));
  }
);
