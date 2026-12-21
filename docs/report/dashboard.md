# Báo cáo đặc tả chức năng: Module Dashboard (dashboard)

---

**Bảng 86: Đặc tả chức năng "Xem Dashboard tổng quan Project"**

| [86] | Xem Dashboard tổng quan Project (View project dashboard) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Tổng quan" của dự án; hoặc đổi ô "Phạm vi thống kê". |
| **Description** | Use case này cho phép thành viên dự án xem nhanh tình hình công việc: tổng số, số theo từng trạng thái, số quá hạn, tỷ lệ hoàn thành, số Sprint đang chạy và số thành viên, trên toàn dự án hoặc riêng một Sprint. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị các thẻ thống kê, thanh phân bố trạng thái và tỷ lệ hoàn thành theo phạm vi đã chọn.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở tab "Tổng quan"; giao diện hiện ngay số liệu có sẵn từ trang dự án, đồng thời gửi yêu cầu lấy tổng quan (toàn dự án) và lấy danh sách Sprint cho ô chọn phạm vi.<br>2. Hệ thống tìm dự án (chưa xoá) và kiểm tra actor là thành viên của dự án.<br>3. Nếu actor đã chọn một Sprint, hệ thống kiểm tra Sprint đó thuộc dự án.<br>4. Hệ thống đếm các công việc chưa xoá (của cả dự án hoặc của Sprint đã chọn): tổng số, từng trạng thái (cần làm, đang làm, đang duyệt, hoàn thành, bị nghẽn), số quá hạn (quá hạn chót mà chưa xong), rồi tính tỷ lệ hoàn thành. Số Sprint đang chạy và số thành viên hoạt động luôn tính trên cả dự án.<br>5. Giao diện hiển thị các thẻ thống kê, thanh phân bố trạng thái và dòng "x / y Task đã được hoàn thành".<br>6. Actor đổi "Phạm vi thống kê" giữa "Toàn bộ công việc trong Dự án" và một Sprint; giao diện tải lại số liệu theo phạm vi mới.<br>7. Actor nhấn một thẻ chuyển nhanh để sang bảng Kanban hoặc danh sách công việc. |
| **Alternate Flow** | + 4.1. Nếu phạm vi chưa có công việc nào, mọi số liệu bằng 0 và tỷ lệ hoàn thành là 0%. |
| **Exception Flow** | + 2.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 2.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 3.1. Nếu Sprint đã chọn không thuộc dự án, hệ thống báo "Không tìm thấy Sprint trong Dự án này".<br>+ 1.1. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện không báo cho người dùng mà tiếp tục hiện số liệu có sẵn từ trang dự án. |

**Hình 86: Lược đồ tuần tự "Xem Dashboard tổng quan Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.14.1. Xem Dashboard tổng quan Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Lệch diagram:** diagram gốc có use case "Xuất báo cáo Dashboard" (extend, FR-DASH-05) nhưng code không có (không endpoint, không nút xuất), đã xoá khỏi diagram. Bộ lọc thời gian của FR-DASH-04 cũng chưa có, chỉ có lọc theo Sprint.
- **Mọi thành viên thấy đầy đủ:** `getProjectOverview` chỉ gọi `requireProjectMember`; không có bản "xem giới hạn" cho Project Member như SRS gợi ý. Ba phần của tab (tổng quan, khối lượng thành viên, so sánh Sprint) là ba endpoint riêng: `GET /projects/{projectId}/dashboard/overview?sprintId=`, `.../member-workload`, `.../sprint-comparison`.
- **Phạm vi Sprint chỉ lọc công việc:** số Sprint đang chạy và số thành viên luôn là của cả dự án dù đã chọn Sprint.
- **Quá hạn tính theo ngày máy chủ** (`LocalDate.now()`): công việc có hạn chót trước hôm nay và chưa `DONE`. Mỗi lần xem chạy khoảng 9 truy vấn đếm (không gộp).
- **Lỗi tải tổng quan bị nuốt:** `ProjectDashboardView` chỉ `console.error`; trong lúc tải và khi lỗi, giao diện dùng số liệu ban đầu (`initialStats`) truyền từ `ProjectDetailPage`, nên có thể hiển thị số cũ mà không báo gì.
- **Không thời gian thực:** không có WebSocket hay React Query; số liệu chỉ đổi khi tải lại trang hoặc đổi Sprint.
- **Cùng tab còn có phần "AI Nhận xét và Đánh giá Tiến độ"** (`GET/POST .../dashboard/ai-insights`, FR-AI-25), đã mô tả ở phân hệ AI (bảng 29 và 30).
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "task", "sprint", "project_member", "project".

---

**Bảng 87: Đặc tả chức năng "Thống kê Task theo thành viên"**

| [87] | Thống kê Task theo thành viên (View member workload) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Tổng quan" của dự án (phần "Khối lượng công việc"). |
| **Description** | Use case này cho phép xem khối lượng công việc theo từng thành viên: tổng số công việc được giao và số theo từng trạng thái, số quá hạn, tỷ lệ hoàn thành. Trưởng dự án thấy mọi thành viên, thành viên thường chỉ thấy số liệu của chính mình. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị các thẻ khối lượng công việc: của mọi thành viên (nếu actor là Trưởng dự án hoặc Chủ sở hữu) hoặc của riêng actor.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở tab "Tổng quan"; giao diện gửi yêu cầu lấy thống kê khối lượng công việc.<br>2. Hệ thống tìm dự án (chưa xoá) và kiểm tra actor là thành viên của dự án.<br>3. Hệ thống xác định vai trò của actor trong dự án (Chủ sở hữu không gian được tính như Trưởng dự án).<br>4. Hệ thống lấy danh sách thành viên cần hiển thị:<br>- Trưởng dự án hoặc Chủ sở hữu: tất cả thành viên đang hoạt động.<br>- Thành viên thường: chỉ chính actor.<br>5. Hệ thống đếm các công việc chưa xoá được giao cho từng thành viên: tổng, cần làm, đang làm, đang duyệt, hoàn thành, bị nghẽn, quá hạn, và tỷ lệ hoàn thành; thành viên chưa được giao việc có số liệu bằng 0.<br>6. Hệ thống sắp xếp theo số công việc giảm dần, rồi theo tên.<br>7. Giao diện hiển thị tiêu đề "Khối lượng công việc theo thành viên" (hoặc "Khối lượng công việc của bạn" với thành viên thường), mỗi thành viên một thẻ số liệu, và nút "Xem danh sách công việc". |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 2.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 2.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 4.1. Nếu thành viên thường không còn là thành viên hoạt động, hệ thống báo "Không tìm thấy thông tin thành viên của bạn trong dự án".<br>+ 1.1. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện hiện nội dung lỗi hoặc "Không thể tải thống kê thành viên". |

**Hình 87: Lược đồ tuần tự "Thống kê Task theo thành viên"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.14.2. Thống kê Task theo thành viên".

### Giải thích code

**Điểm đáng chú ý:**
- **Phân quyền theo vai trò trong `getMemberWorkload`:** `isPM = getCurrentUserRole(...) == PROJECT_MANAGER` (Chủ sở hữu không gian cũng trả `PROJECT_MANAGER`); nhánh còn lại tìm `findByProjectIdAndUserIdAndStatus(... ACTIVE)` và ném 403 nếu không có. Đúng với SRS 3.11.3.
- **Một công việc có nhiều người thực hiện được đếm cho từng người;** thành viên đã bị gỡ khỏi dự án không có trong danh sách, nên tổng các thẻ không nhất thiết bằng tổng công việc của dự án.
- **Chỉ tính công việc chưa xoá** và dùng một truy vấn gộp (`getMemberTaskStatsByProjectId`) cho cả dự án; thành viên không có dòng nào được ghép số 0.
- **Không có lọc theo Sprint** ở phần này (khác với tổng quan).
- **Lỗi hiển thị trong phần này** (không giống phần tổng quan): `MemberWorkloadSection` giữ thông báo lỗi riêng, hiện chuỗi viết cứng "Không thể tải thống kê thành viên" khi backend không trả nội dung.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "task", "task_assignee", "project_member", "user".

---

**Bảng 88: Đặc tả chức năng "Thống kê tiến độ theo Sprint"**

| [88] | Thống kê tiến độ theo Sprint (View sprint comparison) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Tổng quan" của dự án (phần "Thống kê tiến độ theo Sprint"). |
| **Description** | Use case này cho phép xem và so sánh tiến độ của mọi Sprint trong dự án: thời gian, trạng thái, số công việc theo từng trạng thái, số quá hạn và tỷ lệ hoàn thành. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị một thẻ cho mỗi Sprint kèm thanh tiến độ.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở tab "Tổng quan"; giao diện gửi yêu cầu lấy dữ liệu so sánh Sprint.<br>2. Hệ thống tìm dự án (chưa xoá) và kiểm tra actor là thành viên của dự án.<br>3. Hệ thống lấy mọi Sprint của dự án (mọi trạng thái, kể cả chưa bắt đầu), xếp theo ngày bắt đầu.<br>4. Với mỗi Sprint, hệ thống đếm công việc chưa xoá: tổng, hoàn thành, chưa hoàn thành, cần làm, đang làm, đang duyệt, bị nghẽn, quá hạn, và tính tỷ lệ hoàn thành (làm tròn; Sprint chưa có công việc là 0%).<br>5. Giao diện hiển thị mỗi Sprint một thẻ: tên, mục tiêu, khoảng ngày, trạng thái, "x / y Task hoàn thành" (kèm số quá hạn nếu có), thanh tiến độ và số công việc từng trạng thái.<br>6. Actor nhấn "Quản lý Sprint" để chuyển sang tab Sprint. |
| **Alternate Flow** | + 5.1. Nếu dự án chưa có Sprint nào, giao diện hiện "Dự án chưa có Sprint nào để so sánh" cùng nút "Tạo Sprint đầu tiên" dẫn tới tab Sprint. |
| **Exception Flow** | + 2.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 2.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 1.1. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện hiện nội dung lỗi hoặc "Không thể tải dữ liệu so sánh Sprint". |

**Hình 88: Lược đồ tuần tự "Thống kê tiến độ theo Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.14.3. Thống kê tiến độ theo Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Mọi thành viên thấy đầy đủ** như tổng quan (`getSprintComparison` chỉ gọi `requireProjectMember`); danh sách gồm cả Sprint `PLANNED`, `ACTIVE`, `COMPLETED`, kể cả Sprint chưa có công việc.
- **Một truy vấn gộp** (`getSprintTaskStatsByProjectId`) cho cả dự án, rồi ghép vào từng Sprint theo mã; Sprint không có dòng thống kê được gán số 0. Công việc ở Backlog (chưa vào Sprint) không nằm trong phần này.
- **Ý nghĩa "chưa hoàn thành"** là tổng trừ hoàn thành, nên gồm cả công việc đang làm, đang duyệt và bị nghẽn.
- **Chuỗi viết cứng chưa qua i18n** trong `SprintComparisonSection`: "Mục tiêu:", "Task hoàn thành", "quá hạn", nhãn "Todo / In Progress / Review / Done / Blocked" hiển thị nguyên tiếng Anh.
- **Không có lọc, không phân trang, không thời gian thực;** thanh tiến độ chỉ phản ánh số liệu tại thời điểm tải.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "sprint", "task".

---
