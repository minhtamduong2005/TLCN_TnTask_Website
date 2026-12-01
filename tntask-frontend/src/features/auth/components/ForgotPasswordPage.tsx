import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Header } from '@/shared/components/Header';
import { Footer } from '@/shared/components/Footer';
import { authApi } from '../api/authApi';
import { extractErrorText } from '@/shared/utils/uiMessage';

export const ForgotPasswordPage: React.FC = () => {
  const { t } = useTranslation(['auth', 'common']);
  const [email, setEmail] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [feedbackSent, setFeedbackSent] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = email.trim();
    if (!trimmed) return;

    setIsLoading(true);
    setErrorMessage(null);
    setFeedbackSent(false);

    try {
      await authApi.forgotPassword(trimmed);
      setFeedbackSent(true);
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Không thể gửi yêu cầu đặt lại mật khẩu, vui lòng thử lại sau.');
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="bg-surface font-sans text-on-surface min-h-screen flex flex-col justify-between selection:bg-secondary-container selection:text-on-secondary-fixed-variant">
      <Header />

      <main className="w-full flex-1 flex flex-col items-center justify-center py-space-xl px-gutter-sm lg:px-gutter-lg">
        <div className="flex flex-col w-full items-center justify-center">
          <div className="w-full max-w-[440px] flex flex-col items-center">
            {/* Subtle Zen Botanical Accent */}
            <div className="mb-space-lg flex items-center justify-center w-12 h-12 rounded-full bg-surface-container text-primary shadow-sm">
              <span className="material-symbols-outlined text-[24px]">key_vertical</span>
            </div>

            {/* Main Auth Card */}
            <div className="w-full bg-surface-container-lowest rounded-xl shadow-sm p-gutter sm:p-space-lg flex flex-col relative overflow-hidden border border-outline-variant/40">
              {/* Top Subtle Warm Gradient Band */}
              <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-secondary-container via-primary-container to-secondary-container opacity-40"></div>

              {/* Header Typography */}
              <div className="flex flex-col items-center text-center mb-space-lg">
                <span className="text-label-sm text-secondary uppercase tracking-widest mb-space-xs font-medium">
                  {t('auth:forgotPassword.title', 'Khôi phục mật khẩu')}
                </span>
                <h1 className="text-headline-md text-on-surface font-normal">
                  {t('auth:forgotPassword.title', 'Đặt lại mật khẩu')}
                </h1>
                <p className="text-body-sm text-on-surface-variant mt-space-xs leading-relaxed max-w-[340px]">
                  {t('auth:forgotPassword.subtitle', 'Nhập email của bạn để nhận liên kết đặt lại mật khẩu')}
                </p>
              </div>

              {/* Reset Form */}
              <form className="flex flex-col gap-space-md" onSubmit={handleSubmit}>
                <div className="flex flex-col gap-space-xs text-left">
                  <label
                    className="text-label-md text-on-surface-variant flex items-center justify-between"
                    htmlFor="recovery-email"
                  >
                    <span>{t('auth:forgotPassword.emailLabel', 'Địa chỉ Email')}</span>
                  </label>
                  <div className="relative flex items-center">
                    <span className="material-symbols-outlined absolute left-space-md text-outline text-[18px] pointer-events-none">
                      mail
                    </span>
                    <input
                      id="recovery-email"
                      type="email"
                      required
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder={t('auth:forgotPassword.emailPlaceholder', 'name@company.com')}
                      className="w-full h-11 pl-11 pr-space-md bg-surface rounded text-on-surface text-body-md border border-outline-variant/60 placeholder:text-outline/70 focus:outline-none focus:bg-surface-container-low focus:border-primary-container transition-colors"
                    />
                  </div>
                </div>

                {/* Feedback Banner */}
                {feedbackSent && (
                  <div className="p-space-md bg-surface-container rounded flex items-start gap-space-sm text-on-surface-variant animate-scale-in">
                    <span className="material-symbols-outlined text-primary text-[20px] flex-shrink-0 mt-0.5">
                      check_circle
                    </span>
                    <div className="flex flex-col text-left">
                      <p className="text-body-sm text-on-surface-variant mt-0.5">
                        {t('auth:forgotPassword.success', 'Liên kết đặt lại mật khẩu đã được gửi đến email của bạn nếu tài khoản tồn tại.')}
                      </p>
                    </div>
                  </div>
                )}

                {errorMessage && (
                  <div className="p-space-md bg-error-container text-on-error-container rounded flex items-start gap-space-sm border border-error/20 animate-shake">
                    <span className="material-symbols-outlined text-error text-[20px] flex-shrink-0 mt-0.5">
                      error
                    </span>
                    <div className="flex flex-col text-left">
                      <p className="text-body-sm mt-0.5">
                        {errorMessage}
                      </p>
                    </div>
                  </div>
                )}

                {/* Primary Action Button */}
                <button
                  type="submit"
                  disabled={isLoading}
                  className={`w-full h-11 mt-space-xs bg-primary-container hover:bg-primary text-surface text-label-md tracking-wider uppercase rounded transition-all duration-200 flex items-center justify-center gap-space-xs shadow-sm hover:shadow active:scale-[0.99] ${
                    isLoading ? 'opacity-75 cursor-not-allowed' : ''
                  }`}
                >
                  {isLoading ? (
                    <>
                      <span className="material-symbols-outlined text-[16px] animate-spin">
                        progress_activity
                      </span>
                      <span>{t('auth:forgotPassword.submitting', 'Đang gửi yêu cầu...')}</span>
                    </>
                  ) : (
                    <>
                      <span>{t('auth:forgotPassword.submitButton', 'Gửi liên kết khôi phục')}</span>
                      <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
                    </>
                  )}
                </button>
              </form>

              {/* Return Navigation */}
              <div className="mt-space-lg pt-space-md flex flex-col items-center gap-space-xs">
                <Link
                  to="/login"
                  className="text-label-md text-primary hover:text-on-primary-fixed-variant transition-colors inline-flex items-center gap-1.5 py-1 px-2 rounded hover:bg-surface-container"
                >
                  <span className="material-symbols-outlined text-[16px]">west</span>
                  <span>{t('auth:forgotPassword.backToSignIn', 'Quay lại đăng nhập')}</span>
                </Link>
              </div>
            </div>

            {/* Editorial Mindful Assistance Note */}
            <div className="mt-space-lg flex flex-col items-center text-center gap-space-xs">
              <div className="flex items-center gap-space-xs text-on-surface-variant text-label-sm">
                <span className="material-symbols-outlined text-[14px] text-outline">
                  support_agent
                </span>
                <span>{t('auth:forgotPassword.support', 'Hỗ trợ kỹ thuật:')}</span>
                <a
                  className="text-primary hover:underline underline-offset-4"
                  href="mailto:support@tntask.dev"
                >
                  support@tntask.dev
                </a>
              </div>
              <p className="text-body-sm text-outline/80 max-w-[280px]">
                {t(
                  'auth:forgotPassword.supportNote',
                  'Nếu bạn không còn quyền truy cập email, hãy liên hệ bảo mật nội bộ để xác minh danh tính.'
                )}
              </p>
            </div>
          </div>
        </div>
      </main>

      <Footer />
    </div>
  );
};
