import { TFunction } from 'i18next';

/**
 * Thời gian tương đối ("Vừa xong", "5 phút trước"...) dùng chung cho thông báo và nhật ký.
 * Quá 7 ngày thì hiển thị ngày theo `fallbackFormat`.
 */
export const formatRelativeTime = (
  isoString: string | undefined,
  t: TFunction,
  locale: string,
  fallbackFormat: Intl.DateTimeFormatOptions,
): string => {
  if (!isoString) return '';
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return isoString;

  const diffSec = Math.floor((Date.now() - date.getTime()) / 1000);
  const diffMin = Math.floor(diffSec / 60);
  const diffHour = Math.floor(diffMin / 60);
  const diffDay = Math.floor(diffHour / 24);

  if (diffSec < 45) return t('common:time.justNow', 'Vừa xong');
  if (diffMin < 60) return t('common:time.minutesAgo', '{{count}} phút trước', { count: Math.max(diffMin, 1) });
  if (diffHour < 24) return t('common:time.hoursAgo', '{{count}} giờ trước', { count: diffHour });
  if (diffDay === 1) return t('common:time.yesterday', 'Hôm qua');
  if (diffDay < 7) return t('common:time.daysAgo', '{{count}} ngày trước', { count: diffDay });
  return date.toLocaleDateString(locale, fallbackFormat);
};
