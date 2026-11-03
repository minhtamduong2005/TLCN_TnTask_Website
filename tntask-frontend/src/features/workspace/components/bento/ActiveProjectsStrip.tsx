import React from 'react';
import { useTranslation } from 'react-i18next';
import { ProjectSummary } from '@/features/project/types';

interface ActiveProjectsStripProps {
  projects: ProjectSummary[];
  onSelectProject: (projectId: string) => void;
  onCreateProject: () => void;
}

export const ActiveProjectsStrip: React.FC<ActiveProjectsStripProps> = ({
  projects,
  onSelectProject,
  onCreateProject,
}) => {
  const { t } = useTranslation(['workspace', 'common', 'project']);

  return (
    <div className="bento-card p-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
        <div>
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px] text-primary">folder_open</span>
            <span className="text-xs font-mono font-semibold tracking-wider text-outline uppercase">
              {t('workspace:bento.projects.tag', 'Không Gian Dự Án Đang Chạy')}
            </span>
          </div>
          <h3 className="text-lg font-bold text-on-surface tracking-tight mt-0.5">
            {t('workspace:bento.projects.title', { count: projects.length, defaultValue: `Dự Án Trọng Tâm (${projects.length})` })}
          </h3>
        </div>

        <button
          type="button"
          onClick={onCreateProject}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-primary/10 hover:bg-primary/20 text-primary text-xs font-semibold transition-colors self-start sm:self-auto cursor-pointer motion-press"
        >
          <span className="material-symbols-outlined text-[16px]">add</span>
          <span>{t('workspace:bento.projects.createAction', 'Khởi tạo dự án')}</span>
        </button>
      </div>

      {projects.length === 0 ? (
        <div className="py-8 text-center p-4 rounded-xl bg-surface-container-low/40 border border-outline-variant/20">
          <span className="material-symbols-outlined text-[32px] text-outline mb-1 block">
            create_new_folder
          </span>
          <p className="text-xs font-medium text-on-surface">
            {t('workspace:bento.projects.emptyTitle', 'Chưa có dự án nào trong không gian này')}
          </p>
          <p className="text-[11px] text-outline mt-0.5">
            {t('workspace:bento.projects.emptyDesc', 'Bắt đầu tạo dự án để tổ chức Sprint và phân bổ công việc cho đội ngũ.')}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3.5">
          {projects.map((project) => {
            const stats = project.taskStats;
            const total = stats?.total || 0;
            const done = stats?.done || 0;
            const percent = stats?.completionPercent ?? (total > 0 ? Math.round((done / total) * 100) : 0);

            return (
              <div
                key={project.id}
                onClick={() => onSelectProject(project.id)}
                className="p-4 rounded-xl bg-surface-container-low/60 hover:bg-surface-container border border-outline-variant/20 hover:border-primary/40 transition-all cursor-pointer motion-press group flex flex-col justify-between"
              >
                <div>
                  <div className="flex items-center justify-between gap-2 mb-2">
                    <span className="text-xs font-mono px-2 py-0.5 rounded bg-surface-container text-outline">
                      {project.status === 'ACTIVE'
                        ? t('workspace:bento.projects.activeStatus', 'Đang chạy')
                        : t('workspace:bento.projects.archivedStatus', 'Lưu trữ')}
                    </span>
                    <span className="text-xs font-mono font-semibold text-primary">{percent}%</span>
                  </div>

                  <h4 className="text-sm font-bold text-on-surface group-hover:text-primary transition-colors line-clamp-1">
                    {project.name}
                  </h4>
                  {project.description ? (
                    <p className="text-xs text-outline line-clamp-2 mt-1 leading-relaxed">
                      {project.description}
                    </p>
                  ) : (
                    <p className="text-xs text-outline/60 italic mt-1">
                      {t('workspace:bento.projects.noDesc', 'Chưa có mô tả dự án')}
                    </p>
                  )}
                </div>

                <div className="mt-4 pt-3 border-t border-outline-variant/20">
                  {/* Progress Micro Bar */}
                  <div className="w-full h-1.5 rounded-full bg-surface-container overflow-hidden mb-2">
                    <div
                      className="h-full bg-primary rounded-full transition-all duration-500"
                      style={{ width: `${percent}%` }}
                    />
                  </div>

                  <div className="flex items-center justify-between text-[11px] text-outline">
                    <span>
                      {t('workspace:bento.projects.doneRatio', {
                        done,
                        total,
                        defaultValue: `${done}/${total} việc hoàn thành`,
                      })}
                    </span>
                    <span className="inline-flex items-center gap-1 text-primary font-medium group-hover:translate-x-0.5 transition-transform">
                      <span>{t('workspace:bento.projects.enterProject', 'Vào dự án')}</span>
                      <span className="material-symbols-outlined text-[14px]">east</span>
                    </span>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
