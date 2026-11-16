import { TFunction } from 'i18next';

/**
 * Nhãn trạng thái cuộc họp (SCHEDULED, ONGOING, ENDED, CANCELLED).
 */
export const getMeetingStatusLabel = (status: string, t: TFunction): string => {
  if (!status) return '';
  return t(`meeting:status.${status.toLowerCase()}`, { defaultValue: status });
};

/**
 * Nhãn loại tín hiệu AI trích từ cuộc họp (ACTION_ITEM, DECISION, BLOCKER, RISK, DEPENDENCY, REQUIREMENT).
 */
export const getMeetingSignalTypeLabel = (type: string, t: TFunction): string => {
  if (!type) return '';
  return t(`meeting:ai.type.${type.toLowerCase()}`, { defaultValue: type });
};
