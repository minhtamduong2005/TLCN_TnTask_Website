export type MeetingStatus = 'SCHEDULED' | 'ONGOING' | 'ENDED' | 'CANCELLED';
export type ParticipantStatus = 'INVITED' | 'JOINED' | 'DECLINED';
export type SignalType = 'ACTION_ITEM' | 'DECISION' | 'REQUIREMENT' | 'BLOCKER' | 'DEPENDENCY' | 'RISK';

/** NO_DATA = không có ghi âm để tạo biên bản (FR-AI-07) */
export type TranscriptStatus = 'PROCESSING' | 'COMPLETED' | 'FAILED' | 'NO_DATA';
export type TranscriptSource = 'MANUAL' | 'AUDIO';
export type TranscriptAiStatus = 'NONE' | 'RUNNING' | 'DONE' | 'FAILED';

export interface MeetingParticipant {
  id: string;
  userId: string;
  fullName: string;
  email: string;
  avatarUrl?: string | null;
  status: ParticipantStatus;
  joinedAt?: string | null;
  leftAt?: string | null;
}

/** Thông tin vào phòng từ POST /meetings/{id}/join (#36) */
export interface MeetingJoinInfo {
  participant: MeetingParticipant;
  domain: string;
  roomName: string;
  jwt: string | null;
  externalApiUrl: string;
  roomUrl: string;
}

export interface MeetingTranscript {
  id: string;
  meetingId: string;
  content: string;
  processingStatus: TranscriptStatus;
  /** MANUAL = nhập/dán tay; AUDIO = tạo tự động từ ghi âm (phiên R2) */
  source?: TranscriptSource | null;
  aiStatus?: TranscriptAiStatus | null;
  errorMessage?: string | null;
  createdAt: string;
}

/** Kết quả POST /meetings/{id}/audio */
export interface MeetingAudioUploadResult {
  id: string;
  /** Số file ghi âm cuộc họp đã nhận (của mọi người) */
  receivedCount: number;
}

export interface MeetingItem {
  id: string;
  projectId: string;
  projectName: string;
  workspaceId: string;
  organizerId: string;
  organizerName: string;
  organizerAvatar?: string | null;
  title: string;
  scheduledTime: string;
  startedAt?: string | null;
  endedAt?: string | null;
  status: MeetingStatus;
  roomUrl: string;
  participantCount: number;
  hasTranscript: boolean;
  transcriptStatus?: TranscriptStatus | null;
  transcriptSource?: TranscriptSource | null;
  aiStatus?: TranscriptAiStatus | null;
  /** Số file ghi âm còn lưu trên server (về 0 khi biên bản đã tạo xong) */
  audioCount?: number;
  createdAt: string;
}

export interface MeetingDetail extends MeetingItem {
  participants: MeetingParticipant[];
  transcript?: MeetingTranscript | null;
  aiSuggestionCount: number;
  /** Người xem là người tổ chức, Trưởng dự án hoặc OWNER (được lưu biên bản, phân tích lại) */
  canManage?: boolean;
}

export interface CreateMeetingPayload {
  title: string;
  scheduledTime: string; // ISO string
  invitedUserIds?: string[];
}

export interface UpdateMeetingPayload {
  title?: string;
  scheduledTime?: string;
  invitedUserIds?: string[];
}

export interface SubmitTranscriptPayload {
  content: string;
}

export interface AiMeetingSuggestion {
  id: string;
  relatedTaskId?: string | null;
  chatMessageId?: string | null;
  meetingTranscriptId?: string | null;
  type: SignalType;
  title: string;
  description: string;
  source: 'CHAT' | 'MEETING';
  sourceReference: string;
  status: 'PENDING' | 'ACCEPTED' | 'EDITED' | 'REJECTED';
  suggestedAssignee?: string | null;
  suggestedPriority?: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT' | null;
  suggestedDeadline?: string | null;
  createdAt: string;
  /** BR-AI-02: người dùng hiện tại (PM) được chuyển đổi/từ chối gợi ý */
  canReview?: boolean;
}
