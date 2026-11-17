import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectSummary } from '@/features/project/types';
import { ProjectChatView } from './ProjectChatView';

interface WorkspaceChatHubProps {
  workspaceId: string;
  selectedProjectId: string | null;
  onSelectProject: (projectId: string | null) => void;
}

export const WorkspaceChatHub: React.FC<WorkspaceChatHubProps> = ({
  workspaceId,
  selectedProjectId,
  onSelectProject,
}) => {
  const { t } = useTranslation(['chat', 'common']);
  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');

  useEffect(() => {
    if (!workspaceId) return;
    setIsLoading(true);
    projectApi
      .getWorkspaceProjects(workspaceId, 'ACTIVE')
      .then((data) => setProjects(data))
      .catch((err) => console.error('Failed to load projects for chat hub:', err))
      .finally(() => setIsLoading(false));
  }, [workspaceId]);

  const filteredProjects = projects.filter((p) =>
    p.name.toLowerCase().includes(searchQuery.toLowerCase())
  );

  const currentProject = projects.find((p) => p.id === selectedProjectId);

  // If a project is selected, render full project chat view with header switcher
  if (selectedProjectId) {
    return (
      <div className="h-[calc(100vh-125px)] flex flex-col animate-fade-in">
        {/* Hub Bar */}
        <div className="flex items-center justify-between pb-3 mb-2 border-b border-outline-variant/30">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => onSelectProject(null)}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-surface-container hover:bg-surface-container-high text-xs font-semibold text-on-surface transition-all motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">arrow_back</span>
              <span>{t('chat:hub.switchChannel', 'Đổi kênh dự án')}</span>
            </button>

            {projects.length > 1 && (
              <select
                value={selectedProjectId}
                onChange={(e) => onSelectProject(e.target.value)}
                className="px-3 py-1.5 rounded-xl bg-surface-container-low border border-outline-variant/40 text-xs font-medium text-on-surface focus:outline-none focus:ring-1 focus:ring-primary/40 cursor-pointer"
              >
                {projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            )}
          </div>
        </div>

        {/* Real-time Project Chat Room */}
        <div className="flex-1 min-h-0 overflow-hidden flex flex-col">
          <ProjectChatView
            projectId={selectedProjectId}
            projectName={currentProject?.name}
          />
        </div>
      </div>
    );
  }

  // If no project selected, display channel / project cards
  return (
    <div className="max-w-5xl mx-auto space-y-6 py-4 animate-fade-in">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-primary/10 text-primary text-xs font-semibold mb-2">
            <span className="material-symbols-outlined text-[16px]">chat_bubble</span>
            <span>{t('chat:hub.badge', 'Kênh Trao Đổi Dự Án')}</span>
          </div>
          <h1 className="text-2xl font-bold text-on-surface">
            {t('chat:hub.title', 'Trò chuyện & Hợp tác Nhóm')}
          </h1>
          <p className="text-xs text-outline mt-1">
            {t('chat:hub.subtitle', 'Chọn dự án để mở phòng chat trực tiếp thời gian thực, nhắc tên đồng đội (@mention) và quản lý phản hồi theo luồng.')}
          </p>
        </div>

        {/* Channel Search */}
        <div className="relative w-full sm:w-64">
          <span className="material-symbols-outlined absolute left-3 top-1/2 -translate-y-1/2 text-[18px] text-outline">
            search
          </span>
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder={t('chat:hub.searchPlaceholder', 'Tìm kiếm kênh dự án...')}
            className="w-full pl-9 pr-3 py-1.5 rounded-xl bg-surface-container-low border border-outline-variant/40 text-xs text-on-surface placeholder:text-outline focus:outline-none focus:ring-1 focus:ring-primary/40"
          />
        </div>
      </div>

      {/* Content */}
      {isLoading ? (
        <div className="p-16 flex flex-col items-center justify-center gap-3 text-outline">
          <span className="material-symbols-outlined text-[32px] animate-spin text-primary">
            progress_activity
          </span>
          <span className="text-xs font-medium">{t('chat:hub.loading', 'Đang tải danh sách kênh trao đổi...')}</span>
        </div>
      ) : filteredProjects.length === 0 ? (
        <div className="p-16 rounded-2xl bg-surface-container-lowest border border-outline-variant/30 text-center space-y-3">
          <div className="w-14 h-14 rounded-2xl bg-primary/10 text-primary mx-auto flex items-center justify-center">
            <span className="material-symbols-outlined text-[32px]">forum</span>
          </div>
          <h3 className="text-base font-semibold text-on-surface">
            {searchQuery
              ? t('chat:hub.noMatchingProjects', 'Không tìm thấy dự án phù hợp')
              : t('chat:hub.noProjects', 'Chưa có dự án nào trong không gian này')}
          </h3>
          <p className="text-xs text-outline max-w-sm mx-auto">
            {searchQuery
              ? t('chat:hub.noMatchingProjectsDesc', 'Hãy thử tìm kiếm với từ khóa khác.')
              : t('chat:hub.noProjectsDesc', 'Tạo một dự án mới để kích hoạt kênh thảo luận nhóm và trao đổi công việc.')}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {filteredProjects.map((project) => (
            <div
              key={project.id}
              onClick={() => onSelectProject(project.id)}
              className="p-5 rounded-2xl bg-surface-container-lowest hover:bg-surface-container-low/70 border border-outline-variant/30 hover:border-primary/40 transition-all motion-card cursor-pointer group flex flex-col justify-between shadow-2xs"
            >
              <div>
                <div className="flex items-center justify-between mb-3">
                  <div className="w-10 h-10 rounded-xl bg-primary/10 text-primary flex items-center justify-center group-hover:scale-105 transition-transform">
                    <span className="material-symbols-outlined text-[22px]">tag</span>
                  </div>
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
                    {t('chat:hub.realtime', 'Realtime')}
                  </span>
                </div>

                <h3 className="text-sm font-bold text-on-surface group-hover:text-primary transition-colors line-clamp-1">
                  {project.name}
                </h3>
                <p className="text-xs text-outline mt-1 line-clamp-2">
                  {project.description || t('chat:hub.noDescription', 'Không có mô tả chi tiết cho dự án này.')}
                </p>
              </div>

              <div className="mt-5 pt-3 border-t border-outline-variant/20 flex items-center justify-between text-xs text-outline">
                <div className="flex items-center gap-1.5">
                  <span className="material-symbols-outlined text-[16px]">group</span>
                  <span>
                    {t('chat:hub.memberCount', {
                      count: project.memberCount,
                      defaultValue: `${project.memberCount} thành viên`,
                    })}
                  </span>
                </div>

                <div className="flex items-center gap-1 text-primary font-semibold text-xs group-hover:translate-x-0.5 transition-transform">
                  <span>{t('chat:hub.enterChat', 'Vào chat')}</span>
                  <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
