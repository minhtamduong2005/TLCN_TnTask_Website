import React, { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectSummary } from '@/features/project/types';
import { ProjectChatView } from './ProjectChatView';

// Nút chat nổi kéo được: vị trí tính theo khoảng cách tới mép phải/dưới, lưu trong localStorage
const FAB_SIZE = 56;
const FAB_EDGE = 8; // khoảng cách tối thiểu tới mép màn hình
const FAB_DEFAULT = { right: 24, bottom: 24 };
const DRAG_THRESHOLD = 5; // di chuyển ít hơn chừng này px thì vẫn tính là bấm
const PANEL_GAP = 8; // khoảng cách giữa nút và cửa sổ chat
const PANEL_MARGIN = 16;
const PANEL_MAX_WIDTH = 440;
const PANEL_MAX_HEIGHT = 580;
const PANEL_MIN_HEIGHT = 240;
const FAB_POS_KEY = 'tntask_quick_chat_fab_pos';

type FabPos = { right: number; bottom: number };

const clamp = (value: number, min: number, max: number) => Math.min(Math.max(value, min), Math.max(min, max));

const clampFabPos = (p: FabPos, vw: number, vh: number): FabPos => ({
  right: clamp(p.right, FAB_EDGE, vw - FAB_SIZE - FAB_EDGE),
  bottom: clamp(p.bottom, FAB_EDGE, vh - FAB_SIZE - FAB_EDGE),
});

const loadFabPos = (): FabPos => {
  try {
    const p = JSON.parse(localStorage.getItem(FAB_POS_KEY) || 'null');
    if (typeof p?.right === 'number' && typeof p?.bottom === 'number') return { right: p.right, bottom: p.bottom };
  } catch {
    // dữ liệu hỏng: dùng vị trí mặc định
  }
  return FAB_DEFAULT;
};

interface QuickChatFloatingWidgetProps {
  workspaceId: string;
  onOpenFullChat: (projectId: string | null) => void;
}

export const QuickChatFloatingWidget: React.FC<QuickChatFloatingWidgetProps> = ({
  workspaceId,
  onOpenFullChat,
}) => {
  const { t } = useTranslation(['chat', 'common']);
  const [isOpen, setIsOpen] = useState(false);
  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [selectedProjectId, setSelectedProjectId] = useState<string | null>(null);
  const [searchChannelQuery, setSearchChannelQuery] = useState('');

  // Vị trí nút nổi (kéo thả) và kích thước cửa sổ trình duyệt để giữ nút trong màn hình
  const [fabPos, setFabPos] = useState<FabPos>(loadFabPos);
  const [viewport, setViewport] = useState(() => ({ w: window.innerWidth, h: window.innerHeight }));
  const [isDragging, setIsDragging] = useState(false);
  const dragRef = useRef<{ pointerId: number; startX: number; startY: number; startPos: FabPos; moved: boolean } | null>(
    null
  );
  // Vừa kéo xong thì bỏ qua sự kiện click đi kèm (không mở/đóng chat)
  const suppressClickRef = useRef(false);

  useEffect(() => {
    const handleResize = () => setViewport({ w: window.innerWidth, h: window.innerHeight });
    window.addEventListener('resize', handleResize);
    return () => window.removeEventListener('resize', handleResize);
  }, []);

  const fab = clampFabPos(fabPos, viewport.w, viewport.h);

  const handleFabPointerDown = (e: React.PointerEvent<HTMLButtonElement>) => {
    if (e.button !== 0) return;
    dragRef.current = { pointerId: e.pointerId, startX: e.clientX, startY: e.clientY, startPos: fab, moved: false };
    e.currentTarget.setPointerCapture(e.pointerId);
  };

  const handleFabPointerMove = (e: React.PointerEvent<HTMLButtonElement>) => {
    const drag = dragRef.current;
    if (!drag || drag.pointerId !== e.pointerId) return;
    const dx = e.clientX - drag.startX;
    const dy = e.clientY - drag.startY;
    if (!drag.moved && Math.hypot(dx, dy) < DRAG_THRESHOLD) return;
    if (!drag.moved) {
      drag.moved = true;
      setIsDragging(true);
    }
    setFabPos(
      clampFabPos({ right: drag.startPos.right - dx, bottom: drag.startPos.bottom - dy }, window.innerWidth, window.innerHeight)
    );
  };

  const handleFabPointerEnd = (e: React.PointerEvent<HTMLButtonElement>) => {
    const drag = dragRef.current;
    if (!drag || drag.pointerId !== e.pointerId) return;
    dragRef.current = null;
    if (e.currentTarget.hasPointerCapture(e.pointerId)) e.currentTarget.releasePointerCapture(e.pointerId);
    if (!drag.moved) return;
    setIsDragging(false);
    suppressClickRef.current = true;
    setFabPos((current) => {
      const next = clampFabPos(current, window.innerWidth, window.innerHeight);
      localStorage.setItem(FAB_POS_KEY, JSON.stringify(next));
      return next;
    });
  };

  const handleFabClick = () => {
    if (suppressClickRef.current) {
      suppressClickRef.current = false;
      return;
    }
    setIsOpen((prev) => !prev);
  };

  // Cửa sổ chat mở cạnh nút: nút ở nửa phải thì canh phải, nửa dưới thì mở lên trên
  const panelWidth = Math.min(PANEL_MAX_WIDTH, viewport.w - PANEL_MARGIN * 2);
  const fabLeft = viewport.w - fab.right - FAB_SIZE;
  const fabTop = viewport.h - fab.bottom - FAB_SIZE;
  const alignRight = fabLeft + FAB_SIZE / 2 > viewport.w / 2;
  const openUp = fabTop + FAB_SIZE / 2 > viewport.h / 2;
  const panelLeft = clamp(
    alignRight ? fabLeft + FAB_SIZE - panelWidth : fabLeft,
    PANEL_MARGIN,
    viewport.w - panelWidth - PANEL_MARGIN
  );
  const panelSpace = openUp
    ? fabTop - PANEL_GAP - PANEL_MARGIN
    : viewport.h - (fabTop + FAB_SIZE + PANEL_GAP) - PANEL_MARGIN;
  const panelHeight = Math.max(PANEL_MIN_HEIGHT, Math.min(PANEL_MAX_HEIGHT, panelSpace));
  const panelStyle: React.CSSProperties = {
    left: panelLeft,
    width: panelWidth,
    height: panelHeight,
    ...(openUp
      ? { bottom: Math.max(PANEL_MARGIN, viewport.h - fabTop + PANEL_GAP) }
      : { top: Math.max(PANEL_MARGIN, fabTop + FAB_SIZE + PANEL_GAP) }),
  };

  // Tải danh sách các dự án đang hoạt động trong workspace
  useEffect(() => {
    if (!workspaceId) return;
    setIsLoading(true);
    projectApi
      .getWorkspaceProjects(workspaceId, 'ACTIVE')
      .then((data) => {
        setProjects(data);

        // Khởi tạo kênh chat độc lập của widget (không ảnh hưởng tới trang chính)
        setSelectedProjectId((current) => {
          // Nếu widget đang mở sẵn 1 project hợp lệ thì giữ nguyên
          if (current && data.some((p) => p.id === current)) {
            return current;
          }
          // Đọc kênh chat riêng của widget từ localStorage
          const storedWidgetProject = localStorage.getItem(`tntask_widget_chat_project_${workspaceId}`);
          if (storedWidgetProject && data.some((p) => p.id === storedWidgetProject)) {
            return storedWidgetProject;
          }
          // Nếu chỉ có đúng 1 dự án trong workspace thì chọn luôn kênh đó
          if (data.length === 1) {
            return data[0].id;
          }
          // Mặc định hiển thị danh sách kênh để người dùng chọn
          return null;
        });
      })
      .catch((err) => console.error('Failed to load projects for quick chat widget:', err))
      .finally(() => setIsLoading(false));
  }, [workspaceId]);

  // Chọn kênh trao đổi trong widget (hoàn toàn độc lập, không điều hướng trang chính)
  const handleSelectChannel = (pId: string | null) => {
    setSelectedProjectId(pId);
    if (pId) {
      localStorage.setItem(`tntask_widget_chat_project_${workspaceId}`, pId);
    } else {
      localStorage.removeItem(`tntask_widget_chat_project_${workspaceId}`);
    }
  };

  // Đóng widget khi nhấn ESC
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen) {
        setIsOpen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen]);

  // Kiểm tra dự án hợp lệ trong danh sách projects đã load
  const validCurrentProject = projects.find((p) => p.id === selectedProjectId);

  const filteredProjects = projects.filter((p) =>
    p.name.toLowerCase().includes(searchChannelQuery.toLowerCase().trim())
  );

  return (
    <>
      {/* Cửa sổ chat nhanh nổi (Quick Chat Floating Panel) */}
      {isOpen && (
        <aside
          role="dialog"
          aria-label={t('chat:widget.ariaLabel', 'Cửa sổ chat nhanh')}
          style={panelStyle}
          className="fixed z-50 flex flex-col bg-surface border border-outline-variant/50 rounded-2xl shadow-2xl overflow-hidden backdrop-blur-xl"
        >
          {validCurrentProject ? (
            /* View phòng chat của dự án */
            <div className="flex-1 min-h-0 flex flex-col overflow-hidden">
              <ProjectChatView
                projectId={validCurrentProject.id}
                projectName={validCurrentProject.name}
                onBack={() => handleSelectChannel(null)}
                onOpenFull={() => {
                  onOpenFullChat(validCurrentProject.id);
                  setIsOpen(false);
                }}
                onClose={() => setIsOpen(false)}
                compact={true}
              />
            </div>
          ) : (
            /* View danh sách kênh dự án trong Workspace */
            <div className="flex-1 flex flex-col h-full overflow-hidden bg-surface">
              {/* Header danh sách kênh */}
              <div className="p-3.5 border-b border-outline-variant/30 bg-surface-container-low/50 flex items-center justify-between shrink-0 gap-3">
                <div className="flex items-center gap-2.5 min-w-0">
                  <div className="w-8 h-8 rounded-xl bg-primary/10 text-primary flex items-center justify-center shrink-0">
                    <span className="material-symbols-outlined text-[18px]">forum</span>
                  </div>
                  <div className="min-w-0">
                    <h2 className="text-xs md:text-sm font-bold text-on-surface truncate">
                      {t('chat:widget.headerTitle', 'Kênh Trao Đổi Dự Án')}
                    </h2>
                    <p className="text-[11px] text-outline">
                      {t('chat:widget.projectsCount', {
                        count: projects.length,
                        defaultValue: `${projects.length} dự án trong không gian làm việc`,
                      })}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-1 shrink-0">
                  <button
                    type="button"
                    onClick={() => {
                      onOpenFullChat(null);
                      setIsOpen(false);
                    }}
                    className="w-8 h-8 rounded-xl text-outline hover:text-primary hover:bg-surface-container flex items-center justify-center transition-colors"
                    title={t('chat:widget.openFullTooltip', 'Mở trang Chat toàn màn hình')}
                  >
                    <span className="material-symbols-outlined text-[18px]">open_in_new</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setIsOpen(false)}
                    className="w-8 h-8 rounded-xl text-outline hover:text-error hover:bg-surface-container flex items-center justify-center transition-colors"
                    title={t('chat:widget.closeTooltip', 'Đóng cửa sổ')}
                  >
                    <span className="material-symbols-outlined text-[18px]">close</span>
                  </button>
                </div>
              </div>

              {/* Ô tìm kiếm kênh */}
              <div className="p-3 border-b border-outline-variant/20 bg-surface">
                <div className="relative">
                  <span className="material-symbols-outlined absolute left-2.5 top-1/2 -translate-y-1/2 text-[16px] text-outline">
                    search
                  </span>
                  <input
                    type="text"
                    value={searchChannelQuery}
                    onChange={(e) => setSearchChannelQuery(e.target.value)}
                    placeholder={t('chat:widget.searchPlaceholder', 'Tìm kiếm kênh dự án...')}
                    className="w-full pl-8 pr-3 py-1.5 rounded-xl bg-surface-container-low border border-outline-variant/40 text-xs text-on-surface placeholder:text-outline focus:outline-none focus:ring-1 focus:ring-primary/40"
                  />
                  {searchChannelQuery && (
                    <button
                      type="button"
                      onClick={() => setSearchChannelQuery('')}
                      className="absolute right-2 top-1/2 -translate-y-1/2 text-outline hover:text-on-surface"
                    >
                      <span className="material-symbols-outlined text-[14px]">close</span>
                    </button>
                  )}
                </div>
              </div>

              {/* Danh sách các kênh dự án */}
              <div className="flex-1 overflow-y-auto p-3 space-y-2">
                {isLoading ? (
                  <div className="h-full flex flex-col items-center justify-center gap-2 text-outline text-xs py-10">
                    <span className="material-symbols-outlined text-[24px] animate-spin text-primary">
                      progress_activity
                    </span>
                    <span>{t('chat:widget.loading', 'Đang tải danh sách kênh...')}</span>
                  </div>
                ) : projects.length === 0 ? (
                  <div className="h-full flex flex-col items-center justify-center text-center p-6 text-outline">
                    <span className="material-symbols-outlined text-[32px] text-outline/60 mb-2">
                      folder_off
                    </span>
                    <p className="text-xs font-semibold text-on-surface">
                      {t('chat:widget.noProjects', 'Chưa có dự án nào')}
                    </p>
                    <p className="text-[11px] text-outline mt-1">
                      {t(
                        'chat:widget.noProjectsDesc',
                        'Hãy tạo dự án mới trong không gian làm việc để bắt đầu kênh chat trao đổi.'
                      )}
                    </p>
                  </div>
                ) : filteredProjects.length === 0 ? (
                  <div className="text-center py-8 text-outline text-xs">
                    {t('chat:widget.emptySearch', {
                      query: searchChannelQuery,
                      defaultValue: `Không tìm thấy dự án khớp với từ khóa "${searchChannelQuery}"`,
                    })}
                  </div>
                ) : (
                  filteredProjects.map((project) => (
                    <button
                      key={project.id}
                      type="button"
                      onClick={() => handleSelectChannel(project.id)}
                      className="w-full text-left p-3 rounded-xl bg-surface-container-lowest hover:bg-surface-container-low border border-outline-variant/30 hover:border-primary/40 transition-all flex items-center justify-between group shadow-2xs"
                    >
                      <div className="flex items-center gap-3 min-w-0">
                        <div className="w-9 h-9 rounded-xl bg-primary/10 text-primary flex items-center justify-center shrink-0 group-hover:scale-105 transition-transform">
                          <span className="material-symbols-outlined text-[20px]">folder</span>
                        </div>
                        <div className="min-w-0">
                          <h4 className="text-xs font-bold text-on-surface group-hover:text-primary transition-colors truncate">
                            {project.name}
                          </h4>
                          <p className="text-[11px] text-outline truncate mt-0.5">
                            {project.description ||
                              t('chat:widget.defaultProjectDesc', 'Kênh trao đổi chính của dự án')}
                          </p>
                        </div>
                      </div>

                      <div className="flex items-center gap-1.5 text-primary shrink-0 opacity-70 group-hover:opacity-100 transition-opacity">
                        <span className="text-[11px] font-semibold hidden sm:inline">
                          {t('chat:widget.enterChat', 'Vào chat')}
                        </span>
                        <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
                      </div>
                    </button>
                  ))
                )}
              </div>
            </div>
          )}
        </aside>
      )}

      {/* Floating Action Button (FAB): mặc định góc dưới phải, kéo để đổi chỗ */}
      <div className="fixed z-50" style={{ right: fab.right, bottom: fab.bottom }}>
        <button
          type="button"
          onClick={handleFabClick}
          onPointerDown={handleFabPointerDown}
          onPointerMove={handleFabPointerMove}
          onPointerUp={handleFabPointerEnd}
          onPointerCancel={handleFabPointerEnd}
          style={{ touchAction: 'none' }}
          className={`relative group flex items-center justify-center w-14 h-14 rounded-full shadow-2xl transition-all duration-300 focus:outline-none focus:ring-4 focus:ring-primary/20 select-none ${
            isDragging ? 'cursor-grabbing scale-105' : 'cursor-pointer'
          } ${
            isOpen
              ? 'bg-surface-container-highest text-on-surface hover:bg-surface-container-high'
              : `bg-primary text-on-primary hover:bg-primary-container ${isDragging ? '' : 'hover:scale-105 active:scale-95'}`
          }`}
          title={
            isOpen
              ? t('chat:widget.fabCloseTooltip', 'Đóng cửa sổ chat')
              : t('chat:widget.fabOpenTooltip', 'Chat nhanh với nhóm')
          }
          aria-label={
            isOpen
              ? t('chat:widget.fabCloseTooltip', 'Đóng cửa sổ chat')
              : t('chat:widget.fabOpenTooltip', 'Mở chat nhanh')
          }
        >
          <span
            className={`material-symbols-outlined text-[28px] transition-transform duration-300 ${
              isOpen ? 'rotate-90' : 'group-hover:rotate-12'
            }`}
          >
            {isOpen ? 'close' : 'chat'}
          </span>

          {/* Pulse indicator khi đóng báo hiệu sẵn sàng trao đổi */}
          {!isOpen && (
            <span className="absolute top-1 right-1 flex h-3.5 w-3.5">
              <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75"></span>
              <span className="relative inline-flex rounded-full h-3.5 w-3.5 bg-emerald-500 border-2 border-surface"></span>
            </span>
          )}
        </button>
      </div>
    </>
  );
};
