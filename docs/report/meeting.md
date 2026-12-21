# Báo cáo đặc tả chức năng: Module Cuộc họp (meeting)

---

**Bảng 16: Đặc tả chức năng "Tạo và lên lịch cuộc họp"**

| [16] | Tạo và lên lịch cuộc họp (Create and schedule meeting) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor mở tab "Cuộc họp" của dự án, nhấn nút lên lịch cuộc họp, điền thông tin rồi nhấn tạo. |
| **Description** | Use case này cho phép actor lên lịch một cuộc họp trực tuyến cho dự án: đặt tiêu đề, thời gian và chọn người được mời. Hệ thống tự tạo phòng họp và gửi lời mời tới những người được chọn. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án.<br>- Dự án chưa bị xoá, lưu trữ hay tạm đình chỉ. |
| **Post-Conditions** | - Cuộc họp được lưu ở trạng thái đã lên lịch (SCHEDULED), kèm đường dẫn phòng họp.<br>- Actor và những người được mời có tên trong danh sách tham gia, người được mời nhận thông báo.<br>- Danh sách cuộc họp của những người đang xem được cập nhật ngay. |
| **Main Flow** | 1. Actor mở tab "Cuộc họp" của dự án và nhấn nút lên lịch cuộc họp.<br>2. Hệ thống hiện biểu mẫu với giờ mặc định là 15 phút sau và chọn sẵn mọi thành viên dự án.<br>3. Actor nhập tiêu đề, chỉnh thời gian, chọn người được mời rồi nhấn nút tạo.<br>4. Hệ thống kiểm tra đã nhập đủ tiêu đề, dự án và thời gian.<br>5. Hệ thống kiểm tra tính hợp lệ:<br>- Actor là thành viên của dự án và dự án cho phép thao tác.<br>- Thời gian họp không ở quá khứ.<br>- Những người được mời đều thuộc dự án.<br>6. Hệ thống tạo phòng họp, lưu cuộc họp và thêm actor cùng những người được mời vào danh sách tham gia.<br>7. Hệ thống gửi thông báo mời, ghi nhật ký hoạt động và cập nhật danh sách cuộc họp cho mọi người đang xem.<br>8. Hệ thống đóng biểu mẫu, hiển thị cuộc họp mới trong danh sách và báo "Đã lên lịch cuộc họp thành công!". |
| **Alternate Flow** | + 1.1. Actor có thể mở biểu mẫu từ trung tâm cuộc họp của workspace và chọn dự án.<br>+ 1.2. Actor nhấn "Họp nhanh": hệ thống tạo ngay cuộc họp với tiêu đề tự đặt, thời gian là bây giờ, mời mọi thành viên dự án rồi đưa actor vào phòng họp. |
| **Exception Flow** | + 4.1. Nếu thiếu tiêu đề, dự án hoặc thời gian, hệ thống báo lỗi ngay trên biểu mẫu.<br>+ 5.1. Nếu tiêu đề trống hoặc quá 255 ký tự, hoặc mời quá 200 người, hệ thống báo dữ liệu không hợp lệ.<br>+ 5.2. Nếu dự án không còn tồn tại, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa".<br>+ 5.3. Nếu actor không thuộc dự án, hệ thống báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 5.4. Nếu dự án hoặc workspace đang bị tạm đình chỉ, hoặc dự án đã lưu trữ, hệ thống không cho tạo và nêu lý do.<br>+ 5.5. Nếu thời gian họp đã qua hơn 5 phút, hệ thống báo "Thời gian cuộc họp không được ở quá khứ".<br>+ 5.6. Nếu có người được mời không thuộc dự án, hệ thống báo "Người được mời phải là thành viên của dự án". |

**Hình 16: Lược đồ tuần tự "Tạo và lên lịch cuộc họp"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.3.1".

### Giải thích code

**Điểm đáng chú ý:**
- **Thứ tự kiểm tra ở backend** (`MeetingServiceImpl.createMeeting`): dự án tồn tại (404), thành viên (403), dự án ghi được (`requireWritable`), thời gian không ở quá khứ, người được mời, rồi mới tìm người tổ chức. Bước 4.1 chỉ có ở giao diện; lỗi 400 do `@Valid` (5.1) xảy ra trước tất cả, ngay ở controller.
- **Cho lệch 5 phút ở quá khứ** (`PAST_TOLERANCE_SECONDS`, lỗi #41): để "Họp nhanh" (giờ máy khách có thể sớm hơn giờ máy chủ) không bị từ chối. Thời gian là `Instant`; trình duyệt đổi giờ địa phương sang ISO UTC trước khi gửi.
- **Người tạo luôn là người tham gia:** backend tự thêm actor làm `MeetingParticipant` với trạng thái `INVITED` (không phải `JOINED`, lỗi #39), kể cả khi danh sách mời không có actor; actor bị bỏ qua khi gửi thông báo mời và khi kiểm tra người được mời. Chỉ chuyển `JOINED` qua use case tham gia cuộc họp.
- **Người được mời có tài khoản LOCKED bị bỏ qua im lặng** (lỗi #46), id không tồn tại cũng bị bỏ qua im lặng, không trả lỗi. Id lặp được khử trùng (#55). Một id `null` trong danh sách vẫn gây lỗi 500 (#73).
- **Không có kiểm tra giới hạn vai trò:** SRS để mở ("7.6"), code cho mọi thành viên dự án (và chủ workspace) tạo cuộc họp.
- **Tên phòng do server sinh** (`tntask-` + 32 ký tự hex ngẫu nhiên, lỗi #36), nên không đoán được. `roomUrl` là `https://8x8.vc/<JAAS_APP_ID>/<phòng>` khi đã cấu hình `JAAS_APP_ID`, ngược lại là `https://meet.jit.si/<phòng>` (chế độ dev). Token tham gia riêng được ký ở use case tham gia, không phải lúc tạo.
- **Họp nhanh dùng chung API tạo** (`handleStartInstantMeeting` trong `ProjectMeetingTab.tsx`), không có endpoint riêng; thời gian là `now` nên cần dung sai 5 phút nói trên.
- **Biểu mẫu chỉ nạp danh sách dự án `ACTIVE`**; khi mở từ tab trong dự án thì ô chọn dự án bị khoá. Nếu không tải được thành viên dự án, lỗi chỉ ghi `console.warn`, danh sách mời để trống (backend vẫn thêm người tạo).
- **Side effect:** thông báo `MEETING_INVITATION` gửi trong khối try/catch riêng cho từng người (lỗi chỉ ghi log, không làm hỏng việc tạo); log hoạt động `MEETING_CREATED` (`resourceType MEETING`) ghi sau khi giao dịch commit; sự kiện WebSocket `MEETING_CREATED` bọc trong `AfterCommit` nên rollback thì không phát. Chưa có lịch nhắc ở use case này: nhắc `MEETING_STARTING_SOON` do `MeetingReminderScheduler` gửi sau (15 phút trước giờ họp).
- **Bảng liên quan:** đọc "project", "project_member", "user"; ghi "meeting" và "meeting_participant", cộng "notification" và "activity_log".

---

**Bảng 17: Đặc tả chức năng "Cập nhật / huỷ cuộc họp"**

| [17] | Cập nhật / huỷ cuộc họp (Update / cancel meeting) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor nhấn biểu tượng huỷ trên một cuộc họp, hoặc nhấn nút gỡ người được mời trong chi tiết cuộc họp. |
| **Description** | Use case này cho phép người tổ chức, trưởng dự án hoặc chủ workspace chỉnh sửa cuộc họp (đổi tiêu đề, giờ họp, mời thêm hoặc gỡ người được mời) hoặc huỷ cuộc họp khi nó chưa bắt đầu. Những người tham gia khác được thông báo. |
| **Pre-Conditions** | - Actor đã đăng nhập và là người tổ chức cuộc họp, trưởng dự án hoặc chủ workspace.<br>- Cuộc họp đang ở trạng thái đã lên lịch (SCHEDULED).<br>- Dự án và workspace không bị tạm đình chỉ. |
| **Post-Conditions** | - Cập nhật: thông tin và danh sách tham gia được cập nhật, người mới được mời nhận thông báo.<br>- Huỷ: cuộc họp chuyển sang đã huỷ (CANCELLED), những người tham gia khác nhận thông báo huỷ.<br>- Cả hai đều được ghi nhật ký và cập nhật tức thời cho mọi người đang xem. |
| **Main Flow** | Trường hợp 1 (Cập nhật cuộc họp):<br>1. Actor chọn cuộc họp đã lên lịch và thay đổi thông tin cần sửa: tiêu đề, giờ họp, mời thêm hoặc gỡ người được mời (giao diện hiện chỉ có thao tác gỡ người được mời).<br>2. Hệ thống kiểm tra tính hợp lệ:<br>- Actor là người tổ chức, trưởng dự án hoặc chủ workspace.<br>- Cuộc họp còn ở trạng thái đã lên lịch.<br>- Giờ mới không ở quá khứ và người được mời thêm thuộc dự án.<br>3. Hệ thống lưu thay đổi, cập nhật danh sách tham gia và gửi lời mời cho người mới.<br>4. Hệ thống ghi nhật ký và cập nhật danh sách cuộc họp cho mọi người đang xem.<br>Trường hợp 2 (Huỷ cuộc họp):<br>1. Actor nhấn biểu tượng huỷ trên cuộc họp trong danh sách.<br>2. Hệ thống hiện hộp xác nhận và actor xác nhận.<br>3. Hệ thống kiểm tra tính hợp lệ:<br>- Cuộc họp còn tồn tại và dự án không bị tạm đình chỉ.<br>- Actor là người tổ chức, trưởng dự án hoặc chủ workspace.<br>- Cuộc họp còn ở trạng thái đã lên lịch.<br>4. Hệ thống đổi cuộc họp sang đã huỷ.<br>5. Hệ thống thông báo cho những người tham gia khác, ghi nhật ký và cập nhật danh sách cuộc họp cho mọi người đang xem.<br>6. Hệ thống tải lại danh sách, cuộc họp hiển thị ở trạng thái đã huỷ. |
| **Alternate Flow** | + 2.1. Ở trường hợp huỷ, nếu actor không xác nhận, hộp thoại đóng lại và không có gì thay đổi. |
| **Exception Flow** | Trường hợp 1 (Cập nhật cuộc họp):<br>+ 2.1. Nếu không tìm thấy cuộc họp hoặc dự án đã bị xoá, hệ thống báo không tìm thấy.<br>+ 2.2. Nếu actor không có quyền, hệ thống báo "Chỉ người tổ chức cuộc họp hoặc Trưởng dự án mới có quyền thực hiện thao tác này".<br>+ 2.3. Nếu dự án bị tạm đình chỉ hoặc đã lưu trữ, hệ thống không cho thay đổi và nêu lý do.<br>+ 2.4. Nếu cuộc họp không còn ở trạng thái đã lên lịch, hệ thống báo "Chỉ có thể chỉnh sửa cuộc họp khi chưa bắt đầu".<br>+ 2.5. Nếu giờ mới ở quá khứ, người được mời không thuộc dự án, hoặc gỡ người tổ chức hay người không có trong danh sách, hệ thống từ chối và báo lý do.<br>Trường hợp 2 (Huỷ cuộc họp):<br>+ 3.1. Nếu không tìm thấy cuộc họp hoặc dự án đã bị xoá, hệ thống báo không tìm thấy.<br>+ 3.2. Nếu actor không có quyền hoặc dự án đang bị tạm đình chỉ, hệ thống báo giống trường hợp 1.<br>+ 3.3. Nếu cuộc họp đã kết thúc, đã huỷ hoặc đang diễn ra, hệ thống không cho huỷ và báo lý do (đang diễn ra thì dùng chức năng kết thúc). |

**Hình 17: Lược đồ tuần tự "Cập nhật / huỷ cuộc họp"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.3.2" (vẽ luồng chính là huỷ cuộc họp).

### Giải thích code

**Điểm đáng chú ý:**
- **Lệch giữa diagram, SRS và giao diện:** diagram gộp "Cập nhật / huỷ" thành một use case, nhưng `meetingApi.updateMeeting` (`tntask-frontend/src/features/meeting/api/meetingApi.ts`) không được component nào gọi: giao diện không có biểu mẫu sửa tiêu đề hay giờ họp. Người dùng chỉ huỷ được và gỡ người được mời; API `PUT /meetings/{meetingId}` (`MeetingServiceImpl.updateMeeting`) vẫn hoạt động nếu gọi trực tiếp. Vì vậy Main Flow lấy luồng huỷ, cập nhật nằm ở Alternate Flow.
- **Huỷ là đổi trạng thái, không xoá:** `DELETE /meetings/{id}` chỉ đặt `status = CANCELLED`; dòng meeting, người tham gia vẫn còn, không có thao tác nào xoá cuộc họp. Huỷ chỉ được khi `SCHEDULED`: cuộc họp đang diễn ra phải dùng "Kết thúc", cuộc họp đã `ENDED`/`CANCELLED` bị từ chối.
- **Dự án lưu trữ vẫn huỷ được, nhưng không chỉnh sửa được:** huỷ chỉ gọi `requireNotSuspended` (để dọn cuộc họp dở dang), còn chỉnh sửa và gỡ người mời gọi `requireWritable` (chặn cả dự án lưu trữ, #8/#38).
- **Quyền:** `requireOrganizerOrManager` cho người tổ chức (chỉ khi còn là thành viên dự án, #37), trưởng dự án và chủ workspace. Nút huỷ ở tab dự án hiện với `isPM` hoặc người tổ chức và hiện cho mọi trạng thái (bấm vào cuộc họp đã kết thúc sẽ nhận lỗi 6.1); ở trung tâm cuộc họp workspace nút chỉ hiện cho cuộc họp SCHEDULED và chỉ với người tổ chức, nên chủ workspace và trưởng dự án không thấy nút ở đó dù backend cho phép.
- **Chỉnh sửa chỉ thêm người, không bớt:** `invitedUserIds` trong `PUT` chỉ thêm người chưa có; muốn gỡ phải dùng `DELETE .../participants/{userId}`. Tiêu đề rỗng bị bỏ qua chứ không báo lỗi. Người bị khoá và id không tồn tại bị bỏ qua im lặng như use case tạo (#46). Không có kiểm tra "ít nhất một thay đổi".
- **Gỡ người được mời** (#41) bắt buộc cuộc họp `SCHEDULED`; không gỡ được người tổ chức. Không gửi thông báo cho người bị gỡ.
- **Side effect:** huỷ gửi `MEETING_CANCELLED` cho người tham gia còn quyền truy cập dự án (`notifyParticipantsExcept`), chỉnh sửa chỉ gửi `MEETING_INVITATION` cho người mới. Log hoạt động `MEETING_CANCELLED` / `MEETING_UPDATED` (gỡ người cũng ghi `MEETING_UPDATED`); sự kiện WebSocket `MEETING_CANCELLED` kèm `message`, `MEETING_UPDATED` bọc trong `AfterCommit`. Cuộc họp huỷ không còn nhận nhắc `MEETING_STARTING_SOON` (scheduler chỉ lấy `SCHEDULED`).
- **Bảng liên quan:** đọc "meeting", "project", "project_member", "meeting_participant"; ghi "meeting" (status), "meeting_participant" (thêm/xoá khi sửa hoặc gỡ), cộng "notification" và "activity_log".

---

**Bảng 18: Đặc tả chức năng "Xem danh sách và chi tiết cuộc họp"**

| [18] | Xem danh sách và chi tiết cuộc họp (View meeting list and details) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor mở tab "Cuộc họp" của dự án để xem danh sách, rồi nhấn "Biên bản & AI" trên một cuộc họp để xem chi tiết. |
| **Description** | Use case này cho phép actor xem các cuộc họp của dự án (mới nhất trước) kèm trạng thái, số người tham gia và tình trạng biên bản, lọc hoặc tìm theo tiêu đề, và xem chi tiết một cuộc họp. Danh sách tự cập nhật khi có thay đổi. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án.<br>- Dự án chưa bị xoá. |
| **Post-Conditions** | - Actor thấy danh sách hoặc chi tiết cuộc họp.<br>- Hệ thống không thay đổi dữ liệu nào. |
| **Main Flow** | Trường hợp 1 (Xem danh sách cuộc họp):<br>1. Actor mở tab "Cuộc họp" của dự án.<br>2. Hệ thống kiểm tra actor là thành viên của dự án.<br>3. Hệ thống hiển thị các cuộc họp của dự án dưới dạng thẻ, kèm trạng thái, số người tham gia và tình trạng biên bản.<br>4. Actor lọc theo trạng thái (Tất cả, Đang họp, Sắp diễn ra, Đã kết thúc) hoặc tìm theo tiêu đề.<br>5. Khi có cuộc họp thay đổi, hệ thống tự cập nhật danh sách.<br>Trường hợp 2 (Xem chi tiết cuộc họp):<br>1. Actor nhấn "Biên bản & AI" trên một cuộc họp.<br>2. Hệ thống kiểm tra actor có quyền xem cuộc họp đó.<br>3. Hệ thống hiển thị:<br>- Thông tin cuộc họp và danh sách người tham gia.<br>- Biên bản của cuộc họp.<br>- Các gợi ý AI nếu đã có biên bản.<br>4. Hệ thống tự tải lại khi cuộc họp thay đổi, hoặc mỗi 5 giây khi biên bản còn đang được tạo. |
| **Alternate Flow** | + 1.1. Ở trường hợp 1, actor có thể xem cuộc họp của cả workspace trong trung tâm cuộc họp: chủ workspace thấy cuộc họp của mọi dự án, thành viên khác chỉ thấy cuộc họp của dự án mình tham gia. |
| **Exception Flow** | Trường hợp 1 (Xem danh sách cuộc họp):<br>+ 2.1. Nếu dự án không còn tồn tại, hệ thống báo "Không tìm thấy Dự án hoặc dự án đã bị xóa"; nếu actor không thuộc dự án, báo "Bạn không có quyền truy cập vào Dự án này".<br>+ 2.2. Với danh sách của workspace, nếu actor không thuộc workspace, hệ thống báo "Bạn không phải là thành viên của Không gian làm việc này".<br>+ 3.1. Nếu tải danh sách bị lỗi, hệ thống báo "Không thể tải danh sách cuộc họp dự án".<br>Trường hợp 2 (Xem chi tiết cuộc họp):<br>+ 2.1. Nếu không tìm thấy cuộc họp hoặc actor không còn thuộc dự án, hệ thống báo không tìm thấy hoặc không có quyền.<br>+ 3.1. Nếu tải chi tiết bị lỗi, hệ thống báo "Không thể tải thông tin cuộc họp". |

**Hình 18: Lược đồ tuần tự "Xem danh sách và chi tiết cuộc họp"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.3.3".

### Giải thích code

**Điểm đáng chú ý:**
- **Chỉ đọc:** hai chức năng dùng `@Transactional(readOnly = true)`, không ghi log, không thông báo. Không bị chặn khi dự án lưu trữ hoặc bị tạm đình chỉ (chỉ thao tác ghi mới bị chặn).
- **Lọc trên trình duyệt:** `ProjectMeetingTab` luôn gọi danh sách không kèm `status`, rồi lọc theo tab và tiêu đề bằng JavaScript. Tab lọc chỉ có Tất cả, Đang họp, Sắp diễn ra, Đã kết thúc, nên cuộc họp đã huỷ chỉ thấy ở tab "Tất cả". Danh sách không phân trang.
- **Quyền xem rộng hơn quyền sửa:** mọi thành viên dự án xem được danh sách và chi tiết, nhưng nút sửa và huỷ chỉ hiện cho người tổ chức, trưởng dự án (`canManage` trong chi tiết). Ở danh sách workspace, người không phải chủ workspace chỉ thấy cuộc họp của dự án mình là thành viên ACTIVE (BR-PRJ-05, BR-ACL-04).
- **Tránh truy vấn lặp (N+1):** danh sách nạp biên bản, số người tham gia và số file ghi âm theo lô (`findByMeetingIdIn`, `countGroupedByMeetingIdIn`). Chi tiết tính `canManage` bằng `isOrganizerOrManager` (người tổ chức chỉ tính khi còn là thành viên dự án, #37).
- **Cập nhật thời gian thực:** `useSubscription` nghe `/topic/project/{projectId}/meetings` (mọi sự kiện cuộc họp, kể cả biên bản và AI từ job nền), cộng polling 5 giây khi có biên bản `PROCESSING` hoặc AI `RUNNING`. Cửa sổ chi tiết cũng tự tải lại nền như vậy.
- **Chi tiết gọi thêm API của module ai:** `GET /meetings/{meetingId}/suggestions` (không thuộc use case này); nếu lỗi thì danh sách gợi ý để trống mà không báo.
- **Bảng liên quan:** đọc "meeting", "meeting_participant", "meeting_transcript", "meeting_audio", "project", "project_member", "user" và "ai_suggestion" (đếm).

---

**Bảng 19: Đặc tả chức năng "Tham gia cuộc họp"**

| [19] | Tham gia cuộc họp (Join meeting) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor nhấn nút "Tham gia phòng", "Mở phòng" hoặc "Vào phòng ngay" trên một cuộc họp đã lên lịch hoặc đang diễn ra. |
| **Description** | Use case này cho phép actor vào phòng họp trực tuyến của cuộc họp mà mình là người tổ chức hoặc được mời. Người vào đầu tiên làm cuộc họp chuyển sang đang diễn ra. Hệ thống ghi nhận actor đã tham gia. |
| **Pre-Conditions** | - Actor đã đăng nhập, là thành viên dự án và là người tổ chức hoặc được mời vào cuộc họp.<br>- Cuộc họp chưa kết thúc hoặc bị huỷ.<br>- Dự án không bị tạm đình chỉ hay lưu trữ. |
| **Post-Conditions** | - Actor được ghi nhận là đã tham gia.<br>- Nếu là người vào đầu tiên, cuộc họp chuyển sang đang diễn ra (ONGOING) và được ghi nhật ký.<br>- Khi actor rời phòng, thời điểm rời được lưu lại. |
| **Main Flow** | 1. Actor nhấn nút vào phòng trên cuộc họp đã lên lịch hoặc đang diễn ra.<br>2. Hệ thống kiểm tra tính hợp lệ:<br>- Cuộc họp và dự án còn tồn tại, actor là thành viên dự án, dự án cho phép thao tác.<br>- Actor là người tổ chức hoặc được mời.<br>- Cuộc họp chưa kết thúc hay bị huỷ.<br>3. Hệ thống ghi nhận actor đã tham gia; nếu cuộc họp đang ở trạng thái đã lên lịch thì chuyển sang đang diễn ra, ghi nhật ký và báo cho mọi người đang xem danh sách.<br>4. Hệ thống cấp quyền vào phòng họp cho actor (người tổ chức, trưởng dự án và chủ workspace có quyền điều hành phòng).<br>5. Hệ thống mở cửa sổ phòng họp, hỏi actor có đồng ý ghi âm không rồi đưa actor vào phòng họp trực tuyến.<br>6. Khi actor rời phòng hoặc đóng cửa sổ, hệ thống ghi nhận thời điểm rời. |
| **Alternate Flow** | + 1.1. Actor cũng có thể vào từ trung tâm cuộc họp của workspace, cửa sổ chi tiết hoặc nút "Họp nhanh".<br>+ 4.1. Nếu hệ thống chưa cấu hình dịch vụ họp riêng, cuộc họp dùng phòng công khai, chỉ phù hợp khi phát triển thử nghiệm.<br>+ 6.1. Khi cuộc họp bị kết thúc hoặc huỷ, mọi người trong phòng tự động bị đưa ra khỏi phòng. |
| **Exception Flow** | + 2.1. Nếu không tìm thấy cuộc họp hoặc dự án đã bị xoá, hệ thống báo không tìm thấy.<br>+ 2.2. Nếu actor không thuộc dự án, hệ thống báo "Bạn không có quyền truy cập vào Dự án này"; nếu dự án bị tạm đình chỉ hoặc đã lưu trữ, hệ thống không cho vào.<br>+ 2.3. Nếu actor không phải người tổ chức và không được mời, hệ thống báo "Bạn không được mời tham gia cuộc họp này".<br>+ 2.4. Nếu cuộc họp đã kết thúc hoặc bị huỷ, hệ thống báo "Cuộc họp đã kết thúc hoặc bị hủy, không thể tham gia".<br>+ 5.1. Nếu không tải được trình họp trực tuyến, hệ thống hiện thông báo lỗi kèm nút thử lại. |

**Hình 19: Lược đồ tuần tự "Tham gia cuộc họp"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.3.4".

### Giải thích code

**Điểm đáng chú ý:**
- **Join là chỗ duy nhất chuyển cuộc họp sang ONGOING** (`MeetingServiceImpl.joinMeeting`): người vào đầu tiên đặt `status = ONGOING` và `startedAt`, bất kể có đến giờ hẹn hay chưa. Code không kiểm tra `scheduledTime`, nên vào sớm hay muộn bao lâu cũng được. Không có tác vụ tự bắt đầu hay tự kết thúc.
- **Phải được mời mới vào được (BR-MEET-01):** chỉ người tổ chức hoặc người có dòng trong `meeting_participant` vào được; chủ workspace và trưởng dự án không được mời cũng nhận 403, dù họ làm được huỷ hoặc chỉnh sửa. Thành viên bị loại khỏi dự án bị chặn từ `requireProjectMember` dù đã được mời trước đó (#37).
- **Dự án lưu trữ không cho vào phòng:** join gọi `requireWritable`, nên cuộc họp đang diễn ra khi dự án bị lưu trữ hoặc tạm đình chỉ cũng không vào lại được. Ngược lại `leave` không kiểm tra điều này để rời phòng luôn được.
- **Người tổ chức cũng đi qua join:** lúc tạo, người tổ chức chỉ ở `INVITED`, chỉ thành `JOINED` ở lần vào phòng đầu tiên (#39). `joinedAt` giữ lần đầu, `leftAt` bị xoá khi vào lại; `participant` được tạo mới nếu thiếu (`orElseGet`).
- **JWT JaaS** (`JaaSTokenService.createToken`): RS256, sống 2 giờ, cho phép lệch đồng hồ 10 giây; `moderator` = `isOrganizerOrManager`. Bốn tính năng của Jitsi (`livestreaming`, `recording`, `transcription`, `outbound-call`) bị tắt, vì ghi âm do trình duyệt đảm nhận. Token chỉ được ký sau khi mọi kiểm tra quyền xong, nên biết tên phòng mà không qua API này thì không vào được (#36).
- **Cấu hình JaaS:** thiếu `JAAS_APP_ID` thì phòng công khai `meet.jit.si` và `jwt = null` (ai có roomUrl cũng vào được, chỉ dùng cho dev); có `JAAS_APP_ID` mà thiếu `JAAS_KID` hoặc `JAAS_PRIVATE_KEY` thì ứng dụng không khởi động. Khoá phải là PKCS#8. Join còn ghi đè `roomUrl` theo cấu hình hiện tại, nên phòng tạo lúc chưa bật JaaS được chuyển sang JaaS.
- **Ghi âm nằm giữa chừng:** `MeetingRoomModal` hiện màn hình đồng ý ghi âm trước khi nhúng Jitsi; chọn "Đồng ý" hay "Vào không ghi âm" xong mới tải `external_api.js`. Việc ghi âm và gửi file thuộc use case "Ghi âm cuộc họp".
- **Rời phòng chỉ là best-effort:** `leaveMeeting` được gọi trong cleanup của `useEffect` khi modal đóng hoặc unmount, lỗi chỉ `console.warn`; đóng tab đột ngột thì `leftAt` không được ghi. Không có log hoạt động và không có sự kiện WebSocket cho rời phòng, và cuộc họp không tự kết thúc khi mọi người đã rời.
- **Lỗi join dùng `alert`** của trình duyệt (không phải khung lỗi của ứng dụng).
- **Side effect:** log `MEETING_STARTED` và sự kiện WebSocket `MEETING_STARTED` chỉ ở lần join chuyển `SCHEDULED → ONGOING`, sự kiện bọc trong `AfterCommit`; không tạo thông báo.
- **Bảng liên quan:** đọc "meeting", "project", "project_member", "meeting_participant", "user"; ghi "meeting" (status, startedAt, roomUrl) và "meeting_participant" (status, joinedAt, leftAt), cộng "activity_log" khi bắt đầu.

---

**Bảng 20: Đặc tả chức năng "Ghi âm cuộc họp"**

| [20] | Ghi âm cuộc họp (Record meeting audio) |
|---|---|
| **Actor** | Project Member, Project Manager, Workspace Owner |
| **Trigger** | Actor nhấn "Đồng ý" ở hộp thoại ghi âm hiện ra khi vào phòng họp. |
| **Description** | Use case này cho phép ghi âm micro của chính actor trong lúc họp, rồi gửi bản ghi cho hệ thống khi rời phòng hoặc cuộc họp kết thúc để tạo biên bản tự động. Khi actor tắt micro thì không ghi. Actor có thể từ chối ghi âm. |
| **Pre-Conditions** | - Actor đã vào phòng họp và là thành viên dự án.<br>- Cuộc họp đang diễn ra (hoặc vừa kết thúc mà biên bản tự động chưa xong).<br>- Tính năng ghi âm đang bật, trình duyệt hỗ trợ và actor cho phép dùng micro. |
| **Post-Conditions** | - Bản ghi âm của actor được lưu riêng tư trên hệ thống (không công khai) để dùng tạo biên bản.<br>- Nếu actor từ chối hoặc không ghi được thì không có bản ghi nào. |
| **Main Flow** | 1. Sau khi vào phòng, actor thấy hộp thoại "Ghi âm cuộc họp" và nhấn "Đồng ý".<br>2. Trình duyệt xin quyền dùng micro và bắt đầu ghi, hiển thị trạng thái "Đang ghi âm"; khi actor tắt micro trong phòng thì ghi im lặng.<br>3. Khi actor rời phòng hoặc cuộc họp kết thúc, trình duyệt dừng ghi và gửi bản ghi cho hệ thống.<br>4. Hệ thống kiểm tra tính hợp lệ:<br>- Tính năng ghi âm đang bật.<br>- Actor thuộc dự án và đã vào phòng, dự án cho phép thao tác.<br>- Cuộc họp còn nhận ghi âm và actor chưa gửi quá 10 bản.<br>5. Hệ thống kiểm tra bản ghi: đúng định dạng âm thanh (webm, ogg, mp4), không quá 15 MB và dài tối đa 30 phút.<br>6. Hệ thống lưu bản ghi, báo cho bộ phận tạo biên bản kiểm tra đã đủ bản ghi của những người dự họp chưa và xác nhận đã nhận. |
| **Alternate Flow** | + 1.1. Actor nhấn "Vào không ghi âm": không có gì được ghi.<br>+ 2.1. Nếu trình duyệt không hỗ trợ hoặc actor từ chối micro, hệ thống hiện cảnh báo và cuộc họp vẫn diễn ra bình thường.<br>+ 3.1. Nếu gửi bị lỗi mạng, trình duyệt thử gửi lại một lần; người kết thúc cuộc họp gửi bản ghi xong rồi mới kết thúc. |
| **Exception Flow** | + 3.2. Nếu gửi bị lỗi, bản ghi đó bị mất và actor không được báo.<br>+ 4.1. Nếu tính năng ghi âm đang tắt, hệ thống báo "Tính năng ghi âm cuộc họp đang tắt".<br>+ 4.2. Nếu không tìm thấy cuộc họp, actor không thuộc dự án hoặc chưa vào phòng ("Bạn chưa vào phòng họp này"), hoặc dự án bị tạm đình chỉ hay đã lưu trữ, hệ thống từ chối.<br>+ 4.3. Nếu cuộc họp chưa bắt đầu hoặc đã huỷ, biên bản đã được tạo, hoặc actor đã gửi quá 10 bản, hệ thống từ chối và nêu lý do.<br>+ 5.1. Nếu bản ghi rỗng, sai định dạng, quá 15 MB hoặc quá 30 phút, hệ thống từ chối.<br>+ 6.1. Nếu không lưu được, hệ thống báo "Không lưu được file ghi âm". |

**Hình 20: Lược đồ tuần tự "Ghi âm cuộc họp"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.3.5".

### Giải thích code

**Điểm đáng chú ý:**
- **Ghi ở trình duyệt, mỗi người một file:** `useMeetingRecorder` (`tntask-frontend/src/features/meeting/hooks/useMeetingRecorder.ts`) mở micro riêng bằng `getUserMedia` (Jitsi vẫn dùng micro của nó), nên chỉ ghi được tiếng của chính actor. Việc ghép các file của mọi người thành biên bản thuộc use case "Quản lý biên bản" (job `MeetingRecordingProcessor`).
- **Tắt micro là ghi im lặng, không tạm dừng:** hook đặt `track.enabled = false` thay vì `pause()`, để dòng thời gian của file khớp giờ thật và mốc `[mm:ss]` của biên bản không lệch. Lúc đầu hook coi micro là tắt cho tới khi Jitsi báo trạng thái thật.
- **Chỉ gửi khi dừng:** file được gửi một lần khi rời phòng, kết thúc hoặc bị buộc ra khỏi phòng (`stopAndUpload`), không gửi từng đoạn trong lúc họp. Đóng tab đột ngột hay mất mạng hai lần thì phần đã ghi mất, và lỗi gửi chỉ `console.warn` chứ không báo người dùng.
- **Một file mỗi lần vào phòng:** vào lại thì ghi file mới, tối đa `max-files-per-user` = 10 file cho mỗi người mỗi cuộc họp. Hộp thoại đồng ý chỉ ở phía trình duyệt; máy chủ không biết ai từ chối (ai không gửi file thì không có file).
- **Thứ tự kiểm tra ở backend** (`MeetingAudioService.uploadAudio`): tính năng bật, cuộc họp, dự án, thành viên, đã vào phòng (`joinedAt` khác null), `requireWritable`, trạng thái cuộc họp, giới hạn số file, rồi mới kiểm file. Cuộc họp `ENDED` vẫn nhận file nếu biên bản `AUDIO` còn `PROCESSING` hoặc `FAILED` (người vào muộn gửi bù, hoặc chạy lại), ngược lại trả 409.
- **Kiểm tra file chặt:** lấy MIME gốc (bỏ phần `;codecs=...`), chỉ nhận `audio/webm`, `audio/ogg`, `audio/mp4`, và đối chiếu vài byte đầu với chữ ký (EBML, `OggS`, `ftyp`), không tin riêng Content-Type.
- **Lưu file an toàn:** thư mục (`app.meeting-audio.dir`, mặc định `data/meeting-audio`) nằm ngoài `uploads/` và không ánh xạ ra URL, không gửi lên Cloudinary; nếu giao dịch rollback thì file vừa ghi bị xoá. File được giữ đến khi biên bản tạo xong (rồi xoá, trừ khi `keep-files`), và tối đa 7 ngày (`retention-days`).
- **Cấu hình:** `app.meeting-audio.*` (env `MEETING_AUDIO_*`): `enabled` (mặc định bật), `max-bytes` 15 MB, `max-duration-ms` 30 phút. Nginx giới hạn 30 MB và Spring multipart 25 MB, đều lớn hơn giới hạn 15 MB.
- **Side effect:** không ghi log hoạt động, không thông báo, không sự kiện WebSocket. Chỉ có `recordingProcessor.onAudioUploaded` chạy sau commit (`AfterCommit`): nếu cuộc họp đã `ENDED` và mọi người đã vào phòng đều gửi file thì tiến trình tạo biên bản chạy ngay.
- **Bảng liên quan:** đọc "meeting", "project", "project_member", "meeting_participant", "meeting_transcript"; ghi "meeting_audio" (và file trên đĩa).

---

**Bảng 21: Đặc tả chức năng "Kết thúc cuộc họp"**

| [21] | Kết thúc cuộc họp (End meeting) |
|---|---|
| **Actor** | Project Manager, Workspace Owner, Project Member |
| **Trigger** | Actor đang ở trong phòng họp, nhấn nút "Kết thúc cuộc họp" trên thanh công cụ của phòng. |
| **Description** | Use case này cho phép người tổ chức (hoặc trưởng dự án, chủ workspace) kết thúc cuộc họp cho mọi người. Mọi người trong phòng bị đưa ra khỏi phòng, người tham gia khác nhận thông báo và hệ thống bắt đầu tạo biên bản tự động từ bản ghi âm. |
| **Pre-Conditions** | - Actor đã đăng nhập và là người tổ chức, trưởng dự án hoặc chủ workspace.<br>- Cuộc họp chưa kết thúc hoặc bị huỷ.<br>- Dự án không bị tạm đình chỉ (dự án đã lưu trữ vẫn kết thúc được). |
| **Post-Conditions** | - Cuộc họp chuyển sang đã kết thúc (ENDED) kèm giờ kết thúc.<br>- Nếu bật ghi âm, biên bản tự động bắt đầu được tạo.<br>- Người tham gia khác nhận thông báo, hệ thống ghi nhật ký và báo cho mọi người trong phòng. |
| **Main Flow** | 1. Actor nhấn "Kết thúc cuộc họp" trong phòng họp và xác nhận trong hộp thoại.<br>2. Trình duyệt dừng ghi âm và gửi bản ghi của actor, rồi gửi yêu cầu kết thúc cuộc họp.<br>3. Hệ thống kiểm tra tính hợp lệ:<br>- Cuộc họp còn tồn tại, dự án không bị tạm đình chỉ.<br>- Actor là người tổ chức, trưởng dự án hoặc chủ workspace.<br>- Cuộc họp chưa kết thúc hay bị huỷ.<br>4. Hệ thống đổi cuộc họp sang đã kết thúc, ghi giờ kết thúc; nếu bật ghi âm thì tạo biên bản ở trạng thái đang xử lý và cho tiến trình nền bắt đầu tạo nội dung.<br>5. Hệ thống gửi thông báo cho người tham gia khác, ghi nhật ký và báo cho mọi người đang trong phòng.<br>6. Actor rời khỏi phòng và danh sách được tải lại; những người khác nhận báo cuộc họp đã kết thúc và tự rời phòng. |
| **Alternate Flow** | + 1.1. Nếu actor không xác nhận, hộp thoại đóng lại và không có gì thay đổi.<br>+ 4.1. Nếu tính năng ghi âm tắt hoặc cuộc họp đã có biên bản, hệ thống không tạo biên bản mới. |
| **Exception Flow** | + 2.1. Nếu kết thúc bị lỗi, actor vẫn ở lại phòng, hệ thống hiện thông báo lỗi và tiếp tục ghi âm.<br>+ 3.1. Nếu không tìm thấy cuộc họp hoặc dự án đã bị xoá, hệ thống báo không tìm thấy.<br>+ 3.2. Nếu actor không có quyền, hệ thống báo "Chỉ người tổ chức cuộc họp hoặc Trưởng dự án mới có quyền thực hiện thao tác này"; nếu dự án đang bị tạm đình chỉ, hệ thống nêu lý do.<br>+ 3.3. Nếu cuộc họp đã kết thúc, hệ thống báo "Cuộc họp đã kết thúc trước đó"; nếu đã huỷ, báo "Không thể kết thúc cuộc họp đã bị hủy". |

**Hình 21: Lược đồ tuần tự "Kết thúc cuộc họp"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.3.6".

### Giải thích code

**Điểm đáng chú ý:**
- **Chỉ kết thúc được từ trong phòng họp:** nút nằm ở `MeetingRoomModal`, danh sách và chi tiết cuộc họp không có nút kết thúc. Nút hiện với người tổ chức hoặc trưởng dự án ở tab dự án (`isPM`), nhưng ở trung tâm cuộc họp workspace chỉ hiện với người tổ chức. Ở backend, quyền là `requireOrganizerOrManager` (người tổ chức còn là thành viên dự án, trưởng dự án, chủ workspace).
- **Dự án lưu trữ vẫn kết thúc được:** `endMeeting` chỉ gọi `requireNotSuspended`, không gọi `requireWritable`, để dọn cuộc họp dở dang (giống huỷ).
- **Backend cho kết thúc cả cuộc họp SCHEDULED** (chưa ai vào): đặt `startedAt = endedAt = now`. Giao diện không có đường tới trường hợp này vì nút chỉ ở trong phòng, mà vào phòng thì cuộc họp đã ONGOING. Không có tác vụ tự kết thúc khi mọi người rời phòng.
- **Việc "đưa mọi người ra khỏi phòng" do trình duyệt làm:** backend chỉ phát sự kiện `MEETING_ENDED` kèm thông điệp; `MeetingRoomModal` của những người còn trong phòng nhận sự kiện, dừng ghi, gửi file, hạ Jitsi rồi đóng. Backend không ngắt được phòng Jitsi, nên ai không nhận được sự kiện (mất kết nối WebSocket) vẫn có thể ở trong phòng Jitsi cho tới khi token hết hạn (2 giờ). Việc rời phòng vẫn gọi `leave`, vốn không bị chặn bởi trạng thái cuộc họp.
- **Thứ tự để file ghi âm kịp vào biên bản (R3.4):** trình duyệt gửi file của actor rồi mới gọi `/end`. Tiến trình nền `scheduleTranscription` chạy ngay nếu mọi người đã vào phòng đều có file, ngược lại chờ `app.meeting-audio.wait-seconds` (20 giây) để những người khác kịp gửi. Không ai gửi file thì biên bản thành `NO_DATA`. Phần tạo nội dung thuộc use case "Quản lý biên bản".
- **Không ghi đè biên bản có sẵn:** chỉ tạo biên bản PROCESSING khi tính năng ghi âm bật và chưa có dòng `meeting_transcript` (`existsByMeetingId`).
- **Side effect:** thông báo `MEETING_ENDED` gửi cho người tham gia khác còn quyền truy cập dự án (lỗi gửi chỉ ghi log), log hoạt động `MEETING_ENDED`, sự kiện WebSocket `MEETING_ENDED` kèm `endedAt` và `message` bọc trong `AfterCommit`.
- **Bảng liên quan:** đọc "meeting", "project", "project_member", "meeting_participant"; ghi "meeting" (status, endedAt, startedAt), "meeting_transcript" (khi tạo biên bản), "notification" và "activity_log".

---

**Bảng 22: Đặc tả chức năng "Quản lý biên bản cuộc họp"**

| [22] | Quản lý biên bản cuộc họp (Manage meeting transcript) |
|---|---|
| **Actor** | Project Manager, Workspace Owner, Project Member |
| **Trigger** | Actor mở chi tiết một cuộc họp đã kết thúc và vào tab "Biên bản đàm thoại" để xem, nhập hoặc sửa biên bản. |
| **Description** | Use case này cho phép xem biên bản cuộc họp, nhập hoặc sửa biên bản bằng tay sau khi cuộc họp kết thúc và nhờ AI phân tích để gợi ý công việc. Nếu có ghi âm, hệ thống tự chép lời và chạy AI ở nền. Mọi thành viên xem được; chỉ người tổ chức, trưởng dự án hoặc chủ workspace mới được nhập, sửa và yêu cầu phân tích lại. |
| **Pre-Conditions** | - Actor đã đăng nhập và là thành viên của dự án (để xem biên bản).<br>- Để nhập, sửa hoặc phân tích lại: actor là người tổ chức, trưởng dự án hoặc chủ workspace.<br>- Cuộc họp đã kết thúc (ENDED), dự án không bị tạm đình chỉ hay lưu trữ. |
| **Post-Conditions** | - Actor xem được biên bản và trạng thái xử lý.<br>- Biên bản nhập tay được lưu (thay nội dung cũ), bản ghi âm còn lại bị xoá và hệ thống ghi nhật ký.<br>- Sau khi phân tích, các gợi ý công việc mới hiện ở tab "Trợ lý AI". |
| **Main Flow** | Trường hợp 1 (Xem biên bản):<br>1. Actor mở chi tiết cuộc họp đã kết thúc và vào tab "Biên bản đàm thoại".<br>2. Hệ thống hiển thị biên bản và trạng thái xử lý (đang tạo từ ghi âm, không có dữ liệu, thất bại hoặc đã có).<br>3. Nếu cuộc họp có ghi âm, hệ thống tự chép lời, tạo biên bản rồi chạy AI ở nền; màn hình tự cập nhật khi xong.<br>Trường hợp 2 (Nhập hoặc sửa biên bản):<br>1. Actor nhập hoặc sửa nội dung theo dạng "[phút:giây] Người nói: nội dung" rồi nhấn "Lưu & phân tích".<br>2. Hệ thống kiểm tra tính hợp lệ:<br>- Đã có nội dung.<br>- Actor là người tổ chức, trưởng dự án hoặc chủ workspace.<br>- Cuộc họp đã kết thúc và dự án cho phép thao tác.<br>3. Hệ thống lưu biên bản (thay nội dung cũ), xoá bản ghi âm còn lại và ghi nhật ký.<br>4. Hệ thống chuyển sang phân tích AI như trường hợp 3.<br>Trường hợp 3 (Phân tích lại bằng AI):<br>1. Actor nhấn "Phân tích lại" (hoặc hệ thống tự chuyển sang sau khi lưu ở trường hợp 2).<br>2. Hệ thống kiểm tra biên bản đã có và không đang được xử lý.<br>3. AI phân tích ở chế độ nền, lưu các gợi ý công việc rồi báo hoàn tất cho mọi người đang xem.<br>4. Hệ thống tải lại chi tiết và hiện kết quả ở tab "Trợ lý AI". |
| **Alternate Flow** | + 2.1. Ở trường hợp 2, actor có thể dùng "Mẫu thoại demo" để điền thử, hoặc chỉ nhấn "Lưu biên bản" mà không phân tích.<br>+ 1.1. Ở trường hợp 3, nếu biên bản tạo từ ghi âm bị lỗi thì hệ thống chạy lại từ khâu chép lời. |
| **Exception Flow** | Trường hợp 2 (Nhập hoặc sửa biên bản):<br>+ 2.1. Nếu nội dung trống, hệ thống báo "Vui lòng nhập nội dung biên bản thoại"; nội dung quá 100000 ký tự cũng bị từ chối.<br>+ 2.2. Nếu không tìm thấy cuộc họp hoặc dự án đã bị xoá, hệ thống báo không tìm thấy; nếu actor không có quyền, báo "Chỉ người tổ chức cuộc họp hoặc Trưởng dự án mới có quyền thực hiện thao tác này".<br>+ 2.3. Nếu dự án bị tạm đình chỉ hoặc đã lưu trữ, hệ thống không cho lưu.<br>+ 2.4. Nếu cuộc họp chưa kết thúc, hệ thống báo "Chỉ được nộp biên bản sau khi cuộc họp kết thúc".<br>Trường hợp 3 (Phân tích lại bằng AI):<br>+ 2.1. Nếu chưa có biên bản, biên bản đang được xử lý ("Biên bản đang được xử lý, hãy chờ") hoặc cuộc họp không có ghi âm để phân tích, hệ thống không phân tích; biên bản vừa nhập vẫn được lưu.<br>+ 3.1. Nếu tiến trình nền gặp lỗi (chưa cấu hình AI, ghi âm quá lớn, AI trả kết quả không đọc được, hệ thống bận), hệ thống hiện lý do và nút "Phân tích lại". |

**Hình 22: Lược đồ tuần tự "Quản lý biên bản cuộc họp"**

Sơ đồ vẽ bằng draw.io: file `docs/Diagrams/SequenceDiagrams_xem-thu.drawio`, trang "3.1.3.7" (vẽ luồng nhập tay rồi phân tích lại).

### Giải thích code

**Điểm đáng chú ý:**
- **Ba cách có biên bản:** tự động từ ghi âm (job `MeetingRecordingProcessor`), nhập tay (`POST /transcript`), và phân tích lại (`POST /transcript/reprocess`). Giao diện lấy biên bản từ `MeetingDetailResponse.transcript` khi mở chi tiết; hàm `meetingApi.getTranscript` (API `GET /meetings/{id}/transcript`) có nhưng không component nào gọi. Việc duyệt gợi ý AI thuộc module `ai`, không nằm trong use case này.
- **Quyền chỉ chặn ở backend ở bước lưu:** ô nhập và nút "Lưu biên bản" hiện với mọi thành viên (ô không bị khoá), thành viên thường bấm lưu sẽ nhận 403. Chỉ nút "Lưu & phân tích" và "Phân tích lại" bị ẩn khi `canManage` là false.
- **Nộp tay ghi đè mọi thứ:** kể cả khi job đang `PROCESSING` hoặc `FAILED`. Backend đặt nguồn `MANUAL`, `aiStatus NONE`, xoá lỗi và xoá "vé" `processingStartedAt` để job đang chạy bỏ kết quả của nó (R2.7), rồi xoá file ghi âm (trừ `keep-files`). Biên bản nhập tay không tự chạy AI (R4.4), nên phải "Phân tích lại"; gợi ý AI đã có trước đó không bị xoá. Chỉ nộp được khi cuộc họp `ENDED`; giới hạn 100000 ký tự.
- **Phân tích lại có hai nhánh** (`reprocessTranscript`): biên bản `FAILED` nguồn ghi âm thì chạy lại từ khâu chép lời; biên bản `COMPLETED` (ghi âm hay nhập tay) thì chỉ chạy lại bước AI, giữ gợi ý đã duyệt hoặc từ chối và chỉ thay gợi ý `PENDING` (#78). Dòng biên bản được khoá (`lockById`) và đặt `RUNNING` ngay trong request để bấm hai lần liên tiếp nhận 409. Kết quả trả 202, chạy nền.
- **Job nền chạy tự động** (không có actor thao tác): chép lời bằng Gemini (rơi về Groq Whisper), tổng dung lượng ghi âm tối đa 14 MB, ghép theo thời gian thành "[mm:ss] Tên: câu", bỏ câu trùng trong vòng 3 giây giữa hai file; mỗi bước "nhận việc" bằng một UPDATE có điều kiện nên không chạy trùng. Người chạy AI lần lượt là người bấm phân tích lại, người tổ chức, rồi một trưởng dự án. Một bộ canh gác (`MeetingRecordingWatchdog`) đánh `FAILED` "Bị gián đoạn" nếu một bước treo quá 10 phút và dọn file ghi âm cũ hơn 7 ngày. Chi tiết nằm ở `meeting/CLAUDE.md`.
- **Sự kiện WebSocket** do job phát (`MEETING_TRANSCRIPT_READY`, `MEETING_TRANSCRIPT_FAILED`, `MEETING_AI_READY`); nộp tay không có sự kiện. Chi tiết tự tải lại khi nhận sự kiện hoặc polling 5 giây khi đang chờ.
- **Log hoạt động:** `MEETING_TRANSCRIPT_SUBMITTED` cho cả nhập tay (người nộp) và biên bản tự động (ghi nhận dưới tên người tổ chức). Không tạo thông báo.
- **Nút "Mẫu thoại demo"** chỉ điền đoạn thoại mẫu vào ô nhập (hàm `buildDemoTranscript` ở frontend), hiện cho mọi người dùng thật, không gọi API.
- **Bảng liên quan:** đọc "meeting", "project", "project_member", "meeting_transcript", "meeting_audio", "meeting_participant"; ghi "meeting_transcript" (content, trạng thái, nguồn), xoá "meeting_audio", ghi "ai_suggestion", "activity_log".
