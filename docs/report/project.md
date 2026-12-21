# Báo cáo đặc tả chức năng: Module Dự án (project)

---

**Bảng 39: Đặc tả chức năng "Tạo Project"**

| [39] | Tạo Project (Create project) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Actor nhấn "Tạo dự án mới" ở trang danh sách dự án (hoặc nút tạo ở khung "Chưa có dự án nào"). |
| **Description** | Use case này cho phép Chủ sở hữu hoặc Trưởng dự án của không gian làm việc tạo một dự án mới (tên, mô tả, thời gian) trong không gian đang dùng. Người tạo tự động là Trưởng dự án của dự án vừa tạo. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của không gian làm việc với vai trò Chủ sở hữu hoặc Trưởng dự án (vai trò ở cấp không gian).<br>- Không gian làm việc chưa bị xoá và không bị tạm đình chỉ. |
| **Post-Conditions** | - Dự án mới được lưu ở trạng thái hoạt động; người tạo là thành viên duy nhất với vai trò Trưởng dự án.<br>- Hệ thống ghi nhật ký hoạt động "Tạo dự án".<br>- Giao diện tải lại danh sách, đóng hộp thoại và mở luôn trang chi tiết của dự án mới. |
| **Main Flow** | 1. Actor mở hộp thoại "Tạo dự án mới".<br>2. Actor nhập tên (bắt buộc), mô tả (không bắt buộc), ngày bắt đầu (bắt buộc, mặc định là hôm nay), ngày kết thúc dự kiến (không bắt buộc) rồi nhấn "Tạo".<br>3. Giao diện kiểm tra ngày kết thúc không trước ngày bắt đầu, đổi nút sang trạng thái đang xử lý và gửi yêu cầu tạo.<br>4. Hệ thống kiểm tra dữ liệu:<br>- Tên không trống, dài từ 2 đến 100 ký tự.<br>- Mô tả tối đa 2000 ký tự.<br>- Ngày bắt đầu không trống.<br>5. Hệ thống kiểm tra không gian còn tồn tại và actor là thành viên hoạt động với vai trò Chủ sở hữu hoặc Trưởng dự án.<br>6. Hệ thống kiểm tra ngày kết thúc không trước ngày bắt đầu và không gian không bị tạm đình chỉ.<br>7. Hệ thống lưu dự án ở trạng thái hoạt động (bỏ khoảng trắng đầu và cuối của tên, mô tả) rồi thêm actor làm thành viên với vai trò Trưởng dự án.<br>8. Hệ thống ghi nhật ký hoạt động và trả về thông tin dự án vừa tạo.<br>9. Giao diện tải lại danh sách, đóng hộp thoại và mở trang chi tiết dự án mới. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu ngày kết thúc trước ngày bắt đầu, hộp thoại báo "Ngày kết thúc không thể trước ngày bắt đầu" và không gửi yêu cầu.<br>+ 4.1. Nếu dữ liệu không hợp lệ (tên quá ngắn hoặc quá dài, mô tả quá dài, thiếu ngày bắt đầu), hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 5.1. Nếu không gian không tồn tại hoặc đã bị xoá, hệ thống báo "Không gian làm việc không tồn tại hoặc đã bị xóa".<br>+ 5.2. Nếu actor không phải thành viên hoạt động của không gian, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 5.3. Nếu actor chỉ là thành viên thường của không gian, hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu mới có quyền thực hiện thao tác này".<br>+ 6.1. Nếu ngày kết thúc trước ngày bắt đầu (gọi thẳng API), hệ thống báo "Ngày kết thúc dự án không thể trước ngày bắt đầu".<br>+ 6.2. Nếu không gian đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 7.1. Nếu không tìm thấy tài khoản của actor, hệ thống báo "Không tìm thấy thông tin người dùng".<br>+ 9.1. Nếu có lỗi khi tạo (mất kết nối, lỗi máy chủ), hộp thoại hiện khung báo lỗi màu đỏ, nội dung đã nhập được giữ lại để thử lại. |

**Hình 39: Lược đồ tuần tự "Tạo Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.6.1. Tạo Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Actor là vai trò cấp không gian:** "Project Manager" ở use case này là `WorkspaceRole.PROJECT_MANAGER`, không phải thành viên của một dự án nào. `WorkspaceSecurityService.requireOwnerOrManager` quyết định ai được tạo; hàm `ProjectSecurityService.canCreateProjectInWorkspace` có sẵn nhưng không được gọi. Thành viên thường của không gian không thấy nút tạo và bị 403 nếu gọi thẳng API. trang "Project" cũ nối use case này với Project Manager chung chung nên bản mới thêm Workspace Owner kế thừa Project Manager.
- **Thứ tự kiểm tra:** `@Valid` (400) → quyền ở cấp không gian (404/403) → ngày kết thúc (400) → không gian còn tồn tại (404 "Không tìm thấy Không gian làm việc", chỉ xảy ra khi không gian bị xoá giữa hai lần đọc) → tạm đình chỉ (403) → tài khoản (404). Giao diện kiểm tra ngày kết thúc trước nên lỗi ngày thường không tới backend.
- **Người tạo luôn thành Trưởng dự án,** kể cả Chủ sở hữu không gian (được ghi một dòng `project_member` với vai trò `PROJECT_MANAGER`). Dự án mới không có thành viên nào khác; muốn thêm người phải dùng use case "Quản lý thành viên" (bảng 45).
- **Ngày bắt đầu mặc định lệch múi giờ:** `CreateProjectModal` lấy `new Date().toISOString().split('T')[0]` (ngày theo UTC), nên từ 0h đến 7h sáng giờ Việt Nam ô ngày bắt đầu mặc định hiện **ngày hôm trước**.
- **Không giới hạn:** không kiểm tra trùng tên dự án, không giới hạn số dự án mỗi không gian, không kiểm tra ngày bắt đầu nằm trong quá khứ.
- **Trả `201 Created`** kèm `ProjectDetailResponse` (thống kê công việc toàn 0, 1 thành viên). Giao diện gọi lại `getWorkspaceProjects` rồi `onSelectProject(created.id)` nên người dùng vào thẳng trang dự án mới.
- **Side effect:** ghi nhật ký `PROJECT_CREATED` (sau khi giao dịch commit); không gửi thông báo, không đẩy WebSocket. **Bảng liên quan:** đọc "workspace", "workspace_member", "user"; ghi "project", "project_member", "activity_log".

---

**Bảng 40: Đặc tả chức năng "Xem danh sách Project"**

| [40] | Xem danh sách Project (View projects) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor chọn một không gian làm việc và mở mục "Dự án" trên trang chủ; hoặc đổi bộ lọc trạng thái, gõ từ khoá tìm kiếm ở trang danh sách. |
| **Description** | Use case này cho phép actor xem các dự án mà mình có quyền truy cập trong không gian đang dùng, kèm tiến độ tóm tắt; lọc theo trạng thái, tìm theo tên hoặc mô tả và mở một dự án để xem chi tiết. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của không gian làm việc.<br>- Không gian làm việc chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị các thẻ dự án mà actor có quyền xem.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor mở trang danh sách dự án; giao diện gửi yêu cầu lấy danh sách của không gian đang dùng (kèm bộ lọc trạng thái nếu đã chọn, mặc định là tất cả).<br>2. Hệ thống kiểm tra không gian còn tồn tại và actor là thành viên hoạt động.<br>3. Hệ thống lấy các dự án chưa xoá của không gian, mới tạo xếp trước: Chủ sở hữu thấy mọi dự án; các actor khác chỉ thấy dự án mà mình là thành viên hoạt động.<br>4. Với mỗi dự án, hệ thống đếm số thành viên, số công việc theo từng trạng thái, số công việc quá hạn, số Sprint đang chạy, tính phần trăm hoàn thành và xác định vai trò của actor trong dự án (Chủ sở hữu luôn là Trưởng dự án).<br>5. Giao diện hiển thị mỗi dự án một thẻ (tên, mô tả, trạng thái, thời gian, số thành viên, thanh tiến độ, vai trò). Actor gõ từ khoá để lọc theo tên hoặc mô tả ngay trên giao diện, hoặc đổi bộ lọc trạng thái (giao diện tải lại danh sách).<br>6. Actor nhấn vào một thẻ để mở trang chi tiết dự án. |
| **Alternate Flow** | + 5.1. Nếu actor chưa có dự án nào hoặc không có dự án khớp bộ lọc, giao diện hiện "Chưa có dự án nào" hoặc "Không tìm thấy dự án phù hợp"; Chủ sở hữu và Trưởng dự án của không gian thấy thêm nút tạo dự án đầu tiên. |
| **Exception Flow** | + 2.1. Nếu không gian không tồn tại hoặc đã bị xoá, hệ thống báo "Không gian làm việc không tồn tại hoặc đã bị xóa".<br>+ 2.2. Nếu actor không phải thành viên hoạt động của không gian, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 5.2. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện hiện nội dung lỗi hoặc "Không thể tải danh sách dự án". |

**Hình 40: Lược đồ tuần tự "Xem danh sách Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.6.2. Xem danh sách Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Phạm vi nhìn thấy theo vai trò cấp không gian:** `ProjectRepository.findAccessibleProjects[ByStatus]` trả mọi dự án cho Chủ sở hữu, còn Trưởng dự án và Thành viên của không gian chỉ thấy dự án có dòng `project_member` đang hoạt động (BR-PRJ-01: vai trò dự án độc lập với vai trò không gian). Vì vậy actor "Project Manager" và "Project Member" trong bảng chỉ cần là thành viên không gian; vai trò thật trong từng dự án nằm ở trường `currentUserRole` của thẻ.
- **Tìm kiếm chỉ chạy trên giao diện:** `ProjectListPage` lọc `projects` đã tải theo tên và mô tả bằng `includes` (không phân biệt hoa thường); không có API tìm kiếm (module `search` chưa làm). Chỉ bộ lọc trạng thái đi qua `?status=`. Không phân trang.
- **Hiệu năng:** số liệu của cả danh sách tính bằng vài truy vấn `GROUP BY` cố định (#15), không truy vấn riêng cho từng dự án.
- **Không báo tạm đình chỉ ở danh sách:** `ProjectSummaryResponse` không có cờ `suspended`, nên thẻ của dự án đang bị tạm đình chỉ trông bình thường; cờ chỉ có ở chi tiết (bảng 41). Việc đọc không bị chặn khi tạm đình chỉ.
- **Menu trên thẻ:** Trưởng dự án và Chủ sở hữu thấy nút ba chấm (mở, lưu trữ/khôi phục, xoá) ngay trên thẻ; các thao tác này chính là use case ở bảng 43 và 44.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "workspace", "workspace_member", "project", "project_member", "task", "sprint".

---

**Bảng 41: Đặc tả chức năng "Xem chi tiết và tiến độ Project"**

| [41] | Xem chi tiết và tiến độ Project (View project detail and progress) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor nhấn vào một dự án ở danh sách, hoặc vào trang chủ khi giao diện tự mở lại dự án đã chọn lần trước. |
| **Description** | Use case này cho phép actor xem thông tin chung của dự án (tên, mô tả, thời gian, trạng thái), danh sách thành viên và tổng quan tiến độ (số công việc theo trạng thái, quá hạn, phần trăm hoàn thành, Sprint đang chạy), đồng thời là điểm vào các tab công việc của dự án. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị trang dự án với tab "Tổng quan & Tiến độ"; dự án vừa mở được ghi nhớ trên trình duyệt để mở lại lần sau.<br>- Nếu dự án hoặc không gian đang bị tạm đình chỉ, giao diện hiện thanh cảnh báo kèm lý do và các tab chuyển sang chỉ đọc.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor chọn một dự án; giao diện ghi nhớ dự án vừa chọn, hiện trạng thái đang tải và gửi yêu cầu lấy chi tiết dự án.<br>2. Hệ thống tìm dự án, bảo đảm dự án và không gian chứa nó chưa bị xoá.<br>3. Hệ thống kiểm tra actor là thành viên hoạt động của dự án (Chủ sở hữu không gian được qua mà không cần là thành viên).<br>4. Hệ thống trả về:<br>- Thông tin dự án (tên, mô tả, ngày bắt đầu, ngày kết thúc, trạng thái, tên không gian).<br>- Vai trò của actor (Chủ sở hữu được tính là Trưởng dự án) và danh sách thành viên hoạt động.<br>- Thống kê công việc (tổng, theo từng trạng thái, quá hạn, phần trăm hoàn thành) và số Sprint đang chạy.<br>- Cờ tạm đình chỉ và lý do (nếu có).<br>5. Giao diện hiển thị phần đầu trang (tên, nhãn "Đang hoạt động" hoặc "Đã lưu trữ", thời gian) cùng các tab; nếu bị tạm đình chỉ thì hiện thanh cảnh báo. Trưởng dự án và Chủ sở hữu thấy thêm nút lưu trữ/khôi phục và nút cài đặt.<br>6. Tab "Tổng quan & Tiến độ" hiện ngay số liệu ở bước 4, đồng thời tải danh sách Sprint (để lọc) và số liệu tổng quan của phân hệ thống kê rồi cập nhật các biểu đồ.<br>7. Actor chuyển giữa các tab (Kanban, Công việc, Sprint, Trao đổi, Cuộc họp, Hoạt động, Thành viên). |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 2.1. Nếu không tìm thấy dự án (không tồn tại hoặc dự án, không gian đã bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.1. Nếu actor không phải thành viên hoạt động của dự án, hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 5.1. Nếu có lỗi khi tải, giao diện hiện nội dung lỗi hoặc "Không thể tải chi tiết dự án" cùng nút "Quay lại danh sách dự án".<br>+ 6.1. Nếu không tải được số liệu tổng quan hoặc danh sách Sprint, giao diện giữ số liệu ở bước 4 và không báo lỗi. |

**Hình 41: Lược đồ tuần tự "Xem chi tiết và tiến độ Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.6.3. Xem chi tiết và tiến độ Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Gộp "Xem tổng quan tiến độ" vào use case này:** trang "Project" cũ vẽ nó là use case riêng mở rộng (extend) từ "Xem chi tiết", nhưng không có endpoint riêng cho phần đó: thống kê công việc (`taskStats`, `activeSprintsCount`, `overdueTasksCount`) nằm sẵn trong `ProjectDetailResponse`. `ProjectDashboardView` dùng chúng làm giá trị ban đầu rồi mới gọi `GET /projects/{id}/dashboard/overview` và `GET /projects/{id}/sprints` (module `dashboard` và `sprint`, mô tả ở phân hệ riêng). Bản trang "Project" mới đã gộp.
- **Chủ sở hữu không gian mặc nhiên là Trưởng dự án** (BR-ACL-04): `requireProjectMember` cho qua, `getCurrentUserRole` trả `PROJECT_MANAGER` dù không có dòng thành viên; giao diện tính `isPM = currentUserRole === PROJECT_MANAGER || isWorkspaceOwner`.
- **Cờ tạm đình chỉ gộp hai cấp:** `suspended` là đúng nếu dự án **hoặc** không gian bị tạm đình chỉ; `suspensionReason` ưu tiên lý do của dự án. Khi tạm đình chỉ chỉ chặn ghi, đọc vẫn vào được; giao diện truyền `isReadOnly = isArchived || suspended` cho Kanban, Công việc, Sprint.
- **Lỗi tải tổng quan bị nuốt:** `ProjectDashboardView` chỉ `console.error` khi gọi dashboard hoặc danh sách Sprint thất bại, người dùng không thấy thông báo (số liệu ban đầu vẫn hiện).
- **Tab Thành viên dùng danh sách trong chi tiết,** không gọi `GET /projects/{id}/members`; endpoint đó chỉ dùng cho danh sách chọn người ở chat và hộp thoại sửa gợi ý AI.
- **Dự án đã xoá mềm** trả 404 ngay cả với Chủ sở hữu, vì mọi truy vấn qua `getAccessibleProject` (kể cả khi chỉ không gian bị xoá).
- **Side effect:** chỉ ghi `localStorage` (`tntask_last_selected_project`, `tntask_last_project_{workspaceId}`); không ghi nhật ký, không thông báo. **Bảng liên quan:** đọc "project", "workspace", "project_member", "task", "sprint".

---

**Bảng 42: Đặc tả chức năng "Cập nhật Project"**

| [42] | Cập nhật thông tin Project (Update project) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu mở tab "Cài đặt" (biểu tượng bánh răng ở đầu trang dự án), sửa thông tin rồi nhấn "Lưu thay đổi". |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu sửa tên, mô tả, ngày bắt đầu và ngày kết thúc của dự án. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án chưa bị xoá, chưa lưu trữ; dự án và không gian không bị tạm đình chỉ. |
| **Post-Conditions** | - Tên, mô tả, ngày bắt đầu và ngày kết thúc của dự án được cập nhật (mô tả hoặc ngày kết thúc để trống thì được xoá).<br>- Hệ thống ghi nhật ký hoạt động "Cập nhật thông tin dự án".<br>- Giao diện hiện "Cập nhật thông tin dự án thành công!" trong 3 giây và làm mới tên dự án ở các nơi hiển thị. |
| **Main Flow** | 1. Actor mở tab "Cài đặt"; form "Chỉnh sửa thông tin dự án" được điền sẵn dữ liệu hiện tại.<br>2. Actor sửa tên, mô tả, ngày bắt đầu, ngày kết thúc rồi nhấn "Lưu thay đổi".<br>3. Giao diện kiểm tra ngày kết thúc không trước ngày bắt đầu, đổi nút sang trạng thái đang xử lý và gửi yêu cầu cập nhật.<br>4. Hệ thống kiểm tra dữ liệu:<br>- Tên không trống, dài từ 2 đến 100 ký tự.<br>- Mô tả tối đa 2000 ký tự.<br>- Ngày bắt đầu không trống.<br>5. Hệ thống tìm dự án (chưa xoá).<br>6. Hệ thống kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu không gian.<br>7. Hệ thống kiểm tra dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ.<br>8. Hệ thống kiểm tra ngày kết thúc không trước ngày bắt đầu.<br>9. Hệ thống lưu thông tin mới (bỏ khoảng trắng đầu và cuối của tên, mô tả) và ghi nhật ký hoạt động.<br>10. Hệ thống trả về thông tin dự án sau khi cập nhật.<br>11. Giao diện hiện thông báo thành công trong 3 giây và làm mới thông tin dự án trên trang. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 3.1. Nếu ngày kết thúc trước ngày bắt đầu, giao diện báo "Ngày kết thúc không thể trước ngày bắt đầu" và không gửi yêu cầu.<br>+ 4.1. Nếu dữ liệu không hợp lệ, hệ thống báo "Dữ liệu đầu vào không hợp lệ".<br>+ 5.1. Nếu không tìm thấy dự án (không tồn tại hoặc dự án, không gian đã bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 6.1. Nếu actor không phải Trưởng dự án của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 7.1. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 7.2. Nếu dự án đã lưu trữ, hệ thống báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 8.1. Nếu ngày kết thúc trước ngày bắt đầu (gọi thẳng API), hệ thống báo "Ngày kết thúc dự án không thể trước ngày bắt đầu".<br>+ 11.1. Nếu có lỗi khi cập nhật, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Lỗi khi cập nhật dự án"; nội dung đã nhập được giữ lại. |

**Hình 42: Lược đồ tuần tự "Cập nhật Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.6.4. Cập nhật Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Không sửa được dự án đã lưu trữ:** `updateProject` gọi `requireWritableForUpdate`, nên dự án `ARCHIVED` bị 400 "Không thể thao tác trên Dự án đã lưu trữ (Archived)"; phải khôi phục (bảng 43) trước. Tab Cài đặt vẫn hiện form khi dự án đã lưu trữ hoặc bị tạm đình chỉ, người dùng chỉ biết bị từ chối sau khi bấm lưu.
- **Thứ tự kiểm tra:** `@Valid` → tìm dự án → quyền Trưởng dự án → tạm đình chỉ/lưu trữ → ngày kết thúc. Khoá dòng `FOR UPDATE` (`requireWritableForUpdate`, #62) bảo đảm lưu không đè lên thay đổi tạm đình chỉ/xoá đồng thời; `Project` dùng `@DynamicUpdate` nên chỉ ghi các cột đã đổi.
- **`PUT` còn nhận trường `status`** (`UpdateProjectRequest.status`) nhưng form không gửi; gọi thẳng API với `status` thì đổi được trạng thái và ghi `PROJECT_ARCHIVED`/`PROJECT_UNARCHIVED` thay cho `PROJECT_UPDATED` (#44). Vì dự án đã lưu trữ bị chặn ở bước 7 nên không mở lại được bằng `PUT`.
- **Để trống là xoá:** giao diện gửi `undefined` khi mô tả hoặc ngày kết thúc trống, backend đặt `description`/`endDate` thành `null`; không có cách "giữ nguyên" từng trường.
- **Lưu ý kiểm tra:** giao diện báo lỗi bằng `alert()` của trình duyệt (không phải khung lỗi trong trang).
- **Side effect:** ghi nhật ký `PROJECT_UPDATED` (sau commit); không gửi thông báo cho thành viên, không đẩy WebSocket. **Bảng liên quan:** ghi "project", "activity_log".

---

**Bảng 43: Đặc tả chức năng "Lưu trữ / Khôi phục Project"**

| [43] | Lưu trữ / Khôi phục Project (Archive / Restore project) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trường hợp 1: Trưởng dự án hoặc Chủ sở hữu nhấn "Lưu trữ" ở đầu trang dự án, "Lưu trữ dự án" ở tab "Cài đặt" hoặc trong menu của thẻ dự án ở trang danh sách. Trường hợp 2: nhấn "Khôi phục" ở cùng các vị trí khi dự án đã lưu trữ. |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu chuyển dự án sang trạng thái đã lưu trữ (vẫn xem được lịch sử nhưng không tạo mới công việc, Sprint…) hoặc mở lại dự án để tiếp tục làm việc. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án chưa bị xoá; dự án và không gian không bị tạm đình chỉ.<br>- Trường hợp 1: dự án đang hoạt động. Trường hợp 2: dự án đã lưu trữ. |
| **Post-Conditions** | - Trường hợp 1: dự án chuyển sang đã lưu trữ; giao diện hiện nhãn "Đã lưu trữ" và các tab Kanban, Công việc, Sprint chuyển sang chỉ đọc.<br>- Trường hợp 2: dự án chuyển lại sang hoạt động và các thao tác ghi được mở lại.<br>- Hệ thống ghi nhật ký hoạt động "Lưu trữ dự án" hoặc "Mở lại dự án".<br>- Không có thông báo nào gửi cho thành viên. |
| **Main Flow** | Trường hợp 1 (Lưu trữ):<br>1. Actor nhấn "Lưu trữ" (hoặc "Lưu trữ dự án").<br>2. Giao diện hiện hộp xác nhận "Bạn có chắc chắn muốn lưu trữ dự án này? Thao tác tạo mới Sprint và Task sẽ bị hạn chế."; actor xác nhận.<br>3. Giao diện gửi yêu cầu lưu trữ dự án.<br>4. Hệ thống tìm dự án (chưa xoá), kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu, kiểm tra dự án và không gian không bị tạm đình chỉ.<br>5. Hệ thống đặt trạng thái dự án là đã lưu trữ, lưu lại và ghi nhật ký hoạt động.<br>6. Hệ thống trả về thông tin dự án sau khi lưu trữ.<br>7. Giao diện cập nhật nhãn "Đã lưu trữ", nút đổi thành "Khôi phục", khoá thao tác ghi ở các tab; nếu thao tác từ danh sách thì tải lại danh sách.<br>Trường hợp 2 (Khôi phục):<br>1. Actor nhấn "Khôi phục" (hoặc "Khôi phục dự án").<br>2. Giao diện hiện hộp xác nhận "Bạn có muốn mở lại dự án này để tiếp tục hoạt động?"; actor xác nhận.<br>3. Giao diện gửi yêu cầu khôi phục dự án.<br>4. Hệ thống tìm dự án, kiểm tra quyền và kiểm tra không bị tạm đình chỉ như trường hợp 1.<br>5. Hệ thống đặt trạng thái dự án là hoạt động, lưu lại và ghi nhật ký hoạt động.<br>6. Hệ thống trả về thông tin dự án sau khi khôi phục.<br>7. Giao diện cập nhật nhãn "Đang hoạt động", nút đổi lại thành "Lưu trữ" và mở lại thao tác ghi ở các tab. |
| **Alternate Flow** | Không có |
| **Exception Flow** | Cả hai trường hợp:<br>+ 4.1. Nếu không tìm thấy dự án (không tồn tại hoặc dự án, không gian đã bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.2. Nếu actor không phải Trưởng dự án của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 4.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 7.1. Nếu có lỗi khi thao tác, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Lỗi thao tác"; trạng thái dự án không đổi. |

**Hình 43: Lược đồ tuần tự "Lưu trữ / Khôi phục Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.6.5. Lưu trữ / Khôi phục Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Lệch diagram:** trang "Project" cũ đặt tên "Lưu trữ/Đóng Project". Code chỉ có trạng thái `ACTIVE` và `ARCHIVED` (không có "Đóng") và có thêm thao tác khôi phục (`PATCH /projects/{id}/unarchive`), nên bản mới gộp thành "Lưu trữ / Khôi phục Project" (BR-PRJ-04).
- **Hai endpoint, không kiểm tra trạng thái hiện tại:** `archiveProject` và `unarchiveProject` chỉ đặt cờ rồi lưu; gọi lưu trữ trên dự án đã lưu trữ (hoặc khôi phục dự án đang hoạt động) vẫn thành công và ghi thêm một dòng nhật ký. Giao diện chỉ cho bấm đúng nút theo trạng thái nên không gặp.
- **Chỉ chặn tạm đình chỉ, không chặn lưu trữ:** hai hàm dùng `requireNotSuspendedForUpdate` (khoá `FOR UPDATE`, #62) chứ không dùng `requireWritable`, nên dự án đã lưu trữ vẫn khôi phục, xoá, loại thành viên được (xem Rules trong `modules/project/CLAUDE.md`).
- **Lưu trữ chỉ là một cờ:** không đổi dữ liệu con. Hiệu lực nằm ở các module khác: task, sprint, chat, meeting, ai gọi `ProjectSecurityService.requireWritable` trước khi ghi và nhận 400 "Không thể thao tác trên Dự án đã lưu trữ (Archived)"; đọc vẫn bình thường. Giao diện truyền `isReadOnly` cho các tab.
- **Ba nơi kích hoạt** (đầu trang, tab Cài đặt, menu thẻ ở danh sách) cùng gọi hai endpoint này; từ danh sách chỉ tải lại danh sách, từ trang dự án thì `setProject(updated)` và `onProjectUpdated`.
- **Side effect:** nhật ký `PROJECT_ARCHIVED` / `PROJECT_UNARCHIVED` (sau commit); không thông báo, không WebSocket. **Bảng liên quan:** ghi "project", "activity_log".

---

**Bảng 44: Đặc tả chức năng "Xóa Project"**

| [44] | Xóa Project (Delete project) |
|---|---|
| **Actor** | Workspace Owner, Project Manager |
| **Trigger** | Trưởng dự án hoặc Chủ sở hữu nhấn "Xóa dự án" ở vùng nguy hiểm của tab "Cài đặt" hoặc trong menu của thẻ dự án ở trang danh sách. |
| **Description** | Use case này cho phép Trưởng dự án hoặc Chủ sở hữu xoá dự án. Dự án chỉ bị đánh dấu xoá (xoá mềm): biến mất khỏi danh sách và không truy cập được nữa, dữ liệu bên trong không bị xoá khỏi cơ sở dữ liệu. |
| **Pre-Conditions** | - Actor đã đăng nhập và là Trưởng dự án của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án chưa bị xoá; dự án và không gian không bị tạm đình chỉ. |
| **Post-Conditions** | - Dự án được đánh dấu đã xoá; mọi thao tác sau đó trên dự án (kể cả các Sprint, công việc, trao đổi, cuộc họp bên trong) đều báo không tìm thấy.<br>- Các phiên thời gian thực đang theo dõi dự án bị đóng.<br>- Hệ thống ghi nhật ký hoạt động "Xóa dự án".<br>- Giao diện về trang danh sách và dự án không còn trong danh sách. |
| **Main Flow** | 1. Actor nhấn "Xóa dự án".<br>2. Giao diện hiện hộp xác nhận "Bạn có chắc chắn muốn xóa dự án này không? Toàn bộ Task, Sprint và dữ liệu liên quan sẽ bị xóa mềm."; actor xác nhận.<br>3. Giao diện gửi yêu cầu xoá dự án.<br>4. Hệ thống tìm dự án (chưa xoá), kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu, kiểm tra dự án và không gian không bị tạm đình chỉ.<br>5. Hệ thống ghi thời điểm xoá vào dự án và ghi nhật ký hoạt động.<br>6. Sau khi lưu xong, hệ thống đóng mọi phiên thời gian thực đang theo dõi dự án.<br>7. Hệ thống trả về kết quả thành công.<br>8. Giao diện quay về trang danh sách dự án (từ trang chi tiết) và tải lại danh sách. |
| **Alternate Flow** | Không có |
| **Exception Flow** | + 4.1. Nếu không tìm thấy dự án (không tồn tại hoặc dự án, không gian đã bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 4.2. Nếu actor không phải Trưởng dự án của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 4.3. Nếu dự án đang bị quản trị viên hệ thống tạm đình chỉ, hệ thống báo "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>"; nếu cả không gian bị tạm đình chỉ thì báo "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>".<br>+ 8.1. Nếu có lỗi khi xoá, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Không thể xóa dự án"; dự án vẫn còn. |

**Hình 44: Lược đồ tuần tự "Xóa Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.6.6. Xóa Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Xoá mềm chỉ trên dòng `project`:** `deleteProject` đặt `deletedAt`; Sprint, công việc, chat, cuộc họp không bị đụng nhưng không truy cập được vì mọi đường vào đều qua `ProjectSecurityService.getAccessibleProject` (404). Lời nhắc ở tab Cài đặt ("xóa dự án cùng toàn bộ công việc và dữ liệu liên quan") và hộp xác nhận ("bị xóa mềm") nói hơi khác nhau; thực tế dữ liệu con còn nguyên.
- **Không có cách khôi phục dự án đã xoá** trong ứng dụng (không có endpoint, `AdminServiceImpl` cũng tra `deletedAt IS NULL`); phải sửa trực tiếp cơ sở dữ liệu.
- **Không bắt gõ lại tên:** khác với xoá Workspace (bảng 34), xoá dự án chỉ cần một hộp xác nhận.
- **Xoá được cả dự án đã lưu trữ:** chỉ chặn tạm đình chỉ (`requireNotSuspendedForUpdate`).
- **Đóng WebSocket (#50):** `WebSocketSessionRegistry.closeProjectSessions(projectId)` chạy sau commit; người đang mở Kanban hoặc chat của dự án bị ngắt và SUBSCRIBE lại bị từ chối.
- **Side effect:** nhật ký `PROJECT_DELETED` (sau commit); không gửi thông báo cho thành viên. **Bảng liên quan:** ghi "project", "activity_log".

---

**Bảng 45: Đặc tả chức năng "Quản lý thành viên Project"**

| [45] | Quản lý thành viên Project (Manage project members) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Thành viên" của trang dự án. Trưởng dự án hoặc Chủ sở hữu nhấn "Thêm thành viên", nút "Nâng quyền PM" / "Hạ quyền Member" hoặc biểu tượng loại khỏi dự án ở dòng thành viên. |
| **Description** | Use case này cho phép actor xem danh sách thành viên của dự án (tên, email, vai trò, ngày tham gia). Trưởng dự án và Chủ sở hữu còn thêm thành viên từ không gian làm việc vào dự án, đổi vai trò (Trưởng dự án hoặc Thành viên) và loại thành viên khỏi dự án. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Thêm, đổi vai trò và loại thành viên: actor là Trưởng dự án hoặc Chủ sở hữu không gian; dự án và không gian không bị tạm đình chỉ.<br>- Thêm và đổi vai trò: dự án chưa lưu trữ. |
| **Post-Conditions** | - Trường hợp 1: giao diện hiển thị bảng thành viên, không có dữ liệu nào thay đổi.<br>- Trường hợp 2: người được chọn là thành viên hoạt động của dự án với vai trò đã chọn; họ nhận thông báo "Bạn đã được thêm vào dự án".<br>- Trường hợp 3: vai trò của thành viên được đổi; nếu không phải tự đổi thì người đó nhận thông báo "Vai trò trong dự án đã thay đổi".<br>- Trường hợp 4: thành viên chuyển sang đã bị loại; công việc chưa hoàn thành của họ trong dự án được gỡ người nhận và đánh dấu cần phân công lại; họ không còn truy cập được dự án.<br>- Các thao tác thêm, đổi vai trò, loại đều được ghi nhật ký hoạt động; bảng thành viên trên giao diện được cập nhật ngay. |
| **Main Flow** | Trường hợp 1 (Xem thành viên):<br>1. Actor mở tab "Thành viên" ở trang dự án.<br>2. Giao diện hiển thị bảng thành viên lấy từ thông tin chi tiết dự án đã tải khi mở dự án (use case "Xem chi tiết và tiến độ Project"). Trưởng dự án và Chủ sở hữu thấy thêm cột "Thao tác" và nút "Thêm thành viên".<br>Trường hợp 2 (Thêm thành viên):<br>1. Trưởng dự án nhấn "Thêm thành viên"; giao diện lấy tối đa 100 thành viên của không gian, giữ lại người đang hoạt động và chưa thuộc dự án.<br>2. Trưởng dự án chọn thành viên, chọn vai trò (mặc định Thành viên, hoặc Trưởng dự án) rồi nhấn "Thêm".<br>3. Hệ thống tìm dự án, kiểm tra actor là Trưởng dự án hoặc Chủ sở hữu, dự án và không gian không bị tạm đình chỉ, dự án chưa lưu trữ.<br>4. Hệ thống kiểm tra người được thêm là thành viên hoạt động của không gian, có tài khoản và tài khoản không bị khoá.<br>5. Hệ thống kiểm tra người đó chưa là thành viên hoạt động của dự án, rồi tạo mới thành viên dự án với vai trò đã chọn.<br>6. Hệ thống gửi thông báo "Bạn đã được thêm vào dự án" cho người được thêm và ghi nhật ký hoạt động.<br>7. Hệ thống trả về thông tin thành viên mới; giao diện thêm vào bảng và đóng hộp thoại.<br>Trường hợp 3 (Đổi vai trò):<br>1. Trưởng dự án nhấn "Nâng quyền PM" hoặc "Hạ quyền Member" ở dòng thành viên; giao diện gửi vai trò ngược với vai trò hiện tại.<br>2. Hệ thống tìm dự án, kiểm tra quyền, kiểm tra không bị tạm đình chỉ và dự án chưa lưu trữ.<br>3. Hệ thống tìm thành viên trong dự án và kiểm tra thành viên đang hoạt động.<br>4. Nếu hạ Trưởng dự án xuống Thành viên mà chỉ còn một Trưởng dự án, hệ thống chỉ cho phép khi actor là Chủ sở hữu không gian.<br>5. Hệ thống lưu vai trò mới; nếu vai trò thực sự đổi và người bị đổi không phải actor thì gửi thông báo "Vai trò trong dự án đã thay đổi" cho họ; ghi nhật ký hoạt động.<br>6. Giao diện cập nhật vai trò ở dòng thành viên.<br>Trường hợp 4 (Loại thành viên):<br>1. Trưởng dự án nhấn biểu tượng loại khỏi dự án ở dòng thành viên.<br>2. Giao diện hiện hộp xác nhận kèm lưu ý công việc chưa hoàn thành của người đó sẽ chuyển về "Chưa gán" và đánh dấu "Cần phân công lại"; actor xác nhận.<br>3. Hệ thống tìm dự án, kiểm tra quyền và kiểm tra không bị tạm đình chỉ (dự án đã lưu trữ vẫn được loại).<br>4. Hệ thống tìm thành viên trong dự án; nếu thành viên đã bị loại trước đó thì kết thúc thành công mà không đổi gì.<br>5. Nếu thành viên là Trưởng dự án duy nhất, hệ thống chỉ cho phép khi actor là Chủ sở hữu không gian.<br>6. Hệ thống chuyển thành viên sang đã bị loại; trong cùng giao dịch, đánh dấu công việc chưa hoàn thành của người đó cần phân công lại và gỡ họ khỏi người nhận của công việc, công việc con chưa hoàn thành.<br>7. Sau khi lưu xong, hệ thống đóng phiên thời gian thực của người bị loại ở dự án và ghi nhật ký hoạt động.<br>8. Giao diện bỏ dòng thành viên khỏi bảng và báo "Đã loại thành viên khỏi dự án." |
| **Alternate Flow** | + 5.1 (Trường hợp 2). Nếu người được thêm từng là thành viên và đã bị loại, hệ thống kích hoạt lại đúng dòng cũ với vai trò mới thay vì tạo dòng mới; các công việc từng gán cho họ không được khôi phục. |
| **Exception Flow** | Trường hợp 2 (Thêm thành viên):<br>+ 1.1. Nếu không tải được danh sách thành viên không gian, hộp thoại hiện "Không thể tải danh sách thành viên workspace".<br>+ 3.1. Nếu không tìm thấy dự án, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 3.2. Nếu actor không phải Trưởng dự án (và không phải Chủ sở hữu), hệ thống báo "Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này".<br>+ 3.3. Nếu dự án hoặc không gian bị tạm đình chỉ, hệ thống báo lý do tạm đình chỉ như ở bảng 42; nếu dự án đã lưu trữ, báo "Không thể thao tác trên Dự án đã lưu trữ (Archived)".<br>+ 4.1. Nếu người được chọn chưa là thành viên hoạt động của không gian, hệ thống báo "Người dùng phải là thành viên đang hoạt động trong Không gian làm việc trước khi được thêm vào Dự án (BR-PRJ-02)".<br>+ 4.2. Nếu không tìm thấy tài khoản, hệ thống báo "Không tìm thấy thông tin người dùng"; nếu tài khoản bị khoá, báo "Không thể thêm tài khoản đã bị khóa vào dự án".<br>+ 5.1. Nếu người đó đã là thành viên hoạt động của dự án, hệ thống báo "Người dùng đã là thành viên đang hoạt động trong Dự án này".<br>+ 7.1. Nếu thêm thất bại, hộp thoại hiện khung báo lỗi với nội dung lỗi hoặc "Lỗi khi thêm thành viên vào dự án".<br>Trường hợp 3 (Đổi vai trò):<br>+ 2.1. Nếu không tìm thấy dự án, thiếu quyền, bị tạm đình chỉ hoặc dự án đã lưu trữ, hệ thống báo như ở trường hợp 2 (bước 3.1 đến 3.3).<br>+ 3.1. Nếu không tìm thấy thành viên trong dự án, hệ thống báo "Không tìm thấy thành viên trong Dự án"; nếu thành viên không còn hoạt động, báo "Không thể thay đổi vai trò của thành viên không còn hoạt động".<br>+ 4.1. Nếu hạ quyền Trưởng dự án duy nhất mà actor không phải Chủ sở hữu, hệ thống báo "Không thể hạ quyền vì đây là Trưởng dự án duy nhất".<br>+ 6.1. Nếu có lỗi, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Không thể đổi vai trò".<br>Trường hợp 4 (Loại thành viên):<br>+ 3.1. Nếu không tìm thấy dự án, thiếu quyền hoặc bị tạm đình chỉ, hệ thống báo như ở trường hợp 2.<br>+ 4.1. Nếu không tìm thấy thành viên trong dự án, hệ thống báo "Không tìm thấy thành viên trong Dự án".<br>+ 5.1. Nếu loại Trưởng dự án duy nhất mà actor không phải Chủ sở hữu, hệ thống báo "Không thể loại bỏ Trưởng dự án duy nhất của Dự án".<br>+ 8.1. Nếu có lỗi, giao diện hiện hộp thoại báo nội dung lỗi hoặc "Không thể loại thành viên". |

**Hình 45: Lược đồ tuần tự "Quản lý thành viên Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.6.7. Quản lý thành viên Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Lệch diagram:** trang "Project" cũ vẽ "Mời/Thêm", "Quản lý danh sách & vai trò" và "Loại bỏ" thành ba use case, trong đó "Loại bỏ" là extend của "Quản lý". Code không có lời mời ở cấp dự án (chỉ thêm người đã là thành viên không gian, BR-PRJ-02), và thêm, đổi vai trò, loại là ba endpoint ngang hàng, nên bản mới gộp thành một use case giống bảng 37 của Workspace. Project Member nối với use case này chỉ để **xem** danh sách (`getProjectMembers` yêu cầu `requireProjectMember`), mọi thao tác ghi cần Trưởng dự án hoặc Chủ sở hữu.
- **Endpoint:** `POST /projects/{id}/members`, `PATCH /projects/{id}/members/{memberId}/role`, `DELETE /projects/{id}/members/{memberId}`; `memberId` là id dòng `project_member`, không phải id người dùng. Xem thành viên trên giao diện không gọi `GET /projects/{id}/members` mà dùng `members` trong chi tiết dự án; endpoint đó phục vụ chat và hộp thoại sửa gợi ý AI.
- **Giới hạn hộp chọn người:** `AddProjectMemberModal` gọi `workspaceApi.getMembers(workspaceId, { size: 100 })` rồi lọc; không gian có hơn 100 thành viên thì người thứ 101 trở đi không chọn được từ giao diện.
- **BR-PRJ-02:** chỉ thêm được thành viên hoạt động của không gian và không phải tài khoản `LOCKED` (#46). **BR-PRJ-03:** loại thành viên xử lý công việc trong cùng giao dịch (`TaskRepository.markNeedsReassignmentByUserInProject`, `TaskAssigneeRepository.deleteUncompletedByUserIdAndProjectId`, `SubtaskRepository.unassignUncompletedByUserIdAndProjectId`); công việc đã hoàn thành giữ nguyên người nhận (#17).
- **Trưởng dự án cuối cùng:** không hạ quyền hay loại được trừ khi actor là Chủ sở hữu; khi Chủ sở hữu làm vậy dự án có thể không còn dòng Trưởng dự án nào (Chủ sở hữu vẫn có quyền quản lý). Phép đếm không khoá nên hai Trưởng dự án đồng thời hạ quyền nhau có thể để dự án không còn ai (#112).
- **Không chặn thao tác với chính mình:** Trưởng dự án tự hạ quyền hoặc tự loại mình vẫn được nếu còn Trưởng dự án khác; thông báo đổi vai trò bỏ qua trường hợp tự đổi. Sau khi tự hạ quyền, `handleChangeRole` chỉ cập nhật dòng trong bảng, không tải lại `currentUserRole`, nên nút quản lý vẫn hiện đến khi tải lại trang (backend vẫn từ chối).
- **Thông báo in tên vai trò thô:** nội dung `PROJECT_MEMBER_ADDED` và `PROJECT_ROLE_CHANGED` nối thẳng giá trị enum ("với vai trò: PROJECT_MEMBER", "đã được đổi thành PROJECT_MANAGER"). Loại thành viên **không** gửi thông báo cho người bị loại, chỉ đóng phiên WebSocket (#50). Thông báo bọc trong `try/catch`, lỗi chỉ `log.warn`.
- **Dự án đã lưu trữ:** thêm và đổi vai trò bị chặn (`requireWritable`), nhưng loại thành viên vẫn được (`requireNotSuspended`). Loại một thành viên đã bị loại từ trước trả thành công mà không làm gì.
- **Side effect:** nhật ký `MEMBER_ADDED`, `MEMBER_ROLE_CHANGED`, `MEMBER_REMOVED`; thông báo như trên; đóng phiên WebSocket khi loại; không đẩy sự kiện WebSocket cho người khác đang xem bảng (bảng của họ chỉ mới sau khi tải lại). **Bảng liên quan:** đọc "workspace_member", "user"; ghi "project_member", "task", "task_assignee", "subtask", "notification", "activity_log".

---
