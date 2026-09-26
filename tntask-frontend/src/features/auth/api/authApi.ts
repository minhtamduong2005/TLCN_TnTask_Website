import { apiClient } from '@/shared/lib/api-client';
import {
  AuthResponse,
  BaseResponse,
  LoginRequest,
  RegisterRequest,
  UserResponse,
} from '../types';

export const TOKEN_KEY = 'tntask_access_token';
export const REFRESH_TOKEN_KEY = 'tntask_refresh_token';
export const USER_KEY = 'tntask_user';

export const authApi = {
  async register(data: RegisterRequest): Promise<AuthResponse> {
    const res = await apiClient.post<BaseResponse<AuthResponse>>('/auth/register', data);
    return res.data.data;
  },

  async login(data: LoginRequest): Promise<AuthResponse> {
    const res = await apiClient.post<BaseResponse<AuthResponse>>('/auth/login', data);
    return res.data.data;
  },

  async loginWithGoogle(idToken: string): Promise<AuthResponse> {
    const res = await apiClient.post<BaseResponse<AuthResponse>>('/auth/google', {
      idToken,
    });
    return res.data.data;
  },

  async refreshToken(refreshToken: string): Promise<AuthResponse> {
    const res = await apiClient.post<BaseResponse<AuthResponse>>('/auth/refresh', {
      refreshToken,
    });
    return res.data.data;
  },

  async getCurrentUser(): Promise<UserResponse> {
    const res = await apiClient.get<BaseResponse<UserResponse>>('/auth/me');
    return res.data.data;
  },

  saveAuthSession(auth: AuthResponse, rememberMe: boolean = true) {
    const storage = rememberMe ? localStorage : sessionStorage;
    storage.setItem(TOKEN_KEY, auth.accessToken);
    storage.setItem(REFRESH_TOKEN_KEY, auth.refreshToken);
    storage.setItem(USER_KEY, JSON.stringify(auth.user));

    const otherStorage = rememberMe ? sessionStorage : localStorage;
    otherStorage.removeItem(TOKEN_KEY);
    otherStorage.removeItem(REFRESH_TOKEN_KEY);
    otherStorage.removeItem(USER_KEY);
  },

  getStoredUser(): UserResponse | null {
    const userStr =
      localStorage.getItem(USER_KEY) || sessionStorage.getItem(USER_KEY);
    if (!userStr) return null;
    try {
      return JSON.parse(userStr) as UserResponse;
    } catch {
      return null;
    }
  },

  getAccessToken(): string | null {
    return (
      localStorage.getItem(TOKEN_KEY) || sessionStorage.getItem(TOKEN_KEY)
    );
  },

  clearAuthSession() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    sessionStorage.removeItem(TOKEN_KEY);
    sessionStorage.removeItem(REFRESH_TOKEN_KEY);
    sessionStorage.removeItem(USER_KEY);
  },

  isAuthenticated(): boolean {
    return !!(
      localStorage.getItem(TOKEN_KEY) || sessionStorage.getItem(TOKEN_KEY)
    );
  },
};
