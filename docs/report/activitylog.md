# Báo cáo đặc tả chức năng: Module Nhật ký hoạt động (activitylog)

---

**Bảng 84: Đặc tả chức năng "Xem nhật ký hoạt động theo Project"**

| [84] | Xem nhật ký hoạt động theo Project (View project activity log) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở tab "Nhật ký" của dự án; hoặc đổi bộ lọc, nhấn "Xem thêm" hay "Làm mới" ở tab này. |
| **Description** | Use case này cho phép thành viên dự án xem lịch sử các thao tác quan trọng trong dự án (công việc, Sprint, thành viên, cuộc họp, đề xuất AI, dự án), mới nhất xếp trước, và lọc theo nhóm, hành động, người thực hiện, khoảng ngày. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian chưa bị xoá. |
| **Post-Conditions** | - Giao diện hiển thị các hoạt động khớp bộ lọc, mới nhất xếp trước.<br>- Không có dữ liệu nào bị thay đổi (nhật ký chỉ ghi thêm, không sửa hay xoá). |
| **Main Flow** | 1. Actor mở tab "Nhật ký"; giao diện gửi yêu cầu lấy 20 hoạt động mới nhất, chưa áp bộ lọc nào.<br>2. Hệ thống tìm dự án (chưa xoá) và kiểm tra actor là thành viên của dự án.<br>3. Hệ thống lấy các hoạt động của dự án theo bộ lọc, mới nhất xếp trước, trả về một trang cùng tổng số hoạt động và cho biết còn trang sau hay không.<br>4. Giao diện hiển thị dòng thời gian: mỗi dòng có biểu tượng và nhãn hành động, tên người thực hiện, mô tả, tên đối tượng và thời gian tương đối.<br>5. Actor chọn bộ lọc: nhóm (Tất cả, Công việc, Sprint, Thành viên, AI đề xuất, Dự án, Cuộc họp), hành động cụ thể, thành viên thực hiện, khoảng ngày "Từ ngày", "Đến ngày"; giao diện tải lại từ trang đầu theo bộ lọc mới.<br>6. Nếu còn hoạt động cũ hơn, actor nhấn "Xem thêm hoạt động cũ hơn"; giao diện lấy trang kế tiếp và nối vào cuối danh sách.<br>7. Actor nhấn "Làm mới" để tải lại danh sách. |
| **Alternate Flow** | + 4.1. Nếu không có hoạt động nào khớp, giao diện hiện "Chưa có hoạt động nào phù hợp".<br>+ 5.1. Nếu actor chọn một hành động cụ thể thì nhóm không còn được dùng để lọc, vì hành động đã xác định nhóm.<br>+ 5.2. Nếu actor chọn "Từ ngày" lớn hơn "Đến ngày", giao diện tự đổi chỗ hai ngày khi gửi yêu cầu. |
| **Exception Flow** | + 2.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 2.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 1.1. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện hiện nội dung lỗi hoặc "Không thể tải nhật ký hoạt động của dự án". |

**Hình 84: Lược đồ tuần tự "Xem nhật ký hoạt động theo Project"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.13.1. Xem nhật ký hoạt động theo Project".

### Giải thích code

**Điểm đáng chú ý:**
- **Mọi thành viên thấy toàn bộ nhật ký,** không phân biệt vai trò hay người thực hiện (`getProjectLogs` chỉ gọi `requireProjectMember`). Nhật ký chỉ ghi thêm (append-only): không có thao tác sửa, xoá hay hết hạn, và giao diện có dòng nhắc "Ràng buộc hệ thống".
- **Việc ghi nhật ký là side effect của module khác,** không phải thao tác của người dùng: `ActivityLogService.log` được các service task, sprint, dự án, cuộc họp, AI gọi; nó chỉ ghi sau khi giao dịch của nơi gọi commit (`AfterCommit`), chạy bất đồng bộ trên `activityLogExecutor`. Rollback thì không có dòng nhật ký; lỗi ghi chỉ được log, không làm hỏng thao tác chính.
- **Phạm vi ghi:** chỉ công việc, công việc con (ghi theo id task cha), Sprint, dự án, thành viên dự án, cuộc họp và đề xuất AI. Tin nhắn chat không ghi (quyết định ở Phiên 9b, tránh ngập nhật ký) và thao tác ở cấp workspace không ghi; thao tác Admin nằm ở nhật ký quản trị riêng (bảng 80).
- **Lọc ở backend (`ActivityLogSpecifications.projectLogs`):** chỉ thêm điều kiện cho tham số khác rỗng (`action`, `userId`, `resourceType`, `fromTime`, `toTime`); trước đây câu JPQL `:p IS NULL OR ...` gây lỗi 500 trên PostgreSQL (#56). Kích thước trang bị ép trong khoảng 1 đến 100 ở controller; giao diện luôn dùng 20.
- **Khoảng ngày** gửi dưới dạng thời điểm đầu và cuối ngày theo giờ trình duyệt (`toIsoBoundary`), nên "ngày" tính theo múi giờ của actor.
- **Lọc theo người thực hiện:** danh sách thả xuống lấy từ `members` do `ProjectDetailPage` truyền vào (thành viên của dự án), không lấy từ chính nhật ký.
- **Không thời gian thực:** không có WebSocket, danh sách chỉ đổi khi tải lại, lọc hoặc nhấn "Làm mới" (SRS 3.13.1). Nối trang bằng "Xem thêm" có thể trùng hoặc sót dòng nếu có hoạt động mới chen vào giữa hai lần tải.
- **Lệch diagram:** không có. Diagram chỉ vẽ một use case "theo Project" và bộ lọc nằm trong đó.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "activity_log", "user" (người thực hiện), "project", "project_member".

---

**Bảng 85: Đặc tả chức năng "Xem nhật ký hoạt động theo Task"**

| [85] | Xem nhật ký hoạt động theo Task (View task activity history) |
|---|---|
| **Actor** | Workspace Owner, Project Manager, Project Member |
| **Trigger** | Actor mở hộp chi tiết công việc và chọn thẻ "Lịch sử". |
| **Description** | Use case này cho phép thành viên dự án xem toàn bộ lịch sử thay đổi của một công việc cụ thể: tạo, sửa, đổi trạng thái, giao hoặc bỏ giao người thực hiện, thao tác công việc con và nguồn gốc từ đề xuất AI. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên hoạt động của dự án, hoặc là Chủ sở hữu không gian chứa dự án.<br>- Dự án và không gian chưa bị xoá.<br>- Actor đang mở hộp chi tiết của một công việc. |
| **Post-Conditions** | - Giao diện hiển thị lịch sử của công việc, mới nhất xếp trước, kèm tổng số bản ghi.<br>- Không có dữ liệu nào bị thay đổi. |
| **Main Flow** | 1. Actor chọn thẻ "Lịch sử" trong hộp chi tiết công việc; giao diện gửi yêu cầu lấy lịch sử của công việc đó.<br>2. Hệ thống tìm dự án (chưa xoá) và kiểm tra actor là thành viên của dự án.<br>3. Hệ thống lấy tất cả hoạt động của dự án gắn với công việc này, mới nhất xếp trước, không phân trang.<br>4. Giao diện hiển thị "Lịch sử thay đổi (n)" và dòng thời gian gọn: biểu tượng và nhãn hành động, người thực hiện, mô tả, thời gian tương đối.<br>5. Actor nhấn nút "Tải lại" để lấy lại lịch sử. |
| **Alternate Flow** | + 4.1. Nếu công việc chưa có bản ghi nào, giao diện hiện "Chưa có bản ghi hoạt động nào". |
| **Exception Flow** | + 2.1. Nếu dự án không tồn tại hoặc đã bị xoá (kể cả không gian chứa nó bị xoá), hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 2.2. Nếu actor không phải thành viên hoạt động của dự án (và không phải Chủ sở hữu không gian), hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 1.1. Nếu có lỗi khi tải (mất kết nối, lỗi máy chủ), giao diện hiện nội dung lỗi hoặc "Không thể tải lịch sử hoạt động của công việc". |

**Hình 85: Lược đồ tuần tự "Xem nhật ký hoạt động theo Task"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams.drawio`, trang "3.1.13.2. Xem nhật ký hoạt động theo Task".

### Giải thích code

**Điểm đáng chú ý:**
- **Lọc theo `resourceId = taskId`** (`findByProjectIdAndResourceIdOrderByTimestampDesc`), không theo loại đối tượng và không kiểm tra công việc có tồn tại hay thuộc dự án. Công việc không tồn tại, thuộc dự án khác hoặc đã xoá mềm vẫn trả 200 với danh sách rỗng hoặc lịch sử cũ, không báo 404.
- **Có cả hoạt động công việc con và AI:** các thao tác công việc con (`SUBTASK_CREATED/STATUS_CHANGED/DELETED`) được ghi với `resourceId` là id task cha để hiện ở đây; khi duyệt đề xuất AI thành công việc, dòng `AI_PROPOSAL_CONFIRMED` cũng ghi theo id task vừa tạo (#44) nên lịch sử cho thấy nguồn gốc AI. Các dòng cũ hơn bản sửa này lưu id đề xuất nên không hiện ở đây.
- **Không phân trang, không lọc:** trả toàn bộ dòng của công việc; trong hộp chi tiết chỉ có nút "Tải lại". Không dùng WebSocket nên lịch sử không tự cập nhật khi người khác sửa công việc.
- **Lệch diagram:** không có.
- **Side effect:** không có (chỉ đọc). **Bảng liên quan:** đọc "activity_log", "user", "project", "project_member".

---
