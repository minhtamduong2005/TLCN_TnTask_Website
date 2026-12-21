# Báo cáo đặc tả chức năng: Module Sprint (sprint)

---

**Bảng 55: Đặc tả chức năng "Tạo Sprint"**

| [55] | Tạo Sprint (Create sprint) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu mở tab "Quản lý Sprint" của dự án và nhấn "Tạo Sprint mới". |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu tạo một Sprint mới (tên, mục tiêu, ngày bắt đầu, ngày kết thúc). Sprint mới luôn ở trạng thái "Chưa bắt đầu". |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Sprint mới được lưu với trạng thái "Chưa bắt đầu", chưa có công việc nào.<br>- Hệ thống ghi nhật ký hoạt động "Tạo Sprint".<br>- Giao diện đóng hộp thoại và Sprint xuất hiện trong danh sách "Các Sprint theo kế hoạch". |
| **Main Flow** | 1. Actor nhấn "Tạo Sprint mới"; giao diện hiện hộp thoại với ngày bắt đầu mặc định là hôm nay và ngày kết thúc mặc định sau 14 ngày.<br>2. Actor nhập tên Sprint (bắt buộc), mục tiêu, ngày bắt đầu, ngày kết thúc rồi nhấn "Lưu".<br>3. Giao diện kiểm tra đã nhập tên, đã chọn đủ hai ngày và ngày kết thúc sau ngày bắt đầu, rồi gửi yêu cầu tạo Sprint.<br>4. Hệ thống kiểm tra dữ liệu: tên không trống, tối đa 255 ký tự; ngày bắt đầu và ngày kết thúc bắt buộc.<br>5. Hệ thống tìm dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu.<br>6. Hệ thống kiểm tra ngày kết thúc sau ngày bắt đầu.<br>7. Hệ thống lưu Sprint (bỏ khoảng trắng đầu và cuối của tên và mục tiêu) với trạng thái "Chưa bắt đầu" và ghi nhật ký hoạt động.<br>8. Hệ thống trả về chi tiết Sprint vừa tạo; giao diện đóng hộp thoại và tải lại danh sách Sprint. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu actor để trống tên, thiếu ngày hoặc ngày kết thúc không sau ngày bắt đầu, hộp thoại báo "Vui lòng nhập tên Sprint", "Vui lòng chọn ngày bắt đầu và kết thúc" hoặc "Ngày kết thúc phải sau ngày bắt đầu" và không gửi yêu cầu.<br>+ 4.1. Nếu dữ liệu không hợp lệ (tên trống hoặc quá 255 ký tự, thiếu ngày), hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 5.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 5.2. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 5.3. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 5.4. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 6.1. Nếu ngày kết thúc không sau ngày bắt đầu, hệ thống báo "Ngày kết thúc phải sau ngày bắt đầu".<br>+ 8.1. Nếu có lỗi khi tạo, hộp thoại hiện khung báo lỗi với nội dung lỗi hoặc "Không thể tạo Sprint"; nội dung đã nhập được giữ lại. |

**Hình 55: Lược đồ tuần tự "Tạo Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.1. Tạo Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Một Sprint = một dự án, không kiểm tra trùng:** không có ràng buộc tên Sprint duy nhất, và cũng không kiểm tra khoảng ngày của các Sprint có chồng nhau hay có nằm trong thời gian của dự án hay không. Chỉ có điều kiện ngày kết thúc **sau** ngày bắt đầu (`validateDates`), nên Sprint một ngày (hai ngày bằng nhau) bị từ chối.
- **Chỉ Trưởng dự án (BR-SPR):** thành viên thường không thấy nút "Tạo Sprint mới"; gọi thẳng API nhận 403 "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này". Nút cũng ẩn khi dự án lưu trữ hoặc tạm đình chỉ (`isArchived` đã gộp hai trạng thái).
- **Thứ tự kiểm tra lệch thường lệ (#109):** `SprintService` gọi `requireWritable` **trước** `requireProjectManager` ở cả 5 thao tác ghi, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403.
- **Lỗi hiển thị viết cứng (#129):** chữ dự phòng "Không thể tạo Sprint" nằm thẳng trong mã, không qua i18n.
- **Side effect:** nhật ký `SPRINT_CREATED` (sau commit); không thông báo, không WebSocket (các thành viên khác chỉ thấy Sprint mới khi tải lại tab). **Bảng liên quan:** ghi "sprint", "activity_log"; đọc "project", "project_member".

---

**Bảng 56: Đặc tả chức năng "Xem danh sách Sprint"**

| [56] | Xem danh sách Sprint (View sprints) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Quản lý Sprint" của dự án. |
| **Description** | Use case này cho phép thành viên dự án xem các Sprint của dự án, chia thành Sprint đang diễn ra, Sprint theo kế hoạch và Sprint đã hoàn thành, kèm thống kê công việc của từng Sprint. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị đủ ba nhóm Sprint cùng số công việc theo trạng thái của mỗi Sprint.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở tab "Quản lý Sprint".<br>2. Giao diện gửi yêu cầu lấy danh sách Sprint, đồng thời lấy Backlog và danh sách công việc của dự án.<br>3. Hệ thống tìm dự án và kiểm tra actor là thành viên của dự án.<br>4. Hệ thống đọc các Sprint của dự án (xếp theo ngày bắt đầu, cùng ngày thì Sprint tạo sau xếp trước) và thống kê số công việc theo từng trạng thái của mỗi Sprint bằng một truy vấn gom nhóm.<br>5. Hệ thống trả về danh sách Sprint kèm thống kê.<br>6. Giao diện chia Sprint theo trạng thái: "Sprint đang diễn ra" (kèm thẻ tiến độ), "Các Sprint theo kế hoạch", "Sprint đã hoàn thành" (có thể thu gọn). |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 6.1. Nếu chưa có Sprint đang diễn ra, giao diện hiện "Chưa có Sprint nào đang diễn ra"; nếu chưa có Sprint theo kế hoạch, hiện "Chưa có Sprint nào trong kế hoạch." (kèm gợi ý tạo Sprint cho Trưởng dự án).<br>+ 6.2. Nếu có lỗi khi tải, giao diện hiện khung lỗi với nội dung lỗi hoặc "Không thể tải dữ liệu Sprint". |

**Hình 56: Lược đồ tuần tự "Xem danh sách Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.2. Xem danh sách Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Thành viên nào cũng xem được:** chỉ cần `requireProjectMember` (Chủ sở hữu không gian được tính như thành viên); không phụ thuộc dự án đã lưu trữ hay tạm đình chỉ (thao tác đọc, không gọi `requireWritable`).
- **Tham số lọc có nhưng giao diện không dùng:** API nhận `status` để lọc theo trạng thái (`findByProjectIdAndStatusOrderByStartDateAsc`); `SprintManagementView` luôn lấy cả danh sách rồi tự chia ba nhóm.
- **Thống kê một truy vấn (#15):** `computeSprintTaskStats(sprintIds)` gom công việc theo `sprint_id` và trạng thái; Sprint không có công việc vẫn có thống kê toàn số 0. Công việc đã xoá mềm không được tính.
- **Thẻ tiến độ chỉ có ở Sprint đang diễn ra** (xem bảng 62); thẻ Sprint khác chỉ có thanh tiến độ nhỏ lấy từ thống kê này.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "project", "project_member", "sprint", "task".

---

**Bảng 57: Đặc tả chức năng "Xem chi tiết Sprint"**

| [57] | Xem chi tiết Sprint (View sprint details) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở rộng thẻ một Sprint trong tab "Quản lý Sprint" (Sprint đang diễn ra tự mở sẵn). |
| **Description** | Use case này cho phép thành viên dự án xem thông tin một Sprint cùng danh sách công việc trong Sprint đó. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Sprint tồn tại và dự án chứa nó chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị mục tiêu, thống kê và danh sách công việc của Sprint.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor nhấn nút mở rộng ở thẻ Sprint.<br>2. Giao diện gửi yêu cầu lấy chi tiết Sprint.<br>3. Hệ thống tìm Sprint, kiểm tra dự án chứa nó chưa bị xoá, rồi kiểm tra actor là thành viên của dự án.<br>4. Hệ thống đọc các công việc chưa xoá của Sprint (mới tạo xếp trước), nạp người thực hiện theo lô (bỏ người đã rời dự án) và tính thống kê theo trạng thái.<br>5. Hệ thống trả về chi tiết Sprint kèm danh sách công việc.<br>6. Giao diện hiển thị mục tiêu Sprint và bảng công việc: tiêu đề, mức ưu tiên, hạn chót, người thực hiện (hoặc "Chưa gán"), trạng thái; công việc có người thực hiện đã rời dự án kèm nhãn "Cần gán lại". |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu không tìm thấy Sprint, hệ thống báo "Không tìm thấy Sprint yêu cầu".<br>+ 3.2. Nếu dự án chứa Sprint đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.3. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 6.1. Nếu Sprint chưa có công việc, giao diện hiện "Sprint này chưa có công việc nào. Bạn có thể thêm nhanh ở trên hoặc gán từ Backlog bên dưới."<br>+ 6.2. Nếu không tải được công việc, giao diện chỉ ghi lỗi ra console và hiện danh sách rỗng, không báo gì cho actor. |

**Hình 57: Lược đồ tuần tự "Xem chi tiết Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.3. Xem chi tiết Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Tải lại khi số liệu đổi:** `SprintCard` tải lại công việc mỗi khi thẻ mở ra hoặc khi `updatedAt`/thống kê của Sprint đổi (ví dụ sau khi gán công việc từ Backlog).
- **Nuốt lỗi âm thầm:** `fetchSprintTasks` chỉ `console.error` khi lỗi (không có `UiMessage`), nên lỗi 403/404 hiện thành danh sách rỗng.
- **Chỉ đọc, không đòi Sprint đang hoạt động:** xem được Sprint ở mọi trạng thái, kể cả đã hoàn thành.
- **Công việc đã chuyển đi khi kết thúc Sprint:** công việc chưa xong đã được đưa sang Sprint khác hoặc Backlog nên không còn trong danh sách của Sprint đã hoàn thành; chỉ công việc "Hoàn thành" ở lại.
- **Side effect:** không có. **Bảng liên quan:** đọc "sprint", "task", "task_assignee", "project_member", "user".

---

**Bảng 58: Đặc tả chức năng "Cập nhật Sprint"**

| [58] | Cập nhật Sprint (Update sprint) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu nhấn nút chỉnh sửa ở thẻ Sprint. |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu sửa tên, mục tiêu và ngày bắt đầu, kết thúc của Sprint chưa hoàn thành. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Sprint đang ở trạng thái "Chưa bắt đầu" hoặc "Đang diễn ra".<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Sprint được lưu với thông tin mới; trạng thái không đổi.<br>- Hệ thống ghi nhật ký hoạt động "Cập nhật Sprint".<br>- Giao diện đóng hộp thoại và hiển thị thông tin mới. |
| **Main Flow** | 1. Actor nhấn nút chỉnh sửa; giao diện hiện hộp thoại điền sẵn tên, mục tiêu và hai ngày hiện tại.<br>2. Actor sửa thông tin rồi nhấn "Lưu".<br>3. Giao diện kiểm tra đã nhập tên, đã chọn đủ hai ngày và ngày kết thúc sau ngày bắt đầu, rồi gửi yêu cầu cập nhật.<br>4. Hệ thống kiểm tra dữ liệu: tên không trống, tối đa 255 ký tự; hai ngày bắt buộc.<br>5. Hệ thống tìm Sprint, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu.<br>6. Hệ thống kiểm tra Sprint chưa hoàn thành và ngày kết thúc sau ngày bắt đầu.<br>7. Hệ thống lưu tên, mục tiêu, hai ngày (bỏ khoảng trắng đầu và cuối) và ghi nhật ký hoạt động.<br>8. Hệ thống trả về thông tin Sprint; giao diện đóng hộp thoại và tải lại danh sách. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu actor để trống tên, thiếu ngày hoặc ngày kết thúc không sau ngày bắt đầu, hộp thoại báo lỗi tương ứng như khi tạo Sprint và không gửi yêu cầu.<br>+ 4.1. Nếu dữ liệu không hợp lệ (tên trống hoặc quá 255 ký tự, thiếu ngày), hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 5.1. Nếu không tìm thấy Sprint, hệ thống báo "Không tìm thấy Sprint yêu cầu".<br>+ 5.2. Nếu dự án chứa Sprint đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 5.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 5.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 5.5. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 6.1. Nếu Sprint đã hoàn thành, hệ thống báo "Không thể chỉnh sửa Sprint đã hoàn thành".<br>+ 6.2. Nếu ngày kết thúc không sau ngày bắt đầu, hệ thống báo "Ngày kết thúc phải sau ngày bắt đầu".<br>+ 8.1. Nếu có lỗi khi lưu, hộp thoại hiện khung báo lỗi với nội dung lỗi; nội dung đã nhập được giữ lại. |

**Hình 58: Lược đồ tuần tự "Cập nhật Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.4. Cập nhật Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Sửa được cả Sprint đang diễn ra:** `updateSprint` chỉ chặn `COMPLETED`; Sprint `ACTIVE` vẫn đổi được tên, mục tiêu và ngày (kể cả ngày bắt đầu đã qua). Giao diện cũng ẩn nút sửa ở Sprint đã hoàn thành.
- **Ghi đè toàn bộ:** yêu cầu là `PUT` đủ bốn trường; mục tiêu bỏ trống thì xoá mục tiêu cũ (lưu `null`). Không có kiểm tra Sprint khác chồng ngày.
- **Thứ tự kiểm tra lệch thường lệ (#109):** `SprintService` gọi `requireWritable` **trước** `requireProjectManager` ở cả 5 thao tác ghi, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403.
- **Chỉ Trưởng dự án:** nút sửa chỉ hiện với Trưởng dự án/Chủ sở hữu khi dự án chưa lưu trữ; gọi thẳng API với thành viên thường nhận 403.
- **Side effect:** nhật ký `SPRINT_UPDATED` (#44, sau commit); không thông báo, không WebSocket. **Bảng liên quan:** ghi "sprint", "activity_log"; đọc "project", "project_member".

---

**Bảng 59: Đặc tả chức năng "Bắt đầu Sprint"**

| [59] | Bắt đầu Sprint (Start sprint) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu nhấn "Bắt đầu Sprint" ở thẻ Sprint theo kế hoạch (hoặc nút "Bắt đầu <tên Sprint>" ở khung "Chưa có Sprint nào đang diễn ra"). |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu chuyển một Sprint từ "Chưa bắt đầu" sang "Đang diễn ra". Mỗi dự án chỉ có một Sprint đang diễn ra tại một thời điểm. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Sprint đang ở trạng thái "Chưa bắt đầu"; dự án chưa có Sprint nào đang diễn ra.<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Sprint chuyển sang "Đang diễn ra", được hiển thị ở khung "Sprint đang diễn ra" kèm thẻ tiến độ.<br>- Hệ thống ghi nhật ký hoạt động "Bắt đầu Sprint". |
| **Main Flow** | 1. Actor nhấn nút bắt đầu Sprint.<br>2. Giao diện kiểm tra dự án chưa có Sprint đang diễn ra trong danh sách đã tải, rồi gửi yêu cầu bắt đầu Sprint.<br>3. Hệ thống tìm Sprint, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu.<br>4. Hệ thống kiểm tra Sprint đang ở trạng thái "Chưa bắt đầu" và dự án chưa có Sprint nào đang diễn ra.<br>5. Hệ thống đổi trạng thái Sprint thành "Đang diễn ra" và lưu ngay; chỉ mục duy nhất của cơ sở dữ liệu bảo đảm một Sprint đang diễn ra mỗi dự án.<br>6. Hệ thống ghi nhật ký hoạt động và trả về thông tin Sprint.<br>7. Giao diện tải lại danh sách: Sprint chuyển lên khung "Sprint đang diễn ra". |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 2.1. Nếu giao diện thấy dự án đã có Sprint đang diễn ra, hiện hộp báo "Dự án đã có một Sprint đang diễn ra. Vui lòng hoàn thành Sprint hiện tại trước." và không gửi yêu cầu.<br>+ 3.1. Nếu không tìm thấy Sprint, hệ thống báo "Không tìm thấy Sprint yêu cầu".<br>+ 3.2. Nếu dự án chứa Sprint đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 3.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 3.5. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 4.1. Nếu Sprint không ở trạng thái "Chưa bắt đầu", hệ thống báo "Chỉ có thể bắt đầu Sprint đang ở trạng thái Chưa bắt đầu (PLANNED)".<br>+ 4.2. Nếu dự án đã có Sprint đang diễn ra, hệ thống báo "Dự án đã có một Sprint đang diễn ra. Vui lòng hoàn thành Sprint hiện tại trước khi bắt đầu Sprint mới."<br>+ 5.1. Nếu hai yêu cầu bắt đầu Sprint cùng lúc, chỉ một yêu cầu thành công; yêu cầu còn lại vi phạm chỉ mục duy nhất và nhận cùng thông báo ở 4.2.<br>+ 7.1. Nếu có lỗi, giao diện hiện hộp báo nội dung lỗi hoặc "Không thể bắt đầu Sprint". |

**Hình 59: Lược đồ tuần tự "Bắt đầu Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.5. Bắt đầu Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Một Sprint hoạt động mỗi dự án (SRS 3.4.2):** kiểm tra hai lớp: `existsByProjectIdAndStatus` trong mã, và chỉ mục duy nhất từng phần `uq_sprint_one_active_per_project` (V8, #13). `saveAndFlush` bắt `DataIntegrityViolationException` rồi ném `AppException` vì giao dịch đã bị đánh dấu rollback.
- **Không đổi ngày:** bắt đầu Sprint không đặt `startDate` thành hôm nay; ngày giữ nguyên như lúc tạo hoặc sửa, nên "Bắt đầu" sớm hoặc muộn hơn ngày dự kiến vẫn được.
- **Không kiểm tra Sprint trống:** Sprint chưa có công việc nào vẫn bắt đầu được.
- **Thứ tự kiểm tra lệch thường lệ (#109):** `SprintService` gọi `requireWritable` **trước** `requireProjectManager` ở cả 5 thao tác ghi, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403.
- **Giao diện báo lỗi bằng `alert` của trình duyệt** với chữ viết cứng dự phòng (#129).
- **Side effect:** nhật ký `SPRINT_STARTED` (sau commit); không thông báo, không WebSocket. **Bảng liên quan:** ghi "sprint", "activity_log"; đọc "project", "project_member".

---

**Bảng 60: Đặc tả chức năng "Kết thúc Sprint"**

| [60] | Kết thúc Sprint (Complete sprint) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu nhấn "Kết thúc Sprint" ở thẻ Sprint đang diễn ra. |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu kết thúc Sprint đang diễn ra, đồng thời chọn đưa các công việc chưa hoàn thành về Backlog hoặc sang một Sprint chưa bắt đầu. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Sprint đang ở trạng thái "Đang diễn ra".<br>- Nếu chọn chuyển sang Sprint khác: dự án có Sprint "Chưa bắt đầu" để chọn.<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Sprint chuyển sang "Đã hoàn thành"; các công việc "Hoàn thành" vẫn ở lại Sprint này.<br>- Các công việc chưa hoàn thành (mọi trạng thái khác "Hoàn thành") được đưa về Backlog hoặc sang Sprint đích đã chọn.<br>- Hệ thống ghi nhật ký hoạt động "Hoàn thành Sprint". |
| **Main Flow** | 1. Actor nhấn "Kết thúc Sprint"; giao diện hiện hộp thoại tổng kết số công việc đã hoàn thành và chưa hoàn thành.<br>2. Nếu còn công việc chưa hoàn thành, actor chọn nơi chuyển chúng đến: "Đưa về Backlog" (mặc định) hoặc "Chuyển sang Sprint kế tiếp" kèm chọn một Sprint chưa bắt đầu (lựa chọn này chỉ hiện khi dự án còn Sprint chưa bắt đầu). Nếu đã hoàn thành hết, hộp thoại hiện lời chúc mừng.<br>3. Actor nhấn "Xác nhận kết thúc Sprint"; giao diện gửi yêu cầu kết thúc, kèm mã Sprint đích nếu có chọn.<br>4. Hệ thống tìm Sprint, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu, rồi kiểm tra Sprint đang ở trạng thái "Đang diễn ra".<br>5. Nếu có chọn Sprint đích, hệ thống:<br>- Kiểm tra Sprint đích thuộc cùng dự án.<br>- Kiểm tra Sprint đích đang ở trạng thái "Chưa bắt đầu".<br>- Chuyển mọi công việc chưa xoá và chưa hoàn thành của Sprint này sang Sprint đích.<br>6. Nếu không chọn Sprint đích, hệ thống đưa mọi công việc chưa xoá và chưa hoàn thành của Sprint về Backlog.<br>7. Hệ thống đổi trạng thái Sprint thành "Đã hoàn thành" và ghi nhật ký hoạt động.<br>8. Hệ thống trả về thông tin Sprint; giao diện đóng hộp thoại và tải lại danh sách và Backlog. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu không tìm thấy Sprint, hệ thống báo "Không tìm thấy Sprint yêu cầu".<br>+ 4.2. Nếu dự án chứa Sprint đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 4.5. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 4.6. Nếu Sprint không ở trạng thái "Đang diễn ra", hệ thống báo "Chỉ có thể kết thúc Sprint đang diễn ra (ACTIVE)".<br>+ 5.1. Nếu Sprint đích không tồn tại hoặc thuộc dự án khác, hệ thống báo "Sprint đích không tồn tại hoặc không thuộc dự án này".<br>+ 5.2. Nếu Sprint đích không ở trạng thái "Chưa bắt đầu", hệ thống báo "Sprint đích phải ở trạng thái Chưa bắt đầu (PLANNED)".<br>+ 8.1. Nếu có lỗi, hộp thoại hiện khung báo nội dung lỗi hoặc "Không thể hoàn thành Sprint"; không công việc nào bị chuyển và Sprint vẫn đang diễn ra. |

**Hình 60: Lược đồ tuần tự "Kết thúc Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.6. Kết thúc Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Chuyển công việc hàng loạt bằng truy vấn cập nhật (`moveIncompleteTasksToSprint` / `moveIncompleteTasksToBacklog`):** đổi `sprint_id` và `updated_at` của mọi công việc chưa xoá có trạng thái khác `DONE` trong một câu lệnh; **không ghi nhật ký hoạt động từng công việc và không phát WebSocket**, nên Kanban/danh sách của người khác không tự cập nhật. Công việc `BLOCKED`, `REVIEW`... đều bị coi là chưa hoàn thành.
- **Cả giao dịch hoặc không gì cả:** chuyển công việc, đổi trạng thái và ghi nhật ký cùng một giao dịch; lỗi ở bước nào cũng hoàn tác hết.
- **Sprint đã hoàn thành giữ nguyên công việc `DONE`:** `applySprintChange` chặn đưa công việc `DONE` ra khỏi Sprint đã hoàn thành (xem bảng 49) để giữ số liệu tiến độ đã chốt (#11).
- **Giao diện:** nếu mọi công việc đã `DONE`, hộp thoại không hiện phần chọn nơi chuyển; yêu cầu vẫn gửi với `moveToSprintId = null`. Sprint đích mặc định là Sprint chưa bắt đầu đầu tiên trong danh sách.
- **Thứ tự kiểm tra lệch thường lệ (#109):** `SprintService` gọi `requireWritable` **trước** `requireProjectManager` ở cả 5 thao tác ghi, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403.
- **Side effect:** nhật ký `SPRINT_COMPLETED` (sau commit); không thông báo, không WebSocket. **Bảng liên quan:** ghi "sprint", "task" (cột sprint_id), "activity_log"; đọc "project", "project_member".

---

**Bảng 61: Đặc tả chức năng "Xóa Sprint"**

| [61] | Xóa Sprint (Delete sprint) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu nhấn nút xoá ở thẻ Sprint theo kế hoạch. |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu xoá một Sprint chưa bắt đầu. Các công việc trong Sprint được đưa về Backlog, không bị xoá. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Sprint đang ở trạng thái "Chưa bắt đầu".<br>- Dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Sprint bị xoá hẳn khỏi cơ sở dữ liệu.<br>- Mọi công việc của Sprint trở về Backlog.<br>- Hệ thống ghi nhật ký hoạt động "Xóa Sprint". |
| **Main Flow** | 1. Actor nhấn nút xoá ở thẻ Sprint.<br>2. Giao diện hiện hộp xác nhận "Bạn có chắc chắn muốn xóa Sprint "<tên>"? Tất cả các công việc trong Sprint này sẽ được đưa an toàn về Backlog."; actor xác nhận.<br>3. Giao diện gửi yêu cầu xoá Sprint.<br>4. Hệ thống tìm Sprint, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu, rồi kiểm tra Sprint đang ở trạng thái "Chưa bắt đầu".<br>5. Hệ thống đưa mọi công việc chưa xoá của Sprint về Backlog, rồi xoá Sprint.<br>6. Hệ thống ghi nhật ký hoạt động và trả về kết quả thành công.<br>7. Giao diện tải lại danh sách và Backlog. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu không tìm thấy Sprint, hệ thống báo "Không tìm thấy Sprint yêu cầu".<br>+ 4.2. Nếu dự án chứa Sprint đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 4.5. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 4.6. Nếu Sprint đang diễn ra hoặc đã hoàn thành, hệ thống báo "Chỉ có thể xóa Sprint chưa bắt đầu (PLANNED)".<br>+ 7.1. Nếu có lỗi, giao diện hiện hộp báo nội dung lỗi hoặc "Không thể xóa Sprint"; Sprint và công việc giữ nguyên. |

**Hình 61: Lược đồ tuần tự "Xóa Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.7. Xóa Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Xoá cứng, không khôi phục:** khác Project và Task (xoá mềm), `sprintRepository.delete(sprint)` xoá hẳn dòng; chỉ nhật ký hoạt động còn lưu tên Sprint. Nút xoá chỉ hiện ở Sprint "Chưa bắt đầu".
- **Chỉ Sprint chưa bắt đầu (SRS 3.4.3, #11):** Sprint đang diễn ra và đã hoàn thành không xoá được, để giữ dữ liệu tiến độ.
- **Công việc về Backlog bằng một truy vấn (`moveAllTasksToBacklog`):** như khi kết thúc Sprint, không ghi nhật ký từng công việc và không phát WebSocket.
- **Thứ tự kiểm tra lệch thường lệ (#109):** `SprintService` gọi `requireWritable` **trước** `requireProjectManager` ở cả 5 thao tác ghi, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403.
- **Side effect:** nhật ký `SPRINT_DELETED` (sau commit); không thông báo, không WebSocket. **Bảng liên quan:** ghi "sprint" (xoá), "task" (cột sprint_id), "activity_log"; đọc "project", "project_member".

---

**Bảng 62: Đặc tả chức năng "Theo dõi tiến độ Sprint"**

| [62] | Theo dõi tiến độ Sprint (Track sprint progress) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Quản lý Sprint" khi dự án có Sprint đang diễn ra (thẻ tiến độ hiện ở đầu tab). |
| **Description** | Use case này cho phép thành viên dự án xem tiến độ của Sprint đang diễn ra: số ngày còn lại, phần trăm hoàn thành và số công việc theo từng trạng thái; số liệu tự làm mới khi công việc thay đổi. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Sprint tồn tại và dự án chứa nó chưa bị xoá; giao diện chỉ hiện thẻ cho Sprint đang diễn ra. |
| **Post-Conditions** | - Giao diện hiển thị thẻ tiến độ của Sprint.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở tab "Quản lý Sprint"; thẻ tiến độ của Sprint đang diễn ra tự hiện.<br>2. Giao diện gửi yêu cầu lấy tiến độ Sprint và đăng ký nhận sự kiện công việc của dự án.<br>3. Hệ thống tìm Sprint, kiểm tra dự án chứa nó chưa bị xoá, rồi kiểm tra actor là thành viên của dự án.<br>4. Hệ thống thống kê số công việc theo từng trạng thái, tính tổng số ngày của Sprint, số ngày còn lại tính từ hôm nay và cờ quá hạn (đã qua ngày kết thúc mà Sprint chưa hoàn thành).<br>5. Hệ thống trả về tiến độ Sprint.<br>6. Giao diện hiển thị tên Sprint, khoảng ngày, nhãn "Còn N ngày" hoặc "Quá hạn N ngày", thanh phần trăm "đã hoàn thành X/Y" và số công việc ở từng trạng thái (Cần làm, Đang làm, Đang duyệt, Hoàn thành, Bị nghẽn).<br>7. Khi có người tạo, sửa, đổi trạng thái hoặc xoá công việc của dự án, giao diện nhận sự kiện thời gian thực và tải lại tiến độ sau một khoảng ngắn. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu không tìm thấy Sprint, hệ thống báo "Không tìm thấy Sprint yêu cầu".<br>+ 3.2. Nếu dự án chứa Sprint đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.3. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 6.1. Nếu không tải được tiến độ, giao diện chỉ ghi lỗi ra console và không hiện thẻ tiến độ. |

**Hình 62: Lược đồ tuần tự "Theo dõi tiến độ Sprint"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.8. Theo dõi tiến độ Sprint".

### Giải thích code

**Điểm đáng chú ý:**
- **Phần trăm là số công việc, không phải điểm:** `completionPercent = làm tròn(done / total × 100)`, bằng 0 khi chưa có công việc nào; công việc đang ở `BLOCKED` vẫn tính vào tổng.
- **Số ngày còn lại có thể âm:** `daysRemaining = ngày kết thúc − hôm nay` (múi giờ máy chủ, `LocalDate.now()`); âm khi Sprint quá hạn. `isOverdue` chỉ đúng khi qua ngày kết thúc **và** Sprint chưa hoàn thành. Với Sprint đã hoàn thành, thẻ hiện nhãn "Đã kết thúc".
- **API xem được Sprint ở mọi trạng thái**, nhưng giao diện chỉ gắn thẻ vào Sprint đang diễn ra.
- **Thời gian thực qua hook của task:** `SprintProgressCard` dùng `useTaskWebSocket` (nghe `/topic/projects/{projectId}/tasks`), nên dính #131 (token hết hạn khi kết nối lại thì ngừng cập nhật). Việc kết thúc/xoá Sprint chuyển công việc hàng loạt không phát sự kiện nên không kích hoạt tải lại.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "sprint", "task".

---

**Bảng 63: Đặc tả chức năng "Xem Backlog"**

| [63] | Xem Backlog (View backlog) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Quản lý Sprint" của dự án (phần "Backlog" ở cuối tab). |
| **Description** | Use case này cho phép thành viên dự án xem các công việc chưa thuộc Sprint nào (Backlog) và tìm nhanh theo tiêu đề. Trưởng dự án và Chủ sở hữu từ đây gán công việc vào Sprint. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị số công việc và danh sách công việc của Backlog.<br>- Không có dữ liệu nào bị thay đổi khi chỉ xem. |
| **Main Flow** | 1. Actor mở tab "Quản lý Sprint"; phần "Backlog" hiện ở cuối tab.<br>2. Giao diện gửi yêu cầu lấy Backlog (cùng lúc với danh sách Sprint).<br>3. Hệ thống tìm dự án và kiểm tra actor là thành viên của dự án.<br>4. Hệ thống đọc các công việc chưa xoá và không thuộc Sprint nào (mới tạo xếp trước), nạp người thực hiện theo lô.<br>5. Hệ thống trả về danh sách công việc.<br>6. Giao diện hiển thị số công việc và bảng công việc (tiêu đề, mức ưu tiên, hạn chót, người thực hiện hoặc "Chưa gán", nhãn "Cần gán lại" nếu có). Actor gõ vào ô tìm để lọc theo tiêu đề ngay trên giao diện. |
| **Alternate Flow** | Trưởng dự án hoặc Chủ sở hữu (khi dự án chưa lưu trữ và còn Sprint chưa hoàn thành) chọn "Gán Sprint" ở một dòng để đưa công việc vào Sprint; công việc rời Backlog. Từ Sprint, nút "Chuyển về Backlog" đưa công việc ngược lại. |
| **Exception Flow** | + 3.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 6.1. Nếu Backlog trống, giao diện hiện "Backlog đang trống. Hãy tạo thêm tác vụ mới."; nếu ô tìm không khớp công việc nào, hiện "Không tìm thấy tác vụ phù hợp".<br>+ 6.2. Nếu có lỗi khi tải, giao diện hiện khung lỗi với nội dung lỗi hoặc "Không thể tải dữ liệu Sprint". |

**Hình 63: Lược đồ tuần tự "Xem Backlog"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.8.9. Xem Backlog".

### Giải thích code

**Điểm đáng chú ý:**
- **Backlog không phải bảng riêng:** là các `Task` có `sprint_id` rỗng (`findByProjectIdAndSprintIdIsNullAndDeletedAtIsNull…`); tìm kiếm theo tiêu đề chạy ở giao diện (`backlogSearchQuery`), không gọi API.
- **Gán công việc vào Sprint và đưa về Backlog không phải use case riêng:** `POST /sprints/{sprintId}/tasks/{taskId}` và `DELETE …` (`assignTaskToSprint`, `removeTaskFromSprint`) cùng đổi `sprint_id` như "Cập nhật thông tin Task"; hai thao tác này đi qua `TaskService.moveTaskToSprint` (chỉ Trưởng dự án; kiểm tra Sprint thuộc dự án, chưa hoàn thành; ghi nhật ký `TASK_UPDATED` và phát WebSocket, #12). Riêng `removeTaskFromSprint` kiểm quyền Trưởng dự án trước rồi mới tìm công việc (#66), báo "Công việc không thuộc Sprint này" nếu sai Sprint.
- **Tạo nhanh công việc từ Backlog và từ Sprint** (`POST /projects/{id}/tasks/quick`) không phải use case riêng: chỉ là lối vào khác của "Tạo Task" (xem bảng 46), đi qua `TaskService.createTask` (#9).
- **Thành viên thường xem được nhưng không gán được:** ô "Gán Sprint" chỉ hiện với Trưởng dự án/Chủ sở hữu (`isPM && !isArchived`).
- **Side effect:** không có khi chỉ xem. **Bảng liên quan:** đọc "task", "task_assignee", "project_member", "user".

---
