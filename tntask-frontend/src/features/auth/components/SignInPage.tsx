import React, { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Header } from '@/shared/components/Header';
import { Footer } from '@/shared/components/Footer';

import { authApi } from '../api/authApi';

export const SignInPage: React.FC = () => {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(true);
  const [showPassword, setShowPassword] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // If already logged in, redirect to workspace
  useEffect(() => {
    if (authApi.isAuthenticated()) {
      navigate('/workspace', { replace: true });
    }
  }, [navigate]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsLoading(true);
    setErrorMessage(null);
    setSuccessMessage(null);

    try {
      const authData = await authApi.login({ email, password });
      authApi.saveAuthSession(authData, rememberMe);
      setSuccessMessage(`Đăng nhập thành công! Chào mừng ${authData.user.fullName}. Đang chuyển tiếp...`);
      setTimeout(() => {
        navigate('/workspace');
      }, 500);
    } catch (err: any) {
      setErrorMessage(err.message || 'Email hoặc mật khẩu không chính xác');
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="bg-surface font-sans text-on-surface min-h-screen flex flex-col justify-between selection:bg-secondary-container selection:text-on-secondary-fixed-variant">
      <Header />

      <main className="w-full flex-1 flex flex-col items-center justify-center py-space-xl px-gutter-sm lg:px-gutter-lg">
        <div className="flex flex-col w-full items-center justify-center">
          <div className="w-full max-w-[440px] mx-auto flex flex-col items-center">
            {/* Brand Emblem & Header */}
            <div className="flex flex-col items-center text-center mb-space-xl">
              <div className="w-12 h-12 rounded-full bg-surface-container flex items-center justify-center text-primary mb-space-md shadow-sm">
                <span className="material-symbols-outlined text-[24px]">filter_vintage</span>
              </div>
              <h1 className="text-headline-lg text-primary tracking-normal mb-space-xs font-normal leading-normal">
                Chào mừng trở lại
              </h1>
              <p className="text-body-md text-on-surface-variant max-w-[340px] leading-relaxed">
                Không gian làm việc tĩnh lặng cho kỹ sư phần mềm và người kiến tạo.
              </p>
            </div>

            {/* Minimalist Auth Card */}
            <div className="w-full bg-surface-container-lowest rounded-xl p-space-lg lg:p-space-xl shadow-sm border border-outline-variant/40">
              <form className="flex flex-col gap-space-lg" onSubmit={handleSubmit}>
                {/* Work Email Field */}
                <div className="flex flex-col gap-space-xs text-left">
                  <label
                    className="text-label-md text-on-surface tracking-wide"
                    htmlFor="work-email"
                  >
                    Email công việc
                  </label>
                  <div className="relative flex items-center">
                    <input
                      id="work-email"
                      type="email"
                      required
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      placeholder="ten@congty.com"
                      className="w-full h-11 px-space-md bg-surface text-on-surface text-body-md rounded transition-colors border border-outline-variant/60 placeholder:text-outline/60 focus:bg-surface-container-lowest focus:border-primary-container focus:outline-none"
                    />
                    <span className="material-symbols-outlined absolute right-space-md text-outline-variant text-[18px] pointer-events-none">
                      alternate_email
                    </span>
                  </div>
                </div>

                {/* Password Field */}
                <div className="flex flex-col gap-space-xs text-left">
                  <div className="flex items-center justify-between">
                    <label
                      className="text-label-md text-on-surface tracking-wide"
                      htmlFor="account-password"
                    >
                      Mật khẩu
                    </label>
                    <Link
                      to="/forgot-password"
                      className="text-label-sm text-secondary hover:text-primary transition-colors"
                    >
                      Quên mật khẩu?
                    </Link>
                  </div>
                  <div className="relative flex items-center">
                    <input
                      id="account-password"
                      type={showPassword ? 'text' : 'password'}
                      required
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      placeholder="••••••••"
                      className="w-full h-11 pl-space-md pr-12 bg-surface text-on-surface text-body-md rounded transition-colors border border-outline-variant/60 placeholder:text-outline/60 focus:bg-surface-container-lowest focus:border-primary-container focus:outline-none"
                    />
                    <button
                      type="button"
                      aria-label="Hiện hoặc ẩn mật khẩu"
                      onClick={() => setShowPassword(!showPassword)}
                      className="absolute right-0 top-0 h-11 w-11 flex items-center justify-center text-on-surface-variant hover:text-on-surface transition-colors"
                    >
                      <span className="material-symbols-outlined text-[18px]">
                        {showPassword ? 'visibility' : 'visibility_off'}
                      </span>
                    </button>
                  </div>
                </div>

                {/* Session Persistence */}
                <div className="flex items-center gap-space-sm pt-space-xs">
                  <input
                    id="remember-me"
                    type="checkbox"
                    checked={rememberMe}
                    onChange={(e) => setRememberMe(e.target.checked)}
                    className="w-4 h-4 rounded text-primary-container bg-surface focus:ring-0 cursor-pointer accent-primary-container"
                  />
                  <label
                    htmlFor="remember-me"
                    className="text-body-sm text-on-surface-variant cursor-pointer select-none"
                  >
                    Ghi nhớ phiên đăng nhập trên thiết bị này
                  </label>
                </div>

                {/* Primary Action */}
                <button
                  type="submit"
                  disabled={isLoading}
                  className={`w-full h-11 bg-primary text-on-primary text-label-md tracking-wide rounded hover:bg-primary-container transition-all motion-press shadow-2xs flex items-center justify-center gap-space-xs ${
                    isLoading ? 'opacity-75 cursor-not-allowed' : ''
                  }`}
                >
                  <span>{isLoading ? 'Đang xác thực...' : 'Đăng nhập'}</span>
                  <span className={`material-symbols-outlined text-[16px] ${isLoading ? 'animate-spin' : ''}`}>
                    {isLoading ? 'progress_activity' : 'arrow_forward'}
                  </span>
                </button>
              </form>

              {/* Soft Divider */}
              <div className="relative flex items-center justify-center my-space-lg">
                <div className="absolute inset-0 flex items-center">
                  <div className="w-full h-[1px] bg-surface-container-highest"></div>
                </div>
                <span className="relative px-space-md bg-surface-container-lowest text-label-sm text-on-surface-variant uppercase tracking-widest">
                  hoặc
                </span>
              </div>

              {/* Social / Federated Auth */}
              <button
                type="button"
                className="w-full h-11 bg-surface hover:bg-surface-container text-on-surface text-label-md rounded border border-outline-variant/50 transition-all motion-press shadow-2xs flex items-center justify-center gap-space-md"
              >
                <svg className="w-4 h-4" viewBox="0 0 24 24">
                  <path
                    d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.8-2.4 3.65v3.05h3.88c2.27-2.09 3.66-5.17 3.66-9.14z"
                    fill="#4285F4"
                  />
                  <path
                    d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.1-6.72-4.93H1.25v3.15C3.26 21.36 7.33 24 12 24z"
                    fill="#34A853"
                  />
                  <path
                    d="M5.28 14.27c-.25-.72-.38-1.49-.38-2.27s.13-1.55.38-2.27V6.58H1.25C.45 8.16 0 9.98 0 12c0 2.02.45 3.84 1.25 5.42l4.03-3.15z"
                    fill="#FBBC05"
                  />
                  <path
                    d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.33 0 3.26 2.64 1.25 6.58l4.03 3.15c.95-2.83 3.6-4.98 6.72-4.98z"
                    fill="#EA4335"
                  />
                </svg>
                <span>Tiếp tục với Google</span>
              </button>

              {/* Feedback Banners */}
              {errorMessage && (
                <div className="mt-space-md p-space-sm bg-error-container text-on-error-container rounded text-center text-body-sm flex items-center justify-center gap-1.5 border border-error/20 animate-shake">
                  <span className="material-symbols-outlined text-[16px]">error</span>
                  <span>{errorMessage}</span>
                </div>
              )}
              {successMessage && (
                <div className="mt-space-md p-space-sm bg-surface-container text-primary rounded text-center text-body-sm font-medium flex items-center justify-center gap-1.5 border border-outline-variant/40 animate-scale-in">
                  <span className="material-symbols-outlined text-[16px]">check_circle</span>
                  <span>{successMessage}</span>
                </div>
              )}
            </div>

            {/* Registration Link & Footnote */}
            <div className="mt-space-lg text-center flex flex-col items-center gap-space-xs">
              <p className="text-body-md text-on-surface-variant">
                Chưa có tài khoản?{' '}
                <Link
                  to="/register"
                  className="text-label-md text-primary font-medium hover:text-primary-container ml-1 transition-colors"
                >
                  Đăng ký ngay
                </Link>
              </p>
              <span className="text-label-sm text-outline-variant flex items-center gap-1 mt-space-xs">
                <span className="material-symbols-outlined text-[13px]">lock</span>
                Bảo mật 256-bit theo chuẩn kỹ thuật số
              </span>
            </div>
          </div>
        </div>
      </main>

      <Footer />
    </div>
  );
};
