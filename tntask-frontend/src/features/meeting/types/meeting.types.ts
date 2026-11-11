export type MeetingStatus = 'SCHEDULED' | 'ONGOING' | 'ENDED' | 'CANCELLED';
export type ParticipantStatus = 'INVITED' | 'JOINED' | 'DECLINED';
export type SignalType = 'ACTION_ITEM' | 'DECISION' | 'REQUIREMENT' | 'BLOCKER' | 'DEPENDENCY' | 'RISK';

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
  processingStatus: 'PROCESSING' | 'COMPLETED' | 'FAILED';
  createdAt: string;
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
  transcriptStatus?: 'PROCESSING' | 'COMPLETED' | 'FAILED' | null;
  createdAt: string;
}

export interface MeetingDetail extends MeetingItem {
  participants: MeetingParticipant[];
  transcript?: MeetingTranscript | null;
  aiSuggestionCount: number;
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
