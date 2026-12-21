# Báo cáo đặc tả chức năng: Module Kanban (kanban)

---

**Bảng 68: Đặc tả chức năng "Xem bảng Kanban"**

| [68] | Xem bảng Kanban (View Kanban board) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Kanban" của dự án (hoặc trang Kanban ở không gian làm việc, rồi chọn dự án). |
| **Description** | Use case này cho phép thành viên dự án xem các công việc của dự án dưới dạng bảng nhiều cột theo trạng thái, lọc và sắp xếp thẻ, và thấy thay đổi của người khác ngay mà không cần tải lại. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị năm cột trạng thái (Cần làm, Đang làm, Đang duyệt, Hoàn thành, Bị chặn), mỗi thẻ là một công việc khớp bộ lọc.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở tab "Kanban"; giao diện gửi đồng thời yêu cầu lấy danh sách Sprint (cho ô lọc) và danh sách công việc của dự án kèm bộ lọc hiện tại (mặc định không lọc), đồng thời đăng ký nhận sự kiện công việc của dự án.<br>2. Hệ thống tìm dự án (chưa xoá) và kiểm tra actor là thành viên của dự án.<br>3. Hệ thống lấy các công việc chưa xoá của dự án, kèm người thực hiện, số công việc con (xong trên tổng), số phụ thuộc, tên Sprint, cờ quá hạn và cờ cần phân công lại (như bảng 47).<br>4. Giao diện xếp mỗi công việc vào cột theo trạng thái và hiển thị thẻ: tiêu đề, mức ưu tiên, nhãn "Cần gán lại" (nếu có), tiến độ công việc con, hạn chót, người thực hiện. Cột trống hiện gợi ý "Thả công việc vào đây".<br>5. Actor có thể đổi bộ lọc (Sprint hoặc Backlog, mức ưu tiên, người thực hiện, từ khoá tiêu đề), cách sắp xếp trong cột (mặc định mới nhất, hạn chót gần nhất, mức ưu tiên cao nhất), thu gọn hoặc mở rộng từng cột, hoặc nhấn nút làm mới. Đổi bộ lọc thì giao diện tải lại danh sách; đổi cách sắp xếp thì chỉ xếp lại trên giao diện.<br>6. Khi người khác tạo, sửa, đổi trạng thái, đổi người thực hiện hoặc xoá công việc, giao diện nhận sự kiện thời gian thực và tự thêm, đổi cột, cập nhật hoặc bỏ thẻ cho khớp bộ lọc; nếu người khác đổi trạng thái thì hiện thông báo ngắn trong 6 giây "công việc đã chuyển sang <trạng thái>".<br>7. Actor nhấn vào một thẻ để mở chi tiết công việc (xem bảng 48); nhấn "Tạo công việc" để tạo công việc mới (xem bảng 46, nếu dự án chưa lưu trữ). |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 2.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 2.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 1.1. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện hiện khung lỗi với nội dung lỗi hoặc "Không thể tải dữ liệu bảng Kanban".<br>+ 6.1. Nếu sự kiện thời gian thực không kèm dữ liệu công việc, giao diện tải lại toàn bộ danh sách. |

**Hình 68: Lược đồ tuần tự "Xem bảng Kanban"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.10.1. Xem bảng Kanban".

### Giải thích code

**Điểm đáng chú ý:**
- **Kanban không có API riêng:** bảng dùng lại `GET /projects/{projectId}/tasks` (`TaskService.getProjectTasks`, xem bảng 47) và `GET /projects/{projectId}/sprints`; "cột" chỉ là cách `KanbanBoardView` nhóm kết quả theo `status`. Công việc có trạng thái lạ rơi vào cột "Cần làm".
- **Lọc ở máy chủ, sắp xếp ở giao diện:** bộ lọc đi lên API (nên đổi bộ lọc là một lần gọi API mới); sắp xếp `deadline`/`priority` chỉ chạy trong `columnsData` (`useMemo`). Ô tìm gọi lại API ở **mỗi lần gõ** (`searchQuery` nằm trong mảng phụ thuộc, không có độ trễ chờ).
- **Đồng bộ thời gian thực (FR-KANBAN-03, #23):** `useTaskWebSocket` nghe `/topic/projects/{projectId}/tasks`; `applyTaskEvent` áp bộ lọc đang chọn cho từng sự kiện (khớp thì thêm/cập nhật, không khớp thì gỡ). `useTaskWebSocket` đọc token thẳng từ bộ nhớ trình duyệt, nên khi token hết hạn lúc kết nối lại thì ngừng cập nhật mà không báo (#131).
- **Thông báo đồng bộ chỉ cho `STATUS_UPDATED` của người khác:** sự kiện tạo, xoá hay đổi người thực hiện đổi thẻ âm thầm.
- **Nhãn trạng thái giao diện khác backend:** cột hiện "Đang duyệt" và "Bị chặn" (`task:status.*`), còn thông báo lỗi backend dùng "Chờ duyệt" và "Bị chặn" (`statusLabelVi`).
- **Chữ viết cứng (#130):** `KanbanBoardView.tsx` còn 3 chuỗi dự phòng tiếng Việt cho nhãn ưu tiên và ngày chọn `vi-VN`/`en-US` tại chỗ.
- **Trang Kanban ở không gian làm việc** (`WorkspaceKanbanPage`) chỉ là lớp bọc: chọn một dự án ACTIVE (nhớ lựa chọn lần trước trong `localStorage`) rồi dựng đúng `KanbanBoardView`.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "task", "task_assignee", "subtask", "task_dependency", "sprint", "project_member".

---

**Bảng 69: Đặc tả chức năng "Kéo thả đổi trạng thái Task"**

| [69] | Kéo thả đổi trạng thái Task (Drag and drop task status) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor kéo một thẻ công việc từ cột này thả sang cột khác trên bảng Kanban. |
| **Description** | Use case này cho phép Trưởng dự án, Chủ sở hữu hoặc người thực hiện đổi trạng thái công việc bằng cách kéo thẻ sang cột trạng thái khác. Giao diện chuyển thẻ ngay, nếu lỗi thì trả thẻ về cột cũ. |
| **Pre-Conditions** | - Actor đã đăng nhập, đang xem bảng Kanban và là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian).<br>- Actor là Trưởng dự án, Chủ sở hữu hoặc người thực hiện của công việc đó; dự án chưa lưu trữ và không bị tạm đình chỉ. |
| **Post-Conditions** | - Công việc ở trạng thái của cột đích; thẻ nằm ở cột đó với mọi thành viên đang mở bảng.<br>- Các người thực hiện khác actor nhận thông báo "đã cập nhật trạng thái công việc"; hệ thống ghi nhật ký hoạt động "Chuyển trạng thái".<br>- Nếu có cảnh báo mềm (phụ thuộc hoặc công việc con chưa xong), giao diện hiện cảnh báo cho actor. |
| **Main Flow** | 1. Actor nhấn giữ một thẻ; chỉ thẻ mà actor được phép kéo mới bắt đầu kéo được (Trưởng dự án và Chủ sở hữu kéo được mọi thẻ, thành viên thường chỉ kéo thẻ mình là người thực hiện; dự án đã lưu trữ thì không kéo được).<br>2. Actor kéo thẻ qua một cột (cột được tô sáng) rồi thả.<br>3. Giao diện kiểm tra thẻ chuyển sang cột khác, actor có quyền kéo và bước chuyển nằm trong quy trình trạng thái (như bảng 50).<br>4. Giao diện chuyển thẻ sang cột đích ngay (cập nhật lạc quan) và gửi yêu cầu đổi trạng thái.<br>5. Hệ thống thực hiện đổi trạng thái đúng như bảng 50: tìm công việc và dự án, kiểm tra tạm đình chỉ và lưu trữ, kiểm tra actor là thành viên rồi là Trưởng dự án hoặc người thực hiện, kiểm tra bước chuyển hợp lệ, đưa ra cảnh báo mềm, lưu trạng thái, gửi thông báo, phát sự kiện thời gian thực và ghi nhật ký hoạt động.<br>6. Hệ thống trả về chi tiết công việc kèm cảnh báo (nếu có); giao diện giữ thẻ ở cột đích và hiện cảnh báo trong thông báo nổi nếu có.<br>7. Các thành viên khác đang mở bảng nhận sự kiện thời gian thực, thẻ tự chuyển cột và hiện thông báo "công việc đã chuyển sang <trạng thái>". |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 1.1. Nếu actor không có quyền kéo thẻ (thành viên thường kéo thẻ của người khác, hoặc dự án đã lưu trữ), thẻ không kéo được; nếu vẫn thả thì giao diện báo "Bạn không có quyền chuyển trạng thái công việc này (chỉ Trưởng dự án hoặc người được phân công)".<br>+ 3.1. Nếu bước chuyển không nằm trong quy trình trạng thái, giao diện báo "Không thể chuyển từ <A> sang <B> theo quy trình trạng thái", thẻ giữ nguyên cột cũ và không gửi yêu cầu.<br>+ 5.1. Nếu hệ thống từ chối (không tìm thấy công việc hoặc dự án, dự án tạm đình chỉ hoặc đã lưu trữ, actor không phải thành viên hay không phải Trưởng dự án/người thực hiện, bước chuyển không hợp lệ), thẻ quay về cột cũ và giao diện hiện thông báo lỗi nổi với đúng nội dung lỗi ở bảng 50, hoặc "Không thể chuyển trạng thái công việc". |

**Hình 69: Lược đồ tuần tự "Kéo thả đổi trạng thái Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.10.2. Kéo thả đổi trạng thái Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Không có endpoint riêng:** kéo thả gọi `PATCH /tasks/{taskId}/status` (`taskApi.updateTaskStatus`), cùng `TaskService.updateTaskStatus` với nút trạng thái trong chi tiết; mọi kiểm tra, cảnh báo mềm (BR-TASK-03/04), thông báo, nhật ký và sự kiện thời gian thực xem bảng 50.
- **Kiểm tra quyền ở hai nơi:** `canDrag` ở giao diện (Trưởng dự án mọi thẻ; thành viên thường chỉ thẻ có mình trong `assignees`; không kéo khi `isArchived`, gộp cả tạm đình chỉ) và `updateTaskStatus` ở backend (403 nếu không phải Trưởng dự án/người thực hiện).
- **Máy trạng thái chạy ở giao diện trước (#65):** `canTransition` (`shared/utils/taskStatusTransitions.ts`, sao từ `ALLOWED_STATUS_TRANSITIONS` của backend) chặn bước không hợp lệ **trước** khi đổi thẻ, nên không có chuyện đổi rồi bật lại. Hai bảng chuyển phải sửa đồng thời.
- **Cập nhật lạc quan và hoàn tác:** `handleDropOnColumn` đổi `status` của thẻ trong state ngay, rồi gọi API; lỗi thì đặt lại `previousStatus`. Sự kiện WebSocket của chính actor cũng về và ghi đè thẻ bằng dữ liệu máy chủ; thông báo "đã chuyển sang" chỉ hiện với người khác (`updatedByUserId !== currentUserId`).
- **Không kéo để đổi thứ tự trong cột:** thả vào cùng cột thì bỏ qua; thứ tự trong cột chỉ do cách sắp xếp đang chọn.
- **Kéo vào cột "Hoàn thành" khi còn công việc con chưa xong** vẫn thành công, chỉ kèm cảnh báo mềm; kéo vào "Đang làm" khi còn phụ thuộc chưa xong cũng vậy.
- **Giao diện lỗi:** thông báo nổi tự tắt sau 6 giây; chữ dự phòng "Không thể chuyển trạng thái công việc" dùng khoá `common:errorOccurred` (#126, #130).
- **Side effect:** như bảng 50: thông báo `TASK_STATUS_CHANGED`, nhật ký `TASK_STATUS_CHANGED`, WebSocket `STATUS_UPDATED` (chưa chờ commit, #113). **Bảng liên quan:** ghi "task", "notification", "activity_log"; đọc "task_assignee", "task_dependency", "subtask".

---
