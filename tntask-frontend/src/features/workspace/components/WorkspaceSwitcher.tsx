import React, { useState, useRef, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useWorkspace } from '../hooks/useWorkspace';
import { CreateWorkspaceModal } from './CreateWorkspaceModal';

interface WorkspaceSwitcherProps {
  className?: string;
}

export const WorkspaceSwitcher: React.FC<WorkspaceSwitcherProps> = ({ className = '' }) => {
  const { t } = useTranslation(['workspace', 'common']);
  const navigate = useNavigate();
  const { workspaces, activeWorkspace, setActiveWorkspaceId, isManager } = useWorkspace();

  const [isOpen, setIsOpen] = useState(false);
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleSelectWorkspace = (id: string) => {
    setActiveWorkspaceId(id);
    setIsOpen(false);
  };

  const getRoleBadge = (role?: string) => {
    switch (role) {
      case 'OWNER':
        return 'bg-primary/10 text-primary border-primary/20';
      case 'PROJECT_MANAGER':
        return 'bg-secondary/10 text-secondary border-secondary/20';
      default:
        return 'bg-surface-variant/40 text-on-surface-variant border-outline-variant/30';
    }
  };

  const getRoleLabel = (role?: string) => {
    if (!role) return '';
    return t(`workspace:switcher.role.${role}`, role);
  };

  return (
    <>
      <div className={`relative inline-block max-w-full min-w-0 text-left ${className}`} ref={dropdownRef}>
        <button
          type="button"
          onClick={() => setIsOpen(!isOpen)}
          className="flex items-center gap-2 w-full max-w-full min-w-0 px-3 py-1.5 rounded-xl border border-outline-variant/40 bg-surface-container-low hover:bg-surface-container hover:border-outline-variant/70 transition-all text-xs cursor-pointer select-none"
          aria-haspopup="true"
          aria-expanded={isOpen}
        >
          <div className="w-6 h-6 shrink-0 rounded-lg bg-primary text-on-primary flex items-center justify-center font-bold text-[11px] shadow-2xs">
            {activeWorkspace?.name ? activeWorkspace.name.charAt(0).toUpperCase() : 'W'}
          </div>
          <div className="flex flex-col text-left min-w-0 flex-1">
            <span className="font-semibold text-on-surface truncate leading-tight">
              {activeWorkspace?.name || t('workspace:title', 'Không gian làm việc')}
            </span>
            {activeWorkspace?.myRole && (
              <span className="text-[10px] text-on-surface-variant leading-tight truncate">
                {getRoleLabel(activeWorkspace.myRole)}
              </span>
            )}
          </div>
          <span className="material-symbols-outlined text-[16px] text-on-surface-variant shrink-0">
            {isOpen ? 'expand_less' : 'expand_more'}
          </span>
        </button>

        {isOpen && (
          <div className="absolute left-0 mt-1.5 w-72 rounded-xl bg-surface border border-outline-variant/40 shadow-xl py-1.5 z-50 backdrop-blur-md animate-fade-in">
            {/* Header / Current */}
            <div className="px-3 py-1.5 flex items-center justify-between text-[11px] font-semibold text-on-surface-variant uppercase tracking-wider border-b border-outline-variant/20 mb-1">
              <span>{t('workspace:switcher.switch', 'Không gian làm việc')}</span>
              <span className="text-[10px] font-normal normal-case text-on-surface-variant/70">
                {workspaces.length} {t('workspace:switcher.count', 'không gian')}
              </span>
            </div>

            <div className="max-h-60 overflow-y-auto py-1 space-y-0.5">
              {workspaces.map((ws) => {
                const isActive = ws.id === activeWorkspace?.id;
                return (
                  <button
                    key={ws.id}
                    type="button"
                    onClick={() => handleSelectWorkspace(ws.id)}
                    className={`w-full px-3 py-2 flex items-center justify-between text-left transition-all ${
                      isActive
                        ? 'bg-primary/10 text-primary font-medium border-l-[3px] border-primary pl-[9px]'
                        : 'text-on-surface hover:bg-surface-variant/30 border-l-[3px] border-transparent'
                    }`}
                  >
                    <div className="flex items-center gap-2.5 min-w-0">
                      <div
                        className={`w-7 h-7 rounded-lg flex items-center justify-center font-bold text-xs shrink-0 ${
                          isActive
                            ? 'bg-primary text-on-primary shadow-xs'
                            : 'bg-surface-container text-on-surface-variant'
                        }`}
                      >
                        {ws.name.charAt(0).toUpperCase()}
                      </div>
                      <div className="truncate">
                        <div className="text-xs truncate font-medium flex items-center gap-1.5">
                          <span className="truncate">{ws.name}</span>
                          {isActive && (
                            <span className="text-[9px] px-1 py-0.2 rounded bg-primary/20 text-primary font-semibold shrink-0">
                              {t('workspace:switcher.current', 'Hiện tại')}
                            </span>
                          )}
                        </div>
                        <span
                          className={`text-[9px] px-1.5 py-0.2 rounded-full border inline-block mt-0.5 ${getRoleBadge(
                            ws.myRole
                          )}`}
                        >
                          {getRoleLabel(ws.myRole)}
                        </span>
                      </div>
                    </div>
                    {isActive && (
                      <span className="material-symbols-outlined text-[18px] text-primary shrink-0 ml-1">
                        check_circle
                      </span>
                    )}
                  </button>
                );
              })}
              {workspaces.length === 0 && (
                <div className="px-3 py-2 text-xs text-on-surface-variant">
                  {t('workspace:switcher.noOther', 'Không có không gian làm việc khác')}
                </div>
              )}
            </div>

            <div className="my-1 border-t border-outline-variant/30"></div>

            {/* Actions */}
            {activeWorkspace && isManager && (
              <button
                type="button"
                onClick={() => {
                  setIsOpen(false);
                  navigate('/workspace/settings');
                }}
                className="w-full px-3 py-2 text-xs flex items-center gap-2 text-on-surface hover:bg-surface-variant/30 transition-colors"
              >
                <span className="material-symbols-outlined text-[16px] text-on-surface-variant">
                  settings
                </span>
                <span>{t('workspace:switcher.settings', 'Cài đặt & Thành viên')}</span>
              </button>
            )}

            <button
              type="button"
              onClick={() => {
                setIsOpen(false);
                setIsCreateModalOpen(true);
              }}
              className="w-full px-3 py-2 text-xs flex items-center gap-2 text-primary font-medium hover:bg-primary/10 transition-colors"
            >
              <span className="material-symbols-outlined text-[16px]">add_circle</span>
              <span>{t('workspace:switcher.createNew', 'Tạo Không gian làm việc mới')}</span>
            </button>
          </div>
        )}
      </div>

      <CreateWorkspaceModal
        isOpen={isCreateModalOpen}
        onClose={() => setIsCreateModalOpen(false)}
      />
    </>
  );
};
