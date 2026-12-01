import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectDetail, ProjectSummary } from '@/features/project/types';
import { TaskCalendarView } from './TaskCalendarView';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface WorkspaceCalendarPageProps {
  workspaceId: string;
  isWorkspaceOwner: boolean;
  currentUserId?: string;
  initialProjectId?: string;
  onGoToProjects?: () => void;
}

export const WorkspaceCalendarPage: React.FC<WorkspaceCalendarPageProps> = ({
  workspaceId,
  isWorkspaceOwner,
  currentUserId,
  initialProjectId,
  onGoToProjects,
}) => {
  const { t } = useTranslation(['task', 'project', 'common']);

  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [selectedProjectId, setSelectedProjectId] = useState<string | null>(null);
  const [projectDetail, setProjectDetail] = useState<ProjectDetail | null>(null);
  const [isLoadingProjects, setIsLoadingProjects] = useState(true);
  const [isLoadingDetail, setIsLoadingDetail] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // 1. Fetch accessible projects in this workspace
  useEffect(() => {
    let isMounted = true;
    const fetchProjects = async () => {
      if (!workspaceId) {
        setProjects([]);
        setSelectedProjectId(null);
        setIsLoadingProjects(false);
        return;
      }

      setIsLoadingProjects(true);
      setError(null);
      try {
        const data = await projectApi.getWorkspaceProjects(workspaceId, 'ACTIVE');
        if (!isMounted) return;
        setProjects(data);

        // Auto-select: ưu tiên dự án được chọn lần cuối cùng
        const lastSelected =
          initialProjectId ||
          (workspaceId ? localStorage.getItem(`tntask_last_project_${workspaceId}`) : null) ||
          localStorage.getItem('tntask_last_selected_project');

        const matched = data.find((p) => p.id === lastSelected);
        if (matched) {
          setSelectedProjectId(matched.id);
        } else if (data.length > 0) {
          setSelectedProjectId(data[0].id);
        } else {
          setSelectedProjectId(null);
          setProjectDetail(null);
        }
      } catch (err) {
        if (!isMounted) return;
        setError(
          extractErrorText(err) ??
            t('common:errorOccurred', 'Không thể tải danh sách dự án')
        );
      } finally {
        if (isMounted) setIsLoadingProjects(false);
      }
    };

    fetchProjects();
    return () => {
      isMounted = false;
    };
  // eslint-disable-next-line react-hooks/exhaustive-deps -- chỉ nạp lại khi đổi workspace/dự án, không nạp lại khi đổi ngôn ngữ
  }, [workspaceId, initialProjectId]);

  // 2. Fetch project detail whenever selectedProjectId changes
  useEffect(() => {
    let isMounted = true;
    const fetchDetail = async () => {
      if (!selectedProjectId) {
        setProjectDetail(null);
        return;
      }

      setIsLoadingDetail(true);
      try {
        const detail = await projectApi.getProjectDetail(selectedProjectId);
        if (!isMounted) return;
        setProjectDetail(detail);
      } catch (err) {
        console.error('Error loading project detail for calendar:', err);
      } finally {
        if (isMounted) setIsLoadingDetail(false);
      }
    };

    fetchDetail();
    return () => {
      isMounted = false;
    };
  }, [selectedProjectId]);

  const handleSelectProject = (newProjectId: string) => {
    setSelectedProjectId(newProjectId);
    if (workspaceId) {
      localStorage.setItem(`tntask_last_project_${workspaceId}`, newProjectId);
    }
    localStorage.setItem('tntask_last_selected_project', newProjectId);
  };

  if (isLoadingProjects) {
    return (
      <div className="py-20 flex flex-col items-center justify-center gap-3 text-on-surface-variant">
        <span className="material-symbols-outlined text-[36px] animate-spin text-primary">
          progress_activity
        </span>
        <span className="text-xs font-medium">{t('common:loading', 'Đang tải...')}</span>
      </div>
    );
  }

  if (error) {
    return (
      <div className="py-16 text-center text-error space-y-2">
        <span className="material-symbols-outlined text-[36px]">error</span>
        <p className="text-xs font-medium">{error}</p>
      </div>
    );
  }

  // If no projects in workspace
  if (projects.length === 0) {
    return (
      <div className="flex flex-col gap-6 animate-fade-in">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div>
            <h2 className="text-xl font-semibold text-on-surface">
              {t('common:nav.calendar', 'Lịch biểu')}
            </h2>
            <p className="text-xs text-on-surface-variant mt-0.5">
              {t('task:calendar.subtitle', 'Theo dõi hạn chót và phân bổ công việc theo dòng thời gian')}
            </p>
          </div>
        </div>

        <div className="py-16 text-center rounded-2xl border border-dashed border-outline-variant/60 bg-surface-container-lowest/40 space-y-4 max-w-lg mx-auto p-8">
          <div className="w-14 h-14 rounded-2xl bg-primary/10 text-primary flex items-center justify-center mx-auto">
            <span className="material-symbols-outlined text-[32px]">calendar_month</span>
          </div>
          <div>
            <h3 className="text-sm font-semibold text-on-surface">
              {t('project:emptyInWorkspace', 'Chưa có Dự án nào trong Không gian làm việc')}
            </h3>
            <p className="text-xs text-on-surface-variant mt-1 leading-relaxed">
              {t(
                'task:calendar.emptyProjectDesc',
                'Lịch biểu công việc theo dõi hạn chót theo từng Dự án cụ thể. Hãy chọn hoặc tạo một dự án để xem lịch.'
              )}
            </p>
          </div>
          {onGoToProjects && (
            <button
              type="button"
              onClick={onGoToProjects}
              className="px-4 py-2 rounded-xl bg-primary text-on-primary text-xs font-semibold hover:bg-primary/90 transition-colors inline-flex items-center gap-1.5 shadow-sm motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span>{t('project:goToProjects', 'Tạo hoặc xem Quản lý Dự án')}</span>
            </button>
          )}
        </div>
      </div>
    );
  }

  const isPM = projectDetail
    ? projectDetail.currentUserRole === 'PROJECT_MANAGER' || isWorkspaceOwner
    : isWorkspaceOwner;
  const isArchived = projectDetail?.status === 'ARCHIVED';

  return (
    <div className="flex flex-col gap-6 animate-fade-in">
      {/* Top Project Selector Ribbon */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-3 border-b border-outline-variant/30">
        <div>
          <h2 className="text-xl font-semibold text-on-surface">
            {t('common:nav.calendar', 'Lịch biểu')}
          </h2>
          <p className="text-xs text-on-surface-variant mt-0.5">
            {t('task:calendar.subtitle', 'Theo dõi hạn chót và phân bổ công việc theo dòng thời gian')}
          </p>
        </div>

        {/* Project Selector Dropdown */}
        <div className="flex items-center gap-2 shrink-0">
          <label
            htmlFor="calendar-project-select"
            className="text-[11px] font-bold text-outline uppercase tracking-wider shrink-0 flex items-center gap-1.5"
          >
            <span className="material-symbols-outlined text-[16px] text-primary">folder_open</span>
            <span>{t('project:single', 'Dự án')}:</span>
          </label>
          <div className="relative min-w-[200px] sm:min-w-[260px]">
            <select
              id="calendar-project-select"
              value={selectedProjectId || ''}
              onChange={(e) => handleSelectProject(e.target.value)}
              className="w-full appearance-none pl-3.5 pr-9 py-2 rounded-xl bg-surface border border-outline-variant/60 hover:border-primary/60 focus:border-primary focus:outline-none focus:ring-2 focus:ring-primary/20 text-xs font-semibold text-on-surface transition-all cursor-pointer shadow-2xs"
            >
              {projects.map((p) => (
                <option key={p.id} value={p.id} className="text-xs py-1.5 bg-surface text-on-surface">
                  {p.name} {p.taskStats ? `(${p.taskStats.total} ${t('project:tasks', 'Task')})` : ''}
                </option>
              ))}
            </select>
            <span className="material-symbols-outlined absolute right-2.5 top-1/2 -translate-y-1/2 text-[18px] text-outline pointer-events-none">
              unfold_more
            </span>
          </div>
        </div>
      </div>

      {/* Selected Project Calendar View */}
      {selectedProjectId && (
        <>
          {isLoadingDetail && !projectDetail ? (
            <div className="py-20 flex flex-col items-center justify-center gap-3 text-on-surface-variant">
              <span className="material-symbols-outlined text-[32px] animate-spin text-primary">
                progress_activity
              </span>
              <span className="text-xs font-medium">
                {t('common:loading', 'Đang tải dữ liệu lịch của dự án...')}
              </span>
            </div>
          ) : (
            <TaskCalendarView
              projectId={selectedProjectId}
              isPM={isPM}
              isArchived={isArchived}
              members={projectDetail?.members || []}
              currentUserId={currentUserId}
            />
          )}
        </>
      )}
    </div>
  );
};
