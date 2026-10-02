export type UserStatus = 'ACTIVE' | 'LOCKED';
export type SystemRole = 'SYSTEM_ADMIN' | 'USER';

export interface UserResponse {
  id: string;
  email: string;
  fullName: string;
  avatarUrl: string | null;
  status: UserStatus;
  systemRole: SystemRole;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserResponse;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  fullName: string;
}

export interface RefreshTokenRequest {
  refreshToken: string;
}

export interface BaseResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

/** FR-AUTH-07: Cập nhật thông tin cá nhân — không bao gồm email */
export interface UpdateProfileRequest {
  fullName: string;
  avatarUrl?: string | null;
}

/** FR-AUTH-08: Đổi mật khẩu với xác thực mật khẩu hiện tại */
export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

/** FR-AUTH-06: Yêu cầu quên mật khẩu qua email */
export interface ForgotPasswordRequest {
  email: string;
}

/** FR-AUTH-06: Đặt lại mật khẩu với token từ email */
export interface ResetPasswordRequest {
  token: string;
  newPassword: string;
  confirmPassword: string;
}

