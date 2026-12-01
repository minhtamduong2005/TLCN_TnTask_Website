import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useCallback, useEffect, useRef, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { chatApi } from '../api/chatApi';
import { ChatMessage, ChatSendError, FileAttachmentPayload, SendMessagePayload } from '../types/chat.types';
import { useSubscription, useWebSocket } from '@/shared/hooks/useWebSocket';

// #92: phản hồi gửi qua STOMP mà sau ngần này không có echo hay lỗi thì báo lỗi cho người gửi
const REPLY_SEND_TIMEOUT_MS = 15000;

interface PendingReply {
  resolve: () => void;
  reject: (err: Error) => void;
  timer: ReturnType<typeof setTimeout>;
}

interface UseThreadRepliesOptions {
  projectId: string;
  parentMessageId: string | null | undefined;
  taskId?: string | null;
}

const newClientMessageId = () =>
  'reply-' +
  (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
    ? crypto.randomUUID()
    : `${Date.now()}-${Math.random().toString(36).slice(2)}`);

export function useThreadReplies({
  projectId,
  parentMessageId,
  taskId,
}: UseThreadRepliesOptions) {
  const queryClient = useQueryClient();
  const { t } = useTranslation(['chat']);
  const { isConnected, sendMessage: sendWsMessage } = useWebSocket();
  // #92: phản hồi đang chờ echo/lỗi từ server, theo clientMessageId
  const pendingRepliesRef = useRef<Map<string, PendingReply>>(new Map());

  const queryKey = useMemo(() => ['chat', 'thread', parentMessageId], [parentMessageId]);

  const query = useQuery<ChatMessage[]>({
    queryKey,
    queryFn: async () => {
      if (!parentMessageId) return [];
      return chatApi.getThreadReplies(parentMessageId);
    },
    enabled: !!parentMessageId,
    staleTime: 1000 * 60,
  });

  const settlePending = useCallback((clientMessageId: string | null | undefined, error?: Error) => {
    if (!clientMessageId) return;
    const pending = pendingRepliesRef.current.get(clientMessageId);
    if (!pending) return;
    clearTimeout(pending.timer);
    pendingRepliesRef.current.delete(clientMessageId);
    if (error) pending.reject(error);
    else pending.resolve();
  }, []);

  const handleIncomingReply = useCallback(
    (reply: ChatMessage) => {
      if (reply.parentMessageId !== parentMessageId) return;

      queryClient.setQueryData<ChatMessage[]>(queryKey, (oldList = []) => {
        if (oldList.some((m) => m.id === reply.id)) {
          return oldList;
        }
        return [...oldList, reply];
      });
      settlePending(reply.clientMessageId);
    },
    [queryClient, queryKey, parentMessageId, settlePending]
  );

  // Subscribe kênh Thread replies
  const threadTopic = parentMessageId
    ? `/topic/message/${parentMessageId}/replies`
    : null;
  useSubscription<ChatMessage>(threadTopic, handleIncomingReply);

  // #92: server từ chối phản hồi (task của tin gốc đã xóa, dự án tạm khóa…) → báo cho người gửi.
  // Lỗi của tin khác (clientMessageId không có trong danh sách chờ) để useChatMessages xử lý.
  const handleSendError = useCallback(
    (error: ChatSendError) => {
      settlePending(error?.clientMessageId, new Error(error?.message));
    },
    [settlePending]
  );
  useSubscription<ChatSendError>(parentMessageId ? '/user/queue/errors' : null, handleSendError);

  // Đổi thread hoặc unmount: không chờ nữa (không còn nghe echo/lỗi của thread cũ) — kết thúc lượt chờ
  // như trước #92 thay vì để Promise treo (ô nhập kẹt "đang gửi") hay báo lỗi sau khi người dùng đã rời thread
  useEffect(() => {
    const pending = pendingRepliesRef.current;
    return () => {
      pending.forEach((p) => {
        clearTimeout(p.timer);
        p.resolve();
      });
      pending.clear();
    };
  }, [parentMessageId]);

  // Gửi phản hồi trong thread
  const sendReply = useCallback(
    async (
      content: string,
      options?: {
        mentionedUserIds?: string[];
        attachments?: FileAttachmentPayload[];
      }
    ) => {
      if (!parentMessageId || !content.trim()) return;

      const clientMessageId = newClientMessageId();
      const payload: SendMessagePayload = {
        projectId,
        taskId: taskId || null,
        parentMessageId,
        content: content.trim(),
        mentionedUserIds: options?.mentionedUserIds || [],
        attachments: options?.attachments || [],
        clientMessageId,
      };

      try {
        if (isConnected) {
          // #92: chỉ xong khi echo về (resolve), server báo lỗi hoặc hết giờ (reject);
          // ChatInput giữ nội dung ô nhập khi Promise bị reject
          const settled = new Promise<void>((resolve, reject) => {
            const timer = setTimeout(() => {
              pendingRepliesRef.current.delete(clientMessageId);
              reject(new Error(t('chat:thread.errors.timeout', 'Không nhận được phản hồi từ máy chủ, vui lòng thử lại')));
            }, REPLY_SEND_TIMEOUT_MS);
            pendingRepliesRef.current.set(clientMessageId, { resolve, reject, timer });
          });
          const sent = sendWsMessage('/app/chat.send', payload);
          if (sent) {
            await settled;
          } else {
            const pending = pendingRepliesRef.current.get(clientMessageId);
            if (pending) clearTimeout(pending.timer);
            pendingRepliesRef.current.delete(clientMessageId);
            const serverMsg = await chatApi.sendMessage(projectId, payload);
            handleIncomingReply(serverMsg);
          }
        } else {
          const serverMsg = await chatApi.sendMessage(projectId, payload);
          handleIncomingReply(serverMsg);
        }
      } catch (err) {
        console.error('Lỗi khi gửi phản hồi thread:', err);
        throw err;
      }
    },
    [projectId, parentMessageId, taskId, isConnected, sendWsMessage, handleIncomingReply, t]
  );

  return {
    replies: query.data || [],
    isLoading: query.isLoading,
    sendReply,
    refetch: query.refetch,
  };
}
