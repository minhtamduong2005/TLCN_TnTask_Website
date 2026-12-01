import React, { useState, useEffect, useRef } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { authApi } from '../api/authApi';
import { UserResponse } from '../types';
import { LanguageSwitcher } from '@/shared/components/LanguageSwitcher';
import { AutumnLeafLogo } from '@/shared/components/AutumnLeafLogo';
import { extractErrorText } from '@/shared/utils/uiMessage';

// ─── Helpers ────────────────────────────────────────────────────────────────

/** Tính initials từ tên đầy đủ (tối đa 2 chữ cái) */
function getInitials(fullName: string): string {
  const parts = fullName.trim().split(/\s+/);
  if (parts.length === 1) return parts[0][0]?.toUpperCase() ?? '?';
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

/** Đánh giá độ mạnh mật khẩu: trả về 0-4 */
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
const STRENGTH_KEYS = ['empty', 'weak', 'fair', 'good', 'strong'] as const;

// ─── Avatar Display Component ────────────────────────────────────────────────

interface AvatarDisplayProps {
  avatarUrl: string | null;
  fullName: string;
  size?: 'md' | 'lg' | 'xl';
}

export const AvatarDisplay: React.FC<AvatarDisplayProps> = ({ avatarUrl, fullName, size = 'lg' }) => {
  const [imgError, setImgError] = useState(false);

  // Reset imgError khi avatarUrl thay đổi
  useEffect(() => {
    setImgError(false);
  }, [avatarUrl]);

  let sizeClass = 'w-20 h-20 text-headline-md';
  if (size === 'md') sizeClass = 'w-10 h-10 text-label-md';
  if (size === 'xl') sizeClass = 'w-24 h-24 text-headline-lg';

  if (avatarUrl && !imgError) {
    return (
      <img
        src={avatarUrl}
        alt={fullName}
        onError={() => setImgError(true)}
        className={`${sizeClass} rounded-full object-cover border-2 border-outline-variant/40 shadow-xs shrink-0`}
      />
    );
  }

  return (
    <div className={`${sizeClass} rounded-full bg-secondary-container flex items-center justify-center border-2 border-outline-variant/20 shadow-xs shrink-0`}>
      <span className="text-on-secondary-container font-semibold select-none">
        {getInitials(fullName || '?')}
      </span>
    </div>
  );
};

// ─── Personal Info Tab ───────────────────────────────────────────────────────

interface PersonalInfoTabProps {
  user: UserResponse;
  onUserUpdated: (user: UserResponse) => void;
}

const PersonalInfoTab: React.FC<PersonalInfoTabProps> = ({ user, onUserUpdated }) => {
  const { t } = useTranslation('profile');
  const [fullName, setFullName] = useState(user.fullName);

  // File upload state
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(user.avatarUrl);
  const [isUploadingAvatar, setIsUploadingAvatar] = useState(false);
  const [isDragging, setIsDragging] = useState(false);

  // Profile save state
  const [isSavingName, setIsSavingName] = useState(false);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  // Đồng bộ khi user thay đổi
  useEffect(() => {
    setFullName(user.fullName);
    if (!selectedFile) {
      setPreviewUrl(user.avatarUrl);
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps -- chỉ đồng bộ khi user đổi; selectedFile chỉ đọc để không ghi đè ảnh đang chọn
  }, [user]);

  // Dọn dẹp object URL preview khi unmount hoặc chọn file mới
  useEffect(() => {
    return () => {
      if (previewUrl && previewUrl.startsWith('blob:')) {
        URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  // Xử lý chọn file ảnh
  const handleFileChange = (file: File | undefined) => {
    if (!file) return;

    setErrorMessage(null);
    setSuccessMessage(null);

    // Kiểm tra định dạng ảnh
    if (!file.type.startsWith('image/')) {
      setErrorMessage('Vui lòng chọn tệp hình ảnh hợp lệ (JPG, PNG, WEBP, GIF)');
      return;
    }

    // Kiểm tra dung lượng (tối đa 5MB)
    if (file.size > 5 * 1024 * 1024) {
      setErrorMessage('Kích thước ảnh không được vượt quá 5MB');
      return;
    }

    setSelectedFile(file);
    const objectUrl = URL.createObjectURL(file);
    setPreviewUrl(objectUrl);
  };

  // Upload avatar ngay khi người dùng chọn hoặc bấm "Lưu ảnh"
  const handleUploadAvatar = async () => {
    if (!selectedFile) return;

    setIsUploadingAvatar(true);
    setErrorMessage(null);
    setSuccessMessage(null);

    try {
      const updatedUser = await authApi.uploadAvatar(selectedFile);
      authApi.updateStoredUser(updatedUser);
      onUserUpdated(updatedUser);
      setSelectedFile(null);
      setPreviewUrl(updatedUser.avatarUrl);
      setSuccessMessage(t('profile.personalInfo.avatarUploadSuccess', 'Cập nhật ảnh đại diện thành công!'));
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? t('profile.personalInfo.avatarUploadError', 'Tải ảnh lên thất bại'));
    } finally {
      setIsUploadingAvatar(false);
    }
  };

  // Xóa ảnh đại diện
  const handleDeleteAvatar = async () => {
    if (!user.avatarUrl && !selectedFile) return;

    // Nếu chỉ mới chọn file xem trước mà chưa upload
    if (selectedFile && !user.avatarUrl) {
      setSelectedFile(null);
      setPreviewUrl(null);
      return;
    }

    setIsUploadingAvatar(true);
    setErrorMessage(null);
    setSuccessMessage(null);

    try {
      const updatedUser = await authApi.deleteAvatar();
      authApi.updateStoredUser(updatedUser);
      onUserUpdated(updatedUser);
      setSelectedFile(null);
      setPreviewUrl(null);
      setSuccessMessage(t('profile.personalInfo.avatarDeleteSuccess', 'Đã xóa ảnh đại diện'));
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Không thể xóa ảnh đại diện');
    } finally {
      setIsUploadingAvatar(false);
    }
  };

  // Lưu thông tin họ tên
  const handleSaveName = async (e: React.FormEvent) => {
    e.preventDefault();
    setSuccessMessage(null);
    setErrorMessage(null);

    const trimmed = fullName.trim();
    if (!trimmed) {
      setErrorMessage('Họ và tên không được để trống');
      return;
    }

    if (trimmed.length < 2 || trimmed.length > 100) {
      setErrorMessage('Họ và tên phải từ 2 đến 100 ký tự');
      return;
    }

    // Nếu người dùng có chọn file mà chưa bấm tải lên, tải lên cùng lúc
    if (selectedFile) {
      await handleUploadAvatar();
    }

    if (trimmed === user.fullName) {
      if (!selectedFile) {
        setSuccessMessage(t('profile.personalInfo.noChanges', 'Không có thay đổi nào để lưu'));
      }
      return;
    }

    setIsSavingName(true);
    try {
      const updatedUser = await authApi.updateProfile({
        fullName: trimmed,
        avatarUrl: user.avatarUrl,
      });
      authApi.updateStoredUser(updatedUser);
      onUserUpdated(updatedUser);
      setSuccessMessage(t('profile.personalInfo.successMessage', 'Thông tin cá nhân đã được cập nhật thành công'));
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Cập nhật thất bại, vui lòng thử lại');
    } finally {
      setIsSavingName(false);
    }
  };

  // Drag and drop handlers
  const handleDragOver = (e: React.DragEvent) => {
    e.preventDefault();
    setIsDragging(true);
  };

  const handleDragLeave = () => {
    setIsDragging(false);
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    setIsDragging(false);
    const file = e.dataTransfer.files?.[0];
    handleFileChange(file);
  };

  const formatDate = (iso: string) => {
    try {
      return new Date(iso).toLocaleDateString('vi-VN', {
        year: 'numeric',
        month: 'long',
        day: 'numeric',
      });
    } catch {
      return iso;
    }
  };

  return (
    <div className="flex flex-col gap-space-xl">
      {/* Section header */}
      <div>
        <h2 className="text-headline-sm text-on-surface font-medium">
          {t('profile.personalInfo.sectionTitle')}
        </h2>
        <p className="text-body-sm text-on-surface-variant mt-space-xs leading-relaxed">
          {t('profile.personalInfo.sectionDesc')}
        </p>
      </div>

      {/* ── Avatar Upload Section ── */}
      <div className="flex flex-col gap-space-sm">
        <label className="text-label-md text-on-surface tracking-wide font-medium">
          {t('profile.personalInfo.avatarLabel', 'Ảnh đại diện')}
        </label>

        <div
          onDragOver={handleDragOver}
          onDragLeave={handleDragLeave}
          onDrop={handleDrop}
          className={`flex flex-col sm:flex-row items-center sm:items-start gap-space-lg p-space-lg rounded-2xl border transition-all ${
            isDragging
              ? 'border-primary bg-primary/5 ring-2 ring-primary/20'
              : 'border-outline-variant/30 bg-surface-container/40 hover:border-outline-variant/60'
          }`}
        >
          {/* Avatar display with click-to-upload */}
          <div className="relative group cursor-pointer" onClick={() => fileInputRef.current?.click()}>
            <AvatarDisplay avatarUrl={previewUrl} fullName={fullName || user.fullName} size="xl" />
            <div className="absolute inset-0 rounded-full bg-inverse-surface/40 flex flex-col items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity text-inverse-on-surface">
              <span className="material-symbols-outlined text-[24px]">photo_camera</span>
              <span className="text-[10px] font-medium tracking-wide">Đổi ảnh</span>
            </div>
          </div>

          {/* Hidden file input */}
          <input
            ref={fileInputRef}
            type="file"
            accept="image/png,image/jpeg,image/webp,image/gif"
            className="hidden"
            onChange={(e) => handleFileChange(e.target.files?.[0])}
          />

          {/* Controls & file details */}
          <div className="flex flex-col gap-space-xs items-center sm:items-start text-center sm:text-left flex-1 min-w-0">
            <div className="flex flex-wrap items-center justify-center sm:justify-start gap-2">
              {/* Nút chọn ảnh từ máy */}
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                disabled={isUploadingAvatar}
                className="flex items-center gap-1.5 h-9 px-3.5 rounded-lg bg-surface border border-outline-variant/60 hover:border-primary text-on-surface text-label-md font-medium transition-all motion-press shadow-2xs hover:bg-surface-container-lowest"
              >
                <span className="material-symbols-outlined text-[18px] text-primary">upload_file</span>
                <span>
                  {previewUrl
                    ? t('profile.personalInfo.avatarChangeButton', 'Chọn ảnh khác')
                    : t('profile.personalInfo.avatarUploadButton', 'Tải ảnh từ máy')}
                </span>
              </button>

              {/* Nút upload ngay khi đã chọn ảnh mới */}
              {selectedFile && (
                <button
                  type="button"
                  onClick={handleUploadAvatar}
                  disabled={isUploadingAvatar}
                  className="flex items-center gap-1.5 h-9 px-3.5 rounded-lg bg-primary text-on-primary text-label-md font-medium transition-all motion-press shadow-2xs hover:bg-primary-container disabled:opacity-60"
                >
                  <span className={`material-symbols-outlined text-[16px] ${isUploadingAvatar ? 'animate-spin' : ''}`}>
                    {isUploadingAvatar ? 'progress_activity' : 'cloud_upload'}
                  </span>
                  <span>
                    {isUploadingAvatar
                      ? t('profile.personalInfo.avatarUploading', 'Đang tải lên...')
                      : 'Lưu ảnh này'}
                  </span>
                </button>
              )}

              {/* Nút xóa ảnh */}
              {(previewUrl || selectedFile) && (
                <button
                  type="button"
                  onClick={handleDeleteAvatar}
                  disabled={isUploadingAvatar}
                  className="flex items-center gap-1 h-9 px-3 rounded-lg text-error hover:bg-error-container/40 text-label-md transition-colors disabled:opacity-50"
                  title="Xóa ảnh đại diện"
                >
                  <span className="material-symbols-outlined text-[16px]">delete</span>
                  <span>{t('profile.personalInfo.avatarRemoveButton', 'Xóa ảnh')}</span>
                </button>
              )}
            </div>

            {/* File info pill */}
            {selectedFile ? (
              <div className="flex items-center gap-1.5 mt-1 px-2.5 py-1 rounded bg-secondary-container/40 text-on-secondary-container text-label-sm font-medium">
                <span className="material-symbols-outlined text-[14px]">attach_file</span>
                <span className="truncate max-w-[220px]">{selectedFile.name}</span>
                <span className="text-outline">({(selectedFile.size / 1024).toFixed(0)} KB)</span>
              </div>
            ) : (
              <p className="text-body-sm text-on-surface-variant mt-1">
                {t('profile.personalInfo.avatarUploadHint', 'Hỗ trợ JPG, PNG, WEBP, GIF (tối đa 5MB). Bạn cũng có thể kéo thả ảnh vào đây.')}
              </p>
            )}
          </div>
        </div>
      </div>

      {/* ── Form thông tin cá nhân ── */}
      <form onSubmit={handleSaveName} className="flex flex-col gap-space-lg">
        {/* Họ và tên */}
        <div className="flex flex-col gap-space-xs">
          <label className="text-label-md text-on-surface tracking-wide" htmlFor="profile-fullname">
            {t('profile.personalInfo.fullNameLabel')}
            <span className="text-error ml-0.5">*</span>
          </label>
          <div className="relative flex items-center">
            <input
              id="profile-fullname"
              type="text"
              required
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              maxLength={100}
              placeholder={t('profile.personalInfo.fullNamePlaceholder')}
              className="w-full h-11 px-space-md bg-surface text-on-surface text-body-md rounded transition-colors border border-outline-variant/60 placeholder:text-outline/60 focus:bg-surface-container-lowest focus:border-primary-container focus:outline-none"
            />
            <span className="material-symbols-outlined absolute right-space-md text-outline-variant text-[18px] pointer-events-none">
              badge
            </span>
          </div>
        </div>

        {/* Email (chỉ đọc) */}
        <div className="flex flex-col gap-space-xs">
          <label className="text-label-md text-on-surface tracking-wide">
            {t('profile.personalInfo.emailLabel')}
          </label>
          <div className="relative flex items-center">
            <input
              type="email"
              value={user.email}
              readOnly
              className="w-full h-11 px-space-md pr-12 bg-surface-container text-on-surface-variant text-body-md rounded border border-outline-variant/30 cursor-not-allowed select-none"
            />
            <span className="material-symbols-outlined absolute right-space-md text-outline-variant text-[18px] pointer-events-none">
              lock
            </span>
          </div>
          <p className="text-label-sm text-outline-variant flex items-center gap-1">
            <span className="material-symbols-outlined text-[13px]">info</span>
            {t('profile.personalInfo.emailReadOnly')}
          </p>
        </div>

        {/* Metadata row */}
        <div className="flex flex-wrap gap-space-lg pt-space-xs border-t border-outline-variant/20">
          <div className="flex flex-col gap-space-xs">
            <span className="text-label-sm text-outline-variant uppercase tracking-widest">
              {t('profile.personalInfo.memberSince')}
            </span>
            <span className="text-body-sm text-on-surface">{formatDate(user.createdAt)}</span>
          </div>
          <div className="flex flex-col gap-space-xs">
            <span className="text-label-sm text-outline-variant uppercase tracking-widest">
              {t('profile.personalInfo.systemRole')}
            </span>
            <span className="text-body-sm text-on-surface">
              {t(`profile.personalInfo.roles.${user.systemRole}`, user.systemRole)}
            </span>
          </div>
        </div>

        {/* Thông báo kết quả */}
        {errorMessage && (
          <div className="p-space-sm bg-error-container text-on-error-container rounded text-body-sm flex items-center gap-1.5 border border-error/20 animate-shake">
            <span className="material-symbols-outlined text-[16px]">error</span>
            <span>{errorMessage}</span>
          </div>
        )}
        {successMessage && (
          <div className="p-space-sm bg-surface-container text-primary rounded text-body-sm flex items-center gap-1.5 border border-outline-variant/40 animate-scale-in">
            <span className="material-symbols-outlined text-[16px]">check_circle</span>
            <span>{successMessage}</span>
          </div>
        )}

        {/* Nút lưu */}
        <button
          type="submit"
          disabled={isSavingName || isUploadingAvatar}
          className={`w-full sm:w-auto sm:self-end h-11 px-space-xl bg-primary text-on-primary text-label-md tracking-wide rounded hover:bg-primary-container transition-all motion-press shadow-2xs flex items-center justify-center gap-space-xs ${
            isSavingName || isUploadingAvatar ? 'opacity-75 cursor-not-allowed' : ''
          }`}
        >
          <span>
            {isSavingName
              ? t('profile.personalInfo.saving')
              : t('profile.personalInfo.saveButton')}
          </span>
          <span className={`material-symbols-outlined text-[16px] ${isSavingName ? 'animate-spin' : ''}`}>
            {isSavingName ? 'progress_activity' : 'save'}
          </span>
        </button>
      </form>
    </div>
  );
};

// ─── Standalone Password Input Component (tránh re-mount làm mất focus khi gõ) ─

interface PasswordInputProps {
  id: string;
  value: string;
  onChange: (v: string) => void;
  show: boolean;
  onToggle: () => void;
  placeholder: string;
  label: string;
}

const PasswordInput: React.FC<PasswordInputProps> = ({
  id,
  value,
  onChange,
  show,
  onToggle,
  placeholder,
  label,
}) => (
  <div className="flex flex-col gap-space-xs">
    <label className="text-label-md text-on-surface tracking-wide" htmlFor={id}>
      {label}
    </label>
    <div className="relative flex items-center">
      <input
        id={id}
        type={show ? 'text' : 'password'}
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

// ─── Security Tab ────────────────────────────────────────────────────────────

const SecurityTab: React.FC = () => {
  const { t } = useTranslation('profile');
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showCurrent, setShowCurrent] = useState(false);
  const [showNew, setShowNew] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [isLoading, setIsLoading] = useState(false);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const strength = getPasswordStrength(newPassword);
  const passwordsMatch = confirmPassword.length > 0 && newPassword === confirmPassword;
  const passwordsMismatch = confirmPassword.length > 0 && newPassword !== confirmPassword;

  // Password complexity rules (SRS 7.1)
  const rules = [
    { key: 'minLength', met: newPassword.length >= 8 },
    { key: 'uppercase', met: /[A-Z]/.test(newPassword) },
    { key: 'lowercase', met: /[a-z]/.test(newPassword) },
    { key: 'number', met: /[0-9]/.test(newPassword) },
  ];

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSuccessMessage(null);
    setErrorMessage(null);

    if (!currentPassword) {
      setErrorMessage('Vui lòng nhập mật khẩu hiện tại');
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
    try {
      await authApi.changePassword({ currentPassword, newPassword, confirmPassword });
      setSuccessMessage(t('profile.security.successMessage'));
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
    } catch (err) {
      setErrorMessage(extractErrorText(err) ?? 'Đổi mật khẩu thất bại, vui lòng thử lại');
    } finally {
      setIsLoading(false);
    }
  };


  return (
    <div className="flex flex-col gap-space-xl">
      {/* Section header */}
      <div>
        <h2 className="text-headline-sm text-on-surface font-medium">
          {t('profile.security.sectionTitle')}
        </h2>
        <p className="text-body-sm text-on-surface-variant mt-space-xs leading-relaxed">
          {t('profile.security.sectionDesc')}
        </p>
      </div>

      <form onSubmit={handleSubmit} className="flex flex-col gap-space-lg">
        {/* Current password */}
        <PasswordInput
          id="current-password"
          value={currentPassword}
          onChange={setCurrentPassword}
          show={showCurrent}
          onToggle={() => setShowCurrent(!showCurrent)}
          placeholder={t('profile.security.currentPasswordPlaceholder')}
          label={t('profile.security.currentPasswordLabel')}
        />

        {/* Divider */}
        <div className="h-[1px] bg-outline-variant/30" />

        {/* New password */}
        <PasswordInput
          id="new-password"
          value={newPassword}
          onChange={setNewPassword}
          show={showNew}
          onToggle={() => setShowNew(!showNew)}
          placeholder={t('profile.security.newPasswordPlaceholder')}
          label={t('profile.security.newPasswordLabel')}
        />

        {/* Password strength indicator */}
        {newPassword.length > 0 && (
          <div className="flex flex-col gap-space-xs -mt-space-sm">
            <div className="flex items-center justify-between">
              <span className="text-label-sm text-on-surface-variant">
                {t('profile.security.strengthLabel')}
              </span>
              <span
                className={`text-label-sm font-medium ${
                  strength <= 1
                    ? 'text-error'
                    : strength === 2
                    ? 'text-amber-500'
                    : strength === 3
                    ? 'text-yellow-600'
                    : 'text-green-600'
                }`}
              >
                {t(`profile.security.strength.${STRENGTH_KEYS[strength]}`)}
              </span>
            </div>
            <div className="flex gap-1">
              {[1, 2, 3, 4].map((level) => (
                <div
                  key={level}
                  className={`h-1 flex-1 rounded-full transition-all duration-250 ${
                    strength >= level ? STRENGTH_COLORS[strength] : 'bg-outline-variant/30'
                  }`}
                />
              ))}
            </div>
            {/* Rules checklist */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-space-xs mt-space-xs">
              {rules.map(({ key, met }) => (
                <div
                  key={key}
                  className={`flex items-center gap-1.5 text-label-sm ${
                    met ? 'text-green-600' : 'text-on-surface-variant'
                  }`}
                >
                  <span className="material-symbols-outlined text-[14px]">
                    {met ? 'check_circle' : 'radio_button_unchecked'}
                  </span>
                  <span>{t(`profile.security.rules.${key}`)}</span>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Confirm password */}
        <PasswordInput
          id="confirm-password"
          value={confirmPassword}
          onChange={setConfirmPassword}
          show={showConfirm}
          onToggle={() => setShowConfirm(!showConfirm)}
          placeholder={t('profile.security.confirmPasswordPlaceholder')}
          label={t('profile.security.confirmPasswordLabel')}
        />

        {/* Match indicator */}
        {confirmPassword.length > 0 && (
          <div
            className={`-mt-space-sm flex items-center gap-1.5 text-label-sm ${
              passwordsMatch ? 'text-green-600' : 'text-error'
            }`}
          >
            <span className="material-symbols-outlined text-[14px]">
              {passwordsMatch ? 'check_circle' : 'cancel'}
            </span>
            <span>
              {passwordsMatch
                ? t('profile.security.passwordMatch')
                : t('profile.security.passwordMismatch')}
            </span>
          </div>
        )}

        {/* Feedback */}
        {errorMessage && (
          <div className="p-space-sm bg-error-container text-on-error-container rounded text-body-sm flex items-center gap-1.5 border border-error/20 animate-shake">
            <span className="material-symbols-outlined text-[16px]">error</span>
            <span>{errorMessage}</span>
          </div>
        )}
        {successMessage && (
          <div className="p-space-sm bg-surface-container text-primary rounded text-body-sm flex items-start gap-1.5 border border-outline-variant/40 animate-scale-in">
            <span className="material-symbols-outlined text-[16px] mt-0.5">check_circle</span>
            <span>{successMessage}</span>
          </div>
        )}

        {/* Submit */}
        <button
          type="submit"
          disabled={isLoading || strength < 4 || passwordsMismatch}
          className={`w-full sm:w-auto sm:self-end h-11 px-space-xl bg-primary text-on-primary text-label-md tracking-wide rounded hover:bg-primary-container transition-all motion-press shadow-2xs flex items-center justify-center gap-space-xs ${
            isLoading || strength < 4 || passwordsMismatch ? 'opacity-50 cursor-not-allowed' : ''
          }`}
        >
          <span>
            {isLoading
              ? t('profile.security.changing')
              : t('profile.security.changeButton')}
          </span>
          <span className={`material-symbols-outlined text-[16px] ${isLoading ? 'animate-spin' : ''}`}>
            {isLoading ? 'progress_activity' : 'lock_reset'}
          </span>
        </button>
      </form>
    </div>
  );
};

// ─── Profile Page (Main) ─────────────────────────────────────────────────────

export const ProfilePage: React.FC = () => {
  const { t } = useTranslation(['profile', 'common']);
  const navigate = useNavigate();
  const [currentUser, setCurrentUser] = useState<UserResponse | null>(() => authApi.getStoredUser());
  const [activeTab, setActiveTab] = useState<'personalInfo' | 'security'>('personalInfo');
  const [isLoadingUser, setIsLoadingUser] = useState(false);

  // Redirect nếu chưa đăng nhập
  useEffect(() => {
    if (!authApi.isAuthenticated()) {
      navigate('/login', { replace: true });
      return;
    }
    setIsLoadingUser(true);
    authApi
      .getCurrentUser()
      .then((user) => {
        setCurrentUser(user);
        authApi.updateStoredUser(user);
      })
      .catch(() => {
        if (!authApi.isAuthenticated()) navigate('/login', { replace: true });
      })
      .finally(() => setIsLoadingUser(false));
  }, [navigate]);

  const handleUserUpdated = (updatedUser: UserResponse) => {
    setCurrentUser(updatedUser);
  };

  const tabs = [
    { key: 'personalInfo' as const, label: t('profile.tabs.personalInfo'), icon: 'person' },
    { key: 'security' as const, label: t('profile.tabs.security'), icon: 'lock' },
  ];

  if (isLoadingUser || !currentUser) {
    return (
      <div className="bg-background font-sans text-on-surface min-h-screen flex items-center justify-center">
        <div className="flex flex-col items-center gap-space-md text-on-surface-variant">
          <span className="material-symbols-outlined text-[40px] animate-spin text-outline-variant">
            progress_activity
          </span>
          <p className="text-body-md">{t('profile.loading')}</p>
        </div>
      </div>
    );
  }

  return (
    <div className="bg-background font-sans text-on-surface min-h-screen antialiased selection:bg-secondary-container selection:text-on-secondary-container">
      {/* Top nav bar */}
      <header className="sticky top-0 z-30 bg-surface/90 backdrop-blur-sm border-b border-outline-variant/20">
        <div className="max-w-[1080px] mx-auto px-gutter-sm lg:px-gutter-lg h-14 flex items-center justify-between gap-space-md">
          {/* Logo + back */}
          <div className="flex items-center gap-space-lg">
            <Link
              to="/workspace"
              className="flex items-center gap-space-xs text-primary font-medium text-label-md hover:opacity-80 transition-opacity"
            >
              <AutumnLeafLogo className="w-4 h-4 drop-shadow-xs" />
              <span className="hidden sm:inline">TnTask</span>
            </Link>
            <div className="w-[1px] h-4 bg-outline-variant/40" />
            <Link
              to="/workspace"
              className="flex items-center gap-space-xs text-on-surface-variant hover:text-on-surface text-label-md transition-colors"
            >
              <span className="material-symbols-outlined text-[15px]">arrow_back</span>
              <span>{t('profile.backToWorkspace')}</span>
            </Link>
          </div>

          {/* Page title + language switcher */}
          <div className="flex items-center gap-space-md">
            <span className="text-label-md text-on-surface-variant hidden sm:block">
              {t('profile.title')}
            </span>
            <LanguageSwitcher />
          </div>
        </div>
      </header>

      {/* Page content */}
      <main className="max-w-[1080px] mx-auto px-gutter-sm lg:px-gutter-lg py-space-xl">
        {/* Page header */}
        <div className="mb-space-xl">
          <h1 className="text-headline-md text-on-surface font-medium">
            {t('profile.title')}
          </h1>
          <p className="text-body-md text-on-surface-variant mt-space-xs">
            {t('profile.subtitle')}
          </p>
        </div>

        <div className="flex flex-col lg:flex-row gap-space-xl">
          {/* Sidebar nav */}
          <aside className="lg:w-56 flex-shrink-0">
            {/* User card with Avatar */}
            <div className="flex items-center gap-space-md p-space-md bg-surface-container-lowest rounded-xl border border-outline-variant/20 mb-space-md shadow-sm">
              <AvatarDisplay avatarUrl={currentUser.avatarUrl} fullName={currentUser.fullName} size="md" />
              <div className="min-w-0">
                <p className="text-label-md text-on-surface font-medium truncate">{currentUser.fullName}</p>
                <p className="text-body-sm text-on-surface-variant truncate">{currentUser.email}</p>
              </div>
            </div>

            {/* Tab nav */}
            <nav className="flex flex-row lg:flex-col gap-space-xs">
              {tabs.map(({ key, label, icon }) => (
                <button
                  key={key}
                  onClick={() => setActiveTab(key)}
                  className={`flex items-center gap-space-sm px-space-md py-space-sm rounded-lg text-label-md transition-all motion-press text-left ${
                    activeTab === key
                      ? 'bg-secondary-container/50 text-on-secondary-container font-medium'
                      : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
                  }`}
                >
                  <span className="material-symbols-outlined text-[18px]">{icon}</span>
                  <span>{label}</span>
                </button>
              ))}
            </nav>
          </aside>

          {/* Main content panel */}
          <div className="flex-1 min-w-0">
            <div className="bg-surface-container-lowest rounded-xl border border-outline-variant/20 p-space-lg lg:p-space-xl shadow-sm animate-fade-in-up">
              {activeTab === 'personalInfo' && (
                <PersonalInfoTab user={currentUser} onUserUpdated={handleUserUpdated} />
              )}
              {activeTab === 'security' && <SecurityTab />}
            </div>
          </div>
        </div>
      </main>
    </div>
  );
};
