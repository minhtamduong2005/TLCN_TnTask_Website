import React, { useState, useMemo, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Header } from '@/shared/components/Header';
import { Footer } from '@/shared/components/Footer';

import { authApi } from '../api/authApi';
import { extractErrorText } from '@/shared/utils/uiMessage';

export const RegisterPage: React.FC = () => {
  const { t } = useTranslation(['auth', 'common']);
  const navigate = useNavigate();
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [termsAccepted, setTermsAccepted] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // If already logged in, redirect to workspace
  useEffect(() => {
    if (authApi.isAuthenticated()) {
      navigate('/workspace', { replace: true });
    }
  }, [navigate]);

  // Password strength calculation
  const strength = useMemo(() => {
    if (!password) {
      return { score: 0, label: t('auth:register.strength.empty', 'Chưa nhập'), color: 'bg-surface-variant' };
    }
    let score = 0;
    if (password.length >= 8) score++;
    if (/[A-Z]/.test(password)) score++;
    if (/[0-9]/.test(password)) score++;
    if (/[^A-Za-z0-9]/.test(password)) score++;

    const levels = [
      { score: 0, label: t('auth:register.strength.empty', 'Chưa nhập'), color: 'bg-surface-variant' },
      { score: 1, label: t('auth:register.strength.weak', 'Cơ bản'), color: 'bg-outline' },
      { score: 2, label: t('auth:register.strength.fair', 'Tương đối'), color: 'bg-secondary' },
      { score: 3, label: t('auth:register.strength.good', 'Tốt'), color: 'bg-primary-container' },
      { score: 4, label: t('auth:register.strength.strong', 'Rất an toàn'), color: 'bg-primary' },
    ];
    return levels[score] || levels[0];
  }, [password, t]);

  // Match check
  const passwordsMatch = useMemo(() => {
    if (!confirmPassword) return null;
    return password === confirmPassword;
  }, [password, confirmPassword]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setSuccessMessage(null);

    if (!termsAccepted) {
      setErrorMessage(
        t('auth:register.errors.termsRequired', 'Vui lòng đồng ý với Điều khoản dịch vụ và Chính sách quyền riêng tư')
      );
      return;
    }
    if (password !== confirmPassword) {
      setErrorMessage(
        t('auth:register.errors.passwordMismatch', 'Mật khẩu xác nhận chưa khớp với mật khẩu đã nhập')
      );
      return;
    }
    if (password.length < 8) {
      setErrorMessage(
        t('auth:register.errors.passwordLength', 'Mật khẩu phải có độ dài tối thiểu 8 ký tự')
      );
      return;
    }

    setIsLoading(true);
    try {
      const authData = await authApi.register({
        email,
        password,
        fullName,
      });
      authApi.saveAuthSession(authData, true);
      setSuccessMessage(
        t('auth:register.success', 'Đăng ký tài khoản thành công! Đang chuyển tiếp vào không gian làm việc...')
      );
      setTimeout(() => {
        navigate('/workspace');
      }, 700);
    } catch (err) {
      setErrorMessage(
        extractErrorText(err) ?? t('auth:register.errors.generic', 'Đăng ký tài khoản không thành công. Vui lòng thử lại')
      );
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="bg-surface font-sans text-on-surface min-h-screen flex flex-col justify-between selection:bg-secondary-container selection:text-on-secondary-fixed-variant">
      <Header />

      <main className="w-full flex-1 flex flex-col items-center justify-center py-space-xl px-gutter-sm lg:px-gutter-lg">
        <div className="flex flex-col w-full">
          <div className="w-full max-w-[560px] mx-auto py-space-md sm:py-space-xl px-gutter-sm sm:px-0">
            {/* Header Context & Narrative */}
            <div className="text-center mb-space-xl">
              <div className="inline-flex items-center gap-space-xs px-space-md py-space-xs rounded-full bg-surface-container mb-space-md">
                <span className="w-1.5 h-1.5 rounded-full bg-primary"></span>
                <span className="text-label-sm uppercase tracking-widest text-on-surface-variant">
                  Không gian làm việc tĩnh tại
                </span>
              </div>
              <h1 className="text-headline-lg text-on-surface tracking-normal mb-space-sm font-normal leading-normal">
                Bắt đầu với TnTask
              </h1>
              <p className="text-body-md text-on-surface-variant max-w-sm mx-auto leading-relaxed">
                Kiến tạo quy trình phát triển tinh gọn và tĩnh lặng.
              </p>
            </div>

            {/* Registration Panel Surface */}
            <div className="bg-surface-container-low rounded-xl p-space-lg sm:p-space-xl shadow-sm relative overflow-hidden border border-outline-variant/40">
              {/* Subtle organic ambient radial gradient inside container */}
              <div className="absolute -top-24 -right-24 w-60 h-60 rounded-full bg-primary-fixed/30 blur-3xl pointer-events-none"></div>
              <div className="absolute -bottom-24 -left-24 w-60 h-60 rounded-full bg-secondary-container/20 blur-3xl pointer-events-none"></div>

              {/* Main Form */}
              <form className="space-y-space-md" onSubmit={handleSubmit}>
                {/* Full Name */}
                <div className="space-y-space-xs text-left">
                  <label className="block text-label-md text-on-surface" htmlFor="fullname">
                    {t('auth:register.fullNameLabel', 'Họ và tên')}
                  </label>
                  <div className="relative">
                    <input
                      id="fullname"
                      type="text"
                      required
                      value={fullName}
                      onChange={(e) => setFullName(e.target.value)}
                      placeholder={t('auth:register.fullNamePlaceholder', 'Nguyễn Minh Triết')}
                      className="w-full bg-surface-container-lowest text-on-surface placeholder:text-outline/70 px-space-md py-3 rounded-lg text-body-md border border-outline-variant/60 focus:bg-surface focus:border-primary-container focus:outline-none transition-colors"
                    />
                  </div>
                </div>

                {/* Work Email */}
                <div className="space-y-space-xs text-left">
                  <label className="block text-label-md text-on-surface" htmlFor="email">
                    {t('auth:register.emailLabel', 'Email công việc')}
                  </label>
                  <div className="relative">
                    <input
                      id="email"
                      type="email"
                      required
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder={t('auth:register.emailPlaceholder', 'triet.nguyen@congty.vn')}
                      className="w-full bg-surface-container-lowest text-on-surface placeholder:text-outline/70 px-space-md py-3 rounded-lg text-body-md border border-outline-variant/60 focus:bg-surface focus:border-primary-container focus:outline-none transition-colors"
                    />
                  </div>
                </div>

                {/* Password */}
                <div className="space-y-space-xs text-left">
                  <label className="block text-label-md text-on-surface" htmlFor="password">
                    {t('auth:register.passwordLabel', 'Mật khẩu')}
                  </label>
                  <div className="relative">
                    <input
                      id="password"
                      type={showPassword ? 'text' : 'password'}
                      required
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      placeholder={t('auth:register.passwordPlaceholder', 'Tối thiểu 8 ký tự')}
                      className="w-full bg-surface-container-lowest text-on-surface placeholder:text-outline/70 pl-space-md pr-10 py-3 rounded-lg text-body-md border border-outline-variant/60 focus:bg-surface focus:border-primary-container focus:outline-none transition-colors"
                    />
                    <button
                      type="button"
                      aria-label="Hiện mật khẩu"
                      onClick={() => setShowPassword(!showPassword)}
                      className="absolute right-3 top-1/2 -translate-y-1/2 text-outline hover:text-on-surface transition-colors"
                    >
                      <span className="material-symbols-outlined text-[18px]">
                        {showPassword ? 'visibility' : 'visibility_off'}
                      </span>
                    </button>
                  </div>

                  {/* Organic Password Strength Meter */}
                  <div className="pt-1.5 space-y-1">
                    <div className="flex items-center gap-1.5 h-1">
                      {[1, 2, 3, 4].map((barNum) => (
                        <div
                          key={barNum}
                          className={`h-full flex-1 rounded-full transition-all duration-350 ease-signature ${
                            barNum <= strength.score && password.length > 0
                              ? strength.color
                              : 'bg-surface-variant'
                          }`}
                        />
                      ))}
                    </div>
                    <div className="flex justify-between items-center text-label-sm text-outline pt-0.5">
                      <span>{t('auth:register.strengthLabel', 'Độ bảo mật')}</span>
                      <span>{strength.label}</span>
                    </div>
                  </div>
                </div>

                {/* Confirm Password */}
                <div className="space-y-space-xs text-left">
                  <label className="block text-label-md text-on-surface" htmlFor="confirm-password">
                    {t('auth:register.confirmPasswordLabel', 'Xác nhận mật khẩu')}
                  </label>
                  <div className="relative">
                    <input
                      id="confirm-password"
                      type={showConfirmPassword ? 'text' : 'password'}
                      required
                      value={confirmPassword}
                      onChange={(e) => setConfirmPassword(e.target.value)}
                      placeholder={t('auth:register.confirmPasswordPlaceholder', 'Nhập lại mật khẩu')}
                      className="w-full bg-surface-container-lowest text-on-surface placeholder:text-outline/70 pl-space-md pr-10 py-3 rounded-lg text-body-md border border-outline-variant/60 focus:bg-surface focus:border-primary-container focus:outline-none transition-colors"
                    />
                    <button
                      type="button"
                      aria-label="Hiện mật khẩu xác nhận"
                      onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                      className="absolute right-3 top-1/2 -translate-y-1/2 text-outline hover:text-on-surface transition-colors"
                    >
                      <span className="material-symbols-outlined text-[18px]">
                        {showConfirmPassword ? 'visibility' : 'visibility_off'}
                      </span>
                    </button>
                  </div>

                  {passwordsMatch !== null && (
                    <p
                      className={`text-label-sm ${
                        passwordsMatch ? 'text-primary' : 'text-error'
                      }`}
                    >
                      {passwordsMatch
                        ? t('auth:register.passwordMatch', 'Mật khẩu trùng khớp')
                        : t('auth:register.passwordMismatch', 'Mật khẩu chưa khớp')}
                    </p>
                  )}
                </div>

                {/* Mindful Terms Checkbox */}
                <div className="pt-space-xs text-left">
                  <label className="flex items-start gap-space-sm cursor-pointer select-none group">
                    <div className="relative flex items-center pt-0.5">
                      <input
                        id="terms"
                        type="checkbox"
                        checked={termsAccepted}
                        onChange={(e) => setTermsAccepted(e.target.checked)}
                        className="peer sr-only"
                        required
                      />
                      <div
                        className={`w-4 h-4 rounded border transition-all flex items-center justify-center ${
                          termsAccepted
                            ? 'bg-primary border-primary'
                            : 'bg-surface-container-lowest border-outline-variant'
                        }`}
                      >
                        {termsAccepted && (
                          <span className="material-symbols-outlined text-surface text-[14px]">
                            check
                          </span>
                        )}
                      </div>
                    </div>
                    <span className="text-body-sm text-on-surface-variant leading-snug">
                      {t('auth:register.terms', 'Tôi đồng ý với')}{' '}
                      <Link
                        to="/terms"
                        className="text-primary underline underline-offset-2 hover:opacity-80"
                      >
                        {t('auth:register.termsOfService', 'Điều khoản dịch vụ')}
                      </Link>{' '}
                      {t('auth:register.and', 'và')}{' '}
                      <Link
                        to="/privacy"
                        className="text-primary underline underline-offset-2 hover:opacity-80"
                      >
                        {t('auth:register.privacyPolicy', 'Chính sách quyền riêng tư')}
                      </Link>
                    </span>
                  </label>
                </div>

                {/* Feedback Banners */}
                {errorMessage && (
                  <div className="p-space-sm bg-error-container text-on-error-container rounded-lg text-center text-body-sm flex items-center justify-center gap-1.5 border border-error/20 animate-shake">
                    <span className="material-symbols-outlined text-[16px]">error</span>
                    <span>{errorMessage}</span>
                  </div>
                )}
                {successMessage && (
                  <div className="p-space-sm bg-surface text-primary rounded-lg text-center text-body-sm font-medium flex items-center justify-center gap-1.5 border border-outline-variant/40 animate-scale-in">
                    <span className="material-symbols-outlined text-[16px]">check_circle</span>
                    <span>{successMessage}</span>
                  </div>
                )}

                {/* Submit Button */}
                <div className="pt-space-sm">
                  <button
                    type="submit"
                    disabled={isLoading}
                    className={`w-full py-3.5 px-space-lg bg-primary hover:bg-primary-container text-on-primary text-label-md rounded-lg shadow-2xs transition-all motion-press flex items-center justify-center gap-space-xs ${
                      isLoading ? 'opacity-75 cursor-not-allowed' : ''
                    }`}
                  >
                    <span>
                      {isLoading
                        ? t('auth:register.submitting', 'Đang tạo tài khoản...')
                        : t('auth:register.submitButton', 'Tạo tài khoản')}
                    </span>
                    <span className={`material-symbols-outlined text-[18px] ${isLoading ? 'animate-spin' : ''}`}>
                      {isLoading ? 'progress_activity' : 'arrow_forward'}
                    </span>
                  </button>
                </div>
              </form>
            </div>

            {/* Footnote & Switching Flow */}
            <div className="mt-space-lg text-center">
              <p className="text-body-md text-on-surface-variant">
                {t('auth:register.hasAccount', 'Đã có tài khoản?')}{' '}
                <Link
                  to="/login"
                  className="text-label-md text-primary hover:underline underline-offset-4 ml-1"
                >
                  {t('auth:register.signInNow', 'Đăng nhập ngay')}
                </Link>
              </p>
            </div>

            {/* Serene Micro-Feature Indicators */}
            <div className="mt-space-xl grid grid-cols-1 sm:grid-cols-3 gap-space-md text-center">
              <div className="p-space-md rounded-lg bg-surface-container/50 border border-outline-variant/30">
                <span className="material-symbols-outlined text-primary text-[20px] mb-1">
                  spa
                </span>
                <h2 className="text-label-md text-on-surface font-medium">
                  {t('auth:register.features.distractionFree', 'Không sao nhãng')}
                </h2>
                <p className="text-label-sm text-outline mt-0.5">
                  {t('auth:register.features.distractionFreeDesc', 'Không gian tối giản cho sự tập trung thuần khiết')}
                </p>
              </div>
              <div className="p-space-md rounded-lg bg-surface-container/50 border border-outline-variant/30">
                <span className="material-symbols-outlined text-primary text-[20px] mb-1">
                  lock
                </span>
                <h2 className="text-label-md text-on-surface font-medium">
                  {t('auth:register.features.highSecurity', 'Bảo mật cao cấp')}
                </h2>
                <p className="text-label-sm text-outline mt-0.5">
                  {t('auth:register.features.highSecurityDesc', 'Mã hoá đầu cuối cho tài liệu công việc')}
                </p>
              </div>
              <div className="p-space-md rounded-lg bg-surface-container/50 border border-outline-variant/30">
                <span className="material-symbols-outlined text-primary text-[20px] mb-1">
                  all_inclusive
                </span>
                <h2 className="text-label-md text-on-surface font-medium">
                  {t('auth:register.features.trial', '14 ngày trải nghiệm')}
                </h2>
                <p className="text-label-sm text-outline mt-0.5">
                  {t('auth:register.features.trialDesc', 'Không yêu cầu thẻ thanh toán quốc tế')}
                </p>
              </div>
            </div>
          </div>
        </div>
      </main>

      <Footer />
    </div>
  );
};
