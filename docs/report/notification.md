# Báo cáo đặc tả chức năng: Module Thông báo (notification)

---

**Bảng 81: Đặc tả chức năng "Xem danh sách thông báo"**

| [81] | Xem danh sách thông báo (View notifications) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở trang chính hoặc trang chi tiết dự án (chuông thông báo tự tải dữ liệu), rồi nhấn vào biểu tượng chuông. |
| **Description** | Use case này cho phép người dùng xem các thông báo của chính mình (được giao việc, bị nhắc tên, lời mời, cuộc họp...), biết số thông báo chưa đọc, và nhận thông báo mới ngay khi có sự kiện mà không cần tải lại trang. |
| **Pre-Conditions** | - Actor đã đăng nhập và tài khoản không bị khoá.<br>- Actor đang ở trang chính hoặc trang chi tiết dự án (hai nơi có chuông thông báo). |
| **Post-Conditions** | - Giao diện hiển thị danh sách thông báo mới nhất xếp trước và số chưa đọc trên chuông.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Khi trang mở, giao diện gửi yêu cầu lấy 30 thông báo mới nhất của actor và đăng ký nhận thông báo mới theo thời gian thực.<br>2. Hệ thống chỉ lấy thông báo của chính actor, mới nhất xếp trước, và đếm tất cả thông báo chưa đọc của actor (không chỉ trong trang này).<br>3. Giao diện hiện biểu tượng chuông; nếu còn thông báo chưa đọc thì hiện huy hiệu số (tối đa hiển thị "99+").<br>4. Actor nhấn vào chuông; giao diện mở hộp thông báo gồm tiêu đề, dòng "n chưa đọc" (hoặc "Đã xem hết"), hai thẻ "Tất cả" và "Chưa đọc".<br>5. Mỗi thông báo hiện nhãn loại (ví dụ "Giao việc", "Nhắc tên", "Cuộc họp"), tiêu đề, nội dung, thời gian tương đối ("5 phút trước") và chấm báo chưa đọc.<br>6. Actor chuyển sang thẻ "Chưa đọc"; giao diện lọc ngay trong danh sách đã tải, không gọi lại hệ thống.<br>7. Khi có sự kiện mới liên quan đến actor, hệ thống đẩy thông báo tới giao diện; giao diện thêm nó lên đầu danh sách (bỏ qua nếu đã có) và tăng số chưa đọc.<br>8. Actor nhấn ra ngoài hộp để đóng. |
| **Alternate Flow** | + 4.1. Nếu actor chưa có thông báo nào, hộp hiện "Bạn chưa có thông báo nào"; ở thẻ "Chưa đọc" mà không còn thông báo chưa đọc thì hiện "Không có thông báo chưa đọc nào". |
| **Exception Flow** | + 1.1. Nếu tải danh sách lỗi (mất kết nối, lỗi máy chủ), giao diện không báo gì cho người dùng, chuông hiện như chưa có thông báo; thông báo mới vẫn có thể đến qua kênh thời gian thực. |

**Hình 81: Lược đồ tuần tự "Xem danh sách thông báo"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.12.1. Xem danh sách thông báo".

### Giải thích code

**Điểm đáng chú ý:**
- **Lệch diagram về actor:** diagram gốc chỉ vẽ Project Manager và Project Member; backend cho mọi người dùng đã đăng nhập (`NotificationController`, chỉ đọc dữ liệu của chính mình qua `currentUser.getId()`). Chuông chỉ có ở `HomePage` và `ProjectDetailPage`; trang quản trị (Admin) không có chuông nên Admin có thông báo nhưng không xem được trên giao diện.
- **Lệch diagram về NOTI-06:** use case "Tùy chỉnh loại thông báo nhận" (FR-NOTI-06) chưa cài, đã bỏ khỏi diagram.
- **Chỉ tải một trang:** giao diện gọi `getNotifications(0, 30)` một lần, không có nút tải thêm hay cuộn vô hạn; backend có phân trang (`page`, `size`, trần `app.notification.max-page-size`, mặc định 50) nhưng giao diện không dùng trang 2. Thông báo cũ hơn 30 cái không xem được. Thẻ "Tất cả (n)" đếm số thông báo đã tải, còn "Chưa đọc (n)" dùng số đếm toàn bộ từ backend, nên hai con số có thể không khớp danh sách đang hiện.
- **Lỗi tải bị nuốt:** `useNotifications` đặt `isError` nhưng `NotificationBell` không đọc nó; chỉ có `console.error`.
- **Mỗi chuông một kết nối riêng:** `HomePage` và `ProjectDetailPage` mỗi nơi có một `NotificationBell` với một `useNotifications` riêng (tải và đăng ký riêng); không chia sẻ trạng thái giữa hai nơi.
- **Thời gian thực:** `createNotification` lưu trong giao dịch của nơi gọi và chỉ đẩy lên `/topic/user/{userId}/notifications` sau khi commit (`AfterCommit`); người nhận không tồn tại hoặc bị khoá thì không tạo gì. Server chỉ cho người dùng đăng ký kênh của chính mình (`WebSocketAuthInterceptor`).
- **Nội dung do nơi gọi soạn:** `title` và `content` là chuỗi tiếng Việt do module gọi viết sẵn, giao diện hiển thị nguyên văn (không dịch theo ngôn ngữ). Nhãn loại thì đi qua i18n (`notification:badge.*`).
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "notification".

---

**Bảng 82: Đặc tả chức năng "Đánh dấu đã đọc"**

| [82] | Đánh dấu thông báo đã đọc (Mark notifications as read) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor nhấn vào một thông báo chưa đọc, hoặc nhấn nút "Đã đọc tất cả" trong hộp thông báo. |
| **Description** | Use case này cho phép người dùng đánh dấu một thông báo hoặc toàn bộ thông báo của mình là đã đọc, để số chưa đọc trên chuông giảm theo. |
| **Pre-Conditions** | - Actor đã đăng nhập và hộp thông báo đang mở.<br>- Trường hợp 1: thông báo được nhấn đang ở trạng thái chưa đọc.<br>- Trường hợp 2: actor còn ít nhất một thông báo chưa đọc (nút "Đã đọc tất cả" chỉ hiện khi đó). |
| **Post-Conditions** | - Thông báo (hoặc mọi thông báo) của actor được lưu là đã đọc; chấm chưa đọc biến mất và số chưa đọc giảm hoặc về 0.<br>- Thông báo của người khác không bị ảnh hưởng. |
| **Main Flow** | Trường hợp 1 (đánh dấu một thông báo):<br>1. Actor nhấn vào một thông báo chưa đọc trong hộp.<br>2. Giao diện đổi ngay thông báo thành đã đọc và giảm số chưa đọc đi 1, rồi gửi yêu cầu lên hệ thống.<br>3. Hệ thống tìm thông báo theo mã và theo chính actor (không tìm được thông báo của người khác), đặt trạng thái đã đọc và lưu.<br>4. Hệ thống trả thông báo đã cập nhật; giao diện giữ nguyên trạng thái đã đọc.<br>Trường hợp 2 (đánh dấu tất cả):<br>1. Actor nhấn "Đã đọc tất cả".<br>2. Giao diện đổi ngay mọi thông báo đang hiện thành đã đọc và đặt số chưa đọc về 0, rồi gửi yêu cầu lên hệ thống.<br>3. Hệ thống đặt đã đọc cho mọi thông báo chưa đọc của actor bằng một lệnh cập nhật.<br>4. Hệ thống xác nhận thành công; giao diện giữ nguyên. |
| **Alternate Flow** | + 1.1. Nếu thông báo được nhấn đã đọc rồi, giao diện không gửi yêu cầu nào (chỉ chuyển sang bước mở mục liên quan, xem bảng 83). |
| **Exception Flow** | + 3.1. (Trường hợp 1) Nếu không tìm thấy thông báo (không tồn tại hoặc không thuộc actor), hệ thống báo "Không tìm thấy thông báo".<br>+ 3.2. Nếu yêu cầu gặp lỗi (mất kết nối, lỗi máy chủ), giao diện không hoàn tác và không báo cho người dùng; trạng thái đã đọc chỉ tồn tại trên màn hình, tải lại trang thì thông báo vẫn chưa đọc. |

**Hình 82: Lược đồ tuần tự "Đánh dấu đã đọc"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.12.2. Đánh dấu đã đọc".

### Giải thích code

**Điểm đáng chú ý:**
- **Hai endpoint, một use case:** `PATCH /notifications/{id}/read` (`markAsRead`) và `PATCH /notifications/read-all` (`markAllAsRead`); trên diagram là một use case mở rộng (extend) của "Xem danh sách thông báo".
- **Chỉ đụng thông báo của chính mình:** `markAsRead` tra theo `(id, userId)` (`findByIdAndUserId`); id của người khác cho 404 "Không tìm thấy thông báo". `markAllAsRead` là một `UPDATE ... WHERE userId = ? AND isRead = false`.
- **Cập nhật lạc quan, không hoàn tác khi lỗi:** `markAsRead`/`markAllAsRead` trong `useNotifications` đổi state trước rồi mới gọi API; lỗi chỉ `console.warn`. Đây là hành vi cố ý nhưng làm giao diện và dữ liệu có thể lệch.
- **Số chưa đọc giảm theo giao diện:** `setUnreadCount(prev => Math.max(0, prev - 1))`, không đọc lại từ backend, nên nếu số đếm đã lệch (ví dụ thông báo chưa tải vì quá 30) thì lệch tiếp cho tới khi tải lại.
- **Không có xoá hay đánh dấu chưa đọc lại:** `Notification` không có thao tác xoá, không hết hạn, không đổi từ đã đọc về chưa đọc.
- **Side effect:** không có (không ghi nhật ký, không đẩy thông báo). **Bảng liên quan:** ghi "notification".

---

**Bảng 83: Đặc tả chức năng "Mở mục liên quan từ thông báo"**

| [83] | Mở mục liên quan từ thông báo (Open related item from notification) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor nhấn vào một thông báo trong hộp thông báo. |
| **Description** | Use case này cho phép người dùng đi thẳng từ thông báo tới khu vực liên quan (công việc, chat, cuộc họp, dự án, lời mời) mà không phải tự tìm trong menu. |
| **Pre-Conditions** | - Actor đã đăng nhập và hộp thông báo đang mở, có ít nhất một thông báo.<br>- Actor đang ở trang chính hoặc trang chi tiết dự án. |
| **Post-Conditions** | - Hộp thông báo đóng; thông báo được nhấn trở thành đã đọc.<br>- Giao diện chuyển sang khu vực liên quan nếu loại thông báo có hỗ trợ; nếu không thì giữ nguyên màn hình hiện tại. |
| **Main Flow** | 1. Actor nhấn vào một thông báo.<br>2. Nếu thông báo chưa đọc, giao diện đánh dấu đã đọc (xem bảng 82).<br>3. Giao diện đóng hộp thông báo.<br>4. Nếu thông báo có loại đối tượng liên quan, giao diện chuyển màn hình theo nơi actor đang đứng:<br>- Ở trang chính: công việc mở mục "Công việc"; tin nhắn chat mở mục ghi chú và chat; cuộc họp mở mục cuộc họp; dự án mở đúng dự án đó; lời mời hoặc thông báo cấp không gian làm việc mở trang tổng quan.<br>- Ở trang chi tiết dự án: công việc mở tab "Công việc", tin nhắn chat mở tab "Chat", cuộc họp mở tab "Cuộc họp". |
| **Alternate Flow** | + 4.1. Nếu loại đối tượng không có nơi để chuyển tới (ví dụ thông báo đổi vai trò hệ thống, mở khoá tài khoản; hoặc dự án, không gian làm việc khi đang ở trang chi tiết dự án), giao diện chỉ đóng hộp, màn hình giữ nguyên. |
| **Exception Flow** | Không có |

**Hình 83: Lược đồ tuần tự "Mở mục liên quan từ thông báo"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.12.3. Mở mục liên quan từ thông báo".

### Giải thích code

**Điểm đáng chú ý:**
- **Chỉ làm ở giao diện, không gọi backend** (ngoài việc đánh dấu đã đọc): `NotificationBell.handleSelectItem` gọi `onNavigate(resourceType, resourceId)`; việc chuyển màn hình do nơi nhúng chuông quyết định (`HomePage.handleNotificationNavigate`, hoặc hàm trong `ProjectDetailPage`).
- **Lệch tên trên diagram:** diagram gốc ghi "Điều hướng từ thông báo", đã đổi thành "Mở mục liên quan từ thông báo" cho đúng hành vi.
- **Không mở đúng đối tượng:** công việc, tin nhắn, cuộc họp chỉ chuyển tới màn hình danh sách (`setActiveNav('tasks' | 'notes-and-chat' | 'meetings')`), không cuộn hay mở đúng công việc theo `resourceId`; chỉ loại `PROJECT` dùng `resourceId` (`setSelectedProjectId`). Ở trang chi tiết dự án, hàm điều hướng còn không nhận `resourceId`, và bỏ qua `PROJECT`, `WORKSPACE`.
- **Đề xuất AI:** thông báo `AI_SUGGESTION_PENDING` có `resourceType` là `CHAT_MESSAGE` hoặc `MEETING` nên chuyển như chat hoặc cuộc họp, không tới thẳng danh sách đề xuất.
- **Side effect:** chỉ có việc đánh dấu đã đọc (bảng 82). **Bảng liên quan:** ghi "notification" (trạng thái đọc).

---
