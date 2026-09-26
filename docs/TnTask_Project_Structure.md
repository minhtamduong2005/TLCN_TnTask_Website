# TnTask — Thiết kế cấu trúc Project

Tài liệu này thiết kế cấu trúc thư mục mã nguồn cho hệ thống TnTask, dựa trên:
- Kiến trúc **Modular Monolith** (SRS Mục 2.5.1)
- Tech stack đã chốt: ReactJS/TS/Vite/Tailwind (FE), Spring Boot/Java (BE), PostgreSQL, Redis (SRS Mục 2.5.2)
- 14 phân hệ chức năng đã đặc tả tại SRS Mục 3 (3.1 → 3.14)
- Nguyên tắc tách biệt module AI/Meeting theo bounded context, hỗ trợ khả năng tách Microservices trong tương lai (NFR-MAINT-01)

> Tài liệu này chỉ mô tả **cấu trúc thư mục và ranh giới module** ở mức tổ chức mã nguồn; không đi vào thiết kế class, API endpoint hay schema CSDL chi tiết (thuộc tài liệu thiết kế kỹ thuật riêng).

---

## 1. Tổng quan kiến trúc

```
                    ┌─────────────────────┐
                    │   Frontend (React)   │
                    │   Vercel Hosting      │
                    └──────────┬───────────┘
                               │ REST API / WebSocket
                    ┌──────────▼───────────┐
                    │  Backend (Spring Boot) │
                    │  Modular Monolith       │
                    │  Railway Hosting         │
                    └───┬────────────┬───────┘
                        │            │
              ┌─────────▼───┐  ┌─────▼──────┐
              │ PostgreSQL  │  │   Redis     │
              └─────────────┘  └─────────────┘
                        │
          ┌─────────────┼─────────────┐
     ┌────▼─────┐               ┌─────▼─────┐
     │ AI Provider│               │   JaaS    │
     │(Gemini/OpenAI)│            │ (Jitsi)   │
     └────────────┘               └───────────┘
```

---

## 2. Cấu trúc Backend (Spring Boot — Modular Monolith)

Nguyên tắc tổ chức: **package theo module nghiệp vụ (package-by-feature)**, mỗi module là một bounded context độc lập, tương ứng 1-1 với các mục 3.1 → 3.14 trong SRS. Mỗi module chứa đầy đủ các tầng riêng (controller/service/repository/dto/entity) để dễ dàng tách thành service độc lập sau này nếu cần.

```
tntask-backend/
├── src/main/java/com/tntask/
│   │
│   ├── common/                      # Thành phần dùng chung toàn hệ thống
│   │   ├── exception/                # Xử lý exception tập trung
│   │   ├── security/                 # JWT filter, RBAC annotation/aspect
│   │   ├── base/                     # BaseEntity, BaseResponse, BaseController
│   │   └── util/
│   │
│   ├── config/                       # Cấu hình toàn cục
│   │   ├── SecurityConfig.java
│   │   ├── WebSocketConfig.java
│   │   ├── SwaggerConfig.java
│   │   ├── RedisConfig.java
│   │   └── CorsConfig.java
│   │
│   ├── modules/                      # === CÁC PHÂN HỆ NGHIỆP VỤ (SRS Mục 3) ===
│   │   │
│   │   ├── auth/                     # 3.1 Authentication & User Management
│   │   │   ├── controller/
│   │   │   ├── service/
│   │   │   ├── repository/
│   │   │   ├── entity/               # User
│   │   │   └── dto/
│   │   │
│   │   ├── workspace/                # 3.2 Workspace Management
│   │   │   └── ...                   # entity: Workspace, WorkspaceMember
│   │   │
│   │   ├── project/                  # 3.3 Project Management
│   │   │   └── ...                   # entity: Project, ProjectMember
│   │   │
│   │   ├── sprint/                   # 3.4 Sprint Management
│   │   │   └── ...                   # entity: Sprint
│   │   │
│   │   ├── task/                     # 3.5 Task & Subtask Management
│   │   │   └── ...                   # entity: Task, Subtask, TaskDependency
│   │   │
│   │   ├── kanban/                   # 3.6 Kanban Board
│   │   │   ├── controller/           # Chủ yếu là WebSocket handler
│   │   │   └── service/              # Tái sử dụng service của module task
│   │   │
│   │   ├── chat/                     # 3.7 Chat and Collaboration
│   │   │   └── ...                   # entity: ChatMessage, Comment, Mention
│   │   │
│   │   ├── meeting/                  # 3.8 Meeting Management
│   │   │   └── ...                   # entity: Meeting, MeetingTranscript
│   │   │
│   │   ├── ai/                       # 3.9 AI Assistant — module lớn nhất
│   │   │   ├── extraction/           # 3.9.2, 3.9.3 — Chat & Meeting Intelligence
│   │   │   │   ├── ChatExtractionService.java
│   │   │   │   └── MeetingExtractionService.java
│   │   │   ├── schema/               # 3.9.4 — Unified Extraction Schema (DTO chuẩn hóa)
│   │   │   │   └── AISuggestionDto.java
│   │   │   ├── suggestion/           # 3.9.5 — Human-in-the-loop (Accept/Edit/Reject)
│   │   │   │   ├── controller/
│   │   │   │   ├── service/
│   │   │   │   └── entity/           # AISuggestion
│   │   │   ├── trace/                # 3.9.6 — Traceability & Linking
│   │   │   │   └── entity/           # AITraceLink
│   │   │   └── report/               # 3.9.7 — AI Progress Report
│   │   │       └── service/
│   │   │
│   │   ├── notification/             # 3.10 Notification
│   │   │   └── ...                   # entity: Notification
│   │   │
│   │   ├── dashboard/                # 3.11 Dashboard and Reporting
│   │   │   └── service/              # Chỉ đọc, tổng hợp từ module task/sprint
│   │   │
│   │   ├── admin/                    # 3.12 Administration
│   │   │   └── ...                   # Chỉ thao tác trên module auth ở cấp hệ thống
│   │   │
│   │   ├── activitylog/              # 3.13 Activity Log
│   │   │   └── ...                   # entity: ActivityLog
│   │   │
│   │   └── search/                   # 3.14 Search & Filter
│   │       └── service/              # Query tổng hợp, không có entity riêng
│   │
│   ├── integration/                  # === TÍCH HỢP DỊCH VỤ BÊN NGOÀI (SRS Mục 4.4) ===
│   │   ├── aiprovider/                # Lớp giao tiếp AI Provider (NFR-MAINT-02)
│   │   │   ├── AIProviderClient.java  # Interface — cho phép đổi Gemini ↔ OpenAI
│   │   │   ├── GeminiClientImpl.java
│   │   │   └── OpenAIClientImpl.java
│   │   └── jaas/                      # Lớp giao tiếp JaaS
│   │       └── JaasMeetingClient.java
│   │
│   └── TnTaskApplication.java
│
├── src/main/resources/
│   ├── application.yml
│   └── db/migration/                 # Flyway/Liquibase migration scripts
│
└── src/test/java/com/tntask/         # Test theo cùng cấu trúc modules/
```

### Ghi chú thiết kế Backend

| Nguyên tắc | Lý do |
|---|---|
| Module `ai/` tách thành 5 sub-module con (extraction, schema, suggestion, trace, report) | Phản ánh đúng 5 mục con 3.9.2–3.9.3, 3.9.4, 3.9.5, 3.9.6, 3.9.7 — đây là phân hệ phức tạp nhất, cần ranh giới rõ trong nội bộ |
| `integration/aiprovider` và `integration/jaas` tách khỏi `modules/` | Đây là lớp tích hợp dịch vụ ngoài, không phải nghiệp vụ — tách riêng để dễ thay thế nhà cung cấp (đúng NFR-MAINT-02) |
| `kanban/` không có entity riêng | Kanban chỉ là lớp hiển thị/thao tác realtime trên dữ liệu Task đã có (đúng nguyên tắc 3.6.4 — không trùng lặp mô hình dữ liệu) |
| `search/` không có entity riêng | Chỉ là lớp truy vấn tổng hợp trên dữ liệu các module khác (3.14.1) |

---

## 3. Cấu trúc Frontend (ReactJS + TypeScript + Vite)

Nguyên tắc tổ chức: **feature-based folder structure**, mỗi feature tương ứng 1-1 với module Backend và mục SRS tương ứng.

```
tntask-frontend/
├── src/
│   ├── app/                          # Khởi tạo ứng dụng
│   │   ├── router.tsx                # Định tuyến toàn cục
│   │   ├── providers.tsx             # React Query, Auth Context, WebSocket Provider
│   │   └── App.tsx
│   │
│   ├── features/                     # === CÁC PHÂN HỆ NGHIỆP VỤ (SRS Mục 3) ===
│   │   ├── auth/                     # 3.1 — Login, Register, Profile
│   │   ├── workspace/                # 3.2
│   │   ├── project/                  # 3.3
│   │   ├── sprint/                   # 3.4
│   │   ├── task/                     # 3.5 — Task/Subtask CRUD, detail panel
│   │   ├── kanban/                   # 3.6 — Board, Drag-drop, realtime hook
│   │   ├── chat/                     # 3.7
│   │   ├── meeting/                  # 3.8 — Nhúng JaaS iframe/SDK
│   │   ├── ai-assistant/             # 3.9 — Module lớn nhất, chia theo sub-feature
│   │   │   ├── suggestion-list/      # 3.9.5 — Danh sách đề xuất chờ xác nhận
│   │   │   ├── suggestion-detail/    # 3.9.5 — Xem chi tiết, Accept/Edit/Reject
│   │   │   ├── trace-link/           # 3.9.6 — Component hiển thị "Nguồn gốc AI"
│   │   │   └── ai-report/            # 3.9.7 — Giao diện báo cáo tiến độ AI
│   │   ├── notification/             # 3.10
│   │   ├── dashboard/                # 3.11
│   │   ├── admin/                    # 3.12
│   │   ├── activity-log/             # 3.13
│   │   └── search/                   # 3.14
│   │
│   │   # Mỗi feature/ có cấu trúc con thống nhất:
│   │   #   components/   — UI component riêng của feature
│   │   #   hooks/        — custom hook (React Query, WebSocket)
│   │   #   api/          — hàm gọi API (Axios) của feature
│   │   #   types/        — TypeScript types/interface
│   │
│   ├── shared/                       # Dùng chung toàn ứng dụng
│   │   ├── components/               # Button, Modal, Table... (design system)
│   │   ├── hooks/                    # useWebSocket, useDebounce...
│   │   ├── lib/                      # Cấu hình Axios instance, React Query client
│   │   └── utils/
│   │
│   ├── assets/                       # Hình ảnh, icon, font
│   └── styles/                       # Tailwind config, global CSS
│
├── index.html
├── vite.config.ts
└── tailwind.config.ts
```

### Ghi chú thiết kế Frontend

| Nguyên tắc | Lý do |
|---|---|
| `features/ai-assistant/` chia 4 sub-feature | Tương ứng đúng luồng UI: xem danh sách đề xuất → xem chi tiết & xác nhận → xem liên kết truy vết trên Task → xem báo cáo AI (3.9.5, 3.9.6, 3.9.7) |
| `features/kanban/` tách riêng `features/task/` dù dùng chung dữ liệu | Kanban là **giao diện** (board, drag-drop, realtime), Task là **nghiệp vụ** (form, chi tiết, CRUD) — tách theo UI concern, gọi chung API/hook của `task/` khi cần |
| `shared/hooks/useWebSocket` dùng chung | Cả `kanban/`, `chat/`, `notification/` đều cần kết nối realtime — tránh mỗi feature tự implement WebSocket riêng |

---

## 4. Bảng đối chiếu Module ↔ SRS ↔ Yêu cầu chức năng

| Module (BE & FE) | Mục SRS | Mã FR liên quan |
|---|---|---|
| auth | 3.1 | FR-AUTH-01 → 11 |
| workspace | 3.2 | FR-WS-01 → 11 |
| project | 3.3 | FR-PRJ-01 → 10 |
| sprint | 3.4 | FR-SPR-01 → 08 |
| task | 3.5 | FR-TASK-01 → 11, FR-SUBTASK-01 → 05 |
| kanban | 3.6 | FR-KANBAN-01 → 06 |
| chat | 3.7 | FR-CHAT-01 → 06 |
| meeting | 3.8 | FR-MEET-01 → 06 |
| ai/extraction | 3.9.2, 3.9.3 | FR-AI-01 → 10 |
| ai/schema | 3.9.4 | FR-AI-11 → 14 |
| ai/suggestion | 3.9.5 | FR-AI-15 → 20 |
| ai/trace | 3.9.6 | FR-AI-21 → 24 |
| ai/report | 3.9.7 | FR-AI-25 → 27 |
| notification | 3.10 | FR-NOTI-01 → 06 |
| dashboard | 3.11 | FR-DASH-01 → 05 |
| admin | 3.12 | FR-ADMIN-01 → 04 |
| activitylog | 3.13 | FR-LOG-01 → 03 |
| search | 3.14 | FR-SEARCH-01 → 04 |

---

## 5. Thứ tự triển khai đề xuất (tham chiếu WBS — SOW Mục 4)

Dựa trên timeline 15 tuần và phương án ưu tiên đã thống nhất tại SOW Mục 7 (giữ lõi, có thể cắt giảm phần mở rộng):

1. **Nhóm lõi bắt buộc (ưu tiên cao nhất):** `auth` → `workspace` → `project` → `sprint` → `task` → `kanban`
2. **Nhóm cộng tác:** `chat` → `meeting`
3. **Nhóm AI (trọng tâm):** `ai/extraction` → `ai/schema` → `ai/suggestion` → `ai/trace` → `ai/report`
4. **Nhóm hỗ trợ (có thể cắt giảm nếu trễ tiến độ):** `notification`, `dashboard`, `activitylog`, `search`, `admin`

---

*Tài liệu này là bản thiết kế cấu trúc mã nguồn tham khảo, dùng làm điểm khởi đầu khi setup project. Chi tiết class, API contract, ERD sẽ được xây dựng ở tài liệu thiết kế kỹ thuật riêng (không thuộc phạm vi SRS).*
