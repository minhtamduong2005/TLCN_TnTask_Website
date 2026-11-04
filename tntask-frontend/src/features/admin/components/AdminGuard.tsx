import React, { useState, useEffect } from 'react';
import { Navigate, Outlet, Link, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { authApi, USER_KEY, TOKEN_KEY } from '@/features/auth/api/authApi';
import { UserResponse } from '@/features/auth/types';

export const AdminGuard: React.FC = () => {
  const { t } = useTranslation('admin');
  const navigate = useNavigate();
  const [currentUser, setCurrentUser] = useState<UserResponse | null>(() => authApi.getStoredUser());
  const [isVerifying, setIsVerifying] = useState<boolean>(
    () => !currentUser || currentUser.systemRole !== 'SYSTEM_ADMIN'
  );

  useEffect(() => {
    if (authApi.isAuthenticated()) {
      authApi
        .getCurrentUser()
        .then((freshUser) => {
          setCurrentUser(freshUser);
          const storage = localStorage.getItem(TOKEN_KEY) ? localStorage : sessionStorage;
          storage.setItem(USER_KEY, JSON.stringify(freshUser));
        })
        .catch(() => {
          // Token không hợp lệ hoặc lỗi mạng
        })
        .finally(() => {
          setIsVerifying(false);
        });
    } else {
      setIsVerifying(false);
    }
  }, []);

  const handleLogout = () => {
    authApi.clearAuthSession();
    navigate('/login');
  };

  if (!authApi.isAuthenticated()) {
    return <Navigate to="/login" replace />;
  }

  if (isVerifying) {
    return (
      <div className="min-h-screen bg-surface flex flex-col items-center justify-center p-6 text-center">
        <span className="material-symbols-outlined animate-spin text-[36px] text-primary">progress_activity</span>
        <p className="mt-3 text-xs text-outline">Đang xác thực quyền Quản trị viên...</p>
      </div>
    );
  }

  if (!currentUser || currentUser.systemRole !== 'SYSTEM_ADMIN') {
    return (
      <div className="min-h-screen bg-surface flex flex-col items-center justify-center p-6 text-center animate-fade-in">
        <div className="w-16 h-16 rounded-2xl bg-rose-500/10 text-rose-600 flex items-center justify-center mb-4">
          <span className="material-symbols-outlined text-[36px]">gpp_bad</span>
        </div>
        <h1 className="text-2xl font-bold text-on-surface mb-2">
          {t('forbidden.title', '403 - Quyền truy cập bị từ chối')}
        </h1>
        <p className="text-sm text-outline max-w-md mb-4">
          {t(
            'forbidden.description',
            'Khu vực này được bảo vệ nghiêm ngặt và chỉ dành riêng cho Quản trị viên hệ thống (System Administrator). Tài khoản của bạn không đủ thẩm quyền để truy cập trang này.'
          )}
        </p>

        {currentUser && (
          <div className="mb-6 px-4 py-3 rounded-2xl bg-surface-card border border-crisp text-xs text-outline space-y-1.5 text-left inline-block max-w-sm w-full">
            <div className="flex items-center justify-between">
              <span>Tài khoản đang đăng nhập:</span>
              <strong className="text-on-surface font-semibold truncate max-w-[200px]">
                {currentUser.email}
              </strong>
            </div>
            <div className="flex items-center justify-between">
              <span>Vai trò hiện tại:</span>
              <span className="px-2 py-0.5 rounded-full font-mono text-[11px] bg-rose-500/10 text-rose-600 border border-rose-500/20 font-semibold">
                {currentUser.systemRole || 'USER'}
              </span>
            </div>
            <p className="text-[11px] text-outline/80 pt-1 border-t border-crisp">
              Vui lòng đăng xuất và đăng nhập bằng tài khoản Quản trị viên hệ thống (ví dụ: <strong className="text-on-surface">admin@tntask.dev</strong> / <strong className="text-on-surface">Password123!</strong>).
            </p>
          </div>
        )}

        <div className="flex flex-wrap items-center justify-center gap-3">
          <button
            type="button"
            onClick={handleLogout}
            className="inline-flex items-center gap-2 px-4 py-2.5 bg-rose-600 text-white text-xs font-semibold rounded-xl hover:bg-rose-700 transition-all shadow-xs"
          >
            <span className="material-symbols-outlined text-[16px]">logout</span>
            <span>Đăng xuất & Đăng nhập tài khoản Admin</span>
          </button>

          <Link
            to="/workspace"
            className="inline-flex items-center gap-2 px-4 py-2.5 bg-surface text-on-surface text-xs font-medium rounded-xl border border-crisp hover:bg-surface-hover transition-all"
          >
            <span className="material-symbols-outlined text-[16px]">arrow_back</span>
            <span>{t('forbidden.backHome', 'Quay lại Không gian làm việc')}</span>
          </Link>
        </div>
      </div>
    );
  }

  return <Outlet />;
};
