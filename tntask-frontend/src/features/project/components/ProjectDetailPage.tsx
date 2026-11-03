import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { NotificationBell } from '@/features/notification';

import { projectApi } from '../api/projectApi';
import { ProjectDetail, ProjectMember, ProjectRole } from '../types';
import { AddProjectMemberModal } from './AddProjectMemberModal';
import { SprintManagementView } from '@/features/sprint/components/SprintManagementView';
import { TaskManagementView } from '@/features/task/components/TaskManagementView';
import { KanbanBoardView } from '@/features/task/components/KanbanBoardView';
import { ProjectChatView } from '@/features/chat/components/ProjectChatView';
import { ProjectMeetingTab } from '@/features/meeting/components/ProjectMeetingTab';
import { authApi } from '@/features/auth/api/authApi';

interface ProjectDetailPageProps {
  projectId: string;
  workspaceId: string;
  isWorkspaceOwner: boolean;
  initialTab?: 'overview' | 'kanban' | 'tasks' | 'sprints' | 'chat' | 'meetings' | 'members' | 'settings';
  onBack: () => void;
  onProjectUpdated?: () => void;
  onProjectDeleted?: () => void;
}

export const ProjectDetailPage: React.FC<ProjectDetailPageProps> = ({
  projectId,
  workspaceId,
  isWorkspaceOwner,
  initialTab,
  onBack,
  onProjectUpdated,
  onProjectDeleted,
}) => {
  const { t } = useTranslation(['project', 'common', 'sprint', 'task', 'meeting']);

  const [project, setProject] = useState<ProjectDetail | null>(null);
  const [activeTab, setActiveTab] = useState<'overview' | 'kanban' | 'tasks' | 'sprints' | 'chat' | 'meetings' | 'members' | 'settings'>(initialTab || 'overview');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const currentUser = authApi.getStoredUser();

  // Settings tab form states
  const [editName, setEditName] = useState('');
  const [editDescription, setEditDescription] = useState('');
  const [editStartDate, setEditStartDate] = useState('');
  const [editEndDate, setEditEndDate] = useState('');
  const [isSavingSettings, setIsSavingSettings] = useState(false);
  const [settingsSuccessMsg, setSettingsSuccessMsg] = useState<string | null>(null);

  // Modals
  const [isAddMemberModalOpen, setIsAddMemberModalOpen] = useState(false);

  const fetchProjectDetail = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await projectApi.getProjectDetail(projectId);
      setProject(data);
      setEditName(data.name);
      setEditDescription(data.description || '');
      setEditStartDate(data.startDate);
      setEditEndDate(data.endDate || '');
    } catch (err: any) {
      setError(err?.response?.data?.message || err?.message || 'Không thể tải chi tiết dự án');
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (projectId) {
      localStorage.setItem('tntask_last_selected_project', projectId);
      if (workspaceId) {
        localStorage.setItem(`tntask_last_project_${workspaceId}`, projectId);
      }
      fetchProjectDetail();
    }
  }, [projectId, workspaceId]);

  if (isLoading) {
    return (
      <div className="flex-1 w-full max-w-7xl mx-auto p-8 flex flex-col items-center justify-center gap-3 text-on-surface-variant min-h-[400px]">
        <span className="material-symbols-outlined text-[36px] animate-spin text-primary">
          progress_activity
        </span>
        <span className="text-sm font-medium">Đang tải thông tin dự án...</span>
      </div>
    );
  }

  if (error || !project) {
    return (
      <div className="flex-1 w-full max-w-7xl mx-auto p-8 flex flex-col items-center justify-center gap-4 text-center">
        <div className="w-12 h-12 rounded-full bg-error-container/20 text-error flex items-center justify-center">
          <span className="material-symbols-outlined text-[24px]">error</span>
        </div>
        <p className="text-sm font-medium text-on-surface">{error || 'Không tìm thấy dự án'}</p>
        <button
          type="button"
          onClick={onBack}
          className="px-4 py-2 rounded-xl bg-surface-container-high text-on-surface text-xs font-medium hover:bg-surface-container-highest transition-colors"
        >
          ← Quay lại danh sách dự án
        </button>
      </div>
    );
  }

  const isPM = project.currentUserRole === 'PROJECT_MANAGER' || isWorkspaceOwner;
  const isArchived = project.status === 'ARCHIVED';
  const stats = project.taskStats;

  // Handle settings update
  const handleSaveSettings = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editName.trim()) return;

    if (editEndDate && editEndDate < editStartDate) {
      alert('Ngày kết thúc không thể trước ngày bắt đầu');
      return;
    }

    setIsSavingSettings(true);
    setSettingsSuccessMsg(null);
    try {
      const updated = await projectApi.updateProject(projectId, {
        name: editName.trim(),
        description: editDescription.trim() || undefined,
        startDate: editStartDate,
        endDate: editEndDate || undefined,
      });
      setProject(updated);
      setSettingsSuccessMsg(t('project:successUpdate', 'Cập nhật thông tin dự án thành công!'));
      onProjectUpdated?.();
      setTimeout(() => setSettingsSuccessMsg(null), 3000);
    } catch (err: any) {
      alert(err?.response?.data?.message || err?.message || 'Lỗi khi cập nhật dự án');
    } finally {
      setIsSavingSettings(false);
    }
  };

  // Handle archive/unarchive
  const handleToggleArchive = async () => {
    try {
      let updated: ProjectDetail;
      if (isArchived) {
        if (!window.confirm(t('project:confirmUnarchive', 'Bạn có muốn mở lại dự án này?'))) return;
        updated = await projectApi.unarchiveProject(projectId);
      } else {
        if (!window.confirm(t('project:confirmArchive', 'Bạn có chắc chắn muốn lưu trữ dự án này?'))) return;
        updated = await projectApi.archiveProject(projectId);
      }
      setProject(updated);
      onProjectUpdated?.();
    } catch (err: any) {
      alert(err?.response?.data?.message || err?.message || 'Lỗi thao tác');
    }
  };

  // Handle delete
  const handleDeleteProject = async () => {
    if (!window.confirm(t('project:confirmDelete', 'Bạn có chắc chắn muốn xóa dự án này không?'))) return;
    try {
      await projectApi.deleteProject(projectId);
      onProjectDeleted?.();
      onBack();
    } catch (err: any) {
      alert(err?.response?.data?.message || err?.message || 'Không thể xóa dự án');
    }
  };

  // Handle member role change
  const handleChangeRole = async (memberId: string, currentRole: ProjectRole) => {
    const newRole: ProjectRole =
      currentRole === 'PROJECT_MANAGER' ? 'PROJECT_MEMBER' : 'PROJECT_MANAGER';
    try {
      const updatedMember = await projectApi.updateProjectMemberRole(projectId, memberId, {
        role: newRole,
      });
      setProject((prev) => {
        if (!prev) return prev;
        return {
          ...prev,
          members: prev.members.map((m) => (m.id === memberId ? updatedMember : m)),
        };
      });
    } catch (err: any) {
      alert(err?.response?.data?.message || err?.message || 'Không thể đổi vai trò');
    }
  };

  // Handle remove member (BR-PRJ-03)
  const handleRemoveMember = async (memberId: string, memberName: string) => {
    if (
      !window.confirm(
        `Bạn có chắc chắn muốn loại "${memberName}" khỏi dự án?\n\nLưu ý: Các công việc chưa hoàn thành (chưa DONE) của thành viên này sẽ được gỡ phân công (chuyển về Chưa gán) và đánh dấu "Cần phân công lại" để quản lý dự án giao cho người khác.`
      )
    ) {
      return;
    }

    try {
      await projectApi.removeProjectMember(projectId, memberId);
      setProject((prev) => {
        if (!prev) return prev;
        return {
          ...prev,
          members: prev.members.filter((m) => m.id !== memberId),
        };
      });
      alert(t('project:successRemoveMember', 'Đã loại thành viên khỏi dự án.'));
    } catch (err: any) {
      alert(err?.response?.data?.message || err?.message || 'Không thể loại thành viên');
    }
  };

  const handleMemberAdded = (newMember: ProjectMember) => {
    setProject((prev) => {
      if (!prev) return prev;
      return {
        ...prev,
        members: [...prev.members, newMember],
      };
    });
  };

  return (
    <div className="flex-1 w-full flex flex-col gap-5 animate-fade-in">
      {/* Top Navigation & Breadcrumbs */}
      <div className="flex items-center justify-between gap-2 text-xs text-on-surface-variant">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onBack}
            className="hover:text-primary transition-colors flex items-center gap-1 font-medium"
          >
            <span className="material-symbols-outlined text-[16px]">arrow_back</span>
            <span>{t('project:title', 'Dự án')}</span>
          </button>
          <span>/</span>
          <span className="text-on-surface font-semibold truncate max-w-xs">{project.name}</span>
        </div>

        <div className="flex items-center gap-2">
          <NotificationBell
            onNavigate={(resourceType) => {
              if (resourceType === 'TASK') setActiveTab('tasks');
              else if (resourceType === 'CHAT_MESSAGE') setActiveTab('chat');
              else if (resourceType === 'MEETING') setActiveTab('meetings');
            }}
          />
        </div>
      </div>

      {/* Project Banner / Header Card */}
      <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col md:flex-row md:items-center justify-between gap-6 shadow-sm">
        <div className="flex items-start gap-4">
          <div className="w-14 h-14 rounded-2xl bg-primary/10 text-primary flex items-center justify-center shrink-0">
            <span className="material-symbols-outlined text-[32px]">folder_open</span>
          </div>

          <div className="flex flex-col gap-1">
            <div className="flex items-center gap-2 flex-wrap">
              <h1 className="text-2xl font-bold text-on-surface tracking-tight">
                {project.name}
              </h1>

              <span
                className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold ${
                  isArchived
                    ? 'bg-surface-container-high text-on-surface-variant'
                    : 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300'
                }`}
              >
                <span
                  className={`w-1.5 h-1.5 rounded-full ${
                    isArchived ? 'bg-outline' : 'bg-emerald-500'
                  }`}
                />
                {isArchived ? t('project:archived', 'Đã lưu trữ') : t('project:active', 'Đang hoạt động')}
              </span>

              {isWorkspaceOwner && (
                <span className="px-2 py-0.5 rounded text-[11px] font-medium bg-amber-500/10 text-amber-700 dark:text-amber-300">
                  {t('project:workspaceOwnerBadge', 'Chủ sở hữu Workspace')}
                </span>
              )}
            </div>

            <p className="text-xs text-on-surface-variant line-clamp-2 max-w-2xl">
              {project.description || t('project:noDescription', 'Chưa có mô tả chi tiết cho dự án này.')}
            </p>

            <div className="flex items-center gap-4 text-xs text-on-surface-variant mt-2 flex-wrap">
              <div className="flex items-center gap-1">
                <span className="material-symbols-outlined text-[16px]">calendar_today</span>
                <span>
                  {project.startDate} {project.endDate ? `→ ${project.endDate}` : ''}
                </span>
              </div>
              <div className="flex items-center gap-1">
                <span className="material-symbols-outlined text-[16px]">group</span>
                <span>{t('project:memberCount', '{{count}} thành viên', { count: project.members.length })}</span>
              </div>
            </div>
          </div>
        </div>

        {/* Quick PM Actions */}
        {isPM && (
          <div className="flex items-center gap-2 self-start md:self-auto shrink-0">
            <button
              type="button"
              onClick={() => setIsAddMemberModalOpen(true)}
              className="px-3.5 py-2 rounded-xl bg-primary text-on-primary font-medium text-xs hover:bg-primary/90 transition-colors flex items-center gap-1.5 shadow-sm motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">person_add</span>
              <span>{t('project:addMember', 'Thêm thành viên')}</span>
            </button>

            <button
              type="button"
              onClick={handleToggleArchive}
              className="px-3.5 py-2 rounded-xl border border-outline-variant/60 bg-surface-container-low hover:bg-surface-container text-on-surface font-medium text-xs transition-colors flex items-center gap-1.5 motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">
                {isArchived ? 'unarchive' : 'archive'}
              </span>
              <span>
                {isArchived ? t('project:unarchiveProject', 'Khôi phục') : t('project:archiveProject', 'Lưu trữ')}
              </span>
            </button>
          </div>
        )}
      </div>

      {/* Tabs */}
      <div className="flex items-center gap-1 border-b border-outline-variant/30 text-sm">
        <button
          type="button"
          onClick={() => setActiveTab('overview')}
          className={`flex items-center gap-2 px-4 py-2.5 font-medium border-b-2 transition-colors ${
            activeTab === 'overview'
              ? 'border-primary text-primary'
              : 'border-transparent text-on-surface-variant hover:text-on-surface'
          }`}
        >
          <span className="material-symbols-outlined text-[18px]">dashboard</span>
          <span>{t('project:tabs.overview', 'Tổng quan & Tiến độ')}</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('kanban')}
          className={`flex items-center gap-2 px-4 py-2.5 font-medium border-b-2 transition-colors ${
            activeTab === 'kanban'
              ? 'border-primary text-primary'
              : 'border-transparent text-on-surface-variant hover:text-on-surface'
          }`}
        >
          <span className="material-symbols-outlined text-[18px]">view_kanban</span>
          <span>{t('common:nav.kanban', 'Bảng Kanban')}</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('tasks')}
          className={`flex items-center gap-2 px-4 py-2.5 font-medium border-b-2 transition-colors ${
            activeTab === 'tasks'
              ? 'border-primary text-primary'
              : 'border-transparent text-on-surface-variant hover:text-on-surface'
          }`}
        >
          <span className="material-symbols-outlined text-[18px]">check_circle</span>
          <span>{t('task:title', 'Công việc')}</span>
          {stats && (
            <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-surface-container-high text-on-surface-variant">
              {stats.total}
            </span>
          )}
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('sprints')}
          className={`flex items-center gap-2 px-4 py-2.5 font-medium border-b-2 transition-colors ${
            activeTab === 'sprints'
              ? 'border-primary text-primary'
              : 'border-transparent text-on-surface-variant hover:text-on-surface'
          }`}
        >
          <span className="material-symbols-outlined text-[18px]">flag</span>
          <span>{t('sprint:title', 'Quản lý Sprint')}</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('chat')}
          className={`flex items-center gap-2 px-4 py-2.5 font-medium border-b-2 transition-colors ${
            activeTab === 'chat'
              ? 'border-primary text-primary'
              : 'border-transparent text-on-surface-variant hover:text-on-surface'
          }`}
        >
          <span className="material-symbols-outlined text-[18px]">chat_bubble</span>
          <span>{t('common:nav.notesAndChat', 'Trò chuyện')}</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('meetings')}
          className={`flex items-center gap-2 px-4 py-2.5 font-medium border-b-2 transition-colors ${
            activeTab === 'meetings'
              ? 'border-primary text-primary'
              : 'border-transparent text-on-surface-variant hover:text-on-surface'
          }`}
        >
          <span className="material-symbols-outlined text-[18px]">video_chat</span>
          <span>{t('meeting:title', 'Cuộc họp')}</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveTab('members')}
          className={`flex items-center gap-2 px-4 py-2.5 font-medium border-b-2 transition-colors ${
            activeTab === 'members'
              ? 'border-primary text-primary'
              : 'border-transparent text-on-surface-variant hover:text-on-surface'
          }`}
        >
          <span className="material-symbols-outlined text-[18px]">group</span>
          <span>{t('project:tabs.members', 'Thành viên')}</span>
          <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-surface-container-high text-on-surface-variant">
            {project.members.length}
          </span>
        </button>

        {isPM && (
          <button
            type="button"
            onClick={() => setActiveTab('settings')}
            className={`flex items-center gap-2 px-4 py-2.5 font-medium border-b-2 transition-colors ${
              activeTab === 'settings'
                ? 'border-primary text-primary'
                : 'border-transparent text-on-surface-variant hover:text-on-surface'
            }`}
          >
            <span className="material-symbols-outlined text-[18px]">settings</span>
            <span>{t('project:tabs.settings', 'Cài đặt')}</span>
          </button>
        )}
      </div>

      {/* Tab 1: OVERVIEW & PROGRESS (FR-PRJ-10) */}
      {activeTab === 'overview' && (
        <div className="flex flex-col gap-6 animate-fade-in">
          {/* Progress KPI Cards */}
          <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
            <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1">
              <span className="text-[11px] font-medium text-on-surface-variant">
                {t('project:taskStats.total', 'Tổng số Task')}
              </span>
              <span className="text-2xl font-bold text-on-surface">{stats.total}</span>
            </div>

            <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1">
              <span className="text-[11px] font-medium text-on-surface-variant">
                {t('project:taskStats.todo', 'Cần làm')}
              </span>
              <span className="text-2xl font-bold text-on-surface">{stats.todo}</span>
            </div>

            <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1">
              <span className="text-[11px] font-medium text-secondary">
                {t('project:taskStats.inProgress', 'Đang làm')}
              </span>
              <span className="text-2xl font-bold text-secondary">{stats.inProgress}</span>
            </div>

            <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1">
              <span className="text-[11px] font-medium text-purple-600 dark:text-purple-400">
                {t('project:taskStats.review', 'Đang duyệt')}
              </span>
              <span className="text-2xl font-bold text-purple-600 dark:text-purple-400">
                {stats.review}
              </span>
            </div>

            <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1">
              <span className="text-[11px] font-medium text-emerald-600 dark:text-emerald-400">
                {t('project:taskStats.done', 'Hoàn thành')}
              </span>
              <span className="text-2xl font-bold text-emerald-600 dark:text-emerald-400">
                {stats.done}
              </span>
            </div>

            <div className="p-4 rounded-xl border border-outline-variant/40 bg-surface flex flex-col gap-1">
              <span className="text-[11px] font-medium text-amber-600 dark:text-amber-400">
                {t('project:taskStats.blocked', 'Bị nghẽn')}
              </span>
              <span className="text-2xl font-bold text-amber-600 dark:text-amber-400">
                {stats.blocked}
              </span>
            </div>
          </div>

          {/* Overall Progress Bar Card */}
          <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col gap-3">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-semibold text-on-surface">
                  {t('project:completionRate', 'Tỷ lệ hoàn thành công việc')}
                </h3>
                <p className="text-xs text-on-surface-variant">
                  {t('project:tasksCompletedMsg', '{{done}} / {{total}} Task đã được hoàn thành (Status: DONE)', {
                    done: stats.done,
                    total: stats.total,
                  })}
                </p>
              </div>
              <span className="text-2xl font-bold text-primary">{stats.completionPercent}%</span>
            </div>

            <div className="w-full h-3 rounded-full bg-surface-container-high overflow-hidden">
              <div
                className="h-full bg-primary transition-all duration-500 rounded-full"
                style={{ width: `${stats.completionPercent}%` }}
              />
            </div>
          </div>

          {/* Members Overview Preview Card */}
          <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col gap-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-sm font-semibold text-on-surface">
                  {t('project:members', 'Thành viên dự án')} ({project.members.length})
                </h3>
                <p className="text-xs text-on-surface-variant">
                  {t('project:membersSummarySubtitle', 'Danh sách thành viên tham gia thực hiện dự án')}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setActiveTab('members')}
                className="text-xs text-primary font-medium hover:underline"
              >
                {t('project:viewDetails', 'Xem chi tiết →')}
              </button>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3">
              {project.members.map((m) => (
                <div
                  key={m.id}
                  className="p-3 rounded-xl border border-outline-variant/30 bg-surface-container-lowest flex items-center gap-3"
                >
                  <div className="w-9 h-9 rounded-full bg-primary/10 text-primary font-semibold flex items-center justify-center text-xs overflow-hidden shrink-0">
                    {m.avatarUrl ? (
                      <img src={m.avatarUrl} alt={m.fullName} className="w-full h-full object-cover" />
                    ) : (
                      m.fullName.charAt(0).toUpperCase()
                    )}
                  </div>
                  <div className="overflow-hidden">
                    <p className="text-xs font-semibold text-on-surface truncate">{m.fullName}</p>
                    <span className="text-[10px] text-on-surface-variant block truncate">
                      {m.role === 'PROJECT_MANAGER'
                        ? t('project:roleProjectManager', 'Trưởng dự án (PM)')
                        : t('project:roleProjectMember', 'Thành viên')}
                    </span>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* Kanban Board Overview Card (FR-KANBAN-01 -> FR-KANBAN-06) */}
          <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="flex items-start gap-4">
              <div className="w-12 h-12 rounded-2xl bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 flex items-center justify-center shrink-0">
                <span className="material-symbols-outlined text-[28px]">view_kanban</span>
              </div>
              <div>
                <h3 className="text-sm font-semibold text-on-surface">
                  {t('task:kanban.cardTitle', 'Bảng Kanban tương tác thời gian thực')}
                </h3>
                <p className="text-xs text-on-surface-variant mt-0.5">
                  {t('task:kanban.cardSubtitle', 'Kéo thả chuyển trạng thái công việc và tự động đồng bộ tức thì qua WebSocket')}
                </p>
              </div>
            </div>

            <button
              type="button"
              onClick={() => setActiveTab('kanban')}
              className="px-4 py-2 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-semibold transition-colors flex items-center gap-1.5 self-start sm:self-auto shrink-0 motion-press"
            >
              <span>{t('task:kanban.openBoard', 'Mở Bảng Kanban')}</span>
              <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
            </button>
          </div>

          {/* Task Management Overview Card (FR-PRJ-02, FR-TASK-02) */}
          <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="flex items-start gap-4">
              <div className="w-12 h-12 rounded-2xl bg-blue-500/10 text-blue-600 dark:text-blue-400 flex items-center justify-center shrink-0">
                <span className="material-symbols-outlined text-[28px]">task_alt</span>
              </div>
              <div>
                <h3 className="text-sm font-semibold text-on-surface">
                  {t('task:title', 'Danh sách Công việc & Tác vụ')}
                </h3>
                <p className="text-xs text-on-surface-variant mt-0.5">
                  {t('task:subtitle', 'Theo dõi, phân công và kiểm soát tiến độ các công việc trong dự án')}
                </p>
              </div>
            </div>

            <button
              type="button"
              onClick={() => setActiveTab('tasks')}
              className="px-4 py-2 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-semibold transition-colors flex items-center gap-1.5 self-start sm:self-auto shrink-0 motion-press"
            >
              <span>{t('task:title', 'Xem công việc')}</span>
              <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
            </button>
          </div>

          {/* Sprint Management Overview Card (FR-PRJ-03, FR-SPR-02) */}
          <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="flex items-start gap-4">
              <div className="w-12 h-12 rounded-2xl bg-primary/10 text-primary flex items-center justify-center shrink-0">
                <span className="material-symbols-outlined text-[28px]">flag</span>
              </div>
              <div>
                <h3 className="text-sm font-semibold text-on-surface">
                  {t('sprint:title', 'Kế hoạch Sprint & Chu kỳ phát triển')}
                </h3>
                <p className="text-xs text-on-surface-variant mt-0.5">
                  {t('sprint:subtitle', 'Tổ chức các đợt phát triển theo Scrum, theo dõi mục tiêu và công việc dở dang')}
                </p>
              </div>
            </div>

            <button
              type="button"
              onClick={() => setActiveTab('sprints')}
              className="px-4 py-2 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-semibold transition-colors flex items-center gap-1.5 self-start sm:self-auto shrink-0 motion-press"
            >
              <span>{t('sprint:title', 'Quản lý Sprint')}</span>
              <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
            </button>
          </div>

          {/* Meeting Management Overview Card (FR-MEET-01, FR-AI-06) */}
          <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="flex items-start gap-4">
              <div className="w-12 h-12 rounded-2xl bg-rose-500/10 text-rose-600 dark:text-rose-400 flex items-center justify-center shrink-0">
                <span className="material-symbols-outlined text-[28px]">video_chat</span>
              </div>
              <div>
                <h3 className="text-sm font-semibold text-on-surface">
                  Cuộc họp dự án & Biên bản AI
                </h3>
                <p className="text-xs text-on-surface-variant mt-0.5">
                  Đàm thoại âm thanh/hình ảnh trực tiếp, tự động bóc tách Action Items và tạo Task vào Kanban
                </p>
              </div>
            </div>

            <button
              type="button"
              onClick={() => setActiveTab('meetings')}
              className="px-4 py-2 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-semibold transition-colors flex items-center gap-1.5 self-start sm:self-auto shrink-0 motion-press"
            >
              <span>Vào phòng họp</span>
              <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
            </button>
          </div>
        </div>
      )}

      {/* Tab: KANBAN BOARD (FR-KANBAN-01 -> FR-KANBAN-06) */}
      {activeTab === 'kanban' && (
        <KanbanBoardView
          projectId={projectId}
          isPM={isPM}
          isArchived={isArchived}
          members={project.members}
          currentUserId={currentUser?.id}
        />
      )}

      {/* Tab: TASKS (FR-TASK-01 -> FR-TASK-11, FR-SUBTASK-01 -> FR-SUBTASK-05) */}
      {activeTab === 'tasks' && (
        <TaskManagementView
          projectId={projectId}
          isPM={isPM}
          isArchived={isArchived}
          members={project.members}
          currentUserId={currentUser?.id}
        />
      )}

      {/* Tab: SPRINTS (FR-SPR-01 -> FR-SPR-08) */}
      {activeTab === 'sprints' && (
        <SprintManagementView
          projectId={projectId}
          isPM={isPM}
          isArchived={isArchived}
          members={project.members}
          currentUserId={currentUser?.id}
        />
      )}

      {/* Tab: CHAT & COLLABORATION (FR-CHAT-01 -> FR-CHAT-06) */}
      {activeTab === 'chat' && (
        <ProjectChatView
          projectId={projectId}
          projectName={project.name}
          members={project.members.map((m) => ({
            id: m.userId,
            fullName: m.fullName,
            email: m.email,
            avatarUrl: m.avatarUrl,
          }))}
        />
      )}

      {/* Tab: MEETINGS (FR-MEET-01 -> FR-MEET-06, FR-AI-06 -> FR-AI-10) */}
      {activeTab === 'meetings' && (
        <ProjectMeetingTab
          projectId={projectId}
          projectName={project.name}
          workspaceId={workspaceId}
          isPM={isPM}
          members={project.members}
        />
      )}

      {/* Tab 2: MEMBERS (FR-PRJ-07, FR-PRJ-08, FR-PRJ-09) */}
      {activeTab === 'members' && (
        <div className="flex flex-col gap-4 animate-fade-in">
          <div className="flex items-center justify-between gap-4">
            <div>
              <h3 className="text-base font-semibold text-on-surface">
                {t('project:members', 'Danh sách thành viên')} ({project.members.length})
              </h3>
              <p className="text-xs text-on-surface-variant">
                {t('project:membersSubtitle', 'Quản lý phân công và vai trò của các thành viên trong dự án')}
              </p>
            </div>

            {isPM && (
              <button
                type="button"
                onClick={() => setIsAddMemberModalOpen(true)}
                className="px-4 py-2 rounded-xl bg-primary text-on-primary font-medium text-xs hover:bg-primary/90 transition-colors flex items-center gap-1.5 shadow-sm motion-press"
              >
                <span className="material-symbols-outlined text-[16px]">person_add</span>
                <span>{t('project:addMember', 'Thêm thành viên')}</span>
              </button>
            )}
          </div>

          {/* Members Table */}
          <div className="rounded-2xl border border-outline-variant/40 bg-surface overflow-hidden shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-surface-container-low text-on-surface-variant font-semibold border-b border-outline-variant/30">
                  <tr>
                    <th className="py-3 px-4">{t('project:thMember', 'Thành viên')}</th>
                    <th className="py-3 px-4">{t('project:thEmail', 'Email')}</th>
                    <th className="py-3 px-4">{t('project:thRole', 'Vai trò trong dự án')}</th>
                    <th className="py-3 px-4">{t('project:thJoinedAt', 'Ngày tham gia')}</th>
                    {isPM && <th className="py-3 px-4 text-right">{t('project:thActions', 'Thao tác')}</th>}
                  </tr>
                </thead>
                <tbody className="divide-y divide-outline-variant/20">
                  {project.members.map((member) => {
                    const isMemberPM = member.role === 'PROJECT_MANAGER';

                    return (
                      <tr key={member.id} className="hover:bg-surface-container-lowest/80 transition-colors">
                        <td className="py-3 px-4">
                          <div className="flex items-center gap-3">
                            <div className="w-8 h-8 rounded-full bg-primary/10 text-primary font-semibold flex items-center justify-center text-xs overflow-hidden shrink-0">
                              {member.avatarUrl ? (
                                <img
                                  src={member.avatarUrl}
                                  alt={member.fullName}
                                  className="w-full h-full object-cover"
                                />
                              ) : (
                                member.fullName.charAt(0).toUpperCase()
                              )}
                            </div>
                            <span className="font-medium text-on-surface">{member.fullName}</span>
                          </div>
                        </td>

                        <td className="py-3 px-4 text-on-surface-variant">{member.email}</td>

                        <td className="py-3 px-4">
                          <span
                            className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-md font-semibold text-[11px] ${
                              isMemberPM
                                ? 'bg-primary/10 text-primary'
                                : 'bg-surface-container-high text-on-surface-variant'
                            }`}
                          >
                            <span className="material-symbols-outlined text-[14px]">
                              {isMemberPM ? 'shield_person' : 'person'}
                            </span>
                            {isMemberPM
                              ? t('project:roleProjectManager', 'Trưởng dự án')
                              : t('project:roleProjectMember', 'Thành viên')}
                          </span>
                        </td>

                        <td className="py-3 px-4 text-on-surface-variant">
                          {member.joinedAt ? new Date(member.joinedAt).toLocaleDateString() : '-'}
                        </td>

                        {isPM && (
                          <td className="py-3 px-4 text-right">
                            <div className="inline-flex items-center gap-1">
                              <button
                                type="button"
                                onClick={() => handleChangeRole(member.id, member.role)}
                                title={
                                  isMemberPM
                                    ? t('project:demoteToMember', 'Chuyển thành Thành viên thường')
                                    : t('project:promoteToPM', 'Nâng quyền thành Trưởng dự án')
                                }
                                className="px-2.5 py-1 rounded-lg border border-outline-variant/50 hover:bg-surface-container text-on-surface font-medium text-[11px] transition-colors"
                              >
                                {isMemberPM
                                  ? t('project:demoteBtn', 'Hạ quyền Member')
                                  : t('project:promoteBtn', 'Nâng quyền PM')}
                              </button>

                              <button
                                type="button"
                                onClick={() => handleRemoveMember(member.id, member.fullName)}
                                title={t('project:removeMember', 'Loại khỏi dự án')}
                                className="p-1 rounded-lg text-error hover:bg-error-container/20 transition-colors"
                              >
                                <span className="material-symbols-outlined text-[18px]">person_remove</span>
                              </button>
                            </div>
                          </td>
                        )}
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* Tab 3: SETTINGS (FR-PRJ-04, FR-PRJ-05, FR-PRJ-06) */}
      {activeTab === 'settings' && isPM && (
        <div className="flex flex-col gap-6 animate-fade-in max-w-2xl">
          {/* Edit Information Form */}
          <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface shadow-sm">
            <h3 className="text-base font-semibold text-on-surface mb-1">
              {t('project:editProject', 'Chỉnh sửa thông tin dự án')}
            </h3>
            <p className="text-xs text-on-surface-variant mb-4">
              {t('project:editProjectSubtitle', 'Cập nhật tên, mô tả và khung thời gian làm việc của dự án')}
            </p>

            {settingsSuccessMsg && (
              <div className="p-3 mb-4 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-emerald-700 dark:text-emerald-300 text-xs flex items-center gap-2">
                <span className="material-symbols-outlined text-[18px]">check_circle</span>
                <span>{settingsSuccessMsg}</span>
              </div>
            )}

            <form onSubmit={handleSaveSettings} className="flex flex-col gap-4">
              <div>
                <label className="block text-xs font-medium text-on-surface mb-1">
                  {t('project:projectName', 'Tên dự án')} <span className="text-primary">*</span>
                </label>
                <input
                  type="text"
                  required
                  minLength={2}
                  maxLength={100}
                  value={editName}
                  onChange={(e) => setEditName(e.target.value)}
                  className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-on-surface mb-1">
                  {t('project:projectDescription', 'Mô tả dự án')}
                </label>
                <textarea
                  rows={3}
                  maxLength={2000}
                  value={editDescription}
                  onChange={(e) => setEditDescription(e.target.value)}
                  className="w-full p-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors resize-none"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-on-surface mb-1">
                    {t('project:startDate', 'Ngày bắt đầu')} <span className="text-primary">*</span>
                  </label>
                  <input
                    type="date"
                    required
                    value={editStartDate}
                    onChange={(e) => setEditStartDate(e.target.value)}
                    className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
                  />
                </div>

                <div>
                  <label className="block text-xs font-medium text-on-surface mb-1">
                    {t('project:endDate', 'Ngày kết thúc')}
                  </label>
                  <input
                    type="date"
                    min={editStartDate}
                    value={editEndDate}
                    onChange={(e) => setEditEndDate(e.target.value)}
                    className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
                  />
                </div>
              </div>

              <div className="flex items-center justify-end gap-2 pt-2 border-t border-outline-variant/30">
                <button
                  type="submit"
                  disabled={isSavingSettings || !editName.trim()}
                  className="px-5 py-2 rounded-lg text-sm font-medium bg-primary text-on-primary hover:bg-primary/90 disabled:opacity-50 transition-colors flex items-center gap-2"
                >
                  {isSavingSettings && (
                    <span className="material-symbols-outlined text-[16px] animate-spin">
                      progress_activity
                    </span>
                  )}
                  {t('common:actions.save', 'Lưu thay đổi')}
                </button>
              </div>
            </form>
          </div>

          {/* Archive Status Toggle */}
          <div className="p-6 rounded-2xl border border-outline-variant/40 bg-surface shadow-sm flex items-center justify-between gap-4">
            <div>
              <h4 className="text-sm font-semibold text-on-surface">
                {isArchived ? t('project:unarchiveProject', 'Khôi phục dự án') : t('project:archiveProject', 'Lưu trữ dự án')}
              </h4>
              <p className="text-xs text-on-surface-variant mt-0.5">
                {isArchived
                  ? t('project:archiveNoticeArchived', 'Mở lại dự án để tiếp tục các hoạt động và tạo công việc mới.')
                  : t('project:archiveNoticeActive', 'Dự án đã lưu trữ vẫn xem được lịch sử nhưng sẽ bị hạn chế tạo mới công việc.')}
              </p>
            </div>
            <button
              type="button"
              onClick={handleToggleArchive}
              className="px-4 py-2 rounded-xl border border-outline-variant/60 bg-surface-container-low hover:bg-surface-container text-on-surface text-xs font-medium transition-colors shrink-0"
            >
              {isArchived ? t('project:unarchiveProject', 'Khôi phục dự án') : t('project:archiveProject', 'Lưu trữ dự án')}
            </button>
          </div>

          {/* Danger Zone: Delete Project */}
          <div className="p-6 rounded-2xl border border-error/30 bg-error-container/10 flex items-center justify-between gap-4">
            <div>
              <h4 className="text-sm font-semibold text-error">
                {t('project:deleteProject', 'Xóa dự án')}
              </h4>
              <p className="text-xs text-on-surface-variant mt-0.5">
                {t('project:deleteProjectDesc', 'Thao tác này sẽ xóa dự án cùng toàn bộ công việc và dữ liệu liên quan.')}
              </p>
            </div>
            <button
              type="button"
              onClick={handleDeleteProject}
              className="px-4 py-2 rounded-xl bg-error text-white text-xs font-medium hover:bg-error/90 transition-colors shrink-0 shadow-sm"
            >
              {t('project:deleteProject', 'Xóa dự án')}
            </button>
          </div>
        </div>
      )}

      {/* Add Member Modal */}
      <AddProjectMemberModal
        isOpen={isAddMemberModalOpen}
        workspaceId={workspaceId}
        projectId={projectId}
        existingMembers={project.members}
        onClose={() => setIsAddMemberModalOpen(false)}
        onSuccess={handleMemberAdded}
      />
    </div>
  );
};
