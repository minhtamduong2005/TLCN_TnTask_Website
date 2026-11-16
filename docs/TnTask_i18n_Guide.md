# TnTask — Hướng dẫn tích hợp Internationalization (i18n)

> Phạm vi tài liệu: Frontend (ReactJS + Vite), hỗ trợ **Tiếng Việt** và **Tiếng Anh**, dùng thư viện **react-i18next**. Phần xử lý đa ngôn ngữ ở Backend (Spring Boot) và nội dung AI Assistant sinh ra sẽ được xử lý ở giai đoạn sau, không thuộc phạm vi tài liệu này.

---

## 1. Cài đặt

```bash
npm install i18next react-i18next i18next-browser-languagedetector
```

| Package | Vai trò |
|---|---|
| `i18next` | Engine i18n lõi |
| `react-i18next` | Binding cho React (hook `useTranslation`) |
| `i18next-browser-languagedetector` | Tự động phát hiện ngôn ngữ trình duyệt lần đầu truy cập |

---

## 2. Cấu trúc thư mục

Tổ chức file dịch theo **namespace = feature** (khớp cấu trúc `features/` đã thiết kế), tránh dồn tất cả vào 1 file lớn khó bảo trì:

```
src/
├── i18n/
│   ├── index.ts                  # Khởi tạo i18next
│   └── locales/
│       ├── vi/
│       │   ├── common.json       # Nút bấm, label dùng chung (Lưu, Hủy, Xóa...)
│       │   ├── auth.json         # 3.1
│       │   ├── workspace.json    # 3.2
│       │   ├── project.json      # 3.3
│       │   ├── task.json         # 3.5
│       │   ├── kanban.json       # 3.6
│       │   ├── chat.json         # 3.7
│       │   ├── meeting.json      # 3.8
│       │   ├── ai-assistant.json # 3.9
│       │   └── notification.json # 3.10
│       └── en/
│           └── (cùng cấu trúc với vi/)
```

## 3. Khởi tạo i18next (`src/i18n/index.ts`)

```ts
import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import LanguageDetector from 'i18next-browser-languagedetector';

import viCommon from './locales/vi/common.json';
import viAuth from './locales/vi/auth.json';
import viTask from './locales/vi/task.json';
// ...import các namespace còn lại

import enCommon from './locales/en/common.json';
import enAuth from './locales/en/auth.json';
import enTask from './locales/en/task.json';
// ...import các namespace còn lại

i18n
  .use(LanguageDetector)
  .use(initReactI18next)
  .init({
    resources: {
      vi: { common: viCommon, auth: viAuth, task: viTask /* ... */ },
      en: { common: enCommon, auth: enAuth, task: enTask /* ... */ },
    },
    fallbackLng: 'vi',              // Ngôn ngữ mặc định nếu không xác định được
    ns: ['common', 'auth', 'task' /* ... */],
    defaultNS: 'common',
    interpolation: { escapeValue: false }, // React đã tự chống XSS
    detection: {
      order: ['localStorage', 'navigator'],
      caches: ['localStorage'],
      lookupLocalStorage: 'tntask_language',
    },
  });

export default i18n;
```

Import file này một lần duy nhất ở entry point (`main.tsx`), trước khi render `<App />`.

## 4. Sử dụng trong component

```tsx
import { useTranslation } from 'react-i18next';

function TaskCard() {
  const { t } = useTranslation('task'); // chỉ định namespace

  return (
    <button>{t('actions.markAsDone')}</button>
    // task.json (vi): { "actions": { "markAsDone": "Đánh dấu hoàn thành" } }
    // task.json (en): { "actions": { "markAsDone": "Mark as Done" } }
  );
}
```

Với interpolation (ví dụ thông báo có tên người dùng — dùng trong `notification.json`, `chat.json`):

```json
// vi: { "mention": "{{userName}} đã nhắc đến bạn" }
// en: { "mention": "{{userName}} mentioned you" }
```

```tsx
t('mention', { userName: 'Thụy' })
```

## 5. UI chọn ngôn ngữ lần đầu vào web (Language Onboarding)

Vì `i18next-browser-languagedetector` chỉ **đoán** ngôn ngữ dựa trên trình duyệt (`navigator.language`), không phải lúc nào cũng đúng ý người dùng — cần một bước xác nhận rõ ràng ở lần truy cập đầu tiên:

- **Kích hoạt:** kiểm tra `localStorage.getItem('tntask_language')` — nếu chưa tồn tại (nghĩa là lần đầu truy cập), hiển thị modal chọn ngôn ngữ **trước khi** vào màn hình Đăng nhập/Đăng ký.
- **Giao diện:** modal đơn giản, 2 lựa chọn (Tiếng Việt / English), có thể kèm cờ quốc gia hoặc icon để trực quan hơn.
- **Xử lý khi chọn:** gọi `i18n.changeLanguage('vi' | 'en')`, đồng thời lưu vào `localStorage.setItem('tntask_language', ...)` để không hỏi lại các lần sau.
- **Vị trí trong luồng:** modal này độc lập với xác thực (không cần đăng nhập mới thấy được), nên đặt ở cấp `App.tsx`, hiển thị đè lên toàn bộ ứng dụng cho đến khi người dùng chọn xong.
- **Cho phép đổi lại sau:** vẫn cần một nút chuyển ngôn ngữ (dropdown Vi/En) đặt cố định ở Header/Settings, phòng trường hợp người dùng chọn nhầm lúc đầu hoặc muốn đổi ngôn ngữ giữa chừng.

```tsx
function LanguageOnboardingModal() {
  const { i18n } = useTranslation();
  const [visible, setVisible] = useState(
    () => !localStorage.getItem('tntask_language')
  );

  const handleSelect = (lng: 'vi' | 'en') => {
    i18n.changeLanguage(lng);
    localStorage.setItem('tntask_language', lng);
    setVisible(false);
  };

  if (!visible) return null;

  return (
    <Modal>
      <button onClick={() => handleSelect('vi')}>🇻🇳 Tiếng Việt</button>
      <button onClick={() => handleSelect('en')}>🇬🇧 English</button>
    </Modal>
  );
}
```

## 6. Quy ước đặt key dịch

- Key dạng `feature.section.action`, viết thường, phân tách bằng dấu chấm: ví dụ `task.card.deadline`, `ai.suggestion.acceptButton`.
- Không hard-code text tiếng Việt/Anh trực tiếp trong component — mọi text hiển thị đều phải đi qua `t(...)`, kể cả text ngắn, để tránh sót khi rà soát sau này.
- Với nhãn trạng thái có tập giá trị cố định (Task status, AI Suggestion type...), nên dịch qua một object mapping tập trung thay vì rải rác nhiều nơi:

```ts
// src/shared/utils/taskStatusLabel.ts
export const getTaskStatusLabel = (status: string, t: TFunction) =>
  t(`task.status.${status.toLowerCase()}`);
// key: task.status.todo, task.status.in_progress, task.status.review, task.status.done, task.status.blocked
```

## 7. Phạm vi chưa xử lý trong tài liệu này

- **Backend (Spring Boot):** thông báo lỗi validation/exception hiện vẫn trả về cố định (chưa đa ngôn ngữ theo `Accept-Language`) — để xử lý ở giai đoạn sau bằng `MessageSource`.
- **Nội dung do AI Assistant sinh ra** (title/description của AI Suggestion — Mục 3.9, báo cáo tiến độ — 3.9.7): hiện chưa xác định rõ AI trả lời theo ngôn ngữ nào (ngôn ngữ gốc Chat/Meeting hay ngôn ngữ hiển thị người dùng) — cần quyết định riêng khi thiết kế prompt, không nằm trong phạm vi i18n UI tĩnh này.
- **Định dạng ngày/giờ theo locale:** dùng `getDateLocale(i18n.language)` (`src/shared/utils/dateLocale.ts`, trả `'vi-VN' | 'en-US'`) cho mọi `toLocale*String`; thời gian tương đối dùng `formatRelativeTime` (`src/shared/utils/relativeTime.ts`, key `common:time.*`). Định dạng số chưa xử lý.
- **Kiểm tra:** `npm run check:i18n` so key giữa `vi/` và `en/` (hai chiều) và báo chuỗi tiếng Việt viết cứng trong `features/meeting|notification|activitylog`.
