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
import { BentoPulseDashboard } from './bento/BentoPulseDashboard';
import { CommandPaletteModal } from './CommandPaletteModal';
import { CreateProjectModal } from '@/features/project/components/CreateProjectModal';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectSummary } from '@/features/project/types';
import { useWebSocket } from '@/shared/hooks/useWebSocket';
import { AutumnLeafLogo } from '@/shared/components/AutumnLeafLogo';
import { NotificationBell } from '@/features/notification';


export const HomePage: React.FC = () => {
  const { t } = useTranslation(['workspace', 'common', 'task', 'project']);
  const navigate = useNavigate();
  const {
    activeWorkspace,
    workspaces,
    isLoading: isLoadingWorkspaces,
    isManager,
    isOwner,
    refreshWorkspaces,
  } = useWorkspace();

  const [isCreateWsModalOpen, setIsCreateWsModalOpen] = useState(false);
  const [isQuickCreateTaskOpen, setIsQuickCreateTaskOpen] = useState(false);
  const [isCreateProjectModalOpen, setIsCreateProjectModalOpen] = useState(false);
  const [isCommandPaletteOpen, setIsCommandPaletteOpen] = useState(false);

  const [activeNav, setActiveNav] = useState<
    'overview' | 'projects' | 'tasks' | 'board' | 'notes-and-chat' | 'meetings'
  >('overview');
  const [selectedProjectId, setSelectedProjectId] = useState<string | null>(null);
  const [workspaceProjects, setWorkspaceProjects] = useState<ProjectSummary[]>([]);

  // Activity Rail state: true = slim 68px rail, false = expanded 240px sidebar
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    return localStorage.getItem('tntask_sidebar_collapsed') === 'true';
  });
  const [mobileDrawerOpen, setMobileDrawerOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [currentUser, setCurrentUser] = useState<UserResponse | null>(() => authApi.getStoredUser());

  const { isConnected: isWsConnected } = useWebSocket();
  const userMenuRef = useRef<HTMLDivElement>(null);

  // Ensure clean light theme (Espresso dark mode removed per user request)
  useEffect(() => {
    document.documentElement.classList.remove('dark');
    localStorage.removeItem('tntask_theme');
  }, []);

  const handleNotificationNavigate = (resourceType: string, resourceId?: string | null) => {
    switch (resourceType) {
      case 'TASK':
        setActiveNav('tasks');
        break;
      case 'CHAT_MESSAGE':
        setActiveNav('notes-and-chat');
        break;
      case 'MEETING':
        setActiveNav('meetings');
        break;
      case 'PROJECT':
        if (resourceId) {
          setSelectedProjectId(resourceId);
          setActiveNav('projects');
        }
        break;
      // #45: lời mời / thông báo cấp workspace mở trang tổng quan (có PendingInvitationsBanner)
      case 'WORKSPACE':
      case 'WORKSPACE_INVITATION':
        setActiveNav('overview');
        break;
      default:
        break;
    }
  };

  const toggleSidebarCollapse = () => {
    const next = !sidebarCollapsed;
    setSidebarCollapsed(next);
    localStorage.setItem('tntask_sidebar_collapsed', String(next));
  };

  // Refresh user and workspaces
  useEffect(() => {
    if (authApi.isAuthenticated()) {
      refreshWorkspaces();
      authApi
        .getCurrentUser()
        .then((user) => setCurrentUser(user))
        .catch(() => {
          authApi.clearAuthSession();
          setCurrentUser(null);
        });
    }
  }, [refreshWorkspaces]);

  // Load projects of active workspace
  useEffect(() => {
    if (activeWorkspace?.id) {
      projectApi
        .getWorkspaceProjects(activeWorkspace.id, 'ACTIVE')
        .then((data) => {
          setWorkspaceProjects(data);
          // auto-select last project or first project if not selected
          if (!selectedProjectId && data.length > 0) {
            const last =
              localStorage.getItem(`tntask_last_project_${activeWorkspace.id}`) ||
              localStorage.getItem('tntask_last_selected_project') ||
              data[0].id;
            const matched = data.find((p) => p.id === last);
            setSelectedProjectId(matched ? matched.id : data[0].id);
          }
        })
        .catch((err) => console.error('Error fetching workspace projects:', err));
    } else {
      setWorkspaceProjects([]);
      setSelectedProjectId(null);
    }
  }, [activeWorkspace?.id]);

  const handleLogout = () => {
    authApi.clearAuthSession();
    setCurrentUser(null);
    setUserMenuOpen(false);
    navigate('/login');
  };

  // Close user menu on outside click
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (userMenuRef.current && !userMenuRef.current.contains(event.target as Node)) {
        setUserMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  // Global Command Palette shortcut ⌘K / Ctrl+K
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setIsCommandPaletteOpen((prev) => !prev);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, []);

  const handleNavSelect = (
    nav: 'overview' | 'projects' | 'tasks' | 'board' | 'notes-and-chat' | 'meetings'
  ) => {
    setActiveNav(nav);
    if (nav === 'projects') {
      setSelectedProjectId(null);
    }
    if (window.innerWidth < 1024) {
      setMobileDrawerOpen(false);
    }
  };

  const navItems = [
    {
      id: 'overview' as const,
      icon: 'dashboard',
      label: t('common:nav.overview', 'Tổng quan'),
      badge: null,
    },
    {
      id: 'board' as const,
      icon: 'view_kanban',
      label: t('common:nav.kanban', 'Bảng Kanban'),
      badge: null,
    },
    {
      id: 'tasks' as const,
      icon: 'checklist',
      label: t('common:nav.tasks', 'Công việc'),
      badge: null,
    },
    {
      id: 'projects' as const,
      icon: 'folder_copy',
      label: t('project:title', 'Dự án & Sprints'),
      badge: null,
    },
    {
      id: 'notes-and-chat' as const,
      icon: 'chat_bubble',
      label: t('common:nav.notesAndChat', 'Trao đổi Nhóm'),
      badge: 'Live',
    },
    {
      id: 'meetings' as const,
      icon: 'video_chat',
      label: t('common:nav.meetings', 'Họp & AI Signals'),
      badge: 'AI',
    },
  ];

  return (
    <div className="bg-canvas font-sans text-on-surface min-h-screen antialiased selection:bg-secondary-container selection:text-on-secondary-container flex">
      {/* Mobile Backdrop */}
      {mobileDrawerOpen && (
        <div
          className="fixed inset-0 bg-inverse-surface/40 z-40 lg:hidden backdrop-blur-xs transition-opacity"
          onClick={() => setMobileDrawerOpen(false)}
        />
      )}

      {/* Modern App Shell: Activity Rail */}
      <aside
        className={`fixed left-0 top-0 h-full z-50 flex flex-col justify-between py-3 bg-surface-card border-r border-crisp transition-all duration-300 ease-out ${
          sidebarCollapsed ? 'lg:w-[68px]' : 'lg:w-60'
        } ${mobileDrawerOpen ? 'translate-x-0 w-64 shadow-2xl' : '-translate-x-full lg:translate-x-0'}`}
      >
        {/* Top: Logo & Workspace Switcher */}
        <div className="flex flex-col gap-3 px-3">
          <div className="flex items-center justify-between min-h-[40px]">
            <Link
              to="/"
              className={`flex items-center gap-2.5 group transition-opacity hover:opacity-90 ${
                sidebarCollapsed ? 'justify-center w-full' : ''
              }`}
            >
              <div className="w-9 h-9 rounded-xl bg-surface-container flex items-center justify-center text-primary shadow-2xs border border-outline-variant/40 transition-transform group-hover:scale-105 shrink-0">
                <AutumnLeafLogo className="w-5 h-5 drop-shadow-xs" />
              </div>
              {!sidebarCollapsed && (
                <div className="flex flex-col min-w-0">
                  <span
                    style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                    className="text-lg font-bold tracking-normal text-primary leading-tight"
                  >
                    TnTask
                  </span>
                  <span className="text-[9px] uppercase tracking-widest text-secondary font-medium">
                    Workspace
                  </span>
                </div>
              )}
            </Link>

            {!sidebarCollapsed && (
              <button
                type="button"
                onClick={toggleSidebarCollapse}
                title={t('workspace:collapseMenu', 'Thu gọn thanh điều hướng')}
                className="hidden lg:flex p-1 rounded-lg text-outline hover:text-on-surface hover:bg-surface-hover transition-colors"
              >
                <span className="material-symbols-outlined text-[18px]">menu_open</span>
              </button>
            )}
          </div>

          {/* Workspace Switcher */}
          {!sidebarCollapsed ? (
            <WorkspaceSwitcher className="w-full" />
          ) : (
            <div className="flex justify-center" title={activeWorkspace?.name || 'Workspace'}>
              <div className="w-9 h-9 rounded-xl bg-surface-hover border border-crisp flex items-center justify-center text-xs font-bold text-primary cursor-pointer hover:border-primary/50 transition-colors">
                {activeWorkspace?.name ? activeWorkspace.name.slice(0, 2).toUpperCase() : 'WS'}
              </div>
            </div>
          )}

          {/* Navigation Links */}
          <nav className="mt-3 flex flex-col gap-1">
            {navItems.map((item) => {
              const isActive = activeNav === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => handleNavSelect(item.id)}
                  title={sidebarCollapsed ? item.label : undefined}
                  className={`relative flex items-center gap-3 px-3 py-2.5 rounded-xl transition-all text-left group ${
                    sidebarCollapsed ? 'justify-center px-0' : ''
                  } ${
                    isActive
                      ? 'bg-primary/10 text-primary font-semibold shadow-2xs'
                      : 'text-on-surface-variant hover:bg-surface-hover hover:text-on-surface'
                  }`}
                >
                  {/* Left Active Pill Indicator */}
                  {isActive && (
                    <span className="absolute left-0 top-1.5 bottom-1.5 w-1 bg-primary rounded-r-full" />
                  )}

                  <span
                    className={`material-symbols-outlined text-[20px] transition-transform group-hover:scale-110 ${
                      isActive ? 'text-primary' : 'text-outline group-hover:text-on-surface'
                    }`}
                  >
                    {item.icon}
                  </span>

                  {!sidebarCollapsed && (
                    <span className="text-xs truncate flex-1 font-medium">{item.label}</span>
                  )}

                  {!sidebarCollapsed && item.badge && (
                    <span className="text-[10px] font-mono px-1.5 py-0.2 rounded font-semibold bg-primary/10 text-primary">
                      {item.badge}
                    </span>
                  )}
                </button>
              );
            })}
          </nav>
        </div>

        {/* Bottom Rail: Settings, Theme, STOMP Indicator & User Profile */}
        <div className="px-3 flex flex-col gap-2 pt-3 border-t border-crisp">
          {/* Quick collapse button in slim mode */}
          {sidebarCollapsed && (
            <button
              type="button"
              onClick={toggleSidebarCollapse}
              title={t('workspace:expandMenu', 'Mở rộng thanh điều hướng')}
              className="hidden lg:flex w-full justify-center p-2 rounded-xl text-outline hover:text-on-surface hover:bg-surface-hover transition-colors"
            >
              <span className="material-symbols-outlined text-[20px]">chevron_right</span>
            </button>
          )}

          {/* STOMP WebSocket Connection Status */}
          <div
            className={`flex items-center gap-2 px-2 py-1.5 rounded-lg text-xs font-mono ${
              sidebarCollapsed ? 'justify-center' : ''
            }`}
            title={
              isWsConnected
                ? t('workspace:liveSyncActive', 'Live Sync Active')
                : t('workspace:liveSyncConnecting', 'Connecting...')
            }
          >
            <span
              className={`w-2 h-2 rounded-full shrink-0 ${
                isWsConnected ? 'bg-emerald-500 animate-pulse' : 'bg-amber-500'
              }`}
            />
            {!sidebarCollapsed && (
              <span className="text-[11px] text-outline truncate">
                {isWsConnected
                  ? t('workspace:liveSyncActive', 'Live Sync Active')
                  : t('workspace:liveSyncConnecting', 'Connecting...')}
              </span>
            )}
          </div>

          {/* User Profile Mini Bar */}
          <Link
            to="/profile"
            className={`flex items-center gap-2.5 p-1.5 rounded-xl hover:bg-surface-hover transition-all min-w-0 ${
              sidebarCollapsed ? 'justify-center' : ''
            }`}
            title={currentUser ? currentUser.fullName : t('workspace:myProfile', 'Hồ sơ người dùng')}
          >
            <div className="w-8 h-8 rounded-full bg-surface-container flex items-center justify-center font-bold text-xs text-primary shrink-0 border border-crisp overflow-hidden">
              {currentUser?.avatarUrl ? (
                <img
                  src={currentUser.avatarUrl}
                  alt={currentUser.fullName}
                  className="w-full h-full object-cover"
                />
              ) : currentUser ? (
                currentUser.fullName.slice(0, 2).toUpperCase()
              ) : (
                <span className="material-symbols-outlined text-[18px]">person</span>
              )}
            </div>

            {!sidebarCollapsed && (
              <div className="min-w-0 flex-1 text-left">
                <div className="text-xs font-medium text-on-surface truncate">
                  {currentUser ? currentUser.fullName : t('common:user.guest', 'Khách vãng lai')}
                </div>
                <div className="text-[10px] font-mono text-outline truncate">
                  {currentUser ? currentUser.email : t('common:user.notLoggedIn', 'Chưa đăng nhập')}
                </div>
              </div>
            )}
          </Link>
        </div>
      </aside>

      {/* Main Workstation View Area */}
      <div
        className={`flex-1 flex flex-col min-h-screen transition-all duration-300 ease-out ${
          sidebarCollapsed ? 'lg:pl-[68px]' : 'lg:pl-60'
        }`}
      >
        {/* Modern Sticky Top Command Bar */}
        <header className="sticky top-0 right-0 h-14 bg-surface-card/90 backdrop-blur-md z-30 flex items-center justify-between px-4 sm:px-6 border-b border-crisp">
          {/* Left: Mobile Drawer Trigger + Logo + Breadcrumb + Project Switcher */}
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setMobileDrawerOpen(true)}
              className="lg:hidden p-1.5 rounded-lg text-outline hover:text-on-surface hover:bg-surface-hover"
            >
              <span className="material-symbols-outlined text-[20px]">menu</span>
            </button>

            <Link to="/" className="lg:hidden flex items-center shrink-0" title="TnTask">
              <div className="w-8 h-8 rounded-lg bg-surface-container flex items-center justify-center text-primary shadow-2xs border border-outline-variant/40">
                <AutumnLeafLogo className="w-4 h-4 drop-shadow-xs" />
              </div>
            </Link>

            {/* Breadcrumb path */}
            <div className="flex items-center gap-1.5 text-xs text-outline font-medium truncate">
              <span className="text-on-surface font-semibold truncate max-w-[120px] sm:max-w-none">
                {activeWorkspace?.name || 'Workspace'}
              </span>
              <span>/</span>

              {/* Project Quick Selector Dropdown */}
              {workspaceProjects.length > 0 ? (
                <select
                  value={selectedProjectId || ''}
                  onChange={(e) => {
                    const id = e.target.value;
                    setSelectedProjectId(id);
                    localStorage.setItem('tntask_last_selected_project', id);
                    if (activeWorkspace?.id) {
                      localStorage.setItem(`tntask_last_project_${activeWorkspace.id}`, id);
                    }
                  }}
                  className="bg-transparent text-primary font-semibold text-xs py-0.5 px-1 rounded hover:bg-surface-hover focus:outline-none cursor-pointer max-w-[140px] sm:max-w-[180px] truncate"
                >
                  {workspaceProjects.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.name}
                    </option>
                  ))}
                </select>
              ) : (
                <span className="text-outline">{t('workspace:noProjects', 'Chưa có dự án')}</span>
              )}

              <span>/</span>
              <span className="text-on-surface font-semibold capitalize hidden sm:inline">
                {navItems.find((n) => n.id === activeNav)?.label || activeNav}
              </span>
            </div>
          </div>

          {/* Center: Command Palette Trigger (⌘K) */}
          <div className="flex-1 max-w-md mx-4 hidden md:flex justify-center">
            <button
              type="button"
              onClick={() => setIsCommandPaletteOpen(true)}
              className="w-full flex items-center justify-between gap-3 px-3.5 py-1.5 rounded-xl bg-surface-hover/80 hover:bg-surface-hover border border-crisp text-xs text-outline transition-all group"
            >
              <div className="flex items-center gap-2">
                <span className="material-symbols-outlined text-[16px] text-primary group-hover:scale-110 transition-transform">
                  search
                </span>
                <span className="truncate">{t('workspace:searchPrompt', 'Tìm kiếm tác vụ hoặc gõ lệnh...')}</span>
              </div>
              <kbd className="px-1.5 py-0.5 rounded text-[10px] font-mono bg-surface-card border border-crisp text-outline shadow-2xs">
                ⌘K
              </kbd>
            </button>
          </div>

          {/* Right: Quick Action, Language, User Dropdown */}
          <div className="flex items-center gap-2.5 shrink-0">
            {/* Quick Create Task Action */}
            <button
              type="button"
              onClick={() => setIsQuickCreateTaskOpen(true)}
              className="inline-flex items-center gap-1.5 h-8 px-3 rounded-xl bg-primary text-on-primary font-medium text-xs hover:bg-primary/90 transition-all motion-press shadow-2xs"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span className="hidden sm:inline">{t('workspace:newTaskAction', 'Việc mới')}</span>
            </button>

            {/* Real-time Notification Bell (SRS Mục 3.10) */}
            <NotificationBell onNavigate={handleNotificationNavigate} />

            <LanguageSwitcher showLabel={false} />

            {/* Profile Dropdown */}
            {currentUser ? (
              <div className="relative" ref={userMenuRef}>
                <button
                  type="button"
                  onClick={() => setUserMenuOpen((prev) => !prev)}
                  className="w-8 h-8 rounded-full bg-surface-container flex items-center justify-center font-bold text-xs text-primary border border-crisp overflow-hidden hover:ring-2 hover:ring-primary/30 transition-all"
                >
                  {currentUser.avatarUrl ? (
                    <img
                      src={currentUser.avatarUrl}
                      alt={currentUser.fullName}
                      className="w-full h-full object-cover"
                    />
                  ) : (
                    currentUser.fullName.slice(0, 2).toUpperCase()
                  )}
                </button>

                {userMenuOpen && (
                  <div className="absolute right-0 mt-2 w-56 bg-surface-card rounded-2xl shadow-xl border border-crisp py-2 z-50 animate-scale-in">
                    <div className="px-4 py-2 border-b border-crisp">
                      <p className="text-xs font-semibold text-on-surface truncate">
                        {currentUser.fullName}
                      </p>
                      <p className="text-[11px] font-mono text-outline truncate">{currentUser.email}</p>
                    </div>

                    <div className="py-1">
                      <Link
                        to="/profile"
                        onClick={() => setUserMenuOpen(false)}
                        className="flex items-center gap-2 px-4 py-2 text-xs text-on-surface hover:bg-surface-hover transition-colors"
                      >
                        <span className="material-symbols-outlined text-[16px] text-primary">
                          manage_accounts
                        </span>
                        <span>{t('workspace:myProfile', 'Hồ sơ cá nhân')}</span>
                      </Link>

                      {isManager && (
                        <Link
                          to="/workspace/settings"
                          onClick={() => setUserMenuOpen(false)}
                          className="flex items-center gap-2 px-4 py-2 text-xs text-on-surface hover:bg-surface-hover transition-colors"
                        >
                          <span className="material-symbols-outlined text-[16px] text-primary">
                            settings
                          </span>
                          <span>{t('workspace:workspaceSettings', 'Cài đặt Workspace')}</span>
                        </Link>
                      )}

                      {currentUser?.systemRole === 'SYSTEM_ADMIN' && (
                        <Link
                          to="/admin"
                          onClick={() => setUserMenuOpen(false)}
                          className="flex items-center gap-2 px-4 py-2 text-xs text-rose-700 bg-rose-500/5 hover:bg-rose-500/10 font-semibold transition-colors"
                        >
                          <span className="material-symbols-outlined text-[16px] text-rose-600">
                            shield_person
                          </span>
                          <span>Quản trị hệ thống</span>
                        </Link>
                      )}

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
            ) : (
              <div className="flex items-center gap-2">
                <Link
                  to="/login"
                  className="px-3 py-1.5 rounded-xl bg-primary text-on-primary text-xs font-medium hover:bg-primary/90 transition-all"
                >
                  {t('common:actions.login', 'Đăng nhập')}
                </Link>
              </div>
            )}
          </div>
        </header>

        {/* Main Workstation Canvas */}
        <main className="flex-1 w-full max-w-[1520px] mx-auto px-4 sm:px-6 lg:px-8 py-5">
          {/* Guest Warning Banner if not logged in */}
          {!currentUser && (
            <div className="mb-4 p-3.5 rounded-2xl bg-amber-500/10 border border-amber-500/20 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 animate-fade-in-up">
              <div className="flex items-center gap-2 text-xs text-amber-900">
                <span className="material-symbols-outlined text-[18px] text-amber-600">info</span>
                <span>
                  {t(
                    'workspace:guestBanner.message',
                    'Bạn đang trải nghiệm TnTask ở chế độ Khách. Hãy đăng nhập để lưu trữ dữ liệu an toàn trên hệ thống.'
                  )}
                </span>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <Link
                  to="/login"
                  className="px-3 py-1 bg-primary text-on-primary text-xs font-medium rounded-xl hover:bg-primary/90 transition-all"
                >
                  {t('workspace:guestBanner.login', 'Đăng nhập ngay')}
                </Link>
                <Link
                  to="/register"
                  className="px-3 py-1 bg-surface-card text-on-surface text-xs font-medium rounded-xl border border-crisp hover:bg-surface-hover transition-all"
                >
                  {t('workspace:guestBanner.register', 'Đăng ký tài khoản')}
                </Link>
              </div>
            </div>
          )}

          {/* Pending Invitations Banner */}
          {currentUser && <PendingInvitationsBanner />}

          {/* No Workspace Callout */}
          {currentUser && !isLoadingWorkspaces && workspaces.length === 0 && (
            <div className="mb-6 p-6 rounded-2xl bento-card flex flex-col md:flex-row items-start md:items-center justify-between gap-4">
              <div className="flex items-start gap-4">
                <div className="w-12 h-12 rounded-2xl bg-primary/10 text-primary flex items-center justify-center shrink-0">
                  <span className="material-symbols-outlined text-[24px]">domain_add</span>
                </div>
                <div>
                  <h3 className="text-base font-bold text-on-surface">
                    {t('workspace:empty.title', 'Bắt đầu với Không gian làm việc')}
                  </h3>
                  <p className="text-xs text-outline mt-1 leading-relaxed">
                    {t(
                      'workspace:empty.description',
                      'Bạn chưa thuộc không gian làm việc nào. Hãy tạo mới để tổ chức các dự án và mời đồng đội cùng làm việc.'
                    )}
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setIsCreateWsModalOpen(true)}
                className="inline-flex items-center gap-2 px-4 py-2 bg-primary text-on-primary text-xs font-semibold rounded-xl hover:bg-primary/90 transition-all shadow-2xs shrink-0"
              >
                <span className="material-symbols-outlined text-[16px]">add</span>
                <span>{t('workspace:empty.createButton', 'Tạo Không gian làm việc')}</span>
              </button>
            </div>
          )}

          {/* Tab Views */}
          {activeNav === 'overview' ? (
            <BentoPulseDashboard
              workspaceId={activeWorkspace?.id || ''}
              projects={workspaceProjects}
              selectedProjectId={selectedProjectId}
              currentUserId={currentUser?.id}
              onSelectProject={(id) => {
                setSelectedProjectId(id);
                localStorage.setItem('tntask_last_selected_project', id);
                if (activeWorkspace?.id) {
                  localStorage.setItem(`tntask_last_project_${activeWorkspace.id}`, id);
                }
              }}
              onNavigateTab={(nav) => handleNavSelect(nav)}
              onOpenCreateTask={() => setIsQuickCreateTaskOpen(true)}
              onOpenCreateProject={() => setIsCreateProjectModalOpen(true)}
            />
          ) : activeNav === 'projects' ? (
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
              onGoToProjects={() => handleNavSelect('projects')}
            />
          ) : activeNav === 'board' ? (
            <WorkspaceKanbanPage
              workspaceId={activeWorkspace?.id || ''}
              isWorkspaceOwner={isOwner}
              currentUserId={currentUser?.id}
              initialProjectId={selectedProjectId || undefined}
              onGoToProjects={() => handleNavSelect('projects')}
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
          ) : null}
        </main>
      </div>

      {/* Command Palette Modal (⌘K) */}
      <CommandPaletteModal
        isOpen={isCommandPaletteOpen}
        onClose={() => setIsCommandPaletteOpen(false)}
        projects={workspaceProjects}
        onSelectNav={(nav) => handleNavSelect(nav)}
        onSelectProject={(id) => setSelectedProjectId(id)}
        onOpenCreateTask={() => setIsQuickCreateTaskOpen(true)}
        onOpenCreateProject={() => setIsCreateProjectModalOpen(true)}
        onOpenCreateWorkspace={() => setIsCreateWsModalOpen(true)}
      />

      {/* Create Workspace Modal */}
      <CreateWorkspaceModal
        isOpen={isCreateWsModalOpen}
        onClose={() => setIsCreateWsModalOpen(false)}
      />

      {/* Create Project Modal */}
      {activeWorkspace && (
        <CreateProjectModal
          isOpen={isCreateProjectModalOpen}
          workspaceId={activeWorkspace.id}
          onClose={() => setIsCreateProjectModalOpen(false)}
          onSuccess={(newProject) => {
            setIsCreateProjectModalOpen(false);
            if (activeWorkspace?.id) {
              projectApi.getWorkspaceProjects(activeWorkspace.id, 'ACTIVE').then(setWorkspaceProjects);
            }
            setSelectedProjectId(newProject.id);
          }}
        />
      )}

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

      {/* Floating Quick Chat Widget */}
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
