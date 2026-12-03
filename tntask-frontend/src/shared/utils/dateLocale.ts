/**
 * Locale dùng cho toLocale*String theo ngôn ngữ giao diện hiện tại.
 * @param language - i18n.language (ví dụ 'vi', 'en', 'en-US')
 */
export const getDateLocale = (language?: string): 'vi-VN' | 'en-US' =>
  language?.toLowerCase().startsWith('en') ? 'en-US' : 'vi-VN';

/** Hiển thị ngày dạng 'YYYY-MM-DD' (LocalDate từ backend) theo ngôn ngữ giao diện, không lệch múi giờ. */
export const formatDateOnly = (value: string, language?: string): string => {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
  if (!m) return value;
  return new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3])).toLocaleDateString(getDateLocale(language));
};
