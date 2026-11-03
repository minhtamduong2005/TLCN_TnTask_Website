# TÀI LIỆU ĐỊNH HƯỚNG PHÁT TRIỂN KHÓA LUẬN TỐT NGHIỆP (KLTN)
## HỆ THỐNG QUẢN LÝ DỰ ÁN THÔNG MINH TNTASK

---

## 1. BỐI CẢNH THỰC TẾ & ĐỘNG LỰC NGHIÊN CỨU (CONTEXT & MOTIVATION)

### 1.1. Hiện trạng ở mức Tiểu luận chuyên ngành (TLCN)
- Hệ thống TnTask đã hoàn thiện kiến trúc nền tảng vững chắc:
  - **Backend**: Spring Boot 3, PostgreSQL, Spring WebSocket (STOMP), Spring Security, tích hợp Google Gemini AI.
  - **Frontend**: React 18, Vite, TypeScript, Tailwind CSS, kiến trúc phân lớp tính năng (Feature-driven).
  - **Nghiệp vụ cốt lõi**: Bảng Kanban phân quyền theo dự án, Kênh Chat trao đổi thời gian thực, Phòng họp trực tuyến (Meeting) tích hợp biên bản thoại (Transcript).
  - **Năng lực AI hiện tại**: Trích xuất tín hiệu công việc (Action Items, Decisions, Requirements, Blockers...) độc lập trên **từng tin nhắn đơn lẻ** (Per-message extraction) hoặc trên **từng biên bản cuộc họp hoàn chỉnh** (Transcript chunk analysis). Có guardrails lọc nội dung phi công việc và cơ chế ánh xạ người nhận (Assignee Disambiguation) chính xác.

### 1.2. Hạn chế thực tế của mô hình xử lý đơn lẻ (The Limitation)
- **Thiếu bức tranh toàn cảnh (Fragmented Context)**: Trong thực tế phát triển phần mềm, một quyết định kỹ thuật hay một đầu việc hiếm khi nằm gọn trong một tin nhắn duy nhất. Quy trình thường diễn ra qua một chuỗi thảo luận:
  1. Thành viên A đề xuất giải pháp X.
  2. Thành viên B phản biện nguy cơ phát sinh lỗi.
  3. Thành viên C và PM thảo luận, thống nhất bỏ giải pháp X và chuyển sang giải pháp Y.
- **Hiện tượng "Task Drift" và "Stale Tasks" (Bảng việc bị lệch pha và lỗi thời)**:
  - Nếu chỉ bắt sự kiện đơn lẻ, AI có thể đã tạo một Task cho giải pháp X từ trước.
  - Khi luồng chat đổi sang giải pháp Y, Task X trở thành "Task mồ côi", không còn giá trị nhưng vẫn nằm trên Kanban, làm sai lệch báo cáo tiến độ và gây loãng bảng việc.
  - Hiện nay trên các nền tảng lớn (Jira, Trello, ClickUp, Asana), thành viên hầu như không có thời gian quay lại xóa/cập nhật các task cũ đã bị hủy bỏ qua chat, dẫn tới dữ liệu dự án dần bị "rác".

---

## 2. Ý TƯỞNG CỐT LÕI TỪ NGƯỜI PHÁT TRIỂN (USER'S VISION)

1. **Nâng cấp AI thành "Trợ lý giám sát vòng đời công việc xuyên suốt" (Task Lifecycle Assistant)**:
   - Thay vì chỉ trích xuất từ 1 tin nhắn rời rạc, AI có khả năng đọc và hiểu **toàn bộ lịch sử hội thoại (Conversation Threads)** kéo dài theo thời gian.
   - Nhận diện sự tiến hóa của quyết định (Decision Evolution) và phát hiện mâu thuẫn nghiệp vụ/kỹ thuật.
2. **Cơ chế Tự động đề xuất Dọn dẹp & Tối ưu Task (Self-Cleaning & Task Refinement)**:
   - Phát hiện các Task cũ trên bảng Kanban đã bị lỗi thời hoặc bị phủ quyết bởi quyết định mới.
   - Chủ động đưa ra đề xuất thông minh: **"Đề xuất ĐÓNG/XÓA Task cũ A và TẠO Task mới B tối ưu hơn"** kèm giải thích rõ lý do.
3. **Định vị mô hình kinh doanh (Business Model & Monetization)**:
   - Tính năng này tiêu thụ lượng token lớn và đòi hỏi hạ tầng tính toán phức tạp (Vector Search, Context Window lớn).
   - Định vị là tính năng cao cấp trong **Gói trả phí (Pro / Enterprise Tier)**, nơi các doanh nghiệp sẵn sàng chi trả để có một "AI Project Manager ảo" tự động giữ sạch bảng việc.
4. **Phân định phạm vi thực hiện (Scope Strategy)**:
   - **Tiểu luận chuyên ngành (TLCN)**: Tạm dừng ở mức trích xuất đơn lẻ ổn định, giao diện mượt mà, hệ thống chạy thông suốt, không mạo hiểm mở rộng phạm vi tránh trễ hạn bảo vệ.
   - **Khóa luận tốt nghiệp (KLTN)**: Chọn ý tưởng này làm **đề tài nghiên cứu trọng điểm**, có đủ thời gian (3-5 tháng) để đào sâu thuật toán, xây dựng mô hình và đo đạc kết quả học thuật.

---

## 3. NHẬN XÉT & ĐÁNH GIÁ CHUYÊN SÂU (AI EXPERT EVALUATION)

### 3.1. Tính mới và Giá trị học thuật (Academic Novelty)
- **Rất phù hợp cho một Khóa luận tốt nghiệp xuất sắc**: Đề tài không chỉ đơn thuần là "làm một web CRUD thông thường", mà giải quyết một bài toán nghiên cứu thực thụ của ngành Công nghệ Phần mềm ứng dụng AI: **"Automated Agile Task Management using Context-Aware LLMs"**.
- Có thể công bố bài báo khoa học sinh viên tại các hội nghị (như IEEE, RIVF, FAIR) nếu có bộ dữ liệu kiểm nghiệm và đo đạc chỉ số (Precision, Recall, F1-Score, Latency) chuẩn mực.

### 3.2. Tính khả thi về mặt kỹ thuật
- Hoàn toàn khả thi với các công nghệ mở rộng hiện đại:
  - **PostgreSQL + pgvector**: Dùng chính cơ sở dữ liệu hiện tại của dự án, cài thêm extension `pgvector` để lưu trữ vector embeddings của Task mà không cần cài thêm DB phụ.
  - **RAG (Retrieval-Augmented Generation)**: Khi có luồng chat mới, hệ thống tìm các task có độ tương đồng ngữ nghĩa cao nhất để đưa vào prompt cho LLM đánh giá mâu thuẫn.

---

## 4. BẢN THIẾT KẾ KIẾN TRÚC ĐỀ XUẤT CHO KHOÁ LUẬN TỐT NGHIỆP (KLTN ROADMAP)

### 4.1. Tên đề tài KLTN đề xuất:
> **"Nghiên cứu và Xây dựng Hệ thống Tự động Đồng bộ Vòng đời Công việc (Task Lifecycle Synchronization) từ Luồng Hội thoại Đa ngữ cảnh sử dụng Mô hình Ngôn ngữ lớn (LLM) và RAG"**

### 4.2. Kiến trúc giải pháp (High-Level Architecture):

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

### 4.3. Các module chức năng trọng tâm cần xây dựng trong KLTN:
1. **Module Semantic Task Indexing (`pgvector`)**:
   - Khi Task được tạo/sửa trên Kanban, hệ thống tự động sinh vector embedding (dùng model `text-embedding-3-small` hoặc `text-embedding-gecko`) và lưu vào cột `embedding` kiểu `vector(1536)`.
2. **Module Thread-level Chunking & Windowing**:
   - Nhóm các tin nhắn theo chủ đề (Thread) hoặc theo cửa sổ thời gian trượt (Sliding Time Window, ví dụ 30 phút - 2 giờ có trao đổi liên tục).
3. **Module Conflict & Lifecycle Resolution**:
   - Prompt chuyên biệt yêu cầu LLM phân tích:
     - *Task cũ nào bị ảnh hưởng hoặc mâu thuẫn?*
     - *Nội dung mới thay thế là gì?*
     - *Độ tin cậy của đề xuất (Confidence Score)?*
4. **Cơ chế Explainable AI & Human-in-the-Loop**:
   - AI **tuyệt đối không tự tiện xóa task âm thầm**.
   - AI gửi một đề xuất trực quan dạng Card trong kênh chat hoặc mục Thông báo:
     > 💡 **Phát hiện thay đổi kế hoạch:**
     > - **Đề xuất đóng Task cũ:** `#42 - Tích hợp cổng thanh toán VNPay`
     > - **Đề xuất tạo Task mới:** `#68 - Chuyển sang tích hợp cổng Stripe Global`
     > - **Lý do trích dẫn:** *Thống nhất giữa @Tam và @Alex lúc 14:35: "Thị trường mở rộng sang quốc tế nên bỏ VNPay, chuyển hết sang Stripe".*
     > - **Thao tác:** `[Chấp thuận thay đổi]` | `[Giữ nguyên]`

---

## 5. KẾT LUẬN & HÀNH ĐỘNG TIẾP THEO

- **Giai đoạn hiện tại (TLCN)**:
  - Giữ vững toàn bộ mã nguồn hiện tại, kiểm thử kỹ lưỡng các kịch bản demo (Kanban, Chat WebSocket, Meeting WebRTC, trích xuất tín hiệu, phân giải Assignee trùng tên).
  - Hoàn thành báo cáo và slide thuyết trình đạt điểm tối đa.
- **Giai đoạn chuẩn bị KLTN**:
  - Lấy tài liệu này làm đề cương nghiên cứu ban đầu để trình Thầy/Cô hướng dẫn Khóa luận.
  - Tận dụng 100% nền tảng TnTask đã xây dựng rất chuẩn chỉ này để nâng cấp thêm tầng trí tuệ nhân tạo RAG và Multi-turn Context.

