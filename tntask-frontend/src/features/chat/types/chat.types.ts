export interface ChatSender {
  id: string;
  fullName: string;
  email: string;
  avatarUrl?: string | null;
}

export interface ChatMention {
  userId: string;
  fullName: string;
  email: string;
}

export interface FileAttachment {
  id: string;
  fileName: string;
  fileUrl: string;
  fileType?: string | null;
  fileSize?: number | null;
  uploadedAt: string;
}

export interface ChatMessage {
  id: string;
  projectId: string;
  taskId?: string | null;
  sender: ChatSender;
  parentMessageId?: string | null;
  content: string;
  sentAt: string;
  mentions: ChatMention[];
  attachments: FileAttachment[];
  replyCount: number;
  // Các cờ hỗ trợ Optimistic Update
  isPending?: boolean;
  isFailed?: boolean;
  // #32: id tạm do client sinh, server chép lại để ghép tin lạc quan
  clientMessageId?: string | null;
}

export interface FileAttachmentPayload {
  fileName: string;
  fileUrl: string;
  fileType?: string;
  fileSize?: number;
}

export interface SendMessagePayload {
  projectId: string;
  taskId?: string | null;
  parentMessageId?: string | null;
  content: string;
  mentionedUserIds?: string[];
  attachments?: FileAttachmentPayload[];
  clientMessageId?: string;
}

export interface ChatHistoryResponse {
  messages: ChatMessage[];
  hasMore: boolean;
  nextCursor?: string | null;
  totalReturned: number;
}

export interface AiSuggestion {
  id: string;
  relatedTaskId?: string | null;
  chatMessageId?: string | null;
  type: string;
  title: string;
  description: string;
  source: string;
  sourceReference: string;
  status: 'PENDING' | 'ACCEPTED' | 'EDITED' | 'REJECTED';
  suggestedAssignee?: string | null;
  suggestedPriority?: string | null;
  suggestedDeadline?: string | null;
  createdAt: string;
  /** BR-AI-02: người dùng hiện tại (PM) được chuyển đổi/từ chối gợi ý */
  canReview?: boolean;
}


export interface SearchMessagesParams {
  projectId: string;
  keyword: string;
  limit?: number;
  /** Không có: tìm trong kênh dự án; có: tìm trong thảo luận của công việc */
  taskId?: string;
}

/** #32: lỗi gửi tin STOMP, server trả về /user/queue/errors */
export interface ChatSendError {
  clientMessageId?: string | null;
  message: string;
}
