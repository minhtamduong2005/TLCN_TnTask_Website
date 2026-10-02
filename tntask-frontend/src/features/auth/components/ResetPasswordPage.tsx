import React, { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Header } from '@/shared/components/Header';
import { Footer } from '@/shared/components/Footer';
import { AutumnLeafLogo } from '@/shared/components/AutumnLeafLogo';
import { authApi } from '../api/authApi';

// ─── Helpers ────────────────────────────────────────────────────────────────

function getPasswordStrength(password: string): number {
  if (!password) return 0;
  let score = 0;
  if (password.length >= 8) score++;
  if (/[A-Z]/.test(password)) score++;
  if (/[a-z]/.test(password)) score++;
  if (/[0-9]/.test(password)) score++;
  return score;
}

const STRENGTH_COLORS = ['', 'bg-error', 'bg-amber-400', 'bg-yellow-500', 'bg-green-500'];
const STRENGTH_LABELS = ['Chưa nhập', 'Yếu', 'Trung bình', 'Tốt', 'Rất mạnh'];

// ─── Standalone Input Component (tránh re-mount làm mất focus) ───────────────

interface StandalonePasswordInputProps {
  id: string;
  label: string;
  value: string;
  onChange: (val: string) => void;
  show: boolean;
  onToggle: () => void;
  placeholder?: string;
}

const StandalonePasswordInput: React.FC<StandalonePasswordInputProps> = ({
  id,
  label,
  value,
  onChange,
  show,
  onToggle,
  placeholder = '••••••••',
}) => (
  <div className="flex flex-col gap-space-xs text-left">
    <label className="text-label-md text-on-surface tracking-wide" htmlFor={id}>
      {label}
    </label>
    <div className="relative flex items-center">
      <input
        id={id}
        type={show ? 'text' : 'password'}
        required
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        className="w-full h-11 pl-space-md pr-12 bg-surface text-on-surface text-body-md rounded transition-colors border border-outline-variant/60 placeholder:text-outline/60 focus:bg-surface-container-lowest focus:border-primary-container focus:outline-none"
      />
      <button
        type="button"
        onClick={onToggle}
        aria-label="Hiện hoặc ẩn mật khẩu"
        className="absolute right-0 top-0 h-11 w-11 flex items-center justify-center text-on-surface-variant hover:text-on-surface transition-colors"
      >
        <span className="material-symbols-outlined text-[18px]">
          {show ? 'visibility' : 'visibility_off'}
        </span>
      </button>
    </div>
  </div>
);

// ─── Reset Password Page ─────────────────────────────────────────────────────

export const ResetPasswordPage: React.FC = () => {
  const { t } = useTranslation(['auth', 'common']);
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showNew, setShowNew] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);

  const [isLoading, setIsLoading] = useState(false);
  const [isSuccess, setIsSuccess] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const strength = getPasswordStrength(newPassword);
  const passwordsMatch = confirmPassword.length > 0 && newPassword === confirmPassword;
  const passwordsMismatch = confirmPassword.length > 0 && newPassword !== confirmPassword;

  const rules = [
    { label: 'Ít nhất 8 ký tự', met: newPassword.length >= 8 },
    { label: 'Có ít nhất 1 chữ hoa (A-Z)', met: /[A-Z]/.test(newPassword) },
    { label: 'Có ít nhất 1 chữ thường (a-z)', met: /[a-z]/.test(newPassword) },
    { label: 'Có ít nhất 1 chữ số (0-9)', met: /[0-9]/.test(newPassword) },
  ];

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!token) {
      setErrorMessage('Không tìm thấy mã xác thực. Vui lòng kiểm tra lại liên kết trong email.');
      return;
    }

    if (newPassword.length < 8) {
      setErrorMessage('Mật khẩu mới phải có ít nhất 8 ký tự');
      return;
    }
    if (!/[A-Z]/.test(newPassword)) {
      setErrorMessage('Mật khẩu mới phải chứa ít nhất 1 chữ hoa (A-Z)');
      return;
    }
    if (!/[a-z]/.test(newPassword)) {
      setErrorMessage('Mật khẩu mới phải chứa ít nhất 1 chữ thường (a-z)');
      return;
    }
    if (!/[0-9]/.test(newPassword)) {
      setErrorMessage('Mật khẩu mới phải chứa ít nhất 1 chữ số (0-9)');
      return;
    }
    if (newPassword !== confirmPassword) {
      setErrorMessage('Xác nhận mật khẩu không khớp với mật khẩu mới');
      return;
    }

    setIsLoading(true);
    setErrorMessage(null);

    try {
      await authApi.resetPassword({
        token,
        newPassword,
        confirmPassword,
      });
      setIsSuccess(true);
    } catch (err: any) {
      setErrorMessage(err.message || 'Không thể đặt lại mật khẩu. Liên kết có thể đã hết hạn hoặc đã qua sử dụng.');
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
            {/* Logo Emblem */}
            <div className="mb-space-lg flex items-center justify-center w-12 h-12 rounded-full bg-surface-container text-primary shadow-sm">
              <span className="material-symbols-outlined text-[24px]">lock_reset</span>
            </div>

            {/* Main Auth Card */}
            <div className="w-full bg-surface-container-lowest rounded-xl shadow-sm p-gutter sm:p-space-lg flex flex-col relative overflow-hidden border border-outline-variant/40">
              <div className="absolute top-0 left-0 right-0 h-1 bg-gradient-to-r from-secondary-container via-primary-container to-secondary-container opacity-40"></div>

              {/* Header Title */}
              <div className="flex flex-col items-center text-center mb-space-lg">
                <span className="text-label-sm text-secondary uppercase tracking-widest mb-space-xs font-medium">
                  Bảo mật tài khoản
                </span>
                <h1 className="text-headline-md text-on-surface font-normal">
                  Đặt lại mật khẩu
                </h1>
                <p className="text-body-sm text-on-surface-variant mt-space-xs leading-relaxed max-w-[340px]">
                  Tạo mật khẩu mới an toàn cho tài khoản TnTask của bạn
                </p>
              </div>

              {/* Nếu không có token trên URL */}
              {!token ? (
                <div className="flex flex-col gap-space-md text-center py-space-md">
                  <div className="p-space-md bg-error-container text-on-error-container rounded flex items-center gap-space-sm border border-error/20">
                    <span className="material-symbols-outlined text-error text-[20px] shrink-0">error</span>
                    <span className="text-body-sm text-left">
                      Liên kết không hợp lệ hoặc thiếu mã xác thực. Vui lòng mở đúng liên kết trong email được gửi.
                    </span>
                  </div>
                  <Link
                    to="/forgot-password"
                    className="inline-flex items-center justify-center gap-1.5 h-11 px-space-md rounded bg-primary text-on-primary text-label-md font-medium hover:bg-primary-container transition-all motion-press"
                  >
                    <span>Yêu cầu liên kết mới</span>
                    <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
                  </Link>
                </div>
              ) : isSuccess ? (
                /* Thành công */
                <div className="flex flex-col gap-space-md text-center py-space-md animate-scale-in">
                  <div className="p-space-md bg-surface-container text-primary rounded flex items-start gap-space-sm border border-outline-variant/40">
                    <span className="material-symbols-outlined text-primary text-[24px] shrink-0 mt-0.5">
                      check_circle
                    </span>
                    <div className="flex flex-col text-left">
                      <p className="text-body-md font-medium text-on-surface">
                        Đặt lại mật khẩu thành công!
                      </p>
                      <p className="text-body-sm text-on-surface-variant mt-1">
                        Mật khẩu tài khoản của bạn đã được cập nhật. Bạn có thể sử dụng mật khẩu mới này để đăng nhập.
                      </p>
                    </div>
                  </div>

                  <Link
                    to="/login"
                    className="inline-flex items-center justify-center gap-1.5 h-11 mt-space-sm rounded bg-primary text-on-primary text-label-md font-medium hover:bg-primary-container transition-all motion-press shadow-2xs"
                  >
                    <span>Đăng nhập ngay</span>
                    <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
                  </Link>
                </div>
              ) : (
                /* Form đặt lại mật khẩu */
                <form className="flex flex-col gap-space-md" onSubmit={handleSubmit}>
                  {/* Mật khẩu mới */}
                  <StandalonePasswordInput
                    id="new-password"
                    label="Mật khẩu mới"
                    value={newPassword}
                    onChange={setNewPassword}
                    show={showNew}
                    onToggle={() => setShowNew((p) => !p)}
                    placeholder="Tối thiểu 8 ký tự"
                  />

                  {/* Thanh độ mạnh mật khẩu */}
                  {newPassword.length > 0 && (
                    <div className="flex flex-col gap-space-xs -mt-space-xs">
                      <div className="flex items-center justify-between text-label-sm">
                        <span className="text-on-surface-variant">Độ bảo mật:</span>
                        <span className={`font-medium ${
                          strength <= 1 ? 'text-error' :
                          strength === 2 ? 'text-amber-500' :
                          strength === 3 ? 'text-yellow-600' : 'text-green-600'
                        }`}>
                          {STRENGTH_LABELS[strength]}
                        </span>
                      </div>
                      <div className="flex gap-1">
                        {[1, 2, 3, 4].map((lvl) => (
                          <div
                            key={lvl}
                            className={`h-1 flex-1 rounded-full transition-all duration-200 ${
                              strength >= lvl ? STRENGTH_COLORS[strength] : 'bg-outline-variant/30'
                            }`}
                          />
                        ))}
                      </div>

                      {/* Danh sách yêu cầu */}
                      <div className="grid grid-cols-1 gap-1 mt-1">
                        {rules.map(({ label, met }, i) => (
                          <div key={i} className={`flex items-center gap-1 text-[11px] ${met ? 'text-green-600 font-medium' : 'text-outline'}`}>
                            <span className="material-symbols-outlined text-[13px]">
                              {met ? 'check_circle' : 'radio_button_unchecked'}
                            </span>
                            <span>{label}</span>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* Xác nhận mật khẩu mới */}
                  <StandalonePasswordInput
                    id="confirm-password"
                    label="Xác nhận mật khẩu mới"
                    value={confirmPassword}
                    onChange={setConfirmPassword}
                    show={showConfirm}
                    onToggle={() => setShowConfirm((p) => !p)}
                    placeholder="Nhập lại mật khẩu mới"
                  />

                  {/* Khớp mật khẩu */}
                  {confirmPassword.length > 0 && (
                    <div className={`-mt-space-xs flex items-center gap-1 text-label-sm ${passwordsMatch ? 'text-green-600' : 'text-error'}`}>
                      <span className="material-symbols-outlined text-[14px]">
                        {passwordsMatch ? 'check_circle' : 'cancel'}
                      </span>
                      <span>
                        {passwordsMatch ? 'Mật khẩu khớp' : 'Mật khẩu không khớp'}
                      </span>
                    </div>
                  )}

                  {/* Thông báo lỗi */}
                  {errorMessage && (
                    <div className="p-space-sm bg-error-container text-on-error-container rounded flex items-start gap-space-xs border border-error/20 animate-shake">
                      <span className="material-symbols-outlined text-error text-[18px] shrink-0 mt-0.5">error</span>
                      <span className="text-body-sm text-left">{errorMessage}</span>
                    </div>
                  )}

                  {/* Nút gửi */}
                  <button
                    type="submit"
                    disabled={isLoading || strength < 4 || passwordsMismatch}
                    className={`w-full h-11 mt-space-xs bg-primary hover:bg-primary-container text-on-primary text-label-md tracking-wider rounded transition-all flex items-center justify-center gap-space-xs shadow-2xs motion-press ${
                      isLoading || strength < 4 || passwordsMismatch ? 'opacity-60 cursor-not-allowed' : ''
                    }`}
                  >
                    <span>{isLoading ? 'Đang cập nhật...' : 'Cập nhật mật khẩu'}</span>
                    <span className={`material-symbols-outlined text-[16px] ${isLoading ? 'animate-spin' : ''}`}>
                      {isLoading ? 'progress_activity' : 'arrow_forward'}
                    </span>
                  </button>
                </form>
              )}

              {/* Quay lại đăng nhập */}
              <div className="mt-space-lg pt-space-md border-t border-outline-variant/30 flex justify-center">
                <Link
                  to="/login"
                  className="text-label-md text-primary hover:text-primary-container transition-colors inline-flex items-center gap-1.5"
                >
                  <span className="material-symbols-outlined text-[16px]">west</span>
                  <span>Quay lại đăng nhập</span>
                </Link>
              </div>
            </div>
          </div>
        </div>
      </main>

      <Footer />
    </div>
  );
};
