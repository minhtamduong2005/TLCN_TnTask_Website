import React, { useState, useRef, useEffect } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { authApi } from '@/features/auth/api/authApi';
import { AutumnLeafLogo } from '@/shared/components/AutumnLeafLogo';
import { LanguageSwitcher } from '@/shared/components/LanguageSwitcher';

export const AdminLayout: React.FC = () => {
  const { t } = useTranslation(['admin', 'common', 'workspace']);
  const navigate = useNavigate();
  const currentUser = authApi.getStoredUser();

  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const userMenuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const handleClickOutside = (e: MouseEvent) => {
      if (userMenuRef.current && !userMenuRef.current.contains(e.target as Node)) {
        setUserMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleLogout = () => {
    authApi.clearAuthSession();
    navigate('/login');
  };

  return (
    <div className="min-h-screen bg-surface-container-lowest flex flex-col font-sans text-on-surface">
      {/* Top Navbar */}
      <header className="sticky top-0 z-40 bg-surface/90 backdrop-blur-md border-b border-crisp px-4 sm:px-6 lg:px-8 py-3 transition-colors">
        <div className="max-w-[1520px] mx-auto flex items-center justify-between gap-4">
          {/* Logo & Portal Badge */}
          <div className="flex items-center gap-3">
            <Link
              to="/admin"
              className="flex items-center gap-2 text-primary font-bold text-lg tracking-tight hover:opacity-90 transition-opacity"
            >
              <AutumnLeafLogo className="w-6 h-6 drop-shadow-xs" />
              <span>TnTask</span>
            </Link>

            <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-rose-500/10 text-rose-700 border border-rose-500/20">
              <span className="material-symbols-outlined text-[14px]">shield_person</span>
              <span>{t('admin:portalBadge', 'System Admin')}</span>
            </span>
          </div>

          {/* Navigation Tabs */}
          <nav className="hidden md:flex items-center gap-1 bg-surface-card p-1 rounded-xl border border-crisp">
            <NavLink
              to="/admin"
              end
              className={({ isActive }) =>
                `flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-medium transition-all ${
                  isActive
                    ? 'bg-primary text-on-primary shadow-xs'
                    : 'text-on-surface-variant hover:text-on-surface hover:bg-surface-hover'
                }`
              }
            >
              <span className="material-symbols-outlined text-[16px]">analytics</span>
              <span>{t('admin:tabs.overview', 'Tổng quan hệ thống')}</span>
            </NavLink>

            <NavLink
              to="/admin/users"
              className={({ isActive }) =>
                `flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-medium transition-all ${
                  isActive
                    ? 'bg-primary text-on-primary shadow-xs'
                    : 'text-on-surface-variant hover:text-on-surface hover:bg-surface-hover'
                }`
              }
            >
              <span className="material-symbols-outlined text-[16px]">manage_accounts</span>
              <span>{t('admin:tabs.users', 'Quản lý người dùng & Kiểm toán')}</span>
            </NavLink>

            <NavLink
              to="/admin/workspaces"
              className={({ isActive }) =>
                `flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-medium transition-all ${
                  isActive
                    ? 'bg-primary text-on-primary shadow-xs'
                    : 'text-on-surface-variant hover:text-on-surface hover:bg-surface-hover'
                }`
              }
            >
              <span className="material-symbols-outlined text-[16px]">corporate_fare</span>
              <span>{t('admin:tabs.workspaces', 'Không gian & Dự án')}</span>
            </NavLink>

            <NavLink
              to="/admin/audit-logs"
              className={({ isActive }) =>
                `flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg text-xs font-medium transition-all ${
                  isActive
                    ? 'bg-primary text-on-primary shadow-xs'
                    : 'text-on-surface-variant hover:text-on-surface hover:bg-surface-hover'
                }`
              }
            >
              <span className="material-symbols-outlined text-[16px]">history</span>
              <span>{t('admin:tabs.auditLogs', 'Nhật ký quản trị')}</span>
            </NavLink>
          </nav>

          {/* Actions & User Menu */}
          <div className="flex items-center gap-3">
            <Link
              to="/workspace"
              className="hidden sm:inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-on-surface-variant hover:text-primary bg-surface-card hover:bg-surface-hover rounded-xl border border-crisp transition-colors"
              title={t('admin:backToWorkspace', 'Đến Workspace')}
            >
              <span className="material-symbols-outlined text-[16px]">domain</span>
              <span>{t('admin:backToWorkspace', 'Đến Workspace')}</span>
            </Link>

            <LanguageSwitcher />

            {/* User Dropdown */}
            {currentUser && (
              <div className="relative" ref={userMenuRef}>
                <button
                  type="button"
                  onClick={() => setUserMenuOpen((v) => !v)}
                  className="flex items-center gap-2 p-1.5 rounded-xl hover:bg-surface-hover border border-crisp transition-colors"
                  aria-label="User Menu"
                >
                  {currentUser.avatarUrl ? (
                    <img
                      src={currentUser.avatarUrl}
                      alt={currentUser.fullName}
                      className="w-7 h-7 rounded-lg object-cover ring-1 ring-primary/20"
                    />
                  ) : (
                    <div className="w-7 h-7 rounded-lg bg-primary/10 text-primary flex items-center justify-center font-bold text-xs">
                      {currentUser.fullName.charAt(0).toUpperCase()}
                    </div>
                  )}
                  <span className="hidden xl:inline text-xs font-medium text-on-surface max-w-[120px] truncate">
                    {currentUser.fullName}
                  </span>
                  <span className="material-symbols-outlined text-[16px] text-outline">
                    {userMenuOpen ? 'expand_less' : 'expand_more'}
                  </span>
                </button>

                {userMenuOpen && (
                  <div className="absolute right-0 mt-2 w-56 bg-surface-card rounded-2xl shadow-xl border border-crisp py-2 z-50 animate-fade-in-up">
                    <div className="px-4 py-2 border-b border-crisp">
                      <p className="text-xs font-semibold text-on-surface truncate">{currentUser.fullName}</p>
                      <p className="text-[11px] font-mono text-outline truncate">{currentUser.email}</p>
                    </div>

                    <div className="py-1">
                      <Link
                        to="/profile"
                        onClick={() => setUserMenuOpen(false)}
                        className="flex items-center gap-2 px-4 py-2 text-xs text-on-surface hover:bg-surface-hover transition-colors"
                      >
                        <span className="material-symbols-outlined text-[16px] text-primary">person</span>
                        <span>{t('workspace:myProfile', 'Hồ sơ cá nhân')}</span>
                      </Link>

                      <Link
                        to="/workspace"
                        onClick={() => setUserMenuOpen(false)}
                        className="flex items-center gap-2 px-4 py-2 text-xs text-on-surface hover:bg-surface-hover transition-colors"
                      >
                        <span className="material-symbols-outlined text-[16px] text-primary">dashboard</span>
                        <span>{t('workspace:title', 'Không gian làm việc')}</span>
                      </Link>

                      <button
                        type="button"
                        onClick={handleLogout}
                        className="w-full flex items-center gap-2 px-4 py-2 text-xs text-rose-600 hover:bg-surface-hover text-left transition-colors"
                      >
                        <span className="material-symbols-outlined text-[16px]">logout</span>
                        <span>{t('common:logout', 'Đăng xuất')}</span>
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>

        {/* Mobile Navigation Tabs */}
        <div className="flex md:hidden items-center gap-2 mt-2 pt-2 border-t border-crisp">
          <NavLink
            to="/admin"
            end
            className={({ isActive }) =>
              `flex-1 text-center py-1.5 rounded-lg text-xs font-medium transition-all ${
                isActive ? 'bg-primary text-on-primary' : 'bg-surface-card text-on-surface-variant'
              }`
            }
          >
            {t('admin:tabs.overview', 'Tổng quan')}
          </NavLink>
          <NavLink
            to="/admin/users"
            className={({ isActive }) =>
              `flex-1 text-center py-1.5 rounded-lg text-xs font-medium transition-all ${
                isActive ? 'bg-primary text-on-primary' : 'bg-surface-card text-on-surface-variant'
              }`
            }
          >
            {t('admin:tabs.users', 'Người dùng & Phân quyền')}
          </NavLink>
          <NavLink
            to="/admin/workspaces"
            className={({ isActive }) =>
              `flex-1 text-center py-1.5 rounded-lg text-xs font-medium transition-all ${
                isActive ? 'bg-primary text-on-primary' : 'bg-surface-card text-on-surface-variant'
              }`
            }
          >
            {t('admin:tabs.workspaces', 'Không gian & Dự án')}
          </NavLink>
          <NavLink
            to="/admin/audit-logs"
            className={({ isActive }) =>
              `flex-1 text-center py-1.5 rounded-lg text-xs font-medium transition-all ${
                isActive ? 'bg-primary text-on-primary' : 'bg-surface-card text-on-surface-variant'
              }`
            }
          >
            {t('admin:tabs.auditLogs', 'Nhật ký quản trị')}
          </NavLink>
        </div>
      </header>

      {/* Main Content Area */}
      <main className="flex-1 w-full max-w-[1520px] mx-auto px-4 sm:px-6 lg:px-8 py-6">
        <Outlet />
      </main>

      {/* Admin Footer Note */}
      <footer className="py-4 border-t border-crisp text-center text-xs text-outline">
        <span>{t('admin:footer', 'TnTask Enterprise Administration Portal — Hệ thống quản trị và kiểm toán an toàn')}</span>
      </footer>
    </div>
  );
};
