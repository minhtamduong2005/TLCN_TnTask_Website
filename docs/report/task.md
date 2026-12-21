# Báo cáo đặc tả chức năng: Module Công việc (task)

---

**Bảng 46: Đặc tả chức năng "Tạo Task"**

| [46] | Tạo Task (Create task) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor nhấn "Tạo công việc" ở tab "Công việc" của dự án (cũng có ở lịch và khi tạo nhanh từ trang chủ). |
| **Description** | Use case này cho phép thành viên dự án tạo một công việc mới (tiêu đề, mô tả, Sprint hoặc Backlog, mức ưu tiên, hạn chót, nhãn, người thực hiện). Công việc luôn bắt đầu ở trạng thái "Cần làm". |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ.<br>- Nếu chọn Sprint: Sprint thuộc dự án này và chưa kết thúc. |
| **Post-Conditions** | - Công việc mới được lưu với trạng thái "Cần làm"; nằm trong Sprint đã chọn hoặc ở Backlog nếu không chọn Sprint.<br>- Mỗi người thực hiện được chọn trở thành người thực hiện của công việc; những người khác actor nhận thông báo "đã giao việc cho bạn".<br>- Hệ thống ghi nhật ký hoạt động "Tạo công việc" và phát sự kiện thời gian thực để danh sách và Kanban của các thành viên đang mở tự thêm công việc.<br>- Giao diện đóng hộp thoại và công việc xuất hiện trong danh sách. |
| **Main Flow** | 1. Actor mở hộp thoại "Tạo công việc". Với thành viên thường, ô người thực hiện mặc định chọn chính mình và không chọn được người khác; Trưởng dự án và Chủ sở hữu chọn tuỳ ý.<br>2. Actor nhập tiêu đề (bắt buộc), mô tả, Sprint (mặc định là Backlog, chỉ liệt kê Sprint chưa kết thúc), mức ưu tiên (mặc định "Trung bình"), hạn chót, nhãn, người thực hiện rồi nhấn tạo.<br>3. Giao diện gửi yêu cầu tạo công việc.<br>4. Hệ thống kiểm tra dữ liệu:<br>- Tiêu đề không trống, tối đa 255 ký tự.<br>- Mô tả tối đa 10000 ký tự, nhãn tối đa 100 ký tự.<br>- Tối đa 50 người thực hiện.<br>5. Hệ thống tìm dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là thành viên của dự án.<br>6. Nếu có chọn Sprint, hệ thống kiểm tra Sprint thuộc dự án và chưa kết thúc; kiểm tra mức ưu tiên hợp lệ (Thấp, Trung bình, Cao, Khẩn cấp).<br>7. Hệ thống lưu công việc (bỏ khoảng trắng đầu và cuối của tiêu đề, mô tả, nhãn) với trạng thái "Cần làm".<br>8. Với mỗi người thực hiện được chọn, hệ thống:<br>- Kiểm tra người đó là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian) và tài khoản không bị khoá.<br>- Nếu actor là thành viên thường thì chỉ cho phép tự giao cho chính mình.<br>- Lưu phân công và gửi thông báo "đã giao việc cho bạn" nếu người đó không phải actor.<br>9. Hệ thống ghi nhật ký hoạt động, trả về chi tiết công việc và phát sự kiện thời gian thực "tạo công việc".<br>10. Giao diện thêm công việc vào danh sách và đóng hộp thoại. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 2.1. Nếu actor để trống tiêu đề, hộp thoại báo "Tiêu đề công việc không được để trống" và không gửi yêu cầu.<br>+ 4.1. Nếu dữ liệu không hợp lệ (tiêu đề trống hoặc quá dài, mô tả, nhãn quá dài, quá 50 người thực hiện), hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 5.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 5.2. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 5.3. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 5.4. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 6.1. Nếu Sprint không thuộc dự án, hệ thống báo "Sprint không tồn tại trong dự án này"; nếu Sprint đã kết thúc, báo "Không thể thêm công việc vào Sprint đã hoàn thành".<br>+ 6.2. Nếu mức ưu tiên không hợp lệ, hệ thống báo "Mức độ ưu tiên chỉ có thể là LOW, MEDIUM, HIGH hoặc URGENT".<br>+ 8.1. Nếu người thực hiện không phải thành viên hoạt động của dự án, hệ thống báo "Người dùng không phải thành viên hoạt động trong dự án này"; nếu tài khoản bị khoá, báo "Không thể giao việc cho tài khoản đã bị khóa".<br>+ 8.2. Nếu actor là thành viên thường mà giao việc cho người khác, hệ thống báo "Chỉ Trưởng dự án mới có quyền phân công công việc cho thành viên khác".<br>+ 8.3. Khi có lỗi ở bước 6 đến 8, toàn bộ việc tạo bị huỷ, không có công việc nào được lưu.<br>+ 10.1. Nếu có lỗi khi tạo, hộp thoại hiện khung báo lỗi với nội dung lỗi hoặc "Không thể tạo công việc"; nội dung đã nhập được giữ lại. |

**Hình 46: Lược đồ tuần tự "Tạo Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.1. Tạo Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Nhiều nơi cùng gọi một hàm tạo:** `TaskController.createTask` → `TaskService.createTask` còn là điểm vào của "tạo nhanh" ở tab Sprint (`POST /projects/{id}/tasks/quick` → `SprintService.quickCreateTask`, ô thêm nhanh ở thẻ Sprint và ở Backlog; không phải use case riêng), "tạo nhanh" ở trang chủ (`WorkspaceQuickCreateTaskModal`) và "chuyển gợi ý AI thành task" (`convert-to-task`); bảng này mô tả hộp thoại `CreateTaskModal` ở tab Công việc.
- **Phân quyền BR-TASK-01/02:** thành viên nào của dự án cũng tạo được; chỉ Trưởng dự án (và Chủ sở hữu, tính như Trưởng dự án) giao cho người khác. `CreateTaskModal` khoá ô chọn người khác với thành viên thường, nhưng backend vẫn kiểm tra (403) nếu gọi thẳng API.
- **`assigneeIds` nhận ba loại id** (`findActiveProjectUser`): id người dùng, id dòng `project_member` hoặc id Chủ sở hữu không gian chưa có dòng thành viên. Tài khoản `LOCKED` bị chặn (#46).
- **Thứ tự kiểm tra lệch thường lệ (#116):** `createTask` (và 10 thao tác ghi khác của `TaskService`) gọi `requireWritable` **trước** `requireProjectMember`, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403 (lộ trạng thái dự án).
- **Sự kiện thời gian thực chưa chờ commit (#113):** `broadcastTaskEvent` gửi bằng `convertAndSend` trần ngay trong giao dịch (không qua `AfterCommit.run`), nên nếu giao dịch sau đó rollback, người xem vẫn có thể nhận sự kiện của công việc không tồn tại.
- **Không lưu người tạo:** `Task` không có cột người tạo/báo cáo; người tạo chỉ có ở nhật ký hoạt động.
- **Giao diện:** nút tạo bị ẩn khi dự án đã lưu trữ hoặc tạm đình chỉ (`isArchived` đã gộp hai trạng thái). Lỗi hiển thị là chuỗi viết cứng "Không thể tạo công việc" (#130 về i18n của feature `task`).
- **Side effect:** thông báo `TASK_ASSIGNED` (trong giao dịch, bọc `try/catch`), nhật ký `TASK_CREATED` (sau commit), WebSocket `TASK_CREATED` tới `/topic/projects/{projectId}/tasks`. **Bảng liên quan:** ghi "task", "task_assignee", "notification", "activity_log"; đọc "project", "sprint", "project_member", "user".

---

**Bảng 47: Đặc tả chức năng "Xem danh sách Task"**

| [47] | Xem danh sách Task (View tasks) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Công việc" của dự án. |
| **Description** | Use case này cho phép thành viên dự án xem danh sách công việc của dự án; danh sách tự cập nhật khi người khác thay đổi công việc. Việc tìm kiếm và lọc danh sách được mô tả riêng ở bảng 54. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị các công việc của dự án, mới tạo xếp trước, cùng các thẻ thống kê.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở tab "Công việc"; giao diện gửi đồng thời yêu cầu lấy danh sách Sprint (cho ô lọc) và danh sách công việc của dự án.<br>2. Hệ thống tìm dự án (chưa xoá) và kiểm tra actor là thành viên của dự án.<br>3. Hệ thống lấy các công việc chưa xoá của dự án, mới tạo xếp trước.<br>4. Với mỗi công việc, hệ thống ghép thêm người thực hiện còn hoạt động trong dự án, số công việc con (xong trên tổng), số phụ thuộc, tên Sprint, cờ quá hạn (quá hạn chót mà chưa xong) và cờ cần phân công lại.<br>5. Giao diện hiển thị bảng công việc (tiêu đề, trạng thái, mức ưu tiên, hạn chót, người thực hiện, Sprint) và các thẻ thống kê (tổng số, đang làm, đã xong, quá hạn, cần phân công lại).<br>6. Khi người khác tạo, sửa, đổi trạng thái hoặc xoá công việc, giao diện nhận sự kiện thời gian thực và tự thêm, cập nhật hoặc bỏ công việc; nếu người khác đổi trạng thái thì hiện thông báo ngắn trong 6 giây.<br>7. Actor nhấn một dòng để mở chi tiết công việc. |
| **Alternate Flow** | + 5.1. Nếu dự án chưa có công việc nào, giao diện hiện "Không tìm thấy công việc nào phù hợp với bộ lọc"; người có quyền tạo (khi dự án chưa lưu trữ) thấy thêm nút tạo công việc. |
| **Exception Flow** | + 2.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 2.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 5.2. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện hiện nội dung lỗi hoặc "Không thể tải danh sách công việc". |

**Hình 47: Lược đồ tuần tự "Xem danh sách Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.2. Xem danh sách Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Mọi thành viên thấy mọi công việc của dự án,** không phân biệt có phải người thực hiện hay không (chỉ cần `requireProjectMember`). Công việc đã xoá mềm bị lọc bằng `deletedAt IS NULL`.
- **Tìm kiếm và lọc** dùng chung endpoint này, xem bảng 54.
- **Thẻ thống kê tính trên danh sách đang hiển thị,** không phải trên cả dự án (số tổng ở dự án có ở bảng 41).
- **Người thực hiện hiển thị đã lọc:** `toTaskResponses` ẩn người không còn là thành viên hoạt động, trừ công việc đã hoàn thành (giữ lịch sử). Danh sách dùng số truy vấn cố định cho cả danh sách (#24).
- **Thời gian thực:** `useTaskWebSocket` là client STOMP viết tay trên `/api/v1/ws-raw`, tự kết nối lại; không làm mới token khi kết nối lại (#131). Mỗi sự kiện được áp qua `applyTaskEvent`.
- **Dùng chung với Kanban và lịch:** cùng endpoint nhưng hiển thị khác (xem phân hệ Subtask và Kanban).
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "task", "task_assignee", "subtask", "task_dependency", "sprint", "project_member".

---

**Bảng 48: Đặc tả chức năng "Xem chi tiết Task"**

| [48] | Xem chi tiết Task (View task detail) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor nhấn vào một công việc ở danh sách, Kanban hoặc lịch. |
| **Description** | Use case này cho phép thành viên dự án xem đầy đủ thông tin một công việc: tiêu đề, mô tả, trạng thái, mức ưu tiên, hạn chót, nhãn, Sprint, người thực hiện, công việc con và các phụ thuộc. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Công việc, dự án và không gian chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiện hộp thoại chi tiết công việc; các nút sửa, đổi trạng thái, giao việc, xoá, thêm phụ thuộc chỉ hiện đúng với quyền của actor.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor nhấn vào một công việc; giao diện mở hộp thoại và gửi yêu cầu lấy chi tiết công việc.<br>2. Hệ thống tìm công việc chưa xoá, tìm dự án chứa nó và kiểm tra actor là thành viên của dự án.<br>3. Hệ thống trả về:<br>- Thông tin công việc (tiêu đề, mô tả, trạng thái, mức ưu tiên, hạn chót, nhãn, Sprint, cờ quá hạn, cờ cần phân công lại).<br>- Người thực hiện còn hoạt động trong dự án (với công việc đã hoàn thành thì gồm cả người đã rời dự án).<br>- Danh sách công việc con và công việc mà công việc này phụ thuộc vào (kèm trạng thái của chúng), cùng các công việc đang phụ thuộc vào công việc này.<br>4. Giao diện hiển thị hộp thoại chi tiết. Người thực hiện của công việc và Trưởng dự án thấy nút sửa và các nút trạng thái; chỉ Trưởng dự án thấy nút giao việc, xoá và thêm phụ thuộc; mọi nút ghi bị ẩn hoặc làm mờ khi dự án đã lưu trữ hoặc tạm đình chỉ. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 2.1. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 2.2. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 2.3. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 4.1. Nếu có lỗi khi tải, hộp thoại hiện nội dung lỗi hoặc "Không thể tải chi tiết công việc". |

**Hình 48: Lược đồ tuần tự "Xem chi tiết Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.3. Xem chi tiết Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Hiển thị theo vai trò ở giao diện:** `TaskDetailModal` tự tính `isAssignee` từ danh sách người thực hiện và `canEdit = !isArchived && (isPM || isAssignee)`; thành viên thường không phải người thực hiện chỉ xem. Backend vẫn kiểm tra lại khi ghi.
- **Ô chọn phụ thuộc chỉ liệt kê công việc đang tải ở trang:** `allProjectTasks` được truyền từ danh sách hiện có (`tasks` của `TaskManagementView`/Kanban/lịch), nên khi đang lọc theo Sprint hoặc trạng thái thì chỉ chọn được trong phạm vi đã lọc; mỗi lựa chọn hiện mã trạng thái thô ("IN_PROGRESS").
- **Phần công việc con và các tab "Thảo luận", "Lịch sử"** thuộc phân hệ Subtask/Chat/Activity log, mô tả ở phần riêng.
- **Dự án hoặc không gian bị xoá:** trả 404 "Không tìm thấy Dự án…" dù công việc còn nguyên, vì tra dự án qua `getAccessibleProject`.
- **Side effect:** không có. **Bảng liên quan:** đọc "task", "task_assignee", "subtask", "task_dependency", "sprint", "project_member".

---

**Bảng 49: Đặc tả chức năng "Cập nhật thông tin Task"**

| [49] | Cập nhật thông tin Task (Update task) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Trưởng dự án hoặc người thực hiện của công việc mở chi tiết công việc, nhấn nút sửa, đổi thông tin rồi lưu. |
| **Description** | Use case này cho phép Trưởng dự án và người thực hiện sửa tiêu đề, mô tả, hạn chót, nhãn của công việc. Riêng mức ưu tiên và việc chuyển công việc giữa các Sprint hoặc về Backlog chỉ Trưởng dự án làm được. |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian) và là Trưởng dự án hoặc người thực hiện của công việc.<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Các trường actor gửi lên được cập nhật (mô tả, hạn chót hoặc nhãn để trống thì được xoá); các trường không gửi giữ nguyên.<br>- Hệ thống ghi nhật ký hoạt động "Cập nhật công việc" và phát sự kiện thời gian thực để các màn hình đang mở tự cập nhật.<br>- Giao diện thoát chế độ sửa và hiển thị thông tin mới. |
| **Main Flow** | 1. Actor mở chi tiết công việc và nhấn nút sửa; form hiện sẵn thông tin hiện tại (ô mức ưu tiên và Sprint chỉ hiện cho Trưởng dự án).<br>2. Actor sửa thông tin và nhấn lưu.<br>3. Giao diện gửi tiêu đề, mô tả, hạn chót, nhãn (để trống thì gửi giá trị rỗng nghĩa là xoá); Trưởng dự án gửi thêm mức ưu tiên và Sprint (để trống nghĩa là về Backlog).<br>4. Hệ thống kiểm tra dữ liệu: tiêu đề tối đa 255 ký tự, mô tả tối đa 10000 ký tự, nhãn tối đa 100 ký tự.<br>5. Hệ thống tìm công việc và dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là thành viên của dự án.<br>6. Hệ thống kiểm tra actor là Trưởng dự án hoặc người thực hiện của công việc.<br>7. Nếu có gửi mức ưu tiên khác mức hiện tại, hệ thống chỉ cho phép Trưởng dự án và kiểm tra giá trị hợp lệ.<br>8. Hệ thống cập nhật tiêu đề (bỏ qua nếu trống), mô tả, hạn chót, nhãn theo các trường được gửi lên.<br>9. Nếu có gửi Sprint khác Sprint hiện tại, hệ thống chỉ cho phép Trưởng dự án, rồi kiểm tra: công việc đã hoàn thành không được rời khỏi Sprint đã kết thúc; Sprint đích thuộc dự án và chưa kết thúc.<br>10. Hệ thống lưu, phát sự kiện thời gian thực, ghi nhật ký hoạt động và trả về chi tiết công việc.<br>11. Giao diện thoát chế độ sửa, hiển thị thông tin mới và tải lại danh sách. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu dữ liệu không hợp lệ (tiêu đề, mô tả hoặc nhãn quá dài), hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 5.1. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 5.2. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 5.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 5.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 5.5. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 6.1. Nếu actor không phải Trưởng dự án cũng không phải người thực hiện, hệ thống báo "Bạn không có quyền chỉnh sửa công việc này (chỉ Trưởng dự án hoặc người thực hiện)".<br>+ 7.1. Nếu người thực hiện đổi mức ưu tiên, hệ thống báo "Chỉ Trưởng dự án mới có quyền thay đổi mức độ ưu tiên (Priority)"; nếu giá trị không hợp lệ, báo "Mức độ ưu tiên chỉ có thể là LOW, MEDIUM, HIGH hoặc URGENT".<br>+ 9.1. Nếu người thực hiện đổi Sprint, hệ thống báo "Chỉ Trưởng dự án mới có quyền di chuyển công việc giữa các Sprint".<br>+ 9.2. Nếu công việc đã hoàn thành đang ở Sprint đã kết thúc, hệ thống báo "Không thể chuyển công việc đã hoàn thành ra khỏi Sprint đã kết thúc".<br>+ 9.3. Nếu Sprint đích không thuộc dự án, hệ thống báo "Sprint không tồn tại trong dự án này"; nếu đã kết thúc, báo "Không thể thêm công việc vào Sprint đã hoàn thành".<br>+ 11.1. Nếu có lỗi khi lưu, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Lỗi khi lưu thông tin"; mọi thay đổi bị huỷ. |

**Hình 49: Lược đồ tuần tự "Cập nhật thông tin Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.4. Cập nhật thông tin Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Tách "Priority" và "Deadline" khỏi use case:** UC_3a cũ vẽ "Thiết lập Priority" và "Thiết lập Deadline" là hai use case extend của "Cập nhật thông tin Task". Code không có endpoint riêng: cả hai đều là trường của `PUT /tasks/{taskId}` (`UpdateTaskRequest`), nên bản diagram mới gộp vào use case này. "Gán/Đổi Assignee" và "Thiết lập Dependency" thì có endpoint và quyền riêng (chỉ Trưởng dự án) nên thành use case độc lập (bảng 51, 52).
- **Ba tầng quyền (BR-TASK-01):** (1) `requireProjectMember` (#17, để dòng người thực hiện còn sót ở task đã hoàn thành không cấp quyền cho người đã bị loại khỏi dự án); (2) Trưởng dự án hoặc người thực hiện; (3) ưu tiên và Sprint chỉ Trưởng dự án. Giao diện chỉ gửi `priority` và `sprintId` khi `isPM`, nên người thực hiện bình thường không gặp lỗi 7.1/9.1 trừ khi gọi thẳng API.
- **Ngữ nghĩa "vắng mặt" và "null" (#18):** `description`, `deadline`, `label`, `sprintId` là `JsonNullable`: không gửi = giữ nguyên, gửi `null` = xoá (`sprintId: null` = về Backlog). `title` và `priority` là chuỗi thường, `null` = giữ nguyên, tiêu đề toàn khoảng trắng cũng bị bỏ qua (không báo lỗi). `TaskDetailModal` luôn gửi `null` tường minh khi ô trống.
- **Quy tắc Sprint (`applySprintChange`):** đích trùng Sprint hiện tại thì bỏ qua; công việc `DONE` không rời Sprint `COMPLETED` (giữ số liệu tiến độ đã chốt), nhưng công việc đã mở lại thì được; đích phải thuộc dự án và chưa `COMPLETED`. Các đường đổi Sprint khác (kéo vào/ra ở Sprint) đi qua `moveTaskToSprint` cùng quy tắc.
- **Lỗi giữa chừng huỷ toàn bộ:** các `setX` chỉ thay đổi thực thể trong bộ nhớ, `save` chạy một lần ở cuối trong một giao dịch, nên lỗi ở bước Sprint không để lại thay đổi nào.
- **Không có kiểm tra hạn chót:** hạn chót có thể ở quá khứ.
- **Side effect:** WebSocket `TASK_UPDATED` (chưa chờ commit, #113), nhật ký `TASK_UPDATED` (sau commit); không gửi thông báo cho người thực hiện khác. **Bảng liên quan:** ghi "task", "activity_log"; đọc "task_assignee", "sprint".

---

**Bảng 50: Đặc tả chức năng "Thay đổi trạng thái Task"**

| [50] | Thay đổi trạng thái Task (Change task status) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Trưởng dự án hoặc người thực hiện nhấn nút trạng thái trong chi tiết công việc; hoặc kéo thẻ sang cột khác trên Kanban; hoặc dùng nút chuyển nhanh ở trang chủ. |
| **Description** | Use case này cho phép Trưởng dự án và người thực hiện chuyển công việc giữa các trạng thái (Cần làm, Đang làm, Chờ duyệt, Hoàn thành, Bị chặn) theo các bước chuyển được phép. Hệ thống có thể đưa ra cảnh báo mềm nhưng không chặn. |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian) và là Trưởng dự án hoặc người thực hiện của công việc.<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Công việc ở trạng thái mới; các người thực hiện khác actor nhận thông báo "đã cập nhật trạng thái công việc".<br>- Hệ thống ghi nhật ký hoạt động "Chuyển trạng thái" và phát sự kiện thời gian thực (kèm cảnh báo mềm nếu có) để Kanban và danh sách của mọi người tự cập nhật.<br>- Nếu có cảnh báo mềm, giao diện hiển thị cảnh báo cho actor. |
| **Main Flow** | 1. Actor nhấn một trạng thái trong chi tiết công việc (các trạng thái không chuyển được từ trạng thái hiện tại bị làm mờ).<br>2. Giao diện gửi trạng thái mới.<br>3. Hệ thống tìm công việc và dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là thành viên của dự án.<br>4. Hệ thống kiểm tra actor là Trưởng dự án hoặc người thực hiện của công việc.<br>5. Hệ thống kiểm tra trạng thái mới hợp lệ và chuyển được từ trạng thái hiện tại:<br>- Cần làm chuyển được sang Đang làm hoặc Bị chặn.<br>- Đang làm chuyển được sang Cần làm, Chờ duyệt hoặc Bị chặn.<br>- Chờ duyệt chuyển được sang Đang làm hoặc Hoàn thành.<br>- Hoàn thành chuyển được sang Đang làm; Bị chặn chuyển được sang Đang làm.<br>- Giữ nguyên trạng thái luôn được phép.<br>6. Hệ thống đưa ra cảnh báo mềm (không chặn):<br>- Chuyển sang Đang làm mà còn công việc phụ thuộc chưa hoàn thành: cảnh báo kèm tên các công việc đó.<br>- Chuyển sang Hoàn thành mà còn công việc con chưa xong: cảnh báo kèm số lượng.<br>7. Hệ thống lưu trạng thái mới.<br>8. Hệ thống gửi thông báo cho các người thực hiện khác actor, phát sự kiện thời gian thực (kèm cảnh báo) và ghi nhật ký hoạt động.<br>9. Hệ thống trả về chi tiết công việc kèm cảnh báo; giao diện cập nhật nút trạng thái, hiện cảnh báo (nếu có) và tải lại danh sách. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 3.2. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 3.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 3.5. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 4.1. Nếu actor không phải Trưởng dự án cũng không phải người thực hiện, hệ thống báo "Bạn không có quyền thay đổi trạng thái công việc này".<br>+ 5.1. Nếu trạng thái không hợp lệ, hệ thống báo "Trạng thái chỉ có thể là TODO, IN_PROGRESS, REVIEW, DONE hoặc BLOCKED".<br>+ 5.2. Nếu bước chuyển không được phép, hệ thống báo "Không thể chuyển công việc từ trạng thái "<A>" sang "<B>"" (tên trạng thái bằng tiếng Việt).<br>+ 9.1. Nếu có lỗi, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Lỗi khi cập nhật trạng thái". |

**Hình 50: Lược đồ tuần tự "Thay đổi trạng thái Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.5. Thay đổi trạng thái Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Máy trạng thái (SRS 3.5.4):** `ALLOWED_STATUS_TRANSITIONS` ở backend được sao sang `shared/utils/taskStatusTransitions.ts` (`canTransition`) để làm mờ nút; hai nơi phải sửa đồng thời. Trạng thái được lưu dạng chuỗi (enum `TaskStatus` có nhưng không dùng), DB có ràng buộc `CHECK`.
- **Cảnh báo mềm không chặn (BR-TASK-03/04):** trả trong `warningMessage` (tiếng Việt), `warningCode` (`DEPENDENCIES_NOT_DONE`, `SUBTASKS_NOT_DONE`) và `warningParams`; giao diện dịch bằng `taskWarningLabel`.
- **Cảnh báo chỉ tới actor và sự kiện thời gian thực,** không lưu: tải lại chi tiết thì không còn cảnh báo.
- **Thông báo in tên trạng thái thô:** nội dung `TASK_STATUS_CHANGED` nối thẳng mã ("chuyển sang trạng thái: IN_PROGRESS"). Người thực hiện khác actor nhận thông báo; Trưởng dự án không phải người thực hiện thì không nhận.
- **Kéo-thả Kanban dùng cùng endpoint** `PATCH /tasks/{taskId}/status`, cập nhật lạc quan rồi hoàn tác khi lỗi (mô tả ở phân hệ Subtask và Kanban).
- **Công việc hoàn thành vẫn mở lại được** (Hoàn thành → Đang làm); khi đó công việc nằm trong Sprint đã kết thúc có thể lên kế hoạch lại (xem bảng 49).
- **Side effect:** thông báo `TASK_STATUS_CHANGED`, WebSocket `STATUS_UPDATED` (chưa chờ commit, #113), nhật ký `TASK_STATUS_CHANGED`. **Bảng liên quan:** ghi "task", "notification", "activity_log"; đọc "task_assignee", "task_dependency", "subtask".

---

**Bảng 51: Đặc tả chức năng "Gán / Đổi người thực hiện"**

| [51] | Gán / Đổi người thực hiện (Assign task) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu mở chi tiết công việc, nhấn nút chỉnh sửa người thực hiện, chọn lại rồi lưu. |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu đặt lại toàn bộ danh sách người thực hiện của công việc (nhiều người, hoặc không ai). Hệ thống chỉ thêm và gỡ phần chênh lệch. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Danh sách người thực hiện của công việc khớp với lựa chọn của actor; công việc không còn bị đánh dấu "cần phân công lại".<br>- Mỗi người mới (khác actor) nhận thông báo "đã phân công công việc cho bạn"; mỗi người bị gỡ được ghi một dòng nhật ký.<br>- Hệ thống ghi nhật ký "Cập nhật người thực hiện" và phát sự kiện thời gian thực. |
| **Main Flow** | 1. Actor nhấn nút chỉnh sửa người thực hiện; giao diện hiện danh sách thành viên hoạt động của dự án, chọn sẵn những người đang được giao (nếu công việc đang "cần phân công lại" thì không chọn ai).<br>2. Actor chọn hoặc bỏ chọn người rồi nhấn lưu.<br>3. Giao diện chỉ giữ lại những người còn là thành viên hoạt động rồi gửi danh sách người thực hiện.<br>4. Hệ thống tìm công việc và dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu.<br>5. Hệ thống so sánh với danh sách hiện tại:<br>- Người đã được giao thì giữ nguyên, không kiểm tra lại.<br>- Người mới phải là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian) và tài khoản không bị khoá; người không còn hoạt động bị bỏ qua, không báo lỗi.<br>6. Hệ thống gỡ những người không còn trong lựa chọn (với công việc đã hoàn thành thì giữ lại người đã rời dự án để làm lịch sử) và ghi nhật ký "Gỡ … khỏi công việc" cho từng người.<br>7. Hệ thống thêm các người mới và gửi thông báo "đã phân công công việc cho bạn" cho từng người khác actor.<br>8. Hệ thống bỏ đánh dấu "cần phân công lại", lưu, phát sự kiện thời gian thực và ghi nhật ký hoạt động.<br>9. Hệ thống trả về chi tiết công việc; giao diện thoát chế độ chỉnh sửa, hiển thị người thực hiện mới và tải lại danh sách. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 4.2. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 4.5. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 5.1. Nếu người mới có tài khoản bị khoá, hệ thống báo "Không thể giao việc cho tài khoản đã bị khóa" và huỷ toàn bộ thay đổi.<br>+ 9.1. Nếu có lỗi, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Lỗi khi phân công lại". |

**Hình 51: Lược đồ tuần tự "Gán / Đổi người thực hiện"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.6. Gán / Đổi người thực hiện".

### Giải thích code

**Điểm đáng chú ý:**
- **Tách khỏi "Cập nhật thông tin Task":** UC_3a cũ vẽ "Gán/Đổi Assignee" là extend của "Cập nhật thông tin Task". Code có endpoint riêng `PUT /tasks/{taskId}/assignees` với quyền khác (chỉ Trưởng dự án, BR-TASK-02, trong khi cập nhật thông tin cho cả người thực hiện), nên bản diagram mới tách thành use case độc lập.
- **Chỉ Trưởng dự án (`requireProjectManager`) và không cần là người thực hiện:** khác `updateTask`/`updateTaskStatus`, `requireProjectManager` đã bao gồm việc kiểm tra tư cách thành viên và cho Chủ sở hữu đi qua, nên không cần gọi `requireProjectMember` riêng.
- **Cập nhật theo chênh lệch (#22):** `updateTaskAssignees` giữ dòng cũ, chỉ thêm/gỡ phần khác (nên người đã giao không bị thông báo lại). Id đã có trong danh sách hiện tại **không bị kiểm tra lại** tư cách thành viên hay khoá tài khoản; id mới thì kiểm tra, người không còn hoạt động bị bỏ qua im lặng (so thông điệp lỗi bằng chuỗi), còn tài khoản `LOCKED` mới được thêm thì báo lỗi 400.
- **Công việc `DONE`:** người đã rời dự án là người thực hiện lịch sử, giao diện không gửi lại họ nên backend không xoá dòng của họ.
- **Cờ `needsReassignment`** do việc loại thành viên khỏi dự án/không gian đặt (BR-WS-03, BR-PRJ-03); lưu danh sách ở đây là cách duy nhất gỡ cờ, kể cả khi danh sách rỗng. Giao diện bỏ chọn sẵn mọi người khi cờ đang bật.
- **Giao diện:** nút chỉnh sửa chỉ hiện cho Trưởng dự án khi dự án chưa lưu trữ; danh sách chọn lấy từ `members` của chi tiết dự án.
- **Side effect:** thông báo `TASK_ASSIGNED` cho người mới, nhật ký `TASK_UNASSIGNED` (mỗi người gỡ) và `TASK_ASSIGNED` (một dòng tổng), WebSocket `ASSIGNEES_UPDATED` (chưa chờ commit, #113). **Bảng liên quan:** ghi "task_assignee", "task", "notification", "activity_log"; đọc "project_member", "user".

---

**Bảng 52: Đặc tả chức năng "Thiết lập phụ thuộc"**

| [52] | Thiết lập phụ thuộc giữa các Task (Manage task dependency) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trường hợp 1: Trưởng dự án hoặc Chủ sở hữu chọn một công việc cần xong trước trong chi tiết công việc rồi nhấn "Thêm phụ thuộc". Trường hợp 2: nhấn nút xoá ở một dòng phụ thuộc. |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu khai báo công việc A phụ thuộc vào công việc B (B cần xong trước) hoặc gỡ quan hệ đó. Phụ thuộc chỉ gây cảnh báo mềm khi chuyển trạng thái, không chặn. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Hai công việc cùng thuộc một dự án và chưa bị xoá; dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Trường hợp 1: quan hệ phụ thuộc mới được lưu; hệ thống ghi nhật ký "Thêm phụ thuộc vào: <tiêu đề>".<br>- Trường hợp 2: quan hệ phụ thuộc bị xoá; hệ thống ghi nhật ký "Bỏ phụ thuộc vào: <tiêu đề>".<br>- Cả hai: hệ thống phát sự kiện thời gian thực cho công việc và giao diện tải lại chi tiết. |
| **Main Flow** | Trường hợp 1 (Thêm phụ thuộc):<br>1. Actor chọn công việc cần xong trước trong danh sách (các công việc đang tải ở trang, trừ chính nó và những công việc đã là phụ thuộc) rồi nhấn "Thêm phụ thuộc".<br>2. Giao diện gửi yêu cầu thiết lập phụ thuộc giữa hai công việc.<br>3. Hệ thống kiểm tra hai công việc khác nhau, cùng chưa bị xoá và cùng thuộc một dự án.<br>4. Hệ thống kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu.<br>5. Hệ thống kiểm tra quan hệ chưa tồn tại và không tạo vòng lặp (duyệt theo chuỗi phụ thuộc, kể cả A phụ thuộc B, B phụ thuộc C, C phụ thuộc A).<br>6. Hệ thống lưu quan hệ, ghi nhật ký hoạt động và phát sự kiện thời gian thực.<br>7. Giao diện xoá ô chọn và tải lại chi tiết công việc.<br>Trường hợp 2 (Gỡ phụ thuộc):<br>1. Actor nhấn nút xoá ở một dòng phụ thuộc; giao diện hiện hộp xác nhận "Bạn có chắc chắn muốn xóa ràng buộc phụ thuộc này không?"; actor xác nhận.<br>2. Giao diện gửi yêu cầu gỡ phụ thuộc.<br>3. Hệ thống tìm công việc, kiểm tra dự án không bị tạm đình chỉ, chưa lưu trữ và actor là Trưởng dự án hoặc Chủ sở hữu; kiểm tra quan hệ có tồn tại.<br>4. Hệ thống xoá quan hệ, ghi nhật ký hoạt động và phát sự kiện thời gian thực.<br>5. Giao diện tải lại chi tiết công việc. |
| **Alternate Flow** | Không có |
| **Exception Flow** | Trường hợp 1 (Thêm phụ thuộc):<br>+ 3.1. Nếu chọn chính công việc đó, hệ thống báo "Công việc không thể tự phụ thuộc vào chính nó".<br>+ 3.2. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 3.3. Nếu hai công việc thuộc hai dự án khác nhau, hệ thống báo "Hai công việc phải thuộc cùng một Dự án".<br>+ 4.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.2. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.3. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 4.4. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 5.1. Nếu quan hệ đã tồn tại, hệ thống báo "Quan hệ phụ thuộc này đã tồn tại".<br>+ 5.2. Nếu sẽ tạo vòng lặp, hệ thống báo "Không thể thiết lập phụ thuộc vì sẽ tạo vòng lặp giữa các công việc".<br>+ 7.1. Nếu có lỗi, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Không thể thiết lập phụ thuộc".<br>Trường hợp 2 (Gỡ phụ thuộc):<br>+ 3.1. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 3.2. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 3.3. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 3.4. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 3.5. Nếu quan hệ không tồn tại, hệ thống báo "Không tìm thấy quan hệ phụ thuộc".<br>+ 5.1. Nếu có lỗi, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Lỗi khi xóa phụ thuộc". |

**Hình 52: Lược đồ tuần tự "Thiết lập phụ thuộc"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.7. Thiết lập phụ thuộc".

### Giải thích code

**Điểm đáng chú ý:**
- **Tách khỏi "Cập nhật thông tin Task":** UC_3a cũ vẽ "Thiết lập Dependency" là extend của "Cập nhật thông tin Task"; code có hai endpoint riêng (`POST` và `DELETE /tasks/{taskId}/dependencies/{dependsOnTaskId}`) với quyền chỉ Trưởng dự án (BR-TASK-02), nên là use case độc lập; thêm và gỡ gộp một bảng như cách làm ở "Quản lý thành viên".
- **Hướng của quan hệ:** `task_dependency(task_id, depends_on_task_id)` nghĩa là `task_id` **phụ thuộc vào** `depends_on_task_id` (phải xong trước). Chi tiết công việc trả cả hai chiều: `dependencies` (cần xong trước) và `dependents` (đang chờ công việc này).
- **Chống vòng lặp (#20):** `wouldCreateCycle` duyệt lặp (DFS có `visited`) từ `dependsOnTaskId` theo các cạnh "phụ thuộc vào"; nếu tới được `taskId` thì từ chối. Có `visited` nên kết thúc cả khi dữ liệu cũ đã có vòng ở nơi khác.
- **Thứ tự kiểm tra lệch thường lệ (#117):** `addDependency` tra cả hai công việc (404) rồi so dự án (400) **trước** khi kiểm tra quyền, nên người không thuộc dự án đoán được hai id có tồn tại và cùng dự án hay không. Và như #116, `requireWritable` đứng trước `requireProjectManager`.
- **Gỡ phụ thuộc không kiểm tra công việc phụ thuộc còn tồn tại:** `removeDependency` chỉ tìm công việc chính (`getValidTask`) rồi tra quan hệ; công việc kia chỉ được tra bằng `findById` để lấy tiêu đề ghi nhật ký.
- **Ô chọn chỉ có công việc đang tải ở trang** (xem bảng 48) và hiện mã trạng thái thô.
- **Side effect:** nhật ký `TASK_UPDATED` (không có hành động riêng cho phụ thuộc), WebSocket `TASK_UPDATED` (chưa chờ commit, #113); không thông báo. **Bảng liên quan:** ghi "task_dependency", "activity_log"; đọc "task".

---

**Bảng 53: Đặc tả chức năng "Xóa Task"**

| [53] | Xóa Task (Delete task) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu mở chi tiết công việc và nhấn nút xoá công việc. |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu xoá một công việc. Công việc chỉ bị đánh dấu xoá (xoá mềm) và biến mất khỏi mọi màn hình. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Công việc chưa bị xoá; dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Công việc được đánh dấu đã xoá; mọi quan hệ phụ thuộc có công việc này (cả hai chiều) bị xoá hẳn.<br>- Hệ thống ghi nhật ký hoạt động "Xóa công việc" và phát sự kiện thời gian thực để danh sách, Kanban của mọi người tự bỏ công việc.<br>- Giao diện đóng hộp thoại và công việc không còn trong danh sách. |
| **Main Flow** | 1. Actor nhấn nút xoá công việc trong chi tiết.<br>2. Giao diện hiện hộp xác nhận "Bạn có chắc chắn muốn xóa công việc này không? Dữ liệu công việc sẽ không thể khôi phục sau khi xóa."; actor xác nhận.<br>3. Giao diện gửi yêu cầu xoá công việc.<br>4. Hệ thống tìm công việc chưa xoá và dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu.<br>5. Hệ thống ghi thời điểm xoá vào công việc và xoá các quan hệ phụ thuộc liên quan (cả công việc phụ thuộc vào nó và công việc nó phụ thuộc vào).<br>6. Hệ thống ghi nhật ký hoạt động và phát sự kiện thời gian thực "công việc bị xoá".<br>7. Hệ thống trả về kết quả thành công; giao diện đóng hộp thoại và tải lại danh sách. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 4.2. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 4.5. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 7.1. Nếu có lỗi, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Lỗi khi xóa công việc"; công việc vẫn còn. |

**Hình 53: Lược đồ tuần tự "Xóa Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.8. Xóa Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Xoá mềm, nhưng giao diện nói "không thể khôi phục":** `deleteTask` chỉ đặt `deletedAt` và xoá cứng các dòng `task_dependency` hai chiều; công việc con và người thực hiện vẫn nằm trong cơ sở dữ liệu. Không có chức năng khôi phục công việc đã xoá trong ứng dụng.
- **Chỉ Trưởng dự án (BR-TASK-02):** người thực hiện không xoá được công việc của mình; nút xoá ẩn với họ.
- **Công việc đã xoá biến mất khỏi mọi truy vấn** vì `getValidTask` dùng `findByIdAndDeletedAtIsNull`; công việc con của nó trả 404 (`getValidSubtask`).
- **Không báo cho người thực hiện:** việc xoá không gửi thông báo; họ chỉ thấy công việc biến mất khi danh sách nhận sự kiện `TASK_DELETED`.
- **Side effect:** nhật ký `TASK_DELETED` (sau commit), WebSocket `TASK_DELETED` chỉ mang `taskId` (chưa chờ commit, #113). **Bảng liên quan:** ghi "task", "task_dependency", "activity_log".

---

**Bảng 54: Đặc tả chức năng "Tìm kiếm / Lọc Task"**

| [54] | Tìm kiếm / Lọc Task (Search and filter tasks) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor gõ từ khoá vào ô tìm kiếm hoặc chọn một bộ lọc ở tab "Công việc" của dự án. |
| **Description** | Use case này cho phép thành viên dự án thu hẹp danh sách công việc bằng cách tìm theo tiêu đề và lọc theo Sprint (hoặc Backlog), trạng thái, mức ưu tiên, người thực hiện. Các điều kiện có thể dùng cùng lúc. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian chưa bị xoá.<br>- Actor đang ở tab "Công việc" của dự án. |
| **Post-Conditions** | - Giao diện chỉ hiển thị các công việc khớp mọi điều kiện đã chọn, mới tạo xếp trước; các thẻ thống kê tính trên danh sách này.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor gõ từ khoá vào ô tìm kiếm, hoặc chọn một hoặc nhiều bộ lọc: Sprint (tất cả, Backlog hoặc một Sprint cụ thể), trạng thái, mức ưu tiên, người thực hiện.<br>2. Giao diện gửi lại yêu cầu lấy danh sách công việc kèm các điều kiện đang chọn; từ khoá được cắt khoảng trắng hai đầu, từ khoá trống thì bỏ qua.<br>3. Hệ thống tìm dự án (chưa xoá) và kiểm tra actor là thành viên của dự án.<br>4. Hệ thống lấy các công việc chưa xoá của dự án và giữ lại những công việc thoả tất cả điều kiện:<br>- Thuộc Backlog (chưa vào Sprint nào) hoặc thuộc Sprint đã chọn; nếu chọn Backlog thì bỏ qua Sprint.<br>- Đúng trạng thái và mức ưu tiên đã chọn.<br>- Có người thực hiện đã chọn (nhận id người dùng hoặc id thành viên dự án).<br>- Tiêu đề chứa từ khoá, không phân biệt hoa thường.<br>5. Với mỗi công việc, hệ thống ghép thêm người thực hiện còn hoạt động, số công việc con, số phụ thuộc, tên Sprint, cờ quá hạn và cờ cần phân công lại.<br>6. Giao diện hiển thị danh sách khớp, các thẻ thống kê, và dòng "Bộ lọc đang áp dụng" cùng nút "Xóa bộ lọc".<br>7. Actor xoá từ khoá, đổi bộ lọc hoặc nhấn "Xóa bộ lọc"; giao diện tải lại danh sách theo điều kiện mới (không còn điều kiện nào thì hiện toàn bộ công việc).<br>8. Khi người khác tạo, sửa, đổi trạng thái hoặc xoá công việc, giao diện tự thêm, cập nhật hoặc bỏ công việc đó cho khớp điều kiện đang chọn. |
| **Alternate Flow** | + 6.1. Nếu không có công việc nào khớp, giao diện hiện "Không tìm thấy công việc nào phù hợp với bộ lọc". |
| **Exception Flow** | + 3.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 2.1. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện hiện nội dung lỗi hoặc "Không thể tải danh sách công việc". |

**Hình 54: Lược đồ tuần tự "Tìm kiếm / Lọc Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.7.9. Tìm kiếm / Lọc Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Dùng chung endpoint với "Xem danh sách Task" (bảng 47):** cùng `GET /projects/{projectId}/tasks`; tìm kiếm và lọc chỉ là các tham số `search`, `sprintId`, `isBacklog`, `status`, `priority`, `assigneeId`. Bảng 47 mô tả việc xem danh sách và thời gian thực, bảng này mô tả riêng tìm kiếm và bộ lọc.
- **Tìm theo tiêu đề thôi:** `LOWER(t.title) LIKE %từ khoá%`; không tìm trong mô tả, nhãn hay công việc con. Các điều kiện nối bằng AND.
- **`isBacklog=true` thắng `sprintId`;** `status` và `priority` được đổi sang chữ hoa; `assigneeId` thử tra như id dòng `project_member` của dự án rồi mới coi là id người dùng.
- **Không debounce, không phân trang:** `searchQuery` nằm trong mảng phụ thuộc của `useEffect` nên mỗi lần gõ phím gửi một yêu cầu (cùng lúc lấy lại danh sách Sprint) .
- **Bộ lọc áp dụng cả cho sự kiện thời gian thực:** `applyTaskEvent` so từng sự kiện với bộ lọc hiện tại (sprint, trạng thái, ưu tiên, người thực hiện, từ khoá); công việc không còn khớp thì bị gỡ khỏi danh sách.
- **Phạm vi:** chỉ trong một dự án; không có tìm kiếm công việc xuyên dự án (SRS 3.14 chưa cài, trang Search của diagram use case đã bỏ).
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "task", "task_assignee", "subtask", "task_dependency", "sprint", "project_member".

---
