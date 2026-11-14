import { apiClient } from '@/shared/lib/api-client';
import { wsManager } from '@/shared/lib/websocket-client';
import {
  AuthResponse,
  BaseResponse,
  ChangePasswordRequest,
  LoginRequest,
  RegisterRequest,
  ResetPasswordRequest,
  UpdateProfileRequest,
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

    if (typeof window !== 'undefined') {
      window.dispatchEvent(new Event('tntask_auth_changed'));
    }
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
    // Đóng phiên STOMP của người vừa đăng xuất: nếu không, người đăng nhập kế tiếp trong cùng SPA
    // dùng lại phiên (principal) cũ. subscribe() sau khi đăng nhập sẽ kết nối lại bằng token mới.
    wsManager.disconnect();
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    sessionStorage.removeItem(TOKEN_KEY);
    sessionStorage.removeItem(REFRESH_TOKEN_KEY);
    sessionStorage.removeItem(USER_KEY);

    if (typeof window !== 'undefined') {
      window.dispatchEvent(new Event('tntask_auth_changed'));
    }
  },

  isAuthenticated(): boolean {
    return !!(
      localStorage.getItem(TOKEN_KEY) || sessionStorage.getItem(TOKEN_KEY)
    );
  },

  /**
   * FR-AUTH-07: Cập nhật thông tin cá nhân (fullName, avatarUrl).
   * Email không thay đổi được qua endpoint này.
   */
  async updateProfile(data: UpdateProfileRequest): Promise<UserResponse> {
    const res = await apiClient.put<BaseResponse<UserResponse>>('/auth/me/profile', data);
    return res.data.data;
  },

  /**
   * FR-AUTH-08: Đổi mật khẩu với xác thực mật khẩu hiện tại.
   */
  async changePassword(data: ChangePasswordRequest): Promise<void> {
    await apiClient.put('/auth/me/password', data);
  },

  /**
   * FR-AUTH-07: Tải lên ảnh đại diện trực tiếp từ máy tính.
   */
  async uploadAvatar(file: File): Promise<UserResponse> {
    const formData = new FormData();
    formData.append('file', file);
    const res = await apiClient.post<BaseResponse<UserResponse>>('/auth/me/avatar', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
    return res.data.data;
  },

  /**
   * FR-AUTH-07: Xóa ảnh đại diện hiện tại.
   */
  async deleteAvatar(): Promise<UserResponse> {
    const res = await apiClient.delete<BaseResponse<UserResponse>>('/auth/me/avatar');
    return res.data.data;
  },

  /**
   * FR-AUTH-06: Gửi yêu cầu đặt lại mật khẩu qua email.
   */
  async forgotPassword(email: string): Promise<string> {
    const res = await apiClient.post<BaseResponse<void>>('/auth/forgot-password', { email });
    return res.data.message;
  },

  /**
   * FR-AUTH-06: Đặt lại mật khẩu mới với token từ email.
   */
  async resetPassword(data: ResetPasswordRequest): Promise<string> {
    const res = await apiClient.post<BaseResponse<void>>('/auth/reset-password', data);
    return res.data.message;
  },

  /**
   * Cập nhật thông tin người dùng đã lưu trong storage.
   * Cần gọi sau updateProfile/uploadAvatar để UI phản ánh ngay (SRS FR-AUTH-07).
   */
  updateStoredUser(updatedUser: UserResponse): void {
    const serialized = JSON.stringify(updatedUser);
    if (localStorage.getItem(USER_KEY)) {
      localStorage.setItem(USER_KEY, serialized);
    }
    if (sessionStorage.getItem(USER_KEY)) {
      sessionStorage.setItem(USER_KEY, serialized);
    }
  },
};
