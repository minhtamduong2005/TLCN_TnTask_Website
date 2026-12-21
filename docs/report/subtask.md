# Báo cáo đặc tả chức năng: Module Công việc con (subtask)

---

**Bảng 64: Đặc tả chức năng "Tạo Subtask"**

| [64] | Tạo Subtask (Create subtask) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor nhập tên công việc con vào ô "Nhập tên việc con cần làm..." ở mục "Công việc con" trong chi tiết công việc và nhấn thêm. |
| **Description** | Use case này cho phép Trưởng dự án, Chủ sở hữu hoặc người thực hiện công việc thêm một công việc con (tên, hạn chót, người thực hiện) vào công việc cha. Công việc con luôn bắt đầu ở trạng thái "Cần làm". |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian) và là Trưởng dự án hoặc người thực hiện của công việc cha.<br>- Công việc cha chưa bị xoá; dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Công việc con mới được lưu với trạng thái "Cần làm" và gắn với công việc cha.<br>- Hệ thống ghi nhật ký hoạt động "Thêm công việc con" và phát sự kiện thời gian thực để thẻ công việc cha của các thành viên đang mở cập nhật số công việc con.<br>- Giao diện thêm công việc con vào danh sách, cập nhật bộ đếm "đã xong/tổng" và thanh tiến độ, xoá ô nhập. |
| **Main Flow** | 1. Actor mở chi tiết công việc, nhập tên công việc con (bắt buộc), có thể chọn hạn chót và người thực hiện, rồi nhấn thêm.<br>2. Giao diện kiểm tra tên không trống rồi gửi yêu cầu tạo công việc con.<br>3. Hệ thống kiểm tra dữ liệu: tên không trống, tối đa 255 ký tự.<br>4. Hệ thống tìm công việc cha chưa xoá và dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là thành viên của dự án và là Trưởng dự án (hoặc Chủ sở hữu) hoặc người thực hiện của công việc cha.<br>5. Nếu có chọn người thực hiện, hệ thống kiểm tra người đó là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian) và tài khoản không bị khoá.<br>6. Hệ thống lưu công việc con (bỏ khoảng trắng đầu và cuối của tên) với trạng thái "Cần làm", ghi nhật ký hoạt động và phát sự kiện thời gian thực "cập nhật công việc".<br>7. Hệ thống trả về công việc con vừa tạo; giao diện thêm vào danh sách, cập nhật bộ đếm và thanh tiến độ rồi báo công việc cha đã thay đổi để tải lại danh sách ở ngoài. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 2.1. Nếu actor để trống tên, giao diện không gửi yêu cầu.<br>+ 3.1. Nếu tên trống hoặc quá 255 ký tự, hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 4.1. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 4.2. Nếu dự án không tồn tại hoặc đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 4.5. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 4.6. Nếu actor không phải Trưởng dự án (hoặc Chủ sở hữu) cũng không phải người thực hiện của công việc cha, hệ thống báo "Bạn không có quyền tạo công việc con cho Task này".<br>+ 5.1. Nếu người thực hiện không phải thành viên hoạt động của dự án, hệ thống báo "Người dùng không phải thành viên hoạt động trong dự án này"; nếu tài khoản bị khoá, báo "Không thể giao việc cho tài khoản đã bị khóa".<br>+ 7.1. Nếu có lỗi khi tạo, giao diện hiện hộp báo nội dung lỗi hoặc "Lỗi khi tạo việc con"; ô nhập được giữ lại. |

**Hình 64: Lược đồ tuần tự "Tạo Subtask"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.9.1. Tạo Subtask".

### Giải thích code

**Điểm đáng chú ý:**
- **Quyền hẹp hơn "thành viên dự án":** `createSubtask` chỉ cho Trưởng dự án/Chủ sở hữu (`isProjectManagerOrOwner`) hoặc người có dòng `task_assignee` của công việc cha; thành viên khác nhận 403. Giao diện gói điều kiện này vào `canEdit = !isArchived && (isPM || isAssignee)` và ẩn ô thêm với người không đủ quyền. Dòng `task_assignee` còn sót của người đã rời dự án không mở quyền (#17).
- **Chỉ hai tầng (BR-TASK-05):** `Subtask` không có cột cha nên không lồng được; giao diện ghi "Hệ thống hỗ trợ phân cấp tối đa 2 tầng". Không giới hạn số công việc con của một công việc.
- **Không kiểm tra công việc cha còn đang làm:** thêm được công việc con vào công việc đã "Hoàn thành" hoặc nằm trong Sprint đã kết thúc. Hạn chót công việc con không bị so với hạn chót công việc cha.
- **Người thực hiện nhận 3 loại id:** dùng chung `resolveActiveProjectUser` với việc giao Task (id người dùng, id dòng thành viên hoặc Chủ sở hữu không gian), chặn tài khoản `LOCKED` (#46). **Không gửi thông báo** cho người được giao công việc con (khác việc giao Task).
- **Thứ tự kiểm tra lệch thường lệ (#116):** ba thao tác ghi của Subtask gọi `requireWritable` **trước** `requireProjectMember`, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403.
- **Nhật ký ghi theo công việc cha:** `SUBTASK_CREATED` mang `entityType = "TASK"` với id và tên công việc cha, tên công việc con nằm trong phần chi tiết. Sự kiện `TASK_UPDATED` phát chưa chờ commit (#113) và mang cả `TaskResponse` (có `totalSubtasks`, `doneSubtasks`).
- **Side effect:** nhật ký `SUBTASK_CREATED` (sau commit), WebSocket `TASK_UPDATED` tới `/topic/projects/{projectId}/tasks`. **Bảng liên quan:** ghi "subtask", "activity_log"; đọc "task", "task_assignee", "project", "project_member", "user".

---

**Bảng 65: Đặc tả chức năng "Xem danh sách Subtask"**

| [65] | Xem danh sách Subtask (View subtasks) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở chi tiết một công việc (nhấn vào thẻ ở Kanban, danh sách hay lịch). |
| **Description** | Use case này cho phép thành viên dự án xem các công việc con của một công việc, kèm tiến độ "đã xong/tổng" và phần trăm hoàn thành. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Công việc chưa bị xoá và dự án chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị mục "Công việc con" của công việc.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở chi tiết công việc.<br>2. Giao diện gửi yêu cầu lấy chi tiết công việc (công việc con nằm trong kết quả này).<br>3. Hệ thống tìm công việc chưa xoá và dự án, rồi kiểm tra actor là thành viên của dự án.<br>4. Hệ thống đọc các công việc con của công việc (kèm người thực hiện), cùng người thực hiện, phụ thuộc và Sprint của công việc cha.<br>5. Hệ thống trả về chi tiết công việc, trong đó có danh sách công việc con.<br>6. Giao diện hiển thị mục "Công việc con (đã xong/tổng)", phần trăm hoàn thành, thanh tiến độ và từng dòng: ô đánh dấu, tên (gạch ngang nếu đã xong), hạn chót, tên người thực hiện. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu không tìm thấy công việc (không tồn tại hoặc đã bị xoá), hệ thống báo "Không tìm thấy công việc yêu cầu".<br>+ 3.2. Nếu dự án không tồn tại hoặc đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.3. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 6.1. Nếu công việc chưa có công việc con, giao diện chỉ hiện tiêu đề "Công việc con (0/0)" và ô thêm (nếu actor có quyền). |

**Hình 65: Lược đồ tuần tự "Xem danh sách Subtask"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.9.2. Xem danh sách Subtask".

### Giải thích code

**Điểm đáng chú ý:**
- **Giao diện không gọi API danh sách riêng:** backend có `GET /tasks/{taskId}/subtasks` (`getSubtasks`) và `taskApi.getSubtasks`, nhưng không nơi nào trong `src` gọi hàm này. Danh sách luôn lấy từ `GET /tasks/{taskId}` (`TaskDetailResponse.subtasks`, xem bảng 48). Vì vậy bảng và sơ đồ này vẽ theo đường chi tiết công việc; endpoint riêng chỉ còn để gọi trực tiếp.
- **Chỉ cần là thành viên:** như xem chi tiết, không đòi là người thực hiện; không gọi `requireWritable` nên xem được cả khi dự án lưu trữ hoặc tạm đình chỉ.
- **Người thực hiện đã rời dự án bị ẩn:** `toSubtaskResponse` chỉ trả `assignee` nếu công việc con đã "Hoàn thành" hoặc người đó còn là thành viên hoạt động; ngược lại để trống (hiện như chưa gán). Công việc con đã xong giữ tên người làm dù họ đã rời dự án.
- **Số liệu "x/y" ở thẻ:** `TaskResponse` có `totalSubtasks`/`doneSubtasks` (đếm trong truy vấn gom nhóm) cho thẻ Kanban và danh sách; chi tiết công việc tự đếm lại từ danh sách.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "task", "subtask", "user", "project_member".

---

**Bảng 66: Đặc tả chức năng "Cập nhật Subtask"**

| [66] | Cập nhật Subtask (Update subtask) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor nhấn ô đánh dấu ở dòng một công việc con để chuyển giữa "Cần làm" và "Hoàn thành". |
| **Description** | Use case này cho phép đổi trạng thái của công việc con giữa "Cần làm" và "Hoàn thành". Hệ thống còn cho phép sửa tên, hạn chót và người thực hiện, nhưng giao diện hiện chỉ cung cấp việc đổi trạng thái. |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian) và là Trưởng dự án, người thực hiện công việc cha hoặc người thực hiện công việc con.<br>- Công việc con và công việc cha chưa bị xoá; dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Công việc con được lưu với thông tin mới (trạng thái "Cần làm" hoặc "Hoàn thành").<br>- Hệ thống ghi nhật ký hoạt động "Cập nhật công việc con" và phát sự kiện thời gian thực để thẻ công việc cha cập nhật số công việc con đã xong.<br>- Giao diện cập nhật dòng, bộ đếm "đã xong/tổng" và thanh tiến độ. |
| **Main Flow** | 1. Actor nhấn ô đánh dấu ở một công việc con.<br>2. Giao diện xác định trạng thái mới (đang "Cần làm" thì thành "Hoàn thành" và ngược lại) và gửi yêu cầu cập nhật công việc con.<br>3. Hệ thống tìm công việc con và công việc cha chưa xoá, tìm dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là thành viên của dự án.<br>4. Hệ thống kiểm tra actor là Trưởng dự án (hoặc Chủ sở hữu), người thực hiện công việc cha hoặc người thực hiện công việc con.<br>5. Hệ thống áp dụng các trường có gửi lên:<br>- Tên (nếu không trống, bỏ khoảng trắng đầu và cuối) và hạn chót.<br>- Trạng thái: chỉ nhận "Cần làm" hoặc "Hoàn thành".<br>- Người thực hiện: kiểm tra là thành viên hoạt động của dự án, chưa bị khoá.<br>6. Hệ thống lưu, ghi nhật ký hoạt động và phát sự kiện thời gian thực "cập nhật công việc".<br>7. Hệ thống trả về công việc con; giao diện cập nhật dòng, tính lại bộ đếm, thanh tiến độ và báo công việc cha đã thay đổi. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu không tìm thấy công việc con, hệ thống báo "Không tìm thấy công việc con".<br>+ 3.2. Nếu dự án không tồn tại hoặc đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 3.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 3.5. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 4.1. Nếu actor không thuộc ba nhóm được phép, hệ thống báo "Bạn không có quyền cập nhật công việc con này".<br>+ 5.1. Nếu trạng thái khác "Cần làm" và "Hoàn thành", hệ thống báo "Trạng thái công việc con chỉ có thể là TODO hoặc DONE".<br>+ 5.2. Nếu người thực hiện mới không phải thành viên hoạt động, hệ thống báo "Người dùng không phải thành viên hoạt động trong dự án này"; nếu tài khoản bị khoá, báo "Không thể giao việc cho tài khoản đã bị khóa"; nếu không tìm thấy người dùng, báo "Không tìm thấy người dùng".<br>+ 7.1. Nếu có lỗi, giao diện hiện hộp báo nội dung lỗi hoặc "Lỗi cập nhật việc con"; dòng giữ nguyên trạng thái cũ. |

**Hình 66: Lược đồ tuần tự "Cập nhật Subtask"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.9.3. Cập nhật Subtask".

### Giải thích code

**Điểm đáng chú ý:**
- **API làm được nhiều hơn giao diện:** `PUT /subtasks/{id}` nhận `title`, `deadline`, `status`, `assigneeId`, nhưng `TaskDetailModal` chỉ gọi với `{ status }` (hàm `handleToggleSubtask`); không có ô sửa tên, hạn chót hay người thực hiện của công việc con sau khi tạo.
- **`null` nghĩa là "không đổi":** không gửi được `deadline` hay `assigneeId` rỗng để xoá; tên rỗng cũng bị bỏ qua. Vì vậy không thể bỏ hạn chót hoặc bỏ người thực hiện của công việc con qua API này.
- **Quyền rộng hơn Tạo và Xóa:** ngoài Trưởng dự án và người thực hiện công việc cha, **người thực hiện công việc con** cũng cập nhật được (`isSubtaskAssignee`), nhưng giao diện chỉ bật ô đánh dấu khi `canEdit` (Trưởng dự án hoặc người thực hiện công việc cha), nên người chỉ được giao công việc con thì phải gọi thẳng API.
- **Trạng thái công việc con chỉ có hai giá trị** (`TODO`, `DONE`), khác công việc có năm. Không có máy trạng thái hay cảnh báo mềm. Việc đánh dấu xong hết công việc con **không** tự đổi trạng thái công việc cha; ngược lại, khi chuyển công việc cha sang "Hoàn thành" mà còn công việc con chưa xong, hệ thống chỉ cảnh báo (BR-TASK-03, xem bảng 50).
- **Nhật ký không phân biệt:** mọi cập nhật (đổi trạng thái, tên, hạn chót, người) đều ghi `SUBTASK_STATUS_CHANGED` với nội dung "Cập nhật công việc con: <tên>", `entityType = "TASK"`.
- **Người thực hiện mới không được thông báo;** sự kiện `TASK_UPDATED` phát chưa chờ commit (#113).
- **Thứ tự kiểm tra lệch thường lệ (#116):** ba thao tác ghi của Subtask gọi `requireWritable` **trước** `requireProjectMember`, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403.
- **Side effect:** nhật ký `SUBTASK_STATUS_CHANGED`, WebSocket `TASK_UPDATED`. **Bảng liên quan:** ghi "subtask", "activity_log"; đọc "task", "task_assignee", "project_member", "user".

---

**Bảng 67: Đặc tả chức năng "Xóa Subtask"**

| [67] | Xóa Subtask (Delete subtask) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor rê chuột vào dòng một công việc con và nhấn nút "×". |
| **Description** | Use case này cho phép Trưởng dự án, Chủ sở hữu hoặc người thực hiện công việc cha xoá một công việc con. |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên hoạt động của dự án (hoặc Chủ sở hữu không gian) và là Trưởng dự án hoặc người thực hiện của công việc cha.<br>- Công việc con và công việc cha chưa bị xoá; dự án và không gian không bị tạm đình chỉ; dự án chưa lưu trữ. |
| **Post-Conditions** | - Công việc con bị xoá hẳn khỏi cơ sở dữ liệu.<br>- Hệ thống ghi nhật ký hoạt động "Xóa công việc con" và phát sự kiện thời gian thực để thẻ công việc cha cập nhật số công việc con.<br>- Giao diện bỏ dòng, cập nhật bộ đếm và thanh tiến độ. |
| **Main Flow** | 1. Actor nhấn nút "×" ở dòng công việc con.<br>2. Giao diện hiện hộp xác nhận "Bạn có chắc chắn muốn xóa công việc con này không?"; actor xác nhận.<br>3. Giao diện gửi yêu cầu xoá công việc con.<br>4. Hệ thống tìm công việc con và công việc cha chưa xoá, tìm dự án, kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ, rồi kiểm tra actor là thành viên của dự án.<br>5. Hệ thống kiểm tra actor là Trưởng dự án (hoặc Chủ sở hữu) hoặc người thực hiện của công việc cha.<br>6. Hệ thống xoá công việc con, ghi nhật ký hoạt động và phát sự kiện thời gian thực "cập nhật công việc".<br>7. Hệ thống trả về kết quả thành công; giao diện bỏ dòng, tính lại bộ đếm, thanh tiến độ và báo công việc cha đã thay đổi. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu không tìm thấy công việc con, hệ thống báo "Không tìm thấy công việc con".<br>+ 4.2. Nếu dự án không tồn tại hoặc đã bị xoá, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.4. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 4.5. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 5.1. Nếu actor không phải Trưởng dự án (hoặc Chủ sở hữu) cũng không phải người thực hiện của công việc cha, hệ thống báo "Bạn không có quyền xóa công việc con này".<br>+ 7.1. Nếu có lỗi, giao diện hiện hộp báo nội dung lỗi hoặc "Lỗi khi xóa việc con"; công việc con vẫn còn. |

**Hình 67: Lược đồ tuần tự "Xóa Subtask"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.9.4. Xóa Subtask".

### Giải thích code

**Điểm đáng chú ý:**
- **Xoá cứng, không khôi phục:** `subtaskRepository.delete(subtask)` xoá hẳn dòng (khác Task xoá mềm); chỉ nhật ký hoạt động còn lưu tên công việc con. Công việc con của Task đã xoá mềm coi như không tồn tại: `getValidSubtask` báo 404 "Không tìm thấy công việc con" (#21).
- **Người thực hiện công việc con không xoá được** công việc con của mình nếu không phải người thực hiện công việc cha (khác bảng 66); `deleteSubtask` không có `isSubtaskAssignee`.
- **Nút "×" chỉ hiện khi rê chuột** (`opacity-0 group-hover:opacity-100`) và với người có `canEdit`, nên trên màn hình cảm ứng khó thấy.
- **Thứ tự kiểm tra lệch thường lệ (#116):** ba thao tác ghi của Subtask gọi `requireWritable` **trước** `requireProjectMember`, nên người không thuộc dự án nhận lỗi "đã lưu trữ"/"tạm đình chỉ" trước lỗi 403.
- **Side effect:** nhật ký `SUBTASK_DELETED` (sau commit), WebSocket `TASK_UPDATED` (chưa chờ commit, #113). **Bảng liên quan:** ghi "subtask" (xoá), "activity_log"; đọc "task", "task_assignee", "project_member".

---
