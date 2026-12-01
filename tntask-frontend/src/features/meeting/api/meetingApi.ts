import { apiClient } from '@/shared/lib/api-client';
import {
  MeetingJoinInfo,
  MeetingItem,
  MeetingDetail,
  MeetingParticipant,
  MeetingTranscript,
  CreateMeetingPayload,
  UpdateMeetingPayload,
  SubmitTranscriptPayload,
  AiMeetingSuggestion,
  MeetingStatus,
  MeetingAudioUploadResult,
} from '../types/meeting.types';

interface BaseResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
}

export const meetingApi = {
  /**
   * Tạo và lên lịch cuộc họp mới trong Dự án (FR-MEET-01)
   */
  async createMeeting(projectId: string, payload: CreateMeetingPayload): Promise<MeetingItem> {
    const res = await apiClient.post<BaseResponse<MeetingItem>>(
      `/projects/${projectId}/meetings`,
      payload
    );
    return res.data.data;
  },

  /**
   * Lấy danh sách cuộc họp trong một Dự án (FR-MEET-06)
   */
  async getProjectMeetings(projectId: string, status?: MeetingStatus): Promise<MeetingItem[]> {
    const params: Record<string, unknown> = {};
    if (status) {
      params.status = status;
    }
    const res = await apiClient.get<BaseResponse<MeetingItem[]>>(
      `/projects/${projectId}/meetings`,
      { params }
    );
    return res.data.data;
  },

  /**
   * Lấy danh sách toàn bộ cuộc họp trong một Không gian làm việc
   */
  async getWorkspaceMeetings(workspaceId: string, status?: MeetingStatus): Promise<MeetingItem[]> {
    const params: Record<string, unknown> = {};
    if (status) {
      params.status = status;
    }
    const res = await apiClient.get<BaseResponse<MeetingItem[]>>(
      `/workspaces/${workspaceId}/meetings`,
      { params }
    );
    return res.data.data;
  },

  /**
   * Xem chi tiết cuộc họp, danh sách người tham dự và biên bản transcript
   */
  async getMeetingDetail(meetingId: string): Promise<MeetingDetail> {
    const res = await apiClient.get<BaseResponse<MeetingDetail>>(`/meetings/${meetingId}`);
    return res.data.data;
  },

  /**
   * Cập nhật thông tin cuộc họp (tiêu đề, thời gian lên lịch)
   */
  async updateMeeting(meetingId: string, payload: UpdateMeetingPayload): Promise<MeetingItem> {
    const res = await apiClient.put<BaseResponse<MeetingItem>>(`/meetings/${meetingId}`, payload);
    return res.data.data;
  },

  /**
   * Hủy cuộc họp
   */
  async cancelMeeting(meetingId: string): Promise<void> {
    await apiClient.delete<BaseResponse<void>>(`/meetings/${meetingId}`);
  },

  /**
   * Tham gia phòng họp (FR-MEET-02)
   */
  async joinMeeting(meetingId: string): Promise<MeetingJoinInfo> {
    const res = await apiClient.post<BaseResponse<MeetingJoinInfo>>(`/meetings/${meetingId}/join`);
    return res.data.data;
  },

  /**
   * Rời phòng họp: ghi nhận leftAt (#39)
   */
  /**
   * #41: Gỡ một người khỏi danh sách mời (người tổ chức / Trưởng dự án, cuộc họp chưa bắt đầu)
   */
  async removeParticipant(meetingId: string, userId: string): Promise<void> {
    await apiClient.delete(`/meetings/${meetingId}/participants/${userId}`);
  },

  async leaveMeeting(meetingId: string): Promise<MeetingParticipant> {
    const res = await apiClient.post<BaseResponse<MeetingParticipant>>(`/meetings/${meetingId}/leave`);
    return res.data.data;
  },

  /**
   * Kết thúc cuộc họp (FR-MEET-04)
   */
  async endMeeting(meetingId: string): Promise<MeetingItem> {
    const res = await apiClient.post<BaseResponse<MeetingItem>>(`/meetings/${meetingId}/end`);
    return res.data.data;
  },

  /**
   * Gửi file ghi âm micro của mình (FR-MEET-05, phiên R3): một file mỗi lần vào phòng
   */
  async uploadAudio(
    meetingId: string,
    audio: Blob,
    recordingStartedAt: number,
    durationMs: number
  ): Promise<MeetingAudioUploadResult> {
    const ext = audio.type.startsWith('audio/ogg') ? 'ogg' : audio.type.startsWith('audio/mp4') ? 'm4a' : 'webm';
    const formData = new FormData();
    formData.append('file', audio, `recording.${ext}`);
    formData.append('recordingStartedAt', String(recordingStartedAt));
    formData.append('durationMs', String(durationMs));
    const res = await apiClient.post<BaseResponse<MeetingAudioUploadResult>>(
      `/meetings/${meetingId}/audio`,
      formData,
      { headers: { 'Content-Type': 'multipart/form-data' }, timeout: 60000 }
    );
    return res.data.data;
  },

  /**
   * Nộp hoặc cập nhật biên bản thoại transcript (FR-MEET-05)
   */
  async submitTranscript(meetingId: string, payload: SubmitTranscriptPayload): Promise<MeetingTranscript> {
    const res = await apiClient.post<BaseResponse<MeetingTranscript>>(
      `/meetings/${meetingId}/transcript`,
      payload
    );
    return res.data.data;
  },

  /**
   * Chạy lại job nền (phiên R2): biên bản ghi âm lỗi thì tạo lại từ ghi âm, biên bản đã có thì chỉ chạy AI.
   * Organizer / Trưởng dự án; đang chạy → 409.
   */
  async reprocessTranscript(meetingId: string): Promise<MeetingTranscript> {
    const res = await apiClient.post<BaseResponse<MeetingTranscript>>(`/meetings/${meetingId}/transcript/reprocess`);
    return res.data.data;
  },

  /**
   * Lấy nội dung biên bản thoại transcript của cuộc họp
   */
  async getTranscript(meetingId: string): Promise<MeetingTranscript> {
    const res = await apiClient.get<BaseResponse<MeetingTranscript>>(`/meetings/${meetingId}/transcript`);
    return res.data.data;
  },

  /**
   * Kích hoạt Meeting Intelligence trích xuất 6 nhóm tín hiệu (FR-AI-06 -> FR-AI-09)
   */
  async extractSignals(meetingId: string): Promise<AiMeetingSuggestion[]> {
    const res = await apiClient.post<BaseResponse<AiMeetingSuggestion[]>>(
      `/meetings/${meetingId}/extract-signals`,
      null,
      { timeout: 60000 }
    );
    return res.data.data;
  },

  /**
   * Lấy danh sách các đề xuất AI đã trích xuất từ cuộc họp (FR-AI-10)
   */
  async getSuggestions(meetingId: string): Promise<AiMeetingSuggestion[]> {
    const res = await apiClient.get<BaseResponse<AiMeetingSuggestion[]>>(
      `/meetings/${meetingId}/suggestions`
    );
    return res.data.data;
  },

  /**
   * Chuyển đổi gợi ý AI thành Task chính thức trên Kanban (BR-AI-01, BR-AI-06, FR-AI-18)
   */
  async convertSuggestionToTask(
    suggestionId: string,
    data?: {
      title?: string;
      description?: string;
      priority?: string;
      deadline?: string;
      assigneeId?: string;
    }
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
  async rejectSuggestion(suggestionId: string): Promise<AiMeetingSuggestion> {
    const res = await apiClient.patch<BaseResponse<AiMeetingSuggestion>>(
      `/ai-suggestions/${suggestionId}/reject`
    );
    return res.data.data;
  },

  /**
   * Khôi phục đề xuất AI đã bị từ chối
   */
  async restoreSuggestion(suggestionId: string): Promise<AiMeetingSuggestion> {
    const res = await apiClient.patch<BaseResponse<AiMeetingSuggestion>>(
      `/ai-suggestions/${suggestionId}/restore`
    );
    return res.data.data;
  },
};
