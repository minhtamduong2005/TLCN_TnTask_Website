# Báo cáo đặc tả chức năng: Module Trò chuyện (chat)

---

**Bảng 8: Đặc tả chức năng "Gửi tin nhắn kênh Chat Project"**

| [8] | Gửi tin nhắn kênh Chat Project (Send project channel message) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor mở tab "Trò chuyện" của dự án, gõ nội dung rồi nhấn Enter hoặc nhấn nút gửi. |
| **Description** | Use case này cho phép actor gửi tin nhắn văn bản vào kênh trao đổi chung của một dự án. Tin nhắn hiện ngay trên màn hình người gửi và được đẩy tức thời tới mọi thành viên đang mở kênh. Mọi thành viên có quyền như nhau khi gửi tin. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án (chủ workspace được tính).<br>- Dự án và workspace chưa bị xoá, không bị tạm đình chỉ và dự án chưa được lưu trữ. |
| **Post-Conditions** | - Tin nhắn được lưu, gắn với dự án và người gửi.<br>- Tin nhắn được gửi tức thời tới mọi thành viên đang mở kênh, khung nhập được xoá trống.<br>- Hệ thống không ghi nhật ký hoạt động. |
| **Main Flow** | 1. Actor mở trang chi tiết dự án và chọn tab "Trò chuyện".<br>2. Hệ thống tải lịch sử tin nhắn, bắt đầu nhận tin tức thời của kênh và hiển thị danh sách cùng khung nhập.<br>3. Actor nhập nội dung rồi nhấn Enter (Shift+Enter để xuống dòng) hoặc nhấn nút gửi.<br>4. Hệ thống kiểm tra có nội dung hoặc tệp đính kèm, rồi hiển thị ngay tin nhắn ở trạng thái "Đang gửi...".<br>5. Hệ thống gửi tin lên máy chủ và kiểm tra:<br>- Dự án còn tồn tại và cho phép ghi.<br>- Actor là thành viên của dự án.<br>- Tin nhắn có nội dung hoặc tệp đính kèm.<br>6. Hệ thống cắt khoảng trắng thừa ở đầu cuối nội dung, lưu tin nhắn và gửi tới mọi thành viên đang mở kênh.<br>7. Hệ thống thay tin "Đang gửi..." bằng tin chính thức và xoá trống khung nhập. |
| **Alternate Flow** | + 3.1. Actor có thể đính kèm tệp hoặc nhắc tên thành viên trong cùng tin nhắn (xem các use case Chia sẻ tệp đính kèm và Mention thành viên).<br>+ 5.1. Nếu kết nối tức thời chưa sẵn sàng, hệ thống gửi theo đường thông thường; kết quả và việc gửi tin tới các thành viên vẫn như cũ. |
| **Exception Flow** | + 4.1. Nếu nội dung rỗng và không có tệp, nút gửi bị vô hiệu và hệ thống không gửi gì.<br>+ 5.1. Nếu dữ liệu vượt giới hạn (nội dung quá 5000 ký tự, nhắc quá 50 người, quá 20 tệp), hệ thống báo "Dữ liệu đầu vào không hợp lệ" kèm lý do, ví dụ "Tin nhắn tối đa 5000 ký tự".<br>+ 5.2. Nếu dự án không tồn tại hoặc đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 5.3. Nếu actor không phải thành viên dự án, hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 5.4. Nếu dự án hoặc workspace đang bị tạm đình chỉ, hệ thống báo đang bị Quản trị viên hệ thống tạm đình chỉ kèm lý do; nếu dự án đã lưu trữ, báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 5.5. Nếu tin không có nội dung lẫn tệp (gọi thẳng máy chủ), hệ thống báo "Nội dung tin nhắn hoặc tệp đính kèm không được để trống".<br>+ 5.6. Với mọi lỗi ở bước 5, tin "Đang gửi..." đổi thành "Gửi thất bại". Tin gửi qua kết nối tức thời mà sau 15 giây không có phản hồi cũng bị đánh dấu như vậy. |

**Hình 8: Lược đồ tuần tự "Gửi tin nhắn kênh Chat Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.2.1".

### Giải thích code

**Điểm đáng chú ý:**
- **Luồng:** `ProjectChatView` (`tntask-frontend/src/features/chat/components/ProjectChatView.tsx`) hiển thị `ChatInput`; `handleSend` gọi `sendMessage` của hook `useChatMessages`. Hook tạo tin tạm (id dạng `temp-...` cũng là `clientMessageId`), rồi gửi STOMP `/app/chat.send` nếu `isConnected`, ngược lại gọi `chatApi.sendMessage` (`POST /projects/{projectId}/messages`). Phía backend cả `ChatWebSocketController.handleSendMessage` lẫn `ChatController.sendMessage` đều gọi chung `ChatServiceImpl.sendMessage` (`@Transactional`).
- **Qua STOMP không có phản hồi trực tiếp cho người gửi:** người gửi chỉ biết kết quả khi nhận lại bản tin phát qua `/topic/project/{projectId}` (ghép theo `clientMessageId`) hoặc nhận lỗi ở `/user/queue/errors`. Qua REST thì nhận ngay `ChatMessageResponse` (HTTP 201 "Gửi tin nhắn thành công").
- **Thứ tự kiểm tra ở backend:** dự án tồn tại, thành viên, dự án ghi được (`requireWritable`), tìm người gửi, kiểm tra task hoặc tin gốc nếu có (use case Bình luận, Trả lời), nội dung hoặc tệp, tệp tin cậy. Vì vậy actor không phải thành viên luôn nhận lỗi 403 trước lỗi nội dung rỗng.
- **Nút gửi chỉ chặn nội dung rỗng:** `ChatInput` không có giới hạn độ dài, nên tin dài quá 5000 ký tự vẫn được gửi đi rồi bị backend từ chối (5.1) và hiện "Gửi thất bại" mà không nói lý do cụ thể. Với STOMP, lý do cũng không hiển thị (chỉ `console.warn`).
- **Dự án lưu trữ hoặc bị đình chỉ vẫn hiện khung nhập:** `ProjectDetailPage` không truyền trạng thái chỉ đọc vào `ProjectChatView`. Actor vẫn gõ và gửi được, rồi tin tạm báo "Gửi thất bại" do backend từ chối (5.4). Backend chỉ chặn ghi, không chặn đọc lịch sử.
- **Phát sau khi lưu, không đợi commit:** `broadcastMessage` được gọi trong cùng giao dịch, nên nếu giao dịch bị rollback sau đó thì tin đã phát vẫn tới người nhận. Lỗi khi phát chỉ được ghi log, không làm hỏng việc gửi. (Khác quy ước `AfterCommit.run` mà các module khác dùng.)
- **Tin nhắn không sửa, không xoá:** module không có chức năng sửa hay xoá tin.
- **Điểm vào khác:** cùng khung chat này còn xuất hiện ở trang trung tâm chat của workspace (`WorkspaceChatHub`) và khung chat nổi (`QuickChatFloatingWidget`), cùng gọi `useChatMessages`.
- **Tài khoản bị khoá:** `JwtAuthenticationFilter` từ chối với 401 ở mọi request REST và lúc kết nối WebSocket nên không tới được bước gửi.
- **Side effect:** không ghi log hoạt động; không tạo thông báo (chỉ tin có mention mới tạo thông báo `CHAT_MENTION`, thuộc use case Mention thành viên).
- **Bảng/entity liên quan:** đọc bảng "project" (kiểm tra truy cập) và "user"; ghi bảng "chat_message" (entity `ChatMessage`: `project`, `sender`, `content`, `sentAt`; `task` và `parentMessage` để null).

---

**Bảng 9: Đặc tả chức năng "Bình luận trên Task"**

| [9] | Bình luận trên Task (Comment on task) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor mở chi tiết một task, chọn tab "Thảo luận", gõ bình luận rồi nhấn Enter hoặc nhấn nút gửi. |
| **Description** | Use case này cho phép actor gửi bình luận gắn trực tiếp với một task, tách biệt khỏi kênh chat chung của dự án. Bình luận hiện ngay trên màn hình người gửi và được đẩy tức thời tới mọi thành viên đang mở thảo luận của task đó. Mọi thành viên dự án có quyền như nhau. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án chứa task (chủ workspace được tính).<br>- Task chưa bị xoá.<br>- Dự án và workspace chưa bị xoá, không bị tạm đình chỉ và dự án chưa được lưu trữ. |
| **Post-Conditions** | - Bình luận được lưu, gắn với dự án, task và người gửi.<br>- Bình luận được gửi tức thời tới mọi thành viên đang mở thảo luận của task, khung nhập được xoá trống.<br>- Hệ thống không ghi nhật ký hoạt động và không báo cho người phụ trách task. |
| **Main Flow** | 1. Actor mở chi tiết một task rồi chọn tab "Thảo luận".<br>2. Hệ thống tải các bình luận, bắt đầu nhận tin tức thời của task và hiển thị danh sách cùng khung nhập.<br>3. Actor nhập nội dung rồi nhấn Enter (Shift+Enter để xuống dòng) hoặc nhấn nút gửi.<br>4. Hệ thống kiểm tra có nội dung hoặc tệp đính kèm, rồi hiển thị ngay bình luận ở trạng thái "Đang gửi...".<br>5. Hệ thống gửi bình luận lên máy chủ và kiểm tra:<br>- Dự án còn tồn tại, cho phép ghi và actor là thành viên.<br>- Task còn tồn tại và thuộc đúng dự án.<br>- Bình luận có nội dung hoặc tệp đính kèm.<br>6. Hệ thống cắt khoảng trắng thừa, lưu bình luận gắn với task và gửi tới mọi thành viên đang mở thảo luận của task.<br>7. Hệ thống thay bình luận "Đang gửi..." bằng bản chính thức và xoá trống khung nhập. |
| **Alternate Flow** | + 3.1. Actor có thể đính kèm tệp hoặc nhắc tên thành viên trong cùng bình luận (xem các use case Chia sẻ tệp đính kèm và Mention thành viên).<br>+ 5.1. Nếu kết nối tức thời chưa sẵn sàng, hệ thống gửi theo đường thông thường; kết quả và việc gửi tin tới các thành viên vẫn như cũ. |
| **Exception Flow** | + 4.1. Nếu nội dung rỗng và không có tệp, nút gửi bị vô hiệu và hệ thống không gửi gì.<br>+ 5.1. Nếu dữ liệu vượt giới hạn (nội dung quá 5000 ký tự, nhắc quá 50 người, quá 20 tệp), hệ thống báo "Dữ liệu đầu vào không hợp lệ" kèm lý do từng trường.<br>+ 5.2. Nếu dự án không tồn tại, actor không phải thành viên, hoặc dự án bị tạm đình chỉ hay đã lưu trữ, hệ thống báo lỗi giống use case Gửi tin nhắn kênh Chat Project.<br>+ 5.3. Nếu task không tồn tại hoặc đã bị xoá, hệ thống báo "Không tìm thấy Task"; nếu task không thuộc dự án đang gửi, báo "Task không thuộc Dự án này".<br>+ 5.4. Nếu bình luận không có nội dung lẫn tệp (gọi thẳng máy chủ), hệ thống báo "Nội dung tin nhắn hoặc tệp đính kèm không được để trống".<br>+ 5.5. Với mọi lỗi ở bước 5, bình luận "Đang gửi..." đổi thành "Gửi thất bại". Tin gửi qua kết nối tức thời mà sau 15 giây không có phản hồi cũng bị đánh dấu như vậy. |

**Hình 9: Lược đồ tuần tự "Bình luận trên Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.2.2".

### Giải thích code

**Điểm đáng chú ý:**
- **Cùng một luồng với "Gửi tin nhắn kênh Chat Project":** bình luận chỉ là một `ChatMessage` có `task` khác null (đúng ghi chú SRS FR-CHAT-02 "tách biệt khỏi kênh Chat chung"). `TaskDiscussionTab` (`tntask-frontend/src/features/chat/components/TaskDiscussionTab.tsx`, mở từ tab "Thảo luận" của `TaskDetailModal`) dùng chung `useChatMessages` và `ChatInput`, chỉ khác là truyền `taskId`. Backend dùng chung `ChatServiceImpl.sendMessage`; khác biệt duy nhất là nhánh `request.getTaskId() != null` (tra task bằng `findByIdAndDeletedAtIsNull`, kiểm tra `task.getProjectId()` khớp dự án).
- **Kênh phát:** bình luận phát tới `/topic/task/{taskId}` và cả `/topic/project/{projectId}` (code luôn phát vào kênh dự án). Giao diện kênh chat chung lọc bỏ tin có `taskId` (`handleIncomingMessage`), nên bình luận không lẫn vào kênh chung; lịch sử kênh chung cũng chỉ lấy tin `task IS NULL`. Đăng ký `/topic/task/{taskId}` được `WebSocketAuthInterceptor` kiểm tra quyền thành viên của dự án chứa task.
- **Chỉ thành viên dự án mới bình luận được, không có phân biệt vai trò** (BR-CHAT-02). Không có bình luận gắn với task của dự án khác vì backend so `task.getProjectId()` với `projectId` trong yêu cầu.
- **Không báo cho người phụ trách task:** gửi bình luận không tạo thông báo cho assignee hay người báo cáo. Chỉ người được nhắc tên (@mention) mới nhận thông báo `CHAT_MENTION`. Cũng không ghi log hoạt động và không hiện trong tab lịch sử hoạt động của task. SRS FR-CHAT-02 không yêu cầu hai việc này.
- **Khung nhập vẫn hiện khi chỉ đọc:** giống kênh chung, `TaskDiscussionTab` không nhận trạng thái chỉ đọc nên khi dự án lưu trữ hoặc bị đình chỉ, actor vẫn gõ và gửi được rồi nhận "Gửi thất bại" do backend từ chối (5.2). Giao diện cũng không giới hạn độ dài, nên bình luận dài quá 5000 ký tự bị từ chối (5.1) mà chỉ hiện "Gửi thất bại" không kèm lý do.
- **Task bị xoá khi đang mở thảo luận:** gửi tiếp sẽ nhận 404 "Không tìm thấy Task" (5.3), bình luận tạm hiện "Gửi thất bại".
- **Chỉ có chữ "bình luận" ở giao diện trống:** tab tên "Thảo luận", tiêu đề "Thảo luận công việc", chỗ trống ghi "Chưa có bình luận nào". Các bình luận không sửa, không xoá được.
- **Phát tin trong giao dịch:** như use case gửi tin kênh chung, `broadcastMessage` chạy ngay trong transaction (không dùng `AfterCommit.run`).
- **Bảng/entity liên quan:** đọc bảng "project", "task" và "user"; ghi bảng "chat_message" (entity `ChatMessage` với `project`, `task`, `sender`, `content`, `sentAt`; `parentMessage` để null).

---

**Bảng 10: Đặc tả chức năng "Trả lời (Thread)"**

| [10] | Trả lời tin nhắn trong luồng (Reply thread) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor nhấn "Trả lời" (hoặc "N phản hồi") dưới một tin nhắn trong kênh chat của dự án, gõ nội dung phản hồi rồi nhấn Enter hoặc nhấn nút gửi. |
| **Description** | Use case này cho phép actor trả lời trực tiếp một tin nhắn cụ thể, tạo thành một luồng hội thoại bên cạnh kênh chat. Phản hồi không hiện trong danh sách chính mà hiện trong khung "Luồng trao đổi", còn tin gốc hiện số phản hồi. Luồng chỉ có một cấp: chỉ trả lời tin gốc, không trả lời một phản hồi. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án (chủ workspace được tính).<br>- Tin gốc thuộc dự án đó và chính nó không phải là một phản hồi.<br>- Dự án và workspace chưa bị xoá, không bị tạm đình chỉ và dự án chưa được lưu trữ. |
| **Post-Conditions** | - Phản hồi được lưu, gắn với tin gốc (và với task của tin gốc nếu có).<br>- Phản hồi được gửi tức thời tới mọi người đang mở luồng, số phản hồi của tin gốc tăng lên và khung nhập của luồng được xoá trống.<br>- Hệ thống không ghi nhật ký hoạt động. |
| **Main Flow** | 1. Actor mở tab "Trò chuyện" của dự án rồi nhấn "Trả lời" (hoặc "N phản hồi") dưới một tin nhắn.<br>2. Hệ thống mở khung "Luồng trao đổi" bên cạnh kênh chat và hiển thị tin gốc.<br>3. Hệ thống tải các phản hồi (từ cũ đến mới) và bắt đầu nhận phản hồi mới của luồng.<br>4. Actor nhập nội dung phản hồi rồi nhấn Enter hoặc nhấn nút gửi.<br>5. Hệ thống gửi phản hồi lên máy chủ và chờ xác nhận (phản hồi không hiện tạm như tin ở kênh chung).<br>6. Hệ thống kiểm tra:<br>- Dự án còn tồn tại, cho phép ghi và actor là thành viên.<br>- Tin gốc tồn tại, thuộc dự án và không phải là một phản hồi.<br>- Phản hồi có nội dung hoặc tệp đính kèm.<br>7. Hệ thống lưu phản hồi, gắn với tin gốc và gửi tới mọi người đang mở luồng.<br>8. Hệ thống thêm phản hồi vào cuối khung "Luồng trao đổi" và xoá trống khung nhập; ở danh sách chính, số phản hồi của tin gốc tăng thêm một. |
| **Alternate Flow** | + 4.1. Actor có thể đính kèm tệp hoặc nhắc tên thành viên trong phản hồi (xem các use case Chia sẻ tệp đính kèm và Mention thành viên).<br>+ 5.1. Nếu kết nối tức thời chưa sẵn sàng, hệ thống gửi theo đường thông thường; kết quả và việc gửi tin tới các thành viên vẫn như cũ. |
| **Exception Flow** | + 3.1. Nếu không tìm thấy tin gốc khi tải luồng, hệ thống báo "Không tìm thấy tin nhắn gốc"; nếu dự án không truy cập được hoặc actor không phải thành viên, báo lỗi giống use case Gửi tin nhắn kênh Chat Project.<br>+ 4.1. Nếu nội dung phản hồi rỗng (kể cả khi chỉ có tệp), hệ thống không gửi gì và giữ nguyên khung nhập.<br>+ 6.1. Nếu dữ liệu vượt giới hạn (nội dung quá 5000 ký tự, nhắc quá 50 người, quá 20 tệp), hệ thống báo "Dữ liệu đầu vào không hợp lệ" kèm lý do từng trường.<br>+ 6.2. Nếu dự án không tồn tại, actor không phải thành viên, hoặc dự án bị tạm đình chỉ hay đã lưu trữ, hệ thống báo lỗi giống use case Gửi tin nhắn kênh Chat Project.<br>+ 6.3. Nếu không tìm thấy tin gốc, hệ thống báo "Không tìm thấy tin nhắn gốc để trả lời"; nếu tin gốc thuộc dự án khác, báo "Tin nhắn gốc không thuộc Dự án này".<br>+ 6.4. Nếu tin gốc đã là một phản hồi, hệ thống báo "Chỉ có thể trả lời tin nhắn gốc, không trả lời một phản hồi".<br>+ 6.5. Nếu phản hồi không cùng task với tin gốc hoặc task của tin gốc đã bị xoá, hệ thống báo "Phản hồi phải cùng công việc với tin nhắn gốc" hoặc "Công việc của tin nhắn gốc đã bị xóa".<br>+ 6.6. Với mọi lỗi ở bước 6, hệ thống hiện thông báo lỗi bằng hộp thoại và giữ nguyên nội dung đã gõ; nếu sau 15 giây không có phản hồi, hiện "Không nhận được phản hồi từ máy chủ, vui lòng thử lại". |

**Hình 10: Lược đồ tuần tự "Trả lời (Thread)"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.2.3".

### Giải thích code

**Điểm đáng chú ý:**
- **Luồng:** `MessageItem` (`tntask-frontend/src/features/chat/components/MessageItem.tsx`) có nút "Trả lời trong luồng" và dòng "N phản hồi", cùng gọi `onOpenThread`. `ProjectChatView` lưu tin được chọn rồi hiển thị `ThreadReplyPanel`. Panel dùng `useThreadReplies` (React Query `['chat','thread',parentId]`, đăng ký `/topic/message/{id}/replies` và `/user/queue/errors`) và `ChatInput`. Backend dùng chung `ChatServiceImpl.sendMessage` với use case Gửi tin nhắn; khác biệt là nhánh `parentMessageId != null`. Việc tải luồng do `getThreadReplies` (`GET /messages/{messageId}/thread`, trả toàn bộ phản hồi cũ đến mới, không phân trang).
- **Chỉ trả lời được trong kênh chat dự án ở giao diện:** `TaskDiscussionTab` không truyền `onOpenThread` nên các bình luận trên task không có nút "Trả lời". Backend vẫn hỗ trợ (phản hồi tự lấy task của tin gốc, có các kiểm tra 6.5), và SRS FR-CHAT-03 nói "tin nhắn/bình luận", nên đây là chỗ giao diện chưa phủ hết.
- **Luồng một cấp:** phản hồi không hiện trong danh sách chính (lịch sử kênh chỉ lấy tin không có `parentMessage`), nên giao diện không có nút trả lời cho một phản hồi và lỗi 6.4 chỉ gặp khi gọi thẳng API. Trong khung luồng, các phản hồi hiển thị bằng `MessageItem` không có nút trả lời.
- **Không có tin tạm, chờ máy chủ xác nhận (#92):** khác tin kênh chung, `sendReply` không hiển thị bản tạm. Nó giữ một Promise chờ cho tới khi nhận được phản hồi tương ứng (ghép theo `clientMessageId` dạng `reply-...`), nhận lỗi ở `/user/queue/errors` hoặc quá 15 giây. Vì vậy ô nhập chỉ xoá khi gửi thành công; lỗi thì hiện hộp thoại (`alert`) và giữ nguyên nội dung. Đổi sang luồng khác hoặc đóng khung khi đang chờ thì kết thúc lượt chờ êm, không báo lỗi.
- **Phản hồi chỉ có tệp không gửi được:** `sendReply` thoát ngay khi `content.trim()` rỗng, dù nút gửi của `ChatInput` vẫn bấm được khi có tệp. Backend thì chấp nhận phản hồi chỉ có tệp (backend chỉ chặn khi thiếu cả hai). Suy từ mã, chưa chạy thật.
- **Phát vào nhiều kênh:** phản hồi phát tới `/topic/message/{parentId}/replies`, và theo code cũng tới `/topic/project/{projectId}` (và `/topic/task/{taskId}` nếu có). Ở kênh chính, `handleIncomingMessage` thấy `parentMessageId` thì chỉ tăng `replyCount` của tin gốc, không thêm vào danh sách. Đăng ký `/topic/message/{id}/replies` được `WebSocketAuthInterceptor` kiểm tra quyền thành viên.
- **Tin gốc còn đang gửi:** tin tạm của kênh chung (id dạng `temp-...`) cũng có nút "Trả lời". Nếu bấm trả lời khi chưa nhận được id thật, `parentMessageId` không phải UUID và gửi sẽ bị từ chối ("Dữ liệu tin nhắn không hợp lệ"). Suy từ mã, chưa chạy thật.
- **Phát tin trong giao dịch:** như use case Gửi tin nhắn, `broadcastMessage` chạy ngay trong transaction.
- **Không ghi log hoạt động và không tạo thông báo cho tác giả tin gốc:** chỉ người được @mention mới nhận thông báo `CHAT_MENTION`.
- **Bảng/entity liên quan:** đọc bảng "project", "chat_message" (tin gốc) và "user"; ghi bảng "chat_message" (entity `ChatMessage` với `parentMessage` là tin gốc, `task` lấy từ tin gốc).

---

**Bảng 11: Đặc tả chức năng "Mention thành viên"**

| [11] | Mention thành viên (Mention a member) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor gõ "@" trong ô nhập của kênh chat, của thảo luận task hoặc của luồng trả lời, rồi chọn một thành viên trong danh sách gợi ý. |
| **Description** | Use case này cho phép actor nhắc tên một hoặc nhiều thành viên trong tin nhắn, bình luận hoặc phản hồi để thu hút sự chú ý của họ. Mỗi thành viên được nhắc (trừ chính người gửi) nhận một thông báo tức thời. Mention là phần mở rộng của các use case gửi tin, nên chỉ có hiệu lực khi tin nhắn được gửi thành công. |
| **Pre-Conditions** | - Actor đã đăng nhập và có thể gửi tin trong dự án (là thành viên, dự án không bị xoá, tạm đình chỉ hay lưu trữ).<br>- Người được nhắc là thành viên đang hoạt động của dự án hoặc là chủ workspace. |
| **Post-Conditions** | - Mỗi người được nhắc hợp lệ được ghi nhận gắn với tin nhắn và, trừ người gửi, nhận một thông báo "Nhắc tên" (CHAT_MENTION).<br>- Tin nhắn được gửi kèm danh sách người được nhắc.<br>- Người được nhắc thấy thông báo trên chuông thông báo. |
| **Main Flow** | 1. Actor gõ "@" ở đầu ô nhập hoặc sau một khoảng trắng.<br>2. Hệ thống mở danh sách gợi ý thành viên của dự án, lọc theo chữ gõ sau "@" (khớp họ tên hoặc email, tối đa 8 người).<br>3. Actor chọn một thành viên bằng chuột, hoặc bằng phím mũi tên rồi Enter.<br>4. Hệ thống chèn "@Họ tên " vào nội dung và ghi nhớ người được nhắc (mỗi người chỉ ghi nhớ một lần).<br>5. Actor có thể nhắc thêm người khác, rồi nhấn Enter hoặc nhấn nút gửi như use case Gửi tin nhắn kênh Chat Project.<br>6. Hệ thống kiểm tra và lưu tin nhắn như use case gửi tin, sau đó bỏ trùng danh sách người được nhắc và kiểm tra từng người có phải thành viên đang hoạt động của dự án (hoặc chủ workspace) không.<br>7. Với mỗi người hợp lệ, hệ thống ghi nhận lượt nhắc và tạo thông báo "<tên người gửi> đã nhắc đến bạn trong dự án <tên dự án>" kèm nội dung tin (không tạo cho chính người gửi).<br>8. Hệ thống gửi tin kèm danh sách người được nhắc và đẩy thông báo tức thời tới từng người được nhắc; họ có thể bấm vào thông báo để mở khu trò chuyện. |
| **Alternate Flow** | + 3.1. Nếu actor nhấn Esc, danh sách đóng lại và không chọn ai.<br>+ 3.2. Nếu actor gõ khoảng trắng ngay sau "@" (hoặc xoá "@"), danh sách tự đóng.<br>+ 5.1. Actor có thể nhắc nhiều người trong cùng một tin, kể cả nhắc chính mình; nhắc chính mình vẫn được ghi nhận nhưng không tạo thông báo. |
| **Exception Flow** | + 2.1. Nếu không có thành viên nào khớp chữ đã gõ, danh sách không hiển thị.<br>+ 6.1. Nếu người được nhắc không còn tồn tại hoặc không phải thành viên đang hoạt động của dự án (đã rời, bị xoá hoặc không thuộc dự án), hệ thống bỏ qua người đó mà không báo lỗi, tin nhắn vẫn được gửi.<br>+ 6.2. Nếu nhắc quá 50 người, hệ thống báo "Dữ liệu đầu vào không hợp lệ" kèm "Tối đa 50 người được nhắc".<br>+ 6.3. Nếu việc gửi tin bị từ chối (dự án không truy cập được, không phải thành viên, dự án bị đình chỉ hoặc lưu trữ, nội dung rỗng...), cả tin lẫn lượt nhắc đều không được lưu và không có thông báo nào. Thông báo lỗi giống use case Gửi tin nhắn kênh Chat Project.<br>+ 7.1. Nếu người được nhắc đã bị khoá hoặc không còn tồn tại, hệ thống không tạo thông báo cho người đó, tin nhắn vẫn được gửi. |

**Hình 11: Lược đồ tuần tự "Mention thành viên"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.2.4".

### Giải thích code

**Điểm đáng chú ý:**
- **Luồng:** `ChatInput` (`tntask-frontend/src/features/chat/components/ChatInput.tsx`) phát hiện "@" trong `handleInput`, mở `MentionPopover`, và `handleSelectMention` chèn chữ rồi thêm id vào `mentionedUserIds`. Id này đi theo `SendMessagePayload` tới `ChatServiceImpl.sendMessage`, nơi vòng lặp `mentionedUserIds` tạo `ChatMention` và gọi `NotificationService.createNotification`. Mention hoạt động giống nhau ở kênh chung, bình luận task và luồng trả lời vì cả ba dùng chung `ChatInput` và `sendMessage`.
- **Mention theo mã người dùng, không phân tích chữ:** SRS FR-CHAT-04 nói "nhận diện cú pháp mention", nhưng backend không đọc nội dung tìm "@tên" mà chỉ dùng danh sách `mentionedUserIds` do trình duyệt gửi. Hai hệ quả (suy từ mã, chưa chạy thật): gõ tay "@Tên" mà không chọn trong danh sách thì không có mention; ngược lại chọn xong rồi xoá chữ "@Tên" khỏi ô nhập thì mã vẫn được gửi (`ChatInput` chỉ xoá `mentionedUserIds` sau khi gửi), nên người đó vẫn nhận thông báo.
- **Kiểm tra người được nhắc (BR-CHAT-01, #30):** chỉ nhận người có `ProjectSecurityService.getCurrentUserRole != null` (thành viên ACTIVE hoặc chủ workspace), trùng mã chỉ tính một lần (`LinkedHashSet`), mã lạ bị bỏ qua mà không báo lỗi. Danh sách gợi ý trên giao diện lấy từ `project.members`, nên chủ workspace không nằm trong dự án như một thành viên có thể không xuất hiện trong gợi ý dù backend chấp nhận (suy từ mã).
- **Không làm nổi bật chữ được nhắc:** `MessageItem` hiển thị nội dung bằng văn bản thường và không đọc danh sách `mentions` trong phản hồi, nên "@Họ tên" trông như chữ bình thường. Người gửi cũng không thấy ai thực sự được ghi nhận mention.
- **Thông báo:** chỉ người được nhắc, trừ chính người gửi, nhận `CHAT_MENTION`. `createNotification` lưu thông báo trong cùng giao dịch với tin nhắn và chỉ đẩy qua `/topic/user/{userId}/notifications` sau khi commit (`AfterCommit`); người nhận bị khoá hoặc không còn thì bỏ qua (#46). Khác với việc phát tin chat, vốn chạy ngay trong giao dịch.
- **Bấm vào thông báo không đưa tới đúng tin:** thông báo mang `resourceType = CHAT_MESSAGE` và `resourceId` là mã tin nhắn, nhưng giao diện chỉ dùng loại tài nguyên: trong trang dự án mở tab "Trò chuyện" (`ProjectDetailPage`), ở trang chủ mở mục "Trò chuyện" (`HomePage`). Mã tin nhắn chưa được dùng để cuộn tới tin, và mention trong bình luận task cũng chỉ đưa tới kênh chat chung.
- **Tin chỉ chứa mention vẫn hợp lệ:** một tin chỉ có "@Họ tên" và không có chữ nào khác vẫn được gửi, vì nội dung không rỗng.
- **Không ghi log hoạt động.** Mention không có API riêng, chỉ là một phần của `sendMessage` nên có chung giới hạn và lỗi với các use case gửi tin.
- **Bảng/entity liên quan:** ghi bảng "chat_mention" (entity `ChatMention`, khoá chính gộp `chat_message_id` và `user_id`) và bảng "notification"; đọc bảng "user" và quyền thành viên dự án.

---

**Bảng 12: Đặc tả chức năng "Chia sẻ tệp đính kèm"**

| [12] | Chia sẻ tệp đính kèm (Attach files) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor nhấn nút đính kèm (biểu tượng kẹp giấy) ở ô nhập của kênh chat, của thảo luận task hoặc của luồng trả lời, chọn tệp rồi nhấn gửi. |
| **Description** | Use case này cho phép actor đính kèm một hoặc nhiều tệp (ảnh, tài liệu...) vào tin nhắn, bình luận hoặc phản hồi. Tệp được chọn trước, chỉ tải lên khi actor nhấn gửi, rồi gắn vào tin nhắn. Mọi thành viên dự án có quyền như nhau. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án (chủ workspace được tính).<br>- Dự án và workspace chưa bị xoá, không bị tạm đình chỉ và dự án chưa được lưu trữ.<br>- Mỗi tệp không quá 25MB. |
| **Post-Conditions** | - Tệp được lưu trên Cloudinary, hoặc trên máy chủ nếu chưa cấu hình Cloudinary.<br>- Tin nhắn được lưu cùng thông tin các tệp đính kèm (tên, loại, kích thước) và gửi tức thời tới mọi người đang theo dõi.<br>- Danh sách tệp chờ gửi được xoá trống. |
| **Main Flow** | 1. Actor nhấn nút đính kèm ở ô nhập chat.<br>2. Actor chọn một hoặc nhiều tệp từ máy.<br>3. Hệ thống kiểm tra từng tệp không quá 25MB, hiển thị bản xem trước và đưa tệp vào danh sách chờ gửi (mỗi tệp có nút xoá).<br>4. Actor nhập thêm nội dung (nếu muốn) rồi nhấn Enter hoặc nhấn nút gửi.<br>5. Hệ thống tải lần lượt từng tệp lên và hiển thị tiến trình "Đang tải tệp i/n". Với mỗi tệp, máy chủ kiểm tra tệp không rỗng, không quá 25MB, actor là thành viên và dự án cho phép ghi, rồi lưu tệp vào thư mục chat của dự án.<br>6. Sau khi tải xong mọi tệp, hệ thống gửi tin nhắn kèm danh sách tệp như use case Gửi tin nhắn kênh Chat Project.<br>7. Hệ thống kiểm tra từng tệp là tệp do hệ thống lưu, lưu tin nhắn cùng các tệp đính kèm rồi gửi tin tới mọi người đang theo dõi.<br>8. Hệ thống hiển thị tin kèm tệp (ảnh hiện xem trước, tệp khác hiện thẻ tên tệp có thể tải về) và xoá trống danh sách chờ. |
| **Alternate Flow** | + 3.1. Actor nhấn nút xoá trên một tệp trong danh sách chờ để bỏ tệp đó trước khi gửi.<br>+ 4.1. Actor có thể gửi chỉ tệp mà không nhập chữ (ở kênh chat và bình luận task; ở khung trả lời cần có chữ).<br>+ 5.1. Nếu máy chủ chưa cấu hình Cloudinary hoặc việc tải lên Cloudinary gặp lỗi đường truyền, hệ thống lưu tệp trên máy chủ với tên ngẫu nhiên; luồng tiếp tục bình thường. |
| **Exception Flow** | + 3.1. Nếu một tệp lớn hơn 25MB, hệ thống báo "Tệp "<tên>" vượt quá kích thước tối đa 25MB." và bỏ tệp đó; các tệp khác vẫn được thêm vào danh sách.<br>+ 5.1. Nếu actor tải quá 20 tệp trong 1 phút, hệ thống từ chối và yêu cầu thử lại sau.<br>+ 5.2. Nếu tệp rỗng, hệ thống báo "Vui lòng chọn tệp để tải lên"; nếu tệp quá 25MB, báo "Kích thước tệp không được vượt quá 25MB".<br>+ 5.3. Nếu dự án không tồn tại, actor không phải thành viên, hoặc dự án bị tạm đình chỉ hay đã lưu trữ, hệ thống báo lỗi giống use case Gửi tin nhắn kênh Chat Project.<br>+ 5.4. Nếu không lưu được tệp trên máy chủ, hệ thống báo "Lỗi khi lưu trữ tệp tin trên máy chủ".<br>+ 7.1. Nếu danh sách có quá 20 tệp, tên tệp quá 255 ký tự hoặc đường dẫn quá 500 ký tự, hệ thống báo "Dữ liệu đầu vào không hợp lệ" kèm lý do từng trường.<br>+ 7.2. Nếu có tệp không phải do hệ thống lưu, hệ thống báo "Tệp đính kèm không hợp lệ" và không lưu tin nhắn.<br>+ 7.3. Nếu việc tải tệp hoặc gửi tin lỗi ở bước 5 đến 7, hệ thống hiện hộp thoại báo lỗi (thông báo của máy chủ, nếu không có thì "Lỗi khi tải tệp lên hoặc gửi tin nhắn"); tin nhắn chưa được gửi, nội dung và danh sách tệp được giữ nguyên. |

**Hình 12: Lược đồ tuần tự "Chia sẻ tệp đính kèm"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.2.5".

### Giải thích code

**Điểm đáng chú ý:**
- **Luồng hai bước, tải tệp trước, gửi tin sau:** `ChatInput.handleSend` (`tntask-frontend/src/features/chat/components/ChatInput.tsx`) tải lần lượt từng tệp bằng `chatApi.uploadAttachment` (`POST /projects/{projectId}/attachments`, `ChatServiceImpl.uploadChatAttachment`), gom kết quả rồi mới gọi `onSendMessage` để gửi tin kèm `attachments`. Backend lưu `FileAttachment` ở `sendMessage`, không phải lúc tải lên. Việc phát và lưu tin giống use case Gửi tin nhắn.
- **Tệp mồ côi:** vì tải lên xảy ra trước khi gửi tin, nếu một tệp lỗi giữa chừng hoặc tin bị từ chối (ví dụ vượt 20 tệp, dự án bị đình chỉ), các tệp đã tải lên vẫn nằm trên Cloudinary hoặc đĩa máy chủ mà không có tin nhắn nào trỏ tới. Không có cơ chế dọn.
- **Không giới hạn loại tệp khi tải lên:** ô chọn tệp không có `accept`, và backend chỉ kiểm tra rỗng và kích thước (25MB, kiểm tra cả ở `ChatServiceImpl` và `CloudinaryServiceImpl`). Loại tệp chỉ được xét khi xem hoặc tải về: chỉ ảnh, pdf, txt xem được trực tiếp, loại khác luôn tải về dưới dạng `application/octet-stream` (#114, thuộc use case Xem trước / tải tệp đính kèm). Khi lưu cục bộ, đuôi tệp lấy từ danh sách trắng, tệp như .html hoặc .svg bị đổi thành .bin (#133).
- **Giới hạn số tệp chỉ kiểm ở backend:** giao diện không giới hạn số tệp chọn, nên chọn hơn 20 tệp vẫn tải lên hết rồi mới bị từ chối ở bước gửi tin (7.1), để lại tệp mồ côi. Tên tệp, loại tệp và kích thước trong `attachments` là do trình duyệt khai và được lưu nguyên, backend chỉ kiểm tra đường dẫn tin cậy (`isTrustedFileUrl`), không kiểm tra lại với tệp thực.
- **Giới hạn tần suất:** `RateLimitFilter` đếm theo người dùng, `/projects/*/attachments` thuộc nhóm tải tệp, mặc định 20 yêu cầu mỗi phút (`RATE_LIMIT_UPLOAD_PER_MIN`), chung với tải ảnh đại diện và âm thanh cuộc họp. Mỗi tệp là một yêu cầu nên gửi 21 tệp một lần sẽ bị chặn ở tệp thứ 21.
- **Nơi lưu tệp:** Cloudinary nếu đã cấu hình `CLOUDINARY_*`, không thì lưu cục bộ trong thư mục uploads (đường dẫn dạng `/api/v1/uploads/tntask/chat/{projectId}/...`). Trên máy chủ triển khai chưa có biến Cloudinary (xem #96, #133 trong `docs/KNOWN_BUGS.md`), nên thực tế tệp đang lưu cục bộ và được đưa vào sao lưu cùng thư mục uploads.
- **Thứ tự kiểm tra ở backend:** tệp rỗng, quá 25MB, rồi mới tới dự án, thành viên và trạng thái ghi. Vì vậy tệp quá lớn luôn nhận lỗi kích thước dù actor không phải thành viên.
- **Phản hồi chỉ có tệp không gửi được ở khung trả lời** (đã nêu ở use case Trả lời): `sendReply` thoát khi nội dung rỗng.
- **Không tạo thông báo và không ghi log hoạt động.** Chỉ người được nhắc tên mới nhận thông báo.
- **Bảng/entity liên quan:** đọc bảng "project"; ghi bảng "file_attachment" (entity `FileAttachment`: `chatMessage`, `fileName`, `fileUrl`, `fileType`, `fileSize`; cột `task` có trong bảng nhưng chat không dùng) và "chat_message".

---

**Bảng 13: Đặc tả chức năng "Xem lịch sử trao đổi"**

| [13] | Xem lịch sử trao đổi (View chat history) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor mở tab "Trò chuyện" của dự án hoặc tab "Thảo luận" của một task, rồi cuộn lên đầu danh sách hoặc bấm nút xem tin cũ hơn. |
| **Description** | Use case này cho phép actor xem lại tin nhắn của kênh chat dự án hoặc bình luận của một task. Hệ thống tải 30 tin mới nhất trước, rồi tải dần các tin cũ hơn mỗi khi actor cuộn lên hoặc bấm nút, nên lịch sử dài vẫn mở nhanh. Chỉ tin gốc hiện trong danh sách chính, các phản hồi nằm trong luồng của từng tin. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án (chủ workspace được tính).<br>- Dự án và workspace chưa bị xoá; với thảo luận task thì task chưa bị xoá.<br>- Dự án đang bị tạm đình chỉ hoặc đã lưu trữ vẫn xem được. |
| **Post-Conditions** | - Danh sách tin nhắn (cũ ở trên, mới ở dưới) hiển thị cùng người gửi, thời gian, số phản hồi, người được nhắc và tệp đính kèm; danh sách cuộn tới tin mới nhất khi vừa mở.<br>- Việc xem không thay đổi dữ liệu nào. |
| **Main Flow** | 1. Actor mở tab "Trò chuyện" của dự án (hoặc tab "Thảo luận" của task).<br>2. Hệ thống hiển thị "Đang tải hội thoại...".<br>3. Hệ thống kiểm tra dự án còn truy cập được và actor là thành viên (với thảo luận task thì task còn tồn tại).<br>4. Hệ thống lấy tối đa 30 tin gốc mới nhất của kênh (kênh dự án lấy tin không gắn task, thảo luận task lấy bình luận của task đó); tin phản hồi không nằm trong danh sách này.<br>5. Hệ thống bổ sung cho mỗi tin người gửi, số phản hồi, người được nhắc và tệp đính kèm.<br>6. Hệ thống hiển thị các tin theo thứ tự thời gian và cuộn xuống tin mới nhất.<br>7. Nếu còn tin cũ hơn, hệ thống hiện nút "Cuộn lên hoặc bấm để xem tin cũ hơn".<br>8. Actor cuộn lên gần đầu danh sách hoặc bấm nút; hệ thống tải thêm 30 tin cũ hơn, thêm vào phía trên và giữ nguyên vị trí cuộn. Bước này lặp lại cho tới khi hết tin. |
| **Alternate Flow** | + 1.1. Nếu kênh chưa có tin nhắn, hệ thống hiện "Chưa có tin nhắn nào" cùng lời mời bắt đầu cuộc thảo luận (kênh dự án) hoặc "Chưa có bình luận nào" (thảo luận task).<br>+ 6.1. Trong lúc xem, tin mới của người khác được đẩy về tức thời và thêm vào cuối danh sách.<br>+ 6.2. Actor nhấn "Trả lời" hoặc "N phản hồi" dưới một tin để xem luồng phản hồi (use case Trả lời tin nhắn trong luồng). |
| **Exception Flow** | + 3.1. Nếu dự án (hoặc workspace chứa nó) không tồn tại hoặc đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.2. Nếu actor không phải thành viên dự án, hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 3.3. Nếu task không tồn tại hoặc đã bị xoá, hệ thống báo "Không tìm thấy Task".<br>+ 3.4. Với các lỗi ở bước 3, giao diện không báo lỗi mà hiện như kênh chưa có tin nhắn ("Chưa có tin nhắn nào"). |

**Hình 13: Lược đồ tuần tự "Xem lịch sử trao đổi"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.2.6".

### Giải thích code

**Điểm đáng chú ý:**
- **Luồng:** `ProjectChatView` (kênh dự án) và `TaskDiscussionTab` (thảo luận task) cùng dùng `useChatMessages` (`tntask-frontend/src/features/chat/hooks/useChatMessages.ts`), một `useInfiniteQuery` khoá `['chat','project',projectId]` hoặc `['chat','task',taskId]`, `size = 30`, `staleTime` 1 phút. Backend: `ChatController.getProjectMessages` và `getTaskMessages` gọi `ChatServiceImpl.getProjectMessages` và `getTaskMessages` (`@Transactional(readOnly = true)`).
- **Phân trang theo mốc thời gian (cursor), không theo số trang:** `before` là `sentAt` của tin cũ nhất đã nhận, `size` bị giới hạn trong khoảng 1 đến 100. Backend dùng `Slice` nên chỉ biết còn trang tiếp (`hasMore`) chứ không đếm tổng. Điều kiện là `sentAt` nhỏ hơn hẳn mốc, nên nếu hai tin có cùng `sentAt` rơi đúng ranh giới hai trang thì tin còn lại có thể bị bỏ sót (suy từ mã, chưa chạy thật, khả năng rất thấp).
- **Chỉ tin gốc nằm trong danh sách:** lịch sử kênh dự án chỉ lấy tin `task IS NULL` và không phải phản hồi, lịch sử task chỉ lấy tin gốc của task đó. Bình luận task không lẫn vào kênh dự án; phản hồi được tải riêng qua `GET /messages/{messageId}/thread` khi mở luồng. Mỗi tin trả `replyCount` để hiện "N phản hồi".
- **Dựng phản hồi bằng truy vấn lô (#34):** người gửi nạp sẵn qua `@EntityGraph`, rồi mỗi trang chỉ thêm 3 truy vấn gom nhóm (số phản hồi, người được nhắc kèm user, tệp đính kèm), không truy vấn theo từng tin.
- **Kênh chỉ đọc vẫn xem được:** hàm xem không gọi `requireWritable`, nên dự án đã lưu trữ hoặc bị đình chỉ vẫn xem được lịch sử. Thành viên đã rời hoặc bị xoá khỏi dự án thì bị 403 ở mọi lần xem.
- **Lỗi tải không được báo:** `ProjectChatView` và `TaskDiscussionTab` không xử lý trạng thái lỗi của truy vấn, nên khi API trả lỗi (404, 403, mạng) giao diện rơi vào nhánh "Chưa có tin nhắn nào", dễ hiểu nhầm là kênh trống. React Query tự thử lại vài lần trước khi dừng.
- **Cuộn trong thảo luận task (suy từ mã, chưa chạy thật):** `TaskDiscussionTab` cuộn xuống cuối mỗi khi số tin thay đổi, kể cả khi vừa tải thêm tin cũ lên đầu, nên sau khi bấm "Xem thêm trao đổi trước đó" khung có thể nhảy xuống cuối. Ở kênh dự án thì `ProjectChatView` có xử lý giữ vị trí cuộn và chỉ tự cuộn khi người xem đang ở gần cuối.
- **Hợp nhất và sắp xếp ở trình duyệt:** các trang được gộp phẳng, loại tin trùng theo `id`, sắp xếp tăng dần theo `sentAt`. Tin có `sentAt` rỗng hoặc trước năm 2000 được coi là "bây giờ".
- **Xem lịch sử không ghi log, không thông báo và không đánh dấu đã đọc:** module chat không có khái niệm đã đọc.
- **Bảng/entity liên quan:** đọc bảng "project", "task", "chat_message" (entity `ChatMessage`), "chat_mention", "file_attachment" và "user"; không ghi bảng nào.

---

**Bảng 14: Đặc tả chức năng "Tìm kiếm tin nhắn"**

| [14] | Tìm kiếm tin nhắn (Search messages) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor bấm biểu tượng kính lúp ở thanh tiêu đề kênh chat của dự án rồi nhập từ khoá. |
| **Description** | Use case này cho phép actor tìm nhanh một tin nhắn trong kênh chat của dự án bằng từ khoá. Đây là phần mở rộng của use case Xem lịch sử trao đổi: danh sách tin đang hiển thị được lọc lại theo từ khoá, không phân biệt chữ hoa chữ thường. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án.<br>- Actor đang mở kênh chat của dự án (đã tải ít nhất một trang lịch sử). |
| **Post-Conditions** | - Danh sách chỉ còn các tin có nội dung chứa từ khoá.<br>- Khi actor đóng ô tìm kiếm, từ khoá bị xoá và danh sách trở lại đầy đủ.<br>- Việc tìm kiếm không thay đổi dữ liệu nào. |
| **Main Flow** | 1. Actor bấm biểu tượng tìm kiếm ở tiêu đề kênh chat.<br>2. Hệ thống hiện ô nhập "Tìm tin..." và đặt con trỏ vào ô.<br>3. Actor nhập từ khoá.<br>4. Hệ thống bỏ khoảng trắng đầu cuối của từ khoá và lọc các tin đã tải có nội dung chứa từ khoá (không phân biệt hoa thường).<br>5. Hệ thống hiển thị các tin khớp theo thứ tự thời gian; mỗi lần actor gõ, danh sách được lọc lại.<br>6. Actor bấm nút đóng ô tìm kiếm.<br>7. Hệ thống xoá từ khoá và hiển thị lại toàn bộ danh sách tin. |
| **Alternate Flow** | + 4.1. Nếu từ khoá rỗng hoặc chỉ gồm khoảng trắng, hệ thống hiển thị toàn bộ tin, không lọc. |
| **Exception Flow** | + 5.1. Nếu không có tin nào khớp, hệ thống hiện "Chưa có tin nhắn nào" cùng lời mời bắt đầu cuộc thảo luận, thay vì thông báo không tìm thấy. |

**Hình 14: Lược đồ tuần tự "Tìm kiếm tin nhắn"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.2.7".

### Giải thích code

**Điểm đáng chú ý (lệch giữa giao diện và backend):**
- **Giao diện không gọi API tìm kiếm.** `ProjectChatView` (`tntask-frontend/src/features/chat/components/ProjectChatView.tsx`) lọc ngay trên trình duyệt bằng `messages.filter(m => m.content.toLowerCase().includes(từ khoá))` trên các tin đã tải. Hàm `chatApi.searchMessages` có định nghĩa nhưng không nơi nào gọi. Vì vậy bảng này mô tả hành vi thật của giao diện, không có lời gọi mạng nào khi tìm.
- **Hệ quả:** chỉ tìm được trong các tin đã tải (mỗi trang 30 tin, tải thêm khi cuộn lên). Tin cũ chưa tải sẽ không ra kết quả cho đến khi actor cuộn lên tải thêm. Tin phản hồi (thread) không nằm trong danh sách nên không được tìm. Tab "Thảo luận" của task (`TaskDiscussionTab`) không có ô tìm kiếm.
- **Không báo "không tìm thấy":** kết quả rỗng dùng chung màn hình trống "Chưa có tin nhắn nào", dễ hiểu nhầm là kênh chưa có tin.
- **Backend có sẵn nhưng chưa được dùng (SRS FR-CHAT-06 / #33):** `GET /projects/{projectId}/messages/search?keyword=&taskId=&limit=` (`ChatController.searchMessages` gọi `ChatServiceImpl.searchMessages`). Quyền: dự án truy cập được và actor là thành viên (404 hoặc 403 như xem lịch sử); nếu có `taskId` thì task phải còn tồn tại (404 "Không tìm thấy Task") và thuộc dự án (400 "Task không thuộc Dự án này"). Khớp `LIKE %từ khoá%` không phân biệt hoa thường, ký tự `%`, `_`, `!` được escape với `ESCAPE '!'`. Không có `taskId` thì chỉ tìm tin kênh dự án (`task IS NULL`, gồm cả phản hồi thread); `limit` bị giới hạn 1..50 (mặc định 20), sắp xếp mới đến cũ, không phân trang. Tham số `keyword` bắt buộc nhưng không kiểm tra rỗng: từ khoá rỗng sẽ trả về mọi tin (tối đa `limit`). Nếu sau này giao diện chuyển sang gọi API này thì bảng và sơ đồ cần đổi theo.
- **Không ghi log, không thông báo, không sửa dữ liệu.**

---

**Bảng 15: Đặc tả chức năng "Xem trước / tải tệp đính kèm"**

| [15] | Xem trước / tải tệp đính kèm (Preview and download attachment) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor bấm vào tên hoặc biểu tượng của một tệp đính kèm để xem, bấm nút tải về, hoặc bấm vào ảnh thu nhỏ để phóng to, trong một tin nhắn của kênh chat hoặc thảo luận task. |
| **Description** | Use case này cho phép actor mở xem hoặc tải về tệp đính kèm của tin nhắn. Hệ thống kiểm tra actor là thành viên dự án trước khi trả tệp, nên tệp lưu riêng tư vẫn mở được. Chỉ ảnh, PDF và văn bản thuần được mở xem trực tiếp, các loại khác luôn tải về. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án chứa tin nhắn (chủ workspace được tính).<br>- Tin nhắn đã gửi và có tệp đính kèm.<br>- Dự án và workspace chưa bị xoá; dự án đang bị tạm đình chỉ hoặc đã lưu trữ vẫn xem và tải được. |
| **Post-Conditions** | - Tệp được mở ở tab mới, hoặc phóng to trong khung xem ảnh, hoặc được lưu về máy actor.<br>- Việc xem và tải không thay đổi dữ liệu nào. |
| **Main Flow** | 1. Actor thấy tệp đính kèm dưới tin nhắn: biểu tượng hoặc ảnh thu nhỏ, tên tệp và dung lượng.<br>2. Actor bấm tên tệp để xem, hoặc bấm nút tải về.<br>3. Hệ thống kiểm tra actor đã đăng nhập và tìm tệp đính kèm.<br>4. Hệ thống kiểm tra dự án chứa tệp còn truy cập được và actor là thành viên.<br>5. Hệ thống kiểm tra vị trí lưu tệp là đáng tin cậy rồi đọc nội dung tệp.<br>6. Hệ thống xác định cách mở theo đuôi tên tệp: ảnh (png, jpg, jpeg, gif, webp), pdf, txt được xem trực tiếp, các loại khác luôn tải về.<br>7. Hệ thống trả tệp về trình duyệt kèm các thiết lập bảo mật.<br>8. Trình duyệt mở tệp ở tab mới nếu là xem, hoặc lưu tệp về máy nếu là tải. |
| **Alternate Flow** | + 2.1. Nếu tệp là ảnh, khi actor bấm ảnh thu nhỏ hoặc tên tệp, hệ thống mở khung phóng to ảnh toàn màn hình (các bước 3 đến 8 không chạy); actor bấm "Tải ảnh gốc" để tải về, hoặc bấm ra ngoài / "Đóng" để đóng khung.<br>+ 2.2. Nếu tệp vừa chọn và chưa gửi (đang ở ô nhập tin), actor chỉ xem được tệp trên máy mình, chưa có nút tải về và có thể gỡ tệp. |
| **Exception Flow** | + 3.1. Nếu phiên đăng nhập thiếu hoặc hết hạn, hệ thống từ chối.<br>+ 3.2. Nếu không có tệp đính kèm, hoặc tin nhắn và task chứa tệp không còn, hệ thống báo "Không tìm thấy tệp đính kèm".<br>+ 4.1. Nếu dự án hoặc workspace chứa tệp đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.2. Nếu actor không phải thành viên dự án, hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 5.1. Nếu vị trí lưu tệp không đáng tin cậy, hệ thống báo "Đường dẫn tệp không hợp lệ".<br>+ 5.2. Nếu tệp không còn trên máy chủ, hệ thống báo "Tệp không tồn tại trên hệ thống".<br>+ 5.3. Nếu đọc tệp hoặc tải từ Cloudinary thất bại, hệ thống báo "Không thể tải nội dung tệp" hoặc "Lỗi khi đọc tệp tin từ hệ thống".<br>+ 5.4. Với các lỗi trên, tab mới hoặc lần tải chỉ hiện phản hồi lỗi thô của máy chủ, giao diện chat không có thông báo riêng. |

**Hình 15: Lược đồ tuần tự "Xem trước / tải tệp đính kèm"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.2.8".

### Giải thích code

**Điểm đáng chú ý:**
- **Luồng:** `FileAttachmentPreview` (`tntask-frontend/src/features/chat/components/FileAttachmentPreview.tsx`) tạo liên kết `/api/v1/chat/attachments/{id}/download?inline=&token=`; backend `ChatController.downloadAttachment` gọi `ChatServiceImpl.getAttachment` (kiểm tra quyền) rồi `downloadAttachment` (`CloudinaryServiceImpl.downloadFile`). Đây là endpoint duy nhất nhận token qua `?token=` (`JwtAuthenticationFilter`), vì trình duyệt mở liên kết và thẻ `<a>` không gắn được header Authorization. Hệ quả: token nằm trong URL, có thể lọt vào lịch sử trình duyệt hoặc log máy chủ.
- **Ảnh không đi qua backend khi xem trước:** ảnh thu nhỏ và khung phóng to dùng thẳng `fileUrl` (URL Cloudinary hoặc `/uploads/...`) trong thẻ `<img>`, nên bước kiểm tra thành viên chỉ áp dụng khi xem tệp không phải ảnh và khi tải. Ai có sẵn URL ảnh vẫn xem được ảnh nếu Cloudinary cho phép truy cập công khai (suy từ mã, chưa kiểm chứng cấu hình Cloudinary thật). Nhận diện "ảnh" ở giao diện theo `fileType` hoặc đuôi (gồm cả svg), khác với danh sách xem trực tiếp ở backend.
- **Chỉ một số loại xem trực tiếp (#114):** `SafeFileTypes.inlineMediaType` chỉ cho png, jpg, jpeg, gif, webp, pdf, txt; loại khác (kể cả html, svg, docx) bị ép thành `application/octet-stream` và tải về dù `inline=true`. `Content-Type` do server quyết theo đuôi tên tệp, không theo `fileType` client khai. Header có `X-Content-Type-Options: nosniff` và CSP (`script-src 'none'` khi xem, `sandbox; default-src 'none'` khi tải). Tên tệp được mã hoá theo `filename*=UTF-8''` để giữ tiếng Việt.
- **Đọc cả tệp vào bộ nhớ:** backend trả `byte[]` nên tệp (tối đa 25 MB lúc upload) được nạp toàn bộ vào bộ nhớ rồi mới gửi, không stream từng phần. `downloadFile` kiểm tra lại `isTrustedFileUrl` (chặn path traversal và SSRF, #25), nên dòng cũ trong DB có URL lạ cũng bị 400.
- **Quyền:** `getAttachment` coi tệp là không tồn tại (404) khi không xác định được dự án còn sống. Nhánh tệp thuộc task (`attachment.getTask()`) tồn tại trong code nhưng chat không tạo tệp loại này. Việc đọc không bị chặn bởi dự án bị đình chỉ hoặc lưu trữ. Không ghi activity log, không thông báo.
- **Khâu kiểm tra lặp:** controller gọi `getAttachment` rồi `downloadAttachment` lại gọi `getAttachment`, nên kiểm tra quyền và truy vấn tệp chạy hai lần mỗi lần tải (không sai kết quả).
- **Lỗi không hiện trong giao diện:** tệp mở ở tab mới hoặc qua thẻ `<a download>`, nên lỗi 401/403/404/500 chỉ hiện ở tab đó dưới dạng JSON hoặc tệp tải hỏng, không có thông báo trong ứng dụng.
- **Bảng liên quan:** đọc "file_attachment", "chat_message", "project", "task"; không ghi bảng nào.
