import { TFunction } from 'i18next';

/**
 * Nhãn trạng thái cuộc họp (SCHEDULED, ONGOING, ENDED, CANCELLED).
 */
export const getMeetingStatusLabel = (status: string, t: TFunction): string => {
  if (!status) return '';
  return t(`meeting:status.${status.toLowerCase()}`, { defaultValue: status });
};

/**
 * Nhãn trạng thái biên bản (PROCESSING, COMPLETED, FAILED, NO_DATA) — phiên R4.
 */
export const getTranscriptStatusLabel = (status: string | null | undefined, t: TFunction): string => {
  if (!status) return '';
  return t(`meeting:pipeline.transcript.${status.toLowerCase()}`, { defaultValue: status });
};

/**
 * Nhãn trạng thái bước AI của biên bản (NONE, RUNNING, DONE, FAILED) — phiên R4.
 */
export const getTranscriptAiStatusLabel = (status: string | null | undefined, t: TFunction): string => {
  if (!status) return '';
  return t(`meeting:pipeline.ai.${status.toLowerCase()}`, { defaultValue: status });
};

export type MeetingPipelineTone = 'progress' | 'error' | 'muted' | 'done';

/**
 * Một nhãn gộp cho thẻ cuộc họp trong danh sách: trạng thái biên bản, hoặc bước AI khi biên bản đã xong.
 * null khi chưa có biên bản.
 */
export const getMeetingPipelineLabel = (
  m: { transcriptStatus?: string | null; aiStatus?: string | null },
  t: TFunction
): { text: string; tone: MeetingPipelineTone } | null => {
  switch (m.transcriptStatus) {
    case 'PROCESSING':
      return { text: getTranscriptStatusLabel('PROCESSING', t), tone: 'progress' };
    case 'FAILED':
      return { text: getTranscriptStatusLabel('FAILED', t), tone: 'error' };
    case 'NO_DATA':
      return { text: getTranscriptStatusLabel('NO_DATA', t), tone: 'muted' };
    case 'COMPLETED':
      if (m.aiStatus === 'RUNNING') return { text: getTranscriptAiStatusLabel('RUNNING', t), tone: 'progress' };
      if (m.aiStatus === 'FAILED') return { text: getTranscriptAiStatusLabel('FAILED', t), tone: 'error' };
      return { text: getTranscriptStatusLabel('COMPLETED', t), tone: 'done' };
    default:
      return null;
  }
};

/** Lớp màu cho nhãn của getMeetingPipelineLabel */
export const meetingPipelineToneClass = (tone: MeetingPipelineTone): string => {
  switch (tone) {
    case 'progress':
      return 'text-primary';
    case 'error':
      return 'text-error';
    case 'muted':
      return 'text-on-surface-variant';
    default:
      return 'text-emerald-600 dark:text-emerald-400';
  }
};

/**
 * Nhãn loại tín hiệu AI trích từ cuộc họp (ACTION_ITEM, DECISION, BLOCKER, RISK, DEPENDENCY, REQUIREMENT).
 */
export const getMeetingSignalTypeLabel = (type: string, t: TFunction): string => {
  if (!type) return '';
  return t(`meeting:ai.type.${type.toLowerCase()}`, { defaultValue: type });
};
