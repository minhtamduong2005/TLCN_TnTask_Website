
import React, { useState, useMemo, useRef, useEffect } from 'react';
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

interface TaskItem {
  id: string;
  title: string;
  tag: string;
  tagType: 'focus' | 'research' | 'quality' | 'a11y' | 'custom';
  time: string;
  category: string;
  assignedTo: string;
  completed: boolean;
}

const initialTasks: TaskItem[] = [
  {
    id: 'task-1',
    title: 'Thiết kế luồng xác thực bảo mật với JWT & HttpOnly Cookie',
    tag: 'High Focus',
    tagType: 'focus',
    time: '10:00 AM',
    category: 'Security',
    assignedTo: 'Admin TnTask, Alex Chen',
    completed: true,
  },
  {
    id: 'task-2',
    title: 'Đồng bộ hóa đa ngôn ngữ i18n cho toàn bộ Frontend',
    tag: 'High Focus',
    tagType: 'focus',
    time: '11:30 AM',
    category: 'Frontend',
    assignedTo: 'Dương Minh Tâm',
    completed: true,
  },
  {
    id: 'task-3',
    title: 'Áp dụng Motion Design Skills & Easing Curve vào Task List',
    tag: 'High Focus',
    tagType: 'focus',
    time: '02:00 PM',
    category: 'UI/UX',
    assignedTo: 'Elena Rostova, Bạn',
    completed: false,
  },
  {
    id: 'task-4',
    title: 'Tối ưu hóa chỉ mục PostgreSQL & Cấu hình Docker port 5433',
    tag: 'Research',
    tagType: 'research',
    time: '03:15 PM',
    category: 'Database',
    assignedTo: 'Alex Chen',
    completed: false,
  },
  {
    id: 'task-5',
    title: 'Kiểm thử bảo mật phân quyền Workspace Member RBAC',
    tag: 'Quality',
    tagType: 'quality',
    time: '04:30 PM',
    category: 'QA',
    assignedTo: 'Sarah Jenkins',
    completed: false,
  },
  {
    id: 'task-6',
    title: 'Kiểm tra tỷ lệ tương phản chuẩn A11y trên Dark Mode',
    tag: 'A11y',
    tagType: 'a11y',
    time: '05:30 PM',
    category: 'Standards',
    assignedTo: 'Elena Rostova',
    completed: false,
  },
  {
    id: 'task-7',
    title: 'Tích hợp Gemini 1.5 Flash trích xuất Action Items từ cuộc họp',
    tag: 'Research',
    tagType: 'research',
    time: 'Tomorrow',
    category: 'AI Labs',
    assignedTo: 'Admin TnTask',
    completed: false,
  },
];

export const HomePage: React.FC = () => {
  const { t } = useTranslation(['workspace', 'common', 'task', 'project']);
  const navigate = useNavigate();
  const { activeWorkspace, workspaces, isLoading: isLoadingWorkspaces, isManager, isOwner } = useWorkspace();
  const [isCreateWsModalOpen, setIsCreateWsModalOpen] = useState(false);

  const [activeNav, setActiveNav] = useState<'overview' | 'projects' | 'tasks' | 'board' | 'notes-and-chat' | 'meetings'>('overview');
  const [selectedProjectId, setSelectedProjectId] = useState<string | null>(null);
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [currentUser, setCurrentUser] = useState<UserResponse | null>(() => authApi.getStoredUser());

  // Refresh current user from backend if token exists
  useEffect(() => {
    if (authApi.isAuthenticated()) {
      authApi.getCurrentUser()
        .then((user) => setCurrentUser(user))
        .catch(() => {
          // Token is expired or invalid -> clear ghost session
          authApi.clearAuthSession();
          setCurrentUser(null);
        });
    }
  }, []);

  const handleLogout = () => {
    authApi.clearAuthSession();
    setCurrentUser(null);
    setUserMenuOpen(false);
    navigate('/login');
  };

  // Task states
  const [tasks, setTasks] = useState<TaskItem[]>(initialTasks);
  const [isNewTaskModalOpen, setIsNewTaskModalOpen] = useState(false);
  const [newTaskTitle, setNewTaskTitle] = useState('');
  const [newTaskTag, setNewTaskTag] = useState('High Focus');
  const [newTaskCategory, setNewTaskCategory] = useState('Workspace');
  const [newTaskTime, setNewTaskTime] = useState('Today');

  const searchInputRef = useRef<HTMLInputElement>(null);
  const userMenuRef = useRef<HTMLDivElement>(null);

  // Close user dropdown when clicking outside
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

  // Task toggle completion
  const handleToggleTask = (id: string) => {
    setTasks((prev) =>
      prev.map((t) => (t.id === id ? { ...t, completed: !t.completed } : t))
    );
  };

  // Add task handler
  const handleAddTask = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newTaskTitle.trim()) return;

    const newTask: TaskItem = {
      id: `task-${Date.now()}`,
      title: newTaskTitle.trim(),
      tag: newTaskTag,
      tagType: newTaskTag === 'High Focus' ? 'focus' : 'custom',
      time: newTaskTime || 'Today',
      category: newTaskCategory || 'Workspace',
      assignedTo: 'Assigned to You',
      completed: false,
    };

    setTasks((prev) => [newTask, ...prev]);
    setNewTaskTitle('');
    setIsNewTaskModalOpen(false);
  };

  // Filtered tasks based on search
  const filteredTasks = useMemo(() => {
    if (!searchQuery.trim()) return tasks;
    const query = searchQuery.toLowerCase();
    return tasks.filter(
      (t) =>
        t.title.toLowerCase().includes(query) ||
        t.category.toLowerCase().includes(query) ||
        t.tag.toLowerCase().includes(query) ||
        t.assignedTo.toLowerCase().includes(query)
    );
  }, [tasks, searchQuery]);

  const remainingCount = useMemo(() => {
    return tasks.filter((t) => !t.completed).length;
  }, [tasks]);

  const completionPercent = useMemo(() => {
    if (tasks.length === 0) return 0;
    const completedCount = tasks.filter((t) => t.completed).length;
    return Math.round((completedCount / tasks.length) * 100);
  }, [tasks]);

  const getTagBadgeStyle = (tagType: TaskItem['tagType']) => {
    switch (tagType) {
      case 'focus':
        return 'bg-secondary-container/40 text-on-secondary-container';
      case 'research':
        return 'bg-surface-container text-on-surface-variant';
      case 'quality':
        return 'bg-surface-container text-on-surface-variant';
      case 'a11y':
        return 'bg-surface-container text-on-surface-variant';
      default:
        return 'bg-surface-container text-on-surface-variant';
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
        className={`fixed left-0 top-0 h-full w-64 bg-surface-container-low z-50 flex flex-col justify-between p-space-md transition-transform duration-300 ease-in-out ${sidebarOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
          } border-r border-outline-variant/30`}
      >
        <div className="flex flex-col gap-space-lg">
          {/* Logo & Workspace Selector */}
          <div className="flex flex-col gap-3 px-space-sm pt-space-xs">
            <Link to="/" className="flex items-center gap-space-sm group">
              <div className="w-7 h-7 rounded-lg bg-primary flex items-center justify-center text-on-primary font-headline-sm text-headline-sm transition-transform group-hover:scale-105">
                T
              </div>
              <span className="font-headline-sm text-headline-sm text-on-surface tracking-tight font-medium">
                TnTask
              </span>
            </Link>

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
                onClick={() => {
                  setActiveNav('overview');
                  setSidebarOpen(false);
                }}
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
                onClick={() => {
                  setActiveNav('projects');
                  setSelectedProjectId(null);
                  setSidebarOpen(false);
                }}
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
                onClick={() => {
                  setActiveNav('tasks');
                  setSidebarOpen(false);
                }}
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
                onClick={() => {
                  setActiveNav('board');
                  setSidebarOpen(false);
                }}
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
                onClick={() => {
                  setActiveNav('notes-and-chat');
                  setSidebarOpen(false);
                }}
                className={`w-full flex items-center gap-space-sm px-space-sm py-2 rounded transition-colors text-left ${activeNav === 'notes-and-chat'
                    ? 'bg-surface-container-high text-on-surface font-medium shadow-2xs'
                    : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
                  }`}
              >
                <span className="material-symbols-outlined text-[18px]">chat_bubble_outline</span>
                <span className="font-body-sm text-body-sm">{t('common:nav.notesAndChat', 'Notes & Chat')}</span>
              </button>

              <button
                type="button"
                onClick={() => {
                  setActiveNav('meetings');
                  setSidebarOpen(false);
                }}
                className={`w-full flex items-center gap-space-sm px-space-sm py-2 rounded transition-colors text-left ${activeNav === 'meetings'
                    ? 'bg-surface-container-high text-on-surface font-medium shadow-2xs'
                    : 'text-on-surface-variant hover:bg-surface-container hover:text-on-surface'
                  }`}
              >
                <span className="material-symbols-outlined text-[18px]">calendar_today</span>
                <span className="font-body-sm text-body-sm">{t('common:nav.meetings', 'Meetings')}</span>
              </button>

              {isManager && (
                <>
                  <div className="my-2 border-t border-outline-variant/20" />
                  <Link
                    to="/workspace/settings"
                    onClick={() => setSidebarOpen(false)}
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
      <div className="lg:pl-64 flex flex-col min-h-screen">
        {/* Top Sticky Header */}
        <header className="sticky top-0 right-0 h-16 bg-surface/85 backdrop-blur-md z-30 flex items-center justify-between px-4 sm:px-space-lg lg:px-space-xl border-b border-outline-variant/20">
          <div className="flex items-center gap-space-md">
            {/* Mobile Hamburger Menu Toggle */}
            <button
              type="button"
              aria-label="Mở menu"
              onClick={() => setSidebarOpen(true)}
              className="lg:hidden p-1.5 rounded-lg text-on-surface-variant hover:bg-surface-container transition-colors"
            >
              <span className="material-symbols-outlined text-[22px]">menu</span>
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
              <span className="text-on-surface font-medium capitalize">{activeNav}</span>
            </div>

            {/* Search Input Bar */}
            <div className="relative flex items-center">
              <span className="material-symbols-outlined absolute left-3 text-outline text-[18px] pointer-events-none">
                search
              </span>
              <input
                ref={searchInputRef}
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder={t('common:actions.searchPlaceholder', 'Tìm kiếm tác vụ, tài liệu (⌘K)...')}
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
            </div>
          </div>

          {/* Right Header Actions & Login Navigation */}
          <div className="flex items-center gap-space-sm sm:gap-space-md">
            <LanguageSwitcher showLabel={false} />

            {/* New Task Button */}
            <button
              type="button"
              onClick={() => setIsNewTaskModalOpen(true)}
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

                {/* Notification Bell */}
                <button
                  type="button"
                  aria-label="Notifications"
                  className="w-8 h-8 flex items-center justify-center rounded text-outline hover:text-on-surface hover:bg-surface-container transition-colors motion-press"
                >
                  <span className="material-symbols-outlined text-[20px]">notifications</span>
                </button>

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
          <div className="w-full max-w-7xl mx-auto p-4 sm:p-space-lg lg:p-space-xl">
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
                    onSelectProject={(id) => setSelectedProjectId(id)}
                  />
                )
              ) : activeNav === 'tasks' ? (
                <WorkspaceTaskPage
                  workspaceId={activeWorkspace?.id || ''}
                  isWorkspaceOwner={isOwner}
                  currentUserId={currentUser?.id}
                  onGoToProjects={() => {
                    setActiveNav('projects');
                    setSelectedProjectId(null);
                  }}
                />
              ) : (
                <>
                  {/* Calm Header Greeting */}
                  <section className="flex flex-col pb-space-lg lg:pb-space-xl animate-fade-in-up">
                <div className="flex items-center gap-space-sm mb-space-xs">
                  <span className="w-1.5 h-1.5 rounded-full bg-secondary animate-pulse-subtle"></span>
                  <span className="font-label-md text-label-md text-outline uppercase tracking-wider font-medium">
                    {currentUser
                      ? t('workspace:home.calmTagAuth', 'Quiet Architecture · Sprint 24')
                      : t('workspace:home.calmTag', 'Không gian làm việc tĩnh lặng · TnTask Platform')}
                  </span>
                </div>
                <h1 className="font-headline-xl text-headline-xl text-primary font-normal tracking-normal leading-normal">
                  {currentUser
                    ? t('workspace:home.greetingAuth', {
                      name: currentUser.fullName.split(' ')[0],
                      defaultValue: `Good morning, ${currentUser.fullName.split(' ')[0]}.`,
                    })
                    : t('workspace:home.greetingGuest', 'Chào mừng bạn đến với TnTask.')}
                </h1>
                <p className="font-body-lg text-body-lg text-on-surface-variant mt-1 font-light">
                  {currentUser
                    ? t(
                      'workspace:home.subGreetingAuth',
                      'Tuesday, November 14 · You have a clear path to wrap up the design handoff today.'
                    )
                    : t(
                      'workspace:home.subGreetingGuest',
                      'Nền tảng quản lý tác vụ tinh gọn và tĩnh lặng cho kỹ sư phần mềm. Đăng nhập để bắt đầu đồng bộ công việc của bạn.'
                    )}
                </p>
              </section>

              {/* Airy Unboxed Stat Row */}
              <section className="grid grid-cols-1 md:grid-cols-3 gap-gutter-lg pb-space-xl">
                {/* Immediate Focus */}
                <div className="flex flex-col gap-1 p-space-lg rounded-xl bg-surface-container-lowest/60 border border-outline-variant/20 hover:border-outline-variant/40 motion-card shadow-2xs animate-fade-in-up stagger-1">
                  <div className="font-label-sm text-label-sm text-outline uppercase tracking-widest font-semibold">
                    {t('workspace:home.stats.immediateFocus', 'Immediate Focus')}
                  </div>
                  <div className="flex items-baseline gap-space-sm mt-space-xs">
                    <span className="font-headline-xl text-headline-xl text-primary font-normal">
                      {remainingCount < 10 ? `0${remainingCount}` : remainingCount}
                    </span>
                    <span className="font-body-sm text-body-sm text-secondary">
                      {t('workspace:home.stats.tasksDueBeforeSunset', 'Tasks due before sunset')}
                    </span>
                  </div>
                  <div className="w-full bg-surface-container h-1 rounded-full mt-space-md overflow-hidden">
                    <div
                      className="bg-primary-container h-full rounded-full transition-all duration-700 ease-signature"
                      style={{ width: `${completionPercent}%` }}
                    />
                  </div>
                </div>

                {/* Active Scope */}
                <div className="flex flex-col gap-1 p-space-lg rounded-xl bg-surface-container-lowest/60 border border-outline-variant/20 hover:border-outline-variant/40 motion-card shadow-2xs animate-fade-in-up stagger-2">
                  <div className="font-label-sm text-label-sm text-outline uppercase tracking-widest font-semibold">
                    {t('workspace:home.stats.activeScope', 'Active Scope')}
                  </div>
                  <div className="flex items-baseline gap-space-sm mt-space-xs">
                    <span className="font-headline-xl text-headline-xl text-primary font-normal">
                      12
                    </span>
                    <span className="font-body-sm text-body-sm text-on-surface-variant">
                      {t('workspace:home.stats.allocatedInSprint', 'Allocated in sprint 24')}
                    </span>
                  </div>
                  <div className="w-full bg-surface-container h-1 rounded-full mt-space-md overflow-hidden">
                    <div
                      className="bg-surface-tint h-full rounded-full transition-all duration-700 ease-signature"
                      style={{ width: '58%' }}
                    />
                  </div>
                </div>

                {/* Team Sync */}
                <div className="flex flex-col gap-1 p-space-lg rounded-xl bg-surface-container-lowest/60 border border-outline-variant/20 hover:border-outline-variant/40 motion-card shadow-2xs animate-fade-in-up stagger-3">
                  <div className="font-label-sm text-label-sm text-outline uppercase tracking-widest font-semibold">
                    {t('workspace:home.stats.teamSync', 'Team Sync')}
                  </div>
                  <div className="flex items-baseline gap-space-sm mt-space-xs">
                    <span className="font-headline-xl text-headline-xl text-primary font-normal">
                      02
                    </span>
                    <span className="font-body-sm text-body-sm text-secondary">
                      {t('workspace:home.stats.collaborativeSessions', 'Collaborative sessions')}
                    </span>
                  </div>
                  <div className="w-full bg-surface-container h-1 rounded-full mt-space-md overflow-hidden">
                    <div
                      className="bg-secondary-fixed-dim h-full rounded-full transition-all duration-700 ease-signature"
                      style={{ width: '100%' }}
                    />
                  </div>
                </div>
              </section>

              {/* Editorial Visual Ambient Slice */}
              <section className="grid grid-cols-1 lg:grid-cols-12 gap-gutter-lg pb-space-xl items-center">
                <div className="lg:col-span-8 flex flex-col justify-center pr-space-md">
                  <div className="inline-flex items-center gap-2 mb-space-sm">
                    <span className="font-label-sm text-label-sm text-secondary font-medium tracking-wide uppercase">
                      Mindful Working Session
                    </span>
                  </div>
                  <p className="font-headline-md text-headline-md text-primary font-normal leading-relaxed">
                    {t(
                      'workspace:home.quote',
                      '“Structure isn’t confinement; it is the space through which clear thoughts emerge effortlessly.”'
                    )}
                  </p>
                  <div className="flex flex-wrap items-center gap-space-md mt-space-md">
                    <span className="font-body-sm text-body-sm text-outline">
                      {t('workspace:home.sanctuaryWorkspace', 'Sanctuary Workspace — Studio 03')}
                    </span>
                    <span className="w-1 h-1 rounded-full bg-outline-variant"></span>
                    <span className="font-body-sm text-body-sm text-secondary">
                      {t('workspace:home.focusPreserved', '3h uninterrupted focus preserved')}
                    </span>
                  </div>
                </div>
                <div className="lg:col-span-4 h-44 rounded-xl overflow-hidden relative shadow-sm border border-outline-variant/30">
                  <img
                    className="w-full h-full object-cover grayscale contrast-[0.95] opacity-90 transition-transform duration-500 hover:scale-105"
                    alt="Minimalist warm architectural corner with natural soft morning sunlight streaming onto textured off-white linen desk"
                    src="https://lh3.googleusercontent.com/aida-public/AB6AXuCxFdpIhaLre2bKeCp7mXT4fB_baeFKgHjHTKYL1FdeprXWtTLOxntAgRKp80OrfpvMlJdT9pnFdjHvLMmUen8iJu3MWQJK19dmIAfhEKy56GQ4oAhZxJqvmoRPhoLenl3D9rZKkkXzGqDHti647RBwGkOiS3nXHFNlD5wYxalQC2la6106QvPyMm2e23jpxQeM5kMnuE9t1A6udYH77zV-o9gYoncpx2EQteQED0efC_jl2TYg5po2"
                  />
                  <div className="absolute inset-0 bg-gradient-to-t from-primary/30 to-transparent"></div>
                  <div className="absolute bottom-3 left-4 text-surface font-label-sm text-label-sm tracking-wide">
                    Morning ambient light · Tokyo 09:12
                  </div>
                </div>
              </section>

              {/* Main Work Surface: Split asymmetric layout */}
              <div className="grid grid-cols-1 lg:grid-cols-12 gap-gutter-lg">
                {/* Today's Essential Flow (8 Cols) */}
                <div className="lg:col-span-8 flex flex-col">
                  <div className="flex items-center justify-between pb-space-md">
                    <div className="flex items-center gap-space-sm">
                      <h2 className="font-headline-sm text-headline-sm text-primary font-medium">
                        {t('workspace:home.focusForToday', 'Focus for Today')}
                      </h2>
                      <span className="font-label-sm text-label-sm px-2 py-0.5 rounded-full bg-surface-container text-on-surface-variant font-medium">
                        {remainingCount} {t('workspace:home.remaining', 'remaining')}
                      </span>
                    </div>

                    <button
                      type="button"
                      onClick={() => setIsNewTaskModalOpen(true)}
                      className="flex items-center gap-1 font-label-md text-label-md text-secondary hover:text-primary transition-colors cursor-pointer motion-press"
                    >
                      <span className="material-symbols-outlined text-[16px]">add</span>
                      <span>{t('task:actions.addTask', 'Add Task')}</span>
                    </button>
                  </div>

                  {/* Clean Airy List Rows */}
                  <div className="flex flex-col gap-space-xs" id="task-list-container">
                    {filteredTasks.length === 0 ? (
                      <div className="p-space-xl text-center text-outline bg-surface-container-low/30 rounded-xl animate-fade-in-up">
                        {t('task:empty.noTasksFound', 'Không tìm thấy tác vụ phù hợp với từ khoá.')}
                      </div>
                    ) : (
                      filteredTasks.map((task, index) => (
                        <div
                          key={task.id}
                          className={`group flex items-start gap-space-md p-space-md rounded-lg hover:bg-surface-container-low motion-row border border-transparent hover:border-outline-variant/20 animate-fade-in-up stagger-${(index % 4) + 1
                            }`}
                        >
                          {/* Custom Wabi-sabi Checkbox */}
                          <button
                            type="button"
                            aria-label={`Đánh dấu ${task.title}`}
                            onClick={() => handleToggleTask(task.id)}
                            className={`mt-1 w-5 h-5 rounded flex items-center justify-center motion-checkbox cursor-pointer ${task.completed
                                ? 'bg-primary text-on-primary shadow-2xs'
                                : 'bg-surface-container-high/60 text-transparent hover:border hover:border-outline'
                              }`}
                          >
                            <span
                              className={`material-symbols-outlined text-[14px] transition-all duration-200 ease-out-back ${task.completed ? 'scale-100 opacity-100' : 'scale-50 opacity-0'
                                }`}
                            >
                              check
                            </span>
                          </button>

                          {/* Task Content */}
                          <div className="flex flex-col flex-1 min-w-0">
                            <div className="flex items-center justify-between gap-space-sm">
                              <span
                                className={`font-body-lg text-body-lg transition-all duration-250 ease-signature truncate cursor-pointer ${task.completed
                                    ? 'line-through text-outline'
                                    : 'text-on-surface font-normal'
                                  }`}
                                onClick={() => handleToggleTask(task.id)}
                              >
                                {task.title}
                              </span>
                              <span
                                className={`font-label-sm text-label-sm px-2 py-0.5 rounded shrink-0 font-medium transition-colors duration-200 ${getTagBadgeStyle(
                                  task.tagType
                                )}`}
                              >
                                {task.tag}
                              </span>
                            </div>

                            <div className="flex flex-wrap items-center gap-space-md mt-1">
                              <span className="font-body-sm text-body-sm text-outline flex items-center gap-1">
                                <span className="material-symbols-outlined text-[14px]">
                                  schedule
                                </span>
                                {task.time}
                              </span>
                              <span className="w-1 h-1 rounded-full bg-outline-variant"></span>
                              <span className="font-body-sm text-body-sm text-on-surface-variant flex items-center gap-1">
                                <span className="material-symbols-outlined text-[14px]">
                                  folder_open
                                </span>
                                {task.category}
                              </span>
                              <span className="w-1 h-1 rounded-full bg-outline-variant"></span>
                              <span className="font-body-sm text-body-sm text-outline">
                                {task.assignedTo}
                              </span>
                            </div>
                          </div>
                        </div>
                      ))
                    )}
                  </div>

                  {/* Quiet Completion Summary Bar */}
                  <div className="mt-space-lg p-space-md rounded-lg bg-surface-container-low/50 flex items-center justify-between border border-outline-variant/20">
                    <div className="flex items-center gap-space-md">
                      <span className="material-symbols-outlined text-secondary text-[20px]">
                        spa
                      </span>
                      <span className="font-body-sm text-body-sm text-on-surface-variant">
                        {t('workspace:home.pacingOnTrack', 'Pacing on track. No pending blockers flagged in standup.')}
                      </span>
                    </div>
                    <span className="font-label-sm text-label-sm text-outline">Week 46</span>
                  </div>
                </div>

                {/* Upcoming Moments & Mindful Cadence (4 Cols) */}
                <div className="lg:col-span-4 flex flex-col gap-space-lg">
                  {/* Moments Section */}
                  <div className="flex flex-col p-space-lg rounded-xl bg-surface-container-lowest/70 border border-outline-variant/30 motion-card shadow-2xs animate-fade-in-up stagger-3">
                    <div className="flex items-center justify-between pb-space-md">
                      <div className="flex items-center gap-space-xs">
                        <h2 className="font-headline-sm text-headline-sm text-primary font-medium">
                          {t('workspace:home.moments', 'Moments')}
                        </h2>
                        <span className="w-1.5 h-1.5 rounded-full bg-secondary"></span>
                      </div>
                      <span className="font-label-sm text-label-sm text-outline uppercase tracking-wider font-semibold">
                        {t('workspace:home.today', 'Today')}
                      </span>
                    </div>

                    <div className="flex flex-col gap-space-md">
                      {/* Moment 1 */}
                      <div className="flex flex-col gap-1.5 p-space-sm rounded-lg bg-surface-container-low/40 border border-outline-variant/20 hover:bg-surface-container-low transition-colors duration-200">
                        <div className="flex items-center justify-between">
                          <span className="font-label-md text-label-md text-secondary font-medium tracking-wide">
                            10:30 AM — 10:50 AM
                          </span>
                          <button
                            type="button"
                            className="font-label-sm text-label-sm font-medium text-primary hover:text-primary-container inline-flex items-center gap-1 transition-colors motion-press"
                          >
                            <span>{t('workspace:home.join', 'Join')}</span>
                            <span className="material-symbols-outlined text-[14px]">
                              arrow_outward
                            </span>
                          </button>
                        </div>
                        <div className="font-body-md text-body-md text-primary font-medium">
                          Morning Standup & Cadence
                        </div>
                        <div className="font-body-sm text-body-sm text-outline flex items-center gap-1.5">
                          <span className="material-symbols-outlined text-[14px]">videocam</span>
                          Google Meet · 6 team members
                        </div>
                      </div>

                      {/* Moment 2 */}
                      <div className="flex flex-col gap-1.5 p-space-sm rounded-lg bg-surface-container-low/40 border border-outline-variant/20 hover:bg-surface-container-low transition-colors duration-200">
                        <div className="flex items-center justify-between">
                          <span className="font-label-md text-label-md text-secondary font-medium tracking-wide">
                            02:00 PM — 02:45 PM
                          </span>
                          <button
                            type="button"
                            className="font-label-sm text-label-sm font-medium text-primary hover:text-primary-container inline-flex items-center gap-1 transition-colors motion-press"
                          >
                            <span>{t('workspace:home.notes', 'Notes')}</span>
                            <span className="material-symbols-outlined text-[14px]">
                              article
                            </span>
                          </button>
                        </div>
                        <div className="font-body-md text-body-md text-primary font-medium">
                          Architecture Sync: Design Tokens
                        </div>
                        <div className="font-body-sm text-body-sm text-outline flex items-center gap-1.5">
                          <span className="material-symbols-outlined text-[14px]">group</span>
                          Conference Room 2A & Virtual
                        </div>
                      </div>
                    </div>

                    <div className="mt-space-md pt-space-sm flex items-center justify-between border-t border-outline-variant/20">
                      <span className="font-body-sm text-body-sm text-outline">
                        {t('workspace:home.tomorrowGlance', 'Tomorrow at a glance')}
                      </span>
                      <span className="font-label-sm text-label-sm text-secondary font-medium">
                        {t('workspace:home.eventsCount', { count: 3, defaultValue: '3 events' })}
                      </span>
                    </div>
                  </div>

                  {/* Mindful Note / Reflection Card */}
                  <div className="p-space-lg rounded-xl bg-surface-container-low flex flex-col justify-between relative overflow-hidden border border-outline-variant/20 motion-card animate-fade-in-up stagger-4">
                    <div className="flex flex-col gap-1">
                      <span className="font-label-sm text-label-sm text-outline uppercase tracking-wider font-semibold">
                        {t('workspace:home.weeklyTheme', 'Weekly Theme')}
                      </span>
                      <h3 className="font-headline-sm text-headline-sm text-primary font-normal">
                        {t('workspace:home.clarityOverVelocity', 'Clarity over Velocity')}
                      </h3>
                      <p className="font-body-sm text-body-sm text-on-surface-variant mt-1 leading-relaxed">
                        {t('workspace:home.clarityDesc', 'Protect deep execution windows. Batch conversations after midday to keep early hours unburdened.')}
                      </p>
                    </div>
                    <div className="flex items-center gap-space-sm mt-space-md pt-space-sm border-t border-outline-variant/20">
                      <div className="w-6 h-6 rounded-full bg-surface-variant flex items-center justify-center text-primary font-label-sm text-label-sm font-medium">
                        T
                      </div>
                      <span className="font-label-sm text-label-sm text-outline">
                        {t('workspace:home.curatedBy', 'Curated by Engineering Lead')}
                      </span>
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

      {/* New Task Modal */}
      {isNewTaskModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-inverse-surface/40 backdrop-blur-xs transition-opacity duration-300">
          <div className="w-full max-w-md bg-surface-container-lowest rounded-xl p-space-lg shadow-xl border border-outline-variant/40 animate-scale-in">
            <div className="flex items-center justify-between pb-space-sm border-b border-outline-variant/20">
              <h3 className="text-headline-sm text-primary font-medium">{t('task:modal.newTitle', 'Thêm tác vụ mới')}</h3>
              <button
                type="button"
                onClick={() => setIsNewTaskModalOpen(false)}
                className="text-outline hover:text-on-surface p-1 rounded motion-press"
              >
                <span className="material-symbols-outlined text-[20px]">close</span>
              </button>
            </div>

            <form onSubmit={handleAddTask} className="flex flex-col gap-space-md mt-space-md">
              <div>
                <label className="block text-label-md text-on-surface mb-1">{t('task:modal.titleLabel', 'Tên tác vụ')}</label>
                <input
                  type="text"
                  required
                  autoFocus
                  value={newTaskTitle}
                  onChange={(e) => setNewTaskTitle(e.target.value)}
                  placeholder={t('task:modal.titlePlaceholder', 'Ví dụ: Hoàn thiện tài liệu kiến trúc hệ thống')}
                  className="w-full h-10 px-3 bg-surface text-on-surface text-body-md rounded border border-outline-variant/60 focus:outline-none focus:border-primary-container transition-colors duration-150"
                />
              </div>

              <div className="grid grid-cols-2 gap-space-sm">
                <div>
                  <label className="block text-label-md text-on-surface mb-1">{t('task:modal.priorityLabel', 'Mức độ ưu tiên')}</label>
                  <select
                    value={newTaskTag}
                    onChange={(e) => setNewTaskTag(e.target.value)}
                    className="w-full h-10 px-2 bg-surface text-on-surface text-body-sm rounded border border-outline-variant/60 focus:outline-none focus:border-primary-container transition-colors duration-150"
                  >
                    <option value="High Focus">{t('task:priority.high_focus', 'High Focus')}</option>
                    <option value="Research">{t('task:priority.research', 'Research')}</option>
                    <option value="Quality">{t('task:priority.quality', 'Quality')}</option>
                    <option value="A11y">{t('task:priority.a11y', 'A11y')}</option>
                    <option value="Standard">{t('task:priority.standard', 'Standard')}</option>
                  </select>
                </div>

                <div>
                  <label className="block text-label-md text-on-surface mb-1">{t('task:modal.categoryLabel', 'Dự án / Phân mục')}</label>
                  <input
                    type="text"
                    value={newTaskCategory}
                    onChange={(e) => setNewTaskCategory(e.target.value)}
                    placeholder="System Core"
                    className="w-full h-10 px-3 bg-surface text-on-surface text-body-sm rounded border border-outline-variant/60 focus:outline-none focus:border-primary-container transition-colors duration-150"
                  />
                </div>
              </div>

              <div>
                <label className="block text-label-md text-on-surface mb-1">{t('task:modal.timeLabel', 'Thời gian dự kiến')}</label>
                <input
                  type="text"
                  value={newTaskTime}
                  onChange={(e) => setNewTaskTime(e.target.value)}
                  placeholder={t('task:modal.timePlaceholder', 'Ví dụ: 3:00 PM hoặc Hôm nay')}
                  className="w-full h-10 px-3 bg-surface text-on-surface text-body-sm rounded border border-outline-variant/60 focus:outline-none focus:border-primary-container transition-colors duration-150"
                />
              </div>

              <div className="flex items-center justify-end gap-space-sm pt-space-xs">
                <button
                  type="button"
                  onClick={() => setIsNewTaskModalOpen(false)}
                  className="px-4 py-2 text-label-md text-outline hover:text-on-surface transition-colors motion-press"
                >
                  {t('common:actions.cancel', 'Huỷ')}
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 bg-primary text-on-primary text-label-md rounded hover:bg-primary-container transition-all motion-press shadow-2xs"
                >
                  {t('task:modal.submit', 'Tạo tác vụ')}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Create Workspace Modal */}
      <CreateWorkspaceModal
        isOpen={isCreateWsModalOpen}
        onClose={() => setIsCreateWsModalOpen(false)}
      />
    </div>
  );
};
