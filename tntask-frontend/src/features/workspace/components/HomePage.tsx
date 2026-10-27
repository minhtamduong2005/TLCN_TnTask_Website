import React, { useState, useRef, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { authApi } from '@/features/auth/api/authApi';
import { UserResponse } from '@/features/auth/types';
import { useWorkspace } from '../hooks/useWorkspace';
import { WorkspaceSwitcher } from './WorkspaceSwitcher';
import { CreateWorkspaceModal } from './CreateWorkspaceModal';
import { PendingInvitationsBanner } from './PendingInvitationsBanner';
import { LanguageSwitcher } from '@/shared/components/LanguageSwitcher';
import { ProjectListPage } from '@/features/project/components/ProjectListPage';
import { ProjectDetailPage } from '@/features/project/components/ProjectDetailPage';
import { WorkspaceTaskPage } from '@/features/task/components/WorkspaceTaskPage';
import { WorkspaceKanbanPage } from '@/features/task/components/WorkspaceKanbanPage';
import { WorkspaceQuickCreateTaskModal } from '@/features/task/components/WorkspaceQuickCreateTaskModal';
import { WorkspaceChatHub } from '@/features/chat/components/WorkspaceChatHub';
import { QuickChatFloatingWidget } from '@/features/chat/components/QuickChatFloatingWidget';
import { WorkspaceMeetingHub } from '@/features/meeting/components/WorkspaceMeetingHub';

export const HomePage: React.FC = () => {
  const { t } = useTranslation(['workspace', 'common', 'task', 'project']);
  const navigate = useNavigate();
  const { activeWorkspace, workspaces, isLoading: isLoadingWorkspaces, isManager, isOwner, refreshWorkspaces } = useWorkspace();
  const [isCreateWsModalOpen, setIsCreateWsModalOpen] = useState(false);
  const [isQuickCreateTaskOpen, setIsQuickCreateTaskOpen] = useState(false);

  const [activeNav, setActiveNav] = useState<'overview' | 'projects' | 'tasks' | 'board' | 'notes-and-chat' | 'meetings'>('overview');
  const [selectedProjectId, setSelectedProjectId] = useState<string | null>(null);
  const [sidebarOpen, setSidebarOpen] = useState(true);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [currentUser, setCurrentUser] = useState<UserResponse | null>(() => authApi.getStoredUser());

  const searchInputRef = useRef<HTMLInputElement>(null);
  const userMenuRef = useRef<HTMLDivElement>(null);

  // Refresh current user & workspaces from backend if token exists
  useEffect(() => {
    if (authApi.isAuthenticated()) {
      refreshWorkspaces();
      authApi.getCurrentUser()
        .then((user) => setCurrentUser(user))
        .catch(() => {
          // Token is expired or invalid -> clear ghost session
          authApi.clearAuthSession();
          setCurrentUser(null);
        });
    }
  }, [refreshWorkspaces]);

  const handleLogout = () => {
    authApi.clearAuthSession();
    setCurrentUser(null);
    setUserMenuOpen(false);
    navigate('/login');
  };

  // Close dropdowns when clicking outside
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (userMenuRef.current && !userMenuRef.current.contains(event.target as Node)) {
        setUserMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  // Keyboard shortcut ⌘K / Ctrl+K to focus search
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        searchInputRef.current?.focus();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, []);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchQuery.trim()) return;
    // Chuyển hướng người dùng sang mục công việc để tìm kiếm
    handleNavSelect('tasks');
  };

  // UX Fix: Keep sidebar open on desktop; only auto-close when on mobile screens (< 1024px)
  const handleNavSelect = (nav: 'overview' | 'projects' | 'tasks' | 'board' | 'notes-and-chat' | 'meetings') => {
    setActiveNav(nav);
    if (nav === 'projects') {
      setSelectedProjectId(null);
    }
    if (window.innerWidth < 1024) {
      setSidebarOpen(false);
    }
  };

  return (
    <div className="bg-background font-sans text-on-surface min-h-screen antialiased selection:bg-secondary-container selection:text-on-secondary-container">
      {/* Mobile Drawer Overlay */}
      {sidebarOpen && (
        <div
          className="fixed inset-0 bg-inverse-surface/40 z-40 lg:hidden backdrop-blur-xs transition-opacity"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      {/* Aside Sidebar */}
      <aside
        className={`fixed left-0 top-0 h-full w-64 bg-surface-container-low z-50 flex flex-col justify-between p-space-md transition-transform duration-300 ease-in-out ${
          sidebarOpen ? 'translate-x-0 shadow-lg lg:shadow-none' : '-translate-x-full'
        } border-r border-outline-variant/30`}
      >
        <div className="flex flex-col gap-space-lg">
          {/* Logo & Workspace Selector & Collapse Button */}
          <div className="flex flex-col gap-3 px-space-sm pt-space-xs">
            <div className="flex items-center justify-between">
              <Link to="/" className="flex items-center gap-space-sm group">
                <div className="w-7 h-7 rounded-lg bg-primary flex items-center justify-center text-on-primary font-headline-sm text-headline-sm transition-transform group-hover:scale-105">
                  T
                </div>
                <span className="font-headline-sm text-headline-sm text-on-surface tracking-tight font-medium">
                  TnTask
                </span>
              </Link>

              <button
                type="button"
                onClick={() => setSidebarOpen(false)}
                title="Thu gọn menu"
                className="p-1 rounded-lg text-outline hover:text-on-surface hover:bg-surface-container transition-colors motion-press"
              >
                <span className="material-symbols-outlined text-[18px]">menu_open</span>
              </button>
            </div>

            <WorkspaceSwitcher className="w-full" />
          </div>

          {/* Navigation Links */}
          <div className="px-space-sm">
            <div className="text-outline text-[11px] font-label-sm uppercase tracking-wider mb-space-xs font-semibold">
              Workspace
            </div>
            <nav className="flex flex-col gap-1">
              <button
                type="button"
                onClick={() => handleNavSelect('overview')}
                className={`w-full flex items-center gap-space-sm px-space-sm py-2 rounded transition-colors text-left ${activeNav === 'overview'
                    ? 'bg-surface-container-high text-on-surface font-medium shadow-2xs'
                    : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
                  }`}
              >
                <span className="material-symbols-outlined text-[18px]">space_dashboard</span>
                <span className="font-body-sm text-body-sm">{t('common:nav.overview', 'Overview')}</span>
              </button>

              <button
                type="button"
                onClick={() => handleNavSelect('projects')}
                className={`w-full flex items-center gap-space-sm px-space-sm py-2 rounded transition-colors text-left ${activeNav === 'projects'
                    ? 'bg-surface-container-high text-on-surface font-medium shadow-2xs'
                    : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
                  }`}
              >
                <span className="material-symbols-outlined text-[18px]">folder_copy</span>
                <span className="font-body-sm text-body-sm">{t('project:title', 'Dự án')}</span>
              </button>

              <button
                type="button"
                onClick={() => handleNavSelect('tasks')}
                className={`w-full flex items-center gap-space-sm px-space-sm py-2 rounded transition-colors text-left ${activeNav === 'tasks'
                    ? 'bg-surface-container-high text-on-surface font-medium shadow-2xs'
                    : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
                  }`}
              >
                <span className="material-symbols-outlined text-[18px]">check_circle</span>
                <span className="font-body-sm text-body-sm">{t('common:nav.tasks', 'Tasks')}</span>
              </button>

              <button
                type="button"
                onClick={() => handleNavSelect('board')}
                className={`w-full flex items-center gap-space-sm px-space-sm py-2 rounded transition-colors text-left ${activeNav === 'board'
                    ? 'bg-surface-container-high text-on-surface font-medium shadow-2xs'
                    : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
                  }`}
              >
                <span className="material-symbols-outlined text-[18px]">view_kanban</span>
                <span className="font-body-sm text-body-sm">{t('common:nav.kanban', 'Board')}</span>
              </button>

              <button
                type="button"
                onClick={() => setActiveNav('notes-and-chat')}
                className={`w-full flex items-center justify-between px-space-sm py-2 rounded text-left transition-colors ${
                  activeNav === 'notes-and-chat'
                    ? 'bg-primary/10 text-primary font-medium'
                    : 'text-on-surface-variant hover:bg-surface-container-high/60 hover:text-on-surface'
                }`}
              >
                <div className="flex items-center gap-space-sm">
                  <span className="material-symbols-outlined text-[18px]">chat_bubble_outline</span>
                  <span className="font-body-sm text-body-sm">{t('common:nav.notesAndChat', 'Notes & Chat')}</span>
                </div>
                <span className="text-[10px] px-1.5 py-0.5 rounded bg-primary/10 text-primary font-semibold">
                  Mới
                </span>
              </button>

              <button
                type="button"
                onClick={() => handleNavSelect('meetings')}
                className={`w-full flex items-center justify-between px-space-sm py-2 rounded text-left transition-colors motion-press ${
                  activeNav === 'meetings'
                    ? 'bg-primary/10 text-primary font-medium shadow-2xs'
                    : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
                }`}
              >
                <div className="flex items-center gap-space-sm">
                  <span className="material-symbols-outlined text-[18px]">video_chat</span>
                  <span className="font-body-sm text-body-sm">{t('common:nav.meetings', 'Cuộc họp')}</span>
                </div>
                <span className="text-[10px] px-1.5 py-0.5 rounded bg-primary/10 text-primary font-semibold">
                  Mới
                </span>
              </button>

              {isManager && (
                <>
                  <div className="my-2 border-t border-outline-variant/20" />
                  <Link
                    to="/workspace/settings"
                    onClick={() => {
                      if (window.innerWidth < 1024) setSidebarOpen(false);
                    }}
                    className="w-full flex items-center gap-space-sm px-space-sm py-2 rounded text-on-surface-variant hover:bg-surface-container hover:text-on-surface transition-colors text-left motion-press"
                  >
                    <span className="material-symbols-outlined text-[18px]">settings</span>
                    <span className="font-body-sm text-body-sm">{t('workspace:settings.title', 'Cài đặt Workspace')}</span>
                  </Link>
                </>
              )}
            </nav>
          </div>

        </div>

        {/* Sidebar Footer User Card */}
        <div className="relative">
          <div className="flex items-center justify-between p-2 rounded-xl bg-surface-container/60 border border-outline-variant/20 gap-2 overflow-hidden">
            <Link
              to="/profile"
              onClick={() => {
                if (window.innerWidth < 1024) setSidebarOpen(false);
              }}
              className="flex items-center gap-2 cursor-pointer hover:opacity-90 transition-opacity min-w-0 flex-1"
              title={t('auth:profile.title', 'Hồ sơ cá nhân')}
            >
              <div className="relative shrink-0">
                <div className="w-8 h-8 rounded-full overflow-hidden bg-surface-variant flex items-center justify-center text-secondary font-headline-sm text-headline-sm font-medium border border-outline-variant/30">
                  {currentUser?.avatarUrl ? (
                    <img
                      src={currentUser.avatarUrl}
                      alt={currentUser.fullName}
                      className="w-full h-full object-cover"
                    />
                  ) : currentUser ? (
                    currentUser.fullName
                      .split(' ')
                      .map((n) => n[0])
                      .join('')
                      .slice(0, 2)
                      .toUpperCase()
                  ) : (
                    <span className="material-symbols-outlined text-[18px]">person</span>
                  )}
                </div>
                <span
                  className={`absolute bottom-0 right-0 w-2.5 h-2.5 rounded-full ${currentUser ? 'bg-primary' : 'bg-outline-variant'
                    } ring-2 ring-surface-container-low`}
                />
              </div>
              <div className="flex flex-col text-left min-w-0 flex-1">
                <span className="font-body-sm text-body-sm text-on-surface leading-tight font-medium truncate">
                  {currentUser ? currentUser.fullName : t('common:user.guest', 'Khách vãng lai')}
                </span>
                <span className="font-label-sm text-label-sm text-outline truncate">
                  {currentUser ? currentUser.email : t('common:user.notLoggedIn', 'Chưa đăng nhập')}
                </span>
              </div>
            </Link>

            <div className="flex items-center gap-0.5 shrink-0">
              {isManager && (
                <Link
                  to="/workspace/settings"
                  title={t('workspace:settings.title', 'Cài đặt Không gian làm việc')}
                  className="text-outline hover:text-on-surface transition-colors p-1 rounded"
                >
                  <span className="material-symbols-outlined text-[18px]">settings</span>
                </Link>
              )}
              {currentUser ? (
                <button
                  type="button"
                  onClick={handleLogout}
                  title={t('common:nav.logout', 'Đăng xuất')}
                  className="text-outline hover:text-error transition-colors p-1 rounded"
                >
                  <span className="material-symbols-outlined text-[18px]">logout</span>
                </button>
              ) : (
                <Link
                  to="/login"
                  title={t('common:actions.login', 'Đăng nhập')}
                  className="text-outline hover:text-primary transition-colors p-1 rounded"
                >
                  <span className="material-symbols-outlined text-[18px]">login</span>
                </Link>
              )}
            </div>
          </div>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className={`flex flex-col min-h-screen transition-all duration-300 ease-in-out ${sidebarOpen ? 'lg:pl-64' : 'lg:pl-0'}`}>
        {/* Top Sticky Header */}
        <header className="sticky top-0 right-0 h-16 bg-surface/85 backdrop-blur-md z-30 flex items-center justify-between px-4 sm:px-space-lg lg:px-space-xl border-b border-outline-variant/20">
          <div className="flex items-center gap-space-md">
            {/* Toggle Sidebar Button */}
            <button
              type="button"
              aria-label={sidebarOpen ? "Thu gọn thanh bên" : "Mở rộng thanh bên"}
              title={sidebarOpen ? "Thu gọn thanh bên" : "Mở rộng thanh bên"}
              onClick={() => setSidebarOpen(!sidebarOpen)}
              className="p-1.5 rounded-lg text-on-surface-variant hover:text-on-surface hover:bg-surface-container transition-colors motion-press flex items-center justify-center"
            >
              <span className="material-symbols-outlined text-[22px]">
                {sidebarOpen ? 'menu_open' : 'menu'}
              </span>
            </button>

            {/* Breadcrumb Path */}
            <div className="hidden sm:flex items-center text-outline font-label-md text-label-md gap-1.5">
              {isManager ? (
                <Link
                  to="/workspace/settings"
                  title={t('workspace:settings.title', 'Cài đặt Không gian làm việc')}
                  className="hover:text-primary transition-colors font-medium flex items-center gap-1 group"
                >
                  <span>{activeWorkspace?.name || t('workspace:title', 'Không gian làm việc')}</span>
                  <span className="material-symbols-outlined text-[15px] opacity-60 group-hover:opacity-100">settings</span>
                </Link>
              ) : (
                <span className="text-on-surface font-medium">
                  {activeWorkspace?.name || t('workspace:title', 'Không gian làm việc')}
                </span>
              )}
              <span>/</span>
              <span className="text-on-surface font-medium capitalize">
                {activeNav === 'board'
                  ? t('common:nav.kanban', 'Bảng Kanban')
                  : activeNav === 'projects'
                  ? t('common:nav.projects', 'Dự án')
                  : activeNav === 'tasks'
                  ? t('common:nav.tasks', 'Nhiệm vụ')
                  : activeNav === 'overview'
                  ? t('common:nav.overview', 'Tổng quan')
                  : activeNav}
              </span>
            </div>

            {/* Search Input Bar */}
            <form onSubmit={handleSearchSubmit} className="relative flex items-center">
              <span className="material-symbols-outlined absolute left-3 text-outline text-[18px] pointer-events-none">
                search
              </span>
              <input
                ref={searchInputRef}
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder={t('common:actions.searchPlaceholder', 'Tìm kiếm tác vụ, tài liệu (Enter để lọc)...')}
                className="w-48 sm:w-72 md:w-80 h-9 pl-9 pr-3 bg-surface-container-low/70 rounded text-on-surface placeholder:text-outline font-body-sm text-body-sm focus:outline-none focus:bg-surface-container-high transition-colors border border-transparent focus:border-outline-variant/40"
              />
              {searchQuery && (
                <button
                  type="button"
                  onClick={() => setSearchQuery('')}
                  className="absolute right-2 text-outline hover:text-on-surface p-0.5"
                >
                  <span className="material-symbols-outlined text-[14px]">close</span>
                </button>
              )}
            </form>
          </div>

          {/* Right Header Actions & Login Navigation */}
          <div className="flex items-center gap-space-sm sm:gap-space-md">
            <LanguageSwitcher showLabel={false} />

            {/* New Task Button */}
            <button
              type="button"
              onClick={() => setIsQuickCreateTaskOpen(true)}
              title={t('task:actions.newTask', 'Tạo công việc mới')}
              className="flex items-center gap-1.5 h-8 px-3 bg-primary text-on-primary rounded font-label-md text-label-md hover:bg-primary-container transition-all motion-press shadow-2xs"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span className="hidden sm:inline">{t('task:actions.newTask', 'New Task')}</span>
            </button>

            {currentUser ? (
              <>
                {/* Settings Gear Button */}
                {isManager && (
                  <Link
                    to="/workspace/settings"
                    title={t('workspace:settings.title', 'Cài đặt Không gian làm việc')}
                    className="w-8 h-8 flex items-center justify-center rounded text-outline hover:text-on-surface hover:bg-surface-container transition-colors motion-press"
                  >
                    <span className="material-symbols-outlined text-[20px]">settings</span>
                  </Link>
                )}

                {/* Profile Avatar with Dropdown */}
                <div className="relative" ref={userMenuRef}>
                  <button
                    type="button"
                    onClick={() => setUserMenuOpen((prev) => !prev)}
                    className="w-8 h-8 rounded-full overflow-hidden ring-2 ring-outline-variant hover:ring-secondary transition-all flex items-center justify-center bg-surface-variant text-primary font-headline-sm text-[12px] font-semibold motion-press"
                  >
                    {currentUser.avatarUrl ? (
                      <img
                        src={currentUser.avatarUrl}
                        alt={currentUser.fullName}
                        className="w-full h-full object-cover"
                      />
                    ) : (
                      currentUser.fullName
                        .split(' ')
                        .map((n) => n[0])
                        .join('')
                        .slice(0, 2)
                        .toUpperCase()
                    )}
                  </button>

                  {/* User Dropdown Menu */}
                  {userMenuOpen && (
                    <div className="absolute right-0 mt-2 w-60 bg-surface-container-lowest rounded-xl shadow-lg border border-outline-variant/40 py-2 z-50 animate-fade-in-down">
                      <div className="px-4 py-2 border-b border-outline-variant/30 flex items-center gap-3">
                        <div className="w-10 h-10 rounded-full overflow-hidden bg-surface-variant flex items-center justify-center text-secondary font-medium shrink-0 border border-outline-variant/20">
                          {currentUser.avatarUrl ? (
                            <img
                              src={currentUser.avatarUrl}
                              alt={currentUser.fullName}
                              className="w-full h-full object-cover"
                            />
                          ) : (
                            currentUser.fullName
                              .split(' ')
                              .map((n) => n[0])
                              .join('')
                              .slice(0, 2)
                              .toUpperCase()
                          )}
                        </div>
                        <div className="min-w-0 flex-1">
                          <p className="font-body-sm font-medium text-on-surface truncate">
                            {currentUser.fullName}
                          </p>
                          <p className="font-label-sm text-outline truncate">
                            {currentUser.email}
                          </p>
                          <span className="inline-block mt-0.5 text-[10px] px-2 py-0.5 rounded bg-surface-container text-on-surface-variant font-medium">
                            {t('common:user.role', 'Vai trò: {{role}}', { role: currentUser.systemRole })}
                          </span>
                        </div>
                      </div>

                      <div className="py-1">
                        {/* FR-AUTH-07: Link đến trang hồ sơ cá nhân */}
                        <Link
                          to="/profile"
                          onClick={() => setUserMenuOpen(false)}
                          className="flex items-center gap-2 px-4 py-2 text-body-sm text-on-surface hover:bg-surface-container transition-colors"
                        >
                          <span className="material-symbols-outlined text-[18px] text-primary">manage_accounts</span>
                          <span>{t('common:user.profile', 'Hồ sơ cá nhân')}</span>
                        </Link>
                        {isManager && (
                          <Link
                            to="/workspace/settings"
                            onClick={() => setUserMenuOpen(false)}
                            className="flex items-center gap-2 px-4 py-2 text-body-sm text-on-surface hover:bg-surface-container transition-colors"
                          >
                            <span className="material-symbols-outlined text-[18px] text-primary">settings</span>
                            <span>{t('workspace:settings.title', 'Cài đặt Workspace')}</span>
                          </Link>
                        )}
                        <Link
                          to="/login"
                          onClick={() => setUserMenuOpen(false)}
                          className="flex items-center gap-2 px-4 py-2 text-body-sm text-on-surface hover:bg-surface-container transition-colors"
                        >
                          <span className="material-symbols-outlined text-[18px] text-primary">switch_account</span>
                          <span>{t('common:user.switchAccount', 'Chuyển tài khoản')}</span>
                        </Link>
                        <Link
                          to="/register"
                          onClick={() => setUserMenuOpen(false)}
                          className="flex items-center gap-2 px-4 py-2 text-body-sm text-on-surface hover:bg-surface-container transition-colors"
                        >
                          <span className="material-symbols-outlined text-[18px] text-secondary">person_add</span>
                          <span>{t('common:user.registerAnother', 'Đăng ký tài khoản khác')}</span>
                        </Link>
                        <Link
                          to="/forgot-password"
                          onClick={() => setUserMenuOpen(false)}
                          className="flex items-center gap-2 px-4 py-2 text-body-sm text-on-surface hover:bg-surface-container transition-colors"
                        >
                          <span className="material-symbols-outlined text-[18px] text-outline">lock_reset</span>
                          <span>{t('common:user.forgotPassword', 'Quên mật khẩu')}</span>
                        </Link>
                      </div>

                      <div className="border-t border-outline-variant/30 pt-1">
                        <button
                          type="button"
                          onClick={handleLogout}
                          className="w-full flex items-center gap-2 px-4 py-2 text-body-sm text-error hover:bg-surface-container text-left transition-colors"
                        >
                          <span className="material-symbols-outlined text-[18px]">logout</span>
                          <span>{t('common:nav.logout', 'Đăng xuất')}</span>
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              </>
            ) : (
              <div className="flex items-center gap-2">
                <Link
                  to="/register"
                  className="hidden sm:inline-flex items-center h-8 px-3 text-on-surface-variant hover:text-on-surface hover:bg-surface-container rounded font-label-md text-label-md transition-all motion-press"
                >
                  {t('common:actions.register', 'Đăng ký')}
                </Link>
                <Link
                  to="/login"
                  className="flex items-center gap-1.5 h-8 px-3.5 bg-primary text-on-primary hover:bg-primary-container rounded font-label-md text-label-md transition-all motion-press shadow-2xs"
                  title={t('common:user.loginToSystem', 'Đăng nhập vào hệ thống')}
                >
                  <span className="material-symbols-outlined text-[16px]">login</span>
                  <span>{t('common:actions.login', 'Đăng nhập')}</span>
                </Link>
              </div>
            )}
          </div>
        </header>

        {/* Workspace Body */}
        <main className="relative bg-background flex-1">
          <div className="w-full max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-3 sm:py-4">
            <div className="flex flex-col w-full">
              {/* Guest Welcome Banner if not logged in */}
              {!currentUser && (
                <div className="mb-space-md p-space-md rounded-xl bg-surface-container/60 border border-outline-variant/40 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-space-sm animate-fade-in-up">
                  <div className="flex items-center gap-space-sm">
                    <span className="material-symbols-outlined text-primary text-[20px]">
                      info
                    </span>
                    <span className="font-body-sm text-body-sm text-on-surface">
                      {t('workspace:guestBanner.message', 'Bạn đang trải nghiệm TnTask ở chế độ Khách. Hãy đăng nhập để lưu trữ dữ liệu an toàn trên hệ thống.')}
                    </span>
                  </div>
                  <div className="flex items-center gap-space-xs shrink-0">
                    <Link
                      to="/login"
                      className="px-3 py-1 bg-primary text-on-primary text-label-sm rounded hover:bg-primary-container transition-all motion-press"
                    >
                      {t('workspace:guestBanner.login', 'Đăng nhập ngay')}
                    </Link>
                    <Link
                      to="/register"
                      className="px-3 py-1 bg-surface-container-high text-on-surface text-label-sm rounded hover:bg-surface-container transition-all motion-press"
                    >
                      {t('workspace:guestBanner.register', 'Đăng ký tài khoản')}
                    </Link>
                  </div>
                </div>
              )}

              {/* Pending Invitations for Logged-in User */}
              {currentUser && <PendingInvitationsBanner />}

              {/* No Workspace Banner / Callout */}
              {currentUser && !isLoadingWorkspaces && workspaces.length === 0 && (
                <div className="mb-space-lg p-space-lg rounded-2xl bg-surface-container/70 border border-primary/20 flex flex-col md:flex-row items-start md:items-center justify-between gap-space-md animate-fade-in-up">
                  <div className="flex items-start gap-space-md">
                    <div className="w-10 h-10 rounded-xl bg-primary/10 text-primary flex items-center justify-center shrink-0">
                      <span className="material-symbols-outlined text-[24px]">domain_add</span>
                    </div>
                    <div>
                      <h3 className="font-headline-sm text-headline-sm text-on-surface font-medium">
                        {t('workspace:empty.title', 'Bắt đầu với Không gian làm việc')}
                      </h3>
                      <p className="font-body-sm text-body-sm text-on-surface-variant mt-1">
                        {t('workspace:empty.description', 'Bạn chưa thuộc không gian làm việc nào. Hãy tạo mới để tổ chức các dự án và mời đồng đội cùng làm việc.')}
                      </p>
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => setIsCreateWsModalOpen(true)}
                    className="inline-flex items-center gap-2 px-4 py-2 bg-primary text-on-primary font-label-md text-label-md rounded-xl hover:bg-primary-container transition-all motion-press shrink-0 shadow-2xs"
                  >
                    <span className="material-symbols-outlined text-[18px]">add</span>
                    <span>{t('workspace:createModal.title', 'Tạo không gian làm việc')}</span>
                  </button>
                </div>
              )}

              {activeNav === 'projects' ? (
                selectedProjectId ? (
                  <ProjectDetailPage
                    projectId={selectedProjectId}
                    workspaceId={activeWorkspace?.id || ''}
                    isWorkspaceOwner={isOwner}
                    onBack={() => setSelectedProjectId(null)}
                    onProjectDeleted={() => setSelectedProjectId(null)}
                  />
                ) : (
                  <ProjectListPage
                    workspaceId={activeWorkspace?.id || ''}
                    isManager={isManager}
                    onCreateWorkspace={() => setIsCreateWsModalOpen(true)}
                    onSelectProject={(id) => {
                      setSelectedProjectId(id);
                      localStorage.setItem('tntask_last_selected_project', id);
                      if (activeWorkspace?.id) {
                        localStorage.setItem(`tntask_last_project_${activeWorkspace.id}`, id);
                      }
                    }}
                  />
                )
              ) : activeNav === 'tasks' ? (
                <WorkspaceTaskPage
                  workspaceId={activeWorkspace?.id || ''}
                  isWorkspaceOwner={isOwner}
                  currentUserId={currentUser?.id}
                  initialProjectId={selectedProjectId || undefined}
                  onGoToProjects={() => {
                    handleNavSelect('projects');
                  }}
                />
              ) : activeNav === 'board' ? (
                <WorkspaceKanbanPage
                  workspaceId={activeWorkspace?.id || ''}
                  isWorkspaceOwner={isOwner}
                  currentUserId={currentUser?.id}
                  initialProjectId={selectedProjectId || undefined}
                  onGoToProjects={() => {
                    handleNavSelect('projects');
                  }}
                />
              ) : activeNav === 'notes-and-chat' ? (
                <WorkspaceChatHub
                  workspaceId={activeWorkspace?.id || ''}
                  selectedProjectId={selectedProjectId}
                  onSelectProject={(id) => setSelectedProjectId(id)}
                />
              ) : activeNav === 'meetings' ? (
                <WorkspaceMeetingHub
                  workspaceId={activeWorkspace?.id || ''}
                  currentUserId={currentUser?.id}
                  onSelectProject={(id) => setSelectedProjectId(id)}
                />
              ) : (
                <>
                  {/* Under Construction Hero Container */}
                  <div className="flex flex-col items-center justify-center py-12 md:py-20 px-4 text-center max-w-4xl mx-auto animate-fade-in-up">
                    {/* Pulsing Badge */}
                    <div className="inline-flex items-center gap-2 px-4 py-1.5 rounded-full bg-amber-500/10 border border-amber-500/30 text-amber-700 dark:text-amber-300 font-label-sm text-label-sm uppercase tracking-wider font-semibold mb-6 shadow-2xs">
                      <span className="material-symbols-outlined text-[18px]">engineering</span>
                      <span>HỆ THỐNG ĐANG PHÁT TRIỂN</span>
                    </div>

                    {/* Big Heading */}
                    <h1 className="text-4xl sm:text-6xl font-bold tracking-tight text-primary leading-tight font-sans">
                      ĐANG XỬ LÝ TÍNH NĂNG
                    </h1>

                    <h2 className="text-xl sm:text-2xl text-on-surface-variant font-medium mt-3">
                      Dashboard Thống Kê & Tổng Quan Tiến Độ
                    </h2>

                    <p className="font-body-lg text-body-lg text-outline max-w-2xl mt-4 leading-relaxed font-light">
                      Phân hệ tổng quan dữ liệu KPI và biểu đồ báo cáo thời gian thực đang được xây dựng hoàn thiện. 
                      Hiện tại, các phân hệ quản lý cốt lõi đã sẵn sàng 100% để bạn làm việc:
                    </p>

                    {/* Quick Access Action Cards */}
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 w-full mt-10 text-left">
                      {/* Project Card */}
                      <button
                        type="button"
                        onClick={() => {
                          handleNavSelect('projects');
                        }}
                        className="p-6 rounded-2xl bg-surface-container-low/70 hover:bg-surface-container border border-outline-variant/30 hover:border-primary/40 transition-all motion-card group flex flex-col justify-between shadow-2xs"
                      >
                        <div>
                          <div className="w-12 h-12 rounded-xl bg-primary/10 text-primary flex items-center justify-center mb-4 group-hover:scale-105 transition-transform">
                            <span className="material-symbols-outlined text-[28px]">folder_copy</span>
                          </div>
                          <h3 className="text-lg font-bold text-on-surface group-hover:text-primary transition-colors flex items-center gap-1.5">
                            Quản lý Dự án
                            <span className="material-symbols-outlined text-[18px] opacity-0 group-hover:opacity-100 transition-opacity">arrow_forward</span>
                          </h3>
                          <p className="text-xs text-on-surface-variant mt-1.5 leading-relaxed">
                            Xem danh sách dự án, cấu hình Sprint, theo dõi tiến độ hoàn thành và phân quyền thành viên dự án.
                          </p>
                        </div>
                        <div className="mt-4 pt-3 border-t border-outline-variant/20 flex items-center gap-2 text-xs text-primary font-medium">
                          <span>Mở danh sách Dự án</span>
                          <span className="material-symbols-outlined text-[14px]">east</span>
                        </div>
                      </button>

                      {/* Task Card */}
                      <button
                        type="button"
                        onClick={() => {
                          handleNavSelect('tasks');
                        }}
                        className="p-6 rounded-2xl bg-surface-container-low/70 hover:bg-surface-container border border-outline-variant/30 hover:border-primary/40 transition-all motion-card group flex flex-col justify-between shadow-2xs"
                      >
                        <div>
                          <div className="w-12 h-12 rounded-xl bg-secondary-container/40 text-on-secondary-container flex items-center justify-center mb-4 group-hover:scale-105 transition-transform">
                            <span className="material-symbols-outlined text-[28px]">check_circle</span>
                          </div>
                          <h3 className="text-lg font-bold text-on-surface group-hover:text-primary transition-colors flex items-center gap-1.5">
                            Quản lý Công việc
                            <span className="material-symbols-outlined text-[18px] opacity-0 group-hover:opacity-100 transition-opacity">arrow_forward</span>
                          </h3>
                          <p className="text-xs text-on-surface-variant mt-1.5 leading-relaxed">
                            Xem toàn bộ Task theo từng dự án, lọc trạng thái, tạo mới công việc và cập nhật tiến độ công việc thật.
                          </p>
                        </div>
                        <div className="mt-4 pt-3 border-t border-outline-variant/20 flex items-center gap-2 text-primary font-medium text-xs">
                          <span>Mở danh sách Công việc</span>
                          <span className="material-symbols-outlined text-[14px]">east</span>
                        </div>
                      </button>
                    </div>

                    {/* Upcoming Features Preview Box */}
                    <div className="w-full mt-10 p-6 rounded-2xl bg-surface-container-lowest/70 border border-outline-variant/30 text-left">
                      <div className="flex items-center gap-2 mb-3">
                        <span className="material-symbols-outlined text-secondary text-[20px]">auto_awesome</span>
                        <h4 className="text-sm font-semibold text-on-surface">
                          Kế hoạch cập nhật tính năng Dashboard sắp tới:
                        </h4>
                      </div>
                      <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-xs text-outline">
                        <div className="p-3 rounded-xl bg-surface-container-low/40 border border-outline-variant/20">
                          <span className="font-semibold text-on-surface block mb-1">📊 Thống kê KPI tự động</span>
                          Tổng hợp số lượng Task Todo, In Progress, Done theo thời gian thực từ dữ liệu cơ sở dữ liệu.
                        </div>
                        <div className="p-3 rounded-xl bg-surface-container-low/40 border border-outline-variant/20">
                          <span className="font-semibold text-on-surface block mb-1">📈 Biểu đồ Sprint Burndown</span>
                          Trực quan hóa khối lượng công việc hoàn thành và dự báo thời gian về đích của Sprint.
                        </div>
                        <div className="p-3 rounded-xl bg-surface-container-low/40 border border-outline-variant/20">
                          <span className="font-semibold text-on-surface block mb-1">🤖 AI Insights & Tóm tắt</span>
                          Trích xuất điểm nghẽn, cảnh báo rủi ro tiến độ và gợi ý hành động quan trọng trong ngày.
                        </div>
                      </div>
                    </div>
                  </div>
                </>
              )}
            </div>
          </div>
        </main>
      </div>

      {/* Create Workspace Modal */}
      <CreateWorkspaceModal
        isOpen={isCreateWsModalOpen}
        onClose={() => setIsCreateWsModalOpen(false)}
      />

      {/* Quick Create Task Modal */}
      <WorkspaceQuickCreateTaskModal
        isOpen={isQuickCreateTaskOpen}
        onClose={() => setIsQuickCreateTaskOpen(false)}
        workspaceId={activeWorkspace?.id || ''}
        currentUserId={currentUser?.id}
        onTaskCreated={() => {
          handleNavSelect('tasks');
        }}
      />

      {/* Floating Quick Chat Widget (góc dưới bên phải - hoạt động độc lập không làm nhảy trang) */}
      {currentUser && activeWorkspace && activeNav !== 'notes-and-chat' && (
        <QuickChatFloatingWidget
          workspaceId={activeWorkspace.id}
          onOpenFullChat={(id) => {
            if (id) setSelectedProjectId(id);
            handleNavSelect('notes-and-chat');
          }}
        />
      )}
    </div>
  );
};
