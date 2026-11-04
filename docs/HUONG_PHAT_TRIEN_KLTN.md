# TÀI LIỆU ĐỊNH HƯỚNG PHÁT TRIỂN KHÓA LUẬN TỐT NGHIỆP (KLTN)
## HỆ THỐNG QUẢN LÝ DỰ ÁN THÔNG MINH TNTASK

---

## 1. BỐI CẢNH THỰC TẾ & ĐỘNG LỰC NGHIÊN CỨU (CONTEXT & MOTIVATION)

### 1.1. Hiện trạng ở mức Tiểu luận chuyên ngành (TLCN)
- Hệ thống TnTask đã hoàn thiện kiến trúc nền tảng vững chắc:
  - **Backend**: Spring Boot 3, PostgreSQL, Spring WebSocket (STOMP), Spring Security, tích hợp Google Gemini AI.
  - **Frontend**: React 18, Vite, TypeScript, Tailwind CSS, kiến trúc phân lớp tính năng (Feature-driven).
  - **Nghiệp vụ cốt lõi**: Bảng Kanban phân quyền theo dự án, Kênh Chat trao đổi thời gian thực, Phòng họp trực tuyến (Meeting) tích hợp biên bản thoại (Transcript), Bảng điều khiển & Báo cáo tiến độ (Dashboard & Reporting).
  - **Năng lực AI hiện tại**: Trích xuất tín hiệu công việc (Action Items, Decisions, Requirements, Blockers...) độc lập trên **từng tin nhắn đơn lẻ** (Per-message extraction) hoặc trên **từng biên bản cuộc họp hoàn chỉnh** (Transcript chunk analysis). Có guardrails lọc nội dung phi công việc và cơ chế ánh xạ người nhận (Assignee Disambiguation) chính xác.
  - **Cơ chế phân quyền**: Áp dụng mô hình RBAC 2 tầng (`PROJECT_MANAGER` và `PROJECT_MEMBER`) chuẩn mực theo Agile/Scrum, kiểm soát ranh giới dữ liệu và đảm bảo nguyên tắc Human-in-the-loop đối với các quyết định AI.

### 1.2. Hạn chế thực tế của mô hình hiện tại (The Limitations)
1. **Thiếu bức tranh toàn cảnh (Fragmented Context)**: Trong thực tế phát triển phần mềm, một quyết định kỹ thuật hay một đầu việc hiếm khi nằm gọn trong một tin nhắn duy nhất. Quy trình thường diễn ra qua một chuỗi thảo luận:
   1. Thành viên A đề xuất giải pháp X.
   2. Thành viên B phản biện nguy cơ phát sinh lỗi.
   3. Thành viên C và PM thảo luận, thống nhất bỏ giải pháp X và chuyển sang giải pháp Y.
2. **Hiện tượng "Task Drift" và "Stale Tasks" (Bảng việc bị lệch pha và lỗi thời)**:
   - Nếu chỉ bắt sự kiện đơn lẻ, AI có thể đã tạo một Task cho giải pháp X từ trước.
   - Khi luồng chat đổi sang giải pháp Y, Task X trở thành "Task mồ côi", không còn giá trị nhưng vẫn nằm trên Kanban, làm sai lệch báo cáo tiến độ và gây loãng bảng việc.
   - Hiện nay trên các nền tảng lớn (Jira, Trello, ClickUp, Asana), thành viên hầu như không có thời gian quay lại xóa/cập nhật các task cũ đã bị hủy bỏ qua chat, dẫn tới dữ liệu dự án dần bị "rác".
3. **Phân quyền cố định chưa đáp ứng các tổ chức doanh nghiệp linh hoạt (Rigid RBAC vs Fine-Grained Permissions)**:
   - Mô hình 2 vai trò cố định (`PM` và `Member`) phù hợp với nhóm nhỏ, nhưng trong doanh nghiệp phần mềm quy mô lớn, một dự án thường có nhiều vai trò chuyên biệt: Tech Lead, QA/QC Tester, Business Analyst (BA), Scrum Master, hoặc Khách hàng/Khách mời (Client/Guest).
   - PM không thể cấu hình quyền chọn lọc cho từng cá nhân (ví dụ: cho phép QA kéo cột Test và comment nhưng không được sửa deadline/assignee; hay cho phép Tech Lead duyệt task/quản lý Sprint nhưng không cho xóa dự án).

---

## 2. Ý TƯỞNG CỐT LÕI TỪ NGƯỜI PHÁT TRIỂN (USER'S VISION)

1. **Nâng cấp AI thành "Trợ lý giám sát vòng đời công việc xuyên suốt" (Task Lifecycle Assistant)**:
   - Thay vì chỉ trích xuất từ 1 tin nhắn rời rạc, AI có khả năng đọc và hiểu **toàn bộ lịch sử hội thoại (Conversation Threads)** kéo dài theo thời gian.
   - Nhận diện sự tiến hóa của quyết định (Decision Evolution) và phát hiện mâu thuẫn nghiệp vụ/kỹ thuật.
2. **Cơ chế Tự động đề xuất Dọn dẹp & Tối ưu Task (Self-Cleaning & Task Refinement)**:
   - Phát hiện các Task cũ trên bảng Kanban đã bị lỗi thời hoặc bị phủ quyết bởi quyết định mới.
   - Chủ động đưa ra đề xuất thông minh: **"Đề xuất ĐÓNG/XÓA Task cũ A và TẠO Task mới B tối ưu hơn"** kèm giải thích rõ lý do.
3. **Hệ thống Ma trận Phân quyền Tùy chỉnh (Custom Roles & Granular Permission Matrix)**:
   - Cung cấp một trang quản trị phân quyền trực quan cho Project Manager.
   - Cho phép PM tạo các Vai trò tùy biến (Custom Roles) hoặc trực tiếp tích chọn / bỏ chọn (Checkbox Matrix) từng quyền nguyên tử (Atomic Permissions) cho từng thành viên cụ thể trong dự án.
4. **Định vị mô hình kinh doanh (Business Model & Monetization)**:
   - Cả 2 tính năng (AI Long-context/RAG và Ma trận phân quyền doanh nghiệp) là giá trị cốt lõi của **Gói trả phí (Pro / Enterprise Tier)**, phục vụ khách hàng B2B chuyên nghiệp.
5. **Phân định phạm vi thực hiện (Scope Strategy)**:
   - **Tiểu luận chuyên ngành (TLCN)**: Giữ mô hình chuẩn mực, gọn gàng, độ ổn định tuyệt đối để bảo vệ đồ án thành công.
   - **Khóa luận tốt nghiệp (KLTN)**: Chọn 2 bài toán lớn (AI Context-Aware Task Lifecycle & Enterprise Permission Matrix) làm **đề tài nghiên cứu trọng điểm**, có đủ thời gian (3-5 tháng) để đào sâu kiến trúc và thuật toán.

---

## 3. NHẬN XÉT & ĐÁNH GIÁ CHUYÊN SÂU (AI EXPERT EVALUATION)

### 3.1. Tính mới và Giá trị học thuật (Academic Novelty)
- **Rất phù hợp cho một Khóa luận tốt nghiệp xuất sắc**: Đề tài không chỉ dừng ở ứng dụng CRUD thông thường mà kết hợp 2 mũi nhọn kỹ thuật cao:
  1. **Trí tuệ nhân tạo (AI & NLP)**: *"Automated Agile Task Management using Context-Aware LLMs and RAG"*.
  2. **Kỹ nghệ phần mềm & Bảo mật (Software Engineering & Security)**: *"Dynamic Fine-Grained Access Control (ABAC/RBAC) with High-Performance In-Memory Cache"*.
- Có tiềm năng công bố bài báo khoa học sinh viên tại các hội nghị chuyên ngành (IEEE, RIVF, FAIR) nếu xây dựng bộ dataset và thực nghiệm đo đạc chỉ số (Precision, Recall, F1-Score, Execution Latency) chặt chẽ.

### 3.2. Tính khả thi về mặt kỹ thuật
- **PostgreSQL + pgvector**: Dùng chính cơ sở dữ liệu hiện tại của dự án, cài thêm extension `pgvector` để lưu trữ vector embeddings của Task mà không cần cài thêm DB phụ.
- **RAG (Retrieval-Augmented Generation)**: Khi có luồng chat mới, hệ thống tìm các task có độ tương đồng ngữ nghĩa cao nhất để đưa vào prompt cho LLM đánh giá mâu thuẫn.
- **Redis Permission Cache**: Lưu ma trận quyền của user theo từng Project trong Redis dạng Hash/Set, giúp quá trình xác thực quyền diễn ra ở tốc độ sub-millisecond mà không tạo gánh nặng query CSDL.

---

## 4. BẢN THIẾT KẾ KIẾN TRÚC ĐỀ XUẤT CHO KHOÁ LUẬN TỐT NGHIỆP (KLTN ROADMAP)

### 4.1. Tên đề tài KLTN đề xuất:
> **"Nghiên cứu và Xây dựng Nền tảng Quản trị Dự án Thông minh TnTask: Tự động Đồng bộ Vòng đời Công việc từ Luồng Hội thoại sử dụng LLM/RAG và Cơ chế Phân quyền Doanh nghiệp Động"**

### 4.2. Kiến trúc giải pháp Tự động đồng bộ Task (Task Lifecycle Sync):

```
[Luồng Chat / Thread Messages] 
               │
               ▼
   [1. Conversation Summarizer & Entity Extractor]
               │
               ▼ (Tạo truy vấn ngữ nghĩa)
   [2. pgvector Semantic Search trên Task Database]
               │
               ▼ (Tìm các task liên quan đang mở)
   [3. Conflict & Redundancy Detection Engine (LLM)]
               │
      ┌────────┴──────────────────────────┐
      ▼                                   ▼
 [Mâu thuẫn / Lỗi thời]          [Đầu việc mới phát sinh]
      │                                   │
      ▼                                   ▼
 [Đề xuất HỦY/ĐÓNG Task cũ]      [Đề xuất TẠO Task mới]
      │                                   │
      └───────────────┬───────────────────┘
                      ▼
        [4. Human-in-the-Loop Approval]
      (PM xem lý do giải trình & Bấm 1 click)
                      │
                      ▼
          [Cập nhật Kanban Board]
```

### 4.3. Các module chức năng AI trọng tâm:
1. **Module Semantic Task Indexing (`pgvector`)**:
   - Khi Task được tạo/sửa trên Kanban, hệ thống tự động sinh vector embedding (`text-embedding-3-small` hoặc `text-embedding-gecko`) và lưu vào cột `embedding` kiểu `vector(1536)`.
2. **Module Thread-level Chunking & Windowing**:
   - Nhóm các tin nhắn theo chủ đề (Thread) hoặc theo cửa sổ trượt (Sliding Window: 30 phút - 2 giờ có trao đổi liên tục).
3. **Module Conflict & Lifecycle Resolution**:
   - Prompt chuyên biệt yêu cầu LLM phân tích: Task cũ nào bị ảnh hưởng/mâu thuẫn, nội dung mới thay thế là gì, mức độ tin cậy (Confidence Score).
4. **Cơ chế Explainable AI & Human-in-the-Loop**:
   - AI **tuyệt đối không tự tiện xóa task âm thầm**.
   - AI gửi một đề xuất trực quan dạng Card trong kênh chat hoặc mục Thông báo:
     > 💡 **Phát hiện thay đổi kế hoạch:**
     > - **Đề xuất đóng Task cũ:** `#42 - Tích hợp cổng thanh toán VNPay`
     > - **Đề xuất tạo Task mới:** `#68 - Chuyển sang tích hợp cổng Stripe Global`
     > - **Lý do trích dẫn:** *Thống nhất giữa @Tam và @Alex lúc 14:35: "Thị trường mở rộng sang quốc tế nên bỏ VNPay, chuyển hết sang Stripe".*
     > - **Thao tác:** `[Chấp thuận thay đổi]` | `[Giữ nguyên]`

---

### 4.4. Module Mở Rộng: Ma trận Phân quyền Doanh nghiệp (Enterprise Permission Matrix & Custom Roles)

#### 4.4.1. Thiết kế Cơ sở dữ liệu Phân quyền Động:
- **Bảng `permission` (Danh mục quyền nguyên tử - Atomic Permissions)**:
  - *Nhóm Quản trị Sprint*: `SPRINT_CREATE`, `SPRINT_START`, `SPRINT_COMPLETE`, `SPRINT_DELETE`
  - *Nhóm Quản trị Task*: `TASK_CREATE`, `TASK_ASSIGN`, `TASK_CHANGE_STATUS`, `TASK_DELETE`, `TASK_DEPENDENCY_MANAGE`
  - *Nhóm AI Assistant*: `AI_VIEW_SUGGESTIONS`, `AI_CONFIRM_PROPOSAL` (kiểm soát ai được quyền chấp thuận AI)
  - *Nhóm Dự án & Thành viên*: `PROJECT_SETTINGS_UPDATE`, `MEMBER_INVITE`, `MEMBER_REMOVE`, `MEMBER_ROLE_MANAGE`, `DASHBOARD_FULL_VIEW`
- **Bảng `project_custom_role`**:
  - Lưu các vai trò do PM tự đặt tên theo văn hóa công ty (ví dụ: `Tech Lead`, `QA Tester`, `Business Analyst`, `Guest/Client`).
- **Bảng `project_role_permission`**:
  - Bản đồ liên kết n-n giữa Custom Role và danh sách Permission được kích hoạt.
- **Bảng `project_member_permission_override`**:
  - Cho phép PM tùy biến tích chọn/bỏ chọn quyền riêng lẻ cho từng thành viên cá biệt (User Override) mà không cần tạo thêm Role mới.

#### 4.4.2. Giao diện Ma trận Phân quyền trực quan (Permission Matrix UI):
- Tab mới trong cài đặt dự án: **"Phân quyền & Vai trò"**:
  - Giao diện dạng bảng 2 chiều (Matrix Grid):
    - **Hàng**: Nhóm các quyền hạn (Sprint, Task, AI, Báo cáo, Thành viên).
    - **Cột**: Các Vai trò / Thành viên trong dự án.
    - **Ô tương ứng**: Công tắc gạt (Toggle Switch) hoặc Checkbox để PM bật/tắt quyền tức thì với hiệu ứng trực quan mượt mà.
  - Cung cấp sẵn các mẫu vai trò thông dụng (Role Templates):
    - *Full Scrum Team (PM, Dev, QA, Scrum Master)*.
    - *View-only Client (Chỉ xem Dashboard và Bảng Kanban, không sửa dữ liệu)*.

#### 4.4.3. Kiến trúc Đánh giá Quyền tốc độ cao (High-Performance Security Evaluator):
- Thay thế các phương thức kiểm tra cố định bằng `ProjectPermissionEvaluator`:
  ```java
  projectSecurityService.requirePermission(projectId, currentUserId, ProjectPermission.TASK_ASSIGN);
  ```
- Kết hợp **Redis Cache**: Lưu cache quyền hạn của từng User trong Project với TTL ngắn (hoặc invalidate tức thì khi PM cập nhật quyền trên UI), đảm bảo mọi thao tác kéo thả Kanban hay gửi tin nhắn đều được xác thực tức thì trong < 1ms.

---

## 5. KẾT LUẬN & HÀNH ĐỘNG TIẾP THEO

- **Giai đoạn hiện tại (TLCN)**:
  - Giữ vững toàn bộ mã nguồn hiện tại, bảo toàn sự ổn định tuyệt đối của các tính năng đã hoàn thiện: Kanban thời gian thực, Chat STOMP, Họp trực tuyến JaaS/WebRTC, Thông báo thời gian thực & Scheduler quét deadline, Dashboard & Thống kê tiến độ (Mục 3.11).
  - Tự tin bảo vệ đồ án TLCN với nền tảng kiến trúc sạch (Clean Architecture), độ hoàn thiện cao và chuẩn mực theo đặc tả SRS.
- **Giai đoạn chuẩn bị KLTN**:
  - Lấy tài liệu này làm đề cương nghiên cứu ban đầu trình Thầy/Cô hướng dẫn Khóa luận.
  - Tận dụng 100% nền tảng TnTask đã xây dựng rất chuẩn chỉ này để nâng cấp thêm 2 trụ cột nghiên cứu lớn:
    1. **Tự động đồng bộ vòng đời Task thông minh qua AI Multi-turn & RAG**.
    2. **Hệ thống Ma trận Phân quyền Doanh nghiệp động (Enterprise Granular Permission Matrix)**.
