import React from 'react';
import { Navigate, Outlet, Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { authApi } from '@/features/auth/api/authApi';

export const AdminGuard: React.FC = () => {
  const { t } = useTranslation('admin');
  const currentUser = authApi.getStoredUser();

  if (!currentUser) {
    return <Navigate to="/login" replace />;
  }

  if (currentUser.systemRole !== 'SYSTEM_ADMIN') {
    return (
      <div className="min-h-screen bg-surface flex flex-col items-center justify-center p-6 text-center">
        <div className="w-16 h-16 rounded-2xl bg-rose-500/10 text-rose-600 flex items-center justify-center mb-4">
          <span className="material-symbols-outlined text-[36px]">gpp_bad</span>
        </div>
        <h1 className="text-2xl font-bold text-on-surface mb-2">
          {t('forbidden.title', '403 - Quyền truy cập bị từ chối')}
        </h1>
        <p className="text-sm text-outline max-w-md mb-6">
          {t(
            'forbidden.description',
            'Khu vực này được bảo vệ nghiêm ngặt và chỉ dành riêng cho Quản trị viên hệ thống (System Administrator). Tài khoản của bạn không đủ thẩm quyền để truy cập trang này.'
          )}
        </p>
        <Link
          to="/workspace"
          className="inline-flex items-center gap-2 px-4 py-2 bg-primary text-on-primary text-sm font-medium rounded-xl hover:bg-primary/90 transition-all shadow-sm"
        >
          <span className="material-symbols-outlined text-[18px]">arrow_back</span>
          <span>{t('forbidden.backHome', 'Quay lại Không gian làm việc')}</span>
        </Link>
      </div>
    );
  }

  return <Outlet />;
};
