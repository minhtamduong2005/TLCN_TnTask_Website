import { TFunction } from 'i18next';

/**
 * #88: thông báo lưu trong state của banner lỗi/thành công.
 * Dạng key được dịch lúc render (đổi ngôn ngữ thì banner đổi theo);
 * dạng text là thông báo server trả về (backend luôn trả tiếng Việt), hiển thị nguyên văn.
 */
export type UiMessage =
  | { key: string; fallback: string; params?: Record<string, unknown> }
  | { text: string };

export const uiKey = (key: string, fallback: string, params?: Record<string, unknown>): UiMessage => ({
  key,
  fallback,
  params,
});

/** Đọc thông báo lỗi: `response.data.message` của server, rồi `message`; chỉ trả chuỗi không rỗng. */
export const extractErrorText = (err: unknown): string | undefined => {
  const e = err as { response?: { data?: { message?: unknown } }; message?: unknown } | null | undefined;
  const text = e?.response?.data?.message || e?.message;
  return typeof text === 'string' && text ? text : undefined;
};

/** Chỉ đọc `response.data.message` do server trả (không lấy `message` của axios). */
export const extractServerMessage = (err: unknown): string | undefined => {
  const text = (err as { response?: { data?: { message?: unknown } } } | null | undefined)?.response?.data?.message;
  return typeof text === 'string' && text ? text : undefined;
};

/** Lỗi có thông báo từ server thì giữ nguyên văn, không thì dùng key i18n. */
export const uiError = (err: unknown, key: string, fallback: string): UiMessage => {
  const text = extractErrorText(err);
  return text ? { text } : uiKey(key, fallback);
};

export const formatUiMessage = (t: TFunction, m: UiMessage): string =>
  'text' in m ? m.text : (t(m.key, { defaultValue: m.fallback, ...m.params }) as string);
