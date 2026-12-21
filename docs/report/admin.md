# Báo cáo đặc tả chức năng: Module Quản trị hệ thống (admin)

---

**Bảng 70: Đặc tả chức năng "Xem tổng quan hệ thống"**

| [70] | Xem tổng quan hệ thống (View system overview) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor mở khu vực quản trị (trang Tổng quan) hoặc nhấn "Làm mới số liệu". |
| **Description** | Use case này cho phép Admin xem nhanh số liệu ở cấp toàn hệ thống: số người dùng (tổng, đang hoạt động, bị khoá), số không gian làm việc, số dự án (đang chạy, đã lưu trữ) và số công việc. Số liệu bỏ qua mọi dữ liệu đã xoá. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống. |
| **Post-Conditions** | - Giao diện hiển thị các thẻ số liệu mới nhất.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở khu vực quản trị; trang Tổng quan là trang đầu tiên.<br>2. Hệ thống kiểm tra tài khoản đang đăng nhập có vai trò quản trị hệ thống, đồng thời làm mới thông tin tài khoản từ máy chủ.<br>3. Giao diện yêu cầu số liệu tổng quan.<br>4. Hệ thống đếm:<br>- Người dùng: tổng số, đang hoạt động, bị khoá, quản trị viên.<br>- Không gian làm việc chưa xoá.<br>- Dự án (đang chạy, đã lưu trữ) và công việc chưa xoá, thuộc không gian làm việc chưa xoá.<br>5. Giao diện hiển thị các thẻ số liệu cùng hai lối tắt sang trang quản lý người dùng và trang không gian làm việc, dự án.<br>6. Actor có thể nhấn "Làm mới số liệu" để tải lại. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 1.1. Nếu chưa đăng nhập, hệ thống chuyển tới trang đăng nhập.<br>+ 2.1. Nếu tài khoản không phải quản trị hệ thống, giao diện hiện trang "403 - Quyền truy cập bị từ chối" kèm nút đăng xuất và nút quay lại không gian làm việc.<br>+ 4.1. Nếu không tải được số liệu, giao diện báo "Không thể tải số liệu thống kê hệ thống" hoặc nội dung lỗi từ hệ thống. |

**Hình 70: Lược đồ tuần tự "Xem tổng quan hệ thống"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.1. Xem tổng quan hệ thống".

### Giải thích code

- **Quyền:** `AdminController` có `@PreAuthorize("hasRole('SYSTEM_ADMIN')")` ở cấp class. Vai trò được đọc lại từ CSDL ở mỗi yêu cầu (`JwtAuthenticationFilter`), nên vừa nâng hoặc hạ quyền là có hiệu lực ngay. Ở frontend, `features/admin/components/AdminGuard.tsx` chặn bằng trang 403 và luôn gọi `/auth/me` để làm mới vai trò.
- **Số liệu:** `AdminServiceImpl.getSystemOverview` dùng `ProjectRepository.countVisible / countVisibleByStatus` và `TaskRepository.countVisible` để chỉ đếm dự án, công việc chưa xoá và thuộc workspace chưa xoá (#47). Số người dùng đếm trực tiếp (`count`, `countByStatus`, `countBySystemRole`).
- **Lệch giao diện:** API trả thêm `systemAdmins` (số quản trị viên) nhưng `AdminOverviewPage.tsx` không hiển thị trường này.
- **Side effect:** không có (chỉ đọc, không ghi nhật ký, không thông báo).

---

**Bảng 71: Đặc tả chức năng "Xem danh sách người dùng"**

| [71] | Xem danh sách người dùng (View user list) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor chọn "Người dùng" ở menu quản trị, hoặc đổi từ khoá, bộ lọc, trang trên danh sách. |
| **Description** | Use case này cho phép Admin xem toàn bộ tài khoản trong hệ thống kèm họ tên, email, vai trò hệ thống, trạng thái, số không gian làm việc và số dự án đang tham gia, ngày tạo. Danh sách tìm được theo họ tên hoặc email, lọc theo trạng thái và vai trò, hiển thị 15 dòng mỗi trang, tài khoản mới tạo xếp trước. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống. |
| **Post-Conditions** | - Giao diện hiển thị danh sách đúng với từ khoá, bộ lọc và trang đã chọn.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở trang "Quản lý người dùng & Kiểm toán phân quyền".<br>2. Giao diện yêu cầu danh sách (trang đầu, 15 dòng, chưa lọc).<br>3. Hệ thống kiểm tra tài khoản có vai trò quản trị hệ thống.<br>4. Hệ thống tìm tài khoản theo từ khoá (họ tên hoặc email, không phân biệt hoa thường), trạng thái và vai trò, rồi đếm số không gian làm việc và số dự án đang tham gia cho cả trang.<br>5. Giao diện hiển thị bảng người dùng; dòng của chính actor có nhãn "Bạn", tài khoản bị khoá có nhãn "Bị khóa".<br>6. Actor nhập từ khoá, chọn bộ lọc, nhấn "Đặt lại" / "Làm mới" hoặc chuyển trang; giao diện lặp lại từ bước 2. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 2.1. Nếu không tải được danh sách, giao diện báo "Không thể tải danh sách người dùng" hoặc nội dung lỗi từ hệ thống.<br>+ 3.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 4.1. Nếu không có tài khoản nào phù hợp, giao diện báo "Không tìm thấy tài khoản người dùng nào phù hợp với bộ lọc." |

**Hình 71: Lược đồ tuần tự "Xem danh sách người dùng"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.2. Xem danh sách người dùng".

### Giải thích code

- **Tìm kiếm:** `UserRepository.searchUsers` so khớp `LOWER(fullName)` hoặc `LOWER(email)` với `LIKE %từ khoá%`, sắp xếp `createdAt DESC`. Từ khoá rỗng hoặc toàn khoảng trắng coi như không lọc.
- **Phân trang:** `AdminServiceImpl.getUsers` ép trang không âm và cỡ trang trong khoảng 1 đến 100 (giao diện cố định 15, API mặc định 20). Kết quả trả nguyên `Page<T>` của Spring (`content, totalElements, totalPages...`).
- **Số đếm không N+1:** số workspace và dự án đếm theo lô cho cả trang bằng `countActiveGroupedByUserIdIn` (#47); dòng thuộc workspace hoặc dự án đã xoá không tính.
- **Side effect:** không có.

---

**Bảng 72: Đặc tả chức năng "Xem chi tiết người dùng"**

| [72] | Xem chi tiết người dùng (View user details) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor nhấn biểu tượng "Kiểm toán vai trò & Xem chi tiết" ở một dòng trong danh sách người dùng. |
| **Description** | Use case này cho phép Admin xem hồ sơ một tài khoản cùng danh sách không gian làm việc và dự án mà tài khoản đó tham gia (kèm vai trò, trạng thái, ngày gia nhập) để kiểm toán phân quyền hoặc bàn giao khi thu hồi tài khoản. Chế độ chỉ đọc, Admin không xem được nội dung công việc, trò chuyện hay cuộc họp. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống.<br>- Tài khoản cần xem có trong hệ thống. |
| **Post-Conditions** | - Cửa sổ chi tiết hiển thị hồ sơ và hai danh sách không gian làm việc, dự án.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor nhấn biểu tượng kiểm toán ở dòng của một người dùng.<br>2. Giao diện mở cửa sổ chi tiết và yêu cầu hồ sơ của tài khoản đó.<br>3. Hệ thống kiểm tra tài khoản đang đăng nhập có vai trò quản trị hệ thống và tìm tài khoản được chọn.<br>4. Hệ thống lấy mọi dòng thành viên không gian làm việc và dự án của tài khoản (kể cả đã rời), kèm tên, vai trò, trạng thái và ngày gia nhập.<br>5. Giao diện hiển thị họ tên, email, trạng thái, vai trò hệ thống, ngày tạo, hai bảng không gian làm việc và dự án, cùng ghi chú "Chế độ kiểm toán chỉ đọc".<br>6. Actor xem rồi nhấn "Đóng"; tại đây actor cũng có thể khoá, mở khoá hoặc đổi vai trò tài khoản (các use case riêng). |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 2.1. Nếu không tải được, cửa sổ báo "Không thể tải chi tiết người dùng" hoặc nội dung lỗi từ hệ thống.<br>+ 3.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 3.2. Nếu không tìm thấy tài khoản, hệ thống báo "Không tìm thấy thông tin tài khoản người dùng". |

**Hình 72: Lược đồ tuần tự "Xem chi tiết người dùng"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.3. Xem chi tiết người dùng".

### Giải thích code

- **Hồ sơ phân quyền đầy đủ:** `AdminServiceImpl.getUserDetail` dùng `findAllByUserIdWithWorkspace` và `findAllByUserIdWithProject` lấy **mọi** dòng thành viên, kể cả trạng thái đã rời và cả của workspace hoặc dự án đã xoá mềm. Giao diện (`AdminUserAuditModal.tsx`) hiện "Đã rời" cho dòng không còn hoạt động. Vì vậy số dòng ở đây có thể lớn hơn số workspace, dự án ở danh sách người dùng (chỉ đếm dòng đang hoạt động).
- **Giới hạn theo SRS 3.12.4:** chỉ trả siêu dữ liệu (tên, vai trò, ngày gia nhập), không có API nào cho Admin đọc nội dung Task, Chat hay Meeting.
- **Side effect:** không có. Hàm này cũng được dùng lại để trả kết quả sau khi khoá, mở khoá hoặc đổi vai trò.

---

**Bảng 73: Đặc tả chức năng "Khoá / Mở khoá tài khoản"**

| [73] | Khoá / Mở khoá tài khoản (Lock / unlock account) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor nhấn biểu tượng khoá hoặc mở khoá ở một dòng trong danh sách người dùng, hoặc nút "Khóa tài khoản" / "Mở khóa tài khoản" trong cửa sổ chi tiết. |
| **Description** | Use case này cho phép Admin vô hiệu hoá tạm thời một tài khoản (không đăng nhập hay dùng hệ thống được) hoặc khôi phục lại. Dữ liệu của tài khoản (công việc, trò chuyện, tư cách thành viên) được giữ nguyên. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống.<br>- Tài khoản cần khoá hoặc mở khoá không phải tài khoản của chính actor. |
| **Post-Conditions** | - Trạng thái tài khoản được đổi (đang hoạt động ↔ bị khoá).<br>- Nếu khoá: tài khoản bị chặn mọi yêu cầu tiếp theo và các kết nối thời gian thực đang mở bị đóng.<br>- Nếu mở khoá: tài khoản nhận thông báo "Tài khoản đã được mở khóa".<br>- Một dòng được ghi vào nhật ký quản trị. |
| **Main Flow** | 1. Actor nhấn biểu tượng khoá hoặc mở khoá ở dòng của một người dùng.<br>2. Giao diện hiện hộp xác nhận "Xác nhận khóa tài khoản?" hoặc "Xác nhận mở khóa tài khoản?".<br>3. Actor xác nhận; giao diện gửi yêu cầu đổi trạng thái.<br>4. Hệ thống kiểm tra quyền quản trị hệ thống, kiểm tra tài khoản không phải của chính actor và tìm tài khoản được chọn.<br>5. Nếu khoá một quản trị viên, hệ thống kiểm tra vẫn còn ít nhất một quản trị viên khác đang hoạt động.<br>6. Hệ thống đổi trạng thái tài khoản; nếu khoá thì đóng các kết nối thời gian thực đang mở của tài khoản sau khi lưu xong.<br>7. Nếu trạng thái thật sự thay đổi, hệ thống ghi nhật ký quản trị (trạng thái cũ → mới); nếu là mở khoá thì gửi thông báo cho tài khoản.<br>8. Giao diện hiện hộp thông báo kết quả và làm mới thông tin tài khoản. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 1.1. Ở dòng của chính actor không có nút khoá; nếu vẫn thao tác, giao diện báo "Bạn không thể tự khóa tài khoản của chính mình."<br>+ 4.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 4.2. Nếu đích là chính actor, hệ thống báo "Bạn không thể tự khóa tài khoản của chính mình".<br>+ 4.3. Nếu không tìm thấy tài khoản, hệ thống báo "Không tìm thấy tài khoản người dùng".<br>+ 5.1. Nếu đó là quản trị viên đang hoạt động cuối cùng, hệ thống báo "Hệ thống phải còn ít nhất một Quản trị viên hệ thống đang hoạt động".<br>+ 8.1. Nếu thao tác lỗi, giao diện báo "Thao tác ... thất bại" hoặc nội dung lỗi từ hệ thống. |

**Hình 73: Lược đồ tuần tự "Khoá / Mở khoá tài khoản"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.4. Khoá / Mở khoá tài khoản".

### Giải thích code

- **Một API cho hai việc:** `PATCH /admin/users/{id}/status` nhận `{status}`; thông báo kết quả phụ thuộc giá trị (`AdminController.updateUserStatus`). Khoá một tài khoản đã khoá hoặc mở khoá một tài khoản đang hoạt động không ghi nhật ký và không gửi thông báo (`oldStatus != newStatus`), nhưng lệnh đóng kết nối vẫn chạy khi đích là `LOCKED`.
- **Tác động của khoá:** `JwtAuthenticationFilter` và `WebSocketAuthInterceptor` chặn tài khoản `LOCKED`; `WebSocketSessionRegistry.closeUserSessions` đóng kết nối đang mở **sau khi commit** (#46). Đăng nhập, làm mới token của tài khoản bị khoá cũng bị `AuthServiceImpl` từ chối. Tư cách thành viên và công việc đã giao vẫn còn, nhưng không thể giao thêm, mời, thêm vào dự án hay để AI gợi ý tài khoản đã khoá (#46).
- **Quản trị viên cuối cùng (#46):** `requireAnotherActiveAdmin` khoá hàng (`PESSIMISTIC_WRITE`, `ORDER BY id`) của mọi quản trị viên trước khi kiểm tra, nên hai admin khoá nhau cùng lúc phải xếp hàng; lỗi trả 409.
- **Side effect:** ghi `AdminAuditLog` (`USER_LOCKED` / `USER_UNLOCKED`, chi tiết "ACTIVE → LOCKED") trong cùng giao dịch; thông báo `ACCOUNT_UNLOCKED` chỉ khi mở khoá. Khoá không gửi thông báo cho người bị khoá vì tài khoản bị chặn.

---

**Bảng 74: Đặc tả chức năng "Đổi vai trò hệ thống"**

| [74] | Đổi vai trò hệ thống (Change system role) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor mở cửa sổ chi tiết người dùng và nhấn "Nâng lên System Admin" hoặc "Hạ quyền xuống User". |
| **Description** | Use case này cho phép Admin nâng một người dùng thường thành quản trị hệ thống hoặc hạ một quản trị viên xuống người dùng thường. Vai trò mới có hiệu lực ngay ở lần yêu cầu kế tiếp của tài khoản đó. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống.<br>- Tài khoản cần đổi vai trò không phải tài khoản của chính actor. |
| **Post-Conditions** | - Vai trò hệ thống của tài khoản được đổi.<br>- Tài khoản nhận thông báo "Vai trò hệ thống đã thay đổi".<br>- Một dòng được ghi vào nhật ký quản trị. |
| **Main Flow** | 1. Actor mở cửa sổ chi tiết của một người dùng (xem "Xem chi tiết người dùng").<br>2. Actor nhấn "Nâng lên System Admin" (nếu tài khoản là người dùng thường) hoặc "Hạ quyền xuống User" (nếu là quản trị viên).<br>3. Giao diện hiện hộp xác nhận "Xác nhận đổi vai trò hệ thống?"; actor xác nhận.<br>4. Giao diện gửi yêu cầu đổi vai trò.<br>5. Hệ thống kiểm tra quyền quản trị hệ thống, kiểm tra tài khoản không phải của chính actor và tìm tài khoản được chọn.<br>6. Nếu hạ quyền một quản trị viên, hệ thống kiểm tra vẫn còn ít nhất một quản trị viên khác đang hoạt động.<br>7. Hệ thống đổi vai trò; nếu vai trò thật sự thay đổi thì ghi nhật ký quản trị (vai trò cũ → mới) và gửi thông báo cho tài khoản.<br>8. Giao diện cập nhật hồ sơ trong cửa sổ, làm mới danh sách và hiện hộp thông báo kết quả. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 1.1. Nếu actor đang xem chính tài khoản của mình, cửa sổ không có nút đổi vai trò mà chỉ ghi chú một số thao tác quản trị bản thân bị giới hạn.<br>+ 5.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 5.2. Nếu đích là chính actor, hệ thống báo "Bạn không thể tự thay đổi vai trò hệ thống của chính mình".<br>+ 5.3. Nếu không tìm thấy tài khoản, hệ thống báo "Không tìm thấy tài khoản người dùng".<br>+ 6.1. Nếu đó là quản trị viên đang hoạt động cuối cùng, hệ thống báo "Hệ thống phải còn ít nhất một Quản trị viên hệ thống đang hoạt động".<br>+ 8.1. Nếu thao tác lỗi, cửa sổ báo "Cập nhật vai trò thất bại" hoặc nội dung lỗi từ hệ thống. |

**Hình 74: Lược đồ tuần tự "Đổi vai trò hệ thống"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.5. Đổi vai trò hệ thống".

### Giải thích code

- **Chỉ có ở cửa sổ chi tiết:** nút đổi vai trò nằm trong `AdminUserAuditModal.tsx`, không có ở danh sách người dùng. Nút bị ẩn với chính actor (`isSelf`), backend vẫn chặn riêng.
- **Hạ quyền kiểm "quản trị viên khác đang hoạt động":** `requireAnotherActiveAdmin` chỉ chạy khi vai trò cũ là `SYSTEM_ADMIN` và vai trò mới khác. Nâng quyền không bị giới hạn. Một quản trị viên đang `LOCKED` không được tính là "còn lại".
- **Phân quyền hai tầng:** đây là vai trò cấp hệ thống (`SystemRole`), không ảnh hưởng vai trò trong workspace hay dự án.
- **Side effect:** ghi `AdminAuditLog` `USER_ROLE_CHANGED` và thông báo `SYSTEM_ROLE_CHANGED` (nội dung ghi tên enum, ví dụ "đã được đổi thành SYSTEM_ADMIN"). Chọn lại đúng vai trò hiện tại thì không ghi nhật ký và không thông báo.

---

**Bảng 75: Đặc tả chức năng "Xoá tài khoản"**

| [75] | Xoá tài khoản (Delete account) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor nhấn biểu tượng xoá tài khoản ở một dòng trong danh sách người dùng. |
| **Description** | Use case này cho phép Admin xoá vĩnh viễn một tài khoản chưa phát sinh dữ liệu lịch sử. Tài khoản đã có công việc, trò chuyện hoặc cuộc họp không xoá được; khi đó Admin dùng chức năng khoá tài khoản. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống.<br>- Tài khoản cần xoá không phải tài khoản của chính actor.<br>- Tài khoản không phải chủ sở hữu duy nhất của không gian làm việc nào, cũng không phải trưởng dự án duy nhất của dự án nào. |
| **Post-Conditions** | - Tài khoản và mọi tư cách thành viên của tài khoản bị xoá khỏi hệ thống.<br>- Các kết nối thời gian thực đang mở của tài khoản bị đóng.<br>- Một dòng được ghi vào nhật ký quản trị. |
| **Main Flow** | 1. Actor nhấn biểu tượng xoá ở dòng của một người dùng.<br>2. Giao diện hiện hộp xác nhận "Xác nhận xóa tài khoản vĩnh viễn?" kèm lưu ý tài khoản có dữ liệu lịch sử sẽ không xoá được.<br>3. Actor nhấn "Xác nhận xóa"; giao diện gửi yêu cầu xoá.<br>4. Hệ thống kiểm tra quyền quản trị hệ thống, kiểm tra tài khoản không phải của chính actor và tìm tài khoản được chọn.<br>5. Hệ thống kiểm tra tài khoản không phải chủ sở hữu duy nhất của không gian làm việc nào và không phải trưởng dự án duy nhất của dự án nào (chỉ xét không gian làm việc, dự án chưa xoá).<br>6. Nếu xoá một quản trị viên, hệ thống kiểm tra vẫn còn ít nhất một quản trị viên khác đang hoạt động.<br>7. Hệ thống ghi nhật ký quản trị (email và họ tên của tài khoản bị xoá).<br>8. Hệ thống xoá các lời mời họp mà tài khoản chưa từng vào phòng, mọi tư cách thành viên dự án và không gian làm việc của tài khoản, rồi xoá tài khoản và đóng các kết nối thời gian thực đang mở.<br>9. Giao diện báo thành công và làm mới danh sách. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 2.1. Nếu actor nhấn "Hủy bỏ", hộp xác nhận đóng và không có gì thay đổi.<br>+ 4.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 4.2. Nếu đích là chính actor, hệ thống báo "Bạn không thể tự xóa tài khoản của chính mình".<br>+ 4.3. Nếu không tìm thấy tài khoản, hệ thống báo "Không tìm thấy tài khoản người dùng".<br>+ 5.1. Nếu tài khoản là chủ sở hữu duy nhất của một không gian làm việc, hệ thống báo "Không thể xóa tài khoản đang là chủ sở hữu (Owner) duy nhất của Workspace. Vui lòng chuyển giao quyền sở hữu trước."<br>+ 5.2. Nếu tài khoản là trưởng dự án duy nhất của một dự án, hệ thống báo "Không thể xóa tài khoản đang là Trưởng dự án duy nhất của Dự án. Vui lòng chỉ định Trưởng dự án khác trước."<br>+ 6.1. Nếu đó là quản trị viên đang hoạt động cuối cùng, hệ thống báo "Hệ thống phải còn ít nhất một Quản trị viên hệ thống đang hoạt động".<br>+ 8.1. Nếu tài khoản đã có dữ liệu lịch sử (công việc, trò chuyện, cuộc họp...), hệ thống hoàn tác toàn bộ (kể cả dòng nhật ký) và báo "Không thể xóa vĩnh viễn tài khoản do có ràng buộc dữ liệu lịch sử (Task, Chat, Cuộc họp...). Bạn hãy sử dụng tính năng Khóa tài khoản (Lock) để vô hiệu hóa tài khoản an toàn." |

**Hình 75: Lược đồ tuần tự "Xoá tài khoản"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.6. Xoá tài khoản".

### Giải thích code

- **Thực tế chỉ xoá được tài khoản "sạch":** các khoá ngoại `ON DELETE RESTRICT` (người thực hiện công việc, người gửi tin nhắn, người tổ chức cuộc họp, người đã vào phòng họp, nhật ký hoạt động) làm `userRepository.flush()` ném `DataIntegrityViolationException`; `AdminServiceImpl.deleteUser` bắt lại và đổi thành `AppException` 400, giao dịch rollback nên dòng nhật ký `USER_DELETED` ghi trước đó cũng mất.
- **Thứ tự kiểm tra:** tự xoá, không tìm thấy, Owner duy nhất (`findWorkspaceIdsWhereUserIsSoleOwner`), trưởng dự án duy nhất (`findProjectIdsWhereUserIsSoleManager`, #47), quản trị viên cuối cùng (409, #46), rồi mới ghi nhật ký và xoá.
- **Dữ liệu đi kèm:** `MeetingParticipantRepository.deleteNeverJoinedByUserId` (lời mời chưa vào phòng, `joinedAt IS NULL`), `deleteAllByUserId` cho thành viên dự án và workspace (kể cả của dự án, workspace đã xoá mềm, #47). Thông báo, lượt nhắc tên, lời mời đã gửi xoá theo `CASCADE`; `assignee_id` của subtask đặt về `NULL`.
- **Nhật ký quản trị giữ lại thông tin:** `AdminAuditLog.adminEmail` lưu ảnh chụp email; `adminId` là FK `SET NULL`; `targetId` không có FK nên dòng nhật ký của tài khoản đã xoá vẫn đọc được.
- **Side effect:** đóng kết nối thời gian thực qua `WebSocketSessionRegistry.closeUserSessions` sau commit; không gửi thông báo.

---

**Bảng 76: Đặc tả chức năng "Xem danh sách không gian làm việc"**

| [76] | Xem danh sách không gian làm việc (View workspace list) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor chọn "Không gian & Dự án" ở menu quản trị, hoặc đổi từ khoá, bộ lọc, trang ở thẻ "Không gian làm việc". |
| **Description** | Use case này cho phép Admin xem mọi không gian làm việc chưa xoá trong hệ thống kèm chủ sở hữu, số thành viên, số dự án và trạng thái bị đình chỉ (nếu có). Danh sách tìm được theo tên hoặc mô tả, lọc theo trạng thái đình chỉ, hiển thị 12 dòng mỗi trang, không gian mới tạo xếp trước. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống. |
| **Post-Conditions** | - Giao diện hiển thị danh sách đúng với từ khoá, bộ lọc và trang đã chọn.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở trang "Không gian & Dự án"; thẻ "Không gian làm việc" được chọn sẵn.<br>2. Giao diện yêu cầu danh sách (trang đầu, 12 dòng, chưa lọc).<br>3. Hệ thống kiểm tra tài khoản có vai trò quản trị hệ thống.<br>4. Hệ thống tìm không gian làm việc chưa xoá theo từ khoá (tên hoặc mô tả) và bộ lọc đình chỉ, rồi lấy chủ sở hữu, số thành viên đang hoạt động và số dự án chưa xoá cho cả trang.<br>5. Giao diện hiển thị bảng gồm tên, chủ sở hữu, số thành viên, số dự án và trạng thái; không gian bị đình chỉ hiện kèm lý do.<br>6. Actor nhập từ khoá, chọn bộ lọc đình chỉ hoặc chuyển trang; giao diện lặp lại từ bước 2. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 2.1. Nếu không tải được danh sách, giao diện báo "Không thể tải danh sách không gian làm việc" hoặc nội dung lỗi từ hệ thống.<br>+ 3.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 4.1. Nếu không có không gian nào phù hợp, giao diện báo "Không tìm thấy không gian làm việc nào". |

**Hình 76: Lược đồ tuần tự "Xem danh sách không gian làm việc"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.7. Xem danh sách không gian làm việc".

### Giải thích code

- **Bộ lọc đình chỉ:** `WorkspaceRepository.searchWorkspacesForAdmin` nhận `suspended` là `true`, `false` hoặc rỗng (tất cả), so với `suspendedAt IS [NOT] NULL`; không gian đã xoá mềm (`deletedAt`) bị loại.
- **Chủ sở hữu:** lấy từ dòng thành viên `OWNER` đang hoạt động (`findByWorkspaceIdInAndRoleAndStatusWithUser`); không có thì hiện "Chưa có chủ sở hữu". Số thành viên và số dự án đếm theo lô cho cả trang (#47).
- **Phân trang:** giao diện 12 dòng, API mặc định 15, cỡ trang bị ép trong khoảng 1 đến 100.
- **Side effect:** không có.

---

**Bảng 77: Đặc tả chức năng "Xem danh sách dự án"**

| [77] | Xem danh sách dự án (View project list) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor chuyển sang thẻ "Dự án" ở trang "Không gian & Dự án", hoặc đổi từ khoá, bộ lọc, trang ở thẻ này. |
| **Description** | Use case này cho phép Admin xem mọi dự án chưa xoá trong hệ thống kèm không gian làm việc, trạng thái dự án, số thành viên, số công việc và trạng thái bị đình chỉ (nếu có). Danh sách tìm được theo tên hoặc mô tả, lọc theo trạng thái đình chỉ, hiển thị 12 dòng mỗi trang. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống. |
| **Post-Conditions** | - Giao diện hiển thị danh sách đúng với từ khoá, bộ lọc và trang đã chọn.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở trang "Không gian & Dự án" và chuyển sang thẻ "Dự án".<br>2. Giao diện yêu cầu danh sách dự án (trang đầu, 12 dòng, chưa lọc).<br>3. Hệ thống kiểm tra tài khoản có vai trò quản trị hệ thống.<br>4. Hệ thống tìm dự án chưa xoá, thuộc không gian làm việc chưa xoá, theo từ khoá (tên hoặc mô tả) và bộ lọc đình chỉ, rồi đếm số thành viên đang hoạt động và số công việc chưa xoá cho cả trang.<br>5. Giao diện hiển thị bảng gồm tên dự án, không gian làm việc, trạng thái, số thành viên, số công việc và trạng thái đình chỉ kèm lý do.<br>6. Actor nhập từ khoá, chọn bộ lọc đình chỉ hoặc chuyển trang; giao diện lặp lại từ bước 2. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 2.1. Nếu không tải được danh sách, giao diện báo "Không thể tải danh sách dự án" hoặc nội dung lỗi từ hệ thống.<br>+ 3.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 4.1. Nếu không có dự án nào phù hợp, giao diện báo "Không tìm thấy dự án nào". |

**Hình 77: Lược đồ tuần tự "Xem danh sách dự án"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.8. Xem danh sách dự án".

### Giải thích code

- **Lọc theo không gian chưa có trên giao diện:** `ProjectRepository.searchProjectsForAdmin` và `GET /admin/projects` nhận `workspaceId`, nhưng `AdminWorkspacesPage.tsx` không gửi tham số này. Giao diện chỉ có từ khoá và bộ lọc đình chỉ.
- **Dự án của workspace đã xoá** bị loại khỏi danh sách (`p.workspace.deletedAt IS NULL`, #47). Số thành viên và số công việc đếm theo lô cho cả trang.
- **Phân trang:** giao diện 12 dòng, API mặc định 15, cỡ trang ép trong khoảng 1 đến 100.
- **Side effect:** không có.

---

**Bảng 78: Đặc tả chức năng "Đình chỉ / Mở đình chỉ không gian làm việc"**

| [78] | Đình chỉ / Mở đình chỉ không gian làm việc (Suspend / unsuspend workspace) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor nhấn "Đình chỉ" hoặc "Khôi phục" ở một dòng trong thẻ "Không gian làm việc". |
| **Description** | Use case này cho phép Admin tạm đình chỉ một không gian làm việc (và vì vậy toàn bộ dự án trong đó) hoặc mở lại. Khi bị đình chỉ, mọi thao tác thay đổi dữ liệu trong không gian đó bị chặn nhưng vẫn xem được. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống.<br>- Không gian làm việc chưa bị xoá. |
| **Post-Conditions** | - Không gian làm việc được đánh dấu bị đình chỉ kèm lý do (hoặc được mở lại).<br>- Mọi thành viên đang hoạt động của không gian nhận thông báo.<br>- Một dòng được ghi vào nhật ký quản trị. |
| **Main Flow** | 1. Actor nhấn "Đình chỉ" (hoặc "Khôi phục" nếu không gian đang bị đình chỉ) ở dòng của một không gian làm việc.<br>2. Giao diện hiện hộp xác nhận; khi đình chỉ có thêm ô nhập lý do, điền sẵn "Tạm đình chỉ để kiểm tra quy chế hoặc theo yêu cầu bảo mật".<br>3. Actor chỉnh lý do (nếu muốn) rồi xác nhận; giao diện gửi yêu cầu.<br>4. Hệ thống kiểm tra quyền quản trị hệ thống và tìm không gian làm việc chưa xoá.<br>5. Nếu đình chỉ, hệ thống ghi thời điểm và lý do (để trống thì dùng "Quản trị viên hệ thống tạm đình chỉ"); nếu khôi phục, hệ thống xoá thời điểm và lý do đã ghi.<br>6. Hệ thống ghi nhật ký quản trị và gửi thông báo cho mọi thành viên đang hoạt động của không gian làm việc.<br>7. Giao diện hiện hộp thông báo kết quả ("Đã tạm đình chỉ ..." hoặc "Đã khôi phục hoạt động ...") và tải lại danh sách. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 3.1. Nếu lý do dài quá 255 ký tự, hệ thống báo "Lý do tối đa 255 ký tự".<br>+ 4.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 4.2. Nếu không tìm thấy không gian làm việc (hoặc đã bị xoá), hệ thống báo "Không tìm thấy Không gian làm việc".<br>+ 7.1. Nếu thao tác lỗi, giao diện báo "Thao tác đình chỉ thất bại" hoặc nội dung lỗi từ hệ thống. |

**Hình 78: Lược đồ tuần tự "Đình chỉ / Mở đình chỉ không gian làm việc"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.9. Đình chỉ / Mở đình chỉ không gian làm việc".

### Giải thích code

- **Một API cho hai việc:** `PATCH /admin/workspaces/{id}/suspension` nhận `{suspended, reason}` (`UpdateSuspensionRequest`: `suspended` bắt buộc, `reason` tối đa 255 ký tự). Khi khôi phục, giao diện không gửi lý do và backend xoá `suspendedAt`, `suspensionReason` bất kể giá trị gửi lên.
- **Hiệu lực:** `WorkspaceSecurityService.requireNotSuspended` chặn mọi thao tác ghi cấp workspace (#60); `ProjectSecurityService.requireWritable / requireNotSuspended / requireWorkspaceNotSuspended` chặn mọi thao tác ghi trong từng dự án của workspace, có khoá hàng để đình chỉ chờ các thao tác đang chạy (#8, #62). Quyền đọc không bị chặn và các kết nối thời gian thực đang mở **không** bị đóng.
- **Đình chỉ lại khi đang đình chỉ:** hệ thống không từ chối, mà ghi đè thời điểm và lý do mới, ghi thêm một dòng nhật ký và gửi lại thông báo.
- **Side effect:** `AdminAuditLog` `WORKSPACE_SUSPENDED` / `WORKSPACE_UNSUSPENDED` (chi tiết là lý do); thông báo `WORKSPACE_SUSPENDED` / `WORKSPACE_UNSUSPENDED` cho mọi thành viên `ACTIVE`, gửi từng người và lỗi của một người không làm hỏng thao tác (`AdminServiceImpl.notify`).

---

**Bảng 79: Đặc tả chức năng "Đình chỉ / Mở đình chỉ dự án"**

| [79] | Đình chỉ / Mở đình chỉ dự án (Suspend / unsuspend project) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor nhấn "Đình chỉ" hoặc "Khôi phục" ở một dòng trong thẻ "Dự án". |
| **Description** | Use case này cho phép Admin tạm đình chỉ một dự án hoặc mở lại. Khi bị đình chỉ, mọi thao tác thay đổi dữ liệu trong dự án (công việc, sprint, trò chuyện, cuộc họp...) bị chặn nhưng vẫn xem được; giao diện dự án hiện biểu ngữ báo đang bị đình chỉ. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống.<br>- Dự án chưa bị xoá và không gian làm việc chứa nó chưa bị xoá. |
| **Post-Conditions** | - Dự án được đánh dấu bị đình chỉ kèm lý do (hoặc được mở lại).<br>- Thành viên dự án và chủ sở hữu không gian làm việc nhận thông báo.<br>- Một dòng được ghi vào nhật ký quản trị. |
| **Main Flow** | 1. Actor nhấn "Đình chỉ" (hoặc "Khôi phục" nếu dự án đang bị đình chỉ) ở dòng của một dự án.<br>2. Giao diện hiện hộp xác nhận; khi đình chỉ có thêm ô nhập lý do, điền sẵn "Tạm đình chỉ để kiểm tra quy chế hoặc theo yêu cầu bảo mật".<br>3. Actor chỉnh lý do (nếu muốn) rồi xác nhận; giao diện gửi yêu cầu.<br>4. Hệ thống kiểm tra quyền quản trị hệ thống và tìm dự án chưa xoá thuộc không gian làm việc chưa xoá.<br>5. Nếu đình chỉ, hệ thống ghi thời điểm và lý do (để trống thì dùng "Quản trị viên hệ thống tạm đình chỉ"); nếu khôi phục, hệ thống xoá thời điểm và lý do đã ghi.<br>6. Hệ thống ghi nhật ký quản trị và gửi thông báo cho thành viên đang hoạt động của dự án và chủ sở hữu không gian làm việc.<br>7. Giao diện hiện hộp thông báo kết quả ("Đã tạm đình chỉ ..." hoặc "Đã khôi phục hoạt động ...") và tải lại danh sách. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 3.1. Nếu lý do dài quá 255 ký tự, hệ thống báo "Lý do tối đa 255 ký tự".<br>+ 4.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 4.2. Nếu không tìm thấy dự án (đã xoá hoặc thuộc không gian làm việc đã xoá), hệ thống báo "Không tìm thấy Dự án".<br>+ 7.1. Nếu thao tác lỗi, giao diện báo "Thao tác đình chỉ thất bại" hoặc nội dung lỗi từ hệ thống. |

**Hình 79: Lược đồ tuần tự "Đình chỉ / Mở đình chỉ dự án"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.10. Đình chỉ / Mở đình chỉ dự án".

### Giải thích code

- **Tra cứu dự án:** dùng `ProjectRepository.findAccessibleById` nên dự án của workspace đã xoá cũng báo không tìm thấy (#47), khác với đình chỉ workspace dùng `findByIdAndDeletedAtIsNull`.
- **Người nhận thông báo:** `ProjectSecurityService.getUserIdsWithProjectAccess` (thành viên đang hoạt động của dự án cùng chủ sở hữu không gian làm việc chứa nó). Nội dung kèm tên dự án và lý do đình chỉ.
- **Hiệu lực:** như đình chỉ workspace nhưng chỉ trong phạm vi một dự án; `ProjectDetailResponse.suspended / suspensionReason` làm giao diện `ProjectDetailPage` hiện biểu ngữ. Quyền đọc không bị chặn, kết nối thời gian thực không bị đóng.
- **Đình chỉ workspace và dự án độc lập nhau:** mở đình chỉ workspace không tự mở đình chỉ riêng của dự án con.
- **Side effect:** `AdminAuditLog` `PROJECT_SUSPENDED` / `PROJECT_UNSUSPENDED`; thông báo `PROJECT_SUSPENDED` / `PROJECT_UNSUSPENDED`.

---

**Bảng 80: Đặc tả chức năng "Xem nhật ký quản trị"**

| [80] | Xem nhật ký quản trị (View admin audit log) |
|---|---|
| **Actor** | Admin |
| **Trigger** | Actor chọn "Nhật ký quản trị" ở menu quản trị, hoặc đổi bộ lọc thao tác, chuyển trang. |
| **Description** | Use case này cho phép Admin xem lịch sử các thao tác quản trị đã thực hiện: khoá, mở khoá, đổi vai trò, xoá tài khoản, đình chỉ và mở lại không gian làm việc hoặc dự án. Mỗi dòng cho biết thời gian, quản trị viên thực hiện, thao tác, đối tượng và chi tiết. Danh sách mới nhất xếp trước, 20 dòng mỗi trang, lọc được theo loại thao tác. |
| **Pre-Conditions** | - Actor đã đăng nhập bằng tài khoản có vai trò quản trị hệ thống. |
| **Post-Conditions** | - Giao diện hiển thị nhật ký đúng với bộ lọc và trang đã chọn.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở trang "Nhật ký quản trị".<br>2. Giao diện yêu cầu nhật ký (trang đầu, 20 dòng, tất cả thao tác).<br>3. Hệ thống kiểm tra tài khoản có vai trò quản trị hệ thống.<br>4. Hệ thống lấy các dòng nhật ký theo thứ tự mới nhất trước, chỉ lấy loại thao tác được chọn nếu có.<br>5. Giao diện hiển thị bảng gồm thời gian, quản trị viên (email), thao tác, đối tượng và chi tiết.<br>6. Actor chọn loại thao tác để lọc hoặc chuyển trang; giao diện lặp lại từ bước 2. |
| **Alternate Flow** | Không có. |
| **Exception Flow** | + 2.1. Nếu không tải được, giao diện báo "Không tải được nhật ký quản trị. Vui lòng thử lại."<br>+ 3.1. Nếu tài khoản không phải quản trị hệ thống, hệ thống từ chối và báo "Bạn không có quyền thực hiện hành động này".<br>+ 4.1. Nếu chưa có thao tác nào, giao diện báo "Chưa có thao tác quản trị nào". |

**Hình 80: Lược đồ tuần tự "Xem nhật ký quản trị"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.11.11. Xem nhật ký quản trị".

### Giải thích code

- **Chỉ đọc:** không có API sửa hay xoá nhật ký; dòng được ghi trong cùng giao dịch với thao tác (`AdminServiceImpl.audit`), nên thao tác bị rollback thì không để lại dòng nào (#46).
- **Lưu ảnh chụp:** `AdminAuditLog.adminEmail` chụp email quản trị viên lúc thao tác; `adminId` là FK `SET NULL` nên xoá tài khoản admin vẫn giữ nhật ký; `targetId` không có FK nên đối tượng đã xoá vẫn đọc được; `detail` là giá trị cũ → mới hoặc lý do đình chỉ.
- **Phạm vi ghi nhật ký:** chỉ 8 loại (`AdminAuditAction`): khoá, mở khoá, đổi vai trò, xoá tài khoản, đình chỉ và mở lại workspace hoặc dự án. Xem danh sách, xem chi tiết, xem tổng quan không ghi.
- **Phân trang:** giao diện 20 dòng, cỡ trang ép trong khoảng 1 đến 100. Bộ lọc `action` nhận đúng tên giá trị enum; giá trị lạ làm yêu cầu bị từ chối ở bước chuyển kiểu tham số.
- **Side effect:** không có.

---
