import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectDetail, ProjectSummary } from '@/features/project/types';
import { TaskManagementView } from './TaskManagementView';

interface WorkspaceTaskPageProps {
  workspaceId: string;
  isWorkspaceOwner: boolean;
  currentUserId?: string;
  onGoToProjects?: () => void;
}

export const WorkspaceTaskPage: React.FC<WorkspaceTaskPageProps> = ({
  workspaceId,
  isWorkspaceOwner,
  currentUserId,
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

        // Auto-select first project if available
        if (data.length > 0) {
          setSelectedProjectId(data[0].id);
        } else {
          setSelectedProjectId(null);
          setProjectDetail(null);
        }
      } catch (err: any) {
        if (!isMounted) return;
        setError(err?.response?.data?.message || err?.message || 'Không thể tải danh sách dự án');
      } finally {
        if (isMounted) setIsLoadingProjects(false);
      }
    };

    fetchProjects();
    return () => {
      isMounted = false;
    };
  }, [workspaceId]);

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
      } catch (err: any) {
        console.error('Error loading project detail for tasks view:', err);
      } finally {
        if (isMounted) setIsLoadingDetail(false);
      }
    };

    fetchDetail();
    return () => {
      isMounted = false;
    };
  }, [selectedProjectId]);

  if (isLoadingProjects) {
    return (
      <div className="py-20 flex flex-col items-center justify-center gap-3 text-on-surface-variant">
        <span className="material-symbols-outlined text-[36px] animate-spin text-primary">
          progress_activity
        </span>
        <span className="text-xs font-medium">Đang tải không gian làm việc...</span>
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
              {t('task:title', 'Quản lý công việc')}
            </h2>
            <p className="text-xs text-on-surface-variant mt-0.5">
              {t('task:subtitle', 'Theo dõi, phân công và kiểm soát tiến độ các công việc trong dự án')}
            </p>
          </div>
        </div>

        <div className="py-16 text-center rounded-2xl border border-dashed border-outline-variant/60 bg-surface-container-lowest/40 space-y-4 max-w-lg mx-auto p-8">
          <div className="w-14 h-14 rounded-2xl bg-primary/10 text-primary flex items-center justify-center mx-auto">
            <span className="material-symbols-outlined text-[32px]">folder_off</span>
          </div>
          <div>
            <h3 className="text-sm font-semibold text-on-surface">
              Chưa có Dự án nào trong Không gian làm việc
            </h3>
            <p className="text-xs text-on-surface-variant mt-1 leading-relaxed">
              Mỗi công việc (Task) trong TnTask cần được gắn với một Dự án cụ thể. Hãy tạo dự án trước để bắt đầu quản lý công việc và phân công nhiệm vụ.
            </p>
          </div>
          {onGoToProjects && (
            <button
              type="button"
              onClick={onGoToProjects}
              className="px-4 py-2 rounded-xl bg-primary text-on-primary text-xs font-semibold hover:bg-primary/90 transition-colors inline-flex items-center gap-1.5 shadow-sm motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span>Tạo hoặc xem Quản lý Dự án</span>
            </button>
          )}
        </div>
      </div>
    );
  }

  const isPM = projectDetail
    ? projectDetail.currentUserRole === 'PROJECT_MANAGER' || isWorkspaceOwner
    : isWorkspaceOwner;

  return (
    <div className="flex flex-col gap-6 animate-fade-in">
      {/* Top Project Selector Ribbon */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-3 border-b border-outline-variant/30">
        <div>
          <h2 className="text-xl font-semibold text-on-surface">
            {t('task:title', 'Quản lý công việc')}
          </h2>
          <p className="text-xs text-on-surface-variant mt-0.5">
            {t('task:subtitle', 'Theo dõi, phân công và kiểm soát tiến độ các công việc trong dự án')}
          </p>
        </div>

        {/* Project Switcher Tabs */}
        <div className="flex items-center gap-1.5 overflow-x-auto p-1 rounded-xl bg-surface-container-low border border-outline-variant/40 shrink-0">
          <span className="text-[11px] font-semibold text-outline px-2 uppercase tracking-wider shrink-0 flex items-center gap-1">
            <span className="material-symbols-outlined text-[14px]">folder</span>
            <span>Dự án:</span>
          </span>
          {projects.map((p) => {
            const isSelected = p.id === selectedProjectId;
            return (
              <button
                key={p.id}
                type="button"
                onClick={() => setSelectedProjectId(p.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium transition-all shrink-0 flex items-center gap-1.5 motion-press ${
                  isSelected
                    ? 'bg-surface text-primary font-semibold shadow-xs border border-outline-variant/30'
                    : 'text-on-surface-variant hover:text-on-surface hover:bg-surface-container'
                }`}
              >
                <span className="truncate max-w-[140px]">{p.name}</span>
                {isSelected && (
                  <span className="w-1.5 h-1.5 rounded-full bg-primary shrink-0" />
                )}
              </button>
            );
          })}
        </div>
      </div>

      {/* Main Task View for Selected Project */}
      {selectedProjectId && (
        isLoadingDetail ? (
          <div className="py-16 flex flex-col items-center justify-center gap-2 text-on-surface-variant">
            <span className="material-symbols-outlined text-[28px] animate-spin text-primary">
              progress_activity
            </span>
            <span className="text-xs">Đang tải dữ liệu công việc dự án...</span>
          </div>
        ) : (
          <TaskManagementView
            key={selectedProjectId}
            projectId={selectedProjectId}
            isPM={isPM}
            isArchived={projectDetail?.status === 'ARCHIVED'}
            members={projectDetail?.members || []}
            currentUserId={currentUserId}
          />
        )
      )}
    </div>
  );
};
