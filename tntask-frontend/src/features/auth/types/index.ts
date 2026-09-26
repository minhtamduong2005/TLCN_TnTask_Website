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
