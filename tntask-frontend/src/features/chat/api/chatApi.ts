import { apiClient } from '@/shared/lib/api-client';
import {
  ChatHistoryResponse,
  ChatMessage,
  FileAttachment,
  SendMessagePayload,
  AiSuggestion,
} from '../types/chat.types';

interface BaseResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export interface ConvertSuggestionData {
  title?: string;
  description?: string;
  priority?: string;
  deadline?: string;
  assigneeId?: string;
}

export const chatApi = {
  /**
   * Lấy lịch sử tin nhắn kênh chung của Dự án (hỗ trợ cursor pagination theo sentAt)
   */
  async getProjectMessages(
    projectId: string,
    before?: string | null,
    size = 30
  ): Promise<ChatHistoryResponse> {
    const params: Record<string, unknown> = { size };
    if (before) {
      params.before = before;
    }

    const res = await apiClient.get<BaseResponse<ChatHistoryResponse>>(
      `/projects/${projectId}/messages`,
      { params }
    );
    return res.data.data;
  },

  /**
   * Lấy lịch sử thảo luận trong một Task
   */
  async getTaskMessages(
    taskId: string,
    before?: string | null,
    size = 30
  ): Promise<ChatHistoryResponse> {
    const params: Record<string, unknown> = { size };
    if (before) {
      params.before = before;
    }

    const res = await apiClient.get<BaseResponse<ChatHistoryResponse>>(
      `/tasks/${taskId}/messages`,
      { params }
    );
    return res.data.data;
  },

  /**
   * Lấy danh sách các câu trả lời trong một Thread
   */
  async getThreadReplies(messageId: string): Promise<ChatMessage[]> {
    const res = await apiClient.get<BaseResponse<ChatMessage[]>>(
      `/messages/${messageId}/thread`
    );
    return res.data.data;
  },

  /**
   * Gửi tin nhắn qua REST API (dự phòng trường hợp socket tạm thời ngắt)
   */
  async sendMessage(
    projectId: string,
    payload: SendMessagePayload
  ): Promise<ChatMessage> {
    const res = await apiClient.post<BaseResponse<ChatMessage>>(
      `/projects/${projectId}/messages`,
      payload
    );
    return res.data.data;
  },

  /**
   * Tìm kiếm tin nhắn trong Dự án theo từ khóa
   */
  async searchMessages(
    projectId: string,
    keyword: string,
    limit = 20,
    taskId?: string
  ): Promise<ChatMessage[]> {
    // Không có taskId: chỉ tìm trong kênh dự án; có taskId: chỉ tin thảo luận của công việc đó
    const res = await apiClient.get<BaseResponse<ChatMessage[]>>(
      `/projects/${projectId}/messages/search`,
      {
        params: { keyword, limit, ...(taskId ? { taskId } : {}) },
      }
    );
    return res.data.data;
  },

  /**
   * Tải tệp đính kèm lên máy chủ phục vụ chat
   */
  async uploadAttachment(
    projectId: string,
    file: File
  ): Promise<FileAttachment> {
    const formData = new FormData();
    formData.append('file', file);

    const res = await apiClient.post<BaseResponse<FileAttachment>>(
      `/projects/${projectId}/attachments`,
      formData,
      {
        headers: {
          'Content-Type': 'multipart/form-data',
        },
      }
    );
    return res.data.data;
  },

  /**
   * Trích xuất các Action Items từ tin nhắn bằng AI (SRS 3.9)
   */
  async extractTasksFromMessage(messageId: string): Promise<AiSuggestion[]> {
    const res = await apiClient.post<BaseResponse<AiSuggestion[]>>(
      `/chat/messages/${messageId}/extract-tasks`,
      null,
      { timeout: 60000 }
    );
    return res.data.data;
  },

  /**
   * Lấy danh sách các gợi ý AI của tin nhắn
   */
  async getSuggestionsForMessage(messageId: string): Promise<AiSuggestion[]> {
    const res = await apiClient.get<BaseResponse<AiSuggestion[]>>(
      `/chat/messages/${messageId}/suggestions`
    );
    return res.data.data;
  },

  /**
   * Phê duyệt gợi ý AI và chuyển thành Task trong Dự án (hỗ trợ chỉnh sửa - FR-AI-18)
   */
  async convertSuggestionToTask(
    suggestionId: string,
    data?: ConvertSuggestionData
  ): Promise<unknown> {
    const res = await apiClient.post<BaseResponse<unknown>>(
      `/ai-suggestions/${suggestionId}/convert-to-task`,
      data || {}
    );
    return res.data.data;
  },

  /**
   * Từ chối gợi ý AI
   */
  async rejectSuggestion(suggestionId: string): Promise<AiSuggestion> {
    const res = await apiClient.patch<BaseResponse<AiSuggestion>>(
      `/ai-suggestions/${suggestionId}/reject`
    );
    return res.data.data;
  },

  /**
   * Khôi phục đề xuất AI đã bị từ chối về lại trạng thái chờ duyệt (PENDING)
   */
  async restoreSuggestion(suggestionId: string): Promise<AiSuggestion> {
    const res = await apiClient.patch<BaseResponse<AiSuggestion>>(
      `/ai-suggestions/${suggestionId}/restore`
    );
    return res.data.data;
  },
};
