import React, { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useChatMessages } from '../hooks/useChatMessages';
import { ChatMessage } from '../types/chat.types';
import { MessageItem } from './MessageItem';
import { ChatInput } from './ChatInput';
import { ThreadReplyPanel } from './ThreadReplyPanel';
import { MentionMember } from './MentionPopover';
import { authApi } from '@/features/auth/api/authApi';
import { projectApi } from '@/features/project/api/projectApi';

interface ProjectChatViewProps {
  projectId: string;
  projectName?: string;
  members?: MentionMember[];
  onBack?: () => void;
  onOpenFull?: () => void;
  onClose?: () => void;
  compact?: boolean;
}

export const ProjectChatView: React.FC<ProjectChatViewProps> = ({
  projectId,
  projectName,
  members,
  onBack,
  onOpenFull,
  onClose,
  compact = false,
}) => {
  const { t } = useTranslation(['chat', 'common']);
  const currentUser = authApi.getStoredUser();
  const [internalMembers, setInternalMembers] = useState<MentionMember[]>(members || []);
  const [activeThreadMessage, setActiveThreadMessage] = useState<ChatMessage | null>(null);
  const [isSearching, setIsSearching] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');

  useEffect(() => {
    if (members && members.length > 0) {
      setInternalMembers(members);
    } else if (projectId) {
      projectApi
        .getProjectMembers(projectId)
        .then((mList) => {
          setInternalMembers(
            mList.map((m) => ({
              id: m.userId,
              fullName: m.fullName,
              email: m.email,
              avatarUrl: m.avatarUrl,
              role: m.role,
            }))
          );
        })
        .catch(console.error);
    }
  }, [projectId, members]);

  const scrollContainerRef = useRef<HTMLDivElement>(null);
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const isAutoScrollEnabled = useRef(true);

  const {
    messages,
    isLoading,
    isFetchingNextPage,
    hasNextPage,
    fetchNextPage,
    sendMessage,
    isConnected,
    status,
    reconnect,
  } = useChatMessages({ projectId });

  // Tự động cuộn xuống cuối khi có tin nhắn mới (chỉ cuộn khung tin nhắn, không làm nhảy header)
  useEffect(() => {
    if (isAutoScrollEnabled.current && scrollContainerRef.current) {
      scrollContainerRef.current.scrollTop = scrollContainerRef.current.scrollHeight;
    }
  }, [messages.length]);

  // Cuộn xuống đáy khi lần đầu vào phòng chat
  useEffect(() => {
    if (scrollContainerRef.current) {
      scrollContainerRef.current.scrollTop = scrollContainerRef.current.scrollHeight;
    }
  }, [projectId]);

  // Bắt sự kiện cuộn lên đầu để tải thêm tin cũ (Infinite Scroll)
  const handleScroll = () => {
    const container = scrollContainerRef.current;
    if (!container) return;

    // Kiểm tra xem người dùng có đang ở gần đáy không để quyết định auto-scroll
    const isNearBottom =
      container.scrollHeight - container.scrollTop - container.clientHeight < 100;
    isAutoScrollEnabled.current = isNearBottom;

    // Nếu cuộn lên gần đỉnh container thì tải thêm trang cũ
    if (container.scrollTop < 40 && hasNextPage && !isFetchingNextPage) {
      const prevScrollHeight = container.scrollHeight;
      fetchNextPage().then(() => {
        // Giữ nguyên vị trí scroll sau khi tin cũ được prepend vào
        requestAnimationFrame(() => {
          if (scrollContainerRef.current) {
            const newScrollHeight = scrollContainerRef.current.scrollHeight;
            scrollContainerRef.current.scrollTop = newScrollHeight - prevScrollHeight;
          }
        });
      });
    }
  };

  // Lọc tin nhắn khi tìm kiếm
  const displayMessages = searchQuery.trim()
    ? messages.filter((m) =>
        m.content.toLowerCase().includes(searchQuery.toLowerCase().trim())
      )
    : messages;

  return (
    <div className="flex-1 flex flex-row h-full min-h-0 bg-surface rounded-2xl border border-outline-variant/30 overflow-hidden shadow-xs relative">
      {/* Khung chat chính */}
      <div className="flex-1 flex flex-col h-full min-h-0 min-w-0 bg-surface overflow-hidden">
        {/* Header Kênh Chat */}
        <div className="p-3 border-b border-outline-variant/30 bg-surface-container-low/50 flex items-center justify-between shrink-0 gap-2">
          <div className="flex items-center gap-2 min-w-0">
            {onBack && (
              <button
                type="button"
                onClick={onBack}
                className="w-8 h-8 rounded-xl text-outline hover:text-on-surface hover:bg-surface-container flex items-center justify-center transition-colors shrink-0"
                title={t('chat:room.switchChannel', 'Đổi kênh dự án')}
              >
                <span className="material-symbols-outlined text-[18px]">arrow_back</span>
              </button>
            )}

            <div className="w-8 h-8 rounded-xl bg-primary/10 text-primary flex items-center justify-center shrink-0">
              <span className="material-symbols-outlined text-[18px]">chat_bubble</span>
            </div>
            <div className="min-w-0">
              <h2 className="text-xs md:text-sm font-bold text-on-surface truncate">
                {projectName || t('chat:room.defaultChannelName', 'Kênh trao đổi dự án')}
              </h2>
              <div className="flex items-center gap-1.5 mt-0.5">
                <span
                  className={`w-2 h-2 rounded-full ${
                    isConnected
                      ? 'bg-emerald-500 animate-pulse'
                      : status === 'CONNECTING'
                      ? 'bg-amber-500 animate-pulse'
                      : 'bg-rose-500'
                  }`}
                />
                <span className="text-[11px] text-outline truncate">
                  {isConnected ? (
                    t('chat:room.realtime', 'Thời gian thực')
                  ) : status === 'CONNECTING' ? (
                    t('chat:room.connecting', 'Đang kết nối...')
                  ) : (
                    <button
                      type="button"
                      onClick={() => reconnect()}
                      className="hover:underline text-primary"
                    >
                      {t('chat:room.disconnected', 'Mất kết nối (Thử lại)')}
                    </button>
                  )}
                </span>
              </div>
            </div>
          </div>

          {/* Công cụ tìm kiếm & controls */}
          <div className="flex items-center gap-1 shrink-0">
            {isSearching ? (
              <div className="flex items-center gap-1 bg-surface-container-lowest border border-outline-variant/60 rounded-xl px-2 py-1 text-xs">
                <span className="material-symbols-outlined text-[16px] text-outline">search</span>
                <input
                  type="text"
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder={t('chat:room.searchPlaceholder', 'Tìm tin...')}
                  autoFocus
                  className="bg-transparent focus:outline-none text-xs w-28 sm:w-36 text-on-surface"
                />
                <button
                  type="button"
                  onClick={() => {
                    setIsSearching(false);
                    setSearchQuery('');
                  }}
                  className="text-outline hover:text-on-surface"
                >
                  <span className="material-symbols-outlined text-[16px]">close</span>
                </button>
              </div>
            ) : (
              <button
                type="button"
                onClick={() => setIsSearching(true)}
                className="w-8 h-8 rounded-xl text-outline hover:text-on-surface hover:bg-surface-container flex items-center justify-center transition-colors"
                title={t('chat:room.searchTooltip', 'Tìm kiếm tin nhắn')}
              >
                <span className="material-symbols-outlined text-[18px]">search</span>
              </button>
            )}

            {onOpenFull && (
              <button
                type="button"
                onClick={onOpenFull}
                className="w-8 h-8 rounded-xl text-outline hover:text-primary hover:bg-surface-container flex items-center justify-center transition-colors"
                title={t('chat:room.openFullTooltip', 'Mở toàn màn hình')}
              >
                <span className="material-symbols-outlined text-[18px]">open_in_new</span>
              </button>
            )}

            {onClose && (
              <button
                type="button"
                onClick={onClose}
                className="w-8 h-8 rounded-xl text-outline hover:text-error hover:bg-surface-container flex items-center justify-center transition-colors"
                title={t('chat:room.closeTooltip', 'Đóng cửa sổ chat')}
              >
                <span className="material-symbols-outlined text-[18px]">close</span>
              </button>
            )}
          </div>
        </div>

        {/* Danh sách tin nhắn */}
        <div
          ref={scrollContainerRef}
          onScroll={handleScroll}
          className="flex-1 overflow-y-auto p-4 space-y-3"
        >
          {/* Nút tải thêm tin cũ */}
          {hasNextPage && (
            <div className="flex justify-center py-1">
              <button
                type="button"
                onClick={() => fetchNextPage()}
                disabled={isFetchingNextPage}
                className="px-3 py-1 text-xs font-medium text-primary bg-primary/10 hover:bg-primary/20 rounded-full transition-colors flex items-center gap-1.5 disabled:opacity-50"
              >
                {isFetchingNextPage ? (
                  <>
                    <span className="material-symbols-outlined text-[14px] animate-spin">
                      progress_activity
                    </span>
                    <span>{t('chat:room.loadingOlder', 'Đang tải tin cũ...')}</span>
                  </>
                ) : (
                  <>
                    <span className="material-symbols-outlined text-[14px]">arrow_upward</span>
                    <span>{t('chat:room.loadOlderAction', 'Cuộn lên hoặc bấm để xem tin cũ hơn')}</span>
                  </>
                )}
              </button>
            </div>
          )}

          {isLoading ? (
            <div className="h-full flex flex-col items-center justify-center gap-2 text-outline text-xs">
              <span className="material-symbols-outlined text-[24px] animate-spin text-primary">
                progress_activity
              </span>
              <span>{t('chat:room.loadingMessages', 'Đang tải hội thoại...')}</span>
            </div>
          ) : displayMessages.length === 0 ? (
            <div className="h-full flex flex-col items-center justify-center text-center p-8 text-outline">
              <div className="w-12 h-12 rounded-2xl bg-primary/10 text-primary flex items-center justify-center mb-3">
                <span className="material-symbols-outlined text-[24px]">forum</span>
              </div>
              <p className="text-sm font-semibold text-on-surface">
                {t('chat:room.emptyTitle', 'Chưa có tin nhắn nào')}
              </p>
              <p className="text-xs text-outline mt-1 max-w-sm">
                {t('chat:room.emptyDesc', 'Hãy bắt đầu cuộc thảo luận đầu tiên với nhóm để cập nhật tiến độ công việc!')}
              </p>
            </div>
          ) : (
            displayMessages.map((msg) => (
              <MessageItem
                key={msg.id}
                message={msg}
                isSelf={msg.sender.id === currentUser?.id}
                onOpenThread={(m) => setActiveThreadMessage(m)}
              />
            ))
          )}
          <div ref={messagesEndRef} />
        </div>

        {/* Khung nhập tin nhắn */}
        <ChatInput
          projectId={projectId}
          members={internalMembers}
          onSendMessage={sendMessage}
        />
      </div>

      {/* Cột phụ: Thread Reply Panel */}
      {activeThreadMessage && (
        <ThreadReplyPanel
          projectId={projectId}
          parentMessage={activeThreadMessage}
          members={internalMembers}
          onClose={() => setActiveThreadMessage(null)}
          compact={compact}
        />
      )}
    </div>
  );
};
