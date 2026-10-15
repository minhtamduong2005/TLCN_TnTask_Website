import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useCallback } from 'react';
import { chatApi } from '../api/chatApi';
import { ChatMessage, FileAttachmentPayload, SendMessagePayload } from '../types/chat.types';
import { useSubscription, useWebSocket } from '@/shared/hooks/useWebSocket';

interface UseThreadRepliesOptions {
  projectId: string;
  parentMessageId: string | null | undefined;
  taskId?: string | null;
}

export function useThreadReplies({
  projectId,
  parentMessageId,
  taskId,
}: UseThreadRepliesOptions) {
  const queryClient = useQueryClient();
  const { isConnected, sendMessage: sendWsMessage } = useWebSocket();

  const queryKey = ['chat', 'thread', parentMessageId];

  const query = useQuery<ChatMessage[]>({
    queryKey,
    queryFn: async () => {
      if (!parentMessageId) return [];
      return chatApi.getThreadReplies(parentMessageId);
    },
    enabled: !!parentMessageId,
    staleTime: 1000 * 60,
  });

  const handleIncomingReply = useCallback(
    (reply: ChatMessage) => {
      if (reply.parentMessageId !== parentMessageId) return;

      queryClient.setQueryData<ChatMessage[]>(queryKey, (oldList = []) => {
        if (oldList.some((m) => m.id === reply.id)) {
          return oldList;
        }
        return [...oldList, reply];
      });
    },
    [queryClient, queryKey, parentMessageId]
  );

  // Subscribe kênh Thread replies
  const threadTopic = parentMessageId
    ? `/topic/message/${parentMessageId}/replies`
    : null;
  useSubscription<ChatMessage>(threadTopic, handleIncomingReply);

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

      const payload: SendMessagePayload = {
        projectId,
        taskId: taskId || null,
        parentMessageId,
        content: content.trim(),
        mentionedUserIds: options?.mentionedUserIds || [],
        attachments: options?.attachments || [],
      };

      try {
        if (isConnected) {
          const sent = sendWsMessage('/app/chat.send', payload);
          if (!sent) {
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
    [projectId, parentMessageId, taskId, isConnected, sendWsMessage, handleIncomingReply]
  );

  return {
    replies: query.data || [],
    isLoading: query.isLoading,
    sendReply,
    refetch: query.refetch,
  };
}
