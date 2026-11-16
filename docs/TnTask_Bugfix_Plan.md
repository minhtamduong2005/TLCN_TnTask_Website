# TnTask Bugfix Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (mặc định, xem "Cách làm mỗi phiên" bước 4) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sửa 56 lỗi trong `docs/KNOWN_BUGS.md`, chia thành 9 phiên. Mỗi phiên sửa một nhóm lỗi, chạy trong một session Claude Code riêng, và `/clear` giữa các phiên. Phiên 1–3 đã có task chi tiết; các phiên sau tự viết task chi tiết ở bước đầu phiên.

**Architecture:** Mỗi phiên là một nhánh `fix/<tên>` tách từ `bonus/cleanupprj`, gộp lại thành 1 commit vào `bonus/cleanupprj` khi `mvn test` và `npm run build` đều qua (xem "Cách làm mỗi phiên"). Sửa ở gốc trước (helper dùng chung trong `ProjectSecurityService` / `TokenProvider`), rồi mới tới các lỗi con.

**Tech Stack:** Spring Boot 3 / Java 21, JUnit 5 + Mockito (unit test, không cần DB), JJWT, React + Vite (không có test runner, chỉ `npm run build` để type-check).

**Spec:** `docs/KNOWN_BUGS.md` (mô tả lỗi), `docs/SRS.md` (quy tắc BR-*/FR-*), `modules/<module>/CLAUDE.md` (nghiệp vụ hiện tại).

## Global Constraints

- Thông báo lỗi API, comment code và commit message bằng tiếng Việt; ném lỗi bằng `AppException(message, HttpStatus)`.
- Thay đổi schema phải có Flyway migration mới `V7__...sql` trở đi (`ddl-auto: validate`).
- Chuỗi hiển thị ở frontend phải qua i18n (`t('ns:key', 'fallback')`, có key ở cả `vi/` và `en/`).
- Không đánh số lại lỗi. Sửa xong lỗi nào thì chuyển dòng đó sang mục "Đã sửa" của `docs/KNOWN_BUGS.md`, kèm ngày và nhánh.
- Khi đổi lời gọi giữa các module, cập nhật dòng `Phụ thuộc:` và `Được dùng bởi:` trong `CLAUDE.md` của cả hai module.

---

## Cách làm mỗi phiên

Người dùng gõ `sửa phiên N` trong một session mới (sau `/clear`). Claude làm theo các bước:

1. Đọc file này (Global Constraints, dòng của phiên N trong bảng, và mục chi tiết `# Phiên N` nếu có), các dòng lỗi tương ứng trong `docs/KNOWN_BUGS.md`, và `CLAUDE.md` của các module bị đụng tới. Kiểm tra các phiên ghi ở cột "Làm sau" đã ✅.
2. Tạo nhánh `fix/<tên>` từ `bonus/cleanupprj`.
3. Nếu phiên N chưa có mục chi tiết: dùng skill `superpowers:writing-plans` viết mục `# Phiên N` vào cuối file này, theo đúng dạng của Phiên 1 (Review Focus, các Task với Files / Interfaces / bước TDD / commit). Dừng lại cho người dùng duyệt trước khi code.
4. Làm từng task theo TDD: viết test thất bại → chạy thấy FAIL → cài đặt → chạy `mvn test` thấy PASS → commit. Frontend thì kiểm bằng `npm run build`.
   - **Cách thực thi (đã chốt):** Claude tự làm mọi task trong cùng session (skill `superpowers:executing-plans`), không giao từng task cho subagent. Lý do: tiết kiệm token, vì session đã đọc sẵn code khi viết kế hoạch, còn subagent mỗi lần phải đọc lại từ đầu; các task trong một phiên ít phụ thuộc nhau và kế hoạch đã chốt tên hàm, test và thông báo lỗi.
   - **Review:** trước khi đóng phiên, cho **một** subagent review toàn bộ diff của nhánh `fix/<tên>` (so với `bonus/cleanupprj`), rồi sửa các lỗi review tìm ra. Task nào rủi ro cao (concurrency, transaction, bảo mật) thì được review riêng ngay sau khi làm xong task đó, nhưng chỉ khi người dùng yêu cầu.
5. Đóng phiên:
   - Chạy `mvn test` và `npm run build`.
   - Chuyển các lỗi đã sửa sang mục "Đã sửa" của `KNOWN_BUGS.md` và cập nhật mục "Nhóm lỗi cùng gốc".
   - Cập nhật `CLAUDE.md` của các module bị đổi hành vi, kể cả dòng `Phụ thuộc` / `Được dùng bởi`.
   - Đánh dấu ✅ cho phiên trong bảng dưới, kèm ngày.
   - Ghi lỗi mới phát hiện vào `KNOWN_BUGS.md`; nếu thuộc một phiên chưa làm thì thêm số lỗi vào cột "Lỗi" của phiên đó.
   - Gộp các commit của nhánh `fix/<tên>` thành 1 commit vào `bonus/cleanupprj`

Nếu một phiên quá lớn, chẳng hạn không làm xong trong một session, thì tách phần còn lại thành phiên `Na` ngay trong bảng.

## Các phiên

| Phiên | Nhánh | Lỗi | Ý chính | Làm sau | Trạng thái |
|---|---|---|---|---|---|
| 1. Bảo mật | `fix/security` | #1, #4, #16, #25, #26, #35, #49 | Lỗi mức Cao, mỗi lỗi sửa gọn trong một chỗ. **Đã có chi tiết ở dưới.** | — | ✅ 2026-11-10 |
| 2. Xóa mềm | `fix/soft-delete` | #3, #10, #31, #38, #43 | Thêm `ProjectSecurityService.getAccessibleProject(UUID projectId)` để tra project, chặn khi project **hoặc workspace** đã xóa. Mọi đường tra project từ id con (sprint, task, message, attachment, meeting, activity log, SUBSCRIBE WebSocket) đều đi qua hàm này. `getWorkspaceProjects` chặn workspace đã xóa. **Đã có chi tiết ở dưới.** | 1 | ✅ 2026-11-10 |
| 3. Loại thành viên | `fix/membership` | #2, #17, #19, #37, #50, #52 | (a) Loại hoặc rời workspace thì đặt mọi `project_member` của workspace đó thành `REMOVED`; nhận lời mời lại thì không khôi phục các dòng này. (b) Quyền assignee/participant/organizer kiểm tra thêm còn là thành viên ACTIVE. (c) #50: lưu subscription theo `(sessionId, projectId)` và đóng phiên WebSocket của user khi họ bị loại. (d) `changeMemberRole` chỉ áp dụng cho dòng `ACTIVE`. | 2 | ✅ 2026-11-10 |
| 4. Tạm khóa và lưu trữ | `fix/suspension` | #8, #38 (tạm khóa), #50 (phần còn lại), #57 | Chuyển `checkProjectActive` của Task/Sprint thành `ProjectSecurityService.requireWritable(Project)`, rồi gọi ở mọi thao tác ghi của Project, Chat, AI extract và Meeting. #50: xóa/tạm khóa project thì đóng phiên WebSocket đang nghe project đó (thêm hàm đóng theo project cho mọi user trong `WebSocketSessionRegistry`). #57: kẽ hở của registry. **Đã có chi tiết ở dưới.** | 3 | ✅ 2026-11-10 |
| 5. Quy tắc Sprint và Task | `fix/task-rules` | #9, #11, #12, #13, #18, #20, #21, #22, #24 (chuyển trạng thái) | Mọi đường đặt `sprintId` đi qua `TaskService.validateTargetSprint(UUID projectId, UUID sprintId)`; quick-create gọi `createTask`. **#18 dùng `JsonNullable`** (đã chốt): thêm dependency `org.openapitools:jackson-databind-nullable`, đăng ký bean `JsonNullableModule`, đổi các trường xóa được của `UpdateTaskRequest` (`sprintId`, `deadline`, `label`, `description`) sang `JsonNullable<T>`: `undefined` = giữ nguyên, `present(null)` = xóa. Frontend `TaskDetailModal` phải gửi `null` tường minh. Máy trạng thái task theo SRS 3.5.4. #13 cần migration partial unique index (`V8__...`, vì `V7` thuộc Phiên 3). Phát hiện vòng phụ thuộc bằng DFS. | 1 | ✅ 2026-11-11 |
| 6. Quy tắc AI và Chat | `fix/ai-chat-rules` | #27, #28, #29, #30, #33 | BR-AI-02 (gợi ý chat cũng cần PM, sửa trong `requireReviewPermission` của Phiên 1), BR-AI-05 (chặn `REJECTED`, không xóa cứng khi trích xuất lại, chống chuyển đổi đồng thời), guardrail meeting lưu đúng `workRelatedSignals`, chuẩn hóa output Gemini, mention phải là thành viên ACTIVE, giới hạn thread 1 cấp. **Đã có chi tiết ở dưới.** | 1 | ✅ 2026-11-11 |
| 7. Hợp đồng FE/BE và realtime | `fix/contracts` | #14, #23, #32, #42, #51, #53, #54, #55, #56 | `@JsonProperty("isRead")`, xóa avatar workspace, `@MessageExceptionHandler` + `/user/queue/errors` cho chat, Kanban/danh sách task lọc sự kiện WebSocket theo bộ lọc đang chọn, tiến độ Sprint nghe WebSocket, widget AI Signals theo project đang chọn, bộ lọc activity log (kể cả #56: query lọc trả 500 khi không có tham số), loại id trùng khi mời họp. **Đã có chi tiết ở dưới.** | 1 | ✅ 2026-11-11 |
| 8. Xác thực và phòng họp | `fix/auth-meeting` | #5, #6, #7, #36, #39, #46 | **#36 ký JWT JaaS** (đã chốt, có tài khoản 8x8 và private key): thêm vào `JaaSProperties` `kid` và `private-key` (PEM, đọc từ biến môi trường `JAAS_KID`, `JAAS_PRIVATE_KEY`, không commit key). Thêm `POST /meetings/{id}/join` trả về JWT RS256 ngắn hạn (claims theo tài liệu JaaS: `aud=jitsi`, `iss=chat`, `sub=appId`, `room`, `context.user`, `moderator` cho organizer/PM), chỉ cấp sau khi kiểm tra BR-MEET-01. Bỏ `customRoomName`. Frontend nhúng domain `8x8.vc`, truyền `jwt`, và lấy tên phòng từ response thay vì cắt chuỗi `roomUrl`. Các lỗi còn lại: `GOOGLE_CLIENT_ID` bắt buộc, mật khẩu đăng ký theo SRS 7.1, luồng refresh token ở `api-client`, `ProjectMeetingTab` gọi `join`, chặn user bị khóa ở các phiên WebSocket đang mở. | 1, 3 | ✅ 2026-11-11 |
| 9a. Hiệu năng N+1 | `fix/perf-n1` | #15, #24 (N+1), #58, #34 (phần N+1 chat), #41 (phần N+1 meeting), #47 (phần N+1 admin) | Gom truy vấn theo lô cho mọi danh sách: task, sprint, project, chat, meeting, bộ quét hạn chót, admin. Không đổi hành vi, không đổi JSON. **Đã có chi tiết ở dưới.** | 2, 3 | ✅ 2026-11-13 |
| 9b. Log, thông báo, audit admin | `fix/side-effects` | #41 (log, thông báo, sự kiện WebSocket, `scheduledTime` quá khứ, gỡ người mời), #44, #45 (thông báo còn thiếu, đẩy sau commit), #46 (phần còn lại) | Activity log và thông báo còn thiếu, `@Async` sau commit + executor không làm hỏng nghiệp vụ, audit log + thông báo cho thao tác admin, không còn `SYSTEM_ADMIN` nào. **Đã có chi tiết ở dưới.** | 9a | ✅ 2026-11-13 |
| 9c. Quy tắc và an toàn còn sót | `fix/leftover-rules` | #47 (phần còn lại), #60, #61, #62, #74, #75, #76 | Xóa user (owner/PM cuối, `meeting_participant`), số liệu tổng quan admin, workspace tạm khóa chặn ghi, khóa hàng trong `requireWritable`, SUBSCRIBE song song xóa project, WebSocket tự làm mới token, refresh lỗi mạng, JWT JaaS không nằm trên URL. | 9a | ✅ 2026-11-14 |
| 9d. i18n | `fix/i18n-leftover` | #41, #44, #45 (phần i18n frontend) | i18n toàn bộ `features/meeting`, `features/notification`, `features/activitylog`. **Đã có chi tiết ở dưới.** | 9b | ✅ 2026-11-14 |
| 10a. AI và Chat còn sót | `fix/ai-chat-leftover` | #68, #69, #70, #71, #72, #78 | Trích xuất lại Meeting: xóa gợi ý `PENDING` bằng một câu `DELETE ... WHERE status = 'PENDING'` (không đụng gợi ý vừa `ACCEPTED`), chỉ gửi `AI_SUGGESTION_PENDING` cho gợi ý **mới** so với lần trước. Owner workspace được tính vào ứng viên assignee của AI. Trả lời thread của task đã xóa mềm → 400. `@MessageExceptionHandler` cho lỗi ngoài `try` của `/app/chat.send` + timeout phía client cho tin `isPending`. Frontend chat/meeting hiện lỗi convert/reject và ẩn nút với gợi ý `EDITED`. **Đã có chi tiết ở dưới.** | 9d | ✅ 2026-11-14 |
| 10b. Meeting và scheduler | `fix/meeting-scheduler` | #73, #79, #80, #81, #82, #83 | `invitedUserIds` có `null` → 400. Lần join đầu đổi `SCHEDULED → ONGOING` bằng cập nhật có điều kiện (một lần log/sự kiện). `updateMeeting` chỉ kiểm giờ quá khứ khi `scheduledTime` đổi. Giờ trong nhắc họp theo `Asia/Ho_Chi_Minh` (cấu hình `app.timezone`). `scanAndNotifyOverdue` chỉ quét task quá hạn trong N ngày gần nhất và mỗi thông báo chạy trong giao dịch riêng (`REQUIRES_NEW`), lỗi một dòng không làm hỏng cả lượt. Tạm khóa/mở workspace, project bỏ qua khi trạng thái không đổi (không audit, không thông báo). | — | ⏳ |
| 10c. Task và Sprint còn sót | `fix/task-sprint-leftover` | #64, #65, #66 | `TaskDetailModal` hiện option cho Sprint `COMPLETED` đang gán (chỉ đọc). Lỗi chuyển trạng thái dùng nhãn tiếng Việt thay mã enum; Kanban kiểm `canTransition` trước khi kéo thả lạc quan. `removeTaskFromSprint` kiểm quyền trước khi kiểm "task thuộc sprint". | — | ⏳ |
| 10d. Frontend realtime và i18n còn sót | `fix/fe-leftover` | #84, #85, #86, #87, #88, #89, #90, #91, #92 | WebSocket: refresh lỗi 5xx/timeout thì lên lịch kết nối lại; `beforeConnect` nhận `null` thì đặt trạng thái `DISCONNECTED`. Phòng họp: xóa thẻ script lỗi khi đóng modal; `t` vào deps của hai effect. Banner lỗi/thành công lưu key + tham số thay vì chuỗi đã dịch. Placeholder transcript bản en ghi rõ bộ trích xuất offline cần tiếng Việt. Vá lỗ hổng `check:i18n`. Thêm dạng `_one` và sửa chữ en. **Đã có chi tiết ở dưới.** | 10a | ✅ 2026-11-14 |

**Ghi vào "Hạn chế" của KLTN, không sửa** (đã chốt 2026-11-13): #40 cả lỗi và #34 phần AI (không tự thu thập recording/transcript, AI chạy đồng bộ, chia chunk cứng); #39 phần còn lại (`DECLINED`, tự kết thúc phòng, `leave` best-effort); #48 cả lỗi (lọc theo thời gian, xuất báo cáo, realtime, quyền xem của Member); #45 phần điều hướng (thông báo sao chép `title`/`content`, bấm thông báo chưa mở đúng đối tượng, thiếu `projectId`). Phiên 9a ghi các phần này vào mục "Hạn chế đã chấp nhận" của `KNOWN_BUGS.md`.

**Đề xuất không sửa (chờ chốt):** #63 (migration V8 lỗi khi DB có 2 Sprint `ACTIVE`): chỉ xảy ra với DB dev sửa tay, V8 đã chạy ở mọi DB nên không sửa được file cũ (đổi checksum Flyway). Ghi vào "Hạn chế đã chấp nhận" kèm câu SQL dọn dữ liệu trước khi migrate.

Phiên 10a phải xong trước 10d vì cả hai sửa `MeetingDetailModal` (#69 và #88). 10b và 10c độc lập, làm thứ tự nào cũng được.

Phiên 2 → 3 → 4 phải làm theo thứ tự, vì các phiên sau dùng helper của phiên trước. Phiên 5, 6, 7 chỉ cần Phiên 1 xong.

---

# Phiên 1: Bảo mật

## Review Focus

- **Access token cũ không có claim `type`:** token phát trước khi deploy phải vẫn dùng được cho tới khi hết hạn; nếu không, mọi người đang đăng nhập sẽ bị đăng xuất. Test: `validateAccessToken_LegacyTokenWithoutType_ReturnsTrue` (Task 1).
- **Topic `/topic/**` lạ:** mọi destination bắt đầu bằng `/topic/` mà không khớp pattern nào phải bị từ chối, để topic mới thêm sau này không bị lộ như #16. Test: `testSubscribe_UnknownTopic_Forbidden` (Task 4).
- **Tin nhắn cũ có `fileUrl` không hợp lệ trong DB:** tải về phải trả 400, không được 500 và không được đọc file. Test: `downloadFile_ExternalHttpUrl_Rejected` (Task 3).
- **Tên tệp hợp lệ có ký tự `..` nằm giữa (ví dụ `bao..cao.pdf`):** vẫn phải tải được, chỉ chặn khi đường dẫn thoát ra khỏi `uploadDir`. Test: `downloadFile_LocalFileWithDoubleDotInName_Allowed` (Task 3).
- **Owner workspace không phải `project_member`:** vẫn thấy mọi cuộc họp của workspace (BR-ACL-04). Test: `getWorkspaceMeetings_Owner_SeesAllProjects` (Task 6).

---

### Task 1: Phân loại token (#1, #4)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/common/security/TokenProvider.java`
- Modify: `tntask-backend/src/main/java/com/tntask/common/security/JwtTokenProvider.java`
- Modify: `tntask-backend/src/main/java/com/tntask/common/security/JwtAuthenticationFilter.java`
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketAuthInterceptor.java` (`handleConnect`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/auth/service/AuthServiceImpl.java` (`refreshToken`, dòng ~125)
- Create: `tntask-backend/src/test/java/com/tntask/common/security/JwtTokenProviderTest.java`
- Modify: `tntask-backend/src/test/java/com/tntask/config/WebSocketAuthInterceptorTest.java`, `.../modules/auth/service/AuthServiceTest.java`

**Interfaces:**
- Produces trên `TokenProvider`: `boolean validateAccessToken(String token)` (chữ ký hợp lệ, chưa hết hạn, và `type` là `null` hoặc `"ACCESS"`); `boolean validateRefreshToken(String token)` (hợp lệ và `type == "REFRESH"`). Giữ `validateToken` cho nội bộ, nhưng không nơi nào ngoài `JwtTokenProvider` gọi nó nữa.
- `generateAccessToken` thêm `.claim("type", "ACCESS")`.
- Constructor `JwtTokenProvider` bỏ giá trị mặc định của `jwt.secret`, và ném `IllegalStateException("JWT_SECRET phải được cấu hình và dài ít nhất 32 byte")` khi secret trống hoặc giải mã base64 ra ít hơn 32 byte.

- [ ] **Step 1: Viết test thất bại** trong `JwtTokenProviderTest`. Dựng provider thật bằng `new JwtTokenProvider(<base64 64 byte>, 60_000, 120_000)`:
  - `validateAccessToken_AccessToken_ReturnsTrue`
  - `validateAccessToken_RefreshToken_ReturnsFalse`
  - `validateAccessToken_PasswordResetToken_ReturnsFalse`
  - `validateAccessToken_LegacyTokenWithoutType_ReturnsTrue`: tự ký bằng `Jwts.builder().subject(...).claim("email",..).signWith(sameKey)`, không có `type`.
  - `validateRefreshToken_AccessToken_ReturnsFalse`
  - `validateRefreshToken_RefreshToken_ReturnsTrue`
  - `constructor_BlankSecret_Throws`: `assertThrows(IllegalStateException.class, () -> new JwtTokenProvider("", 1, 1))`
  - `constructor_ShortSecret_Throws`: secret là base64 của 16 byte.
- [ ] **Step 2: Chạy** `mvn test -Dtest=JwtTokenProviderTest`. Kỳ vọng: lỗi biên dịch hoặc FAIL vì các hàm chưa tồn tại.
- [ ] **Step 3: Cài đặt** hai hàm validate và thêm claim `type` trong `JwtTokenProvider`; bỏ default ở `@Value("${jwt.secret}")` và kiểm tra độ dài.
- [ ] **Step 4: Đổi nơi gọi.**
  - `JwtAuthenticationFilter.doFilterInternal` và `WebSocketAuthInterceptor.handleConnect` gọi `validateAccessToken`.
  - `AuthServiceImpl.refreshToken` gọi `validateRefreshToken`, sai thì ném `AppException("Refresh token không hợp lệ hoặc đã hết hạn", HttpStatus.UNAUTHORIZED)`.
  - Cập nhật các stub `when(jwtTokenProvider.validateToken(...))` trong `WebSocketAuthInterceptorTest` và `AuthServiceTest` cho khớp.
  - Thêm `testConnect_RefreshToken_Unauthorized`: `validateAccessToken` trả `false` thì ném lỗi UNAUTHORIZED.
  - Thêm `testRefreshToken_WithAccessToken_Unauthorized` trong `AuthServiceTest`.
- [ ] **Step 5: Chạy** `mvn test`. Kỳ vọng: tất cả PASS.
- [ ] **Step 6: Commit** `git commit -m "fix(auth): phân loại access/refresh token, bắt buộc JWT_SECRET (#1, #4)"`

### Task 2: Giới hạn `?token=` cho endpoint tải tệp (#49)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/common/security/JwtAuthenticationFilter.java` (`getJwtFromRequest`)
- Create: `tntask-backend/src/test/java/com/tntask/common/security/JwtAuthenticationFilterTest.java`

**Interfaces:**
- Consumes: `TokenProvider.validateAccessToken` (Task 1).
- `getJwtFromRequest` chỉ đọc `request.getParameter("token")` khi `request.getServletPath()` khớp `^/chat/attachments/[0-9a-fA-F-]{36}/download$` (context-path `/api/v1` không nằm trong servlet path). Đặt pattern thành hằng `private static final Pattern QUERY_TOKEN_PATH`.

- [ ] **Step 1: Viết test thất bại** dùng `MockHttpServletRequest`, `MockHttpServletResponse` và `MockFilterChain`; mock `TokenProvider` và `CustomUserDetailsService`:
  - `queryToken_OnDownloadPath_Authenticates`: servletPath `/chat/attachments/<uuid>/download`, param `token=t`. Kỳ vọng `SecurityContextHolder.getContext().getAuthentication()` khác null.
  - `queryToken_OnOtherPath_Ignored`: servletPath `/projects/<uuid>/tasks`, param `token=t`. Kỳ vọng authentication null và `verify(tokenProvider, never()).validateAccessToken(any())`.
  - `bearerHeader_OnAnyPath_Authenticates`
  - Gọi `SecurityContextHolder.clearContext()` trong `@AfterEach`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=JwtAuthenticationFilterTest`. Kỳ vọng: `queryToken_OnOtherPath_Ignored` FAIL.
- [ ] **Step 3: Cài đặt** điều kiện servlet path trong `getJwtFromRequest`.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(auth): chỉ nhận token qua query string ở endpoint tải tệp (#49)"`

### Task 3: Chặn path traversal và SSRF qua tệp đính kèm (#25)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/auth/service/CloudinaryService.java`, `CloudinaryServiceImpl.java` (`downloadFile`, dòng ~190–233)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/service/ChatServiceImpl.java` (`sendMessage`, vòng lặp attachments dòng ~146)
- Create: `tntask-backend/src/test/java/com/tntask/modules/auth/service/CloudinaryServiceImplTest.java`
- Modify: `tntask-backend/src/test/java/com/tntask/modules/chat/service/ChatServiceTest.java`

**Interfaces:**
- Produces trên `CloudinaryService`: `boolean isTrustedFileUrl(String fileUrl)`. Trả `true` khi và chỉ khi một trong hai điều kiện sau đúng:
  - (a) URL bắt đầu bằng `/uploads/` hoặc `/api/v1/uploads/`, và sau khi resolve + `normalize()` vẫn `startsWith(Paths.get(uploadDir).toAbsolutePath().normalize())`.
  - (b) URL bắt đầu bằng `https://res.cloudinary.com/` + `cloudName` + `/`, với `cloudName` không trống.
- `downloadFile(String)`:
  - Nếu `!isTrustedFileUrl(fileUrl)` thì ném `AppException("Đường dẫn tệp không hợp lệ", HttpStatus.BAD_REQUEST)`.
  - Nhánh fallback `URI.toURL().openStream()` chỉ còn chạy cho URL Cloudinary (b).
- `ChatServiceImpl.sendMessage` ném `AppException("Tệp đính kèm không hợp lệ", HttpStatus.BAD_REQUEST)` nếu có attachment mà `!cloudinaryService.isTrustedFileUrl(attReq.getFileUrl())`. Kiểm tra trước khi lưu tin nhắn.

- [ ] **Step 1: Viết test thất bại** trong `CloudinaryServiceImplTest`. Dùng `@TempDir`; gán `uploadDir` và `cloudName="demo"` bằng `ReflectionTestUtils.setField`; tạo file `tmp/chat/a.txt` và `tmp/chat/bao..cao.pdf`:
  - `downloadFile_LocalFileInsideUploadDir_ReturnsBytes`
  - `downloadFile_LocalFileWithDoubleDotInName_Allowed`
  - `downloadFile_PathTraversal_Rejected`: `/uploads/../secret.txt` (tạo `secret.txt` ở thư mục cha của tmp). Kỳ vọng `AppException` với `HttpStatus.BAD_REQUEST`.
  - `downloadFile_FileScheme_Rejected`: `file:///etc/passwd` → 400.
  - `downloadFile_ExternalHttpUrl_Rejected`: `http://169.254.169.254/latest/meta-data` → 400.
  - `isTrustedFileUrl_OtherCloudinaryAccount_False`: `https://res.cloudinary.com/attacker/...` → `false`.
  - `isTrustedFileUrl_OwnCloudinary_True`: `https://res.cloudinary.com/demo/image/upload/x.png` → `true`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=CloudinaryServiceImplTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt** `isTrustedFileUrl` và kiểm tra ở đầu `downloadFile`.
- [ ] **Step 4: Thêm test** `sendMessage_UntrustedAttachmentUrl_BadRequest` vào `ChatServiceTest`: stub `cloudinaryService.isTrustedFileUrl(any())` trả `false`; kỳ vọng 400 và `verify(chatMessageRepository, never()).save(any())`. Thêm stub `true` cho các test gửi tin có attachment đang có. Sau đó cài đặt kiểm tra trong `sendMessage`.
- [ ] **Step 5: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 6: Commit** `git commit -m "fix(chat): kiểm tra fileUrl tệp đính kèm, chặn path traversal/SSRF (#25)"`

### Task 4: Bảo vệ topic Kanban và thông báo (#16)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketAuthInterceptor.java` (`handleSubscribe`)
- Modify: `tntask-backend/src/test/java/com/tntask/config/WebSocketAuthInterceptorTest.java`
- Modify: `tntask-frontend/src/features/task/hooks/useTaskWebSocket.ts` (`onclose` / xử lý frame, dòng ~110–130)

**Interfaces:**
- Hằng mới:
  - `PROJECT_TASKS_TOPIC_PATTERN = ^/topic/projects/([a-fA-F0-9\-]+)/tasks$`: gọi `validateProjectAccess`.
  - `USER_NOTIFICATION_TOPIC_PATTERN = ^/topic/user/([a-fA-F0-9\-]+)/notifications$`: nếu UUID trong topic khác `currentUserId` thì ném `AppException("Không được nghe thông báo của người khác", HttpStatus.FORBIDDEN)`.
- Mặc định từ chối: destination bắt đầu bằng `/topic/` mà không khớp pattern nào thì ném `AppException("Topic không được phép", HttpStatus.FORBIDDEN)`. Destination khác (`/user/queue/...`, `/app/...`) giữ nguyên hành vi cũ.
- Frontend: khi nhận frame `ERROR`, đặt `stopped = true`; `onclose` chỉ đặt lịch reconnect khi `isMounted && !stopped`, với backoff `min(3500 * 2^attempt, 60000)`; đặt lại `attempt = 0` khi nhận `CONNECTED`.

- [ ] **Step 1: Viết test thất bại:**
  - `testSubscribe_ProjectTasksTopic_NonMemberForbidden`: destination `/topic/projects/<id>/tasks`, `requireProjectMember` ném FORBIDDEN, kỳ vọng ném lại lỗi đó.
  - `testSubscribe_ProjectTasksTopic_MemberAllowed`
  - `testSubscribe_OwnNotificationTopic_Allowed`
  - `testSubscribe_OtherUserNotificationTopic_Forbidden`
  - `testSubscribe_UnknownTopic_Forbidden`: `/topic/admin/x`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=WebSocketAuthInterceptorTest`. Kỳ vọng: các test mới FAIL.
- [ ] **Step 3: Cài đặt** các pattern và nhánh mặc định từ chối. Grep `convertAndSend` trong backend để chắc rằng mọi topic đang dùng đều khớp một pattern (hiện có: `/topic/project/{id}`, `/topic/project/{id}/meetings`, `/topic/task/{id}`, `/topic/message/{id}/replies`, `/topic/projects/{id}/tasks`, `/topic/user/{id}/notifications`).
- [ ] **Step 4: Sửa `useTaskWebSocket.ts`** theo Interfaces. Chạy `npm run build` trong `tntask-frontend/`. Kỳ vọng: build thành công.
- [ ] **Step 5: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 6: Kiểm tra tay:** chạy app, mở Kanban của một project mình là thành viên. Kỳ vọng: nhận sự kiện bình thường, tab Network/Console không có vòng reconnect.
- [ ] **Step 7: Commit** `git commit -m "fix(websocket): kiểm tra quyền topic Kanban/thông báo, từ chối topic lạ (#16)"`

### Task 5: Kiểm tra quyền khi từ chối gợi ý AI (#26)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java` (`convertSuggestionToTask` dòng ~402–512, `rejectSuggestion` dòng ~1126)
- Modify: `tntask-backend/src/test/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceTest.java` (`testRejectSuggestion_Success` dòng ~720)

**Interfaces:**
- Private mới: `private Project resolveSourceProject(AiSuggestion s)`, chuyển nguyên khối if/else tìm project của `convertSuggestionToTask` vào đây (chat message → `getProject()`, transcript → `getMeeting().getProject()`, còn lại ném 400).
- Private mới: `private void requireReviewPermission(AiSuggestion s, Project project, UUID userId)`: `MEETING` → `requireProjectManager`, `CHAT` → `requireProjectMember`. Convert và reject cùng gọi hàm này; Phiên 6 (#27) chỉ cần sửa ở đây.
- `rejectSuggestion`: nếu status khác `PENDING` thì ném `AppException("Chỉ có thể từ chối gợi ý đang chờ duyệt", HttpStatus.BAD_REQUEST)`; sau đó gọi `resolveSourceProject` và `requireReviewPermission`.

- [ ] **Step 1: Viết test thất bại:**
  - `testRejectSuggestion_NonMember_Forbidden`: gợi ý chat, `requireProjectMember` ném FORBIDDEN, kỳ vọng `verify(aiSuggestionRepository, never()).save(any())`.
  - `testRejectSuggestion_MeetingSuggestion_MemberForbidden`: `requireProjectManager` ném FORBIDDEN.
  - `testRejectSuggestion_AlreadyAccepted_BadRequest`
  - Sửa `testRejectSuggestion_Success`: stub `chatMessageRepository.findById` trả về message có project.
- [ ] **Step 2: Chạy** `mvn test -Dtest=AiExtractionServiceTest`. Kỳ vọng: 3 test mới FAIL.
- [ ] **Step 3: Cài đặt** hai helper, cho `convertSuggestionToTask` dùng chúng (hành vi không đổi), rồi sửa `rejectSuggestion`.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS, kể cả các test convert đang có.
- [ ] **Step 5: Commit** `git commit -m "fix(ai): kiểm tra quyền và trạng thái khi từ chối gợi ý (#26)"`

### Task 6: Danh sách cuộc họp theo workspace chỉ gồm project được phép (#35)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/meeting/repository/MeetingRepository.java` (dòng 22–29)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/meeting/service/MeetingServiceImpl.java` (`getWorkspaceMeetings`, dòng 171)
- Modify: `tntask-backend/src/test/java/com/tntask/modules/meeting/service/MeetingServiceTest.java`

**Interfaces:**
- Thay hai query cũ bằng:
  - `List<Meeting> findAccessibleByWorkspaceId(UUID workspaceId, UUID userId, boolean isWorkspaceOwner)`
  - `List<Meeting> findAccessibleByWorkspaceIdAndStatus(UUID workspaceId, UUID userId, MeetingStatus status, boolean isWorkspaceOwner)`
  - JPQL: điều kiện `m.project.workspace.id = :workspaceId AND m.project.deletedAt IS NULL AND (:isWorkspaceOwner = true OR EXISTS (SELECT 1 FROM ProjectMember pm WHERE pm.project = m.project AND pm.user.id = :userId AND pm.status = ...ProjectMemberStatus.ACTIVE))`, giữ `ORDER BY m.scheduledTime DESC`. Mẫu ở `ProjectRepository.findAccessibleProjects`.
- `getWorkspaceMeetings`: giữ `requireActiveMember`; tính `isOwner = workspaceSecurityService.getRole(workspaceId, currentUserId) == WorkspaceRole.OWNER` rồi gọi query mới.

- [ ] **Step 1: Viết test thất bại:**
  - `getWorkspaceMeetings_Member_UsesAccessibleQueryWithOwnerFalse`: `getRole` trả `PROJECT_MEMBER`, kỳ vọng `verify(meetingRepository).findAccessibleByWorkspaceId(wsId, userId, false)`.
  - `getWorkspaceMeetings_Owner_SeesAllProjects`: `getRole` trả `OWNER`, kỳ vọng `...(wsId, userId, true)`.
  - `getWorkspaceMeetings_WithStatus_UsesStatusQuery`
- [ ] **Step 2: Chạy** `mvn test -Dtest=MeetingServiceTest`. Kỳ vọng: lỗi biên dịch hoặc FAIL.
- [ ] **Step 3: Cài đặt** query và sửa service. Grep `findByWorkspaceId` để chắc không còn nơi nào gọi query cũ, rồi xóa chúng.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS. Kiểm tra tay: chạy `mvn spring-boot:run` với dữ liệu seed V3 để Hibernate kiểm tra JPQL lúc khởi động, rồi gọi `GET /workspaces/{id}/meetings` bằng tài khoản thành viên thường. Kỳ vọng: chỉ thấy cuộc họp của project mình thuộc về.
- [ ] **Step 5: Commit** `git commit -m "fix(meeting): giới hạn danh sách họp workspace theo project được truy cập (#35)"`

### Task 7: Đóng phiên 1

- [ ] **Step 1:** Chạy `mvn test` (backend) và `npm run build` (frontend). Kỳ vọng: cả hai đều thành công.
- [ ] **Step 2:** Trong `docs/KNOWN_BUGS.md`, chuyển các dòng #1, #4, #16, #25, #26, #35, #49 xuống mục "Đã sửa", kèm ngày và nhánh `fix/security`. Ở #16 bỏ ghi chú "lưu ý khi sửa"; ở mục "Nhóm lỗi cùng gốc" bỏ các số đã sửa.
- [ ] **Step 3:** Cập nhật `auth/CLAUDE.md` (claim `type`, `?token=` chỉ dùng cho endpoint tải tệp), `chat/CLAUDE.md` (`fileUrl` được kiểm tra), `ai/CLAUDE.md` (quyền và trạng thái khi reject), `meeting/CLAUDE.md` (danh sách workspace đã lọc), `task/CLAUDE.md` (topic Kanban được bảo vệ, reconnect có backoff).
- [ ] **Step 4:** Commit `git commit -m "docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên bảo mật"`, rồi merge `fix/security` vào `develop`.

---

# Phiên 2: Xóa mềm

> Nhánh `fix/soft-delete` tách từ `bonus/cleanupprj` (cùng cây với `fix/security`), vì Phiên 1 chưa merge vào `develop`. Khi merge thì merge sau `fix/security`.

## Review Focus

- **Lazy loading ngoài transaction:** `WebSocketAuthInterceptor` không chạy trong transaction, còn `Project.workspace` là `LAZY`. Đọc `workspace.getDeletedAt()` trên proxy sẽ ném `LazyInitializationException`, nên điều kiện workspace phải nằm trong query (`JOIN FETCH`), không đọc trên entity. Test: `getAccessibleProject_UsesFetchQuery` (Task 1), kèm kiểm tra tay SUBSCRIBE ở Task 3.
- **Mã lỗi:** project/workspace đã xóa trả **404**, không phải 403, để không tiết lộ ID còn tồn tại. Test: các test `*_NotFound` ở mọi task.
- **Tệp đính kèm không tìm được project:** trước đây `getAttachment` bỏ qua kiểm tra quyền khi project là `null`; giờ phải trả 404. Test: `getAttachment_NoProject_NotFound` (Task 3).
- **Admin vẫn quản lý được:** `AdminServiceImpl` giữ nguyên lời gọi repository, không đi qua helper mới. Không đổi test admin.
- **Workspace đã xóa ở mọi endpoint cấp workspace** (danh sách project, thành viên, lời mời, họp workspace): chặn tập trung trong `WorkspaceSecurityService.requireActiveMember`, không sửa từng service. `getRole` giữ nguyên (không ném lỗi) vì nhiều nơi dùng nó như phép thử. Test: `requireActiveMember_DeletedWorkspace_NotFound` (Task 1).

---

### Task 1: Helper gốc (#3)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/repository/ProjectRepository.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/service/ProjectSecurityService.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/workspace/repository/WorkspaceRepository.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/workspace/service/WorkspaceSecurityService.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/service/ProjectService.java` (`getProjectOrThrow`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/dashboard/service/DashboardServiceImpl.java` (dòng ~190)
- Create: `tntask-backend/src/test/java/com/tntask/modules/project/service/ProjectSecurityServiceTest.java`
- Create: `tntask-backend/src/test/java/com/tntask/modules/workspace/service/WorkspaceSecurityServiceTest.java`
- Modify: `tntask-backend/src/test/java/com/tntask/modules/dashboard/service/DashboardServiceTest.java`

**Interfaces:**
- `ProjectRepository`: `@Query("SELECT p FROM Project p JOIN FETCH p.workspace w WHERE p.id = :id AND p.deletedAt IS NULL AND w.deletedAt IS NULL") Optional<Project> findAccessibleById(@Param("id") UUID id)`.
- `ProjectSecurityService` (inject thêm `ProjectRepository`): `public Project getAccessibleProject(UUID projectId)`; rỗng thì ném `AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND)`. Chỉ tra cứu, không kiểm tra thành viên.
- `WorkspaceRepository`: `boolean existsByIdAndDeletedAtIsNull(UUID id)`.
- `WorkspaceSecurityService.requireActiveMember` (inject thêm `WorkspaceRepository`): kiểm tra workspace trước; nếu đã xóa thì ném `AppException("Không gian làm việc không tồn tại hoặc đã bị xóa", HttpStatus.NOT_FOUND)`; sau đó giữ hành vi cũ. `requireOwner` / `requireOwnerOrManager` tự hưởng vì gọi qua hàm này. Nhờ vậy `getWorkspaceProjects` chặn workspace đã xóa.
- `ProjectService.getProjectOrThrow` và hàm tra project của `DashboardServiceImpl` (dòng ~190) gọi `projectSecurityService.getAccessibleProject`.

- [ ] **Step 1: Viết test thất bại:**
  - `ProjectSecurityServiceTest`: `getAccessibleProject_Found_ReturnsProject`; `getAccessibleProject_NotFound_Throws404` (`findAccessibleById` rỗng → `AppException` với `NOT_FOUND`); `getAccessibleProject_UsesFetchQuery` (`verify(projectRepository).findAccessibleById(id)` và `verify(projectRepository, never()).findByIdAndDeletedAtIsNull(any())`).
  - `WorkspaceSecurityServiceTest`: `requireActiveMember_DeletedWorkspace_NotFound` (`existsByIdAndDeletedAtIsNull` trả `false` → 404, `workspaceMemberRepository` không được gọi); `requireActiveMember_ActiveMember_ReturnsMember`; `requireOwner_DeletedWorkspace_NotFound`.
  - `DashboardServiceTest`: đổi stub `projectRepository.findByIdAndDeletedAtIsNull` sang `projectSecurityService.getAccessibleProject`; thêm một test `..._DeletedProject_NotFound` cho một endpoint dashboard theo project.
- [ ] **Step 2: Chạy** `mvn test -Dtest=ProjectSecurityServiceTest+WorkspaceSecurityServiceTest+DashboardServiceTest`. Kỳ vọng: lỗi biên dịch hoặc FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS (`WorkspaceServiceTest`, `WorkspaceMemberServiceTest` mock `WorkspaceSecurityService` nên không bị ảnh hưởng).
- [ ] **Step 5: Commit** `git commit -m "fix(project): thêm getAccessibleProject, chặn workspace đã xóa ở requireActiveMember (#3)"`

### Task 2: Task và Sprint (#10)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/service/TaskService.java` (`getValidProject` dòng ~786; `updateSubtask` / `deleteSubtask` dòng ~679, ~735)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/sprint/service/SprintService.java` (`getValidProject` dòng ~417, `getValidSprint` dòng ~422)
- Create: `tntask-backend/src/test/java/com/tntask/modules/sprint/service/SprintServiceTest.java`
- Create: `tntask-backend/src/test/java/com/tntask/modules/task/service/TaskServiceTest.java`

**Interfaces:**
- Consumes: `ProjectSecurityService.getAccessibleProject(UUID)` (Task 1).
- `TaskService.getValidProject` và `SprintService.getValidProject` chỉ còn gọi `projectSecurityService.getAccessibleProject(projectId)`.
- `SprintService.getValidSprint(UUID sprintId)`: sau khi tìm được sprint, gọi `getAccessibleProject(sprint.getProject().getId())` rồi trả sprint. Mọi endpoint theo `sprintId` (chi tiết, sửa, start, complete, xóa, gán/gỡ task) đi qua hàm này.
- Subtask: nếu `subtask.getTask().getDeletedAt() != null` thì ném `AppException("Không tìm thấy công việc con", HttpStatus.NOT_FOUND)`.

- [ ] **Step 1: Viết test thất bại** (Mockito, `@InjectMocks` service, mock mọi repository và `ProjectSecurityService`):
  - `SprintServiceTest.getSprintDetail_DeletedProject_NotFound`: `sprintRepository.findById` trả sprint, `getAccessibleProject` ném 404 → kỳ vọng 404 và `verify(projectSecurityService, never()).requireProjectMember(any(), any())`.
  - `SprintServiceTest.startSprint_DeletedProject_NotFound`: kỳ vọng 404 và `verify(sprintRepository, never()).save(any())`.
  - `TaskServiceTest.getTaskDetail_DeletedWorkspace_NotFound`: `taskRepository.findByIdAndDeletedAtIsNull` trả task, `getAccessibleProject` ném 404.
  - `TaskServiceTest.updateSubtask_ParentTaskDeleted_NotFound`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=SprintServiceTest+TaskServiceTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(sprint): chặn sprint/task của project hoặc workspace đã xóa (#10)"`

### Task 3: Chat, AI và SUBSCRIBE WebSocket (#31)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/service/ChatServiceImpl.java` (mọi `projectRepository.findByIdAndDeletedAtIsNull`, `taskRepository.findById`, `getThreadReplies`, `getAttachment`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java` (`extractActionItemsFromMessage`, `getSuggestionsForMessage`, `extractSignalsFromMeeting`, `getSuggestionsForMeeting`, `resolveSourceProject`, khối tìm project trong `convertSuggestionToTask`)
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketAuthInterceptor.java` (`validateProjectAccess`, `validateThreadAccess`, `validateTaskAccess`)
- Modify: `tntask-backend/src/test/java/com/tntask/modules/chat/service/ChatServiceTest.java`, `.../modules/ai/extraction/service/AiExtractionServiceTest.java`, `.../config/WebSocketAuthInterceptorTest.java`

**Interfaces:**
- Consumes: `ProjectSecurityService.getAccessibleProject(UUID)` (Task 1).
- Quy tắc chung: đường đi từ id con lấy `projectId` của con rồi gọi `getAccessibleProject(id)`; không dùng thẳng entity `message.getProject()` / `meeting.getProject()` để kiểm tra quyền.
- Task tra bằng `taskRepository.findByIdAndDeletedAtIsNull` ở `ChatServiceImpl` (`sendMessage`, `getTaskMessages`) và `WebSocketAuthInterceptor.validateTaskAccess`.
- `getAttachment`: không xác định được project (không có message lẫn task, hoặc project/task đã xóa) thì ném `AppException("Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND)`. Không bao giờ bỏ qua `requireProjectMember`.
- `WebSocketAuthInterceptor`: bỏ field `ProjectRepository` nếu không còn dùng.

- [ ] **Step 1: Viết test thất bại:**
  - `ChatServiceTest`: `getThreadReplies_DeletedProject_NotFound`, `getTaskMessages_DeletedTask_NotFound`, `getAttachment_TaskOfDeletedProject_NotFound`, `getAttachment_NoProject_NotFound`, `sendMessage_DeletedWorkspace_NotFound` (kỳ vọng `verify(chatMessageRepository, never()).save(any())`).
  - `AiExtractionServiceTest`: `extractActionItemsFromMessage_DeletedProject_NotFound`, `extractSignalsFromMeeting_DeletedProject_NotFound`, `rejectSuggestion_DeletedProject_NotFound`.
  - `WebSocketAuthInterceptorTest`: `testSubscribe_ThreadOfDeletedProject_NotFound`, `testSubscribe_DeletedTaskTopic_NotFound`.
  - Đổi stub `projectRepository.findByIdAndDeletedAtIsNull` trong ba file test sang `projectSecurityService.getAccessibleProject`, và `taskRepository.findById` sang `findByIdAndDeletedAtIsNull`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=ChatServiceTest+AiExtractionServiceTest+WebSocketAuthInterceptorTest`. Kỳ vọng: các test mới FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS. Kiểm tra tay: `mvn spring-boot:run` (Hibernate kiểm JPQL `findAccessibleById` lúc khởi động), mở chat của một project, xác nhận log không có `LazyInitializationException` khi SUBSCRIBE.
- [ ] **Step 5: Commit** `git commit -m "fix(chat): chat, AI và WebSocket chặn project/task đã xóa (#31)"`

### Task 4: Meeting và Activity log (#38 phần xóa mềm, #43)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/meeting/service/MeetingServiceImpl.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/activitylog/service/ActivityLogServiceImpl.java` (`getProjectOrThrow` dòng ~123)
- Modify: `tntask-backend/src/test/java/com/tntask/modules/meeting/service/MeetingServiceTest.java`, `.../modules/activitylog/service/ActivityLogServiceTest.java`

**Interfaces:**
- Consumes: `ProjectSecurityService.getAccessibleProject(UUID)` (Task 1).
- `MeetingServiceImpl`: private mới `private Meeting getAccessibleMeeting(UUID meetingId)`: `findById` (rỗng → 404 như cũ), rồi `getAccessibleProject(meeting.getProject().getId())`. Thay `meetingRepository.findById(meetingId)` ở `getMeetingDetail`, `updateMeeting`, `cancelMeeting`, `joinMeeting`, `endMeeting`, `submitTranscript`, `getTranscript`. `createMeeting` và `getProjectMeetings` gọi `getAccessibleProject(projectId)`. Phần tạm khóa / `ARCHIVED` của #38 để Phiên 4.
- `ActivityLogServiceImpl.getProjectOrThrow` gọi `projectSecurityService.getAccessibleProject(projectId)`.

- [ ] **Step 1: Viết test thất bại:**
  - `MeetingServiceTest`: `getMeetingDetail_DeletedProject_NotFound`, `joinMeeting_DeletedProject_NotFound` (không lưu participant), `endMeeting_DeletedWorkspace_NotFound`.
  - `ActivityLogServiceTest`: một test `..._DeletedProject_NotFound` cho hàm public lấy nhật ký project.
  - Đổi stub `projectRepository.findById` / `findByIdAndDeletedAtIsNull` trong hai file sang `projectSecurityService.getAccessibleProject`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=MeetingServiceTest+ActivityLogServiceTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS. Grep `projectRepository.findById\|projectRepository.findByIdAndDeletedAtIsNull` trong `modules/` và `config/`: chỉ còn ở `AdminServiceImpl` và `TaskDeadlineScheduler` (#19, Phiên 3).
- [ ] **Step 5: Commit** `git commit -m "fix(meeting): meeting và activity log chặn project đã xóa (#38, #43)"`

### Task 5: Đóng phiên 2

- [ ] **Step 1:** Chạy `mvn test` và `npm run build`. Kỳ vọng: cả hai thành công.
- [ ] **Step 2:** `KNOWN_BUGS.md`: chuyển #3, #10, #31, #43 xuống "Đã sửa" (ngày, nhánh `fix/soft-delete`). #38 sửa một phần: giữ dòng, bỏ phần xóa mềm, chỉ còn phần tạm khóa/`ARCHIVED` (Phiên 4). Cập nhật "Nhóm lỗi cùng gốc".
- [ ] **Step 3:** Cập nhật `CLAUDE.md` của `project` (`getAccessibleProject`; `Được dùng bởi:` thêm task, sprint, chat, ai, meeting, activitylog, dashboard, config), `workspace` (`requireActiveMember` chặn workspace đã xóa), và `task`, `sprint`, `chat`, `ai`, `meeting`, `activitylog`, `dashboard` (dòng `Phụ thuộc:` đổi sang `ProjectSecurityService.getAccessibleProject`, sửa mô tả tra cứu).
- [ ] **Step 4:** Đánh dấu ✅ Phiên 2 trong bảng. Commit `git commit -m "docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên xóa mềm"`. Hỏi người dùng trước khi merge.

---

# Phiên 3: Loại thành viên

> Nhánh `fix/membership` tách từ `bonus/cleanupprj` (đã có Phiên 1, 2). Migration của phiên này lấy số `V7`, nên #13 của Phiên 5 dùng `V8`.

## Review Focus

- **Dữ liệu cũ đã lệch:** người bị loại khỏi workspace trước khi deploy vẫn có `project_member` `ACTIVE`. `V7` phải dọn các dòng này, nhưng không được đụng tới dòng của người vẫn là thành viên ACTIVE của workspace (kể cả seed V3). Kiểm tra tay ở Task 1: chạy `SELECT count(*)` theo điều kiện của `V7` trên DB seed trước khi migrate; với seed V3 kỳ vọng 0.
- **Workspace OWNER không có dòng `project_member`:** vẫn sửa task, được mời họp, nhận nhắc hạn chót bình thường (BR-ACL-04). Các kiểm tra mới dùng `requireProjectMember` / `getCurrentUserRole` (đều cho OWNER qua), không dùng thẳng `ProjectMemberRepository`. Test: `createMeeting_InviteeIsWorkspaceOwner_Allowed` (Task 3), `scan_WorkspaceOwnerAssignee_Reminded` (Task 4).
- **Đóng phiên WebSocket trước khi commit:** nếu đóng ngay trong transaction rồi transaction rollback, người dùng bị ngắt oan; nếu client kết nối lại kịp trước commit, SUBSCRIBE lại vẫn qua. Đóng phải chạy ở `afterCommit`. Test: `close_InsideTransaction_DefersUntilAfterCommit` (Task 5).
- **Vòng reconnect sau khi bị đóng:** client dùng chung (`websocket-client.ts`, `reconnectDelay: 5000`) sẽ kết nối lại và SUBSCRIBE lại topic đã mất quyền → frame `ERROR` → server đóng → lặp mỗi 5 giây. Sau Task 5, frame `ERROR` phải dừng auto-reconnect; mount lại `useWebSocket` (chuyển trang) thì kết nối lại. Kiểm tra tay ở Task 5.
- **Mời lại sau khi bị loại:** chấp nhận lời mời chỉ kích hoạt lại dòng workspace; mọi `project_member` vẫn `REMOVED`, PM phải thêm lại vào từng project. Không sửa `acceptInvitation`; kiểm tra tay ở Task 1.

---

### Task 1: Loại/rời workspace lan xuống project, đổi vai trò chỉ với dòng ACTIVE (#2, #52)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/repository/ProjectMemberRepository.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/workspace/service/WorkspaceMemberService.java` (`removeMember`, `leaveWorkspace`, `changeMemberRole`)
- Create: `tntask-backend/src/main/resources/db/migration/V7__remove_project_members_of_removed_workspace_members.sql`
- Modify: `tntask-backend/src/test/java/com/tntask/modules/workspace/service/WorkspaceMemberServiceTest.java`

**Interfaces:**
- Produces trên `ProjectMemberRepository`: `@Modifying @Query int removeAllActiveByUserIdAndWorkspaceId(@Param("userId") UUID userId, @Param("workspaceId") UUID workspaceId)`. JPQL: `UPDATE ProjectMember pm SET pm.status = ...ProjectMemberStatus.REMOVED, pm.updatedAt = CURRENT_TIMESTAMP WHERE pm.user.id = :userId AND pm.status = ...ProjectMemberStatus.ACTIVE AND pm.project.id IN (SELECT p.id FROM Project p WHERE p.workspace.id = :workspaceId)`. Gồm cả project đã xóa mềm.
- `removeMember` và `leaveWorkspace` gọi hàm này ngay sau khi lưu dòng workspace `REMOVED`, cùng transaction với dọn dẹp BR-WS-03.
- `changeMemberRole`: nếu `targetMember.getStatus() != MemberStatus.ACTIVE` thì ném `AppException("Không thể thay đổi vai trò của thành viên không còn hoạt động", HttpStatus.BAD_REQUEST)`, trước kiểm tra "Owner duy nhất" (cùng câu với `ProjectService.updateMemberRole`).
- `V7`: `UPDATE project_member pm SET status = 'REMOVED', updated_at = now() FROM project p WHERE pm.project_id = p.id AND pm.status = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM workspace_member wm WHERE wm.workspace_id = p.workspace_id AND wm.user_id = pm.user_id AND wm.status = 'ACTIVE');`

- [ ] **Step 1: Viết test thất bại** trong `WorkspaceMemberServiceTest` (thêm `@Mock ProjectMemberRepository`):
  - `removeMember_MarksProjectMembershipsRemoved`: `verify(projectMemberRepository).removeAllActiveByUserIdAndWorkspaceId(targetUserId, workspaceId)`.
  - `leaveWorkspace_MarksProjectMembershipsRemoved`
  - `removeMember_LastOwner_DoesNotTouchProjectMemberships`: kỳ vọng `AppException` và `verify(projectMemberRepository, never()).removeAllActiveByUserIdAndWorkspaceId(any(), any())`.
  - `changeMemberRole_RemovedMember_BadRequest`: target `REMOVED`, `newRole = OWNER` → 400, `verify(workspaceMemberRepository, never()).save(any())`.
  - `changeMemberRole_RemovedOwner_BadRequestNotLastOwnerError`: target `REMOVED` role OWNER, hạ xuống `PROJECT_MEMBER` → message là câu "không còn hoạt động", không phải "Owner duy nhất".
- [ ] **Step 2: Chạy** `mvn test -Dtest=WorkspaceMemberServiceTest`. Kỳ vọng: lỗi biên dịch hoặc FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces và viết `V7`.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS. Kiểm tra tay: `mvn spring-boot:run` (Flyway chạy `V7`, Hibernate kiểm JPQL). Loại một thành viên khỏi workspace → `GET /projects/{id}` không còn người đó trong `members`; mời lại và chấp nhận → `GET /workspaces/{id}/projects` không thấy project cũ.
- [ ] **Step 5: Commit** `git commit -m "fix(workspace): loại/rời workspace gỡ luôn thành viên project, chỉ đổi vai trò dòng ACTIVE (#2, #52)"`

### Task 2: Quyền assignee phải còn là thành viên project (#17)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/service/TaskService.java` (`updateTask` ~274, `updateTaskStatus` ~351, `createSubtask` ~621, `updateSubtask` ~676, `deleteSubtask` ~731)
- Modify: `tntask-backend/src/test/java/com/tntask/modules/task/service/TaskServiceTest.java`

**Interfaces:**
- Cả 5 hàm gọi `projectSecurityService.requireProjectMember(project, currentUserId)` ngay sau `checkProjectActive(project)`, trước khi tính `isPM` / `isAssignee`. Dòng `task_assignee` hoặc `subtask.assignee` còn sót (task `DONE`) không còn mở quyền cho người đã bị loại.

- [ ] **Step 1: Viết test thất bại** (dòng assignee tồn tại, `requireProjectMember` ném FORBIDDEN):
  - `updateTask_RemovedAssignee_Forbidden`
  - `updateTaskStatus_RemovedAssigneeOnDoneTask_Forbidden`: task `DONE`, request `TODO`; `verify(taskRepository, never()).save(any())`.
  - `createSubtask_RemovedAssignee_Forbidden`
  - `updateSubtask_RemovedSubtaskAssignee_Forbidden`
  - `deleteSubtask_RemovedAssignee_Forbidden`: `verify(subtaskRepository, never()).delete(any())`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=TaskServiceTest`. Kỳ vọng: 5 test mới FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(task): assignee đã bị loại khỏi project không còn sửa được task/subtask (#17)"`

### Task 3: Người được mời, người tham gia và người tổ chức họp phải là thành viên project (#37)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/meeting/service/MeetingServiceImpl.java` (`createMeeting`, `updateMeeting`, `joinMeeting`, `requireOrganizerOrManager`)
- Modify: `tntask-backend/src/test/java/com/tntask/modules/meeting/service/MeetingServiceTest.java`

**Interfaces:**
- Private mới: `private void requireInviteesInProject(Project project, Collection<UUID> userIds)`: với mỗi id, nếu `projectSecurityService.getCurrentUserRole(project, id) == null` thì ném `AppException("Người được mời phải là thành viên của dự án", HttpStatus.BAD_REQUEST)`. `createMeeting` gọi trước khi lưu meeting (trước cả participant của organizer); `updateMeeting` gọi trước vòng lặp thêm participant. Id của người tạo vẫn bỏ qua như cũ.
- `joinMeeting`: gọi `projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId)` trước kiểm tra BR-MEET-01.
- `requireOrganizerOrManager`: `isOrganizer` chỉ tính khi người tổ chức còn `getCurrentUserRole(...) != null`.

- [ ] **Step 1: Viết test thất bại:**
  - `createMeeting_InviteeNotProjectMember_BadRequest`: `verify(meetingRepository, never()).save(any())` và không gọi `notificationService.createNotification`.
  - `createMeeting_InviteeIsWorkspaceOwner_Allowed`: `getCurrentUserRole` trả `PROJECT_MANAGER` cho owner → participant được lưu.
  - `updateMeeting_InviteeNotProjectMember_BadRequest`: không lưu participant mới.
  - `joinMeeting_InvitedButRemovedFromProject_Forbidden`: có dòng participant, `requireProjectMember` ném 403; không lưu participant/meeting.
  - `endMeeting_RemovedOrganizer_Forbidden`: organizer là user hiện tại, `getCurrentUserRole` trả `null`, `isWorkspaceOwner` false → 403.
- [ ] **Step 2: Chạy** `mvn test -Dtest=MeetingServiceTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(meeting): chỉ mời, cho tham gia và cho tổ chức với thành viên project còn hoạt động (#37)"`

### Task 4: Bộ quét hạn chót bỏ project không dùng được và assignee đã bị loại (#19)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/repository/TaskRepository.java` (`findTasksApproachingDeadline` ~143)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/scheduler/TaskDeadlineScheduler.java`
- Modify: `tntask-backend/src/test/java/com/tntask/modules/task/scheduler/TaskDeadlineSchedulerTest.java`

**Interfaces:**
- Query thêm: `AND EXISTS (SELECT 1 FROM Project p JOIN p.workspace w WHERE p.id = t.projectId AND p.deletedAt IS NULL AND w.deletedAt IS NULL AND p.status = ...ProjectStatus.ACTIVE AND p.suspendedAt IS NULL AND w.suspendedAt IS NULL)`.
- Scheduler inject `ProjectSecurityService`; thay `projectRepository.findById(...)` bằng `projectRepository.findAccessibleById(...)`, rỗng thì bỏ qua task. Với mỗi assignee, nếu `projectSecurityService.getCurrentUserRole(project, user.getId()) == null` thì bỏ qua (không thông báo, không email).

- [ ] **Step 1: Viết test thất bại:**
  - `scan_AssigneeNoLongerMember_NotReminded`: `getCurrentUserRole` trả `null` → không gọi `notificationService.createNotification` lẫn `emailService.sendTaskDeadlineReminderEmail`.
  - `scan_ProjectInaccessible_Skipped`: `findAccessibleById` rỗng → không thông báo.
  - `scan_WorkspaceOwnerAssignee_Reminded`: `getCurrentUserRole` trả `PROJECT_MANAGER` → có thông báo.
  - Đổi stub `projectRepository.findById` đang có sang `findAccessibleById`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=TaskDeadlineSchedulerTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS. `mvn spring-boot:run` khởi động được (Hibernate kiểm JPQL mới).
- [ ] **Step 5: Commit** `git commit -m "fix(task): nhắc hạn chót bỏ qua project đã xóa/lưu trữ/tạm khóa và assignee đã bị loại (#19)"`

### Task 5: Đóng phiên WebSocket khi bị loại (#50)

**Files:**
- Create: `tntask-backend/src/main/java/com/tntask/config/WebSocketSessionRegistry.java`
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketConfig.java` (`configureWebSocketTransport`)
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketAuthInterceptor.java` (`handleSubscribe`; các `validate*Access` trả về `Project`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/workspace/service/WorkspaceMemberService.java` (`removeMember`, `leaveWorkspace`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/service/ProjectService.java` (`removeMember`)
- Create: `tntask-backend/src/test/java/com/tntask/config/WebSocketSessionRegistryTest.java`
- Create: `tntask-backend/src/test/java/com/tntask/modules/project/service/ProjectServiceTest.java`
- Modify: `tntask-backend/src/test/java/com/tntask/config/WebSocketAuthInterceptorTest.java`, `.../modules/workspace/service/WorkspaceMemberServiceTest.java`
- Modify: `tntask-frontend/src/shared/lib/websocket-client.ts` (`onStompError`)

**Interfaces:**
- `@Component WebSocketSessionRegistry`, trạng thái trong bộ nhớ (một instance, không dùng Redis):
  - `void register(WebSocketSession session)`, `void unregister(String sessionId)` (xóa cả session lẫn subscription).
  - `void recordSubscription(String sessionId, UUID userId, UUID projectId, UUID workspaceId)`: lưu theo `(sessionId, projectId)`, kèm `workspaceId`. Không theo dõi UNSUBSCRIBE (đóng thừa vô hại vì client kết nối lại).
  - `void closeUserProjectSessions(UUID userId, UUID projectId)` và `void closeUserWorkspaceSessions(UUID userId, UUID workspaceId)`: đóng mọi session của `userId` có subscription khớp, bằng `CloseStatus.POLICY_VIOLATION`; `IOException` chỉ log. Nếu `TransactionSynchronizationManager.isSynchronizationActive()` thì đăng ký chạy ở `afterCommit`, ngược lại chạy ngay.
- `WebSocketConfig.configureWebSocketTransport`: `addDecoratorFactory` bọc handler bằng `WebSocketHandlerDecorator`, gọi `register` ở `afterConnectionEstablished` và `unregister` ở `afterConnectionClosed`. `session.getId()` trùng `simpSessionId` của STOMP.
- `WebSocketAuthInterceptor.handleSubscribe`: kiểm tra quyền topic project/task/thread/Kanban thành công thì gọi `recordSubscription(accessor.getSessionId(), currentUserId, project.getId(), project.getWorkspace().getId())`. Topic thông báo cá nhân không ghi.
- `WorkspaceMemberService.removeMember` / `leaveWorkspace` gọi `closeUserWorkspaceSessions(userId, workspaceId)`; `ProjectService.removeMember` gọi `closeUserProjectSessions(removedUserId, projectId)`.
- Frontend `onStompError`: tắt auto-reconnect của lần kết nối này (`deactivate` client, không đặt `isExplicitlyClosed`), giữ status `ERROR`, để `useWebSocket` kết nối lại ở lần mount sau.

- [ ] **Step 1: Viết test thất bại:**
  - `WebSocketSessionRegistryTest` (mock `WebSocketSession`, `getId()` trả "s1"/"s2"/"s3"):
    - `closeUserProjectSessions_ClosesOnlyMatchingSessions`: s1 (user A, project P), s2 (user A, project Q), s3 (user B, project P) → chỉ s1 bị `close(CloseStatus.POLICY_VIOLATION)`.
    - `closeUserWorkspaceSessions_ClosesSessionsOfAnyProjectInWorkspace`: P, Q cùng workspace W → s1, s2 bị đóng, s3 không.
    - `close_InsideTransaction_DefersUntilAfterCommit`: `TransactionSynchronizationManager.initSynchronization()`; gọi close → `verify(s1, never()).close(any())`; chạy `afterCommit()` của các synchronization đã đăng ký → đã đóng; `clearSynchronization()` trong `finally`.
    - `unregister_RemovesSubscriptions`: sau `unregister("s1")`, close không gọi tới s1.
  - `WebSocketAuthInterceptorTest`: `testSubscribe_ProjectTopic_RecordsSubscription`, `testSubscribe_ForbiddenTopic_DoesNotRecord`, `testSubscribe_NotificationTopic_DoesNotRecord`.
  - `WorkspaceMemberServiceTest`: `removeMember_ClosesUserWorkspaceSessions`, `leaveWorkspace_ClosesUserWorkspaceSessions`.
  - `ProjectServiceTest`: `removeMember_ClosesUserProjectSessions`, `removeMember_LastManager_DoesNotCloseSessions`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=WebSocketSessionRegistryTest+WebSocketAuthInterceptorTest+WorkspaceMemberServiceTest+ProjectServiceTest`. Kỳ vọng: lỗi biên dịch hoặc FAIL.
- [ ] **Step 3: Cài đặt** backend theo Interfaces.
- [ ] **Step 4: Sửa `websocket-client.ts`**, chạy `npm run build` trong `tntask-frontend/`. Kỳ vọng: build thành công.
- [ ] **Step 5: Chạy** `mvn test`. Kỳ vọng: PASS. Kiểm tra tay với 2 trình duyệt: B mở chat project; A (OWNER) loại B khỏi project → B mất kết nối, kết nối lại, SUBSCRIBE bị từ chối, Console không lặp reconnect mỗi 5 giây; tin chat mới không tới B.
- [ ] **Step 6: Commit** `git commit -m "fix(websocket): đóng phiên WebSocket của người bị loại khỏi project/workspace (#50)"`

### Task 6: Đóng phiên 3

- [ ] **Step 1:** Chạy `mvn test` và `npm run build`. Kỳ vọng: cả hai thành công.
- [ ] **Step 2:** `KNOWN_BUGS.md`: chuyển #2, #17, #19, #37, #52 xuống "Đã sửa" (ngày, nhánh `fix/membership`). #50 sửa một phần: giữ dòng, chỉ còn trường hợp project bị xóa/tạm khóa khi đang mở subscription (thêm #50 vào cột "Lỗi" của Phiên 4). Cập nhật "Nhóm lỗi cùng gốc" (bỏ nhóm #2; nhóm "chỉ dựa vào dòng liên kết" còn #30, #46).
- [ ] **Step 3:** Cập nhật `CLAUDE.md`:
  - `workspace`: remove/leave đặt mọi `project_member` thành `REMOVED`, chấp nhận lời mời không khôi phục, `changeMemberRole` chỉ cho dòng ACTIVE, đóng phiên WebSocket; `Phụ thuộc:` thêm `ProjectMemberRepository.removeAllActiveByUserIdAndWorkspaceId`, `WebSocketSessionRegistry.closeUserWorkspaceSessions`.
  - `project`: `Được dùng bởi:` thêm workspace (`removeAllActiveByUserIdAndWorkspaceId`), task scheduler đổi sang `findAccessibleById` + `getCurrentUserRole`; `Phụ thuộc:` thêm `WebSocketSessionRegistry.closeUserProjectSessions`.
  - `task`: assignee phải là thành viên ACTIVE; mục Deadline scheduler mô tả bộ lọc mới; sửa `Phụ thuộc:` của scheduler.
  - `meeting`: bảng quyền (invitee/join/organizer phải là thành viên).
  - `chat`: mục realtime ghi phiên bị đóng khi mất quyền.
- [ ] **Step 4:** Đánh dấu ✅ Phiên 3 kèm ngày. Commit `git commit -m "docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên loại thành viên"`. Gộp các commit của `fix/membership` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 4: Tạm khóa và lưu trữ

> Nhánh `fix/suspension` tách từ `bonus/cleanupprj` (đã có Phiên 1–3). Không có migration. Gồm cả phần meeting của #38 (tạm khóa/`ARCHIVED`).

**Quyết định của phiên (cần người dùng duyệt):**
- **Tạm khóa = chỉ đọc**, giống `ARCHIVED` nhưng chặn cả lưu trữ/khôi phục/xóa. SRS không đặc tả tạm khóa (chỉ có V6 cho admin), nên giữ hành vi hiện có của Task/Sprint: mọi thao tác **đọc** vẫn được (kể cả activitylog, dashboard, notification, SUBSCRIBE WebSocket). Chỉ thao tác **ghi** bị chặn.
- **#50: tạm khóa không đóng phiên WebSocket.** Vì đọc và SUBSCRIBE vẫn được, đóng phiên chỉ khiến client kết nối lại và nghe lại ngay; còn mọi đường phát sự kiện (chat, task, meeting, AI) đều là thao tác ghi đã bị chặn. Chỉ **xóa** project/workspace mới đóng phiên (của mọi user), vì SUBSCRIBE lại sẽ bị từ chối.
- **#57(c): SUBSCRIBE bị từ chối thì bỏ frame âm thầm** (`preSend` trả `null`, log warn) thay vì ném lỗi. Không có frame `ERROR` nên kết nối không bị đóng, các topic khác (thông báo) vẫn chạy, và không còn vòng reconnect. CONNECT sai token vẫn ném lỗi như cũ.

## Review Focus

- **Dọn dẹp khi bị lưu trữ:** họp đang `IN_PROGRESS` lúc project bị lưu trữ phải vẫn kết thúc/hủy được, nên `endMeeting` / `cancelMeeting` chỉ gọi `requireNotSuspended`, không gọi `requireWritable`. Test: `endMeeting_ArchivedProject_Allowed` (Task 3).
- **Khôi phục project đã lưu trữ:** `unarchiveProject` chạy trên project `ARCHIVED`, nên không được gọi `requireWritable`. Test: `unarchiveProject_ArchivedProject_Allowed`, `unarchiveProject_Suspended_Forbidden` (Task 2).
- **Thứ tự kiểm tra:** ở các chỗ gọi mới (Project, Chat, AI, Meeting), kiểm tra tạm khóa/lưu trữ đặt **sau** kiểm tra quyền, để người ngoài không đọc được lý do tạm khóa. Task/Sprint chỉ đổi tên hàm, giữ nguyên vị trí.
- **Chen ngang giữa kiểm quyền và ghi subscription (#57b):** ghi subscription **trước**, kiểm quyền **sau**, lỗi thì gỡ. Vì lệnh đóng chạy ở `afterCommit`, hoặc lệnh đóng thấy subscription, hoặc kiểm quyền thấy dữ liệu đã commit. Test: `testSubscribe_PermissionDenied_RemovesRecordedSubscription` (Task 4).
- **Entry rác:** SUBSCRIBE tới sau khi phiên đã `unregister` không được để lại subscription. Test: `recordSubscription_UnknownSession_Ignored` (Task 4).

---

### Task 1: `requireWritable` dùng chung, thay `checkProjectActive` của Task/Sprint (#8)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/service/ProjectSecurityService.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/service/TaskService.java` (10 chỗ gọi `checkProjectActive`, xóa hàm private ~808)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/sprint/service/SprintService.java` (8 chỗ gọi, xóa hàm private ~429)
- Modify: `tntask-backend/src/test/java/com/tntask/modules/project/service/ProjectSecurityServiceTest.java`, `.../task/service/TaskServiceTest.java`, `.../sprint/service/SprintServiceTest.java`

**Interfaces (Produces trên `ProjectSecurityService`):**
- `void requireWorkspaceNotSuspended(Workspace workspace)`: `workspace.isSuspended()` → `AppException("Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: " + (lý do, hoặc "Vi phạm quy định" nếu null), FORBIDDEN)` (giữ đúng câu hiện có).
- `void requireNotSuspended(Project project)`: project tạm khóa → `"Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: " + (lý do, hoặc "Vi phạm quy định")`, 403; rồi gọi `requireWorkspaceNotSuspended(project.getWorkspace())` nếu workspace khác null.
- `void requireWritable(Project project)`: `requireNotSuspended(project)`, rồi `ARCHIVED` → `AppException("Không thể thao tác trên Dự án đã lưu trữ (Archived)", BAD_REQUEST)`.
- Task/Sprint: thay `checkProjectActive(x)` bằng `projectSecurityService.requireWritable(x)`, xóa hàm private.

- [ ] **Step 1: Viết test thất bại**
  - `ProjectSecurityServiceTest`: `requireWritable_SuspendedProject_Forbidden` (message chứa lý do), `requireWritable_SuspendedWorkspace_Forbidden`, `requireWritable_Archived_BadRequest`, `requireWritable_Active_Passes`, `requireNotSuspended_Archived_Passes`, `requireNotSuspended_NullReason_UsesDefault` (message kết thúc bằng "Vi phạm quy định").
  - `TaskServiceTest`: `updateTaskStatus_NotWritable_RejectedBeforeSave`: `doThrow(new AppException("x", FORBIDDEN)).when(projectSecurityService).requireWritable(project)` → ném, `verify(taskRepository, never()).save(any())`.
  - `SprintServiceTest`: `startSprint_NotWritable_RejectedBeforeSave` (cùng mẫu, `verify(sprintRepository, never()).save(any())`).
- [ ] **Step 2: Chạy** `mvn test -Dtest=ProjectSecurityServiceTest+TaskServiceTest+SprintServiceTest`. Kỳ vọng: lỗi biên dịch.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "refactor(project): gom kiểm tra tạm khóa/lưu trữ vào ProjectSecurityService.requireWritable (#8)"`

### Task 2: Chặn ghi ở Project, Chat, AI khi tạm khóa/lưu trữ (#8)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/service/ProjectService.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/service/ChatServiceImpl.java` (`sendMessage`, `uploadChatAttachment`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java` (`extractActionItemsFromMessage`, `extractSignalsFromMeeting`, `convertSuggestionToTask`, `rejectSuggestion`)
- Modify: `.../project/service/ProjectServiceTest.java`, `.../chat/service/ChatServiceTest.java`, `.../ai/extraction/service/AiExtractionServiceTest.java`

**Interfaces (Consumes Task 1):**

| Hàm | Gọi | Vị trí |
|---|---|---|
| `ProjectService.createProject` | `requireWorkspaceNotSuspended(workspace)` | ngay sau khi tải workspace |
| `updateProject`, `addMember`, `updateMemberRole` | `requireWritable(project)` | sau `requireProjectManager` |
| `archiveProject`, `unarchiveProject`, `deleteProject`, `removeMember` | `requireNotSuspended(project)` | sau `requireProjectManager` |
| `ChatServiceImpl.sendMessage`, `uploadChatAttachment` | `requireWritable(project)` | sau `requireProjectMember`, trước khi lưu/tải tệp lên |
| `AiExtractionServiceImpl.extractActionItemsFromMessage`, `extractSignalsFromMeeting` | `requireWritable(project)` | sau `requireProjectMember`, trước khi gọi Gemini |
| `convertSuggestionToTask`, `rejectSuggestion` | `requireWritable(project)` | sau `requireReviewPermission` |

`removeMember` dùng `requireNotSuspended` để PM vẫn gỡ được người khỏi project đã lưu trữ.

- [ ] **Step 1: Viết test thất bại** (stub `doThrow(...).when(projectSecurityService).requireWritable/requireNotSuspended/requireWorkspaceNotSuspended(...)`):
  - `ProjectServiceTest`: `createProject_WorkspaceSuspended_Forbidden` (`verify(projectRepository, never()).save(any())`), `updateProject_NotWritable_Rejected`, `addMember_NotWritable_Rejected`, `unarchiveProject_ArchivedProject_Allowed` (project `ARCHIVED`, không stub ném → status thành `ACTIVE`, `verify(projectSecurityService, never()).requireWritable(any())`), `unarchiveProject_Suspended_Forbidden`, `deleteProject_Suspended_Forbidden` (`deletedAt` vẫn null).
  - `ChatServiceTest`: `sendMessage_NotWritable_Rejected` (`verify(chatMessageRepository, never()).save(any())`, không `convertAndSend`), `uploadChatAttachment_NotWritable_Rejected` (không tải tệp lên/lưu tệp).
  - `AiExtractionServiceTest`: `extractActionItemsFromMessage_NotWritable_Rejected` (`verify(geminiAiClient, never()).generate(any())`, không lưu suggestion), `extractSignalsFromMeeting_NotWritable_Rejected`, `rejectSuggestion_NotWritable_Rejected` (status vẫn `PENDING`), `convertSuggestionToTask_NotWritable_Rejected` (`verify(taskService, never()).createTask(...)`).
- [ ] **Step 2: Chạy** `mvn test -Dtest=ProjectServiceTest+ChatServiceTest+AiExtractionServiceTest`. Kỳ vọng: các test mới FAIL.
- [ ] **Step 3: Cài đặt** theo bảng.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(project,chat,ai): chặn thao tác ghi khi dự án/workspace bị tạm khóa hoặc lưu trữ (#8)"`

### Task 3: Meeting và hiển thị trạng thái tạm khóa (#8, #38)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/meeting/service/MeetingServiceImpl.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/dto/ProjectDetailResponse.java`, `ProjectService.toDetailResponse`
- Modify: `tntask-backend/src/test/java/com/tntask/modules/meeting/service/MeetingServiceTest.java`, `.../project/service/ProjectServiceTest.java`
- Modify: `tntask-frontend/src/features/project/types/index.ts`, `tntask-frontend/src/features/project/components/ProjectDetailPage.tsx`, `tntask-frontend/src/i18n/locales/{vi,en}/project.json`

**Interfaces:**
- Meeting: `createMeeting`, `updateMeeting`, `joinMeeting`, `submitTranscript` gọi `requireWritable(project)`; `endMeeting`, `cancelMeeting` gọi `requireNotSuspended(project)`. Đặt sau kiểm tra quyền (`requireProjectMember` / `requireOrganizerOrManager`).
- `ProjectDetailResponse` thêm 2 trường cuối: `boolean suspended` (project **hoặc** workspace bị tạm khóa) và `String suspensionReason` (lý do của project nếu project bị khóa, ngược lại của workspace; null nếu không khóa).
- Frontend: `ProjectDetail` thêm `suspended?: boolean; suspensionReason?: string | null`. `ProjectDetailPage`: `const isReadOnly = isArchived || !!project.suspended`; truyền `isReadOnly` vào 3 prop `isArchived` của view con (~487, ~498, ~509). Khi `suspended`, hiện banner trên đầu trang với `t('project:suspension.banner', 'Dự án đang bị Quản trị viên hệ thống tạm đình chỉ. Bạn chỉ có thể xem dữ liệu.')` và `t('project:suspension.reason', 'Lý do: {{reason}}', { reason })` khi có lý do. Key có ở cả `vi/` và `en/`.

- [ ] **Step 1: Viết test thất bại:**
  - `MeetingServiceTest`: `createMeeting_NotWritable_Rejected` (`verify(meetingRepository, never()).save(any())`), `joinMeeting_NotWritable_Rejected`, `submitTranscript_NotWritable_Rejected`, `endMeeting_ArchivedProject_Allowed` (`verify(projectSecurityService, never()).requireWritable(any())`, meeting thành `ENDED`), `endMeeting_Suspended_Forbidden`.
  - `ProjectServiceTest`: `getProjectDetail_WorkspaceSuspended_ReturnsSuspendedWithWorkspaceReason`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=MeetingServiceTest+ProjectServiceTest`. Kỳ vọng: FAIL / lỗi biên dịch.
- [ ] **Step 3: Cài đặt** backend theo Interfaces.
- [ ] **Step 4: Sửa frontend**, chạy `npm run build` trong `tntask-frontend/`. Kỳ vọng: build thành công.
- [ ] **Step 5: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 6: Commit** `git commit -m "fix(meeting,project): chặn ghi meeting khi tạm khóa/lưu trữ, hiển thị banner tạm khóa (#8, #38)"`

### Task 4: Registry theo subscription id, bỏ SUBSCRIBE bị từ chối âm thầm (#57)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketSessionRegistry.java`
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketAuthInterceptor.java`
- Modify: `tntask-backend/src/test/java/com/tntask/config/WebSocketSessionRegistryTest.java`, `.../config/WebSocketAuthInterceptorTest.java`
- Modify: `tntask-frontend/src/shared/lib/websocket-client.ts` (chỉ comment của `onStompError`: ERROR giờ chỉ còn từ CONNECT)

**Interfaces:**
- Registry lưu `Map<String sessionId, SessionSubscriptions(UUID userId, Map<String subscriptionId, ProjectRef(UUID projectId, UUID workspaceId)>)>`; `workspaceId` được null (bỏ mẹo giữ chỗ bằng `projectId`).
- `void recordSubscription(String sessionId, String subscriptionId, UUID userId, UUID projectId, UUID workspaceId)` (thêm tham số `subscriptionId`): chỉ ghi khi phiên đã `register`; ghi bên trong `sessions.computeIfPresent(sessionId, ...)` để không chen với `unregister`.
- `void removeSubscription(String sessionId, String subscriptionId)`: gỡ một subscription; phiên hết subscription thì xóa entry.
- `closeUserProjectSessions` / `closeUserWorkspaceSessions` giữ chữ ký, so khớp trên các `ProjectRef` còn lại.
- `WebSocketAuthInterceptor.preSend`: `UNSUBSCRIBE` → `removeSubscription(accessor.getSessionId(), accessor.getSubscriptionId())`. `handleSubscribe` trả `boolean` (cho qua hay không); `preSend` trả `null` khi không cho qua.
- `handleSubscribe` cho topic project/task/thread/Kanban: (1) tra project (`getAccessibleProject`, task/message như cũ); (2) `recordSubscription(...)`; (3) `requireProjectMember`. Bước 1 hoặc 3 ném `AppException` → `removeSubscription` (nếu đã ghi), `log.warn`, trả `false`. Topic thông báo của người khác và topic lạ cũng trả `false` thay vì ném. `extractUserId` vẫn ném 401.

- [ ] **Step 1: Viết test thất bại:**
  - `WebSocketSessionRegistryTest` (cập nhật các test cũ sang chữ ký mới, `register` session trước khi ghi):
    - `removeSubscription_ThenClose_DoesNotCloseSession`: s1 nghe P qua sub "sub-0", gỡ "sub-0" → `closeUserProjectSessions(A, P)` không đóng s1.
    - `removeSubscription_OtherSubStillMatches_Closes`: s1 nghe P qua "sub-0" và "sub-1", gỡ "sub-0" → vẫn đóng.
    - `recordSubscription_UnknownSession_Ignored`: chưa `register` (hoặc đã `unregister`) → close không gọi tới session đó, và `register` lại cùng id sau đó không mang subscription cũ.
    - `closeUserWorkspaceSessions_NullWorkspaceId_NotMatched`.
  - `WebSocketAuthInterceptorTest`: đổi các `assertThrows` của SUBSCRIBE bị từ chối (topic người khác, topic lạ, không phải thành viên, project/task/message không tồn tại) sang `assertNull(interceptor.preSend(...))`; thêm:
    - `testSubscribe_PermissionDenied_RemovesRecordedSubscription`: `InOrder` → `recordSubscription(...)` rồi `requireProjectMember` ném → `removeSubscription("sess-1", "sub-0")`.
    - `testSubscribe_ProjectNotFound_DoesNotRecord`.
    - `testUnsubscribe_RemovesSubscription`.
    - Test CONNECT sai token vẫn `assertThrows`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=WebSocketSessionRegistryTest+WebSocketAuthInterceptorTest`. Kỳ vọng: lỗi biên dịch / FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces; sửa comment `onStompError` và chạy `npm run build`.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS. Kiểm tra tay: B mở chat project P rồi sang trang khác (UNSUBSCRIBE); A loại B khỏi P → kết nối của B **không** bị ngắt. B (không phải thành viên) mở URL project Q → Console không có frame `ERROR`, thông báo vẫn tới.
- [ ] **Step 5: Commit** `git commit -m "fix(websocket): theo dõi UNSUBSCRIBE, ghi subscription trước khi kiểm quyền, bỏ SUBSCRIBE bị từ chối không đóng kết nối (#57)"`

### Task 5: Đóng phiên WebSocket khi xóa project/workspace (#50)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketSessionRegistry.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/project/service/ProjectService.java` (`deleteProject`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/workspace/service/WorkspaceService.java` (`deleteWorkspace`)
- Modify: `.../config/WebSocketSessionRegistryTest.java`, `.../project/service/ProjectServiceTest.java`, `.../workspace/service/WorkspaceServiceTest.java` (thêm `@Mock WebSocketSessionRegistry`)

**Interfaces (Consumes Task 4):**
- `void closeProjectSessions(UUID projectId)` và `void closeWorkspaceSessions(UUID workspaceId)`: đóng phiên của **mọi** user có subscription khớp, cùng cơ chế `afterCommit` với hàm theo user (gom về một `closeAfterCommit(Predicate<SessionSubscriptions>)`).
- `deleteProject` gọi `closeProjectSessions(projectId)` sau khi lưu `deletedAt`; `deleteWorkspace` gọi `closeWorkspaceSessions(workspaceId)`.

- [ ] **Step 1: Viết test thất bại:**
  - `WebSocketSessionRegistryTest`: `closeProjectSessions_ClosesAllUsersOfProject` (s1 A/P, s3 B/P đóng; s2 A/Q không), `closeWorkspaceSessions_ClosesAllUsersOfWorkspace`, `closeProjectSessions_InsideTransaction_DefersUntilAfterCommit`.
  - `ProjectServiceTest`: `deleteProject_ClosesProjectSessions`, `deleteProject_Suspended_DoesNotCloseSessions`.
  - `WorkspaceServiceTest`: `deleteWorkspace_ClosesWorkspaceSessions`, `deleteWorkspace_NotOwner_DoesNotCloseSessions`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=WebSocketSessionRegistryTest+ProjectServiceTest+WorkspaceServiceTest`. Kỳ vọng: lỗi biên dịch.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS. Kiểm tra tay: B mở chat project P; A xóa P → B mất kết nối, kết nối lại, SUBSCRIBE P bị bỏ (Task 4), thông báo vẫn tới.
- [ ] **Step 5: Commit** `git commit -m "fix(websocket): xóa project/workspace thì đóng phiên WebSocket đang nghe (#50)"`

### Task 6: Đóng phiên 4

- [ ] **Step 1:** Chạy `mvn test` và `npm run build`. Kỳ vọng: cả hai thành công.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/suspension` so với `bonus/cleanupprj`; sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #8, #38, #50, #57 xuống "Đã sửa" (ngày, nhánh `fix/suspension`); ghi rõ quyết định "tạm khóa = chỉ đọc, không đóng phiên WebSocket". Cập nhật "Nhóm lỗi cùng gốc" (bỏ nhóm tạm khóa; nhóm WebSocket chỉ còn #46).
- [ ] **Step 4:** Cập nhật `CLAUDE.md`:
  - `project`: `ProjectSecurityService.requireWritable / requireNotSuspended / requireWorkspaceNotSuspended`, bảng chặn ở `ProjectService`, `ProjectDetailResponse.suspended/suspensionReason`, banner; `Được dùng bởi:` thêm task, sprint, chat, ai, meeting; `Phụ thuộc:` thêm `WebSocketSessionRegistry.closeProjectSessions`.
  - `task`, `sprint`: "Every write calls `requireWritable`" thay cho `checkProjectActive`; sửa `Phụ thuộc:`.
  - `chat`, `ai`, `meeting`: thao tác nào bị chặn khi tạm khóa/lưu trữ; `Phụ thuộc:` thêm hàm mới. `chat`: SUBSCRIBE bị từ chối giờ bị bỏ âm thầm, không còn frame `ERROR`.
  - `workspace`: `deleteWorkspace` đóng phiên WebSocket; `Phụ thuộc:` thêm `WebSocketSessionRegistry.closeWorkspaceSessions`.
  - `admin`: tạm khóa = chỉ đọc, không đóng phiên WebSocket.
- [ ] **Step 5:** Đánh dấu ✅ Phiên 4 kèm ngày. Commit `git commit -m "docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên tạm khóa"`. Gộp các commit của `fix/suspension` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 5: Quy tắc Sprint và Task

> Nhánh `fix/task-rules` tách từ `bonus/cleanupprj` (đã có Phiên 1–4). Migration `V8__sprint_one_active_per_project.sql`. Phần N+1 của #24 thuộc Phiên 9. Phần đầu của #21 (subtask của task đã xóa) đã sửa ở Phiên 2 (`getValidSubtask`), phiên này chỉ làm phần WebSocket.

**Quyết định của phiên (cần người dùng duyệt):**
- **Máy trạng thái task (#24).** Ảnh sơ đồ SRS 3.5.4 không đọc được, chỉ có ghi chú "Blocked phát sinh từ To Do/In Progress, quay lại In Progress". Đề xuất (giữ nguyên trạng thái = không đổi, vẫn cho phép):

  | Từ | Được chuyển sang |
  |---|---|
  | `TODO` | `IN_PROGRESS`, `BLOCKED` |
  | `IN_PROGRESS` | `TODO`, `REVIEW`, `BLOCKED` |
  | `REVIEW` | `IN_PROGRESS`, `DONE` |
  | `DONE` | `IN_PROGRESS` (mở lại) |
  | `BLOCKED` | `IN_PROGRESS` |

  Không có `IN_PROGRESS → DONE` (phải qua Review) và `TODO → DONE`. Kanban kéo sai cột thì backend trả 400 và thẻ quay về chỗ cũ (rollback đã có).
- **Đổi sprint của task chỉ qua `TaskService`.** `assign/remove task ↔ sprint` của `SprintService` gọi `TaskService.moveTaskToSprint`; quick-create gọi `TaskService.createTask`. Hai query `TaskRepository.assignTaskToSprint / removeTaskFromSprint` bị xóa. Không được chuyển task **ra khỏi** Sprint `COMPLETED` (giữ số liệu tiến độ đã chốt).
- **Quick-create theo đúng `createTask`:** bỏ trường `status` (luôn `TODO`); assignee không còn là thành viên thì trả 400 thay vì bỏ qua âm thầm.
- **Xóa Sprint chỉ khi `PLANNED`** (SRS 3.4.3), thay cho "không xóa khi `ACTIVE`".
- Log của các thao tác mới (đổi sprint, thêm/bỏ phụ thuộc) dùng `ActivityAction.TASK_UPDATED` với `detail` mô tả, không thêm action mới (khỏi sửa i18n activitylog).

## Review Focus

- **Gửi lại đúng giá trị cũ:** non-PM lưu form chi tiết có `sprintId` trùng sprint hiện tại (hoặc PM lưu không đổi sprint của task `DONE` trong Sprint `COMPLETED`) không được bị 403/400. `applySprintChange` trả `false` sớm khi đích = hiện tại. Test: `updateTask_SameSprintOfCompletedSprint_Allowed` (Task 3).
- **Transaction sau vi phạm unique index (#13):** `saveAndFlush` ném `DataIntegrityViolationException` thì transaction đã bị đánh rollback-only; phải ném lại `AppException` (không nuốt lỗi rồi chạy tiếp), nếu không sẽ ra `UnexpectedRollbackException` 500. Test: `startSprint_ConcurrentActive_BadRequest` (Task 4).
- **Migration V8 trên DB đã có dữ liệu:** nếu có project có 2 Sprint `ACTIVE`, `CREATE UNIQUE INDEX` thất bại và app không khởi động. Seed V3 chỉ có 1. Kiểm tay: chạy `mvn spring-boot:run` trên DB dev sau khi thêm V8.
- **Assignee lịch sử của task `DONE` (#22):** id đã là assignee của task thì giữ nguyên mà **không** kiểm tra còn là thành viên. Test: `updateTaskAssignees_HistoricalAssigneeOnDoneTask_Kept` (Task 6).
- **DFS với dữ liệu cũ đã có vòng:** duyệt phải có tập `visited`, không lặp vô hạn. Test: `addDependency_ExistingCycleElsewhere_Terminates` (Task 5).

---

### Task 1: `TaskService.moveTaskToSprint`, gán/gỡ task khỏi Sprint qua TaskService (#12)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/service/TaskService.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/sprint/service/SprintService.java` (`assignTaskToSprint`, `removeTaskFromSprint`, thêm field `TaskService taskService`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/repository/TaskRepository.java` (xóa `assignTaskToSprint`, `removeTaskFromSprint`)
- Test: `.../task/service/TaskServiceTest.java`, `.../sprint/service/SprintServiceTest.java`

**Interfaces (Produces trên `TaskService`):**
- `private Sprint validateTargetSprint(UUID projectId, UUID sprintId)`: `sprintId == null` → `null`; `findByIdAndProjectId` rỗng → `AppException("Sprint không tồn tại trong dự án này", BAD_REQUEST)`; `COMPLETED` → `AppException("Không thể thêm công việc vào Sprint đã hoàn thành", BAD_REQUEST)`. `createTask` thay đoạn kiểm tra inline bằng hàm này.
- `private boolean applySprintChange(Task task, UUID targetSprintId)`: đích bằng `task.getSprintId()` → `false`. Sprint hiện tại (nếu có, `sprintRepository.findById`) là `COMPLETED` → `AppException("Không thể chuyển công việc ra khỏi Sprint đã hoàn thành", BAD_REQUEST)`. Rồi `validateTargetSprint(task.getProjectId(), targetSprintId)`, gán `sprintId`, trả `true`.
- `private void broadcastTaskUpdated(Task task, UUID actorId)`: gửi `TaskWebSocketEvent` `TASK_UPDATED` (đủ `projectId/taskId/sprintId/status/task=toTaskResponse(task)/updatedByUserId/timestamp`). `updateTask` dùng lại hàm này.
- `public TaskDetailResponse moveTaskToSprint(UUID taskId, UUID targetSprintId, UUID currentUserId)`: `getValidTask` (404 nếu đã xóa) → `getValidProject` → `requireWritable` → `requireProjectManager` → `applySprintChange`; nếu đổi: `save`, log `TASK_UPDATED` với detail `"Chuyển công việc vào Sprint: " + tên` hoặc `"Đưa công việc về Backlog"`, `broadcastTaskUpdated`. Trả `buildTaskDetailResponse`.
- `SprintService.assignTaskToSprint`: `getValidSprint` → `taskService.moveTaskToSprint(taskId, sprintId, currentUserId)` (kiểm tra cùng project nằm trong `validateTargetSprint`). `removeTaskFromSprint`: `getValidSprint` → `taskRepository.findByIdAndDeletedAtIsNull` (404 `"Công việc không tồn tại"`) → `sprintId` khác → giữ lỗi 400 `"Công việc không thuộc Sprint này"` → `moveTaskToSprint(taskId, null, currentUserId)`.

- [ ] **Step 1: Viết test thất bại**
  - `TaskServiceTest` (thêm `@Mock SprintRepository, ActivityLogService, SimpMessagingTemplate, TaskDependencyRepository, ProjectMemberRepository` khi cần): `moveTaskToSprint_CompletedTargetSprint_BadRequest`, `moveTaskToSprint_SprintOfOtherProject_BadRequest` (`findByIdAndProjectId` rỗng), `moveTaskToSprint_FromCompletedSprint_BadRequest`, `moveTaskToSprint_DeletedTask_NotFound`, `moveTaskToSprint_Success_LogsAndBroadcasts` (`verify(activityLogService).log(eq(userId), eq(projectId), eq(ActivityAction.TASK_UPDATED), eq("TASK"), eq(taskId), any(), any())`, `verify(messagingTemplate).convertAndSend(eq("/topic/projects/" + projectId + "/tasks"), any(TaskWebSocketEvent.class))`), `moveTaskToSprint_NonPm_Forbidden` (`requireProjectManager` ném → `never().save`).
  - `SprintServiceTest` (thêm `@Mock TaskService`): `assignTaskToSprint_DelegatesToTaskService`, `removeTaskFromSprint_TaskNotInSprint_BadRequest` (`verify(taskService, never()).moveTaskToSprint(any(), any(), any())`), `removeTaskFromSprint_DelegatesWithNullTarget`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=TaskServiceTest+SprintServiceTest`. Kỳ vọng: lỗi biên dịch (`moveTaskToSprint` chưa có).
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(sprint): gán/gỡ task khỏi Sprint qua TaskService, chặn Sprint đã hoàn thành, ghi log và đẩy WebSocket (#12)"`

### Task 2: Quick-create gọi `TaskService.createTask` (#9)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/sprint/service/SprintService.java` (`quickCreateTask`; xóa `resolveActiveProjectUser` và các field không còn dùng)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/sprint/dto/QuickCreateTaskRequest.java` (bỏ `status`)
- Modify: `tntask-frontend/src/features/sprint/types` (bỏ `status` khỏi `QuickCreateTaskPayload` nếu có)
- Test: `.../sprint/service/SprintServiceTest.java`

**Interfaces:**
- Consumes: `TaskService.createTask(UUID projectId, UUID currentUserId, CreateTaskRequest)` (có sẵn).
- `quickCreateTask(projectId, sprintId, currentUserId, request)`: dựng `CreateTaskRequest` (title, description, `sprintId` từ query, priority, deadline, label, assigneeIds) → `createTask` → `taskRepository.findById(detail.getId())` → `toTaskResponse` (vẫn trả `SprintTaskResponse`, frontend không đổi).

- [ ] **Step 1: Viết test thất bại** `SprintServiceTest`: `quickCreateTask_DelegatesToCreateTask` (`verify(taskService).createTask(eq(projectId), eq(userId), argThat(r -> sprintId.equals(r.getSprintId()) && "HIGH".equals(r.getPriority()) && "T".equals(r.getTitle())))`, kết quả có `id` của task), `quickCreateTask_CreateTaskRejects_Propagates` (`createTask` ném 400 → `never().save` trên `taskRepository`).
- [ ] **Step 2: Chạy** `mvn test -Dtest=SprintServiceTest`. Kỳ vọng: FAIL (`createTask` không được gọi).
- [ ] **Step 3: Cài đặt.**
- [ ] **Step 4: Chạy** `mvn test` và `npm run build`. Kỳ vọng: cả hai thành công.
- [ ] **Step 5: Commit** `git commit -m "fix(sprint): tạo nhanh task đi qua TaskService.createTask (#9)"`

### Task 3: `UpdateTaskRequest` dùng `JsonNullable` (#18)

**Files:**
- Modify: `tntask-backend/pom.xml` (thêm `org.openapitools:jackson-databind-nullable:0.2.6`)
- Create: `tntask-backend/src/main/java/com/tntask/config/JacksonConfig.java` (`@Bean JsonNullableModule jsonNullableModule()`; Spring Boot tự đăng ký `Module` bean vào `ObjectMapper`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/dto/UpdateTaskRequest.java`, `.../task/service/TaskService.java` (`updateTask`)
- Modify: `tntask-frontend/src/features/task/components/TaskDetailModal.tsx` (`handleSaveGeneral`), kiểu payload trong `features/task/types`
- Create: `tntask-backend/src/test/java/com/tntask/modules/task/dto/UpdateTaskRequestJsonTest.java`
- Test: `.../task/service/TaskServiceTest.java`

**Interfaces:**
- `UpdateTaskRequest`: `title`, `priority` giữ `String`. `description: JsonNullable<String>`, `deadline: JsonNullable<LocalDate>`, `label: JsonNullable<@Size(max = 100, message = "Nhãn tối đa 100 ký tự") String>`, `sprintId: JsonNullable<UUID>`, mỗi trường `@Builder.Default = JsonNullable.undefined()`.
- `updateTask`: trường `isPresent()` mới xử lý. `description`/`label`: `null` hoặc rỗng sau `trim` → `null`, ngược lại giá trị đã trim. `deadline`: gán thẳng (null = xóa). `sprintId`: nếu khác `task.getSprintId()` mà không phải PM → giữ 403 hiện có; rồi `applySprintChange(task, value)` (null = Backlog).
- Frontend: `description: editDescription.trim() || null`, `deadline: editDeadline || null`, `label: editLabel.trim() || null`; `sprintId` chỉ gửi khi `isPM` (như cũ).

- [ ] **Step 1: Viết test thất bại**
  - `UpdateTaskRequestJsonTest` (`new ObjectMapper().registerModule(new JsonNullableModule()).registerModule(new JavaTimeModule())`): `missingFields_AreUndefined` (`{}` → `sprintId.isPresent() == false`), `explicitNull_IsPresentNull` (`{"sprintId":null,"deadline":null}` → present, `get() == null`), `labelTooLong_ViolatesSize` (`Validation.buildDefaultValidatorFactory().getValidator()`, label 101 ký tự → 1 vi phạm).
  - `TaskServiceTest`: `updateTask_ExplicitNullSprint_MovesToBacklog`, `updateTask_ExplicitNullDeadlineAndLabel_Clears`, `updateTask_UndefinedFields_Unchanged`, `updateTask_MoveToCompletedSprint_BadRequest`, `updateTask_NonPmChangesSprint_Forbidden`, `updateTask_SameSprintOfCompletedSprint_Allowed` (Review Focus).
- [ ] **Step 2: Chạy** `mvn test -Dtest=UpdateTaskRequestJsonTest+TaskServiceTest`. Kỳ vọng: lỗi biên dịch.
- [ ] **Step 3: Cài đặt** backend theo Interfaces, rồi sửa `TaskDetailModal`.
- [ ] **Step 4: Chạy** `mvn test` và `npm run build`. Kỳ vọng: cả hai thành công. Kiểm tay: xóa deadline/nhãn và chuyển task về Backlog từ màn chi tiết, F5 thấy đã lưu.
- [ ] **Step 5: Commit** `git commit -m "fix(task): PUT /tasks/{id} phân biệt bỏ trống và xóa bằng JsonNullable (#18)"`

### Task 4: Xóa Sprint chỉ khi `PLANNED`, ràng buộc DB một Sprint `ACTIVE` (#11, #13)

**Files:**
- Create: `tntask-backend/src/main/resources/db/migration/V8__sprint_one_active_per_project.sql`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/sprint/service/SprintService.java` (`deleteSprint`, `startSprint`)
- Modify: `tntask-frontend/src/features/sprint/components/SprintCard.tsx` (và `SprintManagementView.tsx` nếu nút xóa ở đó): chỉ hiện nút xóa khi `status === 'PLANNED'`
- Test: `.../sprint/service/SprintServiceTest.java`

**Interfaces:**
- V8: `CREATE UNIQUE INDEX uq_sprint_one_active_per_project ON sprint (project_id) WHERE status = 'ACTIVE';`
- `deleteSprint`: `status != PLANNED` → `AppException("Chỉ có thể xóa Sprint chưa bắt đầu (PLANNED)", BAD_REQUEST)`, kiểm tra trước `moveAllTasksToBacklog`.
- `startSprint`: giữ kiểm tra `existsByProjectIdAndStatus`; lưu bằng `saveAndFlush`, bắt `DataIntegrityViolationException` → ném lại `AppException` cùng câu "Dự án đã có một Sprint đang diễn ra. ..." (400).

- [ ] **Step 1: Viết test thất bại** `deleteSprint_Completed_BadRequest` (`never().moveAllTasksToBacklog`, `never().delete`), `deleteSprint_Planned_MovesTasksAndDeletes`, `startSprint_ConcurrentActive_BadRequest` (`saveAndFlush` ném `DataIntegrityViolationException` → `AppException` 400).
- [ ] **Step 2: Chạy** `mvn test -Dtest=SprintServiceTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt** migration, service, nút xóa ở frontend.
- [ ] **Step 4: Chạy** `mvn test` và `npm run build`. Kỳ vọng: thành công. Kiểm tay: `mvn spring-boot:run` áp V8 không lỗi.
- [ ] **Step 5: Commit** `git commit -m "fix(sprint): chỉ xóa Sprint PLANNED, unique index cho Sprint ACTIVE (#11, #13)"`

### Task 5: Phát hiện vòng phụ thuộc bằng DFS, log/WebSocket cho dependency và subtask (#20, #21)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/repository/TaskDependencyRepository.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/service/TaskService.java` (`addDependency`, `removeDependency`, `createSubtask`, `updateSubtask`, `deleteSubtask`)
- Test: `.../task/service/TaskServiceTest.java`

**Interfaces:**
- `TaskDependencyRepository.findDependsOnTaskIdsByTaskId(UUID taskId): List<UUID>` — `SELECT d.id.dependsOnTaskId FROM TaskDependency d WHERE d.id.taskId = :taskId`.
- `private boolean wouldCreateCycle(UUID taskId, UUID dependsOnTaskId)`: DFS lặp (stack + `visited`) từ `dependsOnTaskId` theo cạnh "phụ thuộc vào"; gặp `taskId` → `true`. Thay kiểm tra cặp ngược trực tiếp. Lỗi: `AppException("Không thể thiết lập phụ thuộc vì sẽ tạo vòng lặp giữa các công việc", BAD_REQUEST)`.
- `addDependency`: đã tồn tại → `AppException("Quan hệ phụ thuộc này đã tồn tại", BAD_REQUEST)`. Sau khi lưu: log `TASK_UPDATED` detail `"Thêm phụ thuộc vào: " + dependsOnTask.getTitle()`, `broadcastTaskUpdated(task, currentUserId)`.
- `removeDependency`: không tồn tại → `AppException("Không tìm thấy quan hệ phụ thuộc", NOT_FOUND)`; xóa xong log `"Bỏ phụ thuộc vào: " + tiêu đề`, `broadcastTaskUpdated`.
- Subtask create/update/delete: sau log gọi `broadcastTaskUpdated(task, currentUserId)` (thẻ Kanban cập nhật "x/y subtask").

- [ ] **Step 1: Viết test thất bại** `addDependency_LongCycle_BadRequest` (A phụ thuộc C mới; C→B, B→A có sẵn), `addDependency_ExistingCycleElsewhere_Terminates` (B→C, C→B có sẵn, thêm A→B: không vòng tới A, lưu thành công), `addDependency_Duplicate_BadRequest`, `addDependency_Success_LogsAndBroadcasts`, `removeDependency_NotFound`, `createSubtask_BroadcastsTaskUpdated`, `deleteSubtask_BroadcastsTaskUpdated`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=TaskServiceTest`. Kỳ vọng: FAIL / lỗi biên dịch.
- [ ] **Step 3: Cài đặt.**
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(task): chặn vòng phụ thuộc nhiều bước, log và đẩy WebSocket cho dependency/subtask (#20, #21)"`

### Task 6: Cập nhật assignee theo chênh lệch (#22)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/service/TaskService.java` (`updateTaskAssignees`)
- Test: `.../task/service/TaskServiceTest.java`

**Interfaces:**
- Thuật toán: `current` = `findByTaskIdWithUser(taskId)` theo `userId`. Với mỗi id trong request: có trong `current` → giữ (không kiểm tra thành viên); không có → `resolveActiveProjectUser` (bỏ qua âm thầm nếu không còn là thành viên, như cũ); id resolve ra user đã có trong `current` → giữ. Thêm mới: `save` + thông báo `TASK_ASSIGNED` (trừ actor). Các `current` không được giữ → `deleteByTaskIdAndUserId`. Không còn `deleteByTaskId`. Vẫn xóa `needsReassignment`, log và broadcast như cũ.

- [ ] **Step 1: Viết test thất bại** `updateTaskAssignees_ExistingAssignee_NotRenotified` (`verify(notificationService, never()).createNotification(eq(existingId), any(), any(), any(), any(), any())`), `updateTaskAssignees_HistoricalAssigneeOnDoneTask_Kept` (`never().deleteByTaskIdAndUserId(taskId, historicalId)`), `updateTaskAssignees_OmittedAssignee_Removed`, `updateTaskAssignees_NewAssignee_SavedAndNotified`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=TaskServiceTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt.**
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(task): cập nhật assignee theo chênh lệch, không báo lại và giữ assignee lịch sử (#22)"`

### Task 7: Máy trạng thái task (#24, phần chuyển trạng thái)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/task/service/TaskService.java` (`updateTaskStatus`)
- Create: `tntask-frontend/src/shared/utils/taskStatusTransitions.ts`
- Modify: `tntask-frontend/src/features/task/components/TaskDetailModal.tsx` (vô hiệu nút trạng thái không hợp lệ)
- Test: `.../task/service/TaskServiceTest.java`

**Interfaces:**
- `private static final Map<String, Set<String>> ALLOWED_STATUS_TRANSITIONS` theo bảng ở "Quyết định của phiên". `updateTaskStatus`: sau `validateStatus`, nếu `target != current` và không nằm trong tập cho phép → `AppException("Không thể chuyển công việc từ trạng thái " + current + " sang " + target, BAD_REQUEST)`, trước `save`.
- Frontend: `export const ALLOWED_STATUS_TRANSITIONS: Record<TaskStatus, TaskStatus[]>` (cùng bảng) và `canTransition(from: TaskStatus, to: TaskStatus): boolean` (`from === to` → `true`). `TaskDetailModal` đặt `disabled` cho nút có `!canTransition(task.status, st.value)`.

- [ ] **Step 1: Viết test thất bại** `updateTaskStatus_TodoToDone_BadRequest` (`never().save`), `updateTaskStatus_BlockedToTodo_BadRequest`, `updateTaskStatus_TodoToBlocked_Allowed`, `updateTaskStatus_ReviewToDone_Allowed`, `updateTaskStatus_DoneToInProgress_Allowed`, `updateTaskStatus_SameStatus_Allowed`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=TaskServiceTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt** backend, rồi util và nút ở frontend.
- [ ] **Step 4: Chạy** `mvn test` và `npm run build`. Kỳ vọng: thành công. Kiểm tay: kéo thẻ `TODO` sang `DONE` trên Kanban → báo lỗi, thẻ về cột cũ.
- [ ] **Step 5: Commit** `git commit -m "fix(task): áp dụng máy trạng thái task theo SRS 3.5.4 (#24)"`

### Task 8: Đóng phiên 5

- [ ] **Step 1:** Chạy `mvn test` và `npm run build`. Kỳ vọng: cả hai thành công.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/task-rules` so với `bonus/cleanupprj`; sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #9, #11, #12, #13, #18, #20, #21, #22 xuống "Đã sửa" (ngày, nhánh `fix/task-rules`); #24 sửa mô tả tại chỗ, chỉ còn phần N+1 (Phiên 9). "Nhóm lỗi cùng gốc": bỏ nhóm "Ràng buộc sprint chỉ có trong `createTask`"; nhóm "Hợp đồng `null`" chỉ còn #42, #51 (ghi chú #51 có thể dùng lại `JsonNullable`).
- [ ] **Step 4:** Cập nhật `CLAUDE.md`:
  - `task`: Update (`JsonNullable`, `applySprintChange`), `moveTaskToSprint`, máy trạng thái, assignee theo chênh lệch, dependency DFS + log + WS, subtask đẩy `TASK_UPDATED`, mục Realtime "Sent from"; `Được dùng bởi:` thêm sprint: `TaskService.createTask / moveTaskToSprint`.
  - `sprint`: Lifecycle (xóa chỉ `PLANNED`, unique index V8), Quick-create gọi `createTask`, Side effects (gán/gỡ có log + WS qua TaskService); `Phụ thuộc:` thêm `TaskService.createTask / moveTaskToSprint`, bỏ `ProjectMemberRepository`, `UserRepository`, `TaskAssigneeRepository.save` nếu không còn dùng.
  - Root `CLAUDE.md`: migration hiện tới V8.
- [ ] **Step 5:** Đánh dấu ✅ Phiên 5 kèm ngày. Commit `git commit -m "docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên quy tắc Sprint và Task"`. Gộp các commit của `fix/task-rules` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 6: Quy tắc AI và Chat

> Nhánh `fix/ai-chat-rules` tách từ `bonus/cleanupprj` (đã có Phiên 1–5). Không có migration. Phần "chạy đồng bộ", chia chunk và N+1 của #34, phần nộp lại biên bản của #40 thuộc Phiên 9. `AiExtractionServiceImpl` có rất nhiều dòng trống; chỉ sửa đúng các hàm nêu dưới, không định dạng lại file.

**Quyết định của phiên (cần người dùng duyệt):**
- **BR-AI-02 áp dụng cho cả Chat (#27).** SRS: "Quyền xác nhận đề xuất AI là độc quyền của Project Manager". `requireReviewPermission` luôn gọi `requireProjectManager` (Workspace Owner vẫn được, như mọi chỗ khác). **Trích xuất** (bấm nút AI) vẫn cho mọi thành viên. Khi chỉ PM chuyển đổi được, nhánh lỗi 403 "chỉ Trưởng dự án mới phân công" của #27 không còn xảy ra.
- **Frontend biết ai được duyệt qua trường `canReview` trong `AiSuggestionResponse`** (backend tính một lần mỗi request), thay vì truyền `isPM` qua 6 component cha. `canReview = false` thì ẩn nút "Tạo Task"/"Bỏ qua" và hiện "Chờ Trưởng dự án duyệt".
- **Loại gợi ý được chuyển thành task (#28):** `ACTION_ITEM`, `REQUIREMENT`, `BLOCKER`, `DEPENDENCY`. `DECISION` và `RISK` là thông tin ghi nhận, chỉ xem hoặc từ chối được; chuyển đổi trả 400. Frontend không hiện nút "Tạo Task" cho hai loại này.
- **Trích xuất lại Meeting (#28):** không xóa gợi ý đã xử lý (khác `PENDING`), chỉ xóa gợi ý `PENDING` rồi chạy lại. Gợi ý mới trùng `(type, title)` (không phân biệt hoa thường) với một gợi ý đã xử lý thì bỏ, để gợi ý đã từ chối không quay lại hàng chờ (BR-AI-05). Bỏ nhánh "có `ACCEPTED` thì trả danh sách cũ". Trả về toàn bộ gợi ý của biên bản (cũ đã xử lý + mới), mới nhất trước.
- **Chống chuyển đổi đồng thời (#28):** thay check-then-act bằng `UPDATE ... SET status='ACCEPTED' WHERE id=:id AND status='PENDING'` chạy **trước** `createTask`; 0 dòng → 409. `createTask` lỗi thì transaction rollback cả câu UPDATE. Không cần cột `@Version`.
- **Mention (#30):** id không phải thành viên ACTIVE của project (Workspace Owner được tính) thì **bỏ qua âm thầm** (giống id không tồn tại hiện nay), không báo lỗi; popover chỉ liệt kê thành viên nên người dùng bình thường không gặp.
- **Thread 1 cấp và tìm kiếm (#33):** trả lời vào một reply → 400. Reply luôn lấy `task` của tin gốc; request gửi `taskId` khác → 400. Tìm kiếm thêm tham số tùy chọn `taskId`: không có → chỉ tin kênh (`task IS NULL`, gồm reply của tin kênh); có → tin của task đó. Escape `%`, `_`, `!` với `ESCAPE '!'`.

## Review Focus

- **UPDATE có điều kiện và entity đã nạp:** sau `markAcceptedIfPending`, entity `suggestion` trong persistence context vẫn có `status = PENDING`; phải `setStatus("ACCEPTED")` trước `save`, nếu không lần flush sau ghi đè lại `PENDING`. Query dùng `@Modifying(flushAutomatically = true)`, **không** `clearAutomatically` (sẽ detach `suggestion`). Test: `convertSuggestionToTask_Success_SavesAcceptedAndRelatedTask` (Task 2).
- **Dữ liệu cũ ở `EDITED`:** `EDITED` chưa bao giờ được đặt nhưng DB cho phép; chuyển đổi và từ chối chỉ nhận `PENDING`, trích xuất lại coi `EDITED` là đã xử lý (không xóa). Test: `convertSuggestionToTask_Edited_BadRequest` (Task 2), `extractSignalsFromMeeting_Rerun_KeepsProcessedDeletesPending` (Task 3).
- **Gemini trả JSON thiếu trường hoặc quá dài:** `description` null, `sourceReference` 600 ký tự, `suggestedPriority` = `"critical"`, `suggestedAssignee` 300 ký tự đều phải lưu được (không 500) với giá trị đã chuẩn hóa. Test: `extractSignalsFromMeeting_GeminiMissingAndOversizedFields_Normalized`, `extractActionItemsFromMessage_GeminiNullDescription_Normalized` (Task 3).
- **Người gửi tin đã bị loại khỏi project:** convert gợi ý chat có `suggestedAssignee` khớp người gửi cũ thì rơi về người chuyển đổi, không đưa id người ngoài cho `createTask`. Test: `resolveAssignee_SenderNoLongerMember_FallsBackToConverter` (Task 4).
- **Từ khóa tìm kiếm chứa ký tự đặc biệt chạy trên DB thật:** unit test mock repository nên không bắt được lỗi JPQL (`ESCAPE`, `:taskId IS NULL` với UUID trên Postgres). Kiểm tay ở Task 5 Step 4.

---

### Task 1: BR-AI-02 cho mọi nguồn, trường `canReview` (#27)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java` (`requireReviewPermission`, `mapToResponse`, bốn hàm trả danh sách gợi ý, `rejectSuggestion`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/suggestion/dto/AiSuggestionResponse.java`
- Modify: `tntask-frontend/src/features/chat/types/chat.types.ts`, `features/meeting/types/meeting.types.ts` (thêm `canReview?: boolean`)
- Modify: `tntask-frontend/src/features/chat/components/MessageItem.tsx`, `features/meeting/components/MeetingDetailModal.tsx`, component AI Signals trong `features/workspace/components/bento/` (nơi render nút chuyển đổi)
- Modify: `tntask-frontend/src/i18n/locales/{vi,en}/chat.json`, `{vi,en}/meeting.json` (key `ai.awaitingManagerReview`; widget workspace dùng key `workspace:bento.aiSignals.awaitingManagerReview`)
- Test: `tntask-backend/src/test/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceTest.java`

**Interfaces:**
- `AiSuggestionResponse.canReview: boolean`.
- `private boolean canReview(Project project, UUID userId)`: `projectSecurityService.getCurrentUserRole(project, userId) == ProjectRole.PROJECT_MANAGER` (owner đã được hàm này coi là PM).
- `private AiSuggestionResponse mapToResponse(AiSuggestion s, boolean canReview)` thay bản một tham số. `extractActionItemsFromMessage`, `getSuggestionsForMessage`, `extractSignalsFromMeeting`, `getSuggestionsForMeeting` tính `canReview` một lần rồi truyền vào; `rejectSuggestion` trả `canReview = true`.
- `requireReviewPermission(AiSuggestion s, Project project, UUID userId)`: luôn `projectSecurityService.requireProjectManager(project, userId)`; cập nhật Javadoc.
- Frontend: `s.canReview` false → không render nút chuyển/từ chối, hiện `t('chat:ai.awaitingManagerReview', 'Chờ Trưởng dự án duyệt')` (meeting: `meeting:ai.awaitingManagerReview`, cùng fallback). Tiếng Anh: "Awaiting project manager review".

- [ ] **Step 1: Viết test thất bại**
  - `convertSuggestionToTask_ChatSuggestion_MemberForbidden`: gợi ý chat `PENDING`, `doThrow(new AppException("...", HttpStatus.FORBIDDEN)).when(projectSecurityService).requireProjectManager(project, memberId)` → `assertThrows(AppException.class, ...)`, `verify(taskService, never()).createTask(any(), any(), any())`.
  - `rejectSuggestion_ChatSuggestion_MemberForbidden`: tương tự, `verify(aiSuggestionRepository, never()).save(any())`.
  - `getSuggestionsForMessage_Member_CanReviewFalse`: `getCurrentUserRole` trả `PROJECT_MEMBER` → mọi phần tử `isCanReview() == false`. `getSuggestionsForMeeting_Manager_CanReviewTrue`: trả `PROJECT_MANAGER` → `true`.
  - Rà các test convert/reject chat cũ (`testConvertSuggestionToTask_Success`, `testRejectSuggestion_Success`, `testRejectSuggestion_NonMember_Forbidden`, `testConvertSuggestionToTask_DisambiguateAssignee_*`): stub/verify `requireProjectManager` thay `requireProjectMember`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=AiExtractionServiceTest`. Kỳ vọng: lỗi biên dịch (`isCanReview` chưa có).
- [ ] **Step 3: Cài đặt** backend theo Interfaces, rồi frontend (types, ẩn nút, i18n vi/en).
- [ ] **Step 4: Chạy** `mvn test` và `npm run build`. Kỳ vọng: cả hai thành công.
- [ ] **Step 5: Commit** `git commit -m "fix(ai): chỉ Trưởng dự án duyệt gợi ý AI ở mọi nguồn, trả canReview cho frontend (#27)"`

### Task 2: Chuyển đổi chỉ từ `PENDING`, chống đồng thời, giới hạn loại (#28)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/suggestion/repository/AiSuggestionRepository.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java` (`convertSuggestionToTask`)
- Modify: `tntask-frontend/src/features/meeting/components/MeetingDetailModal.tsx` (bỏ nút "Tạo lại Task trên Kanban" của gợi ý `REJECTED`; không hiện nút "Tạo Task" cho `DECISION`/`RISK`); widget AI Signals cũng ẩn nút cho hai loại này
- Test: `.../ai/extraction/service/AiExtractionServiceTest.java`

**Interfaces:**
- `AiSuggestionRepository`: `@Modifying(flushAutomatically = true) @Query("UPDATE AiSuggestion s SET s.status = 'ACCEPTED' WHERE s.id = :id AND s.status = 'PENDING'") int markAcceptedIfPending(@Param("id") UUID id);`
- `private static final Set<String> CONVERTIBLE_TYPES = Set.of("ACTION_ITEM", "REQUIREMENT", "BLOCKER", "DEPENDENCY");`
- `convertSuggestionToTask`, thứ tự: tìm gợi ý → status khác `PENDING` → `AppException("Chỉ có thể chuyển đổi gợi ý đang chờ duyệt", BAD_REQUEST)` (thay câu "đã được chuyển đổi") → tìm nguồn → `requireReviewPermission` → `requireWritable` → type không thuộc `CONVERTIBLE_TYPES` → `AppException("Gợi ý loại " + type + " chỉ để ghi nhận, không chuyển thành công việc", BAD_REQUEST)` → `markAcceptedIfPending(id) == 0` → `AppException("Gợi ý này vừa được người khác xử lý", CONFLICT)` → dựng request, `createTask` → `suggestion.setStatus("ACCEPTED")`, `setRelatedTaskId`, `save` (như cũ) → trace link, log.

- [ ] **Step 1: Viết test thất bại**
  - `convertSuggestionToTask_Rejected_BadRequest` (status `REJECTED` → 400, `never().createTask`), `convertSuggestionToTask_Edited_BadRequest`.
  - `convertSuggestionToTask_DecisionType_BadRequest` (`type = "DECISION"`, `verify(aiSuggestionRepository, never()).markAcceptedIfPending(any())`).
  - `convertSuggestionToTask_ConcurrentConvert_Conflict`: `when(aiSuggestionRepository.markAcceptedIfPending(id)).thenReturn(0)` → `AppException` có status `HttpStatus.CONFLICT`, `never().createTask`.
  - `convertSuggestionToTask_Success_SavesAcceptedAndRelatedTask`: `markAcceptedIfPending` trả 1; `ArgumentCaptor<AiSuggestion>` ở `save` → `status == "ACCEPTED"`, `relatedTaskId == createdTask.getId()`; `InOrder` xác nhận `markAcceptedIfPending` trước `createTask`.
  - Các test convert cũ: stub `markAcceptedIfPending(any())` trả 1.
- [ ] **Step 2: Chạy** `mvn test -Dtest=AiExtractionServiceTest`. Kỳ vọng: lỗi biên dịch.
- [ ] **Step 3: Cài đặt** backend, rồi frontend (chuỗi mới qua i18n).
- [ ] **Step 4: Chạy** `mvn test` và `npm run build`. Kỳ vọng: thành công.
- [ ] **Step 5: Commit** `git commit -m "fix(ai): chỉ chuyển gợi ý PENDING thành task, chống chuyển đổi đồng thời, bỏ DECISION/RISK (#28)"`

### Task 3: Trích xuất lại Meeting giữ lịch sử, guardrail và chuẩn hóa output Gemini (#28, #29)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java` (`extractSignalsFromMeeting`, `parseGeminiMeetingSignals`, `parseGeminiChatSignals`)
- Test: `.../ai/extraction/service/AiExtractionServiceTest.java`

**Interfaces:**
- `private static String truncate(String s, int max)`: null → null; dài hơn `max` → `s.substring(0, max - 3) + "..."`.
- `private String normalizePriority(String raw, String contextText)`: `raw` (upper) thuộc `URGENT|HIGH|MEDIUM|LOW` → giá trị đó; ngược lại `detectPriority(contextText)`. `parseGeminiChatSignals` dùng lại hàm này thay đoạn inline.
- Chuẩn hóa ở cả hai parser Gemini: `description` null/rỗng → bằng `title`; `sourceReference` → `truncate(..., 500)` (meeting: null → `"[00:00]"`); `suggestedAssignee` → `truncate(..., 255)`; `title` giữ ≤120 như cũ.
- **Guardrail nhiều dòng (lỗi mới, ghi số mới ở Task 6):** `isWorkRelatedActionItem` dùng `Pattern.matches()` với `.*...*` không có `DOTALL`, nên chuỗi ghép có xuống dòng (mô tả rule-based luôn có `\n`, tin nhắn nhiều dòng) không bao giờ khớp mẫu "ngoài lề" và luôn lọt qua. Đổi thành hai `private static final Pattern` (`NON_WORK_PATTERN`, `TECH_KEYWORD_PATTERN`, bỏ `.*` hai đầu, `CASE_INSENSITIVE | UNICODE_CASE`) và dùng `find()`.
- `extractSignalsFromMeeting`: sau kiểm tra transcript, tách `existing` thành `processed` (status khác `PENDING`) và `pending`; `deleteAll(pending)` nếu không rỗng; chạy Gemini/rule-based; guardrail như cũ; bỏ phần tử có `(type, title.toLowerCase())` trùng một phần tử `processed`; `saveAll(danh sách đã lọc)` khi không rỗng (sửa lỗi `saveAll(extractedSignals)`); trả `findByMeetingTranscriptIdOrderByCreatedAtDesc(transcriptId)` qua `mapToResponse(s, canReview)`.

- [ ] **Step 1: Viết test thất bại**
  - `extractActionItemsFromMessage_MultilineNonWork_Blocked`: Gemini trả `[{"title":"Đặt bàn tối nay","description":"Tối nay\nđi nhậu cả nhóm"}]` (parser chat không có guardrail riêng) → `never().saveAll(any())`. Hiện tại FAIL vì `matches()` không qua được `\n`.
  - `extractSignalsFromMeeting_SavesOnlyGuardrailFiltered`: Gemini trả null; transcript `"[01:00] Cafe Team: cần sửa form đăng nhập trước thứ Sáu"` (guardrail trong parser rule-based chỉ xét câu nói nên cho qua; guardrail ngoài xét cả mô tả có tên người nói "Cafe" nên chặn) → `never().saveAll(any())`. Pin lỗi `saveAll(extractedSignals)`; chỉ FAIL→PASS khi cả hai sửa đổi đã làm.
  - `extractSignalsFromMeeting_Rerun_KeepsProcessedDeletesPending`: `existing` = [`ACCEPTED`, `REJECTED` (type `ACTION_ITEM`, title "Việc cần làm: sửa lỗi đăng nhập"), `EDITED`, `PENDING`]; Gemini trả một item cùng type, title "VIỆC CẦN LÀM: SỬA LỖI ĐĂNG NHẬP" và một item mới → `verify(aiSuggestionRepository).deleteAll(argThat(l -> l.size() == 1 && "PENDING".equals(l.iterator().next().getStatus())))`; `saveAll` nhận đúng 1 phần tử (item mới).
  - `extractSignalsFromMeeting_GeminiMissingAndOversizedFields_Normalized`: Gemini trả `[{"type":"ACTION_ITEM","title":"Viết API meeting","description":null,"sourceReference":"<600 ký tự>","suggestedPriority":"critical","suggestedAssignee":"<300 ký tự>"}]` → phần tử lưu có `description == "Viết API meeting"`, `sourceReference.length() == 500`, `suggestedPriority` thuộc 4 giá trị hợp lệ, `suggestedAssignee.length() <= 255`.
  - `extractActionItemsFromMessage_GeminiNullDescription_Normalized`: chat, `description` null → lưu bằng `title`.
  - Rà `testExtractSignalsFromMeeting_Success`: stub `findByMeetingTranscriptIdOrderByCreatedAtDesc` lần hai trả danh sách đã lưu.
- [ ] **Step 2: Chạy** `mvn test -Dtest=AiExtractionServiceTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt** theo Interfaces.
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(ai): trích xuất lại không xóa gợi ý đã xử lý, lưu đúng kết quả qua guardrail, chuẩn hóa output Gemini (#28, #29)"`

### Task 4: Mention và assignee chỉ là thành viên ACTIVE (#30)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/service/ChatServiceImpl.java` (`sendMessage`, phần mention)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java` (`resolveAssigneeUserId`, bước 2)
- Test: `.../chat/service/ChatServiceTest.java`, `.../ai/extraction/service/AiExtractionServiceTest.java`

**Interfaces:**
- Consumes: `ProjectSecurityService.getCurrentUserRole(Project, UUID)` (null = không phải thành viên ACTIVE; owner = PM).
- `sendMessage`: duyệt `mentionedUserIds` đã bỏ trùng (`LinkedHashSet`); id có `getCurrentUserRole(project, id) == null` → bỏ qua (không lưu mention, không thông báo). Còn lại giữ nguyên.
- `resolveAssigneeUserId`: `Set<UUID> activeIds` từ `activeMembers`; bước 2 (mention, người gửi) chỉ trả id có trong `activeIds`, không thì đi tiếp các bước sau (cuối cùng là người chuyển đổi).

- [ ] **Step 1: Viết test thất bại**
  - `ChatServiceTest.sendMessage_MentionNonMember_SkippedWithoutNotification`: `getCurrentUserRole(project, outsiderId)` trả null → `verify(chatMentionRepository, never()).save(any())`, `verify(notificationService, never()).createNotification(eq(outsiderId), any(), any(), any(), any(), any())`, response không có mention.
  - `ChatServiceTest.sendMessage_MentionMember_SavedAndNotified` (đường thường vẫn chạy).
  - `AiExtractionServiceTest.resolveAssignee_MentionedNonMember_FallsBackToConverter`: mention user không có trong `findByProjectIdAndStatusWithUser` → `createTask` nhận `assigneeIds == [currentUserId]`.
  - `AiExtractionServiceTest.resolveAssignee_SenderNoLongerMember_FallsBackToConverter`.
  - Rà các test chat cũ có mention: stub `getCurrentUserRole` trả `PROJECT_MEMBER`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=ChatServiceTest+AiExtractionServiceTest`. Kỳ vọng: FAIL.
- [ ] **Step 3: Cài đặt.**
- [ ] **Step 4: Chạy** `mvn test`. Kỳ vọng: PASS.
- [ ] **Step 5: Commit** `git commit -m "fix(chat): chỉ mention và gán AI cho thành viên ACTIVE của dự án (#30)"`

### Task 5: Thread một cấp, tìm kiếm theo phạm vi và escape từ khóa (#33)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/service/ChatServiceImpl.java` (`sendMessage`, `searchMessages`), `ChatService.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/repository/ChatMessageRepository.java` (`searchMessagesInProject`)
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/controller/ChatController.java` (search: `@RequestParam(required = false) UUID taskId`)
- Modify: `tntask-frontend/src/features/chat/api/chatApi.ts`, `types/chat.types.ts` (`SearchMessagesParams.taskId?: string`, gửi khi có); chỗ gọi hiện tại không đổi
- Test: `.../chat/service/ChatServiceTest.java`

**Interfaces:**
- `sendMessage`, khi có `parentMessageId`: `parentMessage.getParentMessage() != null` → `AppException("Chỉ có thể trả lời tin nhắn gốc, không trả lời một phản hồi", BAD_REQUEST)`; `request.getTaskId() != null` và khác id task của tin gốc (kể cả tin gốc không có task) → `AppException("Phản hồi phải cùng công việc với tin nhắn gốc", BAD_REQUEST)`; `task = parentMessage.getTask()`. Nhánh tra `taskId` hiện có chỉ chạy khi không có tin gốc.
- `ChatService.searchMessages(UUID projectId, UUID currentUserId, String keyword, UUID taskId, int limit)`; `taskId != null` → `findByIdAndDeletedAtIsNull` (404 "Không tìm thấy Task") và phải thuộc project (400 "Task không thuộc Dự án này").
- `static String escapeLike(String s)`: `!` → `!!`, `%` → `!%`, `_` → `!_` (thay `!` trước).
- Repository: `searchMessagesInProject(UUID projectId, String keyword, UUID taskId, Pageable)` với `... AND ((:taskId IS NULL AND m.task IS NULL) OR m.task.id = :taskId) AND LOWER(m.content) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '!'`. Nếu Postgres báo lỗi kiểu với `:taskId IS NULL`, tách thành `searchChannelMessages(projectId, keyword, pageable)` và `searchTaskMessages(projectId, taskId, keyword, pageable)` rồi chỉnh test theo.

- [ ] **Step 1: Viết test thất bại**
  - `sendMessage_ReplyToReply_BadRequest` (`verify(chatMessageRepository, never()).save(any())`), `sendMessage_ReplyTaskMismatch_BadRequest`, `sendMessage_ReplyWithoutTaskId_InheritsParentTask` (`ArgumentCaptor<ChatMessage>` → `getTask() == parentTask`).
  - `searchMessages_EscapesWildcards`: keyword `"50%_a!"` → `verify(chatMessageRepository).searchMessagesInProject(eq(projectId), eq("50!%!_a!!"), isNull(), any())`.
  - `searchMessages_TaskOfOtherProject_BadRequest`.
- [ ] **Step 2: Chạy** `mvn test -Dtest=ChatServiceTest`. Kỳ vọng: lỗi biên dịch.
- [ ] **Step 3: Cài đặt** backend, rồi `chatApi`.
- [ ] **Step 4: Chạy** `mvn test` và `npm run build`. Kỳ vọng: thành công. Kiểm tay: `mvn spring-boot:run`, gọi `GET /api/v1/projects/{id}/messages/search?keyword=50%25` không trả 500 (Review Focus).
- [ ] **Step 5: Commit** `git commit -m "fix(chat): thread một cấp, reply cùng task với tin gốc, tìm kiếm theo phạm vi và escape từ khóa (#33)"`

### Task 6: Đóng phiên 6

- [ ] **Step 1:** Chạy `mvn test` và `npm run build`. Kỳ vọng: cả hai thành công.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/ai-chat-rules` so với `bonus/cleanupprj`; sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #27, #28, #29, #30, #33 xuống "Đã sửa" (ngày, nhánh `fix/ai-chat-rules`); thêm thẳng vào "Đã sửa" dòng #67 (guardrail bỏ qua nội dung nhiều dòng, Task 3). "Nhóm lỗi cùng gốc": nhóm "Kiểm tra quyền chỉ dựa vào dòng liên kết" chỉ còn #46. Lỗi mới phát hiện ghi cuối bảng.
- [ ] **Step 4:** Cập nhật `CLAUDE.md`:
  - `ai`: Convert and reject (PM cho mọi nguồn, chỉ `PENDING`, `markAcceptedIfPending`, `CONVERTIBLE_TYPES`), Extraction meeting (giữ gợi ý đã xử lý, chỉ xóa `PENDING`, lọc trùng, chuẩn hóa Gemini), `canReview` trong response, assignee chỉ thành viên ACTIVE; `Phụ thuộc:` thêm `ProjectSecurityService.getCurrentUserRole`.
  - `chat`: Behaviors (mention chỉ thành viên ACTIVE, thread 1 cấp, reply lấy task của tin gốc, search theo phạm vi + `taskId` + escape); `Phụ thuộc:` thêm `ProjectSecurityService.getCurrentUserRole`.
  - `project`: `Được dùng bởi:` ai, chat thêm `getCurrentUserRole`.
- [ ] **Step 5:** Đánh dấu ✅ Phiên 6 kèm ngày. Commit `git commit -m "docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên quy tắc AI và Chat"`. Gộp các commit của `fix/ai-chat-rules` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 7: Hợp đồng FE/BE và realtime

> Nhánh `fix/contracts` tách từ `bonus/cleanupprj` (đã có Phiên 1–6). Không có migration. i18n toàn bộ `features/activitylog` và `features/meeting` thuộc #44/#41 (Phiên 9); phiên này chỉ đưa qua i18n những chuỗi **mới thêm hoặc sửa**. N+1 của `toTaskResponse` (#24) thuộc Phiên 9.

**Quyết định của phiên (cần người dùng duyệt):**
- **#42:** thêm `@JsonProperty("isRead")` vào trường `isRead` của `NotificationResponse` (Lombok chép annotation sang getter/setter). Frontend giữ nguyên `isRead`. Test serialize bằng `ObjectMapper` chốt JSON có `isRead`, không có `read`.
- **#51:** `UpdateWorkspaceRequest.avatarUrl`: `null` = giữ nguyên (tương thích), chuỗi rỗng/chỉ khoảng trắng = **xóa** (đặt `null`), còn lại = `trim()` rồi lưu. Frontend gửi `avatarUrl.trim()` (có thể là `""`), không đổi thành `undefined`. Không dùng `JsonNullable` vì DTO là record và chỉ một trường.
- **#55:** `createMeeting` khử trùng `invitedUserIds` bằng `LinkedHashSet` (giữ thứ tự) trước cả `requireInviteesInProject` lẫn vòng lưu participant.
- **#56:** bỏ JPQL `:param IS NULL OR ...`. `ActivityLogRepository` kế thừa thêm `JpaSpecificationExecutor<ActivityLog>`, override `findAll(Specification, Pageable)` với `@EntityGraph(attributePaths = "user")` (thay `JOIN FETCH`; count query không bị fetch). Lớp mới `ActivityLogSpecifications.projectLogs(...)` chỉ thêm predicate cho tham số khác `null`. Xóa `findProjectLogs`.
- **#54:** `ProjectActivityLogView` thêm bộ lọc người thực hiện (dropdown thành viên project, `projectApi.getProjectMembers`) và khoảng ngày (`<input type="date">` từ/đến; `fromTime` = đầu ngày local, `toTime` = cuối ngày local, gửi ISO). Khi đã chọn action thì **không gửi** `resourceType` (action đã xác định loại), nên không còn tổ hợp chip/action ra rỗng. Bỏ prop `isPM`. Chuỗi mới vào namespace mới `activitylog` (`vi/` + `en/`, đăng ký trong `i18n/index.ts`); Phiên 9 dùng tiếp namespace này.
- **#32:** thêm `clientMessageId` (String, client tự sinh) vào `SendMessageRequest` và `ChatMessageResponse` (server chép lại nguyên giá trị). `ChatWebSocketController.handleSendMessage` bắt mọi exception từ `chatService.sendMessage` và gửi `ChatSendErrorResponse(clientMessageId, message)` qua `convertAndSendToUser(principal.getName(), "/queue/errors", ...)`; `AppException` → `getMessage()`, lỗi khác → "Không gửi được tin nhắn, vui lòng thử lại" (log error). Không ném lại. Frontend: tin lạc quan mang `clientMessageId`, ghép tin server theo `id` **hoặc** `clientMessageId` (bỏ ghép theo nội dung); subscribe `/user/queue/errors`, gặp lỗi thì đánh dấu `isFailed`. Tên tạm "Tôi" → `t('chat:message.you', 'Tôi')`. (`/user/queue/**` không bị `WebSocketAuthInterceptor` chặn: chỉ `/topic/**` lạ mới bị từ chối.)
- **#23:** file thuần mới `features/task/utils/taskEventReducer.ts` dùng chung cho Kanban và danh sách task: `taskMatchesFilters(task, filters)` (sprint `ALL`/`BACKLOG`/id, status, priority, assignee theo `assignees[].userId`, search = `title` chứa từ khóa, không phân biệt hoa thường — đúng như backend) và `applyTaskEvent(prev, event, filters)`: sự kiện có `task` → khớp bộ lọc thì upsert, không khớp thì gỡ khỏi danh sách; `TASK_DELETED` → gỡ; không có `task` → trả `null` để view tải lại. Cảnh báo mềm: backend thêm `warningCode` (`DEPENDENCIES_NOT_DONE` / `SUBTASKS_NOT_DONE`) và `warningParams` (`Map<String,String>`: `deps` / `count`) vào `TaskDetailResponse` và `TaskWebSocketEvent`, giữ `warningMessage` làm fallback. Frontend dịch qua `shared/utils/taskWarningLabel.ts` (`task:warnings.dependenciesNotDone`, `task:warnings.subtasksNotDone`) ở `KanbanBoardView` và `TaskDetailModal`.
- **#14:** `SprintProgressCard` nhận thêm prop `projectId`, dùng `useTaskWebSocket(projectId, ...)` và tải lại tiến độ (debounce 500 ms) với **mọi** sự kiện task của project (task bị rút khỏi sprint chỉ mang `sprintId` mới nên không lọc theo sprint được). Tải lại nền không bật spinner.
- **#53:** widget AI Signals lấy cuộc họp của **project đang chọn** (`meetingApi.getProjectMeetings(targetProject.id)`, backend đã sắp `scheduledTime` giảm dần), chọn cuộc đầu tiên có `hasTranscript`. Không có → danh sách rỗng. Lỗi tải gợi ý `console.warn` thay vì nuốt im. Sau khi chuyển đổi, tải lại task của `targetProject` (gợi ý giờ luôn thuộc project này). Quyền duyệt dùng `canReview` có sẵn từ Phiên 6.

## Review Focus

- **Lombok + `@JsonProperty` trên `boolean isRead`:** nếu Lombok không chép annotation sang getter, Jackson xuất cả `read` lẫn `isRead`. Test: `NotificationResponseJsonTest.serializesIsReadNotRead` (Task 1) kiểm cả hai chiều.
- **Specification trên Postgres thật:** unit test chỉ kiểm predicate với mock `CriteriaBuilder`; lỗi kiểu tham số chỉ lộ trên DB. Kiểm tay ở Task 4 Step 5.
- **Lỗi chat khi đi đường REST fallback:** REST không qua `/queue/errors`; nhánh `catch` hiện có của `sendMessage` phải vẫn đánh dấu `isFailed`. FE không có test runner → kiểm tay ở Task 6 Step 7.
- **Task được sửa mà không còn khớp bộ lọc:** đang lọc assignee A, task đổi sang B → phải biến khỏi danh sách (trước đây vẫn ở lại). Kiểm tay ở Task 7 Step 6.
- **Khoảng ngày ngược:** chọn "đến" trước "từ" → frontend đổi chỗ, không gửi khoảng rỗng. Kiểm tay ở Task 5 Step 3.

---

### Task 1: `isRead` trong JSON thông báo (#42)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/notification/dto/NotificationResponse.java`
- Create test: `tntask-backend/src/test/java/com/tntask/modules/notification/dto/NotificationResponseJsonTest.java`

- [ ] **Step 1:** Test `serializesIsReadNotRead`: `new ObjectMapper().findAndRegisterModules()` serialize `NotificationResponse.builder().isRead(true).build()` → JSON chứa `"isRead":true`, không chứa `"read"`; deserialize `{"isRead":true}` → `isRead()` = true.
- [ ] **Step 2:** `mvn test -Dtest=NotificationResponseJsonTest` → FAIL.
- [ ] **Step 3:** Thêm `@JsonProperty("isRead")` lên trường.
- [ ] **Step 4:** Chạy lại → PASS.
- [ ] **Step 5:** Commit `fix: JSON thông báo xuất trường isRead (#42)`.

### Task 2: Xóa ảnh đại diện workspace (#51)

**Files:** Modify `modules/workspace/service/WorkspaceService.java` (`updateWorkspace`), `tntask-frontend/src/features/workspace/components/WorkspaceSettingsPage.tsx:118`; Test `WorkspaceServiceTest`.

- [ ] **Step 1:** Test `updateWorkspace_BlankAvatar_ClearsAvatar` (workspace có avatar, request `avatarUrl = "  "` → `getAvatarUrl()` null) và `updateWorkspace_NullAvatar_KeepsAvatar` (request `null` → giữ nguyên).
- [ ] **Step 2:** `mvn test -Dtest=WorkspaceServiceTest` → test đầu FAIL.
- [ ] **Step 3:** Cài theo quyết định (#51). Frontend gửi `avatarUrl: avatarUrl.trim()`.
- [ ] **Step 4:** `mvn test -Dtest=WorkspaceServiceTest` PASS, `npm run build` qua.
- [ ] **Step 5:** Commit `fix: cho phép xóa ảnh đại diện workspace (#51)`.

### Task 3: Khử id trùng khi tạo cuộc họp (#55)

**Files:** Modify `modules/meeting/service/MeetingServiceImpl.java` (`createMeeting`); Test `MeetingServiceTest`.

- [ ] **Step 1:** Test `createMeeting_DuplicateInvitees_SavedOnce`: `invitedUserIds = [u2, u2]` → `meetingParticipantRepository.save` gọi đúng 2 lần (organizer + u2), `notificationService.createNotification` 1 lần.
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** `List<UUID> inviteeIds = new ArrayList<>(new LinkedHashSet<>(...))` (rỗng nếu null), dùng cho cả kiểm tra lẫn vòng lặp.
- [ ] **Step 4:** `mvn test -Dtest=MeetingServiceTest` PASS.
- [ ] **Step 5:** Commit `fix: loại id trùng khi mời họp (#55)`.

### Task 4: Truy vấn nhật ký bằng Specification (#56)

**Files:**
- Create: `modules/activitylog/repository/ActivityLogSpecifications.java`
- Modify: `ActivityLogRepository.java`, `ActivityLogServiceImpl.getProjectLogs`
- Test: `ActivityLogServiceTest`, create `modules/activitylog/repository/ActivityLogSpecificationsTest.java`

**Interfaces:**
- Produces: `static Specification<ActivityLog> ActivityLogSpecifications.projectLogs(UUID projectId, ActivityAction action, UUID userId, String resourceType, Instant fromTime, Instant toTime)`; `Page<ActivityLog> ActivityLogRepository.findAll(Specification<ActivityLog>, Pageable)` có `@EntityGraph(attributePaths = "user")`.

- [ ] **Step 1:** `ActivityLogSpecificationsTest` với mock `Root`, `CriteriaQuery`, `CriteriaBuilder`: `projectLogs_OnlyProject_WhenFiltersNull` → `cb.equal` 1 lần (projectId), không gọi `greaterThanOrEqualTo`/`lessThanOrEqualTo`; `projectLogs_AllFilters_AddsEachPredicate` → `cb.equal` 4 lần, mỗi hàm so sánh thời gian 1 lần. Sửa test cũ của service sang `when(activityLogRepository.findAll(any(Specification.class), eq(pageRequest)))`.
- [ ] **Step 2:** `mvn test -Dtest=ActivityLog*` → FAIL (không biên dịch).
- [ ] **Step 3:** Cài đặt; `user.id` qua `root.get("user").get("id")`; ghép bằng `cb.and(...)`. Xóa `findProjectLogs`.
- [ ] **Step 4:** `mvn test -Dtest=ActivityLog*` PASS.
- [ ] **Step 5:** Kiểm tay: `docker compose up -d`, `mvn spring-boot:run`, `GET /api/v1/projects/{id}/activity-logs` không tham số và với `?fromTime=2026-01-01T00:00:00Z&userId=...` → 200.
- [ ] **Step 6:** Commit `fix: lọc nhật ký hoạt động bằng Specification, hết lỗi 500 trên PostgreSQL (#56)`.

### Task 5: Bộ lọc người thực hiện và thời gian cho nhật ký (#54)

**Files:**
- Modify: `features/activitylog/components/ProjectActivityLogView.tsx`, `features/project/components/ProjectDetailPage.tsx:562` (bỏ `isPM`), `src/i18n/index.ts`
- Create: `src/i18n/locales/vi/activitylog.json`, `src/i18n/locales/en/activitylog.json`

- [ ] **Step 1:** State `selectedUserId`, `fromDate`, `toDate` (`yyyy-mm-dd`), tải thành viên một lần theo `projectId`. Key: `activitylog:filters.allUsers`, `activitylog:filters.from`, `activitylog:filters.to`, `activitylog:filters.clearDates`.
- [ ] **Step 2:** `fetchLogs` gửi `userId`, `fromTime`, `toTime` theo quyết định; có `selectedAction` thì `resourceType = undefined`; `fromDate > toDate` thì đổi chỗ. Thêm state mới vào dependency của `useEffect`.
- [ ] **Step 3:** `npm run build` qua; kiểm tay: lọc theo thành viên, theo ngày, chọn ngược ngày.
- [ ] **Step 4:** Commit `fix: lọc nhật ký theo người thực hiện và khoảng thời gian (#54)`.

### Task 6: Phản hồi lỗi gửi tin STOMP (#32)

**Files:**
- Create: `modules/chat/dto/ChatSendErrorResponse.java` (record `clientMessageId`, `message`)
- Modify: `SendMessageRequest`, `ChatMessageResponse` (thêm `clientMessageId`), `ChatServiceImpl.sendMessage` (chép `clientMessageId` vào response trước broadcast), `ChatWebSocketController` (inject `SimpMessagingTemplate`)
- Modify FE: `features/chat/types/chat.types.ts` (`clientMessageId?: string | null` ở `ChatMessage` và `SendMessagePayload`), `features/chat/hooks/useChatMessages.ts`, `src/i18n/locales/{vi,en}/chat.json`
- Test: create `modules/chat/controller/ChatWebSocketControllerTest.java`; `ChatServiceTest`

- [ ] **Step 1:** Test `handleSendMessage_ServiceThrowsAppException_SendsErrorToUser` (principal là `UsernamePasswordAuthenticationToken` bọc `UserPrincipal`; verify `convertAndSendToUser(principal.getName(), "/queue/errors", new ChatSendErrorResponse("c-1", <message của AppException>))`), `handleSendMessage_UnexpectedException_SendsGenericError`; trong `ChatServiceTest`: `sendMessage_EchoesClientMessageId`.
- [ ] **Step 2:** `mvn test -Dtest=ChatWebSocketControllerTest+ChatServiceTest` → FAIL.
- [ ] **Step 3:** Cài backend theo quyết định (#32).
- [ ] **Step 4:** Chạy lại → PASS.
- [ ] **Step 5:** Frontend: `tempId = 'temp-' + crypto.randomUUID()` làm cả `id` lẫn `clientMessageId`; `handleIncomingMessage` ghép theo `id` hoặc `clientMessageId`; `useSubscription<ChatSendError>('/user/queue/errors', ...)` đánh dấu `isFailed` cho tin có `clientMessageId` khớp. Tên tạm qua `t('chat:message.you', 'Tôi')`.
- [ ] **Step 6:** `npm run build` qua.
- [ ] **Step 7:** Kiểm tay: gửi tin vào project đã lưu trữ → tin chuyển `isFailed`, không treo `isPending`; gửi hai tin cùng nội dung liên tiếp → mỗi tin được thay đúng.
- [ ] **Step 8:** Commit `fix: báo lỗi gửi tin STOMP qua /user/queue/errors, ghép tin theo clientMessageId (#32)`.

### Task 7: Sự kiện task theo bộ lọc, cảnh báo qua i18n (#23)

**Files:**
- Create: `features/task/utils/taskEventReducer.ts`, `shared/utils/taskWarningLabel.ts`
- Modify FE: `KanbanBoardView.tsx`, `TaskManagementView.tsx`, `TaskDetailModal.tsx`, `features/task/hooks/useTaskWebSocket.ts` (kiểu event), `features/task/types` (`warningCode`, `warningParams`), `src/i18n/locales/{vi,en}/task.json`
- Modify BE: `TaskDetailResponse`, `TaskWebSocketEvent` (thêm `warningCode`, `warningParams`), `TaskService.updateTaskStatus`
- Test: `TaskServiceRulesTest`

**Interfaces:**
- Produces: `interface TaskListFilters { sprint: string; status?: string; priority?: string; assigneeId?: string; search?: string }`; `taskMatchesFilters(task: TaskItem, f: TaskListFilters): boolean`; `applyTaskEvent(prev: TaskItem[], event: TaskWebSocketEvent, f: TaskListFilters): TaskItem[] | null` (`null` = cần tải lại); `taskWarningLabel(t, d: { warningCode?: string | null; warningParams?: Record<string, string> | null; warningMessage?: string | null }): string | null`.

- [ ] **Step 1:** Test BE `updateTaskStatus_UnfinishedDependencies_ReturnsWarningCode` (`warningCode = "DEPENDENCIES_NOT_DONE"`, `warningParams.deps` chứa tên task phụ thuộc) và `updateTaskStatus_UnfinishedSubtasks_ReturnsWarningCode` (`"SUBTASKS_NOT_DONE"`, `count = "2"`).
- [ ] **Step 2:** Chạy → FAIL.
- [ ] **Step 3:** Cài backend; chạy lại → PASS.
- [ ] **Step 4:** Viết hai file util; thay khối `useTaskWebSocket` của hai view bằng `applyTaskEvent` (kết quả `null` → `fetchTasksAndSprints()`), giữ thông báo "người khác di chuyển thẻ". Kanban không có bộ lọc status → `status: undefined`.
- [ ] **Step 5:** Dùng `taskWarningLabel` ở `KanbanBoardView` và `TaskDetailModal`.
- [ ] **Step 6:** `npm run build`; kiểm tay: lọc assignee A, người khác tạo task cho B → không hiện; đổi assignee task từ A sang B → biến mất; đổi ngôn ngữ sang en → cảnh báo tiếng Anh.
- [ ] **Step 7:** Commit `fix: Kanban và danh sách task áp bộ lọc cho sự kiện WebSocket, cảnh báo mềm qua i18n (#23)`.

### Task 8: Tiến độ Sprint thời gian thực (#14)

**Files:** Modify `features/sprint/components/SprintProgressCard.tsx`, `SprintManagementView.tsx:228` (truyền `projectId`).

- [ ] **Step 1:** Tách hàm tải thành `load(showSpinner: boolean)`; mount gọi `load(true)`; `useTaskWebSocket(projectId, ...)` đặt `setTimeout(() => load(false), 500)` (xóa timer cũ, dọn khi unmount).
- [ ] **Step 2:** `npm run build`; kiểm tay: hai trình duyệt, kéo task trong sprint sang `DONE` → phần trăm cập nhật không cần tải lại trang.
- [ ] **Step 3:** Commit `fix: tiến độ Sprint cập nhật theo WebSocket (#14)`.

### Task 9: Widget AI Signals theo project đang chọn (#53)

**Files:** Modify `features/workspace/components/bento/BentoPulseDashboard.tsx`.

- [ ] **Step 1:** Thay khối `getWorkspaceMeetings` theo quyết định (#53); `setSuggestions([])` trước khi tải để không giữ gợi ý của project cũ.
- [ ] **Step 2:** `npm run build`; kiểm tay: đổi project trên trang chủ → widget đổi theo; tài khoản thành viên → nút duyệt ẩn (`canReview`).
- [ ] **Step 3:** Commit `fix: widget AI Signals lấy gợi ý của project đang chọn (#53)`.

### Task 10: Đóng phiên 7

- [ ] **Step 1:** `mvn test` và `npm run build` đều qua.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/contracts` so với `bonus/cleanupprj`; sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #14, #23, #32, #42, #51, #53, #54, #55, #56 xuống "Đã sửa" (ngày, nhánh `fix/contracts`); cập nhật "Nhóm lỗi cùng gốc". Lỗi mới ghi cuối bảng.
- [ ] **Step 4:** Cập nhật `CLAUDE.md`:
  - `notification`: JSON trường `isRead` (bỏ ghi chú `read`).
  - `workspace`: `avatarUrl` rỗng = xóa; widget AI Signals dùng `getProjectMeetings` của project đang chọn.
  - `meeting`: `createMeeting` khử id trùng.
  - `activitylog`: Specification thay JPQL; frontend gửi `userId`/`fromTime`/`toTime`, có action thì bỏ `resourceType`, bỏ `isPM`, namespace `activitylog`; `Phụ thuộc` thêm frontend project `projectApi.getProjectMembers`; `project` thêm vào `Được dùng bởi`.
  - `chat`: `clientMessageId`, `/user/queue/errors`.
  - `task`: `warningCode`/`warningParams`, `applyTaskEvent` lọc sự kiện.
  - `sprint`: `SprintProgressCard` nghe WebSocket; `Phụ thuộc` thêm task `useTaskWebSocket`; `task` `Được dùng bởi` thêm sprint.
- [ ] **Step 5:** Đánh dấu ✅ Phiên 7 kèm ngày. Commit `docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên hợp đồng FE/BE và realtime`. Gộp các commit của `fix/contracts` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 8: Xác thực và phòng họp

> Nhánh `fix/auth-meeting` tách từ `bonus/cleanupprj` (đã có Phiên 1–7). Không có migration. i18n toàn bộ `features/meeting` thuộc #41 (Phiên 9); phiên này chỉ đưa qua i18n chuỗi **mới thêm hoặc sửa**. Không commit key: `JAAS_*` và `GOOGLE_CLIENT_ID` chỉ nằm trong `tntask-backend/.env` (đã bị `.gitignore` `*.env`).

**Quyết định của phiên (cần người dùng duyệt):**
- **#36 cấu hình:** `JaaSProperties` bỏ `apiKey` (`JAAS_API_KEY`, chưa từng dùng), thêm `kid` (`JAAS_KID`, dạng `vpaas-magic-cookie-.../xxxxxx`) và `privateKey` (`JAAS_PRIVATE_KEY`, PEM PKCS#8 `-----BEGIN PRIVATE KEY-----`; chấp nhận cả xuống dòng thật lẫn chuỗi `\n` vì `.env` khó viết nhiều dòng). Service mới `modules/meeting/service/JaaSTokenService` đọc key ở `@PostConstruct`: `appId` rỗng → tắt JaaS (dev, `meet.jit.si`); `appId` có mà thiếu `kid`/`privateKey`, hoặc key không đọc được → `IllegalStateException` lúc khởi động (giống `JWT_SECRET`). Key PKCS#1 (`BEGIN RSA PRIVATE KEY`) → thông báo hướng dẫn `openssl pkcs8 -topk8 -nocrypt`.
- **#36 JWT:** `JaaSTokenService.createToken(String room, User user, boolean moderator)` ký RS256 bằng jjwt có sẵn. Header `kid`, `typ=JWT`. Claims: `aud=jitsi`, `iss=chat`, `sub=appId`, `room` = tên phòng **không** kèm tiền tố appId, `nbf` = now − 10 s, `exp` = now + **2 giờ** (Jitsi chỉ kiểm `exp` khi vào/kết nối lại phòng), `context.user = {id, name, email, avatar, moderator: "true"|"false"}` (chuỗi, theo tài liệu JaaS), `context.features = {livestreaming, recording, transcription, outbound-call}` đều `"false"`. Moderator = organizer, `PROJECT_MANAGER` của project hoặc workspace OWNER (tách `isOrganizerOrManager` từ `requireOrganizerOrManager` sẵn có).
- **#36 join:** `POST /meetings/{id}/join` trả `MeetingJoinResponse` thay cho `MeetingParticipantDto`: `{participant, domain, roomName, jwt, externalApiUrl, roomUrl}`. Token chỉ ký **sau** mọi kiểm tra hiện có (BR-MEET-01, thành viên project, `requireWritable`, trạng thái). Tên phòng gốc = đoạn cuối của `roomUrl` đã lưu; domain theo **cấu hình hiện tại**: JaaS bật → `domain=8x8.vc`, `roomName={appId}/{room}`, `jwt` có, `externalApiUrl=https://8x8.vc/{appId}/external_api.js`, và `roomUrl` lưu lại thành `https://8x8.vc/{appId}/{room}` (cuộc họp cũ tạo khi chưa bật JaaS cũng chuyển sang JaaS, không còn lối vào phòng công khai); JaaS tắt → `meet.jit.si`, `roomName={room}`, `jwt=null`, `externalApiUrl=https://meet.jit.si/external_api.js`.
- **#36 tên phòng:** bỏ `customRoomName` (DTO, frontend `CreateMeetingModal`, type). Tên phòng = `tntask-` + `UUID.randomUUID()` bỏ dấu `-` (32 hex), để fallback dev cũng không đoán được.
- **#39:** `ProjectMeetingTab` (mở phòng từ danh sách, sau khi tạo, từ modal chi tiết) và `WorkspaceMeetingHub` đều gọi `joinMeeting` rồi truyền `MeetingJoinResponse` vào `MeetingRoomModal`. Organizer được tạo với `INVITED`, `joinedAt=null` (chỉ thành `JOINED` khi thật sự vào phòng). Thêm `POST /meetings/{id}/leave` → `leaveMeeting(meetingId, userId)`: cần thành viên project và có dòng participant (không có → 404 "Bạn chưa tham gia cuộc họp này"), không kiểm `requireWritable` (rời phòng luôn được), đặt `leftAt=now` nếu đang `JOINED`, còn lại trả nguyên. `joinMeeting` lần sau đặt lại `leftAt=null` (giữ `joinedAt` lần đầu). `MeetingRoomModal` gọi `leaveMeeting` (best-effort) trong cleanup khi đóng/unmount. **Không làm** `DECLINED` và tự kết thúc khi mọi người rời phòng (đóng tab không gọi được `leave` nên tự kết thúc dễ sai): giữ phần này ở #39, chuyển sang Phiên 9.
- **#5:** `GoogleAuthService` luôn kiểm `aud`. `GOOGLE_CLIENT_ID` rỗng → `AppException("Đăng nhập bằng Google chưa được cấu hình trên máy chủ", SERVICE_UNAVAILABLE)` **trước khi** gọi Google, và log warn một lần lúc khởi động. Không chặn khởi động (dev không dùng Google vẫn chạy). Tách `checkTokenInfo(GoogleTokenInfo)` (package-private) để test không cần mock `RestClient`. Thêm `GOOGLE_CLIENT_ID` vào `tntask-backend/.env` bằng đúng giá trị `VITE_GOOGLE_CLIENT_ID` của frontend.
- **#6:** `RegisterRequest.password` `@Size(min = 8, max = 100, message = "Mật khẩu phải có độ dài từ 8 đến 100 ký tự")`, và `AuthServiceImpl.register` gọi `validatePasswordComplexity` có sẵn (một nguồn quy tắc cho đăng ký/đổi/đặt lại). Frontend `RegisterPage` đã kiểm 8 ký tự, không đổi.
- **#7:** `api-client` gặp 401 ở request không thuộc nhóm công khai (`/auth/login|register|google|refresh|forgot-password|reset-password`) và chưa thử lại (`config._retry`) → gọi `/auth/refresh` **một lần dùng chung** (biến `refreshPromise` module-level, các request 401 đồng thời cùng chờ) bằng `axios` trần (không qua `apiClient`, tránh vòng lặp), ghi `accessToken` mới vào đúng storage đang giữ refresh token, rồi gửi lại request với header mới. Không có refresh token hoặc refresh lỗi → hành vi cũ (xóa phiên, về `/login`), gom vào hàm `forceLogout(message)`. `websocket-client` đã đọc token từ storage mỗi lần kết nối nên tự dùng token mới.
- **#46 (một phần):** `WebSocketSessionRegistry` thêm map `sessionId → userId`, ghi ở `bindUser(sessionId, userId)` khi `WebSocketAuthInterceptor.handleConnect` xác thực xong, gỡ ở `unregister`. Thêm `closeUserSessions(UUID userId)` đóng **mọi** phiên của user (kể cả phiên chỉ nghe thông báo, không có subscription project) sau commit, cùng cơ chế `closeAfterCommit`. `AdminServiceImpl.updateUserStatus` gọi hàm này khi trạng thái mới là `LOCKED`. Phần còn lại của #46 (người bị khóa vẫn được giao task/nhận thông báo, audit log admin, hai admin hạ quyền nhau) giữ ở #46 và chuyển sang Phiên 9.

## Review Focus

- **Key JaaS sai định dạng trong `.env`:** PEM một dòng có `\n` literal, có khoảng trắng/CRLF thừa → vẫn đọc được; PKCS#1 → lỗi khởi động rõ ràng. Test `JaaSTokenServiceTest.init_EscapedNewlines_Accepted`, `init_Pkcs1Key_FailsWithHint` (Task 1).
- **Cuộc họp tạo trước khi bật JaaS:** `roomUrl` cũ `https://meet.jit.si/...` phải được join qua JaaS và `roomUrl` được lưu lại dạng 8x8. Test `joinMeeting_LegacyPublicRoom_MigratedToJaaS` (Task 2).
- **Người không được mời gọi `join` lấy token:** phải 403 và **không** gọi `createToken`. Test `joinMeeting_NotInvited_NoTokenIssued` (Task 2).
- **Nhiều request 401 cùng lúc khi token hết hạn:** chỉ một lần gọi `/auth/refresh`; refresh token cũng hết hạn → về `/login` một lần, không lặp. FE không có test runner → kiểm tay ở Task 4 Step 4 (đặt `JWT_EXPIRATION` ngắn).
- **Khóa user đang mở phiên chỉ nghe thông báo:** phiên đó cũng phải bị đóng. Test `closeUserSessions_ClosesSessionWithoutProjectSubscription` (Task 5).

---

### Task 1: `JaaSTokenService` ký JWT RS256 (#36)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/config/JaaSProperties.java` (bỏ `apiKey`, thêm `kid`, `privateKey`)
- Modify: `tntask-backend/src/main/resources/application.yml:97-99` (`kid: ${JAAS_KID:}`, `private-key: ${JAAS_PRIVATE_KEY:}`, bỏ `api-key`)
- Create: `tntask-backend/src/main/java/com/tntask/modules/meeting/service/JaaSTokenService.java`
- Test: `tntask-backend/src/test/java/com/tntask/modules/meeting/service/JaaSTokenServiceTest.java`

**Interfaces:**
- Produces: `JaaSTokenService(JaaSProperties)`; `void init()` (`@PostConstruct`); `boolean isEnabled()`; `String getAppId()`; `String createToken(String room, User user, boolean moderator)` (gọi khi `!isEnabled()` → `IllegalStateException`).

- [ ] **Step 1:** Viết test (tạo `KeyPairGenerator` RSA 2048 trong `@BeforeEach`, PEM = `-----BEGIN PRIVATE KEY-----\n` + Base64 MIME của `getEncoded()` + `\n-----END PRIVATE KEY-----`):
  - `init_NoAppId_Disabled`: `appId=""` → `isEnabled()` false, không ném.
  - `init_AppIdWithoutKey_Fails`: `appId="vpaas-magic-cookie-abc"`, `kid=""` → `IllegalStateException`.
  - `init_EscapedNewlines_Accepted`: PEM thay `\n` thật bằng chuỗi `\\n`, thêm `\r` và khoảng trắng đầu/cuối → `isEnabled()` true.
  - `init_Pkcs1Key_FailsWithHint`: PEM header `BEGIN RSA PRIVATE KEY` → `IllegalStateException`, message chứa `pkcs8`.
  - `createToken_HasJaaSClaims`: parse bằng `Jwts.parser().verifyWith(publicKey).build().parseSignedClaims(token)` → header `kid` = kid cấu hình, `alg` = `RS256`; `aud` chứa `jitsi`; `iss`=`chat`; `sub`=appId; `room`=`tntask-abc`; `exp − nbf` ≈ 2 h + 10 s; `context.user.moderator` = `"true"` khi `moderator=true`, `"false"` khi false; `context.user.id` = userId, `name` = fullName, `email`.
- [ ] **Step 2:** `mvn test -Dtest=JaaSTokenServiceTest` → FAIL (lớp chưa có).
- [ ] **Step 3:** Cài theo quyết định (#36 cấu hình, #36 JWT). Sửa `JaaSProperties` + `application.yml`.
- [ ] **Step 4:** `mvn test -Dtest=JaaSTokenServiceTest` → PASS.
- [ ] **Step 5:** Commit `feat: ký JWT JaaS RS256 cho phòng họp (#36)`.

### Task 2: `join` trả token, bỏ `customRoomName`, organizer `INVITED`, `leave` (#36, #39 backend)

**Files:**
- Create: `tntask-backend/src/main/java/com/tntask/modules/meeting/dto/MeetingJoinResponse.java` (`@Builder`, trường như quyết định)
- Modify: `modules/meeting/dto/CreateMeetingRequest.java` (xóa `customRoomName`)
- Modify: `modules/meeting/service/MeetingService.java`, `MeetingServiceImpl.java` (`createMeeting`, `joinMeeting`, mới `leaveMeeting`, `isOrganizerOrManager`; thay `JaaSProperties` bằng `JaaSTokenService`)
- Modify: `modules/meeting/controller/MeetingController.java` (`join` trả `MeetingJoinResponse`; mới `POST /meetings/{meetingId}/leave` → `MeetingParticipantDto`, message "Đã rời phòng họp")
- Test: `MeetingServiceTest`, `MeetingControllerTest`

**Interfaces:**
- Consumes: Task 1 `JaaSTokenService.isEnabled / getAppId / createToken`.
- Produces: `MeetingJoinResponse joinMeeting(UUID meetingId, UUID currentUserId)`; `MeetingParticipantDto leaveMeeting(UUID meetingId, UUID currentUserId)`. JSON `{participant, domain, roomName, jwt, externalApiUrl, roomUrl}` cho Task 3.

- [ ] **Step 1:** Trong `MeetingServiceTest` thay mock `JaaSProperties` bằng `@Mock JaaSTokenService jaaSTokenService`, sửa `joinMeeting_TransitionsToOngoing` theo kiểu trả mới. Viết test:
  - `createMeeting_RandomRoomAndOrganizerInvited`: JaaS tắt → `roomUrl` khớp `^https://meet\.jit\.si/tntask-[0-9a-f]{32}$`; participant organizer được save với `INVITED`, `joinedAt` null.
  - `joinMeeting_JaaSEnabled_ReturnsSignedRoom`: `isEnabled()` true, `getAppId()` = `vpaas-magic-cookie-abc`, `roomUrl` = `https://8x8.vc/vpaas-magic-cookie-abc/tntask-x` → `domain`=`8x8.vc`, `roomName`=`vpaas-magic-cookie-abc/tntask-x`, `jwt` = giá trị mock; `verify(jaaSTokenService).createToken(eq("tntask-x"), any(), eq(true))` khi user là organizer.
  - `joinMeeting_InviteeNotManager_NotModerator`: user được mời, vai trò `PROJECT_MEMBER`, không phải owner → `createToken(..., eq(false))`.
  - `joinMeeting_LegacyPublicRoom_MigratedToJaaS`: `roomUrl` = `https://meet.jit.si/tntask-old`, JaaS bật → `roomName`=`{appId}/tntask-old`, `meeting.getRoomUrl()` = `https://8x8.vc/{appId}/tntask-old`.
  - `joinMeeting_JaaSDisabled_PublicRoomNoJwt`: → `domain`=`meet.jit.si`, `roomName`=`tntask-x`, `jwt` null, `createToken` không được gọi.
  - `joinMeeting_NotInvited_NoTokenIssued`: không phải organizer, không có participant → `AppException` 403, `verify(jaaSTokenService, never()).createToken(any(), any(), anyBoolean())`.
  - `joinMeeting_Rejoin_ClearsLeftAt`: participant `JOINED`, `joinedAt`=t0, `leftAt`≠null → sau join `leftAt` null, `joinedAt` vẫn t0.
  - `leaveMeeting_SetsLeftAt`: participant `JOINED` → `leftAt` khác null, `status` vẫn `JOINED`.
  - `leaveMeeting_NoParticipant_NotFound`: → `AppException` 404.
  - `leaveMeeting_ArchivedProject_StillAllowed`: `verify(projectSecurityService, never()).requireWritable(any())`.
  - `MeetingControllerTest.joinMeeting_Success` đổi sang `MeetingJoinResponse`, kiểm `$.data.jwt`, `$.data.domain`; thêm `leaveMeeting_Success`.
- [ ] **Step 2:** `mvn test -Dtest=MeetingServiceTest,MeetingControllerTest` → FAIL (biên dịch/khẳng định).
- [ ] **Step 3:** Cài theo quyết định (#36 join, #36 tên phòng, #39). Client cũ còn gửi `customRoomName` thì bị bỏ qua (kiểm `fail-on-unknown-properties` đang tắt).
- [ ] **Step 4:** `mvn test` → PASS toàn bộ.
- [ ] **Step 5:** Commit `fix: cấp JWT JaaS khi vào phòng, tên phòng ngẫu nhiên, ghi nhận rời phòng (#36, #39)`.

### Task 3: Frontend phòng họp dùng `MeetingJoinResponse` (#36, #39 frontend)

**Files:**
- Modify: `tntask-frontend/src/features/meeting/types/meeting.types.ts` (thêm `MeetingJoinInfo`, bỏ `customRoomName`)
- Modify: `tntask-frontend/src/features/meeting/api/meetingApi.ts` (`joinMeeting(): Promise<MeetingJoinInfo>`, mới `leaveMeeting(id): Promise<MeetingParticipant>`)
- Modify: `components/MeetingRoomModal.tsx` (prop mới `joinInfo: MeetingJoinInfo | null`; dùng `joinInfo.domain`, `roomName`, `jwt` trong options; nạp script từ `externalApiUrl`; iframe fallback `${roomUrl}${jwt ? '?jwt=' + jwt : ''}#...`; cleanup gọi `meetingApi.leaveMeeting(meeting.id).catch(console.warn)`)
- Modify: `components/ProjectMeetingTab.tsx`, `components/WorkspaceMeetingHub.tsx` (state `activeRoom: { meeting, joinInfo } | null`; mọi chỗ mở phòng — nút vào phòng, sau khi tạo, từ modal chi tiết — đi qua một hàm `openRoom(meeting)` = `joinMeeting` rồi set state; lỗi → `alert(message)` như hiện có)
- Modify: `components/CreateMeetingModal.tsx` (bỏ ô tên phòng tùy chỉnh)

**Interfaces:**
- Consumes: Task 2 JSON `MeetingJoinResponse`.

```ts
export interface MeetingJoinInfo {
  participant: MeetingParticipant;
  domain: string;
  roomName: string;
  jwt: string | null;
  externalApiUrl: string;
  roomUrl: string;
}
```

- [ ] **Step 1:** Cài các thay đổi trên. Script Jitsi: nếu `window.JitsiMeetExternalAPI` đã có thì dùng lại (API giống nhau giữa hai domain). Chuỗi mới (nếu có) qua i18n.
- [ ] **Step 2:** `npm run build` → qua.
- [ ] **Step 3:** Kiểm tay (JaaS đã cấu hình): tạo cuộc họp ở tab project → phòng mở trên `8x8.vc`, không hỏi đăng nhập; cuộc họp chuyển `ONGOING`; đóng phòng → chi tiết cuộc họp có `leftAt`; mở `https://8x8.vc/{appId}/{room}` không có jwt ở tab ẩn danh → bị từ chối.
- [ ] **Step 4:** Commit `fix: phòng họp nhúng JaaS bằng JWT, tab project gọi join/leave (#36, #39)`.

### Task 4: Xác thực: Google `aud`, mật khẩu đăng ký, refresh token (#5, #6, #7)

**Files:**
- Modify: `modules/auth/service/GoogleAuthService.java` (constructor nhận `@Value("${google.client-id:}") String clientId`; `@PostConstruct` log warn khi rỗng; `checkTokenInfo` package-private)
- Modify: `modules/auth/dto/RegisterRequest.java`, `modules/auth/service/AuthServiceImpl.java` (`register`)
- Modify: `tntask-frontend/src/shared/lib/api-client.ts`
- Modify (local, không commit): `tntask-backend/.env` thêm `GOOGLE_CLIENT_ID`
- Test: Create `tntask-backend/src/test/java/com/tntask/modules/auth/service/GoogleAuthServiceTest.java`; Modify `AuthServiceTest`

- [ ] **Step 1:** Viết test:
  - `GoogleAuthServiceTest.verifyIdToken_NoClientId_ServiceUnavailable`: `new GoogleAuthService("")` → `AppException` có status `SERVICE_UNAVAILABLE` (không gọi mạng).
  - `checkTokenInfo_AudMismatch_Unauthorized`: clientId `a`, `aud=b`, `email_verified="true"` → `UnauthorizedException`.
  - `checkTokenInfo_EmailNotVerified_Unauthorized`; `checkTokenInfo_Valid_Passes`.
  - `AuthServiceTest.register_WeakPassword_Rejected`: password `abcdefgh` → `AppException`, `userRepository.save` không được gọi.
- [ ] **Step 2:** `mvn test -Dtest=GoogleAuthServiceTest,AuthServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định (#5, #6). Rồi `api-client.ts` theo quyết định (#7).
- [ ] **Step 4:** `mvn test` PASS, `npm run build` qua. Kiểm tay #7: chạy backend với `JWT_EXPIRATION=60000`, đăng nhập, đợi 1 phút, mở trang có nhiều request → Network chỉ một `/auth/refresh`, các request được gửi lại 200; xóa `tntask_refresh_token` rồi đợi hết hạn → về `/login` một lần. Kiểm tay #5: đăng nhập Google vẫn được khi `.env` có `GOOGLE_CLIENT_ID`.
- [ ] **Step 5:** Commit `fix: bắt buộc GOOGLE_CLIENT_ID, mật khẩu đăng ký theo SRS 7.1, tự làm mới access token (#5, #6, #7)`.

### Task 5: Đóng phiên WebSocket của user bị khóa (#46 một phần)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketSessionRegistry.java`
- Modify: `tntask-backend/src/main/java/com/tntask/config/WebSocketAuthInterceptor.java` (`handleConnect`: xác thực xong → `webSocketSessionRegistry.bindUser(accessor.getSessionId(), userId)`)
- Modify: `modules/admin/service/AdminServiceImpl.java` (`updateUserStatus`; inject `WebSocketSessionRegistry`)
- Test: `WebSocketSessionRegistryTest`, `WebSocketAuthInterceptorTest`, `AdminServiceTest`

**Interfaces:**
- Produces: `void bindUser(String sessionId, UUID userId)` (bỏ qua nếu phiên chưa `register`); `void closeUserSessions(UUID userId)`.

- [ ] **Step 1:** Viết test:
  - `closeUserSessions_ClosesSessionWithoutProjectSubscription`: register session s1 (mock `isOpen()` true), `bindUser(s1, u)`, không subscription → `closeUserSessions(u)` → `verify(s1).close(CloseStatus.POLICY_VIOLATION)`.
  - `closeUserSessions_LeavesOtherUsers`: s2 của user khác không bị đóng.
  - `unregister_RemovesUserBinding`: `unregister(s1)` rồi `closeUserSessions(u)` → không gọi `close`.
  - `WebSocketAuthInterceptorTest.connect_BindsUser`: CONNECT hợp lệ → `verify(registry).bindUser(sessionId, userId)`.
  - `AdminServiceTest.updateUserStatus_lock_closesWebSocketSessions` → `verify(registry).closeUserSessions(targetUserId)`; `updateUserStatus_unlock_doesNotCloseSessions` → `never()`.
- [ ] **Step 2:** `mvn test -Dtest=WebSocketSessionRegistryTest,WebSocketAuthInterceptorTest,AdminServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định (#46).
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: đóng phiên WebSocket đang mở khi khóa tài khoản (#46 một phần)`.

### Task 6: Đóng phiên 8

- [ ] **Step 1:** Người dùng điền `JAAS_APP_ID`, `JAAS_KID`, `JAAS_PRIVATE_KEY` vào `tntask-backend/.env`; app khởi động được; kiểm tay Task 3 Step 3.
- [ ] **Step 2:** `mvn test` và `npm run build` đều qua.
- [ ] **Step 3:** Subagent review toàn bộ diff `fix/auth-meeting` so với `bonus/cleanupprj`; sửa lỗi tìm ra.
- [ ] **Step 4:** `KNOWN_BUGS.md`: chuyển #5, #6, #7, #36 xuống "Đã sửa" (ngày, `fix/auth-meeting`); #39 và #46 sửa mô tả tại chỗ (chỉ giữ phần còn lại) và thêm vào cột "Lỗi" của Phiên 9; cập nhật "Nhóm lỗi cùng gốc" (WebSocket: phần phiên đang mở của #46 đã sửa). Lỗi mới ghi cuối bảng.
- [ ] **Step 5:** Cập nhật `CLAUDE.md`:
  - `auth`: `aud` luôn kiểm, `GOOGLE_CLIENT_ID` rỗng → 503; đăng ký dùng `validatePasswordComplexity`; frontend tự refresh trong `api-client` (bỏ dòng "nothing calls it").
  - `meeting`: viết lại mục Room URL (JaaS JWT, `MeetingJoinResponse`, tên phòng 32 hex, chuyển phòng cũ sang JaaS, fallback dev); organizer `INVITED`; `leave`/`leftAt`; frontend cả hai nơi gọi `join`/`leave`. `Phụ thuộc` thay `config: JaaSProperties` bằng `JaaSTokenService` (đọc `JaaSProperties`).
  - `admin`: `Phụ thuộc` thêm `config: WebSocketSessionRegistry.closeUserSessions`.
  - Root `CLAUDE.md`: thêm `JAAS_KID`/`JAAS_PRIVATE_KEY` vào câu "meetings use Jitsi JaaS".
- [ ] **Step 6:** Đánh dấu ✅ Phiên 8 kèm ngày. Commit `docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên xác thực và phòng họp`. Gộp các commit của `fix/auth-meeting` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 9a: Hiệu năng N+1

> Nhánh `fix/perf-n1` tách từ `bonus/cleanupprj` (đã có Phiên 1–8). Không có migration, không đổi JSON trả về, không đổi frontend. Unit test Mockito không đo được số câu SQL, nên mỗi task kiểm theo hai hướng: hàm lô được gọi **đúng một lần** cho cả danh sách, và hàm theo từng phần tử cũ được gọi **`never()`**. Các test sẵn có đang stub hàm cũ (`ProjectServiceTest`, `SprintServiceTest`, `TaskServiceTest`, `TaskServiceRulesTest`, `ChatServiceTest`, `MeetingServiceTest`, `TaskDeadlineSchedulerTest`, `AdminServiceTest`, `DashboardServiceTest`) phải đổi stub sang hàm lô trong cùng task.

**Quyết định của phiên (cần người dùng duyệt):**
- **Projection dùng chung:** `com.tntask.common.base.IdCountProjection { UUID getId(); long getCount(); }` cho mọi truy vấn đếm `GROUP BY` một id; `com.tntask.modules.task.dto.TaskStatusCountProjection { UUID getGroupId(); String getStatus(); long getCount(); }` cho đếm task theo trạng thái, gộp theo project hoặc sprint. Theo mẫu `dashboard/dto/*Projection` có sẵn. Mọi hàm lô nhận `Collection<UUID>` và chỉ được gọi khi danh sách không rỗng (danh sách rỗng → trả rỗng, không chạm repository).
- **Một nguồn cho task response:** `TaskService.toTaskResponses(List<Task>)` thay cho vòng `map(this::toTaskResponse)`; `toTaskResponse(task)` = `toTaskResponses(List.of(task)).get(0)`. Lọc assignee (ẩn người không còn ACTIVE, trừ task `DONE`) tách thành `public Map<UUID, List<TaskAssigneeResponse>> loadVisibleAssignees(Collection<Task> tasks)` để `SprintService` dùng lại thay vì tự gọi `ProjectMemberRepository` (bỏ phụ thuộc đó khỏi sprint). Thành viên ACTIVE nạp một lần cho mỗi project khác nhau trong danh sách (`ProjectMemberRepository.findActiveUserIdsByProjectId`). `buildTaskDetailResponse` / `toSubtaskResponse` dùng cùng tập đó thay cho `isAssigneeActiveInProject` từng người.
- **Thống kê trạng thái:** `total` = tổng các dòng `GROUP BY status`; trạng thái không có dòng = 0. `ProjectTaskStatsResponse.of` / `SprintTaskStatsResponse.of` giữ nguyên. Các hàm đếm cũ cho một project/sprint (`countBySprintIdAndStatusAndDeletedAtIsNull`, …) **giữ lại** vì dashboard và chỗ khác còn dùng; chỉ đổi đường danh sách. `computeTaskStats(projectId)` / `computeSprintTaskStats(sprintId)` gọi bản lô với một id.
- **Vai trò trong danh sách project:** `getWorkspaceProjects` đã biết `isWorkspaceOwner`; owner → mọi project `PROJECT_MANAGER`; còn lại lấy từ `ProjectMemberRepository.findByUserIdAndProjectIdInAndStatus(userId, ids, ACTIVE)`. Kết quả đúng như `getCurrentUserRole`, chỉ là không hỏi lại từng project.
- **Chat:** thêm `@EntityGraph(attributePaths = "sender")` vào các finder lịch sử/thread/tìm kiếm trả về danh sách tin; reply count, mentions (kèm user), attachments nạp theo lô cho cả trang.
- **Meeting:** `@EntityGraph(attributePaths = {"project", "project.workspace", "organizer"})` cho 4 finder danh sách; `participantCount` lấy từ truy vấn đếm theo lô thay cho `meeting.getParticipants().size()` (không nạp collection). Đường một cuộc họp giữ nguyên.
- **Bộ quét hạn chót (#58):** query `findTasksApproachingDeadline` đã lọc project/workspace còn dùng được, nên bỏ `findAccessibleById` từng task: nạp `projectRepository.findAllById(distinct projectIds)` một lần. Assignee nạp theo lô. Kiểm "còn quyền trong project" bằng `ProjectSecurityService.getUserIdsWithProjectAccess(Project)` (thành viên ACTIVE ∪ owner ACTIVE của workspace), nhớ theo project trong một lần quét. Kiểm cooldown `existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter` vẫn theo từng cặp (giữ nguyên, vì chỉ chạy với task sắp hạn).
- **Admin (#47 phần N+1):** đếm và owner theo lô cho trang hiện tại (`page.getContent()` → ids → map → `new PageImpl<>(rows, pageable, total)`), **giữ đúng ngữ nghĩa đếm hiện tại** (đếm cả project của workspace đã xóa…); sửa số liệu sai của #47 ở Phiên 9c.

## Review Focus

- **Danh sách rỗng:** project không có task/sprint, trang chat rỗng, workspace không có project → không gọi hàm lô với `IN ()`. Test `toTaskResponses_EmptyList_NoQueries` (Task 1), `getWorkspaceProjects_NoProjects_NoCountQueries` (Task 3).
- **Assignee đã bị loại, trên task `DONE` và task chưa `DONE` trong cùng một danh sách:** task `DONE` vẫn hiện, task chưa xong thì ẩn. Test `toTaskResponses_HidesRemovedAssigneeExceptDone` (Task 1), `getSprintDetail_HidesRemovedAssigneeExceptDone` (Task 2).
- **Trạng thái không có task:** project chỉ có task `TODO` → `done=0`, `completionPercent=0`, không `NullPointerException` khi map thiếu khóa. Test `getWorkspaceProjects_StatsFromGroupedCounts` (Task 3).
- **Workspace owner không có dòng `project_member`:** vẫn nhận nhắc hạn chót và vẫn là `PROJECT_MANAGER` trong danh sách project. Test `scan_WorkspaceOwnerAssignee_Reminded` (Task 6), `getWorkspaceProjects_OwnerIsManagerEverywhere` (Task 3).
- **Sự kiện WebSocket cho một task** vẫn ra đúng `TaskResponse` như trước (đi qua `toTaskResponses` một phần tử). Test sẵn có của `createTask`/`updateTaskStatus` trong `TaskServiceTest` phải còn qua sau khi đổi stub (Task 1).

---

### Task 1: Task response theo lô (#24)

**Files:**
- Create: `tntask-backend/src/main/java/com/tntask/common/base/IdCountProjection.java`
- Create: `tntask-backend/src/main/java/com/tntask/modules/task/dto/SubtaskCountProjection.java` (`UUID getTaskId(); long getTotal(); long getDone();`)
- Modify: `modules/task/repository/TaskAssigneeRepository.java` (`findByTaskIdInWithUser(Collection<UUID> taskIds)`, `JOIN FETCH ta.user`)
- Modify: `modules/task/repository/SubtaskRepository.java` (`countTotalAndDoneByTaskIdIn(Collection<UUID>)`: `SELECT s.task.id AS taskId, COUNT(s) AS total, SUM(CASE WHEN s.status = 'DONE' THEN 1 ELSE 0 END) AS done … GROUP BY s.task.id`)
- Modify: `modules/task/repository/TaskDependencyRepository.java` (`countByTaskIdIn(Collection<UUID>)` → `List<IdCountProjection>`)
- Modify: `modules/project/repository/ProjectMemberRepository.java` (`Set<UUID> findActiveUserIdsByProjectId(UUID projectId)`)
- Modify: `modules/task/service/TaskService.java` (`toTaskResponses`, `loadVisibleAssignees`, `toTaskResponse`, `buildTaskDetailResponse`, `toSubtaskResponse`, `getProjectTasks` và mọi chỗ map danh sách)
- Test: `TaskServiceTest`, `TaskServiceRulesTest`

**Interfaces:**
- Produces: `List<TaskResponse> toTaskResponses(List<Task> tasks)` (package-private); `public Map<UUID, List<TaskAssigneeResponse>> loadVisibleAssignees(Collection<Task> tasks)` (khóa = taskId; task không có assignee → danh sách rỗng); `IdCountProjection`; `ProjectMemberRepository.findActiveUserIdsByProjectId`.

- [ ] **Step 1:** Viết test trong `TaskServiceTest`:
  - `toTaskResponses_BatchesQueries`: 3 task cùng project, 2 task có sprint (cùng id) → `verify(taskAssigneeRepository).findByTaskIdInWithUser(...)` 1 lần, `verify(projectMemberRepository).findActiveUserIdsByProjectId(projectId)` 1 lần, `verify(sprintRepository).findAllById(...)` 1 lần; `never()` cho `findByTaskIdWithUser`, `countByTaskId`, `countByTaskIdAndStatus`, `findByTaskIdWithDependsOnTask`, `existsByProjectIdAndUserIdAndStatus`, `sprintRepository.findById`. Kết quả: `totalSubtasks`/`doneSubtasks`/`dependencyCount`/`sprintName` đúng theo projection đã stub, thứ tự giữ như đầu vào.
  - `toTaskResponses_HidesRemovedAssigneeExceptDone`: user u2 không thuộc tập ACTIVE; task `TODO` có u1, u2 → chỉ u1; task `DONE` có u2 → u2.
  - `toTaskResponses_EmptyList_NoQueries` → `verifyNoInteractions(taskAssigneeRepository, subtaskRepository, taskDependencyRepository, sprintRepository)`.
  - `toTaskResponses_TaskWithoutCounts_Zero`: không có dòng projection → `0`.
- [ ] **Step 2:** `mvn test -Dtest=TaskServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Một nguồn cho task response". Đổi stub của các test cũ sang hàm lô.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `perf: gom truy vấn khi dựng danh sách task (#24)`.

### Task 2: Sprint theo lô (#15 phần sprint)

**Files:**
- Create: `modules/task/dto/TaskStatusCountProjection.java`
- Modify: `modules/task/repository/TaskRepository.java` (`countByStatusGroupedBySprintIdIn(Collection<UUID> sprintIds)`: `SELECT t.sprintId AS groupId, t.status AS status, COUNT(t) AS count … deletedAt IS NULL … GROUP BY t.sprintId, t.status`)
- Modify: `modules/sprint/service/SprintService.java` (`getProjectSprints`, `getSprintDetail`, `getProjectBacklog`, `toTaskResponse`, `computeSprintTaskStats`; bỏ `ProjectMemberRepository`, `TaskAssigneeRepository`)
- Test: `SprintServiceTest`

**Interfaces:**
- Consumes: Task 1 `TaskService.loadVisibleAssignees`.
- Produces: `TaskStatusCountProjection`; helper riêng `Map<UUID, SprintTaskStatsResponse> computeSprintTaskStats(Collection<UUID> sprintIds)`.

- [ ] **Step 1:** Viết test:
  - `getProjectSprints_StatsInOneQuery`: 3 sprint → `countByStatusGroupedBySprintIdIn` 1 lần, `never()` `countBySprintIdAndStatusAndDeletedAtIsNull` và `countBySprintIdAndDeletedAtIsNull`; sprint có dòng `TODO=2, DONE=1` → `total=3`, `done=1`; sprint không có dòng → mọi số là 0.
  - `getSprintDetail_HidesRemovedAssigneeExceptDone`: stub `taskService.loadVisibleAssignees` → assignees trong `SprintTaskResponse` lấy đúng từ map; `verify(taskService).loadVisibleAssignees(...)` 1 lần.
  - `getProjectBacklog_UsesBatchAssignees`: tương tự cho Backlog.
- [ ] **Step 2:** `mvn test -Dtest=SprintServiceTest` → FAIL.
- [ ] **Step 3:** Cài; đổi stub của test cũ.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `perf: gom truy vấn thống kê và assignee của Sprint (#15)`.

### Task 3: Danh sách project theo lô (#15 phần project)

**Files:**
- Modify: `TaskRepository` (`countByStatusGroupedByProjectIdIn(Collection<UUID>)` → `TaskStatusCountProjection`; `countOverdueGroupedByProjectIdIn(Collection<UUID>, LocalDate)` → `IdCountProjection`, cùng điều kiện với `countOverdueTasksByProjectId`)
- Modify: `modules/sprint/repository/SprintRepository.java` (`countByStatusGroupedByProjectIdIn(Collection<UUID>, SprintStatus)` → `IdCountProjection`)
- Modify: `ProjectMemberRepository` (`countActiveGroupedByProjectIdIn(Collection<UUID>)` → `IdCountProjection`; `findByUserIdAndProjectIdInAndStatus(UUID, Collection<UUID>, ProjectMemberStatus)`)
- Modify: `modules/project/service/ProjectService.java` (`getWorkspaceProjects`, `toSummaryResponse`, `computeTaskStats`)
- Test: `ProjectServiceTest`

**Interfaces:**
- Consumes: Task 1 `IdCountProjection`, Task 2 `TaskStatusCountProjection`.
- Produces: `ProjectMemberRepository.countActiveGroupedByProjectIdIn` (Task 7 dùng lại).

- [ ] **Step 1:** Viết test:
  - `getWorkspaceProjects_StatsFromGroupedCounts`: 2 project; p1 có `TODO=2, DONE=2`, overdue 1, 1 sprint ACTIVE, 3 member; p2 không có dòng nào → p1 `taskStats.total=4`, `done=2`, `completionPercent=50`, `overdueTasksCount=1`, `activeSprintsCount=1`, `memberCount=3`; p2 toàn 0. Mỗi hàm lô 1 lần; `never()` `countByProjectIdAndStatusAndDeletedAtIsNull`, `countByProjectIdAndStatus`, `projectSecurityService.getCurrentUserRole`.
  - `getWorkspaceProjects_OwnerIsManagerEverywhere`: owner → mọi `currentUserRole = PROJECT_MANAGER`, không gọi `findByUserIdAndProjectIdInAndStatus`.
  - `getWorkspaceProjects_MemberRolesFromBatch`: không phải owner, dòng member của p1 là `PROJECT_MEMBER` → p1 `PROJECT_MEMBER`, p2 (không có dòng) `null`.
  - `getWorkspaceProjects_NoProjects_NoCountQueries` → `verifyNoInteractions(taskRepository, sprintRepository)`.
- [ ] **Step 2:** `mvn test -Dtest=ProjectServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Thống kê trạng thái" và "Vai trò trong danh sách project". `toDetailResponse` (một project) dùng bản lô với một id.
- [ ] **Step 4:** `mvn test` → PASS (kể cả `DashboardServiceTest`, vì dashboard dùng `ProjectTaskStatsResponse.of`).
- [ ] **Step 5:** Commit `perf: gom truy vấn đếm của danh sách project (#15)`.

### Task 4: Lịch sử chat theo lô (#34 phần N+1)

**Files:**
- Modify: `modules/chat/repository/ChatMessageRepository.java` (`@EntityGraph(attributePaths = "sender")` trên 5 finder `findBy…OrderBySentAt…` và finder tìm kiếm; `countRepliesGroupedByParentIdIn(Collection<UUID>)` → `IdCountProjection`)
- Modify: `ChatMentionRepository` (`findByChatMessageIdInWithUser(Collection<UUID>)`, `JOIN FETCH m.user`), `FileAttachmentRepository` (`findByChatMessageIdIn(Collection<UUID>)`)
- Modify: `modules/chat/service/ChatServiceImpl.java` (`mapToChatMessageResponses(List<ChatMessage>)` thay cho mọi `map(this::mapToChatMessageResponse)`; bản một tin dùng bản lô)
- Test: `ChatServiceTest`

- [ ] **Step 1:** Viết test:
  - `getProjectMessages_BatchesPerPage`: slice 3 tin; tin 1 có 2 reply, tin 2 có 1 mention, tin 3 có 1 attachment → response đúng `replyCount`/`mentions`/`attachments`; 3 hàm lô mỗi hàm 1 lần; `never()` `countByParentMessageId`, `findByChatMessageId` (cả hai repo).
  - `getThreadReplies_EmptyThread_NoBatchQueries`.
- [ ] **Step 2:** `mvn test -Dtest=ChatServiceTest` → FAIL.
- [ ] **Step 3:** Cài; đổi stub của test cũ.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `perf: gom truy vấn khi tải lịch sử chat (#34)`.

### Task 5: Danh sách cuộc họp theo lô (#41 phần N+1)

**Files:**
- Modify: `modules/meeting/repository/MeetingRepository.java` (`@EntityGraph(attributePaths = {"project", "project.workspace", "organizer"})` trên `findByProjectIdOrderByScheduledTimeDesc`, `findByProjectIdAndStatusOrderByScheduledTimeDesc`, `findAccessibleByWorkspaceId`, `findAccessibleByWorkspaceIdAndStatus`)
- Modify: `MeetingParticipantRepository` (`countGroupedByMeetingIdIn(Collection<UUID>)` → `IdCountProjection`)
- Modify: `MeetingServiceImpl` (`getProjectMeetings`, `getWorkspaceMeetings`, `mapToResponse(Meeting, MeetingTranscript, int participantCount)`)
- Test: `MeetingServiceTest`

- [ ] **Step 1:** Viết test `getProjectMeetings_ParticipantCountFromBatch`: 2 cuộc họp, `participants` của entity để rỗng, projection trả 3 và 1 → `participantCount` là 3 và 1; `countGroupedByMeetingIdIn` 1 lần. `getWorkspaceMeetings_ParticipantCountFromBatch` tương tự.
- [ ] **Step 2:** `mvn test -Dtest=MeetingServiceTest` → FAIL.
- [ ] **Step 3:** Cài. Đường một cuộc họp (`mapToResponse(Meeting)`) giữ `getParticipants().size()`.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `perf: nạp sẵn project/organizer và đếm người tham gia theo lô cho danh sách cuộc họp (#41)`.

### Task 6: Bộ quét hạn chót theo lô (#58)

**Files:**
- Modify: `modules/task/scheduler/TaskDeadlineScheduler.java`
- Modify: `modules/project/service/ProjectSecurityService.java` (mới `getUserIdsWithProjectAccess`)
- Test: `TaskDeadlineSchedulerTest`, `ProjectSecurityServiceTest`

**Interfaces:**
- Consumes: Task 1 `TaskAssigneeRepository.findByTaskIdInWithUser`, `ProjectMemberRepository.findActiveUserIdsByProjectId`.
- Produces: `Set<UUID> ProjectSecurityService.getUserIdsWithProjectAccess(Project project)` = thành viên ACTIVE ∪ owner ACTIVE của workspace (dùng cùng truy vấn owner mà `isWorkspaceOwner` đang dùng).

- [ ] **Step 1:** Viết test:
  - `ProjectSecurityServiceTest.getUserIdsWithProjectAccess_IncludesOwner`: member {u1}, owner u0 → {u0, u1}.
  - `TaskDeadlineSchedulerTest.scan_BatchesProjectsAndAssignees`: 3 task thuộc 2 project → `projectRepository.findAllById` 1 lần, `findByTaskIdInWithUser` 1 lần, `getUserIdsWithProjectAccess` 1 lần mỗi project; `never()` `findAccessibleById`, `findByTaskIdWithUser`, `getCurrentUserRole`.
  - `scan_WorkspaceOwnerAssignee_Reminded`: assignee nằm trong tập (là owner) → `createNotification` được gọi.
  - `scan_RemovedAssignee_Skipped`: assignee ngoài tập → không thông báo, không email.
- [ ] **Step 2:** `mvn test -Dtest=TaskDeadlineSchedulerTest,ProjectSecurityServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Bộ quét hạn chót"; đổi stub của test cũ.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `perf: bộ quét hạn chót nạp project và assignee theo lô (#58)`.

### Task 7: Danh sách admin theo lô (#47 phần N+1)

**Files:**
- Modify: `modules/workspace/repository/WorkspaceMemberRepository.java` (`countActiveGroupedByUserIdIn(Collection<UUID>)`, `countActiveGroupedByWorkspaceIdIn(Collection<UUID>)` → `IdCountProjection`; `findByWorkspaceIdInAndRoleAndStatusWithUser(Collection<UUID>, WorkspaceRole, MemberStatus)`)
- Modify: `ProjectMemberRepository` (`countActiveGroupedByUserIdIn(Collection<UUID>)`)
- Modify: `modules/project/repository/ProjectRepository.java` (`countNotDeletedGroupedByWorkspaceIdIn(Collection<UUID>)`)
- Modify: `TaskRepository` (`countNotDeletedGroupedByProjectIdIn(Collection<UUID>)`)
- Modify: `modules/admin/service/AdminServiceImpl.java` (`getUsers`, `getWorkspaces`, `getProjects`)
- Test: `AdminServiceTest`

**Interfaces:**
- Consumes: Task 3 `ProjectMemberRepository.countActiveGroupedByProjectIdIn`.

- [ ] **Step 1:** Viết test:
  - `getUsers_CountsInBatch`: trang 2 user → `workspaceCount`/`projectCount` đúng theo projection; mỗi hàm lô 1 lần; `never()` `countByUserIdAndStatus` (cả hai repo). `totalElements` giữ nguyên như page gốc.
  - `getWorkspaces_OwnerAndCountsInBatch`: workspace không có owner → `ownerName = "Chưa có chủ sở hữu"`; `never()` `findFirstByWorkspaceIdAndRoleAndStatus`.
  - `getProjects_CountsInBatch`.
- [ ] **Step 2:** `mvn test -Dtest=AdminServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Admin". `getWorkspaceDetail` / `getProjectDetail` (một dòng) giữ nguyên.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `perf: gom truy vấn đếm của danh sách admin (#47)`.

### Task 8: Đóng phiên 9a

- [ ] **Step 1:** `mvn test` và `npm run build` đều qua. Kiểm tay: chạy `mvn spring-boot:run` với `logging.level.org.hibernate.SQL=debug`, mở danh sách project, Kanban, Sprint, chat, cuộc họp, trang admin → số câu SQL mỗi request không tăng theo số dòng.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/perf-n1` so với `bonus/cleanupprj`; sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #15, #24, #58 xuống "Đã sửa" (ngày, `fix/perf-n1`); bỏ phần N+1 khỏi mô tả của #34, #41, #47. Thêm mục **"Hạn chế đã chấp nhận (ghi vào KLTN)"** trước mục "Đã sửa", chuyển vào đó: #40, #48 (cả dòng), phần AI của #34, phần còn lại của #39, phần điều hướng của #45; bỏ các phần này khỏi dòng gốc. Cập nhật "Nhóm lỗi cùng gốc". Lỗi mới ghi cuối bảng.
- [ ] **Step 4:** Cập nhật `CLAUDE.md`: `sprint` (`Phụ thuộc`: bỏ `ProjectMemberRepository`, `TaskAssigneeRepository`; thêm `TaskService.loadVisibleAssignees`; mục Responses: thống kê bằng một truy vấn gộp), `task` (`Được dùng bởi`: sprint `loadVisibleAssignees`; scheduler dùng `getUserIdsWithProjectAccess`), `project` (bỏ câu "computed with several count queries per project"; `Được dùng bởi` thêm `getUserIdsWithProjectAccess` cho scheduler, `countActiveGroupedByProjectIdIn` cho admin), cùng `admin`, `chat`, `meeting` nếu có câu nói về cách nạp dữ liệu.
- [ ] **Step 5:** Đánh dấu ✅ Phiên 9a kèm ngày. Commit `docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên hiệu năng N+1`. Gộp các commit của `fix/perf-n1` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 9b: Log, thông báo, audit admin

> Nhánh `fix/side-effects` tách từ `bonus/cleanupprj` (đã có Phiên 1–9a). Một migration mới `V9__admin_audit_log.sql`. Chuỗi hiển thị **mới** ở frontend đi qua i18n; i18n các chuỗi cũ của `features/meeting|notification|activitylog` để Phiên 9d. `title`/`content` thông báo vẫn do backend soạn bằng tiếng Việt (phần 3.10.4 đã ghi vào "Hạn chế").

**Quyết định của phiên (cần người dùng duyệt):**
- **Sau commit dùng chung:** `com.tntask.common.tx.AfterCommit.run(Runnable)`: có transaction synchronization thì đăng ký `afterCommit`, không có (unit test, code ngoài giao dịch) thì chạy ngay; lỗi trong action chỉ `log.warn`, không ném ra. Rollback → action không chạy. `WebSocketSessionRegistry.runAfterCommit` chuyển sang dùng nó.
- **Activity log (#44):** `ActivityLogService.log(...)` giữ chữ ký, bỏ `@Async`/`@Transactional` trên nó; nó gói tham số thành record `ActivityLogCommand` rồi `AfterCommit.run(() -> activityLogExecutor.execute(() -> activityLogWriter.write(cmd)))`. Ghi thật nằm ở bean mới `ActivityLogWriter.write(ActivityLogCommand)` (`@Transactional(propagation = REQUIRES_NEW)`, giữ các kiểm tra null / không thấy user hiện có, bắt mọi exception). `activityLogExecutor` đổi sang `CallerRunsPolicy`: hàng đợi đầy thì ghi trên luồng gọi (đã sau commit, nên không làm hỏng nghiệp vụ, không mất log). `execute` vẫn bọc try/catch `RejectedExecutionException` (executor đã shutdown) → `log.warn`.
- **Thông báo (#45, #46):** `createNotification` vẫn lưu trong giao dịch của nơi gọi; đẩy WebSocket đi qua `AfterCommit.run`. Người nhận không tồn tại hoặc `LOCKED` → không lưu, không đẩy, trả `null` (nơi gọi hiện không dùng giá trị trả về). Module notification thêm phụ thuộc `UserRepository`.
- **Tài khoản bị khóa (#46):** vẫn là thành viên ACTIVE (FR-ADMIN-02 giữ dữ liệu), nhưng không được **thêm mới** vào đâu: giao task (`TaskService.resolveActiveProjectUser` → 400 "Không thể giao việc cho tài khoản đã bị khóa"), thêm vào project (`ProjectService.addMember` → 400 "Không thể thêm tài khoản đã bị khóa vào dự án"), mời họp (`MeetingServiceImpl.requireInviteesInProject` → 400 "Không thể mời tài khoản đã bị khóa"), AI chọn assignee (`resolveAssigneeUserId` bỏ ứng viên `LOCKED`). Assignee cũ giữ nguyên. Bộ quét hạn chót bỏ assignee `LOCKED` (không thông báo, không email).
- **WebSocket khi khóa/xóa (#46):** `deleteUser` gọi `webSocketSessionRegistry.closeUserSessions(targetUserId)` (sau commit). Khe CONNECT: sau `bindUser`, `handleConnect` nạp lại user (`customUserDetailsService.loadUserById`); nếu giờ đã khóa / không còn → `webSocketSessionRegistry.unbindUser(sessionId)` rồi ném 401 như nhánh khóa. Lệnh đóng chạy sau commit, nên CONNECT bind trước lúc đó bị đóng, bind sau lúc đó thấy trạng thái mới.
- **Audit admin (#46):** bảng `admin_audit_log` (`id UUID PK`, `admin_id UUID NULL REFERENCES users ON DELETE SET NULL`, `admin_email VARCHAR(255) NOT NULL` (ảnh chụp), `action VARCHAR(50) NOT NULL`, `target_type VARCHAR(30) NOT NULL` (`USER|WORKSPACE|PROJECT`), `target_id UUID NOT NULL` (không FK, user có thể đã xóa), `target_name VARCHAR(255)`, `detail TEXT`, `created_at TIMESTAMPTZ NOT NULL DEFAULT now()`, index `(created_at DESC)`). Enum `AdminAuditAction`: `USER_LOCKED, USER_UNLOCKED, USER_ROLE_CHANGED, USER_DELETED, WORKSPACE_SUSPENDED, WORKSPACE_UNSUSPENDED, PROJECT_SUSPENDED, PROJECT_UNSUSPENDED`. Ghi **đồng bộ trong cùng giao dịch** (audit rollback cùng thao tác). `GET /admin/audit-logs?action=&page=&size=` (size 1..100, mặc định 20, mới nhất trước) trả `Page<AdminAuditLogResponse>`.
- **Luôn còn SYSTEM_ADMIN (#46):** khi hạ quyền, khóa hoặc xóa một user đang là `SYSTEM_ADMIN`: `userRepository.findBySystemRoleForUpdate(SYSTEM_ADMIN)` (`@Lock(PESSIMISTIC_WRITE)`, `ORDER BY id`) rồi đếm admin `ACTIVE` khác target; 0 → 409 "Hệ thống phải còn ít nhất một Quản trị viên hệ thống đang hoạt động". Hai admin hạ nhau cùng lúc: giao dịch sau chờ khóa, đọc lại (READ COMMITTED) thấy chỉ còn target → bị từ chối. Thăng quyền / mở khóa không khóa hàng.
- **Thông báo cho người bị ảnh hưởng bởi admin:** đổi vai trò hệ thống → `SYSTEM_ROLE_CHANGED` cho target; mở khóa → `ACCOUNT_UNLOCKED`; tạm khóa/mở workspace → `WORKSPACE_SUSPENDED|WORKSPACE_UNSUSPENDED` cho mọi thành viên ACTIVE của workspace (`resourceType WORKSPACE`); project → `PROJECT_SUSPENDED|PROJECT_UNSUSPENDED` cho `getUserIdsWithProjectAccess` (`resourceType PROJECT`). Khóa và xóa không thông báo (người đó không đăng nhập được).
- **Activity log còn thiếu (#44):** thêm `PROJECT_CREATED, PROJECT_UPDATED, PROJECT_ARCHIVED, PROJECT_UNARCHIVED, PROJECT_DELETED` (`PROJECT` / projectId), `SPRINT_UPDATED`, `AI_PROPOSAL_REJECTED` (`AI_SUGGESTION` / id gợi ý), `MEETING_CREATED, MEETING_UPDATED, MEETING_STARTED, MEETING_CANCELLED, MEETING_ENDED, MEETING_TRANSCRIPT_SUBMITTED` (`MEETING` / meetingId). Dùng `TASK_UNASSIGNED` cho mỗi người bị gỡ trong `updateTaskAssignees`. `AI_PROPOSAL_CONFIRMED` giữ `resourceType AI_SUGGESTION` (chip "AI" vẫn lọc được) nhưng `resourceId` = **id task mới tạo**, `description` ghi id gợi ý, nên lịch sử task thấy nguồn gốc (dòng cũ giữ nguyên). **Không** log từng tin nhắn chat (FR-LOG-01 không liệt kê, quá nhiều dòng); ghi lý do vào CLAUDE.md của activitylog. Gán task vào sprint và dependency đã có log (Phiên 5).
- **Meeting (#41):** `scheduledTime` trước `now − 5 phút` → 400 "Thời gian cuộc họp không được ở quá khứ" (create, và update khi có gửi `scheduledTime`; 5 phút dành cho "họp ngay"). Gỡ người mời: `DELETE /meetings/{id}/participants/{userId}`, `requireOrganizerOrManager` + `requireWritable`, chỉ khi `SCHEDULED` (khác → 400 "Chỉ gỡ được người mời khi cuộc họp chưa bắt đầu"), không gỡ organizer (400 "Không thể gỡ người tổ chức khỏi cuộc họp"), không có dòng → 404 "Người này không có trong danh sách mời". WebSocket `/topic/project/{pid}/meetings` thêm `MEETING_CREATED, MEETING_UPDATED, MEETING_STARTED` (lần join đầu `SCHEDULED → ONGOING`), dạng `{eventType, meetingId, projectId}`; mọi sự kiện meeting (cả 2 cái cũ) gửi qua `AfterCommit.run`. Thông báo: người mời thêm khi update → `MEETING_INVITATION`; hủy → `MEETING_CANCELLED`, kết thúc → `MEETING_ENDED` cho mọi participant trừ người thao tác.
- **Thông báo còn thiếu (#45):**
  - `AI_SUGGESTION_PENDING`: sau khi trích xuất (chat hoặc meeting) lưu ≥ 1 gợi ý `PENDING`, gửi **một** thông báo cho mỗi người quản lý (thành viên ACTIVE vai trò `PROJECT_MANAGER` ∪ OWNER ACTIVE của workspace) trừ người bấm trích xuất; `resourceType CHAT_MESSAGE` / `MEETING`, `resourceId` = id tin / cuộc họp. Helper mới `ProjectSecurityService.getManagerUserIds(Project): Set<UUID>`.
  - `WORKSPACE_INVITATION`: `inviteMember` khi email thuộc user đã đăng ký; `resourceType WORKSPACE_INVITATION`, `resourceId` = id lời mời.
  - `PROJECT_ROLE_CHANGED` (`ProjectService.updateMemberRole`, `resourceType PROJECT`) và `WORKSPACE_ROLE_CHANGED` (`WorkspaceMemberService.changeMemberRole`, `resourceType WORKSPACE`) cho người bị đổi.
  - `TASK_OVERDUE`: `TaskDeadlineScheduler.scanAndNotifyOverdue` dùng `taskRepository.findOverdueTasks(today)` (deadline < today, chưa `DONE`, cùng bộ lọc project/workspace như `findTasksApproachingDeadline`); mỗi (user, task) **một lần duy nhất** (`NotificationRepository.existsByUserIdAndTypeAndResourceId`); chỉ in-app, không email.
  - `MEETING_STARTING_SOON`: scheduler mới `modules/meeting/scheduler/MeetingReminderScheduler` (cron `app.scheduling.meeting-reminder.cron`, mặc định `0 */5 * * * *`; `app.scheduling.meeting-reminder.minutes-ahead` mặc định 15; `app.scheduling.meeting-reminder.enabled` mặc định true; biến môi trường `MEETING_REMINDER_*` theo kiểu `DEADLINE_REMINDER_*`). Lấy cuộc họp `SCHEDULED` có `scheduledTime ∈ (now, now + minutesAhead]` của project không xóa/lưu trữ/tạm khóa; gửi cho participant còn trong `getUserIdsWithProjectAccess`, mỗi (user, meeting) một lần.
  - Các phương thức quét ghi thông báo dùng `@Transactional` (không `readOnly`), vì `createNotification` tham gia giao dịch của scheduler. Nếu `scanAndRemindApproachingDeadlines` đang `readOnly` mà thông báo không được lưu thì sửa luôn và ghi vào `KNOWN_BUGS.md` như lỗi phát hiện trong phiên.
- **Frontend:** `NotificationType` + icon cho type mới; `HomePage.handleNotificationNavigate`: `WORKSPACE` / `WORKSPACE_INVITATION` → `overview` (nơi có `PendingInvitationsBanner`). `ActivityAction` + nhãn/icon cho action mới, chip lọc thêm `PROJECT`, `MEETING`. `ProjectMeetingTab` nghe `/topic/project/{pid}/meetings` và tải lại danh sách khi có sự kiện (`WorkspaceMeetingHub` không nghe — một hook mỗi topic, số project thay đổi; ghi vào CLAUDE.md). `MeetingDetailModal`: nút gỡ người mời. Admin: trang `AdminAuditLogPage` (route `/admin/audit-logs`, mục menu trong `AdminLayout`), bảng thời gian / admin / hành động / đối tượng / chi tiết, lọc theo action, phân trang. Mọi chuỗi mới qua i18n (`notification`, `activitylog`, `meeting`, `admin`).

## Review Focus

- **Rollback sau khi đã gọi log / thông báo:** thao tác ném lỗi sau `activityLogService.log` / `createNotification` → không có dòng log, không có push. Test `log_RollbackDoesNotWrite`, `createNotification_PushOnlyAfterCommit` (Task 1).
- **Hàng đợi log đầy:** `execute` không bao giờ ném về nơi gọi; với `CallerRunsPolicy` log vẫn được ghi. Test `log_ExecutorRejects_DoesNotThrow`, `activityLogExecutor_UsesCallerRuns` (Task 1).
- **Hai admin hạ quyền nhau / admin cuối bị admin khác khóa:** luôn còn ≥ 1 `SYSTEM_ADMIN` ACTIVE. Test `updateSystemRole_LastActiveAdmin_Conflict`, `updateUserStatus_LockLastActiveAdmin_Conflict`, `deleteUser_LastActiveAdmin_Conflict`, `updateSystemRole_OtherAdminRemains_Ok` (Task 3).
- **"Họp ngay":** `scheduledTime` vài giây trước lúc server nhận vẫn được; 10 phút trước thì 400; update không gửi `scheduledTime` thì không kiểm. Test `createMeeting_ScheduledJustNow_Ok`, `createMeeting_ScheduledInPast_BadRequest`, `updateMeeting_NoScheduledTime_SkipsPastCheck` (Task 6).
- **Thông báo không trùng, không gửi cho người hết quyền:** quét quá hạn / sắp họp hai lần không gửi lại; assignee/participant đã bị loại hoặc `LOCKED` không nhận; người bấm trích xuất không tự nhận `AI_SUGGESTION_PENDING`. Test `scanOverdue_SecondRun_NoDuplicate`, `scanOverdue_LockedAssignee_Skipped`, `remind_RemovedParticipant_Skipped`, `extract_NotifiesManagersExceptActor` (Task 7).

---

### Task 1: Hạ tầng sau commit cho log và thông báo (#44, #45 phần đẩy sau commit)

**Files:**
- Create: `tntask-backend/src/main/java/com/tntask/common/tx/AfterCommit.java`
- Create: `modules/activitylog/service/ActivityLogCommand.java` (record `userId, projectId, action, resourceType, resourceId, resourceName, description`), `modules/activitylog/service/ActivityLogWriter.java`
- Modify: `modules/activitylog/service/ActivityLogServiceImpl.java`, `config/AsyncConfig.java`, `config/WebSocketSessionRegistry.java` (`runAfterCommit` → `AfterCommit.run`)
- Modify: `modules/notification/service/NotificationServiceImpl.java`
- Test: `common/tx/AfterCommitTest` (mới), `ActivityLogServiceTest`, `ActivityLogWriterTest` (mới), `config/AsyncConfigTest` (mới), `NotificationServiceTest`, `WebSocketSessionRegistryTest` (phải còn qua)

**Interfaces:**
- Produces: `public static void AfterCommit.run(Runnable action)`; `ActivityLogWriter.write(ActivityLogCommand)`; `NotificationService.createNotification` trả `null` khi người nhận không tồn tại / `LOCKED`.

- [ ] **Step 1:** Viết test (synchronization giả: `TransactionSynchronizationManager.initSynchronization()` trong `@BeforeEach`, `clearSynchronization()` trong `@AfterEach`; "commit" = gọi `afterCommit()` của mọi `getSynchronizations()`, "rollback" = chỉ `afterCompletion(STATUS_ROLLED_BACK)`):
  - `AfterCommitTest`: `run_NoSynchronization_RunsNow`, `run_WithSynchronization_RunsOnlyAfterCommit`, `run_Rollback_NeverRuns`, `run_ActionThrows_Swallowed`.
  - `ActivityLogServiceTest`: `log_WritesAfterCommit` (executor giả chạy đồng bộ; trước commit `verifyNoInteractions(writer)`, sau commit `writer.write(cmd)` đúng 7 trường), `log_RollbackDoesNotWrite`, `log_ExecutorRejects_DoesNotThrow` (executor ném `TaskRejectedException`). Test cũ về nhánh null / không thấy user chuyển sang `ActivityLogWriterTest`.
  - `AsyncConfigTest.activityLogExecutor_UsesCallerRuns`: `getThreadPoolExecutor().getRejectedExecutionHandler()` là `ThreadPoolExecutor.CallerRunsPolicy`.
  - `NotificationServiceTest`: `createNotification_PushOnlyAfterCommit` (lưu ngay, `convertAndSend` chỉ sau commit), `createNotification_LockedRecipient_Skipped`, `createNotification_UnknownRecipient_Skipped` (`never()` save / push, trả `null`).
- [ ] **Step 2:** `mvn test -Dtest=AfterCommitTest,ActivityLogServiceTest,ActivityLogWriterTest,AsyncConfigTest,NotificationServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Sau commit dùng chung", "Activity log", "Thông báo". `ActivityLogServiceImpl` nhận `@Qualifier("activityLogExecutor") Executor`. Test của các module khác mock `ActivityLogService` / `NotificationService` nên không đổi.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: ghi log và đẩy thông báo sau commit, executor không làm hỏng nghiệp vụ (#44, #45)`.

### Task 2: Tài khoản bị khóa và khe WebSocket (#46)

**Files:**
- Modify: `modules/task/service/TaskService.java` (`resolveActiveProjectUser`), `modules/project/service/ProjectService.java` (`addMember`), `modules/meeting/service/MeetingServiceImpl.java` (`requireInviteesInProject`), `modules/ai/extraction/service/AiExtractionServiceImpl.java` (`resolveAssigneeUserId`), `modules/task/scheduler/TaskDeadlineScheduler.java`
- Modify: `modules/admin/service/AdminServiceImpl.java` (`deleteUser`), `config/WebSocketAuthInterceptor.java` (`handleConnect`), `config/WebSocketSessionRegistry.java` (`unbindUser`)
- Test: `TaskServiceRulesTest`, `ProjectServiceTest`, `MeetingServiceTest`, `AiExtractionServiceTest`, `TaskDeadlineSchedulerTest`, `AdminServiceTest`, `WebSocketAuthInterceptorTest`, `WebSocketSessionRegistryTest`

**Interfaces:**
- Produces: `WebSocketSessionRegistry.unbindUser(String sessionId)` (bỏ chủ phiên và subscription của phiên, không đóng socket).

- [ ] **Step 1:** Viết test:
  - `createTask_LockedAssignee_BadRequest`, `updateTaskAssignees_AddLockedUser_BadRequest` ("Không thể giao việc cho tài khoản đã bị khóa"); `updateTaskAssignees_KeepsExistingLockedAssignee` (đã có dòng → giữ, không lỗi).
  - `addMember_LockedUser_BadRequest`; `createMeeting_LockedInvitee_BadRequest`.
  - `resolveAssigneeUserId_SkipsLockedCandidate`: tên chỉ khớp một user `LOCKED` → rơi về người chuyển đổi.
  - `scan_LockedAssignee_Skipped`: `never()` `createNotification` và email.
  - `deleteUser_ClosesSessions`: `verify(webSocketSessionRegistry).closeUserSessions(targetId)`.
  - `connect_LockedBetweenCheckAndBind_Rejected`: `loadUserById` lần 1 trả user mở, lần 2 trả user khóa → `AppException` 401, `verify(registry).unbindUser(sessionId)`.
  - `unbindUser_RemovesOwnerAndSubscriptions`: sau `unbindUser`, `closeUserSessions(userId)` không đóng phiên đó.
- [ ] **Step 2:** `mvn test -Dtest=TaskServiceRulesTest,ProjectServiceTest,MeetingServiceTest,AiExtractionServiceTest,TaskDeadlineSchedulerTest,AdminServiceTest,WebSocketAuthInterceptorTest,WebSocketSessionRegistryTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Tài khoản bị khóa" và "WebSocket khi khóa/xóa". Trong `updateTaskAssignees`, lỗi khóa **không** bị nuốt như lỗi "không phải thành viên".
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: không giao việc/mời tài khoản bị khóa, đóng khe WebSocket khi khóa và xóa (#46)`.

### Task 3: Audit log admin, admin cuối cùng, thông báo người bị ảnh hưởng — backend (#46)

**Files:**
- Create: `tntask-backend/src/main/resources/db/migration/V9__admin_audit_log.sql`
- Create: `modules/admin/entity/AdminAuditLog.java` (không kế thừa `BaseEntity`, `@CreationTimestamp createdAt`), `modules/admin/entity/AdminAuditAction.java`, `modules/admin/repository/AdminAuditLogRepository.java` (`findByActionOrderByCreatedAtDesc(AdminAuditAction, Pageable)`, `findAllByOrderByCreatedAtDesc(Pageable)`), `modules/admin/dto/AdminAuditLogResponse.java` (`id, adminId, adminEmail, action, targetType, targetId, targetName, detail, createdAt`)
- Modify: `modules/auth/repository/UserRepository.java` (`@Lock(PESSIMISTIC_WRITE) @Query("SELECT u FROM User u WHERE u.systemRole = :role ORDER BY u.id") List<User> findBySystemRoleForUpdate(SystemRole role)`)
- Modify: `AdminServiceImpl` (`updateUserStatus`, `updateSystemRole`, `deleteUser`, `toggleWorkspaceSuspension`, `toggleProjectSuspension`, `getAuditLogs`), `AdminService`, `AdminController` (`GET /admin/audit-logs`), `WorkspaceMemberRepository` (`findUserIdsByWorkspaceIdAndStatus(UUID, MemberStatus)` nếu chưa có)
- Test: `AdminServiceTest`

**Interfaces:**
- Consumes: Task 1 `createNotification` (người nhận `LOCKED` tự bị bỏ qua).
- Produces: `Page<AdminAuditLogResponse> AdminService.getAuditLogs(AdminAuditAction action, int page, int size)`; JSON `Page` như các danh sách admin khác.

- [ ] **Step 1:** Viết test:
  - `updateUserStatus_Lock_WritesAudit` (`USER_LOCKED`, `targetName` = email target, `adminEmail` đúng); `updateUserStatus_Unlock_NotifiesUser` (`ACCOUNT_UNLOCKED` + audit `USER_UNLOCKED`).
  - `updateSystemRole_WritesAuditAndNotifies` (`detail` chứa vai trò cũ → mới; thông báo `SYSTEM_ROLE_CHANGED`).
  - `deleteUser_WritesAudit` (`USER_DELETED`, `targetName` = email); `deleteUser_FkViolation_StillBadRequest` (thông báo 400 cũ giữ nguyên; audit rollback cùng giao dịch).
  - `updateSystemRole_LastActiveAdmin_Conflict`: target là admin, `findBySystemRoleForUpdate` trả [target] → 409, `never()` save user. `updateSystemRole_OtherAdminRemains_Ok`: trả [actor ACTIVE, target] → OK. `updateUserStatus_LockLastActiveAdmin_Conflict`: trả [actor `LOCKED`, target] → 409. `deleteUser_LastActiveAdmin_Conflict`. `updateSystemRole_PromoteUser_NoLock` → `never()` `findBySystemRoleForUpdate`.
  - `toggleWorkspaceSuspension_NotifiesActiveMembers` (`WORKSPACE_SUSPENDED` cho mỗi thành viên ACTIVE; audit với lý do trong `detail`); `toggleProjectSuspension_NotifiesProjectUsers` (`PROJECT_UNSUSPENDED` khi mở).
  - `getAuditLogs_FilterAndClampSize`: `action` null → `findAllByOrderByCreatedAtDesc`; size 500 → 100.
- [ ] **Step 2:** `mvn test -Dtest=AdminServiceTest` → FAIL.
- [ ] **Step 3:** Viết migration, cài theo quyết định "Audit admin", "Luôn còn SYSTEM_ADMIN", "Thông báo cho người bị ảnh hưởng bởi admin".
- [ ] **Step 4:** `mvn test` → PASS; `mvn spring-boot:run` khởi động được (Flyway chạy V9, `ddl-auto: validate` qua).
- [ ] **Step 5:** Commit `fix: audit log và thông báo cho thao tác admin, luôn còn một quản trị viên (#46)`.

### Task 4: Trang audit log admin — frontend (#46)

**Files:**
- Create: `tntask-frontend/src/features/admin/components/AdminAuditLogPage.tsx`
- Modify: `features/admin/api/adminApi.ts` (`getAuditLogs({action, page, size})`), `features/admin/types/index.ts` (`AdminAuditAction`, `AdminAuditLog`), `features/admin/components/AdminLayout.tsx` (mục menu), `src/app/router.tsx` (`/admin/audit-logs`), `src/i18n/locales/{vi,en}/admin.json` (`admin.audit.*`, nhãn 8 action)

- [ ] **Step 1:** Cài trang theo quyết định "Frontend" (bảng, dropdown action, "Trước/Sau" theo `first`/`last` của `PageResponse`). Lỗi tải hiện bằng chuỗi i18n.
- [ ] **Step 2:** `npm run build` → PASS.
- [ ] **Step 3:** Commit `feat: trang nhật ký quản trị hệ thống (#46)`.

### Task 5: Activity log còn thiếu (#44)

**Files:**
- Modify: `modules/activitylog/entity/ActivityAction.java`, `ProjectService` (`createProject`, `updateProject`, `archiveProject`, `unarchiveProject`, `deleteProject`), `SprintService.updateSprint`, `TaskService.updateTaskAssignees`, `AiExtractionServiceImpl` (`convertSuggestionToTask`, `rejectSuggestion`)
- Test: `ProjectServiceTest`, `SprintServiceTest`, `TaskServiceTest`, `AiExtractionServiceTest`

**Interfaces:**
- Produces: các giá trị `ActivityAction` mới ở quyết định "Activity log còn thiếu" (Task 6, 8 dùng).

- [ ] **Step 1:** Viết test (`verify(activityLogService).log(eq(actor), eq(projectId), eq(ActivityAction.X), eq(type), eq(id), any(), any())`):
  - `createProject_Logs`, `updateProject_Logs`, `archiveProject_Logs`, `unarchiveProject_Logs`, `deleteProject_Logs` (`PROJECT` / projectId); `updateProject_StatusArchived_LogsArchived` (`PUT` đổi `status` sang `ARCHIVED` → `PROJECT_ARCHIVED`, không phải `PROJECT_UPDATED`).
  - `updateSprint_Logs` (`SPRINT_UPDATED`).
  - `updateTaskAssignees_LogsUnassignedPerRemovedUser`: gỡ 2 người → 2 lần `TASK_UNASSIGNED` (`resourceName` = tên task, `description` chứa tên người bị gỡ); không ai bị gỡ → `never()`.
  - `convertSuggestionToTask_LogsTaskIdAsResource` (`AI_PROPOSAL_CONFIRMED`, `AI_SUGGESTION`, `resourceId` = id task); `rejectSuggestion_Logs` (`AI_PROPOSAL_REJECTED`, id gợi ý).
- [ ] **Step 2:** `mvn test -Dtest=ProjectServiceTest,SprintServiceTest,TaskServiceTest,AiExtractionServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Activity log còn thiếu".
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: ghi nhật ký cho project, sprint, gỡ assignee và gợi ý AI (#44)`.

### Task 6: Meeting: log, thông báo, sự kiện, giờ quá khứ, gỡ người mời — backend (#41)

**Files:**
- Modify: `MeetingServiceImpl`, `MeetingService`, `modules/meeting/controller/MeetingController.java` (`DELETE /meetings/{id}/participants/{userId}`), `MeetingParticipantRepository` (`deleteByMeetingIdAndUserId` nếu chưa có)
- Test: `MeetingServiceTest`, `MeetingControllerTest`

**Interfaces:**
- Consumes: Task 1 `AfterCommit.run`; Task 5 `ActivityAction.MEETING_*`.
- Produces: `void MeetingService.removeParticipant(UUID meetingId, UUID userId, UUID currentUserId)`; sự kiện `MEETING_CREATED | MEETING_UPDATED | MEETING_STARTED` trên topic meetings.

- [ ] **Step 1:** Viết test:
  - `createMeeting_ScheduledJustNow_Ok` (now − 30 s), `createMeeting_ScheduledInPast_BadRequest` (now − 10 phút), `updateMeeting_ScheduledInPast_BadRequest`, `updateMeeting_NoScheduledTime_SkipsPastCheck` (cuộc họp có `scheduledTime` cũ, chỉ đổi tiêu đề → OK).
  - `createMeeting_LogsAndBroadcastsCreated`; `updateMeeting_NewInvitee_NotifiedAndLogged` (chỉ người mới nhận `MEETING_INVITATION`); `joinMeeting_FirstJoin_LogsStartedAndBroadcasts`, `joinMeeting_AlreadyOngoing_NoStartedEvent`; `cancelMeeting_NotifiesParticipantsExceptActor`; `endMeeting_NotifiesParticipantsExceptActor`; `submitTranscript_Logs`.
  - `removeParticipant_Ok` (xóa dòng, log `MEETING_UPDATED`, sự kiện `MEETING_UPDATED`), `removeParticipant_Organizer_BadRequest`, `removeParticipant_NotScheduled_BadRequest`, `removeParticipant_NotInvited_NotFound`, `removeParticipant_NotManager_Forbidden`.
  - `MeetingControllerTest.removeParticipant_Delegates`.
- [ ] **Step 2:** `mvn test -Dtest=MeetingServiceTest,MeetingControllerTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Meeting". Thứ tự kiểm trong `removeParticipant`: `getAccessibleMeeting` → `requireOrganizerOrManager` → `requireWritable` → trạng thái → organizer → tồn tại dòng.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: log, thông báo và sự kiện realtime cho cuộc họp, chặn giờ quá khứ, gỡ người mời (#41)`.

### Task 7: Thông báo còn thiếu (#45)

**Files:**
- Create: `modules/meeting/scheduler/MeetingReminderScheduler.java`
- Modify: `ProjectSecurityService` (`getManagerUserIds(Project)`), `ProjectMemberRepository` (`findActiveUserIdsByProjectIdAndRole(UUID, ProjectRole)` nếu chưa có), `AiExtractionServiceImpl` (`extractActionItemsFromMessage`, `extractSignalsFromMeeting`), `WorkspaceInvitationService.inviteMember`, `ProjectService.updateMemberRole`, `WorkspaceMemberService.changeMemberRole`, `TaskDeadlineScheduler` (`scanAndNotifyOverdue`), `TaskRepository` (`findOverdueTasks(LocalDate today)`), `NotificationRepository` (`existsByUserIdAndTypeAndResourceId`), `MeetingRepository` (`findUpcomingScheduled(Instant from, Instant to)`: `SCHEDULED`, project không xóa/lưu trữ/tạm khóa, workspace không xóa/tạm khóa, `JOIN FETCH` project + workspace), `src/main/resources/application.yml` (`app.scheduling.meeting-reminder.*`)
- Test: `ProjectSecurityServiceTest`, `AiExtractionServiceTest`, `WorkspaceInvitationServiceTest` (mới), `ProjectServiceTest`, `WorkspaceMemberServiceTest`, `TaskDeadlineSchedulerTest`, `MeetingReminderSchedulerTest` (mới)

**Interfaces:**
- Produces: `Set<UUID> ProjectSecurityService.getManagerUserIds(Project)`; `void TaskDeadlineScheduler.scanAndNotifyOverdue()` (`@Scheduled` cùng cron nhắc hạn); `void MeetingReminderScheduler.remindUpcomingMeetings()`.

- [ ] **Step 1:** Viết test:
  - `getManagerUserIds_PmsAndOwner`.
  - `extract_NotifiesManagersExceptActor` (chat: 2 PM + owner, actor là 1 PM → 2 thông báo `AI_SUGGESTION_PENDING`, `CHAT_MESSAGE` / messageId, một thông báo mỗi người dù có 3 gợi ý); `extractMeeting_NotifiesManagers` (`MEETING` / meetingId); `extract_NoPendingSaved_NoNotification`.
  - `inviteMember_RegisteredUser_Notified` (`WORKSPACE_INVITATION`, id lời mời), `inviteMember_UnregisteredEmail_NoNotification`.
  - `updateMemberRole_NotifiesTarget` (`PROJECT_ROLE_CHANGED`), `changeMemberRole_NotifiesTarget` (`WORKSPACE_ROLE_CHANGED`).
  - `scanOverdue_NotifiesOnce`, `scanOverdue_SecondRun_NoDuplicate` (`existsByUserIdAndTypeAndResourceId` = true → `never()`), `scanOverdue_LockedAssignee_Skipped`, `scanOverdue_NoEmail` (`verifyNoInteractions(emailService)`).
  - `MeetingReminderSchedulerTest`: `remind_NotifiesParticipants`, `remind_RemovedParticipant_Skipped`, `remind_AlreadyNotified_Skipped`, `remind_Disabled_NoQuery`.
- [ ] **Step 2:** `mvn test -Dtest=ProjectSecurityServiceTest,AiExtractionServiceTest,WorkspaceInvitationServiceTest,ProjectServiceTest,WorkspaceMemberServiceTest,TaskDeadlineSchedulerTest,MeetingReminderSchedulerTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Thông báo còn thiếu". Mỗi lời gọi `createNotification` mới bọc try/catch như các chỗ có sẵn (best-effort).
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: thông báo gợi ý AI chờ duyệt, lời mời workspace, đổi vai trò, task quá hạn, cuộc họp sắp diễn ra (#45)`.

### Task 8: Frontend cho thông báo, nhật ký, cuộc họp (#41, #44, #45)

**Files:**
- Modify: `features/notification/types/notification.types.ts`, `features/notification/components/NotificationItemView.tsx` (icon type mới), `features/workspace/components/HomePage.tsx` (`handleNotificationNavigate`)
- Modify: `features/activitylog/types/index.ts`, `features/activitylog/components/ActivityTimelineItem.tsx` (nhãn/icon action mới qua i18n), `ProjectActivityLogView.tsx` (chip `PROJECT`, `MEETING`)
- Modify: `features/meeting/api/meetingApi.ts` (`removeParticipant(meetingId, userId)`), `features/meeting/components/ProjectMeetingTab.tsx` (`useSubscription` topic meetings → tải lại), `MeetingDetailModal.tsx` (nút gỡ người mời)
- Modify: `src/i18n/locales/{vi,en}/{notification,activitylog,meeting}.json`

- [ ] **Step 1:** Cài theo quyết định "Frontend". Nút gỡ hiện khi người xem là organizer/PM (cùng điều kiện nút sửa hiện có), cuộc họp `SCHEDULED`, dòng không phải organizer; lỗi API hiện thông báo từ server.
- [ ] **Step 2:** `npm run build` → PASS.
- [ ] **Step 3:** Commit `feat: hiển thị thông báo, nhật ký và sự kiện cuộc họp mới (#41, #44, #45)`.

### Task 9: Đóng phiên 9b

- [ ] **Step 1:** `mvn test` và `npm run build` đều qua. Kiểm tay: tạo/hủy cuộc họp ở một tab, tab người kia tự cập nhật; khóa user rồi giao task cho họ → 400; hạ quyền admin cuối → 409; xem `/admin/audit-logs`.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/side-effects` so với `bonus/cleanupprj` (chú ý giao dịch / sau commit và khóa hàng admin); sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #46 xuống "Đã sửa"; #41, #44, #45 chỉ còn phần i18n frontend (Phiên 9d) — sửa mô tả tại dòng; cập nhật "Nhóm lỗi cùng gốc" (bỏ #46). Lỗi mới ghi cuối bảng.
- [ ] **Step 4:** Cập nhật `CLAUDE.md`: gốc (`currently up to V9`), `activitylog` (bảng "Who logs what", sau commit + `CallerRunsPolicy`, lý do không log chat), `notification` (bảng type, đẩy sau commit, bỏ qua người nhận `LOCKED`, `Phụ thuộc: auth UserRepository`, `Được dùng bởi` thêm admin / ai / workspace / meeting scheduler), `admin` (audit log, admin cuối, thông báo, đóng phiên khi xóa), `meeting` (sự kiện, thông báo, log, giờ quá khứ, gỡ người mời, scheduler nhắc họp), `task` (`TASK_UNASSIGNED`, `TASK_OVERDUE`, assignee khóa), `project`, `workspace`, `ai`, `sprint` — kể cả `Phụ thuộc` / `Được dùng bởi` hai phía (`common/tx/AfterCommit` mới).
- [ ] **Step 5:** Đánh dấu ✅ Phiên 9b kèm ngày. Commit `docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên log, thông báo, audit admin`. Gộp các commit của `fix/side-effects` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 9c: Quy tắc và an toàn còn sót

> Nhánh `fix/leftover-rules` tách từ `bonus/cleanupprj` (đã có Phiên 1–9b). Không có migration mới. Chuỗi hiển thị **mới** ở frontend đi qua i18n (namespace `common`, `meeting`).

**Quyết định của phiên (cần người dùng duyệt):**
- **Xóa user (#47):**
  - "Owner duy nhất" chỉ xét workspace chưa xóa: `findWorkspaceIdsWhereUserIsSoleOwner` thêm `w.deletedAt IS NULL`.
  - **PM duy nhất:** mới `ProjectMemberRepository.findProjectIdsWhereUserIsSoleManager(UUID userId): List<UUID>` (user là `PROJECT_MANAGER` ACTIVE, project chỉ có đúng 1 PM ACTIVE, project và workspace chưa xóa). Khác rỗng → 400 "Không thể xóa tài khoản đang là Trưởng dự án duy nhất của Dự án. Vui lòng chỉ định Trưởng dự án khác trước." (Owner workspace vẫn có quyền PM, nhưng admin không phải owner nên chặn, cùng tinh thần BR-WS-01.)
  - Xóa **mọi** dòng thành viên của user, kể cả trong workspace/project đã xóa mềm (hiện chỉ xóa dòng của workspace/project còn sống, dòng còn lại làm FK RESTRICT chặn): `@Modifying` JPQL `WorkspaceMemberRepository.deleteAllByUserId(UUID)`, `ProjectMemberRepository.deleteAllByUserId(UUID)`.
  - `meeting_participant`: **không đổi FK**. Xóa dòng của user **chưa từng vào phòng** (`joinedAt IS NULL`) bằng `MeetingParticipantRepository.deleteNeverJoinedByUserId(UUID)`; dòng đã vào phòng là lịch sử, vẫn chặn (đúng "chỉ tài khoản không có lịch sử mới xóa được").
  - Thứ tự trong `deleteUser`: tự xóa → tìm user → Owner duy nhất → PM duy nhất → admin cuối (#46) → audit → xóa participant chưa vào → xóa member → xóa user → flush → đóng WebSocket. Bắt `DataIntegrityViolationException` như cũ.
- **Số liệu admin (#47):** project/task chỉ tính khi chính nó, project và workspace đều chưa xóa. Mới: `ProjectRepository.countVisible()`, `countVisibleByStatus(ProjectStatus)`, `TaskRepository.countVisible()` (JPQL join `project`/`workspace`). `searchProjectsForAdmin` (cả `countQuery`) thêm `w.deletedAt IS NULL`. `countActiveGroupedByUserIdIn` (workspace và project) bỏ dòng thuộc workspace/project đã xóa. `toggleProjectSuspension` tra bằng `findAccessibleById` (project của workspace đã xóa → 404).
- **Khóa hàng khi kiểm tra ghi (#62):** kiểm tra đọc **trạng thái mới nhất từ DB kèm khóa hàng**, không đọc entity đã nạp (entity trong persistence context không được làm mới bởi query):
  - Native query (alias trong ngoặc kép để khớp getter): `ProjectRepository.lockWriteState(UUID id): Optional<ProjectWriteState>` = `SELECT p.status AS "status", p.suspended_at IS NOT NULL AS "projectSuspended", p.suspension_reason AS "projectSuspensionReason", w.suspended_at IS NOT NULL AS "workspaceSuspended", w.suspension_reason AS "workspaceSuspensionReason" FROM project p JOIN workspace w ON w.id = p.workspace_id WHERE p.id = :id AND p.deleted_at IS NULL AND w.deleted_at IS NULL FOR SHARE OF p, w`; biến thể `lockWriteStateForUpdate` dùng `FOR UPDATE OF p FOR SHARE OF w`. Projection `project/repository/ProjectWriteState` (5 getter theo alias). Rỗng → 404 "Không tìm thấy Dự án hoặc dự án đã bị xóa".
  - `ProjectSecurityService.requireWritable(Project)` / `requireNotSuspended(Project)` giữ chữ ký và thông báo lỗi hiện có, đọc từ `lockWriteState(project.getId())`. Mới `requireWritableForUpdate(Project)` / `requireNotSuspendedForUpdate(Project)` dùng `lockWriteStateForUpdate`, dành cho thao tác **sửa chính dòng project** (`updateProject`, `archiveProject`, `unarchiveProject`, `deleteProject`), để hai giao dịch không cùng giữ `FOR SHARE` rồi cùng nâng lên `UPDATE` (deadlock).
  - Bốn hàm khóa có `@Transactional(propagation = MANDATORY)`: gọi ngoài giao dịch thì lỗi ngay. (Mọi chỗ gọi hiện có đều `@Transactional` ghi — đã kiểm.)
  - Tạm khóa/lưu trữ chạy `UPDATE` trên dòng project/workspace nên chờ thao tác ghi đang giữ `FOR SHARE` commit; thao tác ghi đến sau thì chờ rồi đọc lại (READ COMMITTED) thấy trạng thái mới → bị chặn.
  - **AI trích xuất** gọi Gemini trong giao dịch: không giữ khóa trong lúc chờ Gemini. Mới `ProjectSecurityService.precheckWritable(Project)` (kiểm tra trên entity, không khóa — đúng hành vi cũ) ở đầu `extractActionItemsFromMessage` / `extractSignalsFromMeeting`; `requireWritable` chuyển xuống ngay trước bước lưu gợi ý.
- **Workspace tạm khóa (#60):** mới `WorkspaceRepository.lockSuspensionState(UUID)` / `lockSuspensionStateForUpdate(UUID)` (native, `FOR SHARE` / `FOR UPDATE`, `deleted_at IS NULL`; projection `workspace/repository/WorkspaceSuspensionState { Boolean getSuspended(); String getSuspensionReason(); }`) và `WorkspaceSecurityService.requireNotSuspended(UUID workspaceId)` / `requireNotSuspendedForUpdate(UUID workspaceId)` (`MANDATORY`; rỗng → 404 "Không tìm thấy không gian làm việc"; tạm khóa → 403 "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: " + lý do, mặc định "Vi phạm quy định"). Gọi ở:
  - `ForUpdate`: `WorkspaceService.updateWorkspace`, `deleteWorkspace` (thay khối kiểm tra entity hiện có).
  - Thường: `WorkspaceInvitationService.inviteMember`, `acceptInvitation` (không vào được workspace đang khóa), `WorkspaceMemberService.changeMemberRole`, `removeMember`, `leaveWorkspace`. `rejectInvitation` vẫn được (không ghi vào workspace).
  - `ProjectSecurityService.requireWorkspaceNotSuspended(Workspace)` (chỉ `createProject` dùng) chuyển thành gọi `workspaceSecurityService.requireNotSuspended(workspace.getId())`.
- **SUBSCRIBE song song xóa project (#61):** trong `authorizeProjectTopic`, sau `recordSubscription` và `requireProjectMember`, tra lại `projectSecurityService.getAccessibleProject(project.getId())`; lỗi → gỡ subscription, từ chối. Lệnh đóng chạy sau commit của lệnh xóa, nên hoặc nó thấy subscription vừa ghi, hoặc lần tra lại thấy project đã xóa.
- **Refresh lỗi mạng (#75):** `api-client` export `refreshAccessToken()` (giữ single-flight) và `isAuthRefreshFailure(err: unknown): boolean` = lỗi cục bộ (`RefreshAuthError`: thiếu refresh token, response không có access token) hoặc HTTP 400/401/403 từ `/auth/refresh`. Chỉ khi đó mới `forceLogout`; lỗi mạng, timeout, 5xx → giữ phiên, reject với `i18n.t('common:errors.serverUnreachable', 'Không kết nối được máy chủ, vui lòng thử lại')`.
- **WebSocket làm mới token (#74):** `api-client` export `getFreshAccessToken(minValiditySeconds = 30): Promise<string | null>`: đọc token, giải mã `exp` (payload base64url; giải mã lỗi coi như hết hạn); còn hạn > 30 s → trả luôn; ngược lại `refreshAccessToken()`; `isAuthRefreshFailure` → `forceLogout`, trả `null`; lỗi mạng → trả token cũ (CONNECT thất bại, stomp tự thử lại sau 5 s). `websocket-client`: `beforeConnect` thành `async`, dùng `getFreshAccessToken()`; `null` → `stoppedByError = true`, `deactivate()`. `onStompError`: lần đầu (cờ `authRetried`, reset ở `onConnect`) gọi `refreshAccessToken()` rồi `connect()` lại thay vì dừng; refresh lỗi xác thực → `forceLogout`; lần thứ hai liên tiếp → dừng như cũ (`ERROR`).
- **JWT JaaS không lên URL (#76):** khi `joinInfo.jwt` có giá trị mà `external_api.js` không tải được thì **không** dùng iframe; hiện khung lỗi `meeting:room.loadFailed` ("Không tải được trình họp trực tuyến. Kiểm tra kết nối mạng hoặc trình chặn quảng cáo rồi thử lại.") với nút `meeting:room.retry` ("Thử lại"), gỡ thẻ script cũ rồi tải lại. Iframe chỉ còn cho phòng công khai `meet.jit.si` (không JWT); `fallbackUrl` bỏ hẳn phần `?jwt=`.

## Review Focus

- **Hai PM cùng sửa project:** `updateProject` song song không deadlock (dùng `FOR UPDATE`, không nâng khóa). Test `updateProject_UsesForUpdateLock` (Task 2).
- **Gọi kiểm tra ghi ngoài giao dịch:** hàm khóa có `MANDATORY`. Test `lockingChecks_AreTransactionalMandatory` (Task 2, đọc annotation bằng reflection).
- **Xóa user từng ở workspace đã xóa:** owner duy nhất của workspace đã xóa, có dòng member trong project đã xóa → xóa được. Test `deleteUser_SoleOwnerOfDeletedWorkspaceOnly_Deletes`, `deleteUser_DeletesAllMemberRows` (Task 1).
- **Mạng chập chờn:** refresh timeout không đá người dùng ra; refresh 401 thì có. Kiểm tay (Task 5, bước 3b–3c).
- **WebSocket không lặp vô hạn:** CONNECT bị từ chối hai lần liên tiếp → dừng ở `ERROR`, không refresh lần thứ hai. Kiểm tay (Task 5, bước 3d).

---

### Task 1: Xóa user và số liệu admin (#47)

**Files:**
- Modify: `modules/admin/service/AdminServiceImpl.java` (`deleteUser`, `getSystemOverview`, `toggleProjectSuspension`)
- Modify: `modules/workspace/repository/WorkspaceMemberRepository.java` (`findWorkspaceIdsWhereUserIsSoleOwner`, `countActiveGroupedByUserIdIn`, `deleteAllByUserId`)
- Modify: `modules/project/repository/ProjectMemberRepository.java` (`findProjectIdsWhereUserIsSoleManager`, `countActiveGroupedByUserIdIn`, `deleteAllByUserId`), `ProjectRepository.java` (`countVisible`, `countVisibleByStatus`, `searchProjectsForAdmin`)
- Modify: `modules/task/repository/TaskRepository.java` (`countVisible`), `modules/meeting/repository/MeetingParticipantRepository.java` (`deleteNeverJoinedByUserId`)
- Test: `modules/admin/service/AdminServiceTest.java`

**Interfaces:**
- Produces: `List<UUID> ProjectMemberRepository.findProjectIdsWhereUserIsSoleManager(UUID userId)`; `int WorkspaceMemberRepository.deleteAllByUserId(UUID)`, `int ProjectMemberRepository.deleteAllByUserId(UUID)`, `int MeetingParticipantRepository.deleteNeverJoinedByUserId(UUID)`; `long ProjectRepository.countVisible()`, `long countVisibleByStatus(ProjectStatus)`, `long TaskRepository.countVisible()`.

- [ ] **Step 1:** Viết test trong `AdminServiceTest`:
  - `deleteUser_SoleProjectManager_BadRequest`: `findProjectIdsWhereUserIsSoleManager` trả `[pid]` → `AppException` 400, message chứa "Trưởng dự án duy nhất", `never()` xóa user, không audit.
  - `deleteUser_DeletesAllMemberRows`: đường thành công gọi `meetingParticipantRepository.deleteNeverJoinedByUserId(id)`, `projectMemberRepository.deleteAllByUserId(id)`, `workspaceMemberRepository.deleteAllByUserId(id)` rồi `userRepository.delete(user)` (`InOrder`); không còn gọi `findAllByUserIdWithProject` / `findAllByUserIdWithWorkspace`.
  - `deleteUser_SoleOwnerOfDeletedWorkspaceOnly_Deletes`: `findWorkspaceIdsWhereUserIsSoleOwner` rỗng, không PM duy nhất → xóa thành công.
  - `getSystemOverview_CountsOnlyVisible`: stub `projectRepository.countVisible()=5`, `countVisibleByStatus(ACTIVE)=4`, `countVisibleByStatus(ARCHIVED)=1`, `taskRepository.countVisible()=12` → response đúng các số đó; `verify(taskRepository, never()).count()`.
  - `toggleProjectSuspension_ProjectOfDeletedWorkspace_NotFound`: `findAccessibleById` rỗng → 404.
  - Sửa các test `deleteUser_*` cũ theo repository mới.
- [ ] **Step 2:** `mvn test -Dtest=AdminServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Xóa user" và "Số liệu admin". Các hàm xóa là `@Modifying(flushAutomatically = true) @Query("DELETE FROM ... x WHERE x.user.id = :userId")` (participant thêm `AND x.joinedAt IS NULL`).
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: xóa user bỏ qua workspace đã xóa, chặn PM duy nhất, số liệu admin đúng (#47)`.

### Task 2: Kiểm tra ghi có khóa hàng ở cấp project (#62)

**Files:**
- Create: `modules/project/repository/ProjectWriteState.java`
- Modify: `modules/project/repository/ProjectRepository.java` (`lockWriteState`, `lockWriteStateForUpdate`)
- Modify: `modules/project/service/ProjectSecurityService.java`, `ProjectService.java` (`updateProject`, `archiveProject`, `unarchiveProject`, `deleteProject` dùng biến thể `ForUpdate`)
- Modify: `modules/ai/extraction/service/AiExtractionServiceImpl.java`
- Test: `ProjectSecurityServiceTest`, `ProjectServiceTest`, `AiExtractionServiceTest`

**Interfaces:**
- Produces: `Optional<ProjectWriteState> ProjectRepository.lockWriteState(UUID)` / `lockWriteStateForUpdate(UUID)`; `ProjectSecurityService.requireWritable(Project)`, `requireNotSuspended(Project)`, `requireWritableForUpdate(Project)`, `requireNotSuspendedForUpdate(Project)`, `precheckWritable(Project)` — tất cả `void`, ném `AppException`.

- [ ] **Step 1:** Viết test:
  - `ProjectSecurityServiceTest`: test `requireWritable_*` / `requireNotSuspended_*` hiện có chuyển sang stub `lockWriteState` (entity truyền vào luôn ACTIVE, không tạm khóa — chứng minh kết quả lấy từ DB). Thêm `requireWritable_DbSaysSuspended_EntityStale_Forbidden`, `requireWritable_LockStateEmpty_NotFound`, `requireWritableForUpdate_UsesForUpdateQuery` (verify `lockWriteStateForUpdate`, `never()` `lockWriteState`), `precheckWritable_ArchivedEntity_BadRequest` (không gọi query khóa nào), `lockingChecks_AreTransactionalMandatory` (reflection: 4 hàm khóa có `@Transactional(propagation = MANDATORY)`).
  - `ProjectServiceTest`: `updateProject_UsesForUpdateLock`, `archiveProject_UsesForUpdateLock`.
  - `AiExtractionServiceTest`: `extractFromMessage_RequireWritableAfterAi` (`InOrder`: `precheckWritable` → AI client → `requireWritable` → `saveAll`).
- [ ] **Step 2:** `mvn test -Dtest=ProjectSecurityServiceTest,ProjectServiceTest,AiExtractionServiceTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Khóa hàng khi kiểm tra ghi". Thứ tự kiểm tra và thông báo giữ như hiện tại, chỉ đổi nguồn dữ liệu; `precheckWritable` = logic cũ trên entity.
- [ ] **Step 4:** `mvn test` → PASS. Chạy `mvn spring-boot:run` với Postgres, tạo một task và sửa một project để chắc native query `FOR SHARE OF p, w` / `FOR UPDATE OF p FOR SHARE OF w` và mapping alias chạy được.
- [ ] **Step 5:** Commit `fix: kiểm tra tạm khóa/lưu trữ đọc trạng thái mới nhất có khóa hàng (#62)`.

### Task 3: Workspace tạm khóa chặn ghi (#60)

**Files:**
- Create: `modules/workspace/repository/WorkspaceSuspensionState.java`
- Modify: `modules/workspace/repository/WorkspaceRepository.java`, `modules/workspace/service/WorkspaceSecurityService.java`, `WorkspaceService.java`, `WorkspaceInvitationService.java`, `WorkspaceMemberService.java`
- Modify: `modules/project/service/ProjectSecurityService.java` (`requireWorkspaceNotSuspended` ủy quyền)
- Test: `WorkspaceSecurityServiceTest`, `WorkspaceServiceTest`, `WorkspaceInvitationServiceTest`, `WorkspaceMemberServiceTest`, `ProjectSecurityServiceTest`

**Interfaces:**
- Produces: `WorkspaceSecurityService.requireNotSuspended(UUID workspaceId)`, `requireNotSuspendedForUpdate(UUID workspaceId)` (`void`, `MANDATORY`).

- [ ] **Step 1:** Viết test:
  - `WorkspaceSecurityServiceTest`: `requireNotSuspended_Suspended_Forbidden` (403, message = "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: " + lý do), `requireNotSuspended_NoReason_DefaultReason` ("Vi phạm quy định"), `requireNotSuspended_Missing_NotFound`, `requireNotSuspendedForUpdate_UsesForUpdateQuery`.
  - Service (mock `WorkspaceSecurityService` ném 403 ở hàm tương ứng) → ném 403, không `save`/`delete`: `updateWorkspace_Suspended_Forbidden`, `deleteWorkspace_Suspended_Forbidden` (biến thể `ForUpdate`), `inviteMember_Suspended_Forbidden`, `acceptInvitation_Suspended_Forbidden`, `changeMemberRole_Suspended_Forbidden`, `removeMember_Suspended_Forbidden`, `leaveWorkspace_Suspended_Forbidden`; `rejectInvitation_Suspended_StillAllowed` (`never()` gọi `requireNotSuspended`).
  - `ProjectSecurityServiceTest.requireWorkspaceNotSuspended_DelegatesToWorkspaceSecurity`.
- [ ] **Step 2:** `mvn test -Dtest='Workspace*Test,ProjectSecurityServiceTest'` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "Workspace tạm khóa". Gọi kiểm tra ngay sau kiểm tra quyền, trước mọi thay đổi.
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: workspace bị tạm khóa chặn mọi thao tác ghi cấp workspace (#60)`.

### Task 4: SUBSCRIBE song song với xóa project (#61)

**Files:**
- Modify: `config/WebSocketAuthInterceptor.java` (`authorizeProjectTopic`)
- Test: `config/WebSocketAuthInterceptorTest.java`

- [ ] **Step 1:** Viết test `subscribe_ProjectDeletedAfterRecord_RemovesSubscription`: resolver trả project, lần tra lại `getAccessibleProject(pid)` ném `AppException` 404 → SUBSCRIBE bị từ chối, `removeSubscription(sessionId, subId)` được gọi; `InOrder` `recordSubscription` → `getAccessibleProject`. Thêm `subscribe_Ok_RechecksProject` cho đường thành công.
- [ ] **Step 2:** `mvn test -Dtest=WebSocketAuthInterceptorTest` → FAIL.
- [ ] **Step 3:** Cài theo quyết định "SUBSCRIBE song song xóa project"; cập nhật javadoc `authorizeProjectTopic` (bước 4: tra lại project).
- [ ] **Step 4:** `mvn test` → PASS.
- [ ] **Step 5:** Commit `fix: SUBSCRIBE tra lại project sau khi ghi subscription (#61)`.

### Task 5: Refresh token cho HTTP và WebSocket (#74, #75)

**Files:**
- Modify: `tntask-frontend/src/shared/lib/api-client.ts`, `tntask-frontend/src/shared/lib/websocket-client.ts`
- Modify: `tntask-frontend/src/i18n/locales/{vi,en}/common.json` (`errors.serverUnreachable`)

**Interfaces:**
- Produces: `export function refreshAccessToken(): Promise<string>`, `export class RefreshAuthError extends Error`, `export function isAuthRefreshFailure(err: unknown): boolean`, `export function getFreshAccessToken(minValiditySeconds?: number): Promise<string | null>`, `export function forceLogout(message: string): Error` (đã có, export thêm).

- [ ] **Step 1:** Cài theo quyết định "Refresh lỗi mạng" và "WebSocket làm mới token".
- [ ] **Step 2:** `npm run build` → qua.
- [ ] **Step 3:** Kiểm tay (`npm run dev` + backend; access token ngắn bằng cách sửa tạm thời hạn access token trong `.env`, trả lại sau): (a) token hết hạn, F5 trang Kanban → WebSocket `CONNECTED`, Network có một `/auth/refresh`; (b) tắt backend, gọi một API → báo lỗi, không về `/login`; (c) sửa refresh token trong storage thành chuỗi sai → về `/login`; (d) khóa tài khoản đang mở Kanban → về `/login`, không lặp CONNECT.
- [ ] **Step 4:** Commit `fix: WebSocket tự làm mới token, refresh lỗi mạng không đăng xuất (#74, #75)`.

### Task 6: JWT JaaS không nằm trên URL (#76)

**Files:**
- Modify: `tntask-frontend/src/features/meeting/components/MeetingRoomModal.tsx`
- Modify: `tntask-frontend/src/i18n/locales/{vi,en}/meeting.json` (`room.loadFailed`, `room.retry`)

- [ ] **Step 1:** Cài theo quyết định "JWT JaaS không lên URL" (`useTranslation(['meeting', 'common'])` chỉ cho chuỗi mới; chuỗi cũ để Phiên 9d). State mới `loadFailed: boolean` dùng khi có JWT; nút "Thử lại" xóa `#jitsi-external-api` khỏi DOM, đặt `loadFailed=false` và chạy lại `loadJitsiScript`.
- [ ] **Step 2:** `npm run build` → qua.
- [ ] **Step 3:** Kiểm tay: chặn `external_api.js` trong DevTools (Network request blocking) → thấy khung lỗi, không iframe, URL/lịch sử không chứa `jwt=`; bỏ chặn, bấm "Thử lại" → vào phòng.
- [ ] **Step 4:** Commit `fix: không đặt JWT JaaS lên URL iframe dự phòng (#76)`.

### Task 7: Đóng phiên 9c

- [ ] **Step 1:** `mvn test` và `npm run build` đều qua.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/leftover-rules` so với `bonus/cleanupprj` (chú ý khóa hàng/deadlock, `MANDATORY`, native query, luồng refresh không lặp); sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #47, #60, #61, #62, #74, #75, #76 xuống "Đã sửa" (ngày, `fix/leftover-rules`); "Nhóm lỗi cùng gốc": WebSocket hết lỗi mở; "Xóa người dùng bị chặn bởi FK RESTRICT" ghi đã sửa (còn lại là chủ ý: lịch sử chặn xóa). Lỗi mới ghi cuối bảng.
- [ ] **Step 4:** Cập nhật `CLAUDE.md`: `admin` (overview, delete user, `Phụ thuộc` thêm meeting `MeetingParticipantRepository.deleteNeverJoinedByUserId`, `ProjectMemberRepository.findProjectIdsWhereUserIsSoleManager / deleteAllByUserId`, `WorkspaceMemberRepository.deleteAllByUserId`, `ProjectRepository.countVisible*`, `TaskRepository.countVisible`), `project` (`requireWritable` khóa hàng, biến thể `ForUpdate`, `precheckWritable`, `Phụ thuộc` thêm `WorkspaceSecurityService.requireNotSuspended`), `workspace` (tạm khóa chặn ghi, `Được dùng bởi` thêm project), `ai` (precheck + khóa trước khi lưu), `meeting` (`Được dùng bởi` thêm admin; fallback không JWT), `task` (`Được dùng bởi` thêm admin `countVisible`); root `CLAUDE.md` mục frontend: bỏ câu "there is no refresh-token flow" (đã có từ Phiên 8), mô tả refresh dùng chung cho WebSocket.
- [ ] **Step 5:** Đánh dấu ✅ Phiên 9c kèm ngày. Commit `docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên quy tắc còn sót`. Gộp các commit của `fix/leftover-rules` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 9d: i18n

> Nhánh `fix/i18n-leftover` tách từ `bonus/cleanupprj` (đã có Phiên 1–9c). Chỉ frontend, không đổi backend, không migration. Phạm vi: mọi chuỗi hiển thị trong `src/features/meeting`, `src/features/notification`, `src/features/activitylog` (6 + 3 + 3 component). Kiểm bằng `npm run build` (khóa `t()` được type-check theo `vi/*.json` qua `i18n/i18next.d.ts`) và script mới `npm run check:i18n`.

**Quyết định của phiên (cần người dùng duyệt):**
- **Không dịch** (giữ nguyên, ghi vào "Hạn chế" đã có): chuỗi do backend soạn — `description` của activity log, `title`/`content` thông báo, `err.response.data.message`, `data.message` của sự kiện WebSocket meeting. Chuỗi mặc định khi backend không gửi message thì qua `t()`.
- **Không dịch:** `console.error/warn` (log cho dev) và comment.
- **Mẫu thoại demo** (`MeetingDetailModal` dòng 55–61) giữ **tiếng Việt** ở cả hai ngôn ngữ, vì bộ trích xuất dự phòng chỉ hiểu từ khóa tiếng Việt (`parseDeadlineToDate`, `detectPriority`); chuyển sang hằng `buildDemoTranscript(host, member1, member2): string` trong file mới `features/meeting/constants/demoTranscript.ts` (file này được script bỏ qua). Placeholder của ô transcript thì dịch (`meeting:transcript.placeholder`, xuống dòng bằng `\n` trong JSON).
- **Tiêu đề họp nhanh** `Họp nhanh: {{projectName}} - {{time}}` đi qua `t('meeting:quick.title')` theo ngôn ngữ người tạo (được lưu vào DB như dữ liệu).
- **Ngày giờ theo ngôn ngữ:** helper `getDateLocale(language?: string): 'vi-VN' | 'en-US'` (`'en'*` → `en-US`, còn lại `vi-VN`), thay mọi `'vi-VN'` cứng trong 3 feature bằng `getDateLocale(i18n.language)`.
- **Thời gian tương đối dùng chung** cho notification và activitylog: `formatRelativeTime`, ngưỡng theo bản của notification (`< 45s` vừa xong, `< 60 phút`, `< 24 giờ`, `1 ngày` hôm qua, `< 7 ngày`), quá 7 ngày dùng `toLocaleDateString(locale, fallbackFormat)` (mỗi nơi truyền định dạng hiện có của nó). Không dùng plural của i18next: bản en viết dạng không cần số nhiều (`{{count}} min ago`, `{{count}} h ago`, `{{count}} d ago`).
- **Nhãn action activity log một nơi:** `getActivityActionLabel(action, t)` dùng cho cả badge của `ActivityTimelineItem` và `<option>` của bộ lọc; mỗi action một nhãn, lấy theo chữ của bộ lọc (cụ thể hơn — `TASK_UPDATED` = "Cập nhật công việc", `MEMBER_REMOVED` = "Loại thành viên", ba action subtask tách riêng thay vì chung "Việc con"). Action lạ → `activitylog:actions.fallback` "Hoạt động".
- **Nhãn meeting:** `getMeetingStatusLabel(status, t)` (dùng key có sẵn `meeting:status.*`, thay chỗ đang in thô `{m.status}`) và `getMeetingSignalTypeLabel(type, t)` (`meeting:ai.type.<lower>`: action_item, decision, blocker, risk, dependency, requirement).
- **Không tính nhãn ở phạm vi module** (mảng hằng ngoài component): mọi mảng tab/bộ lọc có chữ phải dựng trong render để đổi ngôn ngữ là đổi theo.
- Key mới camelCase theo đúng kiểu đang dùng của 3 namespace (`meeting:room.joinFailed`, `activitylog:actions.sprintUpdated`); key thời gian chung ở `common:time.*`.

## Review Focus

- **Đổi ngôn ngữ khi popover/modal đang mở:** nhãn tab, bộ lọc, badge, thời gian tương đối đổi ngay, không cần tải lại. Kiểm tay ở Task 7 bước 1 (chuyển `LanguageSwitcher` khi đang mở popover thông báo và trang nhật ký).
- **Bản en dùng mẫu thoại demo:** bấm "Demo transcript" → lưu → trích xuất AI (không có Gemini key) vẫn ra gợi ý, vì mẫu vẫn là tiếng Việt. Kiểm tay ở Task 6 bước 4.
- **Thiếu key ở `en/`:** `npm run build` chỉ bắt key thiếu ở `vi/`; key thiếu ở `en/` hiện chữ fallback tiếng Việt mà không báo lỗi. `check:i18n` phải so cả hai chiều (Task 1).
- **Interpolation có tên/tiêu đề do người dùng nhập** (`{{title}}` trong confirm hủy họp, `{{title}}` khi chuyển gợi ý thành task): `escapeValue: false` đã đặt toàn cục, React tự escape khi render; `window.confirm`/`alert` là text thuần. Không dùng `dangerouslySetInnerHTML` cho các chuỗi này.
- **`<optgroup label>` và `title`/`placeholder`/`aria-label`:** là thuộc tính, dễ sót khi chỉ tìm text trong JSX; `check:i18n` quét theo dòng nên bắt được cả thuộc tính.

---

### Task 1: Script kiểm i18n và helper dùng chung

**Files:**
- Create: `tntask-frontend/scripts/check-i18n.mjs`
- Modify: `tntask-frontend/package.json` (script `"check:i18n": "node scripts/check-i18n.mjs"`)
- Create: `tntask-frontend/src/shared/utils/dateLocale.ts`
- Create: `tntask-frontend/src/shared/utils/relativeTime.ts`
- Modify: `tntask-frontend/src/i18n/locales/{vi,en}/common.json` (nhóm `time`)

**Interfaces:**
- Produces: `getDateLocale(language?: string): 'vi-VN' | 'en-US'`; `formatRelativeTime(isoString: string | undefined, t: TFunction, locale: string, fallbackFormat: Intl.DateTimeFormatOptions): string`; key `common:time.justNow | minutesAgo | hoursAgo | yesterday | daysAgo` (ba key có `{{count}}`).

- [ ] **Step 1:** Viết `check-i18n.mjs` (Node thuần, không thêm dependency), thoát mã 1 nếu có lỗi, in từng lỗi một dòng:
  - (a) với mỗi file trong `src/i18n/locales/vi/`, so tập key phẳng (`a.b.c`) với file cùng tên ở `en/`, báo key thiếu ở mỗi bên;
  - (b) quét `.ts/.tsx` trong `src/features/{meeting,notification,activitylog}` (bỏ `constants/demoTranscript.ts`), báo `file:dòng` cho dòng có ký tự tiếng Việt có dấu (`/[À-ỹ]/u`, gồm `đ/Đ`) **trừ** khi dòng đó là comment (`//`, `*`, `/*`, `{/*` ở đầu), là `console.` , hoặc chữ tiếng Việt chỉ nằm trong đối số thứ hai của `t(` (đơn giản: xóa mọi đoạn `t('...', '...')` / `t("...", "...")` / `defaultValue: '...'` trên dòng rồi kiểm lại).
- [ ] **Step 2:** Chạy `npm run check:i18n` trong `tntask-frontend/` → FAIL, liệt kê các dòng của 12 component (dự kiến ~250 dòng); phần (a) không báo lỗi.
- [ ] **Step 3:** Cài `dateLocale.ts`, `relativeTime.ts` và nhóm `common.time` (vi: "Vừa xong", "{{count}} phút trước", "{{count}} giờ trước", "Hôm qua", "{{count}} ngày trước"; en: "Just now", "{{count}} min ago", "{{count}} h ago", "Yesterday", "{{count}} d ago").
- [ ] **Step 4:** `npm run build` qua.
- [ ] **Step 5:** Commit `chore: thêm script kiểm i18n và helper ngày giờ theo ngôn ngữ`.

### Task 2: Mapper nhãn enum

**Files:**
- Create: `tntask-frontend/src/shared/utils/activityActionLabel.ts`
- Create: `tntask-frontend/src/shared/utils/meetingLabel.ts`
- Modify: `tntask-frontend/src/i18n/locales/{vi,en}/activitylog.json`, `{vi,en}/meeting.json`

**Interfaces:**
- Produces: `getActivityActionLabel(action: string, t: TFunction): string` — bảng `Record<ActivityAction, string>` ánh xạ action → key `activitylog:actions.<key>` (giữ các key đã có: `sprintUpdated`, `aiRejected`, `taskUnassigned`, `project*`, `meeting*`, `transcriptSubmitted`; thêm `taskCreated, taskUpdated, taskStatusChanged, taskAssigned, taskDeleted, subtaskCreated, subtaskStatusChanged, subtaskDeleted, sprintCreated, sprintStarted, sprintCompleted, sprintDeleted, memberAdded, memberRoleChanged, memberRemoved, aiConfirmed, fallback`), chữ vi lấy đúng theo `<option>` hiện tại của `ProjectActivityLogView` dòng 299–328.
- Produces: `getMeetingStatusLabel(status: string, t: TFunction): string` (`meeting:status.<lower>`, fallback chính `status`); `getMeetingSignalTypeLabel(type: string, t: TFunction): string` (`meeting:ai.type.<lower>`, chữ vi theo `MeetingDetailModal` dòng 219–249, fallback chính `type`).

- [ ] **Step 1:** Cài hai file và thêm key vào cả `vi/` và `en/`.
- [ ] **Step 2:** `npm run build` và `npm run check:i18n` — phần (a) qua (phần (b) vẫn FAIL cho tới Task 6).
- [ ] **Step 3:** Commit `feat: mapper nhãn action nhật ký và trạng thái cuộc họp qua i18n`.

### Task 3: Notification (#45)

**Files:**
- Modify: `features/notification/components/NotificationBell.tsx`, `NotificationItemView.tsx`, `NotificationPopover.tsx`
- Modify: `src/i18n/locales/{vi,en}/notification.json`

**Interfaces:**
- Consumes: `formatRelativeTime`, `getDateLocale` (Task 1).
- Produces: key `notification:badge.{taskAssigned, taskStatusChanged, taskDeadline, chatMention, meetingInvitation, project, role, default}` (theo các `badgeText` còn cứng, đặt tên theo `case` tương ứng), `notification:bell.title`, `notification:item.unread`, `notification:popover.{title, unreadCount ({{count}}), allRead, markAllRead, markAllReadShort, close, tabAll ({{count}}), tabUnread ({{count}}), loading, emptyUnread, empty, emptyHint, footer}`.

- [ ] **Step 1:** Thay chuỗi cứng bằng `t('notification:…', 'fallback vi')`; `NotificationItemView` bỏ hàm `formatRelativeTime` nội bộ, gọi helper với `{ day: '2-digit', month: '2-digit' }`. `NotificationBell`/`NotificationPopover` thêm `useTranslation(['notification', 'common'])`; nút đóng dùng `common:actions.close`.
- [ ] **Step 2:** `npm run check:i18n` không còn dòng nào của `features/notification`; `npm run build` qua.
- [ ] **Step 3:** Commit `fix: i18n trung tâm thông báo (#45)`.

### Task 4: Activity log (#44)

**Files:**
- Modify: `features/activitylog/components/ActivityTimelineItem.tsx`, `ProjectActivityLogView.tsx`, `TaskActivityHistoryTab.tsx`
- Modify: `src/i18n/locales/{vi,en}/activitylog.json`

**Interfaces:**
- Consumes: `getActivityActionLabel` (Task 2), `formatRelativeTime`, `getDateLocale` (Task 1).
- Produces: key `activitylog:timeline.{unknownUser, target ({{name}})}`, `activitylog:view.{title, subtitle, total ({{count}}), refresh, loadFailed, appendOnlyTitle, appendOnlyBody, loading, empty, emptyHint, loadingMore, loadMore}`, `activitylog:categories.{all, task, sprint, member, ai}` (thêm vào `project`, `meeting` đã có; chữ theo chip hiện tại), `activitylog:filters.allActions`, `activitylog:taskHistory.{title ({{count}}), reload, loading, empty, emptyHint, loadFailed}`.

- [ ] **Step 1:** `ActivityTimelineItem`: `getVisualConfig` chỉ còn chọn icon/màu, `badgeText = getActivityActionLabel(item.action, t)`; thời gian dùng `formatRelativeTime` với định dạng hiện có (`hour, minute, day, month: '2-digit', year: 'numeric'`). `ProjectActivityLogView`: mọi `<option>` action dùng `getActivityActionLabel`, `<optgroup label>` dùng `activitylog:categories.*`. Dòng "Tổng cộng: <strong>…</strong> sự kiện" dùng `Trans` (`react-i18next`) với `<strong>` hoặc tách 2 key trước/sau — chọn `Trans` với key `view.total` = `"Tổng cộng: <1>{{count}}</1> sự kiện"`.
- [ ] **Step 2:** `npm run check:i18n` không còn dòng nào của `features/activitylog`; `npm run build` qua.
- [ ] **Step 3:** Commit `fix: i18n nhật ký hoạt động (#44)`.

### Task 5: Meeting — danh sách và tạo cuộc họp (#41)

**Files:**
- Modify: `features/meeting/components/CreateMeetingModal.tsx`, `ProjectMeetingTab.tsx`, `WorkspaceMeetingHub.tsx`
- Modify: `src/i18n/locales/{vi,en}/meeting.json`

**Interfaces:**
- Consumes: `getMeetingStatusLabel` (Task 2), `getDateLocale` (Task 1); key có sẵn `meeting:tabs.*`, `createMeeting`, `instantMeeting`, `joinMeeting`, `room.joinFailed`.
- Produces: key `meeting:create.{title, subtitle, project, titleLabel, titlePlaceholder, startTime, invite ({{count}}), selectAll, deselectAll, loadingMembers, creatorDefault, you, noOtherMembers, submit, submitting, errors.{loadProjects, titleRequired, projectRequired, timeRequired, createFailed}}`, `meeting:list.{projectTitle, projectSubtitle, hubTitle, hubSubtitle, ongoingCount ({{count}}), search, searchHub, loading, empty, emptyFiltered, emptyProject, emptyOngoing, emptyUpcoming, emptyHistory, scheduleNow, instant, createdBy ({{name}}), organizer, hasTranscript, detail, detailShort, enterNow, openRoom, cancel, cancelDelete, allProjects, tabUpcoming, tabOngoing, tabHistory, scheduleNew, retry, errors.{load, loadProject, instantFailed, cancelFailed}}`, `meeting:quick.title ({{projectName}}, {{time}})`, `meeting:confirm.{cancelNamed ({{title}}), cancel}`.

- [ ] **Step 1:** Thay chuỗi cứng; mảng tab của `ProjectMeetingTab` (dòng 164–167) dựng trong render bằng `meeting:tabs.*`; badge trạng thái (dòng 277) dùng `getMeetingStatusLabel`; `CreateMeetingModal` thêm `useTranslation(['meeting', 'common'])`, nút Hủy dùng `common:actions.cancel`. Mọi `toLocale*('vi-VN', …)` đổi sang `getDateLocale(i18n.language)`. Nếu hai file dùng chung chữ (ví dụ "Vào phòng ngay"), dùng chung một key `list.*`.
- [ ] **Step 2:** `npm run check:i18n` không còn dòng nào của 3 file; `npm run build` qua.
- [ ] **Step 3:** Commit `fix: i18n danh sách và tạo cuộc họp (#41)`.

### Task 6: Meeting — chi tiết và phòng họp (#41)

**Files:**
- Create: `features/meeting/constants/demoTranscript.ts`
- Modify: `features/meeting/components/MeetingDetailModal.tsx`, `MeetingRoomModal.tsx`
- Modify: `src/i18n/locales/{vi,en}/meeting.json`

**Interfaces:**
- Consumes: `getMeetingStatusLabel`, `getMeetingSignalTypeLabel` (Task 2), `getDateLocale` (Task 1); key có sẵn `meeting:ai.*`, `room.*`, `participants.*`, `leaveMeeting`, `endMeeting`.
- Produces: `buildDemoTranscript(host: string, member1: string, member2: string): string`; key `meeting:detail.{fallbackTitle, projectLine ({{project}}, {{organizer}}), tabOverview, tabTranscript, tabAi, loading, status, scheduledAt, startedAt, endedAt, notStarted, notEnded, participants ({{count}}), errors.load}`, `meeting:transcript.{title, hint, demo, save, saving, placeholder, required, saved, saveFailed}`, `meeting:ai.{panelTitle, panelHint, needTranscript, run, rerun, analyzing, analyzingTitle, analyzingBody, noTranscript, noTranscriptHint, noSignals, noSignalsHint, filterAll, filterActionItem, filterDecision, filterRiskBlocker, filterRequirement, priority ({{value}}), assignee ({{name}}), noAssignee, deadline ({{value}}), creating, createTask, converted, extractedCount ({{count}}), convertedNamed ({{title}}), errors.{extract, convert, reject}}` (dùng lại `ai.reject` cho nút "Bỏ qua"), `meeting:room.{endedByHost, endedRedirect, notFound, confirmEnd, endFailed, ending}`.

- [ ] **Step 1:** Chuyển mẫu thoại demo sang `buildDemoTranscript` (giữ nguyên chữ tiếng Việt, comment giải thích lý do), `MeetingDetailModal` gọi hàm này.
- [ ] **Step 2:** Thay chuỗi cứng còn lại; bảng nhãn loại tín hiệu (dòng 219–255) dùng `getMeetingSignalTypeLabel`, giữ icon/màu tại chỗ; mảng bộ lọc (dòng 585–589) dựng trong render. `forceExitRoom(data.message || t('meeting:room.endedByHost', …))`.
- [ ] **Step 3:** `npm run check:i18n` → PASS toàn bộ (cả (a) và (b)); `npm run build` qua.
- [ ] **Step 4:** Kiểm tay (`docker compose up -d`, `mvn spring-boot:run`, `npm run dev`): chuyển sang English, mở chi tiết cuộc họp → "Demo transcript" → lưu → trích xuất AI vẫn ra gợi ý; vào phòng họp, kết thúc → thông báo kết thúc hiện theo ngôn ngữ.
- [ ] **Step 5:** Commit `fix: i18n chi tiết cuộc họp và phòng họp (#41)`.

### Task 7: Đóng phiên 9d

- [ ] **Step 1:** `mvn test`, `npm run build`, `npm run check:i18n` đều qua. Kiểm tay đổi ngôn ngữ khi đang mở popover thông báo và trang nhật ký (Review Focus dòng 1).
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/i18n-leftover` so với `bonus/cleanupprj` (chú ý: key sót/sai namespace, chữ en tự nhiên, interpolation đúng tên biến, nhãn tính ở phạm vi module, đổi hành vi ngoài ý muốn như ngưỡng thời gian); sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #41, #44, #45 xuống "Đã sửa" (ngày, `fix/i18n-leftover`); cập nhật "Nhóm lỗi cùng gốc" nếu có nhóm i18n. Lỗi mới ghi cuối bảng.
- [ ] **Step 4:** Cập nhật `CLAUDE.md`: `meeting`, `notification`, `activitylog` (frontend dùng i18n, mapper `getMeetingStatusLabel`/`getMeetingSignalTypeLabel`/`getActivityActionLabel`, `formatRelativeTime`; mẫu thoại demo cố ý tiếng Việt); root `CLAUDE.md` mục Commands frontend thêm `npm run check:i18n`, mục i18n thêm `getDateLocale` cho ngày giờ. `docs/TnTask_i18n_Guide.md` mục 7: ngày giờ đã xử lý bằng `getDateLocale`.
- [ ] **Step 5:** Đánh dấu ✅ Phiên 9d kèm ngày. Commit `docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên i18n`. Gộp các commit của `fix/i18n-leftover` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 10a: AI và Chat còn sót

> Nhánh `fix/ai-chat-leftover` tách từ `bonus/cleanupprj` (đã có Phiên 1–9d). Không migration. Lỗi: #68, #69, #70, #71, #72, #78. Backend kiểm bằng `mvn test` (Mockito), frontend bằng `npm run build` và `npm run check:i18n`.

**Quyết định của phiên (cần người dùng duyệt):**
- **#68 thứ tự trong `extractSignalsFromMeeting`:** (1) đọc khóa `(type, lower(title))` của gợi ý `PENDING` bằng projection (không nạp entity vào persistence context), (2) `DELETE ... WHERE meetingTranscriptId = :id AND status = 'PENDING'` (JPQL bulk), (3) **sau đó** mới đọc danh sách gợi ý còn lại (= đã xử lý). Nhờ vậy gợi ý được PM chấp nhận ngay trước câu DELETE không bị xóa (Postgres đánh giá lại `status` của hàng vừa bị UPDATE), có trong danh sách trả về, và vẫn chặn trùng. Không cần `clearAutomatically` vì trước câu DELETE không có entity `AiSuggestion` nào được nạp.
- **#78 "mới":** gợi ý vừa lưu có khóa `(type, lower(title))` **không** nằm trong tập khóa `PENDING` của lần trước. `notifyManagersPending` nhận số gợi ý mới này; bằng 0 thì không gửi. Response vẫn trả mọi gợi ý vừa lưu.
- **#71:** ứng viên assignee = thành viên ACTIVE ∪ OWNER ACTIVE của workspace chưa có dòng `project_member` ACTIVE (lấy từ `ProjectSecurityService.getUserIdsWithProjectAccess(project)` trừ id thành viên, nạp `User` bằng `UserRepository.findAllById`), bỏ tài khoản `LOCKED`. Owner được bọc thành `ProjectMember` tạm (không lưu) với `role = PROJECT_MANAGER` để dùng lại toàn bộ các bước so khớp. `TaskService.createTask` đã chấp nhận owner làm assignee (`findActiveProjectUser` bước 3). Chỉ sửa `resolveAssigneeUserId`; `disambiguate*Assignee` giữ nguyên.
- **#70:** phản hồi vào thread có tin gốc gắn task đã xóa mềm → 400 "Công việc của tin nhắn gốc đã bị xóa".
- **#72 backend:** `@MessageExceptionHandler` trong `ChatWebSocketController` bắt mọi lỗi lọt ra ngoài `try` (chuyển đổi payload, `@Valid`, không nhận diện được người gửi). Có principal → gửi `ChatSendErrorResponse` về `/user/queue/errors`, `clientMessageId` đọc best-effort từ payload thô (JSON `byte[]`/`String`, lỗi đọc → `null`). Không có principal → chỉ log (không có đích để gửi). Thông báo: `AppException` → message của nó; `MessageConversionException` hoặc `MethodArgumentNotValidException` (messaging) → "Dữ liệu tin nhắn không hợp lệ"; còn lại → `GENERIC_SEND_ERROR`.
- **#72 frontend:** sau khi gửi STOMP thành công, `setTimeout(PENDING_SEND_TIMEOUT_MS = 15000)` gọi `markFailed(tempId)` (hàm này chỉ đụng tin còn `isPending`, nên vô hại khi echo đã về). Lỗi STOMP có `clientMessageId = null` vẫn bị bỏ qua, timeout lo phần đó.
- **#69:** `api-client` trả `Error` thuần (mất mã HTTP), nên không phân biệt 409: mọi lỗi convert/reject đều (a) hiện thông báo lỗi (message backend hoặc fallback i18n) và (b) tải lại danh sách gợi ý từ server để trạng thái/nút khớp thực tế. Nút thao tác chỉ hiện khi `status === 'PENDING'`; `EDITED` hiện nhãn "Đã xử lý" (`chat:ai.processed`, `meeting:ai.processed`). Chuỗi cứng có sẵn trong `MessageItem` ngoài phần này giữ nguyên (thuộc phạm vi khác); chuỗi mới đều qua `t()`.

## Review Focus

- **PM chuyển đổi gợi ý đúng lúc người khác bấm trích xuất lại:** gợi ý `ACCEPTED` và `ai_trace_link` còn nguyên, có trong response, và không bị tạo lại thành `PENDING` trùng. Test Task 1 kiểm thứ tự gọi (DELETE có điều kiện trước, đọc danh sách sau) và không bao giờ gọi `deleteAll`.
- **Trích xuất lại cho ra đúng các gợi ý cũ:** không có thông báo nào; thêm một gợi ý mới → thông báo ghi đúng "1 đề xuất". Test Task 1.
- **Owner cũng có dòng `project_member` ACTIVE:** không bị thêm hai lần; owner `LOCKED` không được chọn. Test Task 2.
- **STOMP frame có payload không phải JSON / UUID sai:** client vẫn thoát trạng thái "đang gửi" (lỗi kèm `clientMessageId` nếu đọc được, nếu không thì timeout 15 s). Test Task 4 cho cả hai trường hợp payload.
- **Bấm "Tạo Task" trên gợi ý vừa bị người khác từ chối:** thấy thông báo lỗi và gợi ý chuyển sang "Đã bỏ qua", không còn nút. Kiểm tay Task 5.

---

### Task 1: Trích xuất lại Meeting — DELETE có điều kiện, chỉ báo gợi ý mới (#68, #78)

**Files:**
- Create: `tntask-backend/src/main/java/com/tntask/modules/ai/suggestion/repository/AiSuggestionKeyView.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/suggestion/repository/AiSuggestionRepository.java`
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java:249-290` (`extractSignalsFromMeeting`), `:728` (`suggestionKey`)
- Test: `tntask-backend/src/test/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceTest.java`

**Interfaces:**
- Produces: `interface AiSuggestionKeyView { String getType(); String getTitle(); }`; trong `AiSuggestionRepository`:
  - `@Query("SELECT s.type AS type, s.title AS title FROM AiSuggestion s WHERE s.meetingTranscriptId = :id AND s.status = 'PENDING'") List<AiSuggestionKeyView> findPendingKeysByMeetingTranscriptId(@Param("id") UUID meetingTranscriptId)`
  - `@Modifying(flushAutomatically = true) @Query("DELETE FROM AiSuggestion s WHERE s.meetingTranscriptId = :id AND s.status = 'PENDING'") int deletePendingByMeetingTranscriptId(@Param("id") UUID meetingTranscriptId)`
- Produces: `private String suggestionKey(String type, String title)` (bản `suggestionKey(AiSuggestion)` gọi lại hàm này).

- [ ] **Step 1: Sửa test cũ và viết test mới**
  - Sửa `extractSignalsFromMeeting_Rerun_KeepsProcessedDeletesPending`: stub `findPendingKeysByMeetingTranscriptId(tid)` → khóa của "Cũ đang chờ"; `findByMeetingTranscriptIdOrderByCreatedAtDesc(tid)` → chỉ 3 gợi ý đã xử lý; `verify(aiSuggestionRepository).deletePendingByMeetingTranscriptId(tid)`, `verify(aiSuggestionRepository, never()).deleteAll(any())`; giữ các assert cũ (1 gợi ý lưu, `result.size() == 4`).
  - `extractSignalsFromMeeting_DeletesPendingBeforeReadingProcessed`: `InOrder` trên `aiSuggestionRepository`: `findPendingKeysByMeetingTranscriptId` → `deletePendingByMeetingTranscriptId` → `findByMeetingTranscriptIdOrderByCreatedAtDesc`. Lần đọc sau DELETE trả về một gợi ý `ACCEPTED` tên "Viết API meeting" (giả lập PM vừa chấp nhận) và Gemini trả lại đúng gợi ý đó → `saveAll` không được gọi, response chứa gợi ý `ACCEPTED`.
  - `extractSignalsFromMeeting_SameSuggestionsAsBefore_NoNotification`: khóa PENDING cũ = `ACTION_ITEM|viết api meeting`, Gemini trả "Viết API meeting" → `saveAll` có 1 phần tử, `verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any())`.
  - `extractSignalsFromMeeting_OneNewSuggestion_NotifiesCountOne`: khóa cũ như trên, Gemini trả "Viết API meeting" + "Sửa lỗi đăng nhập", `getManagerUserIds` → `{pm2}` → `createNotification(eq(pm2), eq("AI_SUGGESTION_PENDING"), any(), argThat(c -> c.startsWith("1 đề xuất AI mới")), eq("MEETING"), eq(meetingId))`.
  - Test #45 meeting hiện có (dòng ~1155) stub thêm `findPendingKeysByMeetingTranscriptId` → `List.of()` nếu strict stubs đòi.
- [ ] **Step 2:** `mvn test -Dtest=AiExtractionServiceTest` → FAIL (chưa có hai hàm repository).
- [ ] **Step 3:** Cài projection, hai hàm repository, `suggestionKey(String, String)`, và viết lại đoạn đầu `extractSignalsFromMeeting` theo thứ tự (1) khóa PENDING → `Set<String> previousPendingKeys`, (2) `deletePendingByMeetingTranscriptId`, (3) `processed = findByMeetingTranscriptIdOrderByCreatedAtDesc(...)` (lọc thêm `!PENDING` cho chắc). Sau `saveAll`: `int newCount = (int) saved.stream().filter(s -> !previousPendingKeys.contains(suggestionKey(s))).count()` truyền vào `notifyManagersPending`. Cập nhật comment `#68/#78`.
- [ ] **Step 4:** `mvn test -Dtest=AiExtractionServiceTest` → PASS.
- [ ] **Step 5:** Commit `fix: trích xuất lại cuộc họp chỉ xóa gợi ý PENDING bằng DELETE có điều kiện, chỉ báo gợi ý mới (#68, #78)`.

### Task 2: Owner workspace là ứng viên assignee của AI (#71)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceImpl.java:956-972` (`resolveAssigneeUserId`, thêm field `UserRepository userRepository`)
- Test: `tntask-backend/src/test/java/com/tntask/modules/ai/extraction/service/AiExtractionServiceTest.java` (thêm `@Mock UserRepository userRepository`)

**Interfaces:**
- Consumes: `ProjectSecurityService.getUserIdsWithProjectAccess(Project): Set<UUID>`, `UserRepository.findAllById(Iterable<UUID>): List<User>`.
- Produces: `private List<ProjectMember> loadAssigneeCandidates(Project project)` — thành viên ACTIVE không `LOCKED` + owner tạm như mô tả ở "Quyết định".

- [ ] **Step 1: Viết test** (dùng helper `convertAndCaptureAssignees`)
  - `resolveAssignee_WorkspaceOwnerWithoutMemberRow_Matched`: thành viên = `other`; `getUserIdsWithProjectAccess(testProject)` → `{other.id, owner.id}`; `userRepository.findAllById` → `[owner]` (tên "Chủ Workspace"); gợi ý "Chủ Workspace" → assignee `[owner.id]`.
  - `resolveAssignee_LockedOwner_FallsBackToConverter`: như trên nhưng owner `LOCKED` → `[userId]`.
  - `resolveAssignee_OwnerAlsoMember_NotLoadedTwice`: `getUserIdsWithProjectAccess` → `{other.id}` (owner chính là `other`) → `verify(userRepository, never()).findAllById(any())`, assignee `[other.id]`.
- [ ] **Step 2:** `mvn test -Dtest=AiExtractionServiceTest` → FAIL ở test đầu.
- [ ] **Step 3:** Cài `loadAssigneeCandidates`, gọi ở đầu `resolveAssigneeUserId` thay cho đoạn nạp/lọc `activeMembers`; chỉ gọi `findAllById` khi tập id owner thiếu dòng không rỗng.
- [ ] **Step 4:** `mvn test -Dtest=AiExtractionServiceTest` → PASS.
- [ ] **Step 5:** Commit `fix: AI chọn được owner workspace làm assignee (#71)`.

### Task 3: Trả lời thread của task đã xóa → 400 (#70)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/service/ChatServiceImpl.java:94`
- Test: `tntask-backend/src/test/java/com/tntask/modules/chat/service/ChatServiceTest.java`

- [ ] **Step 1:** Test `sendMessage_ReplyToMessageOfDeletedTask_BadRequest`: tin gốc thuộc project, `parentMessage = null`, `task` có `deletedAt = now`; request có `parentMessageId` → `AppException` 400 "Công việc của tin nhắn gốc đã bị xóa", `verify(chatMessageRepository, never()).save(any())`.
- [ ] **Step 2:** `mvn test -Dtest=ChatServiceTest` → FAIL.
- [ ] **Step 3:** Sau `task = parentMessage.getTask();`: `task != null && task.getDeletedAt() != null` → ném lỗi trên.
- [ ] **Step 4:** `mvn test -Dtest=ChatServiceTest` → PASS.
- [ ] **Step 5:** Commit `fix: chặn trả lời thread của công việc đã xóa (#70)`.

### Task 4: Lỗi STOMP ngoài `try` và timeout tin đang gửi (#72)

**Files:**
- Modify: `tntask-backend/src/main/java/com/tntask/modules/chat/controller/ChatWebSocketController.java`
- Test: `tntask-backend/src/test/java/com/tntask/modules/chat/controller/ChatWebSocketControllerTest.java` (thêm `@Spy ObjectMapper objectMapper = new ObjectMapper()`)
- Modify: `tntask-frontend/src/features/chat/hooks/useChatMessages.ts:288-305`

**Interfaces:**
- Produces: `static final String INVALID_PAYLOAD_ERROR = "Dữ liệu tin nhắn không hợp lệ"`; `@MessageExceptionHandler public void handleUnhandledException(Exception e, Principal principal, Message<?> message)`; `private String readClientMessageId(Object payload)` (`byte[]` hoặc `String` → `objectMapper.readTree(...).path("clientMessageId")`, text hoặc `null`; mọi lỗi → `null`).

- [ ] **Step 1: Viết test**
  - `handleUnhandledException_ConversionError_SendsInvalidPayloadWithClientId`: `MessageBuilder.withPayload("{\"clientMessageId\":\"c-9\",\"projectId\":\"khong-phai-uuid\"}".getBytes(UTF_8)).build()`, ngoại lệ `new MessageConversionException("bad")` → `convertAndSendToUser(principal.getName(), "/queue/errors", new ChatSendErrorResponse("c-9", "Dữ liệu tin nhắn không hợp lệ"))`.
  - `handleUnhandledException_NonJsonPayload_SendsErrorWithNullClientId`: payload `"abc".getBytes()` → `ChatSendErrorResponse(null, "Dữ liệu tin nhắn không hợp lệ")`.
  - `handleUnhandledException_AppException_UsesItsMessage`: `AppException("Không thể nhận diện danh tính người gửi", UNAUTHORIZED)` → gửi đúng message đó.
  - `handleUnhandledException_NoPrincipal_SendsNothing`: principal `null` → `verifyNoInteractions(messagingTemplate)`.
- [ ] **Step 2:** `mvn test -Dtest=ChatWebSocketControllerTest` → FAIL (chưa có hàm).
- [ ] **Step 3:** Cài handler và `readClientMessageId`; thêm field `ObjectMapper objectMapper`. Sửa comment class (#72).
- [ ] **Step 4:** `mvn test -Dtest=ChatWebSocketControllerTest` → PASS.
- [ ] **Step 5:** Frontend: hằng `PENDING_SEND_TIMEOUT_MS = 15000` ở đầu `useChatMessages.ts`; khi `sendWsMessage` trả `true` thì `setTimeout(() => markFailed(tempId), PENDING_SEND_TIMEOUT_MS)`. `npm run build` qua.
- [ ] **Step 6:** Commit `fix: báo lỗi STOMP ngoài try và hết giờ chờ tin đang gửi (#72)`.

### Task 5: Frontend hiện lỗi convert/reject, ẩn nút với gợi ý đã xử lý (#69)

**Files:**
- Modify: `tntask-frontend/src/features/chat/components/MessageItem.tsx:75-121`, `:531-597`
- Modify: `tntask-frontend/src/features/meeting/components/MeetingDetailModal.tsx:188-218`, `:662-760`
- Modify: `tntask-frontend/src/i18n/locales/{vi,en}/chat.json`, `{vi,en}/meeting.json`

**Interfaces:**
- Produces: key `chat:ai.processed` ("Đã xử lý" / "Processed"), `chat:ai.errors.convert` ("Không tạo được công việc từ gợi ý" / "Could not create a task from this suggestion"), `chat:ai.errors.reject` ("Không bỏ qua được gợi ý" / "Could not dismiss this suggestion"), `meeting:ai.processed` (như chat).

- [ ] **Step 1: Chat.** State `actionError: { id: string; message: string } | null`. `catch` của convert/reject: `setActionError({ id, message: err?.message || t('chat:ai.errors.convert'|'reject', …) })` rồi `chatApi.getSuggestionsForMessage(message.id).then(setSuggestions).catch(() => {})`; bấm lại thì xóa lỗi. Hiện lỗi một dòng chữ đỏ (`text-[11px] text-error`) dưới gợi ý có `id` trùng. Nhánh hiển thị: `ACCEPTED` → như cũ, `REJECTED` → như cũ, `status !== 'PENDING'` → `t('chat:ai.processed', 'Đã xử lý')`, `!canReview` → như cũ, còn lại → nút.
- [ ] **Step 2: Meeting.** `const isPending = item.status === 'PENDING'`; hai khối "Chờ Trưởng dự án duyệt" và nút thao tác đổi điều kiện `!isAccepted && !isRejected` → `isPending`; `EDITED` dùng kiểu thẻ của `isRejected` và hiện `t('meeting:ai.processed', 'Đã xử lý')` ở dải dưới. `catch` của convert/reject giữ `setErrorMsg`, thêm tải lại `meetingApi.getSuggestions(meetingId).then(setSuggestions).catch(() => {})`.
- [ ] **Step 3:** `npm run build` và `npm run check:i18n` qua.
- [ ] **Step 4:** Kiểm tay (`docker compose up -d`, `mvn spring-boot:run`, `npm run dev`): hai tab cùng PM, tab A bỏ qua một gợi ý chat, tab B bấm "Tạo Task" trên gợi ý đó → thấy lỗi ("Chỉ có thể chuyển đổi gợi ý đang chờ duyệt" hoặc "Gợi ý này vừa được người khác xử lý"), gợi ý chuyển sang "Đã bỏ qua". Lặp lại trong chi tiết cuộc họp. Gợi ý `EDITED` (sửa tay trong DB: `UPDATE ai_suggestion SET status='EDITED' WHERE id=…`) không có nút.
- [ ] **Step 5:** Commit `fix: hiện lỗi chuyển đổi/từ chối gợi ý AI, ẩn nút với gợi ý đã xử lý (#69)`.

### Task 6: Đóng phiên 10a

- [ ] **Step 1:** `mvn test`, `npm run build`, `npm run check:i18n` đều qua.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/ai-chat-leftover` so với `bonus/cleanupprj` (chú ý: thứ tự đọc/xóa và persistence context ở Task 1, owner tạm không bị lưu nhầm ở Task 2, `@MessageExceptionHandler` không nuốt lỗi của các `@MessageMapping` khác, timeout không đánh dấu nhầm tin đã về); sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #68, #69, #70, #71, #72, #78 xuống "Đã sửa" (ngày, `fix/ai-chat-leftover`); cập nhật "Nhóm lỗi cùng gốc". Lỗi mới ghi cuối bảng.
- [ ] **Step 4:** Cập nhật `CLAUDE.md`: `ai` (trích xuất lại: DELETE có điều kiện + thông báo chỉ cho gợi ý mới, bỏ câu "Re-extracting a meeting notifies again"; assignee gồm owner; frontend ẩn nút khi không `PENDING`, tải lại khi lỗi; `Phụ thuộc` thêm `ProjectSecurityService.getUserIdsWithProjectAccess`, auth `UserRepository.findAllById`), `chat` (thread của task đã xóa → 400; `@MessageExceptionHandler` thay câu "#72 still not reported"; timeout 15 s ở `useChatMessages`), `project` (`Được dùng bởi` ai thêm `getUserIdsWithProjectAccess`), `auth` (`Được dùng bởi` thêm ai `UserRepository.findAllById` nếu file có dòng đó).
- [ ] **Step 5:** Đánh dấu ✅ Phiên 10a kèm ngày. Commit `docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên 10a`. Gộp các commit của `fix/ai-chat-leftover` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).

---

# Phiên 10d: Frontend realtime và i18n còn sót

> Nhánh `fix/fe-leftover` tách từ `bonus/cleanupprj` (đã có Phiên 1–10a). Chỉ sửa frontend, không migration, không đổi API. Lỗi: #84, #85, #86, #87, #88, #89, #90, #91, #92. Không có test runner frontend: mỗi task kiểm bằng `npm run build` và `npm run check:i18n`, các hành vi realtime/phòng họp kiểm tay.

**Quyết định của phiên (cần người dùng duyệt):**
- **#84:** `onStompError` → `refreshAccessToken()` lỗi **không phải** xác thực (5xx, timeout, mạng) thì lên lịch kết nối lại sau `5 s · 2^n` (tối đa 60 s, `n` = số lần liên tiếp, về 0 khi `onConnect`), đặt lại `authRetried = false` để lần CONNECT bị từ chối kế tiếp lại được refresh. Timer lưu ở `refreshRetryTimer`, `disconnect()` hủy nó; lúc chạy kiểm `this.client === stompClient && !this.isExplicitlyClosed`. Lỗi xác thực giữ như cũ (`forceLogout`).
- **#85:** `beforeConnect` nhận `null` → sau `deactivate()`, nếu `this.client === stompClient` thì `this.client = null` và `setStatus('DISCONNECTED')`, để `subscribe()` sau khi đăng nhập lại gọi `connect()`.
- **#86:** `script.onerror` gỡ thẻ script (`script.remove()`) trước khi bật khung lỗi. Nhánh "thẻ script đã có" nghe cả `load` lẫn `error` (`{ once: true }`); effect có cờ `cancelled` trong cleanup để listener của lần chạy cũ không khởi tạo Jitsi lần nữa.
- **#87:** thêm `t` vào deps của effect nghe WebSocket và effect heartbeat trong `MeetingRoomModal`.
- **#88:** helper mới `shared/utils/uiMessage.ts`. Banner lưu `UiMessage` thay cho chuỗi:
  - `type UiMessage = { key: string; fallback: string; params?: Record<string, unknown> } | { text: string }`
  - `uiKey(key, fallback, params?)` → dạng key (dịch lúc render, đổi ngôn ngữ thì đổi theo).
  - `uiError(err, key, fallback)` → `{ text }` nếu lỗi có thông báo từ server (`err.response.data.message` hoặc `err.message`; thông báo backend luôn tiếng Việt, giữ nguyên), không thì dạng key.
  - `formatUiMessage(t, m)` → chuỗi để render (`t(m.key, { defaultValue: m.fallback, ...m.params })`).
  - Áp dụng ở 6 component của #88. `alert(...)` giữ nguyên (hiện một lần, không lưu state).
- **#89:** `en/meeting.json` `transcript.placeholder`: dòng đầu ghi "Without a Gemini API key, the offline extractor only understands Vietnamese keywords, e.g.:", sau đó là mẫu tiếng Việt như bản `vi`. Bản `vi` giữ nguyên.
- **#90 (`check-i18n.mjs`):**
  - So key: duyệt hợp tập file của `vi/` và `en/` (báo cả file chỉ có ở `en/`); bỏ hậu tố số nhiều `_zero|_one|_two|_few|_many|_other` trước khi so (để `en` có `_one` mà `vi` không cần).
  - Quét chữ: thay việc bỏ cả dòng bằng xóa phần không cần quét, giữ số dòng: comment khối `/* … */` (gồm `{/* … */}`), comment dòng `// …` (không đụng `://`), chuỗi trong `console.x(...)`, `t('key', 'fallback')`, `defaultValue:`/`defaults=`, và mọi cặp `'ns:key', 'fallback'` (để `uiKey`/`uiError` của #88 không bị báo).
  - Thêm luật chữ tiếng Anh/không dấu viết cứng: (a) chữ JSX giữa hai thẻ `>…<` có từ ≥ 2 chữ cái, (b) chuỗi trong thuộc tính `title|placeholder|aria-label|alt|label="…"` có chữ cái. Bỏ qua chuỗi chỉ gồm ký hiệu/số/khoảng trắng và khối chữ có `{` (biểu thức). Lỗi thật lộ ra trong 3 feature đang quét thì sửa bằng `t()` trong cùng task.
- **#91:** `en/activitylog.json` thêm `view.total_one` "Total: <b>{{count}}</b> event"; `en/meeting.json` thêm `ai.extractedCount_one` "Extracted {{count}} work signal from the meeting!", `list.ongoingCount` → "{{count}} live meetings" + `list.ongoingCount_one` "{{count}} live meeting", `ai.assignedTo` → "Suggested assignee: {{name}}". `<Trans>` của `view.total` thêm prop `count`. Các key `{{count}}` ở namespace khác ngoài phạm vi.
- **#92:** `useThreadReplies.sendReply` qua STOMP gửi kèm `clientMessageId` (`reply-<uuid>`) và trả về Promise chỉ xong khi: echo về trên `/topic/message/{id}/replies` có cùng `clientMessageId` (resolve), lỗi trên `/user/queue/errors` có cùng `clientMessageId` (reject `Error(message)`), hoặc hết `REPLY_SEND_TIMEOUT_MS = 15000` (reject `Error(t('chat:thread.errors.timeout', …))`). `ChatInput` đã `await onSendMessage`, `alert` lỗi và **giữ nội dung ô nhập** khi lỗi, nên không cần tin lạc quan. Unmount thì hủy các timer đang chờ. Hết giờ mà tin thật ra đã lưu thì người dùng có thể gửi trùng (chấp nhận, giống #72).

## Review Focus

- **Refresh 5xx kéo dài:** không có vòng lặp dày (khoảng cách tăng tới 60 s), `disconnect()`/đăng xuất giữa chừng không để lại timer kết nối lại, và không có hai client STOMP cùng chạy. Kiểm tay Task 1.
- **Đăng xuất ở `/login` rồi đăng nhập lại (SPA):** realtime kết nối lại mà không cần F5. Kiểm tay Task 1.
- **Mở phòng họp khi `external_api.js` bị chặn, đóng, bật mạng, mở lại:** phòng tải được; không khởi tạo Jitsi hai lần. Kiểm tay Task 2.
- **`check:i18n` mới:** không báo nhầm URL `https://` là comment, không bỏ sót chữ đứng sau `{/* … */}` cùng dòng; chạy trên code hiện tại phải OK sau khi sửa các chỗ nó tìm ra. Task 4 kiểm bằng file mẫu tạm.
- **Thread reply bị server từ chối:** thấy lỗi, nội dung ô nhập còn nguyên; tin chính trong kênh (dùng `useChatMessages`, cùng nghe `/user/queue/errors`) không bị ảnh hưởng. Kiểm tay Task 6.

---

### Task 1: WebSocket kết nối lại sau refresh lỗi không xác thực, trạng thái khi phiên hết (#84, #85)

**Files:**
- Modify: `tntask-frontend/src/shared/lib/websocket-client.ts` (`beforeConnect`, `onConnect`, `onStompError`, `disconnect`)

**Interfaces:**
- Produces (private): `refreshRetryTimer: ReturnType<typeof setTimeout> | null`, `refreshRetryCount: number`, `private clearRefreshRetry(): void`.

- [ ] **Step 1:** `beforeConnect`: nhánh `!currentToken` thêm `if (this.client === stompClient) { this.client = null; this.setStatus('DISCONNECTED'); }` sau `deactivate()`; sửa comment (#85).
- [ ] **Step 2:** `onStompError` `.catch`: lỗi không phải xác thực → `authRetried = false`, `delay = Math.min(5000 * 2 ** refreshRetryCount, 60000)`, `refreshRetryCount++`, `refreshRetryTimer = setTimeout(() => { nếu client vẫn là stompClient và chưa đóng chủ động: client = null; status = 'DISCONNECTED'; connect() }, delay)`. `onConnect` đặt `refreshRetryCount = 0`. `disconnect()` gọi `clearRefreshRetry()`. Comment #84.
- [ ] **Step 3:** `npm run build` qua.
- [ ] **Step 4:** Kiểm tay: (a) tắt backend khi đang mở app có token hết hạn → console thấy lần thử lại cách 5, 10, 20 s…; bật lại backend → `CONNECTED`. (b) Xóa refresh token trong storage, để access token hết hạn, vào `/login` → trạng thái `DISCONNECTED`; đăng nhập → realtime chạy (thông báo đẩy về) không cần F5.
- [ ] **Step 5:** Commit `fix: WebSocket kết nối lại khi refresh lỗi mạng/5xx, về DISCONNECTED khi phiên hết (#84, #85)`.

### Task 2: Phòng họp: thẻ script lỗi và deps `t` (#86, #87)

**Files:**
- Modify: `tntask-frontend/src/features/meeting/components/MeetingRoomModal.tsx:88-124`, `:145-254`

- [ ] **Step 1:** Effect khởi tạo Jitsi: `let cancelled = false`; `initJitsi` trả về ngay nếu `cancelled`; `script.onerror` → `script.remove()` rồi `if (!cancelled) setUseIframeFallback(true)`; nhánh thẻ đã có: `addEventListener('load', …, { once: true })` và `addEventListener('error', () => { existingScript.remove(); if (!cancelled) setUseIframeFallback(true); }, { once: true })`; cleanup đặt `cancelled = true`.
- [ ] **Step 2:** Thêm `t` vào deps hai effect (dòng 104, 124).
- [ ] **Step 3:** `npm run build` qua.
- [ ] **Step 4:** Kiểm tay: DevTools chặn URL `external_api.js` → mở phòng thấy khung lỗi; đóng modal (không bấm "Thử lại"), bỏ chặn, mở lại → phòng tải được. Trong phòng đổi ngôn ngữ sang English, PM kết thúc họp ở tab khác → thông báo bằng tiếng Anh.
- [ ] **Step 5:** Commit `fix: phòng họp gỡ thẻ script lỗi, t trong deps effect (#86, #87)`.

### Task 3: Banner lưu key thay vì chuỗi đã dịch (#88)

**Files:**
- Create: `tntask-frontend/src/shared/utils/uiMessage.ts`
- Modify: `tntask-frontend/src/features/meeting/components/{MeetingDetailModal,CreateMeetingModal,ProjectMeetingTab,WorkspaceMeetingHub}.tsx`, `tntask-frontend/src/features/activitylog/components/{ProjectActivityLogView,TaskActivityHistoryTab}.tsx`

**Interfaces:**
- Produces: `UiMessage`, `uiKey(key: string, fallback: string, params?: Record<string, unknown>): UiMessage`, `uiError(err: unknown, key: string, fallback: string): UiMessage`, `formatUiMessage(t: TFunction, m: UiMessage): string` (như "Quyết định").

- [ ] **Step 1:** Viết `uiMessage.ts`.
- [ ] **Step 2:** Đổi `useState<string | null>` của `error`/`errorMsg`/`successMsg` sang `useState<UiMessage | null>`; mọi `setX(t(k, fb, p))` → `setX(uiKey(k, fb, p))`, mọi `setX(err?.response?.data?.message || err?.message || t(k, fb))` → `setX(uiError(err, k, fb))`; chỗ render `{x}` → `{formatUiMessage(t, x)}`. Không đổi key, không đổi fallback.
- [ ] **Step 3:** `npm run build` qua. (`npm run check:i18n` hiện tại có thể báo `uiKey('…', '…')` vì chưa nhận dạng cặp key–fallback; Task 4 sửa, nên kiểm i18n ở cuối Task 4.)
- [ ] **Step 4:** Kiểm tay: trong chi tiết cuộc họp lưu biên bản rỗng → banner lỗi tiếng Việt; đổi sang English → banner đổi theo. Tương tự banner "đã trích xuất N tín hiệu".
- [ ] **Step 5:** Commit `fix: banner lỗi/thành công lưu key i18n thay vì chuỗi đã dịch (#88)`.

### Task 4: Vá `check:i18n` (#90)

**Files:**
- Modify: `tntask-frontend/scripts/check-i18n.mjs`
- Modify (nếu luật mới tìm ra): các file trong `features/{meeting,notification,activitylog}` và `{vi,en}/<ns>.json` tương ứng

- [ ] **Step 1:** So key theo "Quyết định" (hợp tập file, bỏ hậu tố số nhiều).
- [ ] **Step 2:** Quét chữ theo "Quyết định": hàm `strip(content)` xóa comment, chuỗi `console`, `t(...)`, `defaultValue`, cặp `'ns:key', '…'` (giữ `\n`); luật tiếng Việt chạy trên bản đã xóa; thêm hai luật tiếng Anh/không dấu.
- [ ] **Step 3:** Kiểm luật bằng file tạm `features/meeting/__i18n_probe.tsx` (xóa sau khi kiểm, không commit) chứa: `{/* ghi chú */} <span>Xin chào</span>`, `console.log('đã tải')`, `<p>Hello world</p>`, `<input placeholder="Search" />`, `const u = 'https://x.y/a'; // chú thích`, `uiKey('meeting:a.b', 'Thử')`. Kỳ vọng `npm run check:i18n` báo đúng 3 dòng (Xin chào, Hello world, Search), không báo 3 dòng còn lại. Thêm tạm `en/zz.json` → báo "thiếu file vi/zz.json"; xóa.
- [ ] **Step 4:** Xóa file mẫu; chạy `npm run check:i18n` trên code thật, sửa từng chỗ bị báo bằng `t()` + key ở cả `vi/`, `en/` (hoặc, nếu là báo nhầm, chỉnh luật và ghi lý do trong comment script) tới khi OK. `npm run build` qua.
- [ ] **Step 5:** Commit `fix: vá lỗ hổng check:i18n (#90)`.

### Task 5: Chữ English: placeholder transcript, số nhiều, nhãn (#89, #91)

**Files:**
- Modify: `tntask-frontend/src/i18n/locales/en/meeting.json` (`transcript.placeholder`, `ai.extractedCount_one`, `ai.assignedTo`, `list.ongoingCount`, `list.ongoingCount_one`), `en/activitylog.json` (`view.total_one`)
- Modify: `tntask-frontend/src/features/activitylog/components/ProjectActivityLogView.tsx:188` (`<Trans count={totalElements}>`)

- [ ] **Step 1:** Sửa JSON theo "Quyết định" (#89, #91).
- [ ] **Step 2:** `npm run check:i18n` (đã bỏ hậu tố số nhiều ở Task 4) và `npm run build` qua.
- [ ] **Step 3:** Kiểm tay ở English: nhật ký có đúng 1 sự kiện → "Total: 1 event"; workspace có 1 phòng đang họp → "1 live meeting"; ô transcript trống hiện ghi chú bộ trích xuất offline.
- [ ] **Step 4:** Commit `fix: chữ English cho transcript, số nhiều và nhãn gợi ý (#89, #91)`.

### Task 6: Lỗi trả lời thread qua STOMP hiện cho người gửi (#92)

**Files:**
- Modify: `tntask-frontend/src/features/chat/hooks/useThreadReplies.ts`
- Modify: `tntask-frontend/src/i18n/locales/{vi,en}/chat.json` (`thread.errors.timeout`: "Không nhận được phản hồi từ máy chủ, vui lòng thử lại" / "No response from the server, please try again")

**Interfaces:**
- Produces: `const REPLY_SEND_TIMEOUT_MS = 15000`; ref `pendingRepliesRef: Map<string, { resolve(): void; reject(e: Error): void; timer: ReturnType<typeof setTimeout> }>`; `sendReply` giữ chữ ký, Promise chỉ resolve khi có echo (nhánh STOMP).

- [ ] **Step 1:** `handleIncomingReply`: nếu `reply.clientMessageId` có trong map → xóa timer, resolve, xóa khỏi map.
- [ ] **Step 2:** `useSubscription<ChatSendError>(parentMessageId ? '/user/queue/errors' : null, …)`: `clientMessageId` có trong map → reject `new Error(error.message)`; khác thì bỏ qua (để `useChatMessages` lo).
- [ ] **Step 3:** `sendReply` nhánh STOMP: tạo `clientMessageId = 'reply-' + uuid`, thêm vào payload, đăng ký vào map trước khi gửi, `await` Promise; `sent === false` thì gỡ khỏi map và fallback REST như cũ. Effect cleanup khi unmount/đổi `parentMessageId`: `clearTimeout` mọi timer và xóa map.
- [ ] **Step 4:** `npm run build` và `npm run check:i18n` qua.
- [ ] **Step 5:** Kiểm tay: mở thread của tin gắn task, xóa task ở tab khác, gửi trả lời → alert "Công việc của tin nhắn gốc đã bị xóa", nội dung còn trong ô nhập. Trả lời bình thường → ô nhập xóa sau khi echo về.
- [ ] **Step 6:** Commit `fix: báo lỗi trả lời thread gửi qua STOMP cho người gửi (#92)`.

### Task 7: Đóng phiên 10d

- [ ] **Step 1:** `mvn test` (không đổi backend, chạy để chắc), `npm run build`, `npm run check:i18n` đều qua.
- [ ] **Step 2:** Subagent review toàn bộ diff `fix/fe-leftover` so với `bonus/cleanupprj` (chú ý: timer kết nối lại và client cũ ở Task 1, cờ `cancelled` ở Task 2, mọi chỗ render banner đã qua `formatUiMessage` ở Task 3, regex của Task 4 không bỏ sót/báo nhầm, Promise của Task 6 luôn kết thúc); sửa lỗi tìm ra.
- [ ] **Step 3:** `KNOWN_BUGS.md`: chuyển #84–#92 xuống "Đã sửa" (ngày, `fix/fe-leftover`); cập nhật "Nhóm lỗi cùng gốc". Lỗi mới ghi cuối bảng.
- [ ] **Step 4:** Cập nhật `CLAUDE.md`: gốc (đoạn `websocket-client`: thử lại có giãn cách khi refresh lỗi mạng/5xx, `DISCONNECTED` khi phiên hết; đoạn i18n: `uiMessage` cho banner, luật mới của `check:i18n`), `chat` (thread reply có `clientMessageId`, chờ echo/lỗi/timeout 15 s; câu về `websocket-client`), `meeting` (phòng họp gỡ thẻ script lỗi), `activitylog` nếu có nhắc banner. `Phụ thuộc`/`Được dùng bởi` không đổi (chỉ thêm helper `shared/`).
- [ ] **Step 5:** Đánh dấu ✅ Phiên 10d kèm ngày. Commit `docs: cập nhật KNOWN_BUGS và CLAUDE.md sau phiên 10d`. Gộp các commit của `fix/fe-leftover` thành 1 commit vào `bonus/cleanupprj` (hỏi người dùng trước khi gộp).
