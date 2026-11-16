import { useInfiniteQuery, useQueryClient } from '@tanstack/react-query';
import { useCallback, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { chatApi } from '../api/chatApi';
import {
  ChatMessage,
  ChatHistoryResponse,
  ChatSendError,
  FileAttachmentPayload,
  SendMessagePayload,
} from '../types/chat.types';
import { useSubscription, useWebSocket } from '@/shared/hooks/useWebSocket';
import { authApi } from '@/features/auth/api/authApi';

// #72: thời gian chờ echo/lỗi của tin gửi qua STOMP trước khi đánh dấu thất bại
const PENDING_SEND_TIMEOUT_MS = 15000;

interface UseChatMessagesOptions {
  projectId: string;
  taskId?: string | null;
}

export function useChatMessages({ projectId, taskId }: UseChatMessagesOptions) {
  const queryClient = useQueryClient();
  const { isConnected, status, connect, sendMessage: sendWsMessage } = useWebSocket();
  const currentUser = authApi.getStoredUser();
  const { t } = useTranslation(['chat']);

  const queryKey = useMemo(() => {
    return taskId ? ['chat', 'task', taskId] : ['chat', 'project', projectId];
  }, [projectId, taskId]);

  // Query tin nhắn với cursor pagination (infinite scroll)
  const query = useInfiniteQuery<ChatHistoryResponse>({
    queryKey,
    queryFn: async ({ pageParam }) => {
      const cursor = pageParam as string | null | undefined;
      if (taskId) {
        return chatApi.getTaskMessages(taskId, cursor, 30);
      }
      return chatApi.getProjectMessages(projectId, cursor, 30);
    },
    initialPageParam: null,
    getNextPageParam: (lastPage) => (lastPage.hasMore ? lastPage.nextCursor : undefined),
    enabled: !!projectId,
    staleTime: 1000 * 60, // 1 phút
  });

  // Hợp nhất toàn bộ các trang thành danh sách tin nhắn phẳng theo thứ tự thời gian tăng dần (cũ ở trên, mới ở dưới)
  const messages = useMemo(() => {
    if (!query.data) return [];
    const all = query.data.pages.flatMap((page) => page.messages);
    // Loại bỏ tin trùng lặp nếu có
    const map = new Map<string, ChatMessage>();
    all.forEach((msg) => {
      map.set(msg.id, msg);
    });

    const getValidTime = (m: ChatMessage) => {
      if (!m.sentAt) return Date.now();
      const t = new Date(m.sentAt).getTime();
      return isNaN(t) || t < 946684800000 ? Date.now() : t; // fallback nếu rỗng hoặc epoch 1970
    };

    // Sắp xếp tăng dần theo sentAt
    return Array.from(map.values()).sort(
      (a, b) => getValidTime(a) - getValidTime(b)
    );
  }, [query.data]);

  // Lắng nghe sự kiện tin nhắn mới từ WebSocket
  const handleIncomingMessage = useCallback(
    (incomingMsg: ChatMessage) => {
      const newMsg = {
        ...incomingMsg,
        sentAt:
          !incomingMsg.sentAt || new Date(incomingMsg.sentAt).getTime() < 946684800000
            ? new Date().toISOString()
            : incomingMsg.sentAt,
      };

      // Nếu đang xem trong Task -> chỉ nhận tin của Task đó
      if (taskId) {
        if (newMsg.taskId !== taskId) return;
      } else {
        // Nếu đang xem kênh chung Project -> chỉ nhận tin kênh chung (taskId == null)
        if (newMsg.taskId) return;
      }

      // Nếu là tin nhắn phản hồi (Thread reply) -> không đưa vào kênh chat chính, mà tăng replyCount của tin nhắn cha
      if (newMsg.parentMessageId) {
        queryClient.setQueryData<{
          pages: ChatHistoryResponse[];
          pageParams: (string | null)[];
        }>(queryKey, (oldData) => {
          if (!oldData || !oldData.pages) return oldData;
          return {
            ...oldData,
            pages: oldData.pages.map((page) => ({
              ...page,
              messages: page.messages.map((m) =>
                m.id === newMsg.parentMessageId
                  ? { ...m, replyCount: (m.replyCount || 0) + 1 }
                  : m
              ),
            })),
          };
        });
        return;
      }

      queryClient.setQueryData<{
        pages: ChatHistoryResponse[];
        pageParams: (string | null)[];
      }>(queryKey, (oldData) => {
        if (!oldData || !oldData.pages || oldData.pages.length === 0) {
          return {
            pages: [
              {
                messages: [newMsg],
                hasMore: false,
                nextCursor: null,
                totalReturned: 1,
              },
            ],
            pageParams: [null],
          };
        }

        // Kiểm tra xem tin nhắn đã có trong danh sách chưa (hoặc thay thế tin tạm optimistic)
        const firstPage = oldData.pages[0];
        // #32: ghép theo clientMessageId thay vì nội dung (hai tin trùng nội dung không ghép nhầm)
        const existingIndex = firstPage.messages.findIndex(
          (m) =>
            m.id === newMsg.id ||
            (!!newMsg.clientMessageId && m.clientMessageId === newMsg.clientMessageId)
        );

        let updatedFirstPageMessages: ChatMessage[];
        if (existingIndex >= 0) {
          // Thay thế tin nhắn tạm bằng tin nhắn chính thức từ server
          updatedFirstPageMessages = [...firstPage.messages];
          updatedFirstPageMessages[existingIndex] = newMsg;
        } else {
          // Thêm tin nhắn mới vào đầu trang 1
          updatedFirstPageMessages = [newMsg, ...firstPage.messages];
        }

        const newPages = [...oldData.pages];
        newPages[0] = {
          ...firstPage,
          messages: updatedFirstPageMessages,
          totalReturned: updatedFirstPageMessages.length,
        };

        return {
          ...oldData,
          pages: newPages,
        };
      });
    },
    [queryClient, queryKey, taskId]
  );

  // Subscribe kênh Project
  const projectTopic = projectId ? `/topic/project/${projectId}` : null;
  useSubscription<ChatMessage>(projectTopic, handleIncomingMessage);

  // Subscribe thêm kênh Task nếu có
  const taskTopic = taskId ? `/topic/task/${taskId}` : null;
  useSubscription<ChatMessage>(taskTopic, handleIncomingMessage);

  // Đánh dấu tin nhắn tạm là lỗi (dùng cho cả lỗi REST lẫn lỗi STOMP)
  const markFailed = useCallback(
    (clientMessageId: string) => {
      queryClient.setQueryData<{
        pages: ChatHistoryResponse[];
        pageParams: (string | null)[];
      }>(queryKey, (oldData) => {
        if (!oldData) return oldData;
        const newPages = oldData.pages.map((page) => ({
          ...page,
          messages: page.messages.map((m) =>
            m.isPending && m.clientMessageId === clientMessageId
              ? { ...m, isPending: false, isFailed: true }
              : m
          ),
        }));
        return { ...oldData, pages: newPages };
      });
    },
    [queryClient, queryKey]
  );

  // #32: server báo lỗi gửi tin STOMP riêng cho người gửi
  const handleSendError = useCallback(
    (error: ChatSendError) => {
      if (!error?.clientMessageId) return;
      console.warn('Gửi tin nhắn thất bại:', error.message);
      markFailed(error.clientMessageId);
    },
    [markFailed]
  );
  useSubscription<ChatSendError>(projectId ? '/user/queue/errors' : null, handleSendError);

  // Gửi tin nhắn mới (Optimistic Update + WebSocket / REST fallback)
  const sendMessage = useCallback(
    async (
      content: string,
      options?: {
        parentMessageId?: string | null;
        mentionedUserIds?: string[];
        attachments?: FileAttachmentPayload[];
      }
    ) => {
      if (!content.trim() && (!options?.attachments || options.attachments.length === 0)) {
        return;
      }

      // #32: id tạm cũng là clientMessageId để ghép với tin server hoặc lỗi STOMP
      const tempId =
        'temp-' +
        (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
          ? crypto.randomUUID()
          : `${Date.now()}-${Math.random().toString(36).slice(2)}`);
      const payload: SendMessagePayload = {
        projectId,
        taskId: taskId || null,
        parentMessageId: options?.parentMessageId || null,
        content: content.trim(),
        mentionedUserIds: options?.mentionedUserIds || [],
        attachments: options?.attachments || [],
        clientMessageId: tempId,
      };

      const optimisticMessage: ChatMessage = {
        id: tempId,
        projectId,
        taskId: taskId || null,
        parentMessageId: options?.parentMessageId || null,
        content: payload.content,
        sentAt: new Date().toISOString(),
        sender: {
          id: currentUser?.id || 'me',
          fullName: currentUser?.fullName || t('chat:message.you', 'Tôi'),
          email: currentUser?.email || '',
          avatarUrl: currentUser?.avatarUrl,
        },
        mentions: [],
        attachments: (options?.attachments || []).map((att) => ({
          id: 'temp-att-' + Date.now(),
          fileName: att.fileName,
          fileUrl: att.fileUrl,
          fileType: att.fileType,
          fileSize: att.fileSize,
          uploadedAt: new Date().toISOString(),
        })),
        replyCount: 0,
        isPending: true,
        clientMessageId: tempId,
      };

      // 1. Optimistic Update vào cache ngay lập tức
      queryClient.setQueryData<{
        pages: ChatHistoryResponse[];
        pageParams: (string | null)[];
      }>(queryKey, (oldData) => {
        if (!oldData || !oldData.pages || oldData.pages.length === 0) {
          return {
            pages: [
              {
                messages: [optimisticMessage],
                hasMore: false,
                nextCursor: null,
                totalReturned: 1,
              },
            ],
            pageParams: [null],
          };
        }
        const firstPage = oldData.pages[0];
        const newPages = [...oldData.pages];
        newPages[0] = {
          ...firstPage,
          messages: [optimisticMessage, ...firstPage.messages],
          totalReturned: firstPage.messages.length + 1,
        };
        return { ...oldData, pages: newPages };
      });

      // 2. Gửi qua WebSocket nếu đã kết nối, nếu không fallback qua REST API
      try {
        if (isConnected) {
          const sent = sendWsMessage('/app/chat.send', payload);
          if (sent) {
            // #72: không có echo hay lỗi nào về (socket rớt, server không trả lời) thì sau một lúc coi là lỗi;
            // markFailed chỉ đụng tin còn isPending nên vô hại khi echo đã về
            setTimeout(() => markFailed(tempId), PENDING_SEND_TIMEOUT_MS);
          } else {
            // Nếu gửi socket thất bại, fallback sang REST
            const serverMsg = await chatApi.sendMessage(projectId, payload);
            handleIncomingMessage(serverMsg);
          }
        } else {
          const serverMsg = await chatApi.sendMessage(projectId, payload);
          handleIncomingMessage(serverMsg);
        }
      } catch (error) {
        console.error('Lỗi khi gửi tin nhắn:', error);
        // Đánh dấu tin nhắn tạm là bị lỗi (isFailed: true)
        markFailed(tempId);
      }
    },
    [
      projectId,
      taskId,
      currentUser,
      isConnected,
      sendWsMessage,
      queryClient,
      queryKey,
      handleIncomingMessage,
      markFailed,
      t,
    ]
  );

  return {
    messages,
    isLoading: query.isLoading,
    isFetchingNextPage: query.isFetchingNextPage,
    hasNextPage: !!query.hasNextPage,
    fetchNextPage: query.fetchNextPage,
    sendMessage,
    refetch: query.refetch,
    isConnected,
    status,
    reconnect: connect,
  };
}
