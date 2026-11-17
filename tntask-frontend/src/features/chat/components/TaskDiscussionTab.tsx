import React, { useEffect, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import { useChatMessages } from '../hooks/useChatMessages';
import { MessageItem } from './MessageItem';
import { ChatInput } from './ChatInput';
import { MentionMember } from './MentionPopover';
import { authApi } from '@/features/auth/api/authApi';

interface TaskDiscussionTabProps {
  projectId: string;
  taskId: string;
  members: MentionMember[];
}

export const TaskDiscussionTab: React.FC<TaskDiscussionTabProps> = ({
  projectId,
  taskId,
  members,
}) => {
  const { t } = useTranslation(['chat', 'common']);
  const currentUser = authApi.getStoredUser();
  const messagesEndRef = useRef<HTMLDivElement>(null);

  const {
    messages,
    isLoading,
    isFetchingNextPage,
    hasNextPage,
    fetchNextPage,
    sendMessage,
    isConnected,
    status,
  } = useChatMessages({ projectId, taskId });

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length]);

  return (
    <div className="flex flex-col flex-1 h-[480px] bg-surface rounded-xl border border-outline-variant/30 overflow-hidden">
      {/* Header nhỏ */}
      <div className="px-3 py-2 bg-surface-container-low/60 border-b border-outline-variant/30 flex items-center justify-between shrink-0">
        <div className="flex items-center gap-1.5">
          <span className="material-symbols-outlined text-[16px] text-primary">chat</span>
          <span className="text-xs font-semibold text-on-surface">
            {t('chat:discussion.title', 'Thảo luận công việc')}
          </span>
          <span className="text-[10px] text-outline">({messages.length})</span>
        </div>
        <div className="flex items-center gap-1 text-[10px] text-outline">
          <span
            className={`w-1.5 h-1.5 rounded-full ${
              isConnected
                ? 'bg-emerald-500'
                : status === 'CONNECTING'
                ? 'bg-amber-500'
                : 'bg-rose-500'
            }`}
          />
          <span>
            {isConnected
              ? t('chat:discussion.realtime', 'Realtime')
              : status === 'CONNECTING'
              ? t('chat:discussion.connecting', 'Connecting')
              : t('chat:discussion.offline', 'Offline')}
          </span>
        </div>
      </div>

      {/* Danh sách trao đổi */}
      <div className="flex-1 overflow-y-auto p-3 space-y-2.5">
        {hasNextPage && (
          <div className="text-center py-1">
            <button
              type="button"
              onClick={() => fetchNextPage()}
              disabled={isFetchingNextPage}
              className="text-[11px] text-primary hover:underline font-medium disabled:opacity-50"
            >
              {isFetchingNextPage
                ? t('chat:discussion.loadingOlder', 'Đang tải trao đổi cũ...')
                : t('chat:discussion.loadOlder', 'Xem thêm trao đổi trước đó')}
            </button>
          </div>
        )}

        {isLoading ? (
          <div className="h-full flex items-center justify-center text-outline gap-1.5 text-xs">
            <span className="material-symbols-outlined text-[16px] animate-spin text-primary">
              progress_activity
            </span>
            <span>{t('chat:discussion.loading', 'Đang tải trao đổi...')}</span>
          </div>
        ) : messages.length === 0 ? (
          <div className="h-full flex flex-col items-center justify-center text-center p-4 text-outline">
            <span className="material-symbols-outlined text-[20px] mb-1">chat_bubble_outline</span>
            <p className="text-xs font-medium text-on-surface">
              {t('chat:discussion.emptyTitle', 'Chưa có bình luận nào')}
            </p>
            <p className="text-[10px] text-outline mt-0.5">
              {t(
                'chat:discussion.emptyDesc',
                'Gửi bình luận hoặc câu hỏi cho các thành viên phụ trách công việc này.'
              )}
            </p>
          </div>
        ) : (
          messages.map((msg) => (
            <MessageItem
              key={msg.id}
              message={msg}
              isSelf={msg.sender.id === currentUser?.id}
            />
          ))
        )}
        <div ref={messagesEndRef} />
      </div>

      {/* Input gửi bình luận */}
      <div className="shrink-0">
        <ChatInput
          projectId={projectId}
          members={members}
          onSendMessage={sendMessage}
          placeholder={t(
            'chat:discussion.placeholder',
            'Viết bình luận cho công việc này... (Gõ @ để nhắc tên)'
          )}
        />
      </div>
    </div>
  );
};
