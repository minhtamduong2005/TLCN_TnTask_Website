import React, { useState } from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Header } from '@/shared/components/Header';
import { Footer } from '@/shared/components/Footer';
import { AutumnLeafLogo } from '@/shared/components/AutumnLeafLogo';
import { authApi } from '@/features/auth/api/authApi';
import { workspaceApi } from '@/features/workspace/api/workspaceApi';
import { WorkspaceDetail } from '@/features/workspace/types';
import { extractErrorText } from '@/shared/utils/uiMessage';

export const AcceptInvitationPage: React.FC = () => {
  const { token } = useParams<{ token: string }>();
  const navigate = useNavigate();
  const { t } = useTranslation();

  const [isLoading, setIsLoading] = useState(false);
  const [isAccepted, setIsAccepted] = useState(false);
  const [workspace, setWorkspace] = useState<WorkspaceDetail | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const isAuthenticated = authApi.isAuthenticated();

  const handleAccept = async () => {
    if (!token) return;
    setIsLoading(true);
    setErrorMessage(null);

    try {
      const res = await workspaceApi.acceptInvitation(token);
      setWorkspace(res);
      setIsAccepted(true);
      setTimeout(() => {
        navigate('/workspace');
      }, 1500);
    } catch (err) {
      setErrorMessage(
        extractErrorText(err) ?? 'Không thể chấp nhận lời mời. Lời mời có thể đã hết hạn hoặc không hợp lệ.'
      );
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex flex-col bg-surface font-sans text-on-surface">
      <Header />

      <main className="flex-1 flex items-center justify-center p-space-md">
        <div className="w-full max-w-md bg-surface-container-low rounded-xl border border-outline-variant/30 p-space-xl shadow-lg text-center">
          <div className="flex justify-center mb-space-md">
            <AutumnLeafLogo className="w-14 h-14" />
          </div>

          <h1 className="text-2xl font-bold text-on-surface mb-space-xs">
            {t('workspace:invitation.title', 'Lời mời tham gia Không gian làm việc')}
          </h1>
          <p className="text-sm text-on-surface-variant mb-space-lg">
            {t(
              'workspace:invitation.subtitle',
              'Bạn nhận được lời mời tham gia làm việc cùng nhóm trên TnTask.'
            )}
          </p>

          {!isAuthenticated ? (
            <div className="space-y-space-md">
              <div className="p-space-md bg-amber-500/10 border border-amber-500/20 rounded-lg text-amber-700 dark:text-amber-300 text-sm">
                {t(
                  'workspace:invitation.loginRequired',
                  'Vui lòng đăng nhập bằng tài khoản email được mời để tiếp tục.'
                )}
              </div>

              <div className="flex flex-col gap-space-sm pt-space-xs">
                <Link
                  to={`/login?redirect=${encodeURIComponent(window.location.pathname)}`}
                  className="w-full py-2.5 px-4 bg-primary text-on-primary font-medium rounded-lg hover:bg-primary/90 transition-colors shadow-sm"
                >
                  {t('auth:signIn.title', 'Đăng nhập')}
                </Link>
                <Link
                  to={`/register?redirect=${encodeURIComponent(window.location.pathname)}`}
                  className="w-full py-2.5 px-4 bg-surface-container-high text-on-surface font-medium rounded-lg hover:bg-surface-container-highest transition-colors"
                >
                  {t('auth:register.title', 'Tạo tài khoản mới')}
                </Link>
              </div>
            </div>
          ) : isAccepted && workspace ? (
            <div className="space-y-space-md">
              <div className="p-space-md bg-green-500/10 border border-green-500/20 rounded-lg text-green-700 dark:text-green-300 text-sm font-medium">
                🎉 Tham gia thành công <strong>{workspace.name}</strong>! Đang chuyển hướng đến Không gian làm việc...
              </div>
              <button
                onClick={() => navigate('/workspace')}
                className="w-full py-2.5 px-4 bg-primary text-on-primary font-medium rounded-lg hover:bg-primary/90 transition-colors shadow-sm"
              >
                Vào Không gian làm việc ngay
              </button>
            </div>
          ) : (
            <div className="space-y-space-md">
              {errorMessage && (
                <div className="p-space-md bg-error/10 border border-error/20 rounded-lg text-error text-sm text-left">
                  {errorMessage}
                </div>
              )}

              <p className="text-sm text-on-surface-variant">
                Bấm nút bên dưới để xác nhận tham gia với tư cách thành viên.
              </p>

              <button
                onClick={handleAccept}
                disabled={isLoading}
                className="w-full py-2.5 px-4 bg-primary text-on-primary font-medium rounded-lg hover:bg-primary/90 transition-colors shadow-sm disabled:opacity-50 flex items-center justify-center gap-2"
              >
                {isLoading && (
                  <span className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                )}
                <span>
                  {isLoading
                    ? t('workspace:invitationsBanner.accepting', 'Đang tham gia...')
                    : t('workspace:invitationsBanner.accept', 'Chấp nhận lời mời')}
                </span>
              </button>

              <button
                onClick={() => navigate('/workspace')}
                className="w-full py-2 px-4 text-sm text-on-surface-variant hover:text-on-surface transition-colors"
              >
                Quay về trang chính
              </button>
            </div>
          )}
        </div>
      </main>

      <Footer />
    </div>
  );
};
