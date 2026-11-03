import React, { useEffect, useState, useRef, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { ProjectSummary } from '@/features/project/types';

interface CommandItem {
  id: string;
  category: 'NAVIGATION' | 'ACTION' | 'PROJECT';
  title: string;
  subtitle?: string;
  icon: string;
  shortcut?: string;
  onSelect: () => void;
}

interface CommandPaletteModalProps {
  isOpen: boolean;
  onClose: () => void;
  projects: ProjectSummary[];
  onSelectNav: (nav: 'overview' | 'projects' | 'tasks' | 'board' | 'notes-and-chat' | 'meetings') => void;
  onSelectProject: (projectId: string) => void;
  onOpenCreateTask: () => void;
  onOpenCreateProject: () => void;
  onOpenCreateWorkspace: () => void;
}

export const CommandPaletteModal: React.FC<CommandPaletteModalProps> = ({
  isOpen,
  onClose,
  projects,
  onSelectNav,
  onSelectProject,
  onOpenCreateTask,
  onOpenCreateProject,
  onOpenCreateWorkspace,
}) => {
  const { t } = useTranslation(['common', 'project', 'task', 'workspace']);
  const [query, setQuery] = useState('');
  const [selectedIndex, setSelectedIndex] = useState(0);
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (isOpen) {
      setQuery('');
      setSelectedIndex(0);
      setTimeout(() => inputRef.current?.focus(), 50);
    }
  }, [isOpen]);

  const allItems: CommandItem[] = useMemo(() => {
    const list: CommandItem[] = [
      // Actions
      {
        id: 'action-create-task',
        category: 'ACTION',
        title: t('task:create.quickTask', 'Tạo công việc mới'),
        subtitle: t('task:create.quickTaskDesc', 'Tạo nhanh một tác vụ vào dự án hiện tại'),
        icon: 'add_task',
        shortcut: 'N',
        onSelect: () => {
          onClose();
          onOpenCreateTask();
        },
      },
      {
        id: 'action-create-project',
        category: 'ACTION',
        title: t('project:create', 'Tạo dự án mới'),
        subtitle: t('project:createDesc', 'Khởi tạo không gian dự án và phân quyền thành viên'),
        icon: 'create_new_folder',
        shortcut: 'P',
        onSelect: () => {
          onClose();
          onOpenCreateProject();
        },
      },
      {
        id: 'action-create-workspace',
        category: 'ACTION',
        title: t('workspace:createModal.title', 'Tạo Workspace mới'),
        subtitle: t('workspace:createModal.desc', 'Tạo thêm không gian làm việc cho tổ chức hoặc nhóm mới'),
        icon: 'domain_add',
        onSelect: () => {
          onClose();
          onOpenCreateWorkspace();
        },
      },
      // Navigation
      {
        id: 'nav-overview',
        category: 'NAVIGATION',
        title: t('common:nav.overview', 'Tổng quan & Chỉ số (Overview)'),
        subtitle: 'Bento Dashboard theo dõi tiến độ và tác vụ trong ngày',
        icon: 'dashboard',
        shortcut: 'G O',
        onSelect: () => {
          onClose();
          onSelectNav('overview');
        },
      },
      {
        id: 'nav-board',
        category: 'NAVIGATION',
        title: t('common:nav.kanban', 'Bảng Kanban (Workstation Board)'),
        subtitle: 'Kéo thả quản lý trạng thái công việc thời gian thực',
        icon: 'view_kanban',
        shortcut: 'G B',
        onSelect: () => {
          onClose();
          onSelectNav('board');
        },
      },
      {
        id: 'nav-tasks',
        category: 'NAVIGATION',
        title: t('common:nav.tasks', 'Danh sách Công việc (Tasks List)'),
        subtitle: 'Bảng tổng hợp chi tiết toàn bộ tác vụ của dự án',
        icon: 'checklist',
        shortcut: 'G T',
        onSelect: () => {
          onClose();
          onSelectNav('tasks');
        },
      },
      {
        id: 'nav-projects',
        category: 'NAVIGATION',
        title: t('project:title', 'Quản lý Dự án & Sprint'),
        subtitle: 'Danh mục các dự án đang hoạt động và cấu hình Scrum Sprint',
        icon: 'folder_copy',
        shortcut: 'G P',
        onSelect: () => {
          onClose();
          onSelectNav('projects');
        },
      },
      {
        id: 'nav-chat',
        category: 'NAVIGATION',
        title: t('common:nav.notesAndChat', 'Kênh Trao đổi & Thảo luận (Notes & Chat)'),
        subtitle: 'Chat thời gian thực, nhắc tên đồng đội và thảo luận theo luồng',
        icon: 'chat_bubble',
        shortcut: 'G C',
        onSelect: () => {
          onClose();
          onSelectNav('notes-and-chat');
        },
      },
      {
        id: 'nav-meetings',
        category: 'NAVIGATION',
        title: t('common:nav.meetings', 'Họp Trực tuyến & AI Intelligence'),
        subtitle: 'Phòng họp video Jitsi Meet và trích xuất biên bản tự động',
        icon: 'video_chat',
        shortcut: 'G M',
        onSelect: () => {
          onClose();
          onSelectNav('meetings');
        },
      },
    ];

    // Projects list
    projects.forEach((p) => {
      list.push({
        id: `project-${p.id}`,
        category: 'PROJECT',
        title: p.name,
        subtitle: p.description || t('project:activeProject', 'Dự án đang hoạt động'),
        icon: 'folder_open',
        onSelect: () => {
          onClose();
          onSelectProject(p.id);
          onSelectNav('projects');
        },
      });
    });

    return list;
  }, [t, projects, onClose, onOpenCreateTask, onOpenCreateProject, onOpenCreateWorkspace, onSelectNav, onSelectProject]);

  const filteredItems = useMemo(() => {
    if (!query.trim()) return allItems;
    const q = query.toLowerCase().trim();
    return allItems.filter(
      (item) =>
        item.title.toLowerCase().includes(q) ||
        (item.subtitle && item.subtitle.toLowerCase().includes(q))
    );
  }, [allItems, query]);

  // Keyboard navigation inside command palette
  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onClose();
      } else if (e.key === 'ArrowDown') {
        e.preventDefault();
        setSelectedIndex((prev) => (prev + 1 < filteredItems.length ? prev + 1 : 0));
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        setSelectedIndex((prev) => (prev - 1 >= 0 ? prev - 1 : filteredItems.length - 1));
      } else if (e.key === 'Enter') {
        e.preventDefault();
        if (filteredItems[selectedIndex]) {
          filteredItems[selectedIndex].onSelect();
        }
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, filteredItems, selectedIndex, onClose]);

  if (!isOpen) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Command Palette"
      className="fixed inset-0 z-50 flex items-start justify-center pt-20 sm:pt-28 px-4 bg-black/50 backdrop-blur-sm animate-fade-in"
      onClick={onClose}
    >
      <div
        className="w-full max-w-2xl bg-surface-container-lowest text-on-surface rounded-2xl border border-outline-variant/40 shadow-2xl overflow-hidden flex flex-col animate-scale-in"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Search Input Bar */}
        <div className="flex items-center gap-3 px-4 py-3.5 border-b border-outline-variant/30 bg-surface-container-low/40">
          <span className="material-symbols-outlined text-[20px] text-primary">search</span>
          <input
            ref={inputRef}
            type="text"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setSelectedIndex(0);
            }}
            placeholder={t('workspace:palette.searchPlaceholder', 'Gõ lệnh, tên công việc hoặc chuyển nhanh phân hệ...')}
            className="flex-1 bg-transparent text-sm text-on-surface placeholder:text-outline focus:outline-none"
          />
          <kbd className="hidden sm:inline-flex items-center px-2 py-0.5 rounded text-[11px] font-mono bg-surface-container border border-outline-variant/30 text-outline">
            ESC
          </kbd>
        </div>

        {/* Results List */}
        <div className="max-h-[380px] overflow-y-auto p-2 space-y-1">
          {filteredItems.length === 0 ? (
            <div className="py-12 text-center text-outline">
              <span className="material-symbols-outlined text-[32px] mb-2 block opacity-40">search_off</span>
              <p className="text-sm font-medium">{t('workspace:palette.noResults', 'Không tìm thấy kết quả phù hợp')}</p>
            </div>
          ) : (
            filteredItems.map((item, idx) => {
              const isSelected = idx === selectedIndex;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={item.onSelect}
                  onMouseEnter={() => setSelectedIndex(idx)}
                  className={`w-full flex items-center justify-between gap-3 px-3 py-2.5 rounded-xl text-left transition-colors ${
                    isSelected
                      ? 'bg-primary/10 text-primary font-medium'
                      : 'text-on-surface hover:bg-surface-container'
                  }`}
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div
                      className={`w-8 h-8 rounded-lg flex items-center justify-center shrink-0 ${
                        isSelected
                          ? 'bg-primary text-on-primary'
                          : 'bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      <span className="material-symbols-outlined text-[18px]">{item.icon}</span>
                    </div>
                    <div className="min-w-0">
                      <div className="text-sm leading-tight truncate">{item.title}</div>
                      {item.subtitle && (
                        <div className="text-xs text-outline leading-normal truncate mt-0.5">
                          {item.subtitle}
                        </div>
                      )}
                    </div>
                  </div>

                  {item.shortcut && (
                    <kbd
                      className={`hidden sm:inline-flex items-center px-1.5 py-0.5 rounded text-[10px] font-mono shrink-0 border ${
                        isSelected
                          ? 'bg-primary/20 border-primary/30 text-primary'
                          : 'bg-surface-container-high border-outline-variant/30 text-outline'
                      }`}
                    >
                      {item.shortcut}
                    </kbd>
                  )}
                </button>
              );
            })
          )}
        </div>

        {/* Footer tip */}
        <div className="px-4 py-2 bg-surface-container-low/60 border-t border-outline-variant/20 flex items-center justify-between text-[11px] text-outline font-mono">
          <div className="flex items-center gap-3">
            <span>{t('workspace:palette.keysHelpMove', '↑↓ để di chuyển')}</span>
            <span>{t('workspace:palette.keysHelpSelect', '↵ để chọn')}</span>
            <span>{t('workspace:palette.keysHelpClose', 'ESC để đóng')}</span>
          </div>
          <span className="text-[10px] text-primary/80 uppercase tracking-wider font-sans font-semibold">
            TnTask Workstation
          </span>
        </div>
      </div>
    </div>
  );
};
