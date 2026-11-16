/**
 * Locale dùng cho toLocale*String theo ngôn ngữ giao diện hiện tại.
 * @param language - i18n.language (ví dụ 'vi', 'en', 'en-US')
 */
export const getDateLocale = (language?: string): 'vi-VN' | 'en-US' =>
  language?.toLowerCase().startsWith('en') ? 'en-US' : 'vi-VN';
