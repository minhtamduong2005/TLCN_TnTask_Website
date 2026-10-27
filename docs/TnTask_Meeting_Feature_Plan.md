# Kế hoạch phát triển tính năng Quản lý Cuộc họp & Biên bản AI (Meeting Management & Meeting Intelligence)
> **Phân hệ 3.8 & 3.9.3 — Hệ thống Quản trị Dự án và Không gian Làm việc Hợp nhất TnTask**

Tài liệu này đặc tả kế hoạch kỹ thuật và lộ trình triển khai chi tiết cho phân hệ **Quản lý Cuộc họp** (*Meeting Management* - FR-MEET-01 → FR-MEET-06) kết hợp **Trợ lý AI phân tích cuộc họp** (*Meeting Intelligence* - FR-AI-06 → FR-AI-10) theo đúng đặc tả yêu cầu trong tài liệu **SRS (Software Requirements Specification)** của hệ thống TnTask.

---

## 1. Tổng quan & Căn cứ theo SRS

Trong mô hình Unified Workspace của TnTask, cuộc họp trực tuyến không chỉ là kênh đàm thoại độc lập, mà là **nguồn dữ liệu đầu vào trọng yếu** để AI Assistant nhận diện các tín hiệu nghiệp vụ (Action Item, Quyết định, Yêu cầu, Blocker, Rủi ro, Phụ thuộc), tự động chuyển hóa thành các công việc quản lý được trên Kanban và Sprint.

### 1.1. Ma trận yêu cầu chức năng (SRS Functional Requirements)

| Mã yêu cầu | Tên chức năng | Mô tả tóm tắt theo SRS |
| :--- | :--- | :--- |
| **FR-MEET-01** | Tạo và lên lịch cuộc họp | PM hoặc thành viên tạo cuộc họp trong phạm vi Project; chỉ định tiêu đề, thời gian bắt đầu, danh sách người được mời; tạo liên kết phòng họp JaaS và phát thông báo. |
| **FR-MEET-02** | Tham gia cuộc họp | Nhúng phòng họp trực tuyến trực tiếp trong giao diện TnTask qua JaaS SDK / iframe; kết nối Audio/Video không cần rời ứng dụng. |
| **FR-MEET-03** | Điều khiển cơ bản trong cuộc họp | Bật/tắt camera, micro, chia sẻ màn hình, giơ tay thông qua thanh điều khiển của JaaS SDK. |
| **FR-MEET-04** | Kết thúc cuộc họp | Người tổ chức (hoặc tự động khi rời hết) kết thúc cuộc họp; cập nhật trạng thái `ENDED`, ghi nhận thời gian thực tế `started_at`, `ended_at`. |
| **FR-MEET-05** | Thu thập Recording / Transcript | Tiếp nhận Recording và Transcript (kèm mốc thời gian [mm:ss]) sau cuộc họp; xử lý bất đồng bộ (`PROCESSING` → `COMPLETED` / `FAILED`). |
| **FR-MEET-06** | Xem lịch sử cuộc họp | Hiển thị danh sách cuộc họp theo Project, bộ lọc trạng thái, xem chi tiết người tham gia, thời lượng, nội dung Transcript và kết quả phân tích AI. |
| **FR-AI-06** | Kích hoạt Meeting Intelligence | Khi Transcript đạt trạng thái `COMPLETED`, hệ thống tự động kích hoạt tiến trình trích xuất tín hiệu nghiệp vụ (Background Job). |
| **FR-AI-07** | Xử lý ngoại lệ không có Transcript | Nếu cuộc họp không có âm thanh/transcript, đánh dấu trạng thái "Không có dữ liệu phân tích", cho phép người dùng tự ghi chú thủ công. |
| **FR-AI-08** | Giới hạn & Chia nhỏ Transcript | Chunking nội dung Transcript dài theo mốc thời gian để phù hợp với context window của AI Provider (Google Gemini / OpenAI). |
| **FR-AI-09** | Phân loại 6 nhóm tín hiệu nghiệp vụ | Trích xuất theo Unified Extraction Schema: `REQUIREMENT`, `DECISION`, `ACTION_ITEM`, `BLOCKER`, `DEPENDENCY`, `RISK` kèm mốc thời gian `source_reference` (timestamp [mm:ss]). |
| **FR-AI-10** | Xem & Duyệt đề xuất AI từ Meeting | PM xem danh sách AI Suggestion, áp dụng cơ chế **Human-in-the-loop**: Duyệt tạo Task mới, Cập nhật Task có sẵn, hoặc Từ chối đề xuất. |

### 1.2. Các quy tắc nghiệp vụ ràng buộc (Business Rules)

* **BR-MEET-01**: Chỉ thành viên được mời mới có quyền tham gia cuộc họp cụ thể.
* **BR-MEET-02**: Quá trình thu thập và xử lý Transcript diễn ra tự động/bất đồng bộ sau khi cuộc họp kết thúc.
* **BR-MEET-03**: Meeting Intelligence chỉ phân tích khi Transcript ở trạng thái `COMPLETED`.
* **BR-AI-01 (Human-in-the-loop)**: Tuyệt đối không tự động thêm Task vào hệ thống mà không qua sự xác nhận thủ công của Project Manager.
* **BR-AI-02**: Quyền xác nhận đề xuất AI từ Meeting thuộc độc quyền của Project Manager thuộc Project đó.
* **BR-AI-03 & BR-PRJ-05**: Ranh giới dữ liệu cuộc họp và transcript cô lập tuyệt đối theo từng Project.
* **BR-AI-06**: Liên kết truy vết `ai_trace_link` lưu mốc thời gian snapshot của Transcript và là dữ liệu chỉ đọc.

---

## 2. Kiến trúc Kỹ thuật & Luồng Dữ liệu (Architecture & Flow)

### 2.1. Sơ đồ tuần tự tổng thể (Meeting Lifecycle Sequence Diagram)

```mermaid
sequenceDiagram
    autonumber
    actor PM as Project Manager
    actor Member as Project Member
    participant FE as TnTask Frontend (React)
    participant JaaS as JaaS / Jitsi Meet SDK
    participant BE as Spring Boot (MeetingModule)
    participant DB as PostgreSQL
    participant AI as AiExtractionService (Gemini/OpenAI)

    Note over PM, FE: 1. Lên lịch cuộc họp
    PM->>FE: Bấm "Tạo cuộc họp mới" (Title, Thời gian, Mời thành viên)
    FE->>BE: POST /api/v1/projects/{projectId}/meetings
    BE->>DB: Lưu Meeting & MeetingParticipant (status = SCHEDULED)
    BE-->>FE: Trả về Meeting detail kèm room_url

    Note over Member, JaaS: 2. Tham gia phòng họp nhúng
    Member->>FE: Bấm "Tham gia cuộc họp"
    FE->>BE: POST /api/v1/meetings/{id}/join
    BE->>DB: Update Participant status = JOINED, joined_at = now()
    FE->>JaaS: Khởi tạo JitsiMeetExternalAPI nhúng trong Modal/Page
    JaaS-->>Member: Kết nối Video/Audio/Screen Share

    Note over PM, BE: 3. Kết thúc cuộc họp & Thu thập Transcript
    PM->>FE: Bấm "Kết thúc cuộc họp"
    FE->>BE: POST /api/v1/meetings/{id}/end
    BE->>DB: Update Meeting status = ENDED, ended_at = now()
    BE->>DB: Tạo MeetingTranscript (status = PROCESSING)
    
    Note over BE, AI: 4. Phân tích Meeting Intelligence (Async Job)
    BE->>AI: Trigger async extractActionItemsFromTranscript(transcriptId)
    AI->>AI: Phân đoạn transcript & Gửi prompt trích xuất tín hiệu
    AI->>DB: Lưu các AI Suggestion (source = MEETING, status = PENDING)
    AI->>DB: Update MeetingTranscript status = COMPLETED

    Note over PM, FE: 5. Human-in-the-loop (Duyệt biên bản AI)
    PM->>FE: Mở xem biên bản cuộc họp & danh sách gợi ý AI
    FE->>BE: GET /api/v1/meetings/{id}/suggestions
    BE-->>FE: Trả về 6 nhóm tín hiệu (Action Items, Decisions, Risks...)
    PM->>FE: Chọn 1 gợi ý -> Bấm "Chuyển thành Công việc chính thức"
    FE->>BE: POST /api/v1/ai/suggestions/{id}/convert-to-task
    BE->>DB: Tạo Task mới + Tạo AiTraceLink (liên kết timestamp cuộc họp)
    BE-->>FE: Hoàn tất tạo Task, đồng bộ lên Kanban Board
```

---

## 3. Thiết kế Cơ sở dữ liệu (Database Schema)

Các bảng dữ liệu cốt lõi đã được khai báo tại migration `V1__init_schema.sql` và sẽ được kích hoạt toàn diện:

### 3.1. Bảng `meeting`
Lưu trữ thông tin phòng họp thuộc một Dự án:
* `id`: UUID (Primary Key, default `gen_random_uuid()`)
* `project_id`: UUID (FK `project.id`, ON DELETE CASCADE)
* `organizer_id`: UUID (FK `user.id`, ON DELETE RESTRICT)
* `title`: VARCHAR(255) NOT NULL
* `scheduled_time`: TIMESTAMPTZ NOT NULL
* `started_at`: TIMESTAMPTZ (ghi nhận khi người đầu tiên tham gia)
* `ended_at`: TIMESTAMPTZ (ghi nhận khi kết thúc cuộc họp)
* `status`: VARCHAR(30) NOT NULL (`SCHEDULED`, `ONGOING`, `ENDED`, `CANCELLED`)
* `room_url`: VARCHAR(1000) NOT NULL (đường dẫn phòng JaaS/Jitsi)
* `created_at`, `updated_at`: TIMESTAMPTZ DEFAULT now()

### 3.2. Bảng `meeting_participant`
Danh sách thành viên được mời và tham gia:
* `id`: UUID (Primary Key)
* `meeting_id`: UUID (FK `meeting.id`, ON DELETE CASCADE)
* `user_id`: UUID (FK `user.id`, ON DELETE RESTRICT)
* `status`: VARCHAR(30) (`INVITED`, `JOINED`, `DECLINED`)
* `joined_at`, `left_at`: TIMESTAMPTZ
* `UNIQUE (meeting_id, user_id)`: Đảm bảo không trùng lặp thành viên trong 1 cuộc họp.

### 3.3. Bảng `meeting_transcript`
Biên bản ghi âm / văn bản thoại của cuộc họp:
* `id`: UUID (Primary Key)
* `meeting_id`: UUID UNIQUE (FK `meeting.id`, ON DELETE CASCADE)
* `content`: TEXT NOT NULL (nội dung hội thoại dạng `[mm:ss] Speaker: nội dung`)
* `processing_status`: VARCHAR(30) (`PROCESSING`, `COMPLETED`, `FAILED`)
* `created_at`: TIMESTAMPTZ DEFAULT now()

### 3.4. Bảng liên kết AI: `ai_suggestion` & `ai_trace_link`
* `ai_suggestion`:
  * `meeting_transcript_id`: UUID (FK `meeting_transcript.id`)
  * `source`: `MEETING`
  * `source_reference`: Mốc thời gian phát biểu (ví dụ `[05:20] PM: Thống nhất chốt API v1 trước thứ Sáu`)
  * Ràng buộc: `(source = 'MEETING' AND meeting_transcript_id IS NOT NULL)`
* `ai_trace_link`:
  * `source_type`: `MEETING`
  * `source_reference`: Snapshot bất biến lưu lại mốc thời gian trong cuộc họp phục vụ truy vết nguồn gốc công việc.

---

## 4. Đặc tả Chi tiết Giao tiếp API Backend

Toàn bộ các endpoint thuộc module `com.tntask.modules.meeting`:

| Phương thức | Endpoint | Vai trò / Quyền hạn | Mô tả |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/projects/{projectId}/meetings` | PM / Member | Tạo và lên lịch cuộc họp mới trong Project. Tự sinh `room_url` JaaS. |
| `GET` | `/api/v1/projects/{projectId}/meetings` | Thành viên Project | Lấy danh sách cuộc họp theo dự án (hỗ trợ lọc theo `status`, `from`, `to`). |
| `GET` | `/api/v1/workspaces/{workspaceId}/meetings` | Thành viên Workspace | Lấy danh sách toàn bộ cuộc họp sắp tới và gần đây trong Workspace. |
| `GET` | `/api/v1/meetings/{id}` | Thành viên được mời | Xem chi tiết cuộc họp, danh sách người tham gia, trạng thái transcript. |
| `PUT` | `/api/v1/meetings/{id}` | Organizer / PM | Cập nhật thông tin cuộc họp (tiêu đề, thời gian lên lịch). |
| `DELETE` | `/api/v1/meetings/{id}` | Organizer / PM | Hủy cuộc họp (`status = CANCELLED`). |
| `POST` | `/api/v1/meetings/{id}/join` | Người được mời | Xác nhận tham gia phòng họp, cập nhật trạng thái `JOINED`. |
| `POST` | `/api/v1/meetings/{id}/end` | Organizer / PM | Kết thúc cuộc họp, cập nhật `ended_at`, chuyển trạng thái `ENDED`. |
| `POST` | `/api/v1/meetings/{id}/transcript` | Organizer / PM | Nhập hoặc tải lên biên bản hội thoại Transcript (nếu JaaS chưa tự động bắn webhook). |
| `GET` | `/api/v1/meetings/{id}/transcript` | Thành viên tham gia | Xem nội dung transcript theo dòng thời gian. |
| `POST` | `/api/v1/meetings/{id}/ai-extract` | PM | Kích hoạt AI phân tích lại nội dung Transcript để trích xuất tín hiệu. |
| `GET` | `/api/v1/meetings/{id}/ai-suggestions` | Thành viên Project | Xem danh sách các đề xuất AI (`ACTION_ITEM`, `DECISION`, `RISK`,...) trích từ cuộc họp. |

---

## 5. Đặc tả Giao diện Người dùng (Frontend UI/UX)

Sử dụng React, TailwindCSS, `@jitsi/react-sdk` (hoặc Jitsi Iframe External API) theo phong cách hiện đại và nhất quán với Design System của TnTask:

### 5.1. Hub Cuộc họp cấp Không gian làm việc (`WorkspaceMeetingHub.tsx`)
* Nằm tại thanh điều hướng chính khi người dùng chọn menu **"Cuộc họp" (`meetings`)** trên Sidebar của [HomePage.tsx](file:///d:/TLCN/CODE/tntask-frontend/src/features/workspace/components/HomePage.tsx).
* Gồm 3 tab con trực quan:
  1. **Cuộc họp sắp tới (Upcoming Meetings)**: Danh sách thẻ hiển thị ngày giờ, tên dự án, nút "Tham gia ngay" (nếu đến giờ) hoặc nút "Vào phòng họp".
  2. **Đang diễn ra (Ongoing)**: Huy hiệu phát sóng màu đỏ (Live Pulse), hiển thị số lượng người đang trong phòng.
  3. **Lịch sử & Biên bản (Past Meetings & AI Minutes)**: Danh sách các cuộc họp đã kết thúc, nhãn trạng thái biên bản AI (Đã phân tích / Chưa có dữ liệu), nút mở xem biên bản cuộc họp.

### 5.2. Tab Cuộc họp trong Dự án (`ProjectMeetingTab.tsx`)
* Tích hợp thành một Tab độc lập trong [ProjectDetailPage.tsx](file:///d:/TLCN/CODE/tntask-frontend/src/features/project/components/ProjectDetailPage.tsx):
  `'overview' | 'kanban' | 'tasks' | 'sprints' | 'chat' | 'meetings' | 'members' | 'settings'`
* Giúp nhóm dự án quản lý các đợt họp Daily Scrum, Sprint Planning, Sprint Retrospective gắn liền với chu kỳ dự án.

### 5.3. Khung đàm thoại trực tuyến (`MeetingRoomModal.tsx` / `MeetingRoomView.tsx`)
* Nhúng trực tiếp phòng Jitsi Meet thông qua SDK:
  - Tự động điền `displayName` và `email` của người dùng hiện tại từ token.
  - Tích hợp thanh công cụ đầy đủ: Mute/Unmute, Bật/Tắt Video, Share màn hình, Chat trong phòng, Nâng cao chất lượng.
  - Nút **"Rời phòng"** (cho Member) và nút **"Kết thúc cuộc họp cho tất cả"** (dành cho PM/Organizer).

### 5.4. Drawer Chi tiết Cuộc họp & Biên bản AI (`MeetingDetailDrawer.tsx`)
* **Phần 1: Thông tin tổng kết**: Thời gian bắt đầu, thời lượng cuộc họp (ví dụ: 45 phút), danh sách người tham dự thực tế.
* **Phần 2: Nhật ký đàm thoại (Transcript View)**: Hiển thị hội thoại phân đoạn theo từng mốc thời gian kèm tên người nói và thanh tìm kiếm từ khóa.
* **Phần 3: Biên bản AI Assistant (Meeting Intelligence)**:
  - Thẻ tóm tắt nội dung cuộc họp (Executive Summary).
  - Phân nhóm 6 thẻ màu tín hiệu nghiệp vụ:
    - 🔵 **Action Items** (Việc cần làm kèm người đề xuất và hạn chót).
    - 🟢 **Decisions** (Các quyết định đã chốt trong cuộc họp).
    - 🔴 **Blockers / Risks** (Khó khăn, trở ngại kỹ thuật cần tháo gỡ).
    - 🟡 **Requirements / Dependencies** (Yêu cầu mới phát sinh).
  - Với mỗi Action Item, PM có thể bấm **"Tạo Task vào Kanban"** (hệ thống tự điền title, mô tả, mốc thời gian trích xuất và tạo `AiTraceLink`).

---

## 6. Phân rã Công việc Triển khai (WBS - Work Breakdown Structure)

```
Tính năng Quản lý Cuộc họp & Biên bản AI (TnTask)
├── Giai đoạn 1: Backend Domain Models & Persistence Layer
├── Giai đoạn 2: Backend REST APIs & Meeting Business Logic
├── Giai đoạn 3: Meeting Intelligence & Async AI Extraction Pipeline
├── Giai đoạn 4: Frontend JaaS/Jitsi Integration & Meeting Hub
├── Giai đoạn 5: Frontend AI Minutes & Task Conversion Flow
└── Giai đoạn 6: Kiểm thử E2E, Đa ngôn ngữ (i18n) & Tối ưu
```

### Giai đoạn 1: Backend Domain Models & Persistence Layer
* **1.1.** Tạo JPA Entity tại `com.tntask.modules.meeting.entity`:
  * `Meeting.java`, `MeetingParticipant.java`, `MeetingTranscript.java`.
* **1.2.** Xây dựng Spring Data Repositories tại `com.tntask.modules.meeting.repository`:
  * `MeetingRepository.java`: Truy vấn cuộc họp theo Project, theo Workspace, theo trạng thái, tìm cuộc họp đang diễn ra.
  * `MeetingParticipantRepository.java`: Quản lý danh sách người tham dự.
  * `MeetingTranscriptRepository.java`: Tìm transcript theo `meetingId`.
* **1.3.** Viết Data Transfer Objects (DTO) tại `com.tntask.modules.meeting.dto`:
  * `CreateMeetingRequest`, `UpdateMeetingRequest`, `MeetingResponse`, `MeetingDetailResponse`, `MeetingParticipantDto`, `MeetingTranscriptDto`.

### Giai đoạn 2: Backend REST APIs & Meeting Business Logic
* **2.1.** Cài đặt `MeetingService` và `MeetingServiceImpl`:
  * Logic tạo cuộc họp và sinh đường dẫn JaaS bảo mật.
  * Logic kiểm tra quyền RBAC (ProjectSecurityService).
  * Logic tham gia phòng họp (`joinMeeting`) và kết thúc cuộc họp (`endMeeting`).
* **2.2.** Cài đặt `MeetingController`:
  * Cung cấp các endpoint CRUD cuộc họp, join, end, upload/get transcript.
* **2.3.** Tích hợp Notification:
  * Khi tạo cuộc họp, gửi thông báo tự động (qua `NotificationService`) đến tất cả thành viên trong danh sách mời.

### Giai đoạn 3: Meeting Intelligence & Async AI Extraction Pipeline
* **3.1.** Mở rộng `AiExtractionService`:
  * Bổ sung phương thức `extractSignalsFromTranscript(UUID meetingId, UUID currentUserId)`.
  * Bổ sung phương thức `getSuggestionsForMeeting(UUID meetingId, UUID currentUserId)`.
* **3.2.** Thiết kế Prompt phân tích cuộc họp:
  * Trích xuất theo cấu trúc JSON chuẩn hóa (Unified Extraction Schema) gồm 6 loại tín hiệu.
  * Bóc tách chính xác mốc thời gian `source_reference` (ví dụ: `[14:20]`).
* **3.3.** Kích hoạt xử lý bất đồng bộ (Spring `@Async`):
  * Chạy ngầm khi cuộc họp kết thúc để không làm nghẽn luồng người dùng.
  * Cập nhật trạng thái `COMPLETED` hoặc `FAILED` trên `meeting_transcript`.

### Giai đoạn 4: Frontend JaaS/Jitsi Integration & Meeting Hub
* **4.1.** Tích hợp thư viện Jitsi Meet:
  * Cấu hình Jitsi External API script / wrapper trong React.
* **4.2.** Tạo API Client & Custom Hooks:
  * `meetingApi.ts` tại `src/features/meeting/api/meetingApi.ts`.
  * Hook `useMeetings`, `useMeetingDetail`.
* **4.3.** Xây dựng `WorkspaceMeetingHub.tsx`:
  * Thay thế màn hình "ĐANG XỬ LÝ TÍNH NĂNG" hiện tại của tab `meetings` trên `HomePage.tsx`.
* **4.4.** Xây dựng `CreateMeetingModal.tsx`:
  * Form chọn ngày giờ, dự án, chọn thành viên tham gia, tạo phòng họp.
* **4.5.** Xây dựng `MeetingRoomModal.tsx`:
  * Hiển thị giao diện phòng họp toàn màn hình hoặc dạng modal lớn tiện lợi.

### Giai đoạn 5: Frontend AI Minutes & Task Conversion Flow
* **5.1.** Xây dựng `MeetingDetailModal.tsx` & `MeetingTranscriptView.tsx`:
  * Hiển thị biên bản thoại có mốc thời gian.
* **5.2.** Xây dựng `MeetingAiSuggestionsTab.tsx`:
  * Phân loại 6 nhóm tín hiệu với giao diện thẻ trực quan.
  * Nút "Tạo Task" mở sẵn modal điền thông tin, liên kết trực tiếp với Kanban Board.
* **5.3.** Gắn tab `meetings` vào `ProjectDetailPage.tsx`:
  * Cho phép người dùng quản lý cuộc họp trực tiếp ngay trong từng Project.

### Giai đoạn 6: Kiểm thử, Đa ngôn ngữ (i18n) & Đóng gói
* **6.1.** Cập nhật bộ từ điển i18n (`vi/meeting.json`, `en/meeting.json`).
* **6.2.** Viết Unit Test & Integration Test cho Backend (`MeetingServiceTest`, `MeetingControllerTest`).
* **6.3.** Kiểm thử luồng E2E: Tạo cuộc họp → Vào phòng → Kết thúc → Phân tích AI → Tạo Task từ đề xuất → Kiểm tra hiển thị trên Kanban Board.

---

## 7. Tiêu chí Nghiệm thu (Acceptance Criteria / UAT)

1. **Lên lịch & Tham gia**: Người dùng tạo được cuộc họp với thời gian xác định; các thành viên được mời thấy cuộc họp trong danh sách và nhận thông báo; bấm vào là kết nối được Audio/Video phòng họp mà không cần rời ứng dụng.
2. **Quản lý Vòng đời**: Bấm "Kết thúc cuộc họp" cập nhật chính xác thời gian thực tế `started_at`, `ended_at` và chuyển trạng thái sang `ENDED`.
3. **Biên bản thoại (Transcript)**: Xem được nội dung trao đổi kèm mốc thời gian dạng `[mm:ss]` rõ ràng.
4. **Meeting Intelligence (AI)**:
   - Tự động trích xuất đúng 6 loại tín hiệu nghiệp vụ từ nội dung cuộc họp.
   - Mỗi tín hiệu có tham chiếu mốc thời gian chính xác trong Transcript.
   - PM bấm "Chuyển thành Task" tạo thành công Task mới trên Kanban Board và có bản ghi `ai_trace_link` chuẩn xác.
5. **Độ ổn định & Thẩm mỹ**: Giao diện đạt chuẩn Design System của TnTask, tương thích hoàn toàn chế độ sáng/tối (Dark/Light mode), không có lỗi biên dịch TypeScript hay lỗi backend.

---
*Kế hoạch đã sẵn sàng để tiến hành thực thi theo từng giai đoạn.*
