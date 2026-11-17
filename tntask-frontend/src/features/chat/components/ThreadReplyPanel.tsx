import React, { useEffect, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import { ChatMessage } from '../types/chat.types';
import { useThreadReplies } from '../hooks/useThreadReplies';
import { MessageItem } from './MessageItem';
import { ChatInput } from './ChatInput';
import { MentionMember } from './MentionPopover';
import { authApi } from '@/features/auth/api/authApi';

interface ThreadReplyPanelProps {
  projectId: string;
  parentMessage: ChatMessage | null;
  members: MentionMember[];
  onClose: () => void;
  compact?: boolean;
}

export const ThreadReplyPanel: React.FC<ThreadReplyPanelProps> = ({
  projectId,
  parentMessage,
  members,
  onClose,
  compact = false,
}) => {
  const { t } = useTranslation(['chat', 'common']);
  const currentUser = authApi.getStoredUser();
  const messagesEndRef = useRef<HTMLDivElement>(null);
  const scrollContainerRef = useRef<HTMLDivElement>(null);

  const { replies, isLoading, sendReply } = useThreadReplies({
    projectId,
    parentMessageId: parentMessage?.id,
    taskId: parentMessage?.taskId,
  });

  useEffect(() => {
    if (scrollContainerRef.current) {
      scrollContainerRef.current.scrollTop = scrollContainerRef.current.scrollHeight;
    }
  }, [replies.length]);

  if (!parentMessage) return null;

  return (
    <div
      className={
        compact
          ? 'absolute inset-0 z-30 bg-surface flex flex-col h-full shadow-2xl animate-in slide-in-from-right duration-200'
          : 'w-full sm:w-80 md:w-96 border-l border-outline-variant/40 bg-surface flex flex-col h-full shadow-lg z-20 shrink-0 animate-in slide-in-from-right duration-200'
      }
    >
      {/* Header */}
      <div className="p-3 border-b border-outline-variant/30 flex items-center justify-between bg-surface-container-low/60 shrink-0">
        <div className="flex items-center gap-2">
          <span className="material-symbols-outlined text-[18px] text-primary">forum</span>
          <h3 className="text-xs font-bold text-on-surface">
            {t('chat:thread.headerTitle', 'Luồng trao đổi')}
          </h3>
        </div>
        <button
          type="button"
          onClick={onClose}
          className="w-7 h-7 rounded-lg text-outline hover:text-on-surface hover:bg-surface-container flex items-center justify-center transition-colors"
          title={t('chat:thread.closeTooltip', 'Đóng luồng trao đổi')}
        >
          <span className="material-symbols-outlined text-[18px]">close</span>
        </button>
      </div>

      {/* Message List */}
      <div ref={scrollContainerRef} className="flex-1 overflow-y-auto p-3 space-y-3">
        {/* Tin nhắn gốc */}
        <div className="p-2.5 rounded-xl bg-surface-container/50 border border-outline-variant/30">
          <p className="text-[10px] font-semibold text-outline uppercase tracking-wider mb-2">
            {t('chat:thread.originalMessage', 'Tin nhắn gốc')}
          </p>
          <MessageItem
            message={parentMessage}
            isSelf={parentMessage.sender.id === currentUser?.id}
          />
        </div>

        {/* Phân cách */}
        <div className="flex items-center gap-2 my-2">
          <div className="h-px bg-outline-variant/40 flex-1" />
          <span className="text-[10px] font-medium text-outline">
            {t('chat:thread.replyCount', {
              count: replies.length,
              defaultValue: `${replies.length} phản hồi`,
            })}
          </span>
          <div className="h-px bg-outline-variant/40 flex-1" />
        </div>

        {/* Danh sách phản hồi */}
        {isLoading ? (
          <div className="flex items-center justify-center py-6 text-outline gap-2 text-xs">
            <span className="material-symbols-outlined text-[16px] animate-spin text-primary">
              progress_activity
            </span>
            <span>{t('chat:thread.loading', 'Đang tải phản hồi...')}</span>
          </div>
        ) : replies.length === 0 ? (
          <p className="text-center text-xs text-outline py-8">
            {t('chat:thread.empty', 'Chưa có phản hồi nào. Hãy là người đầu tiên trả lời!')}
          </p>
        ) : (
          replies.map((reply) => (
            <MessageItem
              key={reply.id}
              message={reply}
              isSelf={reply.sender.id === currentUser?.id}
            />
          ))
        )}
        <div ref={messagesEndRef} />
      </div>

      {/* Input trả lời */}
      <div className="border-t border-outline-variant/30 bg-surface-container-low/70">
        <ChatInput
          projectId={projectId}
          members={members}
          onSendMessage={async (content, options) => {
            await sendReply(content, options);
          }}
          placeholder={t('chat:thread.replyPlaceholder', 'Trả lời tin nhắn này...')}
        />
      </div>
    </div>
  );
};
