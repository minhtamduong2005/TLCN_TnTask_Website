import React, { useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { formatDateOnly } from '@/shared/utils/dateLocale';
import { projectApi } from '../api/projectApi';
import { ProjectDetail, ProjectStatus, ProjectSummary } from '../types';
import { CreateProjectModal } from './CreateProjectModal';
import { useConfirmDialog } from '@/shared/components/ConfirmModal';
import { extractErrorText, formatUiMessage, uiError, type UiMessage } from '@/shared/utils/uiMessage';

interface ProjectListPageProps {
  workspaceId: string;
  isManager: boolean;
  onCreateWorkspace?: () => void;
  onSelectProject: (projectId: string) => void;
}

export const ProjectListPage: React.FC<ProjectListPageProps> = ({
  workspaceId,
  isManager,
  onCreateWorkspace,
  onSelectProject,
}) => {
  const { t, i18n } = useTranslation(['project', 'common', 'workspace']);

  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<UiMessage | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | ProjectStatus>('ALL');

  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [actionMenuProjectId, setActionMenuProjectId] = useState<string | null>(null);
  const { confirm, ConfirmDialog } = useConfirmDialog();

  const fetchProjects = async () => {
    if (!workspaceId) {
      setIsLoading(false);
      setProjects([]);
      return;
    }

    setIsLoading(true);
    setError(null);
    try {
      const data = await projectApi.getWorkspaceProjects(
        workspaceId,
        statusFilter === 'ALL' ? undefined : statusFilter
      );
      setProjects(data);
    } catch (err) {
      setError(uiError(err, 'project:errors.loadList', 'Không thể tải danh sách dự án'));
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (workspaceId) {
      fetchProjects();
    } else {
      setIsLoading(false);
      setProjects([]);
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [workspaceId, statusFilter]);

  const handleCreateSuccess = (created: ProjectDetail) => {
    fetchProjects();
    onSelectProject(created.id);
  };

  const handleArchiveToggle = async (e: React.MouseEvent, project: ProjectSummary) => {
    e.stopPropagation();
    try {
      if (project.status === 'ACTIVE') {
        const ok = await confirm({
          title: t('project:archiveProject', 'Lưu trữ dự án'),
          description: t('project:confirmArchive', 'Bạn có chắc chắn muốn lưu trữ dự án này? Thao tác tạo mới Sprint và Task sẽ bị hạn chế.'),
          type: 'warning',
          confirmLabel: t('project:archiveProject', 'Lưu trữ dự án'),
        });
        if (!ok) return;
        await projectApi.archiveProject(project.id);
      } else {
        const ok = await confirm({
          title: t('project:unarchiveProject', 'Khôi phục dự án'),
          description: t('project:confirmUnarchive', 'Bạn có muốn mở lại dự án này để tiếp tục hoạt động?'),
          type: 'info',
          confirmLabel: t('common:actions.confirm', 'Xác nhận'),
        });
        if (!ok) return;
        await projectApi.unarchiveProject(project.id);
      }
      fetchProjects();
    } catch (err) {
      alert(extractErrorText(err) ?? t('project:errors.action', 'Thao tác thất bại'));
    }
  };

  const handleDelete = async (e: React.MouseEvent, projectId: string) => {
    e.stopPropagation();
    const ok = await confirm({
      title: t('project:deleteProject', 'Xóa dự án'),
      description: t('project:confirmDelete', 'Bạn có chắc chắn muốn xóa dự án này không? Toàn bộ Task, Sprint và dữ liệu liên quan sẽ bị xóa mềm.'),
      type: 'danger',
      confirmLabel: t('project:deleteProject', 'Xóa dự án'),
    });
    if (!ok) return;
    try {
      await projectApi.deleteProject(projectId);
      fetchProjects();
    } catch (err) {
      alert(extractErrorText(err) ?? t('project:errors.delete', 'Không thể xóa dự án'));
    }
  };

  const filteredProjects = useMemo(() => {
    return projects.filter((p) => {
      const matchesSearch =
        p.name.toLowerCase().includes(searchQuery.toLowerCase()) ||
        (p.description && p.description.toLowerCase().includes(searchQuery.toLowerCase()));
      return matchesSearch;
    });
  }, [projects, searchQuery]);

  return (
    <div className="flex-1 w-full flex flex-col gap-5 animate-fade-in">
      {/* Top Banner / Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 pb-4 border-b border-outline-variant/30">
        <div>
          <div className="flex items-center gap-2 text-primary font-medium text-xs uppercase tracking-wider mb-1">
            <span className="material-symbols-outlined text-[16px]">folder_copy</span>
            <span>{t('project:title', 'Quản lý Dự án')}</span>
          </div>
          <h1 className="text-2xl font-bold text-on-surface tracking-tight">
            {t('project:title', 'Dự án trong Không gian làm việc')}
          </h1>
          <p className="text-xs text-on-surface-variant mt-1">
            {t('project:subtitle', 'Tổ chức công việc theo từng dự án độc lập trong Không gian làm việc')}
          </p>
        </div>

        {workspaceId && isManager && (
          <button
            type="button"
            onClick={() => setIsCreateModalOpen(true)}
            className="self-start md:self-auto px-4 py-2.5 rounded-xl bg-primary text-on-primary font-medium text-sm hover:bg-primary/90 transition-all shadow-sm hover:shadow flex items-center gap-2 motion-press"
          >
            <span className="material-symbols-outlined text-[18px]">add</span>
            <span>{t('project:createProject', 'Tạo dự án mới')}</span>
          </button>
        )}

        {!workspaceId && onCreateWorkspace && (
          <button
            type="button"
            onClick={onCreateWorkspace}
            className="self-start md:self-auto px-4 py-2.5 rounded-xl bg-primary text-on-primary font-medium text-sm hover:bg-primary/90 transition-all shadow-sm hover:shadow flex items-center gap-2 motion-press"
          >
            <span className="material-symbols-outlined text-[18px]">domain_add</span>
            <span>{t('workspace:createModal.title', 'Tạo không gian làm việc')}</span>
          </button>
        )}
      </div>

      {/* Filter and Search Bar */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3">
        {/* Search */}
        <div className="relative flex-1 max-w-md">
          <span className="material-symbols-outlined absolute left-3 top-1/2 -translate-y-1/2 text-[18px] text-on-surface-variant">
            search
          </span>
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder={t('project:searchPlaceholder', 'Tìm kiếm dự án theo tên...')}
            className="w-full h-10 pl-9 pr-3 rounded-xl border border-outline-variant/50 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
          />
        </div>

        {/* Status Filter Tabs */}
        <div className="flex items-center p-1 bg-surface-container-low rounded-xl border border-outline-variant/30 text-xs">
          <button
            type="button"
            onClick={() => setStatusFilter('ALL')}
            className={`px-3 py-1.5 rounded-lg transition-colors font-medium ${
              statusFilter === 'ALL'
                ? 'bg-surface text-on-surface shadow-2xs'
                : 'text-on-surface-variant hover:text-on-surface'
            }`}
          >
            {t('project:filterAll', 'Tất cả')}
          </button>
          <button
            type="button"
            onClick={() => setStatusFilter('ACTIVE')}
            className={`px-3 py-1.5 rounded-lg transition-colors font-medium ${
              statusFilter === 'ACTIVE'
                ? 'bg-surface text-on-surface shadow-2xs'
                : 'text-on-surface-variant hover:text-on-surface'
            }`}
          >
            {t('project:filterActive', 'Đang hoạt động')}
          </button>
          <button
            type="button"
            onClick={() => setStatusFilter('ARCHIVED')}
            className={`px-3 py-1.5 rounded-lg transition-colors font-medium ${
              statusFilter === 'ARCHIVED'
                ? 'bg-surface text-on-surface shadow-2xs'
                : 'text-on-surface-variant hover:text-on-surface'
            }`}
          >
            {t('project:filterArchived', 'Đã lưu trữ')}
          </button>
        </div>
      </div>

      {/* Project Cards Grid */}
      {!workspaceId ? (
        <div className="py-16 text-center bg-surface-container-lowest rounded-2xl border border-outline-variant/30 p-8 flex flex-col items-center justify-center animate-fade-in">
          <div className="w-14 h-14 rounded-2xl bg-primary/10 text-primary flex items-center justify-center mb-3">
            <span className="material-symbols-outlined text-[32px]">domain_add</span>
          </div>
          <h3 className="text-base font-semibold text-on-surface">
            {t('project:noWorkspaceTitle', 'Chưa có Không gian làm việc')}
          </h3>
          <p className="text-xs text-on-surface-variant mt-1 max-w-md">
            {t('project:noWorkspaceDesc', 'Mỗi Dự án bắt buộc phải thuộc về một Không gian làm việc. Hãy tạo hoặc tham gia Không gian làm việc để bắt đầu tạo và quản lý các dự án.')}
          </p>
          {onCreateWorkspace && (
            <button
              type="button"
              onClick={onCreateWorkspace}
              className="mt-4 px-4 py-2 rounded-xl bg-primary text-on-primary font-medium text-xs hover:bg-primary/90 transition-colors flex items-center gap-2 shadow-sm motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span>{t('workspace:createModal.title', 'Tạo không gian làm việc')}</span>
            </button>
          )}
        </div>
      ) : isLoading ? (
        <div className="py-20 flex flex-col items-center justify-center gap-3 text-on-surface-variant">
          <span className="material-symbols-outlined text-[36px] animate-spin text-primary">
            progress_activity
          </span>
          <span className="text-sm font-medium">{t('project:loadingList', 'Đang tải danh sách dự án...')}</span>
        </div>
      ) : error ? (
        <div className="p-4 rounded-xl bg-error-container/20 border border-error/30 text-error text-sm flex items-center justify-between">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined">error</span>
            <span>{formatUiMessage(t, error)}</span>
          </div>
          <button
            type="button"
            onClick={fetchProjects}
            className="px-3 py-1 rounded bg-error/10 text-error hover:bg-error/20 font-medium text-xs transition-colors"
          >
            {t('project:retry', 'Thử lại')}
          </button>
        </div>
      ) : filteredProjects.length === 0 ? (
        <div className="py-16 text-center bg-surface-container-lowest rounded-2xl border border-outline-variant/30 p-8 flex flex-col items-center justify-center">
          <div className="w-14 h-14 rounded-2xl bg-primary/10 text-primary flex items-center justify-center mb-3">
            <span className="material-symbols-outlined text-[32px]">folder_open</span>
          </div>
          <h3 className="text-base font-semibold text-on-surface">
            {searchQuery ? t('project:noProjectsMatch', 'Không tìm thấy dự án phù hợp') : t('project:noProjects', 'Chưa có dự án nào')}
          </h3>
          <p className="text-xs text-on-surface-variant mt-1 max-w-md">
            {searchQuery
              ? t('project:checkSearchOrFilter', 'Vui lòng kiểm tra lại từ khóa tìm kiếm hoặc đổi bộ lọc trạng thái.')
              : t('project:createFirstProject', 'Tạo dự án đầu tiên để bắt đầu quản lý công việc và phân công thành viên.')}
          </p>
          {isManager && !searchQuery && (
            <button
              type="button"
              onClick={() => setIsCreateModalOpen(true)}
              className="mt-4 px-4 py-2 rounded-xl bg-primary text-on-primary font-medium text-xs hover:bg-primary/90 transition-colors flex items-center gap-2"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span>{t('project:createProject', 'Tạo dự án mới')}</span>
            </button>
          )}
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          {filteredProjects.map((project) => {
            const isArchived = project.status === 'ARCHIVED';
            const stats = project.taskStats;
            const isPM = project.currentUserRole === 'PROJECT_MANAGER' || isManager;

            return (
              <div
                key={project.id}
                onClick={() => onSelectProject(project.id)}
                className={`group relative flex flex-col justify-between p-5 rounded-2xl border bg-surface transition-all duration-200 cursor-pointer hover:shadow-md ${
                  isArchived
                    ? 'border-outline-variant/40 opacity-80 hover:opacity-100 bg-surface-container-lowest/50'
                    : 'border-outline-variant/40 hover:border-primary/50'
                }`}
              >
                <div>
                  {/* Top Bar: Status Badge + Actions */}
                  <div className="flex items-center justify-between gap-2 mb-3">
                    <div className="flex items-center gap-1.5 flex-wrap">
                      <span
                        className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] font-semibold tracking-wide ${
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

                      {project.currentUserRole && (
                        <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-surface-container-high text-on-surface-variant">
                          {project.currentUserRole === 'PROJECT_MANAGER'
                            ? 'PM'
                            : 'Member'}
                        </span>
                      )}
                    </div>

                    {isPM && (
                      <div className="relative">
                        <button
                          type="button"
                          onClick={(e) => {
                            e.stopPropagation();
                            setActionMenuProjectId(
                              actionMenuProjectId === project.id ? null : project.id
                            );
                          }}
                          className="p-1 rounded-lg hover:bg-surface-container-high text-on-surface-variant transition-colors"
                        >
                          <span className="material-symbols-outlined text-[18px]">more_vert</span>
                        </button>

                        {actionMenuProjectId === project.id && (
                          <div
                            onClick={(e) => e.stopPropagation()}
                            className="absolute right-0 top-8 z-30 w-44 rounded-xl bg-surface border border-outline-variant/40 shadow-xl py-1 text-xs"
                          >
                            <button
                              type="button"
                              onClick={() => {
                                setActionMenuProjectId(null);
                                onSelectProject(project.id);
                              }}
                              className="w-full text-left px-3 py-2 hover:bg-surface-container text-on-surface flex items-center gap-2"
                            >
                              <span className="material-symbols-outlined text-[16px]">visibility</span>
                              <span>{t('project:viewDetails', 'Xem chi tiết')}</span>
                            </button>

                            <button
                              type="button"
                              onClick={(e) => {
                                setActionMenuProjectId(null);
                                handleArchiveToggle(e, project);
                              }}
                              className="w-full text-left px-3 py-2 hover:bg-surface-container text-on-surface flex items-center gap-2"
                            >
                              <span className="material-symbols-outlined text-[16px]">
                                {isArchived ? 'unarchive' : 'archive'}
                              </span>
                              <span>
                                {isArchived
                                  ? t('project:unarchiveProject', 'Khôi phục dự án')
                                  : t('project:archiveProject', 'Lưu trữ dự án')}
                              </span>
                            </button>

                            <div className="my-1 border-t border-outline-variant/30" />

                            <button
                              type="button"
                              onClick={(e) => {
                                setActionMenuProjectId(null);
                                handleDelete(e, project.id);
                              }}
                              className="w-full text-left px-3 py-2 hover:bg-error-container/20 text-error flex items-center gap-2"
                            >
                              <span className="material-symbols-outlined text-[16px]">delete</span>
                              <span>{t('project:deleteProject', 'Xóa dự án')}</span>
                            </button>
                          </div>
                        )}
                      </div>
                    )}
                  </div>

                  {/* Title & Description */}
                  <h3 className="text-base font-bold text-on-surface group-hover:text-primary transition-colors line-clamp-1 mb-1">
                    {project.name}
                  </h3>
                  <p className="text-xs text-on-surface-variant line-clamp-2 min-h-[32px] mb-4">
                    {project.description || t('project:noDescription', 'Chưa có mô tả cho dự án này.')}
                  </p>

                  {/* Progress Bar (FR-PRJ-10) */}
                  <div className="space-y-1.5 mb-4">
                    <div className="flex items-center justify-between text-[11px] text-on-surface-variant">
                      <span>{t('project:progress', 'Tiến độ')}</span>
                      <span className="font-semibold text-on-surface">
                        {stats.completionPercent}%
                      </span>
                    </div>
                    <div className="w-full h-1.5 rounded-full bg-surface-container-high overflow-hidden">
                      <div
                        className="h-full bg-primary transition-all duration-300"
                        style={{ width: `${stats.completionPercent}%` }}
                      />
                    </div>
                  </div>

                  {/* Task Stat Badges */}
                  <div className="flex items-center gap-2 flex-wrap text-[11px] mb-4">
                    <div className="px-2 py-0.5 rounded-md bg-surface-container text-on-surface-variant font-medium flex items-center gap-1">
                      <span className="material-symbols-outlined text-[14px]">task_alt</span>
                      <span>
                        {stats.done}/{stats.total} {t('project:tasks', 'Task')}
                      </span>
                    </div>

                    {stats.inProgress > 0 && (
                      <div className="px-2 py-0.5 rounded-md bg-secondary-container/50 text-on-secondary-container font-medium">
                        {stats.inProgress} {t('project:inProgressBadge', 'đang làm')}
                      </div>
                    )}

                    {stats.blocked > 0 && (
                      <div className="px-2 py-0.5 rounded-md bg-amber-500/10 text-amber-700 dark:text-amber-300 font-medium">
                        {stats.blocked} {t('project:blockedBadge', 'nghẽn')}
                      </div>
                    )}
                  </div>
                </div>

                {/* Footer: Dates & Member Count */}
                <div className="pt-3 border-t border-outline-variant/30 flex items-center justify-between text-[11px] text-on-surface-variant">
                  <div className="flex items-center gap-1">
                    <span className="material-symbols-outlined text-[14px]">calendar_today</span>
                    <span>
                      {formatDateOnly(project.startDate, i18n.language)}
                      {project.endDate ? ` → ${formatDateOnly(project.endDate, i18n.language)}` : ''}
                    </span>
                  </div>

                  <div className="flex items-center gap-1 font-medium text-on-surface">
                    <span className="material-symbols-outlined text-[14px] text-on-surface-variant">
                      group
                    </span>
                    <span>{t('project:memberCount', '{{count}} thành viên', { count: project.memberCount })}</span>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Create Modal */}
      <CreateProjectModal
        isOpen={isCreateModalOpen}
        workspaceId={workspaceId}
        onClose={() => setIsCreateModalOpen(false)}
        onSuccess={handleCreateSuccess}
      />

      {/* Confirmation Dialog */}
      <ConfirmDialog />
    </div>
  );
};
