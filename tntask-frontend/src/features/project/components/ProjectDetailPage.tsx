import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { formatDateOnly, getDateLocale } from '@/shared/utils/dateLocale';
import { NotificationBell } from '@/features/notification';

import { projectApi } from '../api/projectApi';
import { ProjectDetail, ProjectMember, ProjectRole } from '../types';
import { AddProjectMemberModal } from './AddProjectMemberModal';
import { SprintManagementView } from '@/features/sprint/components/SprintManagementView';
import { TaskManagementView } from '@/features/task/components/TaskManagementView';
import { KanbanBoardView } from '@/features/task/components/KanbanBoardView';
import { TaskCalendarView } from '@/features/task/components/TaskCalendarView';
import { ProjectChatView } from '@/features/chat/components/ProjectChatView';
import { ProjectMeetingTab } from '@/features/meeting/components/ProjectMeetingTab';
import { ProjectDashboardView } from '@/features/dashboard/components/ProjectDashboardView';
import { ProjectActivityLogView } from '@/features/activitylog';
import { authApi } from '@/features/auth/api/authApi';
import { useConfirmDialog } from '@/shared/components/ConfirmModal';
import { extractErrorText, formatUiMessage, uiError, uiKey, type UiMessage } from '@/shared/utils/uiMessage';

interface ProjectDetailPageProps {
  projectId: string;
  workspaceId: string;
  isWorkspaceOwner: boolean;
  initialTab?: 'overview' | 'kanban' | 'calendar' | 'tasks' | 'sprints' | 'chat' | 'meetings' | 'activity' | 'members' | 'settings';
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
  const { t, i18n } = useTranslation(['project', 'common', 'sprint', 'task', 'meeting']);

  const [project, setProject] = useState<ProjectDetail | null>(null);
  const [activeTab, setActiveTab] = useState<'overview' | 'kanban' | 'calendar' | 'tasks' | 'sprints' | 'chat' | 'meetings' | 'activity' | 'members' | 'settings'>(initialTab || 'overview');
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<UiMessage | null>(null);
  const currentUser = authApi.getStoredUser();

  // Settings tab form states
  const [editName, setEditName] = useState('');
  const [editDescription, setEditDescription] = useState('');
  const [editStartDate, setEditStartDate] = useState('');
  const [editEndDate, setEditEndDate] = useState('');
  const [isSavingSettings, setIsSavingSettings] = useState(false);
  const [settingsSuccessMsg, setSettingsSuccessMsg] = useState<UiMessage | null>(null);

  // Modals
  const [isAddMemberModalOpen, setIsAddMemberModalOpen] = useState(false);
  const { confirm, ConfirmDialog } = useConfirmDialog();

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
    } catch (err) {
      setError(uiError(err, 'project:errors.loadDetail', 'Không thể tải chi tiết dự án'));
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
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [projectId, workspaceId]);

  if (isLoading) {
    return (
      <div className="flex-1 w-full max-w-7xl mx-auto p-8 flex flex-col items-center justify-center gap-3 text-on-surface-variant min-h-[400px]">
        <span className="material-symbols-outlined text-[36px] animate-spin text-primary">
          progress_activity
        </span>
        <span className="text-sm font-medium">{t('project:loadingDetail', 'Đang tải thông tin dự án...')}</span>
      </div>
    );
  }

  if (error || !project) {
    return (
      <div className="flex-1 w-full max-w-7xl mx-auto p-8 flex flex-col items-center justify-center gap-4 text-center">
        <div className="w-12 h-12 rounded-full bg-error-container/20 text-error flex items-center justify-center">
          <span className="material-symbols-outlined text-[24px]">error</span>
        </div>
        <p className="text-sm font-medium text-on-surface">{error ? formatUiMessage(t, error) : t('project:errors.notFound', 'Không tìm thấy dự án')}</p>
        <button
          type="button"
          onClick={onBack}
          className="px-4 py-2 rounded-xl bg-surface-container-high text-on-surface text-xs font-medium hover:bg-surface-container-highest transition-colors"
        >
          ← {t('project:backToList', 'Quay lại danh sách dự án')}
        </button>
      </div>
    );
  }

  const isPM = project.currentUserRole === 'PROJECT_MANAGER' || isWorkspaceOwner;
  const isArchived = project.status === 'ARCHIVED';
  // #8: tạm đình chỉ = chỉ đọc, các view con khóa thao tác ghi như khi lưu trữ
  const isSuspended = !!project.suspended;
  const isReadOnly = isArchived || isSuspended;
  const stats = project.taskStats;

  // Handle settings update
  const handleSaveSettings = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editName.trim()) return;

    if (editEndDate && editEndDate < editStartDate) {
      alert(t('project:endDateBeforeStartDate', 'Ngày kết thúc không thể trước ngày bắt đầu'));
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
      setSettingsSuccessMsg(uiKey('project:successUpdate', 'Cập nhật thông tin dự án thành công!'));
      onProjectUpdated?.();
      setTimeout(() => setSettingsSuccessMsg(null), 3000);
    } catch (err) {
      alert(extractErrorText(err) ?? t('project:errors.update', 'Lỗi khi cập nhật dự án'));
    } finally {
      setIsSavingSettings(false);
    }
  };

  // Handle archive/unarchive
  const handleToggleArchive = async () => {
    try {
      let updated: ProjectDetail;
      if (isArchived) {
        const ok = await confirm({
          title: t('project:unarchiveProject', 'Khôi phục dự án'),
          description: t('project:confirmUnarchive', 'Bạn có muốn mở lại dự án này để tiếp tục hoạt động?'),
          type: 'info',
          confirmLabel: t('common:actions.confirm', 'Xác nhận'),
        });
        if (!ok) return;
        updated = await projectApi.unarchiveProject(projectId);
      } else {
        const ok = await confirm({
          title: t('project:archiveProject', 'Lưu trữ dự án'),
          description: t('project:confirmArchive', 'Bạn có chắc chắn muốn lưu trữ dự án này? Thao tác tạo mới Sprint và Task sẽ bị hạn chế.'),
          type: 'warning',
          confirmLabel: t('project:archiveProject', 'Lưu trữ dự án'),
        });
        if (!ok) return;
        updated = await projectApi.archiveProject(projectId);
      }
      setProject(updated);
      onProjectUpdated?.();
    } catch (err) {
      alert(extractErrorText(err) ?? t('project:errors.action', 'Lỗi thao tác'));
    }
  };

  // Handle delete
  const handleDeleteProject = async () => {
    const ok = await confirm({
      title: t('project:deleteProject', 'Xóa dự án'),
      description: t('project:confirmDelete', 'Bạn có chắc chắn muốn xóa dự án này không? Toàn bộ Task, Sprint và dữ liệu liên quan sẽ bị xóa mềm.'),
      type: 'danger',
      confirmLabel: t('project:deleteProject', 'Xóa dự án'),
    });
    if (!ok) return;
    try {
      await projectApi.deleteProject(projectId);
      onProjectDeleted?.();
      onBack();
    } catch (err) {
      alert(extractErrorText(err) ?? t('project:errors.delete', 'Không thể xóa dự án'));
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
    } catch (err) {
      alert(extractErrorText(err) ?? t('project:errors.changeRole', 'Không thể đổi vai trò'));
    }
  };

  // Handle remove member (BR-PRJ-03)
  const handleRemoveMember = async (memberId: string, memberName: string) => {
    const ok = await confirm({
      title: t('project:removeMemberTitle', 'Loại thành viên'),
      description: t(
        'project:confirmRemoveMemberNamed',
        'Bạn có chắc chắn muốn loại "{{name}}" khỏi dự án? Toàn bộ công việc chưa hoàn thành của họ sẽ được chuyển về Chưa gán và đánh dấu Cần phân công lại.',
        { name: memberName }
      ),
      type: 'danger',
      confirmLabel: t('common:actions.confirm', 'Xác nhận loại'),
    });
    if (!ok) return;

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
    } catch (err) {
      alert(extractErrorText(err) ?? t('project:errors.removeMember', 'Không thể loại thành viên'));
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

      {/* #8: Banner tạm đình chỉ */}
      {isSuspended && (
        <div className="p-4 rounded-2xl border border-error/30 bg-error/5 text-error flex items-start gap-3">
          <span className="material-symbols-outlined text-[22px] shrink-0">block</span>
          <div className="flex flex-col gap-0.5 text-sm">
            <span className="font-semibold">
              {t('project:suspension.banner', 'Dự án đang bị Quản trị viên hệ thống tạm đình chỉ. Bạn chỉ có thể xem dữ liệu.')}
            </span>
            {project.suspensionReason && (
              <span className="text-on-surface-variant">
                {t('project:suspension.reason', 'Lý do: {{reason}}', { reason: project.suspensionReason })}
              </span>
            )}
          </div>
        </div>
      )}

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
                  {formatDateOnly(project.startDate, i18n.language)} {project.endDate ? `→ ${formatDateOnly(project.endDate, i18n.language)}` : ''}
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

            <button
              type="button"
              onClick={() => setActiveTab('settings')}
              title={t('project:tabs.settings', 'Cài đặt')}
              aria-label={t('project:tabs.settings', 'Cài đặt')}
              aria-pressed={activeTab === 'settings'}
              className={`w-9 h-9 rounded-xl border flex items-center justify-center transition-colors motion-press ${
                activeTab === 'settings'
                  ? 'border-primary bg-primary/10 text-primary'
                  : 'border-outline-variant/60 bg-surface-container-low hover:bg-surface-container text-on-surface-variant hover:text-on-surface'
              }`}
            >
              <span className="material-symbols-outlined text-[18px]">settings</span>
            </button>
          </div>
        )}
      </div>

      {/* Tabs: nhãn không ngắt dòng; hết chỗ thì cả tab xuống hàng mới (không cần cuộn ngang) */}
      <div>
        <div
          role="tablist"
          className="flex flex-wrap items-center gap-1 rounded-2xl border border-outline-variant/30 bg-surface-container-low p-1 text-sm"
        >
          {([
            { id: 'overview', icon: 'dashboard', label: t('project:tabs.overview', 'Tổng quan & Tiến độ'), badge: null },
            { id: 'kanban', icon: 'view_kanban', label: t('common:nav.kanban', 'Bảng Kanban'), badge: null },
            { id: 'calendar', icon: 'calendar_month', label: t('project:tabs.calendar', 'Lịch biểu'), badge: null },
            { id: 'tasks', icon: 'check_circle', label: t('task:title', 'Công việc'), badge: stats ? stats.total : null },
            { id: 'sprints', icon: 'flag', label: t('sprint:title', 'Quản lý Sprint'), badge: null },
            { id: 'chat', icon: 'chat_bubble', label: t('common:nav.notesAndChat', 'Trò chuyện'), badge: null },
            { id: 'meetings', icon: 'video_chat', label: t('meeting:title', 'Cuộc họp'), badge: null },
            { id: 'activity', icon: 'history', label: t('project:tabs.activity', 'Nhật ký'), badge: null },
            { id: 'members', icon: 'group', label: t('project:tabs.members', 'Thành viên'), badge: project.members.length },
          ] as { id: typeof activeTab; icon: string; label: string; badge: number | null }[]).map((tab) => {
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={isActive}
                onClick={() => setActiveTab(tab.id)}
                className={`flex shrink-0 items-center gap-2 whitespace-nowrap rounded-xl px-3.5 py-2 font-medium transition-all ${
                  isActive
                    ? 'bg-surface text-primary shadow-sm ring-1 ring-outline-variant/40'
                    : 'text-on-surface-variant hover:bg-surface/60 hover:text-on-surface'
                }`}
              >
                <span className="material-symbols-outlined text-[18px]">{tab.icon}</span>
                <span>{tab.label}</span>
                {tab.badge !== null && (
                  <span
                    className={`rounded-full px-1.5 text-[10px] leading-4 ${
                      isActive ? 'bg-primary/10 text-primary' : 'bg-surface-container-high text-on-surface-variant'
                    }`}
                  >
                    {tab.badge}
                  </span>
                )}
              </button>
            );
          })}
        </div>
      </div>

      {/* Tab 1: DASHBOARD OVERVIEW & PROGRESS (FR-PRJ-10, FR-DASH-01 -> FR-DASH-04) */}
      {activeTab === 'overview' && (
        <ProjectDashboardView
          projectId={projectId}
          isPM={isPM}
          initialStats={project.taskStats}
          activeSprintsCount={project.activeSprintsCount}
          overdueTasksCount={project.overdueTasksCount}
          onNavigateToTab={(tab) => setActiveTab(tab)}
        />
      )}

      {/* Tab: KANBAN BOARD (FR-KANBAN-01 -> FR-KANBAN-06) */}
      {activeTab === 'kanban' && (
        <KanbanBoardView
          projectId={projectId}
          isPM={isPM}
          isArchived={isReadOnly}
          members={project.members}
          currentUserId={currentUser?.id}
        />
      )}

      {/* Tab: CALENDAR VIEW (FR-TASK-12) */}
      {activeTab === 'calendar' && (
        <TaskCalendarView
          projectId={projectId}
          isPM={isPM}
          isArchived={isReadOnly}
          members={project.members}
          currentUserId={currentUser?.id}
        />
      )}

      {/* Tab: TASKS (FR-TASK-01 -> FR-TASK-11, FR-SUBTASK-01 -> FR-SUBTASK-05) */}
      {activeTab === 'tasks' && (
        <TaskManagementView
          projectId={projectId}
          isPM={isPM}
          isArchived={isReadOnly}
          members={project.members}
          currentUserId={currentUser?.id}
        />
      )}

      {/* Tab: SPRINTS (FR-SPR-01 -> FR-SPR-08) */}
      {activeTab === 'sprints' && (
        <SprintManagementView
          projectId={projectId}
          isPM={isPM}
          isArchived={isReadOnly}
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

      {/* Tab: ACTIVITY LOG (Mục 3.13, FR-LOG-01 -> FR-LOG-03) */}
      {activeTab === 'activity' && (
        <ProjectActivityLogView
          projectId={projectId}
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
                          {member.joinedAt ? new Date(member.joinedAt).toLocaleDateString(getDateLocale(i18n.language)) : '-'}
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
                <span>{formatUiMessage(t, settingsSuccessMsg)}</span>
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

      {/* Confirmation Dialog */}
      <ConfirmDialog />
    </div>
  );
};
