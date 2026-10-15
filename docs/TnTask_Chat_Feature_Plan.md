# Kế hoạch phát triển tính năng Chatting & Collaboration (Phân hệ 3.7 - TnTask)

Tài liệu này đặc tả kế hoạch chi tiết để phát triển phân hệ **Chatting & Collaboration** (FR-CHAT-01 → FR-CHAT-06) trong hệ thống TnTask, dựa trên kiến trúc Modular Monolith (Spring Boot, WebSocket, PostgreSQL, Redis) và Frontend (React, TypeScript, STOMP/SockJS, TailwindCSS).

---

## 1. Tổng quan & Phạm vi nghiệp vụ

Phân hệ Chatting đóng vai trò là **kênh trao đổi ngữ cảnh thời gian thực** của đội ngũ và là **nguồn dữ liệu đầu vào cho phân hệ AI Trích xuất thông tin** (Chat Intelligence):

1. **Project Channel Chat**: Kênh chat chung cho từng Dự án, mọi thành viên trong dự án có thể trao đổi tiến độ.
2. **Contextual Task Discussion**: Khung thảo luận gắn với từng Task cụ thể (`task_id IS NOT NULL`).
3. **Thread / Reply**: Trả lời nối tiếp theo từng tin nhắn gốc (`parent_message_id`).
4. **@Mention & Notifications**: Tag tên thành viên (`@username`), kích hoạt thông báo realtime qua phân hệ Notification.
5. **Đính kèm tài liệu & hình ảnh**: Upload và xem trước tệp tài liệu liên quan đến dự án/task.
6. **AI Extraction Integration**: Cầu nối dữ liệu để Phân hệ AI (`ai/extraction`) trích xuất *Action Items, Decisions, Blockers, Requirements* thành các Task gợi ý.

---

## 2. Kiến trúc Kỹ thuật & Luồng Dữ liệu

### 2.1. Sơ đồ tuần tự trao đổi tin nhắn (Sequence Diagram)

```mermaid
sequenceDiagram
    autonumber
    actor User as Client (React/STOMP)
    participant WS as WebSocket Broker (/ws)
    participant Auth as ChannelInterceptor (JWT)
    participant ChatService as ChatService (BE)
    participant DB as PostgreSQL
    participant Redis as Redis Pub/Sub
    participant AI as AI Extraction Service

    User->>WS: CONNECT (headers: { Authorization: "Bearer <token>" })
    WS->>Auth: Validate JWT & User Claims
    Auth-->>WS: Authenticated & Session Bound
    User->>WS: SUBSCRIBE /topic/project/{projectId}
    
    User->>WS: SEND /app/chat.send (Payload: content, taskId, mentions, files)
    WS->>ChatService: handleSendMessage()
    ChatService->>DB: Save ChatMessage, ChatMention, FileAttachment
    ChatService->>Redis: Publish message event (Hỗ trợ mở rộng đa instance)
    ChatService->>WS: Broadcast /topic/project/{projectId} & /topic/task/{taskId}
    WS-->>User: Nhận tin nhắn mới (Realtime)
    
    opt Có yêu cầu AI Trích xuất (hoặc trigger tự động)
        ChatService->>AI: Trigger ChatExtractionService (Async)
        AI->>DB: Tạo ai_suggestion (Source = CHAT)
    end
```

### 2.2. Thiết kế CSDL (Đã định hình tại migration `V1__init_schema.sql`)

* **`chat_message`**:
  * `id`: UUID (Primary Key)
  * `project_id`: UUID (FK `project.id`, ON DELETE CASCADE)
  * `task_id`: UUID (FK `task.id`, ON DELETE CASCADE, NULL = Kênh chung Project)
  * `sender_id`: UUID (FK `user.id`, ON DELETE RESTRICT)
  * `parent_message_id`: UUID (FK `chat_message.id`, ON DELETE SET NULL - phục vụ Thread)
  * `content`: TEXT
  * `sent_at`: TIMESTAMPTZ (DEFAULT now())

* **`chat_mention`**:
  * `chat_message_id`: UUID (FK `chat_message.id`)
  * `user_id`: UUID (FK `user.id`)
  * PK: `(chat_message_id, user_id)`

* **`file_attachment`**:
  * `id`: UUID
  * `chat_message_id`: UUID (FK `chat_message.id`)
  * `file_name`, `file_url`, `file_type`, `file_size`, `uploaded_at`

* **`ai_suggestion`**:
  * Khóa ngoại liên kết `chat_message_id` với `source = 'CHAT'`.

---

## 3. Phân rã Công việc (Work Breakdown Structure - WBS)

```
Tính năng Chatting (TnTask)
├── Giai đoạn 1: Hạ tầng Core Backend & WebSocket Broker
├── Giai đoạn 2: Nghiệp vụ Backend & REST API
├── Giai đoạn 3: WebSocket Client & Quản lý State Frontend
├── Giai đoạn 4: Xây dựng Giao diện Chat UI/UX (React)
├── Giai đoạn 5: Tích hợp Hệ thống (AI, Notification, File Storage)
└── Giai đoạn 6: Testing, Tối ưu & Đóng gói
```

### Giai đoạn 1: Hạ tầng Core Backend & WebSocket Broker (Tuần 1)
*Mục tiêu: Thiết lập kênh truyền thông STOMP over SockJS an toàn và bảo mật JWT.*

* [ ] **1.1. Cấu hình WebSocket Broker**:
  * Tạo `WebSocketConfig.java` kế thừa `WebSocketMessageBrokerConfigurer`.
  * Đăng ký endpoint `/ws` hỗ trợ SockJS fallback.
  * Cấu hình Message Broker: `/topic` (Public/Broadcast), `/queue` (Tin nhắn cá nhân), `/app` (Application destination prefix).
* [ ] **1.2. Xác thực JWT trên WebSocket Handshake / Connect**:
  * Tạo `WebSocketAuthInterceptor` (kế thừa `ChannelInterceptor`) chặn sự kiện `StompCommand.CONNECT`.
  * Trích xuất token từ Native Header `Authorization: Bearer <token>`, giải mã và set `Principal` vào context.
  * Kiểm tra quyền truy cập khi client gửi lệnh `SUBSCRIBE` (chặn xem tin nhắn của Project người dùng không thuộc về).
* [ ] **1.3. Ánh xạ Entity & JPA Repository**:
  * Tạo Entity tại `com.tntask.modules.chat.entity`: `ChatMessage`, `ChatMention`, `FileAttachment`.
  * Tạo Repository tại `com.tntask.modules.chat.repository`: `ChatMessageRepository`, `FileAttachmentRepository`.

---

### Giai đoạn 2: Nghiệp vụ Backend & REST API (Tuần 1 - Tuần 2)
*Mục tiêu: Đầy đủ nghiệp vụ gửi/nhận, truy vấn lịch sử tin nhắn và tương tác thread.*

* [ ] **2.1. DTO & Validation**:
  * `SendMessageRequest`, `ChatMessageResponse`, `ThreadMessageResponse`, `ChatMentionDto`.
* [ ] **2.2. Xử lý Service (`ChatService`)**:
  * Phân quyền: Kiểm tra User có thuộc Project/Workspace trước khi cho phép đọc/gửi tin nhắn.
  * Lưu trữ tin nhắn, bóc tách danh sách `@mentions` và tệp đính kèm trong Transaction.
  * Hỗ trợ tìm kiếm tin nhắn theo từ khóa trong Project/Task.
* [ ] **2.3. REST Controller & STOMP Controller**:
  * `GET /api/v1/projects/{projectId}/messages`: Phân trang lịch sử tin nhắn (hỗ trợ cursor/timestamp pagination để tối ưu infinite scroll).
  * `GET /api/v1/tasks/{taskId}/messages`: Lấy tin nhắn trao đổi trong Task.
  * `GET /api/v1/messages/{messageId}/thread`: Lấy luồng trao đổi con (Thread replies).
  * `@MessageMapping("/chat.send")`: Tiếp nhận tin nhắn gửi qua WebSocket, broadcast tới subscriber `/topic/project/{projectId}` hoặc `/topic/task/{taskId}`.

---

### Giai đoạn 3: WebSocket Client & Quản lý State Frontend (Tuần 2)
*Mục tiêu: Tạo lớp kết nối realtime ổn định, tự động reconnect và đồng bộ cache.*

* [ ] **3.1. Hook kết nối WebSocket dùng chung**:
  * Xây dựng `useWebSocket` tại `tntask-frontend/src/shared/hooks/useWebSocket.ts` sử dụng `sockjs-client` và `stompjs`.
  * Xử lý auto-reconnect với exponential backoff khi rớt mạng; truyền JWT access token trong handshake headers.
* [ ] **3.2. Types & API Client**:
  * Khai báo TypeScript types tại `src/features/chat/types/chat.types.ts`.
  * Tạo API service tại `src/features/chat/api/chatApi.ts` gọi các endpoint bằng Axios instance.
* [ ] **3.3. React Query & Optimistic Updates**:
  * Custom hook `useChatMessages(projectId, taskId)` sử dụng `useInfiniteQuery` của TanStack React Query.
  * Cập nhật tin nhắn vào cache ngay khi gửi (Optimistic Update) và cập nhật trạng thái đã gửi khi nhận ACK từ server.

---

### Giai đoạn 4: Xây dựng Giao diện Chat UI/UX (Tuần 3)
*Mục tiêu: Giao diện hiện đại, mượt mà, chuẩn Design System của TnTask.*

* [ ] **4.1. Layout Kênh Chat Project (`ProjectChatView.tsx`)**:
  * Khung danh sách tin nhắn với auto-scroll xuống đáy khi có tin mới; giữ nguyên vị trí scroll khi cuộn ngược lên để load lịch sử.
  * Thanh nhập liệu `ChatInput.tsx`: Hỗ trợ gõ nhiều dòng (Auto-resize textarea), gửi bằng phím `Enter` (`Shift + Enter` xuống dòng).
* [ ] **4.2. Khung thảo luận Task (`TaskDiscussionTab.tsx`)**:
  * Tích hợp vào Task Detail Modal/Drawer hiện tại, hỗ trợ thảo luận nhanh ngay trên ngữ cảnh công việc.
* [ ] **4.3. Message Item & Sub-components**:
  * `MessageItem.tsx`: Avatar, tên người gửi, thời gian format tương đối (hôm nay, x phút trước), highlight nếu là tin nhắn của chính mình.
  * `MentionPopover.tsx`: Popover danh sách gợi ý thành viên khi người dùng gõ `@`.
  * `FileAttachmentPreview.tsx`: Hiển thị icon file, tên, dung lượng, và xem ảnh trực tiếp (Lightbox/Image modal).
  * `ThreadReplyPanel.tsx`: Cột phụ (side panel) mở rộng hiển thị các câu trả lời cho một tin nhắn cụ thể.

---

### Giai đoạn 5: Tích hợp Hệ thống (AI, Notification, Upload) (Tuần 4)
*Mục tiêu: Kết nối phân hệ Chat với các mảnh ghép còn lại của TnTask.*

* [x] **5.1. Tích hợp Đính kèm Tệp (Cloudinary Storage)**:
  * Tích hợp Cloudinary Cloud Storage (`resource_type: "auto"`) cho ảnh, PDF, tài liệu và media với dự phòng fallback local storage.
* [x] **5.2. Tích hợp Phân hệ Notification**:
  * Khi có `@mention` trong tin nhắn: Tự động tạo bản ghi vào bảng `notification` và phát socket real-time tới kênh `/topic/user/{userId}/notifications`.
* [x] **5.3. Tích hợp AI Extraction (Đặc trưng cốt lõi của đề tài)**:
  * Nút **"Trích xuất AI" (Extract to Task)** trên từng tin nhắn trao đổi.
  * `AiExtractionService` tự động phát hiện Action Items, phân tích mức độ ưu tiên/hạn chót và lưu vào `ai_suggestion`.
  * Hỗ trợ 1-click phê duyệt chuyển đổi thành Task chính thức và ghi vết `ai_trace_link` (BR-AI-06).

---

### Giai đoạn 6: Testing, Tối ưu & Đóng gói (Tuần 5)
*Mục tiêu: Đảm bảo hiệu năng, bảo mật và trải nghiệm không lỗi.*

* [ ] **6.1. Unit & Integration Test**:
  * Test bảo mật WebSocket (chặn token không hợp lệ, chặn user không thuộc Project).
  * Test logic lưu trữ tin nhắn, phân trang tin nhắn cũ không bị trùng lặp.
* [ ] **6.2. Kiểm thử Tải & Edge Cases**:
  * Xử lý trường hợp mất kết nối mạng và reconnect liên tục.
  * Xử lý tin nhắn dài, XSS injection trong nội dung chat (Sanitize HTML).
  * Đo đạc độ trễ nhận tin nhắn qua WebSocket (< 200ms).

---

## 4. Lộ trình Triển khai (Timeline & Milestones)

| Tuần | Trọng tâm | Deliverables chính |
| :--- | :--- | :--- |
| **Tuần 1** | Hạ tầng WebSocket & Data Layer | WebSocketConfig với JWT Interceptor, Entity/Repo Chat, schema migration kiểm tra đầy đủ. |
| **Tuần 2** | Nghiệp vụ BE & Hook FE | REST API lịch sử chat, STOMP handler gửi tin, hook `useWebSocket` phía React kết nối thông suốt. |
| **Tuần 3** | Xây dựng Giao diện Chat FE | UI Kênh Chat Project, Tab thảo luận trong Task detail, @mention popover, Thread reply. |
| **Tuần 4** | Tích hợp AI & Notification | Gửi file đính kèm, push thông báo khi được mention, nút trích xuất AI sinh đề xuất Task. |
| **Tuần 5** | Test, Polish & Tài liệu hóa | Kiểm thử tải, xử lý reconnect/offline, viết tài liệu API (Swagger) và hướng dẫn sử dụng. |

---

## 5. Rủi ro Kỹ thuật & Giải pháp Phòng ngừa

1. **Rủi ro Token JWT hết hạn trên WebSocket Session**:
   * *Nguyên nhân*: WebSocket giữ kết nối lâu dài, token hết hạn sau 24h nhưng session vẫn mở.
   * *Giải pháp*: Lắng nghe sự kiện expired từ server hoặc định kỳ client gửi ping làm mới chứng thực, ngắt kết nối an toàn nếu refresh thất bại.
2. **Rủi ro quá tải tin nhắn lịch sử (Memory Leak / UI giật lag)**:
   * *Giải pháp*: Áp dụng phân trang theo con trỏ (`cursor-based pagination` dựa trên `sent_at` hoặc `id`), kết hợp ảo hóa danh sách (`react-window` hoặc `tanstack virtual`) nếu số lượng tin nhắn quá lớn.
3. **Bảo mật kênh trao đổi (Data Isolation)**:
   * *Giải pháp*: Tuyệt đối không cho client tự do subscribe kênh của project khác. Validate quyền thành viên project trong `ChannelInterceptor` ngay tại thời điểm client gửi lệnh `SUBSCRIBE`.
