# Báo cáo đặc tả chức năng: Module Không gian làm việc (workspace)

---

**Bảng 31: Đặc tả chức năng "Tạo Workspace"**

| [31] | Tạo Workspace (Create workspace) |
|---|---|
| **Actor** | User |
| **Trigger** | User nhấn "Tạo Không gian làm việc mới" trong menu chuyển không gian, hoặc nhấn nút tạo ở khung "Bắt đầu với Không gian làm việc" trên trang chủ khi chưa thuộc không gian nào. |
| **Description** | Use case này cho phép người dùng tạo một không gian làm việc mới để chứa các dự án và thành viên của nhóm. Người tạo tự động trở thành Chủ sở hữu của không gian đó. |
| **Pre-Conditions** | - User đã đăng nhập. |
| **Post-Conditions** | - Không gian làm việc mới được lưu với tên và mô tả đã nhập; người tạo là Chủ sở hữu (OWNER) và là thành viên duy nhất, chưa có dự án nào.<br>- Không gian mới xuất hiện trong danh sách và được chọn làm không gian đang dùng; hộp thoại tạo được đóng. |
| **Main Flow** | 1. User mở hộp thoại "Tạo Không gian làm việc mới".<br>2. User nhập tên (bắt buộc) và mô tả (không bắt buộc), rồi nhấn "Tạo Không gian làm việc".<br>3. Giao diện đổi nút thành "Đang khởi tạo..." và gửi yêu cầu tạo.<br>4. Hệ thống kiểm tra dữ liệu:<br>- Tên không được trống và dài từ 2 đến 255 ký tự.<br>- Mô tả tối đa 10000 ký tự.<br>- Ảnh đại diện (nếu có) là liên kết bắt đầu bằng http:// hoặc https://, tối đa 500 ký tự.<br>5. Hệ thống tìm tài khoản của người tạo, lưu không gian làm việc (bỏ khoảng trắng đầu và cuối của tên, mô tả) rồi thêm người tạo làm thành viên đang hoạt động với vai trò Chủ sở hữu.<br>6. Hệ thống trả về thông tin không gian vừa tạo (1 thành viên, 0 dự án).<br>7. Giao diện tải lại danh sách không gian, chọn không gian mới làm không gian đang dùng và đóng hộp thoại. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu dữ liệu không hợp lệ (tên quá ngắn hoặc quá dài, mô tả quá dài, liên kết ảnh sai định dạng), hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 5.1. Nếu không tìm thấy tài khoản người tạo, hệ thống báo "Không tìm thấy thông tin người dùng".<br>+ 7.1. Nếu có lỗi khi tạo (mất kết nối, lỗi máy chủ), hộp thoại hiện khung báo lỗi màu đỏ với nội dung lỗi hoặc "Không thể tạo không gian làm việc", nội dung đã nhập được giữ lại để thử lại. |

**Hình 31: Lược đồ tuần tự "Tạo Workspace"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.5.1. Tạo Workspace".

### Giải thích code

**Điểm đáng chú ý:**
- **Lệch diagram:** trang "Workspace" nối use case này với Project Manager và Project Member vì diagram chỉ có ba actor của workspace; code (`WorkspaceController.createWorkspace` → `WorkspaceService.createWorkspace`) cho **mọi người dùng đã đăng nhập** tạo, kể cả người chưa thuộc không gian nào. Vì vậy bảng ghi actor là User.
- **Không giới hạn:** không giới hạn số không gian mỗi người tạo, không kiểm tra trùng tên. Không có kiểm tra tần suất riêng cho endpoint này.
- **Ảnh đại diện chưa dùng được khi tạo:** backend nhận `avatarUrl` nhưng `CreateWorkspaceModal` không có ô nhập ảnh (state `avatarUrl` luôn rỗng), nên không gian tạo từ giao diện luôn không có ảnh. Backend lưu `avatarUrl` nguyên văn (không `trim`, khác với lúc cập nhật).
- **Trả `201 Created`** (`BaseResponse.ok("Tạo Không gian làm việc thành công", ...)`). `WorkspaceContext.createWorkspace` gọi lại `refreshWorkspaces` rồi `setActiveWorkspaceId`; id không gian đang dùng được nhớ trong `localStorage` (`tntask_active_workspace_id`).
- **Side effect:** không ghi nhật ký hoạt động, không gửi thông báo, không đẩy WebSocket.
- **Bảng liên quan:** đọc "user"; ghi "workspace", "workspace_member".

---

**Bảng 32: Đặc tả chức năng "Xem danh sách và chi tiết Workspace"**

| [32] | Xem danh sách và chi tiết Workspace (View workspaces) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Trường hợp 1: Actor đăng nhập hoặc mở trang chủ, rồi mở menu chuyển không gian. Trường hợp 2: Trưởng dự án hoặc Chủ sở hữu mở "Cài đặt & Thành viên" của không gian đang dùng. |
| **Description** | Use case này cho phép actor xem các không gian làm việc mình đang tham gia (tên, vai trò, số thành viên, số dự án), chuyển giữa các không gian, và xem thông tin chi tiết của không gian đang dùng. |
| **Pre-Conditions** | - Actor đã đăng nhập và đang là thành viên hoạt động của không gian cần xem.<br>- Không gian chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị danh sách không gian hoặc thông tin chi tiết của không gian đang dùng.<br>- Không có dữ liệu nào bị thay đổi (chỉ lưu mã không gian đang dùng trong trình duyệt). |
| **Main Flow** | Trường hợp 1 (Xem danh sách Workspace):<br>1. Actor đăng nhập hoặc mở trang chủ; giao diện gửi yêu cầu lấy danh sách không gian.<br>2. Hệ thống lấy các không gian mà actor đang là thành viên hoạt động và chưa bị xoá, sắp xếp từ mới tạo đến cũ.<br>3. Với mỗi không gian, hệ thống đếm số thành viên hoạt động, số dự án chưa xoá và xác định vai trò của actor.<br>4. Giao diện chọn không gian đang dùng: giữ không gian đã chọn lần trước nếu còn trong danh sách, nếu không thì chọn không gian đầu tiên.<br>5. Actor mở menu chuyển không gian, xem tên, vai trò, số lượng; mục đang dùng được đánh dấu "Hiện tại"; chọn mục khác để đổi không gian đang dùng.<br>Trường hợp 2 (Xem chi tiết Workspace):<br>1. Trưởng dự án hoặc Chủ sở hữu mở "Cài đặt & Thành viên".<br>2. Giao diện gửi yêu cầu lấy chi tiết của không gian đang dùng.<br>3. Hệ thống kiểm tra không gian còn tồn tại và actor là thành viên hoạt động.<br>4. Hệ thống trả về tên, mô tả, ảnh đại diện, vai trò của actor, số thành viên, số dự án, ngày tạo và ngày cập nhật.<br>5. Giao diện điền thông tin vào tab "Cài đặt chung" (tên, mô tả, ngày tạo). |
| **Alternate Flow** | + 4.1 (Trường hợp 1). Nếu actor chưa thuộc không gian nào, giao diện hiện khung "Bắt đầu với Không gian làm việc" kèm nút tạo mới.<br>+ 5.1 (Trường hợp 1). Nếu actor chỉ thuộc một không gian, menu hiện "Không có không gian làm việc khác". |
| **Exception Flow** | Trường hợp 1 (Xem danh sách Workspace):<br>+ 2.1. Nếu tải danh sách bị lỗi (mất kết nối, lỗi máy chủ), giao diện coi như chưa có không gian nào; actor tải lại trang để thử lại.<br>Trường hợp 2 (Xem chi tiết Workspace):<br>+ 3.1. Nếu không gian không tồn tại hoặc đã bị xoá, hệ thống báo "Không gian làm việc không tồn tại hoặc đã bị xóa".<br>+ 3.2. Nếu actor không phải thành viên hoạt động, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 1.1. Nếu actor chỉ là thành viên thường, menu không có mục "Cài đặt & Thành viên"; mở thẳng đường dẫn cài đặt sẽ thấy màn hình "Không có quyền truy cập (403)". |

**Hình 32: Lược đồ tuần tự "Xem danh sách và chi tiết Workspace"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.5.2. Xem danh sách và chi tiết Workspace".

### Giải thích code

**Điểm đáng chú ý:**
- **Hai endpoint, hai chức năng gộp một use case** theo diagram trang "Workspace" (đã gộp "Xem danh sách" và "Xem chi tiết"): `GET /workspaces` (`WorkspaceService.getUserWorkspaces`) và `GET /workspaces/{id}` (`getWorkspaceDetail`).
- **Chi tiết chỉ dùng trong trang cài đặt:** `workspaceApi.getWorkspaceDetail` chỉ được `WorkspaceSettingsPage.loadDetail` gọi, và trang này chỉ mở được với Trưởng dự án/Chủ sở hữu (`isManager`); thành viên thường không có đường vào trên giao diện dù API cho phép họ gọi. Lỗi tải chi tiết chỉ `console.error`, không báo người dùng.
- **Số đếm tính từng không gian một:** `getUserWorkspaces` gọi hai câu đếm (thành viên, dự án) cho mỗi không gian (N+1 truy vấn); `countProjectsByWorkspaceId` bỏ dự án đã xoá mềm, nhưng không loại dự án đã lưu trữ.
- **Không gian đã xoá và thành viên đã rời không hiện** (`findAllActiveByUserId` lọc `deletedAt IS NULL` và `status = ACTIVE`). Không gian đang bị tạm đình chỉ vẫn hiện bình thường (đình chỉ chỉ chặn ghi), và giao diện này không hiện trạng thái đình chỉ.
- **Chọn không gian đang dùng** (`WorkspaceContext.refreshWorkspaces`): nếu mã lưu trong `localStorage` không còn trong danh sách (đã rời, bị xoá) thì tự chọn không gian đầu tiên, rỗng thì xoá mã. Danh sách được tải lại khi có sự kiện `tntask_auth_changed`.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "workspace", "workspace_member", "project".

---

**Bảng 33: Đặc tả chức năng "Cập nhật thông tin Workspace"**

| [33] | Cập nhật thông tin Workspace (Update workspace) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Actor mở "Cài đặt & Thành viên", ở tab "Cài đặt chung" sửa tên hoặc mô tả rồi nhấn "Lưu thay đổi". |
| **Description** | Use case này cho phép Chủ sở hữu hoặc Trưởng dự án đổi tên và mô tả của không gian làm việc. |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên hoạt động với vai trò Chủ sở hữu hoặc Trưởng dự án.<br>- Không gian chưa bị xoá và không bị quản trị viên hệ thống tạm đình chỉ. |
| **Post-Conditions** | - Tên và mô tả mới được lưu; ảnh đại diện giữ nguyên.<br>- Giao diện báo "Cập nhật thông tin thành công!" trong 3 giây và danh sách không gian được tải lại, nên tên mới hiện ngay ở menu chuyển không gian. |
| **Main Flow** | 1. Actor mở "Cài đặt & Thành viên"; giao diện hiện tab "Cài đặt chung" với tên, mô tả và ngày tạo hiện tại.<br>2. Actor sửa tên và/hoặc mô tả rồi nhấn "Lưu thay đổi".<br>3. Giao diện đổi nút thành "Đang lưu..." và gửi yêu cầu cập nhật.<br>4. Hệ thống kiểm tra tính hợp lệ:<br>- Tên không trống, dài từ 2 đến 255 ký tự; mô tả tối đa 10000 ký tự; ảnh đại diện (nếu có) bắt đầu bằng http:// hoặc https://.<br>- Không gian còn tồn tại, actor là thành viên hoạt động và là Chủ sở hữu hoặc Trưởng dự án.<br>- Không gian không bị tạm đình chỉ.<br>5. Hệ thống cập nhật tên và mô tả (bỏ khoảng trắng đầu cuối; để trống mô tả thì xoá mô tả) rồi lưu; ảnh đại diện không gửi thì giữ nguyên, gửi chuỗi trống thì xoá.<br>6. Hệ thống trả về thông tin mới kèm số thành viên, số dự án.<br>7. Giao diện hiện "Cập nhật thông tin thành công!" và tải lại danh sách không gian. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu dữ liệu không hợp lệ, hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 4.2. Nếu không gian không tồn tại hoặc đã bị xoá, hệ thống báo "Không gian làm việc không tồn tại hoặc đã bị xóa".<br>+ 4.3. Nếu actor không phải thành viên hoạt động, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 4.4. Nếu actor là thành viên thường, hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu mới có quyền thực hiện thao tác này".<br>+ 4.5. Nếu không gian đang bị tạm đình chỉ, hệ thống báo "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 7.1. Nếu có lỗi khi lưu, giao diện hiện khung báo lỗi màu đỏ với nội dung lỗi hoặc "Lỗi khi lưu thông tin". |

**Hình 33: Lược đồ tuần tự "Cập nhật thông tin Workspace"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.5.3. Cập nhật thông tin Workspace".

### Giải thích code

**Điểm đáng chú ý:**
- **Quyền:** `WorkspaceService.updateWorkspace` gọi `requireOwnerOrManager` rồi `requireNotSuspendedForUpdate`. Cả Chủ sở hữu và Trưởng dự án đều sửa được (khớp FR-WS-04); riêng xoá không gian chỉ Chủ sở hữu.
- **Ảnh đại diện không sửa được từ giao diện:** `WorkspaceSettingsPage` nạp `avatarUrl` vào state nhưng không có ô nhập, nên mỗi lần lưu chỉ gửi lại đúng giá trị cũ (đã `trim`); quy tắc "null giữ nguyên, rỗng xoá, khác thì lưu" của backend (#51) vì thế chưa có đường vào từ giao diện.
- **`description` khác `avatarUrl`:** mô tả `null` (hoặc trống) là **xoá** mô tả, ảnh `null` là **giữ nguyên**; giao diện gửi `description.trim() || undefined` nên xoá hết chữ ở ô mô tả sẽ xoá mô tả.
- **Khoá chống ghi chồng:** `requireNotSuspendedForUpdate` khoá dòng `workspace` bằng `FOR UPDATE` (#60), và entity `Workspace` dùng `@DynamicUpdate` (chỉ ghi cột đổi) để bản đọc cũ không đè lên lệnh xoá hoặc tạm đình chỉ vừa commit.
- **Thông báo lỗi khi lưu** nằm trong state dạng chuỗi đã dịch (`generalError`), không dùng `UiMessage` (lỗi đã biết #129).
- **Side effect:** không ghi nhật ký hoạt động, không thông báo, không WebSocket; thành viên khác chỉ thấy tên mới khi tải lại danh sách. **Bảng liên quan:** đọc "workspace_member", "project"; ghi "workspace".

---

**Bảng 34: Đặc tả chức năng "Xóa Workspace"**

| [34] | Xóa Workspace (Delete workspace) |
|---|---|
| **Actor** | Workspace Owner |
| **Trigger** | Chủ sở hữu mở "Cài đặt & Thành viên", ở tab "Cài đặt chung" nhấn "Xóa Không gian làm việc" trong phần "Vùng nguy hiểm". |
| **Description** | Use case này cho phép Chủ sở hữu xoá không gian làm việc. Sau khi xoá, không ai còn truy cập được không gian và các dự án, công việc, trò chuyện bên trong nó. Dữ liệu không bị xoá hẳn khỏi cơ sở dữ liệu. |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên hoạt động với vai trò Chủ sở hữu.<br>- Không gian chưa bị xoá và không bị tạm đình chỉ. |
| **Post-Conditions** | - Không gian được đánh dấu đã xoá và biến mất khỏi danh sách của mọi thành viên; các dự án trong đó không truy cập được nữa.<br>- Lời mời đang chờ của không gian này không còn hiển thị và không chấp nhận được.<br>- Các kết nối cập nhật thời gian thực của những người đang theo dõi dự án trong không gian bị đóng.<br>- Giao diện quay về trang không gian làm việc. |
| **Main Flow** | 1. Chủ sở hữu nhấn "Xóa Không gian làm việc" trong "Vùng nguy hiểm".<br>2. Giao diện hiện hộp xác nhận yêu cầu gõ đúng tên không gian; nút "Xóa" chỉ bật khi tên gõ vào khớp.<br>3. Chủ sở hữu gõ tên, nhấn "Xóa"; nút đổi thành "Đang xóa..." và giao diện gửi yêu cầu xoá.<br>4. Hệ thống kiểm tra tính hợp lệ:<br>- Không gian còn tồn tại, chưa bị xoá.<br>- Actor là thành viên hoạt động và là Chủ sở hữu.<br>- Không gian không bị tạm đình chỉ.<br>5. Hệ thống ghi thời điểm xoá vào không gian (xoá mềm).<br>6. Sau khi lưu thành công, hệ thống đóng các kết nối thời gian thực của mọi người đang theo dõi dự án trong không gian.<br>7. Giao diện tải lại danh sách không gian và chuyển về trang không gian làm việc. |
| **Alternate Flow** | + 2.1. Nếu Chủ sở hữu nhấn "Hủy" hoặc chưa gõ đúng tên, không có gì bị xoá. |
| **Exception Flow** | + 4.1. Nếu không gian không tồn tại hoặc đã bị xoá, hệ thống báo "Không gian làm việc không tồn tại hoặc đã bị xóa".<br>+ 4.2. Nếu actor không phải thành viên hoạt động, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 4.3. Nếu actor không phải Chủ sở hữu, hệ thống báo "Chỉ Chủ sở hữu (Owner) mới có quyền thực hiện thao tác này".<br>+ 4.4. Nếu không gian đang bị tạm đình chỉ, hệ thống báo "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 7.1. Nếu có lỗi khi xoá, giao diện hiện hộp thông báo với nội dung lỗi hoặc "Không thể xóa Không gian làm việc" và đóng hộp xác nhận. |

**Hình 34: Lược đồ tuần tự "Xóa Workspace"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.5.4. Xóa Workspace".

### Giải thích code

**Điểm đáng chú ý:**
- **Xoá mềm, chỉ trên dòng workspace** (`WorkspaceService.deleteWorkspace` đặt `deletedAt`). Dự án và dữ liệu con không bị đổi, nhưng không truy cập được vì mọi kiểm tra quyền đều xét `deletedAt` (BR-WS-04): `requireActiveMember` trả 404 cho cấp workspace và `ProjectSecurityService.getAccessibleProject` từ chối dự án của không gian đã xoá. Không có chức năng khôi phục.
- **Gõ tên để xác nhận chỉ có ở giao diện:** backend không kiểm tra tên, `DELETE /workspaces/{id}` xoá ngay khi gọi trực tiếp (nút bị khoá bằng `deleteConfirmText !== activeWorkspace?.name`).
- **Đóng kết nối realtime** (#50): `WebSocketSessionRegistry.closeWorkspaceSessions` chạy sau khi giao dịch commit, nên rollback không đóng nhầm.
- **Không báo cho thành viên:** không thông báo, không nhật ký hoạt động; các thành viên khác chỉ thấy không gian biến mất khi tải lại danh sách. Dòng `workspace_member` vẫn giữ trạng thái hoạt động.
- **Hiển thị lỗi:** lỗi xoá dùng `alert(...)` của trình duyệt, chữ tiếng Việt viết cứng làm dự phòng (lỗi đã biết #129).
- **Admin cũng xoá được cách khác:** quản trị viên hệ thống có luồng riêng ở module admin, không đi qua endpoint này.
- **Bảng liên quan:** đọc "workspace_member"; ghi "workspace" (`deleted_at`).

---

**Bảng 35: Đặc tả chức năng "Mời thành viên"**

| [35] | Mời thành viên (Invite member) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Actor nhấn "Mời thành viên" ở tab "Thành viên & Phân quyền" hoặc tab "Lời mời đang chờ" trong "Cài đặt & Thành viên". |
| **Description** | Use case này cho phép Chủ sở hữu hoặc Trưởng dự án mời một người vào không gian làm việc qua email với vai trò Thành viên hoặc Quản lý dự án. Lời mời có liên kết riêng, có hiệu lực 7 ngày; actor cũng xem được danh sách lời mời đang chờ. |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên hoạt động với vai trò Chủ sở hữu hoặc Trưởng dự án.<br>- Không gian chưa bị xoá và không bị tạm đình chỉ. |
| **Post-Conditions** | - Một lời mời ở trạng thái chờ phản hồi (PENDING) được lưu, có mã riêng và hạn 7 ngày.<br>- Email lời mời được gửi tới địa chỉ đã nhập (nếu máy chủ đã cấu hình email; chưa cấu hình thì chỉ ghi liên kết vào nhật ký hệ thống).<br>- Nếu email thuộc một tài khoản đã đăng ký, người đó nhận thông báo "Lời mời tham gia Không gian làm việc" trong ứng dụng.<br>- Hộp thoại hiện liên kết chấp nhận trực tiếp để sao chép; danh sách thành viên và lời mời được tải lại. |
| **Main Flow** | 1. Actor nhấn "Mời thành viên"; giao diện hiện hộp thoại mời.<br>2. Actor nhập email, chọn vai trò (Thành viên hoặc Quản lý dự án) và nhấn "Gửi lời mời".<br>3. Giao diện đổi nút thành "Đang gửi..." và gửi yêu cầu.<br>4. Hệ thống kiểm tra tính hợp lệ:<br>- Email đúng định dạng và vai trò đã chọn.<br>- Actor là Chủ sở hữu hoặc Trưởng dự án của không gian; không gian không bị tạm đình chỉ.<br>- Vai trò mời không phải Chủ sở hữu.<br>- Email này chưa thuộc một thành viên đang hoạt động của không gian.<br>5. Hệ thống kiểm tra email đã có lời mời chờ phản hồi chưa: nếu có thì dùng lại, đổi vai trò, tạo mã mới và gia hạn 7 ngày; nếu chưa thì tạo lời mời mới ghi người mời và hạn 7 ngày.<br>6. Nếu email thuộc tài khoản đã đăng ký, hệ thống gửi thông báo lời mời trong ứng dụng.<br>7. Hệ thống gửi email lời mời kèm liên kết chấp nhận.<br>8. Giao diện hiện "Đã tạo và gửi lời mời thành công!" cùng liên kết trực tiếp kèm nút sao chép, rồi tải lại danh sách thành viên và lời mời. |
| **Alternate Flow** | + 6.1. Nếu gửi thông báo hoặc email bị lỗi (hoặc máy chủ chưa cấu hình email), lỗi chỉ được ghi vào nhật ký hệ thống, lời mời vẫn được tạo; actor có thể gửi liên kết trực tiếp ở bước 8 cho người được mời.<br>+ 8.1. Actor mở tab "Lời mời đang chờ" để xem các lời mời chưa phản hồi (email, vai trò dự kiến, người mời, hạn hiệu lực) và nhấn "Sao chép link"; nếu không có lời mời nào, giao diện hiện "Không có lời mời nào đang chờ". |
| **Exception Flow** | + 4.1. Nếu email trống hoặc sai định dạng, hoặc chưa chọn vai trò, hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 4.2. Nếu không gian không tồn tại hoặc đã bị xoá, hệ thống báo "Không gian làm việc không tồn tại hoặc đã bị xóa".<br>+ 4.3. Nếu actor không phải thành viên hoạt động, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 4.4. Nếu actor là thành viên thường, hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu mới có quyền thực hiện thao tác này".<br>+ 4.5. Nếu không gian đang bị tạm đình chỉ, hệ thống báo "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.6. Nếu mời với vai trò Chủ sở hữu, hệ thống báo "Không thể mời trực tiếp với vai trò Chủ sở hữu".<br>+ 4.7. Nếu email đã là thành viên đang hoạt động, hệ thống báo "Người dùng với email này đã là thành viên của Không gian làm việc".<br>+ 8.2. Nếu có lỗi khi gửi, hộp thoại hiện khung báo lỗi đỏ với nội dung lỗi hoặc "Không thể gửi lời mời". |

**Hình 35: Lược đồ tuần tự "Mời thành viên"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.5.5. Mời thành viên".

### Giải thích code

**Điểm đáng chú ý:**
- **Gộp hai endpoint:** gửi lời mời `POST /workspaces/{id}/invitations` (`WorkspaceInvitationService.inviteMember`) và xem lời mời đang chờ `GET /workspaces/{id}/invitations` (`getWorkspacePendingInvitations`, cùng quyền Chủ sở hữu/Trưởng dự án) cùng thuộc use case "Mời thành viên" trên diagram.
- **Mời lại không tạo bản ghi mới:** nếu email đã có lời mời chờ thì dùng lại bản ghi đó, đổi vai trò, sinh mã mới (`UUID.randomUUID`) và gia hạn 7 ngày, nên liên kết cũ gửi trước đó **mất hiệu lực**. Email so khớp không phân biệt hoa thường (`trim().toLowerCase()`).
- **Trưởng dự án mời được Trưởng dự án khác**, nhưng không mời được Chủ sở hữu; chủ sở hữu thứ hai chỉ có qua "đổi vai trò" (bảng 37).
- **Mã lời mời lộ cho người mời:** `WorkspaceInvitationResponse` trả cả `token` cho người gọi (kể cả danh sách lời mời đang chờ) để giao diện hiện liên kết trực tiếp. Chủ sở hữu/Trưởng dự án nào cũng lấy được liên kết của mọi lời mời đang chờ, và ai có liên kết cùng đăng nhập đúng email mới chấp nhận được (bảng 36).
- **Danh sách "đang chờ" gồm cả lời mời hết hạn** (#110): `findByWorkspaceIdAndStatus(PENDING)` không lọc `expiresAt`, và trạng thái hết hạn không bao giờ được lưu, nên lời mời quá hạn vẫn hiện ở tab này.
- **Báo trong ứng dụng chỉ khi email đã có tài khoản** (#45): loại `WORKSPACE_INVITATION`, `resourceId` là id lời mời; bấm vào thông báo mở trang chủ, nơi có khung lời mời. Cả thông báo và email nằm trong `try/catch` riêng, lỗi chỉ `log.warn`/`log.error`.
- **Email:** `EmailServiceImpl.sendWorkspaceInvitationEmail` chèn tên không gian và tên người mời đã thoát HTML (#105); khi chưa cấu hình `SPRING_MAIL_USERNAME` chỉ in liên kết ra log.
- **Thông báo lỗi chung khi dữ liệu sai:** `GlobalExceptionHandler` trả "Dữ liệu đầu vào không hợp lệ" kèm chi tiết từng trường trong `data`; giao diện chỉ hiện dòng chung này.
- **Side effect:** thông báo trong ứng dụng và email như trên; không ghi nhật ký hoạt động, không WebSocket. **Bảng liên quan:** đọc "user", "workspace_member"; ghi "workspace_invitation", "notification".

---

**Bảng 36: Đặc tả chức năng "Duyệt lời mời"**

| [36] | Duyệt lời mời (Respond to invitation) |
|---|---|
| **Actor** | User |
| **Trigger** | Trường hợp 1: User nhấn "Chấp nhận" ở khung lời mời trên trang chủ, hoặc mở liên kết trong email lời mời rồi nhấn "Chấp nhận lời mời". Trường hợp 2: User nhấn "Từ chối" ở khung lời mời trên trang chủ. |
| **Description** | Use case này cho phép người được mời quyết định tham gia hoặc từ chối một không gian làm việc. Chấp nhận thì trở thành thành viên với vai trò ghi trong lời mời. |
| **Pre-Conditions** | - User đã đăng nhập bằng tài khoản có đúng email mà lời mời gửi tới.<br>- Lời mời đang chờ phản hồi và còn hạn (7 ngày); không gian chưa bị xoá.<br>- Với trường hợp chấp nhận: không gian không bị tạm đình chỉ. |
| **Post-Conditions** | - Trường hợp 1: User là thành viên hoạt động của không gian với vai trò trong lời mời; lời mời chuyển sang đã chấp nhận (ACCEPTED); không gian xuất hiện trong danh sách và được chọn làm không gian đang dùng.<br>- Trường hợp 2: lời mời chuyển sang đã từ chối (REJECTED) và biến mất khỏi khung lời mời.<br>- Cả hai trường hợp: người mời không nhận thông báo nào. |
| **Main Flow** | Trường hợp 1 (Chấp nhận lời mời):<br>1. User thấy khung "Lời mời tham gia Không gian làm việc" trên trang chủ (gồm các lời mời còn hạn gửi tới email của mình) hoặc mở liên kết trong email.<br>2. User nhấn "Chấp nhận" (hoặc "Chấp nhận lời mời" trên trang liên kết); nút đổi thành "Đang tham gia...".<br>3. Giao diện gửi yêu cầu chấp nhận kèm mã lời mời.<br>4. Hệ thống kiểm tra tính hợp lệ:<br>- Tìm thấy lời mời theo mã, lời mời còn đang chờ phản hồi và chưa hết hạn.<br>- Email của User trùng email được mời.<br>- Không gian còn tồn tại và không bị tạm đình chỉ.<br>5. Nếu User từng là thành viên đã rời hoặc bị loại, hệ thống kích hoạt lại dòng thành viên cũ với vai trò trong lời mời; nếu chưa từng thì tạo thành viên mới.<br>6. Hệ thống đánh dấu lời mời đã chấp nhận và trả về thông tin không gian kèm vai trò, số thành viên, số dự án.<br>7. Giao diện tải lại danh sách không gian và chọn không gian vừa tham gia làm không gian đang dùng (trang liên kết hiện thông báo đã tham gia rồi tự chuyển về trang không gian sau 1,5 giây).<br>Trường hợp 2 (Từ chối lời mời):<br>1. User nhấn "Từ chối" ở khung lời mời trên trang chủ.<br>2. Giao diện gửi yêu cầu từ chối kèm mã lời mời.<br>3. Hệ thống kiểm tra lời mời tồn tại, còn đang chờ phản hồi và email của User trùng email được mời.<br>4. Hệ thống đánh dấu lời mời đã từ chối.<br>5. Giao diện tải lại khung lời mời, lời mời vừa từ chối không còn hiển thị. |
| **Alternate Flow** | + 1.1 (Trường hợp 1). Nếu User mở liên kết khi chưa đăng nhập, trang hiện yêu cầu đăng nhập hoặc tạo tài khoản, sau đó quay lại trang lời mời để chấp nhận.<br>+ 5.1 (Trường hợp 1). Nếu User từng là thành viên, họ chỉ lấy lại tư cách thành viên của không gian; các dự án cũ không được khôi phục, Trưởng dự án phải thêm lại vào từng dự án. |
| **Exception Flow** | Trường hợp 1 (Chấp nhận lời mời):<br>+ 4.1. Nếu không tìm thấy lời mời, hệ thống báo "Không tìm thấy lời mời hoặc mã xác thực không hợp lệ".<br>+ 4.2. Nếu lời mời đã được xử lý, hệ thống báo "Lời mời này đã được xử lý trước đó".<br>+ 4.3. Nếu lời mời hết hạn, hệ thống báo "Lời mời này đã hết hạn hiệu lực".<br>+ 4.4. Nếu email không khớp, hệ thống báo "Lời mời này không thuộc về tài khoản email của bạn".<br>+ 4.5. Nếu không gian đã bị xoá, hệ thống báo "Không gian làm việc này không còn tồn tại".<br>+ 4.6. Nếu không gian đang bị tạm đình chỉ, hệ thống báo "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 7.1. Khi lỗi, khung lời mời hiện hộp thông báo, trang liên kết hiện dòng lỗi đỏ; nếu không có nội dung lỗi thì hiện "Không thể chấp nhận lời mời".<br>Trường hợp 2 (Từ chối lời mời):<br>+ 3.1. Nếu không tìm thấy lời mời, hệ thống báo "Không tìm thấy lời mời".<br>+ 3.2. Nếu lời mời đã được xử lý, hệ thống báo "Lời mời này đã được xử lý trước đó".<br>+ 3.3. Nếu email không khớp, hệ thống báo "Lời mời này không thuộc về tài khoản email của bạn".<br>+ 5.1. Khi lỗi, giao diện hiện hộp thông báo với nội dung lỗi hoặc "Không thể từ chối lời mời". |

**Hình 36: Lược đồ tuần tự "Duyệt lời mời"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.5.6. Duyệt lời mời".

### Giải thích code

**Điểm đáng chú ý:**
- **Lệch diagram:** trang "Workspace" vẽ use case "Duyệt lời mời" nối với Project Manager và Project Member, nhưng người được mời **chưa phải thành viên** (và có thể chưa có vai trò nào), nên bảng ghi actor là User. Use case này gộp hai endpoint: `POST /workspaces/invitations/{token}/accept` và `.../reject` (`WorkspaceInvitationService.acceptInvitation / rejectInvitation`), kèm `GET /workspaces/invitations/me` để hiện khung lời mời.
- **Khung lời mời chỉ hiện lời mời còn hạn và không gian chưa xoá** (`findActiveInvitationsByEmail`: `expiresAt > now`, `deletedAt IS NULL`, so email không phân biệt hoa thường); `PendingInvitationsBanner` nằm trên `HomePage`, và bấm thông báo `WORKSPACE_INVITATION` chỉ mở trang chủ.
- **Trang liên kết trong email không có nút "Từ chối"** (`AcceptInvitationPage` chỉ có "Chấp nhận lời mời" và nút quay lại); từ chối chỉ làm được ở khung trên trang chủ.
- **Lời mời hết hạn không được lưu trạng thái hết hạn (lỗi đã biết #110):** `acceptInvitation` đặt `EXPIRED` rồi ném `AppException` trong cùng `@Transactional`, nên giao dịch bị rollback; lời mời quá hạn vẫn `PENDING` trong CSDL (`workspace/CLAUDE.md` ghi ngược lại). `rejectInvitation` không kiểm tra hạn, không gian đã xoá hay đang đình chỉ, nên từ chối vẫn được trong các tình huống đó.
- **Tư cách thành viên cũ:** kích hoạt lại dòng `workspace_member` cũ và **ghi đè vai trò bằng vai trò trong lời mời**; các dòng `project_member` đã bị đặt `REMOVED` lúc rời/bị loại (BR-WS-03, #2) không tự khôi phục.
- **Mã lời mời là bí mật duy nhất:** ngoài mã còn phải đăng nhập đúng email nên liên kết lộ ra cũng không dùng được với tài khoản khác. Endpoint chấp nhận/từ chối không nằm trong nhóm giới hạn tần suất.
- **Side effect:** không thông báo cho người mời, không ghi nhật ký hoạt động, không WebSocket. **Bảng liên quan:** đọc "user", "workspace", "workspace_invitation"; ghi "workspace_member", "workspace_invitation".

---

**Bảng 37: Đặc tả chức năng "Quản lý thành viên"**

| [37] | Quản lý thành viên (Manage members) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở "Cài đặt & Thành viên", chọn tab "Thành viên & Phân quyền". |
| **Description** | Use case này cho phép xem danh sách thành viên của không gian làm việc (tìm theo tên hoặc email, lọc theo vai trò), cho Chủ sở hữu đổi vai trò thành viên, và cho Chủ sở hữu hoặc Trưởng dự án loại bỏ thành viên khỏi không gian. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của không gian; không gian chưa bị xoá.<br>- Đổi vai trò: actor là Chủ sở hữu. Loại bỏ thành viên: actor là Chủ sở hữu hoặc Trưởng dự án (Trưởng dự án chỉ loại được thành viên thường).<br>- Đổi vai trò và loại bỏ: không gian không bị tạm đình chỉ. |
| **Post-Conditions** | - Xem danh sách: không có dữ liệu nào thay đổi.<br>- Đổi vai trò: vai trò mới được lưu; thành viên bị đổi (nếu không phải chính actor) nhận thông báo "Vai trò trong Không gian làm việc đã thay đổi".<br>- Loại bỏ: thành viên chuyển sang đã bị loại (REMOVED) và mất quyền ở mọi dự án của không gian; các công việc chưa hoàn thành của họ bị gỡ người nhận và đánh dấu "Cần phân công lại"; các kết nối thời gian thực của họ trong không gian bị đóng. |
| **Main Flow** | Trường hợp 1 (Xem danh sách thành viên):<br>1. Actor chọn tab "Thành viên & Phân quyền"; có thể nhập từ khoá tên hoặc email, hoặc chọn vai trò để lọc.<br>2. Giao diện gửi yêu cầu lấy danh sách (tối đa 50 thành viên).<br>3. Hệ thống kiểm tra không gian còn tồn tại và actor là thành viên hoạt động.<br>4. Hệ thống lọc các thành viên đang hoạt động theo từ khoá và vai trò, có phân trang.<br>5. Giao diện hiện bảng gồm tên, email, vai trò, ngày tham gia và các thao tác phù hợp với quyền của actor.<br>Trường hợp 2 (Đổi vai trò):<br>1. Chủ sở hữu chọn vai trò mới (Thành viên, Quản lý dự án hoặc Chủ sở hữu) trong ô chọn ở dòng thành viên (dòng của Chủ sở hữu không có ô chọn).<br>2. Giao diện gửi yêu cầu đổi vai trò.<br>3. Hệ thống kiểm tra tính hợp lệ:<br>- Actor là Chủ sở hữu và không gian không bị tạm đình chỉ.<br>- Thành viên thuộc không gian và đang hoạt động.<br>- Nếu hạ một Chủ sở hữu xuống, không gian phải còn ít nhất một Chủ sở hữu khác.<br>4. Hệ thống lưu vai trò mới.<br>5. Nếu vai trò thực sự đổi và người bị đổi không phải actor, hệ thống gửi thông báo cho người đó.<br>6. Giao diện tải lại danh sách.<br>Trường hợp 3 (Loại bỏ thành viên):<br>1. Actor nhấn biểu tượng loại bỏ ở dòng thành viên (không hiện ở dòng Chủ sở hữu).<br>2. Giao diện hiện hộp xác nhận kèm lưu ý về công việc chưa hoàn thành; actor nhấn "Loại bỏ khỏi nhóm".<br>3. Giao diện gửi yêu cầu loại bỏ.<br>4. Hệ thống kiểm tra tính hợp lệ:<br>- Actor là Chủ sở hữu hoặc Trưởng dự án; không gian không bị tạm đình chỉ.<br>- Thành viên thuộc không gian.<br>- Không loại Chủ sở hữu duy nhất; Trưởng dự án chỉ loại được thành viên thường.<br>5. Hệ thống chuyển thành viên sang đã bị loại và gỡ họ khỏi mọi dự án trong không gian (kể cả dự án đã xoá).<br>6. Sau khi lưu, hệ thống đóng các kết nối thời gian thực của họ trong không gian.<br>7. Hệ thống đánh dấu các công việc chưa hoàn thành của họ là cần phân công lại, gỡ họ khỏi người nhận của công việc và công việc con chưa xong.<br>8. Giao diện tải lại danh sách. |
| **Alternate Flow** | + 2.1 (Trường hợp 3). Nếu actor nhấn "Hủy" ở hộp xác nhận, không có gì thay đổi.<br>+ 4.1 (Trường hợp 3). Nếu thành viên đã bị loại từ trước, hệ thống không làm gì và vẫn báo thành công. |
| **Exception Flow** | Trường hợp 1 (Xem danh sách thành viên):<br>+ 3.1. Nếu không gian không tồn tại hoặc đã bị xoá, hệ thống báo "Không gian làm việc không tồn tại hoặc đã bị xóa".<br>+ 3.2. Nếu actor không phải thành viên hoạt động, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 1.1. Nếu actor chỉ là thành viên thường, giao diện không có đường vào trang này (màn hình "Không có quyền truy cập (403)").<br>Trường hợp 2 (Đổi vai trò):<br>+ 3.1. Nếu actor không phải Chủ sở hữu, hệ thống báo "Chỉ Chủ sở hữu (Owner) mới có quyền thực hiện thao tác này".<br>+ 3.2. Nếu không gian đang bị tạm đình chỉ, hệ thống báo "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 3.3. Nếu không tìm thấy thành viên, hệ thống báo "Không tìm thấy thành viên trong Không gian làm việc".<br>+ 3.4. Nếu thành viên không còn hoạt động, hệ thống báo "Không thể thay đổi vai trò của thành viên không còn hoạt động".<br>+ 3.5. Nếu hạ vai trò của Chủ sở hữu duy nhất, hệ thống báo "Không thể hạ quyền vì đây là Chủ sở hữu (Owner) duy nhất của Không gian làm việc".<br>+ 6.1. Khi lỗi, giao diện hiện hộp thông báo với nội dung lỗi hoặc "Không thể đổi vai trò".<br>Trường hợp 3 (Loại bỏ thành viên):<br>+ 4.1. Nếu actor là thành viên thường, hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu mới có quyền thực hiện thao tác này".<br>+ 4.2. Nếu không gian đang bị tạm đình chỉ, hệ thống báo "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.3. Nếu không tìm thấy thành viên, hệ thống báo "Không tìm thấy thành viên trong Không gian làm việc".<br>+ 4.4. Nếu loại Chủ sở hữu duy nhất, hệ thống báo "Không thể xóa Chủ sở hữu duy nhất của Không gian làm việc".<br>+ 4.5. Nếu Trưởng dự án loại một Trưởng dự án khác hoặc Chủ sở hữu, hệ thống báo "Trưởng dự án chỉ có quyền loại bỏ Thành viên thông thường".<br>+ 8.1. Khi lỗi, giao diện hiện hộp thông báo với nội dung lỗi hoặc "Không thể loại bỏ thành viên". |

**Hình 37: Lược đồ tuần tự "Quản lý thành viên"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.5.7. Quản lý thành viên".

### Giải thích code

**Điểm đáng chú ý:**
- **Gộp ba endpoint** theo diagram trang "Workspace" ("Quản lý thành viên"): `GET /workspaces/{id}/members` (`WorkspaceMemberService.getMembers`), `PATCH .../members/{memberId}/role` (`changeMemberRole`) và `DELETE .../members/{memberId}` (`removeMember`). Actor ba trường hợp khác nhau: xem (mọi thành viên), đổi vai trò (chỉ Chủ sở hữu), loại bỏ (Chủ sở hữu hoặc Trưởng dự án).
- **Giao diện chặt hơn API:**
  - Trang cài đặt chỉ mở với Chủ sở hữu hoặc Trưởng dự án (`isManager`), nên thành viên thường không xem được danh sách trên giao diện dù API cho phép.
  - Giao diện không có ô đổi vai trò và nút loại bỏ ở dòng Chủ sở hữu, nên Chủ sở hữu không hạ hoặc loại được Chủ sở hữu khác (kể cả chính mình) từ giao diện, dù API cho phép khi còn từ hai Chủ sở hữu trở lên.
  - Nút loại bỏ vẫn hiện cho Trưởng dự án ở dòng Trưởng dự án khác, nhưng bấm sẽ bị chặn bằng thông báo ở 4.5.
  - Danh sách chỉ lấy 50 thành viên đầu (`size: 50`, không có nút trang), nên không gian có hơn 50 thành viên chỉ thấy 50 người, phần còn lại phải tìm bằng ô tìm kiếm.
- **Chuyển quyền sở hữu = đổi vai trò:** cho phép nhiều Chủ sở hữu (`WorkspaceRole.OWNER`); muốn chuyển, Chủ sở hữu nâng người khác lên Chủ sở hữu rồi mới rời được (BR-WS-01/02).
- **Đếm Chủ sở hữu không khoá (lỗi đã biết #112):** hai Chủ sở hữu cùng lúc hạ hoặc loại nhau có thể khiến không gian không còn Chủ sở hữu hoạt động.
- **Chỉ đổi vai trò thành viên đang hoạt động** (#52); thành viên đã bị loại không còn trong danh sách nhưng API vẫn có thể bị gọi bằng id, nên có lỗi 3.4.
- **Thông báo đổi vai trò (#45):** loại `WORKSPACE_ROLE_CHANGED`, nội dung chèn thẳng tên enum ("đã được đổi thành PROJECT_MANAGER"), không dùng nhãn tiếng Việt. Người bị loại bỏ **không** được thông báo.
- **Hệ quả của loại bỏ và rời (BR-WS-03, #2, #50), cùng một giao dịch:** `ProjectMemberRepository.removeAllActiveByUserIdAndWorkspaceId` đặt mọi dòng dự án đang hoạt động thành `REMOVED` (kể cả dự án đã xoá); `TaskRepository.markNeedsReassignmentByUserInWorkspace` đặt `needs_reassignment` cho công việc chưa hoàn thành ở dự án chưa xoá; `TaskAssigneeRepository.deleteUncompletedByUserIdAndWorkspaceId` và `SubtaskRepository.unassignUncompletedByUserIdAndWorkspaceId` gỡ người nhận; `WebSocketSessionRegistry.closeUserWorkspaceSessions` đóng phiên sau commit.
- **Tên vai trò lệch nhau:** thông báo lỗi của backend dùng "Trưởng dự án", giao diện dùng "Quản lý dự án" cho cùng vai trò `PROJECT_MANAGER`.
- **Side effect:** thông báo đổi vai trò (trường hợp 2), không ghi nhật ký hoạt động, không WebSocket đẩy dữ liệu. **Bảng liên quan:** đọc "workspace", "workspace_member", "user"; ghi "workspace_member", "project_member", "task", "task_assignee", "subtask", "notification".

---

**Bảng 38: Đặc tả chức năng "Rời khỏi Workspace"**

| [38] | Rời khỏi Workspace (Leave workspace) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor nhấn "Rời khỏi không gian" ở tab "Thành viên & Phân quyền" trong "Cài đặt & Thành viên". |
| **Description** | Use case này cho phép thành viên tự rời khỏi một không gian làm việc. Các công việc chưa hoàn thành của họ được đánh dấu để giao lại cho người khác. Chủ sở hữu duy nhất phải chuyển quyền trước khi rời. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của không gian; không gian chưa bị xoá và không bị tạm đình chỉ.<br>- Nếu actor là Chủ sở hữu thì không gian phải còn ít nhất một Chủ sở hữu khác. |
| **Post-Conditions** | - Actor chuyển sang đã rời (REMOVED), không còn thấy không gian trong danh sách và mất quyền ở mọi dự án của không gian.<br>- Các công việc chưa hoàn thành của actor bị gỡ người nhận và đánh dấu "Cần phân công lại"; actor cũng bị gỡ khỏi công việc con chưa xong.<br>- Các kết nối thời gian thực của actor trong không gian bị đóng; giao diện quay về trang không gian làm việc. |
| **Main Flow** | 1. Actor nhấn "Rời khỏi không gian".<br>2. Giao diện hiện hộp xác nhận kèm lưu ý rằng công việc chưa hoàn thành sẽ được đánh dấu "Cần phân công lại"; actor nhấn "Rời khỏi không gian làm việc".<br>3. Giao diện gửi yêu cầu rời.<br>4. Hệ thống kiểm tra tính hợp lệ:<br>- Không gian còn tồn tại và actor là thành viên hoạt động.<br>- Không gian không bị tạm đình chỉ.<br>- Nếu actor là Chủ sở hữu thì còn ít nhất một Chủ sở hữu khác.<br>5. Hệ thống chuyển actor sang đã rời và gỡ actor khỏi mọi dự án trong không gian (kể cả dự án đã xoá).<br>6. Sau khi lưu, hệ thống đóng các kết nối thời gian thực của actor trong không gian.<br>7. Hệ thống đánh dấu công việc chưa hoàn thành của actor là cần phân công lại và gỡ actor khỏi người nhận của công việc và công việc con chưa xong.<br>8. Giao diện tải lại danh sách không gian (tự chọn không gian khác nếu còn) và chuyển về trang không gian làm việc. |
| **Alternate Flow** | + 3.1. Nếu actor nhấn "Hủy" ở hộp xác nhận, không có gì thay đổi. |
| **Exception Flow** | + 4.1. Nếu không gian không tồn tại hoặc đã bị xoá, hệ thống báo "Không gian làm việc không tồn tại hoặc đã bị xóa".<br>+ 4.2. Nếu actor không phải thành viên hoạt động, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 4.3. Nếu không gian đang bị tạm đình chỉ, hệ thống báo "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 4.4. Nếu actor là Chủ sở hữu duy nhất, hệ thống báo "Bạn là Chủ sở hữu duy nhất. Vui lòng chuyển giao quyền Chủ sở hữu cho thành viên khác trước khi rời."<br>+ 8.1. Khi lỗi, giao diện hiện hộp thông báo với nội dung lỗi hoặc "Không thể rời khỏi Không gian làm việc". |

**Hình 38: Lược đồ tuần tự "Rời khỏi Workspace"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.5.8. Rời khỏi Workspace".

### Giải thích code

**Điểm đáng chú ý:**
- **Thành viên thường không rời được từ giao diện:** nút "Rời khỏi không gian" nằm trong `WorkspaceSettingsPage`, trang này chỉ mở được với Chủ sở hữu hoặc Trưởng dự án; API `POST /workspaces/{id}/leave` (`WorkspaceMemberService.leaveWorkspace`) cho mọi thành viên hoạt động rời. Diagram trang "Workspace" nối use case này với cả Project Member theo API; đây là chỗ giao diện thiếu so với code (nên ghi vào `docs/KNOWN_BUGS.md` nếu muốn sửa).
- **Chủ sở hữu duy nhất phải chuyển quyền trước** (BR-WS-02): nâng một thành viên lên Chủ sở hữu qua bảng 37, sau đó mới rời. Kiểm tra đếm không khoá, có thể sai khi hai Chủ sở hữu cùng rời (lỗi đã biết #112).
- **Giống "loại bỏ thành viên" ở hệ quả** (BR-WS-03, #2, #50) nhưng khác ở quyền: rời không cần vai trò quản lý, không có kiểm tra "Trưởng dự án chỉ loại được thành viên thường". Mời lại và chấp nhận sẽ kích hoạt lại tư cách thành viên nhưng không khôi phục quyền ở các dự án cũ.
- **Không gian đang bị tạm đình chỉ chặn việc rời** (`requireNotSuspended`, #60), nên người dùng bị kẹt trong không gian đó cho đến khi quản trị viên mở lại.
- **Side effect:** không thông báo cho Chủ sở hữu hay Trưởng dự án, không ghi nhật ký hoạt động; công việc cần giao lại chỉ hiện ở cờ `needs_reassignment`. **Bảng liên quan:** ghi "workspace_member", "project_member", "task", "task_assignee", "subtask".
