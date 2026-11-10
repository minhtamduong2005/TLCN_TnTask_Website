# TnTask Bugfix Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sửa 55 lỗi trong `docs/KNOWN_BUGS.md`, chia thành 9 phiên. Mỗi phiên sửa một nhóm lỗi, chạy trong một session Claude Code riêng, và `/clear` giữa các phiên. Phiên 1 đã có task chi tiết; các phiên sau tự viết task chi tiết ở bước đầu phiên.

**Architecture:** Mỗi phiên là một nhánh `fix/<tên>` tách từ `develop`, merge lại `develop` khi `mvn test` và `npm run build` đều qua. Sửa ở gốc trước (helper dùng chung trong `ProjectSecurityService` / `TokenProvider`), rồi mới tới các lỗi con.

**Tech Stack:** Spring Boot 3 / Java 21, JUnit 5 + Mockito (un  it test, không cần DB), JJWT, React + Vite (không có test runner, chỉ `npm run build` để type-check).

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
| 3. Loại thành viên | `fix/membership` | #2, #17, #19, #37, #50, #52 | (a) Loại hoặc rời workspace thì đặt mọi `project_member` của workspace đó thành `REMOVED`; nhận lời mời lại thì không khôi phục các dòng này. (b) Quyền assignee/participant/organizer kiểm tra thêm còn là thành viên ACTIVE. (c) #50: lưu subscription theo `(sessionId, projectId)` và đóng phiên WebSocket của user khi họ bị loại. (d) `changeMemberRole` chỉ áp dụng cho dòng `ACTIVE`. | 2 | ⏳ |
| 4. Tạm khóa và lưu trữ | `fix/suspension` | #8 | Chuyển `checkProjectActive` của Task/Sprint thành `ProjectSecurityService.requireWritable(Project)`, rồi gọi ở mọi thao tác ghi của Project, Chat, AI extract và Meeting. | 2 | ⏳ |
| 5. Quy tắc Sprint và Task | `fix/task-rules` | #9, #11, #12, #13, #18, #20, #21, #22, #24 (chuyển trạng thái) | Mọi đường đặt `sprintId` đi qua `TaskService.validateTargetSprint(UUID projectId, UUID sprintId)`; quick-create gọi `createTask`. **#18 dùng `JsonNullable`** (đã chốt): thêm dependency `org.openapitools:jackson-databind-nullable`, đăng ký bean `JsonNullableModule`, đổi các trường xóa được của `UpdateTaskRequest` (`sprintId`, `deadline`, `label`, `description`) sang `JsonNullable<T>`: `undefined` = giữ nguyên, `present(null)` = xóa. Frontend `TaskDetailModal` phải gửi `null` tường minh. Máy trạng thái task theo SRS 3.5.4. #13 cần migration partial unique index (`V7__...`). Phát hiện vòng phụ thuộc bằng DFS. | 1 | ⏳ |
| 6. Quy tắc AI và Chat | `fix/ai-chat-rules` | #27, #28, #29, #30, #33 | BR-AI-02 (gợi ý chat cũng cần PM, sửa trong `requireReviewPermission` của Phiên 1), BR-AI-05 (chặn `REJECTED`, không xóa cứng khi trích xuất lại, chống chuyển đổi đồng thời), guardrail meeting lưu đúng `workRelatedSignals`, chuẩn hóa output Gemini, mention phải là thành viên ACTIVE, giới hạn thread 1 cấp. | 1 | ⏳ |
| 7. Hợp đồng FE/BE và realtime | `fix/contracts` | #14, #23, #32, #42, #51, #53, #54, #55, #56 | `@JsonProperty("isRead")`, xóa avatar workspace, `@MessageExceptionHandler` + `/user/queue/errors` cho chat, Kanban/danh sách task lọc sự kiện WebSocket theo bộ lọc đang chọn, tiến độ Sprint nghe WebSocket, widget AI Signals theo project đang chọn, bộ lọc activity log (kể cả #56: query lọc trả 500 khi không có tham số), loại id trùng khi mời họp. | 1 | ⏳ |
| 8. Xác thực và phòng họp | `fix/auth-meeting` | #5, #6, #7, #36, #39, #46 | **#36 ký JWT JaaS** (đã chốt, có tài khoản 8x8 và private key): thêm vào `JaaSProperties` `kid` và `private-key` (PEM, đọc từ biến môi trường `JAAS_KID`, `JAAS_PRIVATE_KEY`, không commit key). Thêm `POST /meetings/{id}/join` trả về JWT RS256 ngắn hạn (claims theo tài liệu JaaS: `aud=jitsi`, `iss=chat`, `sub=appId`, `room`, `context.user`, `moderator` cho organizer/PM), chỉ cấp sau khi kiểm tra BR-MEET-01. Bỏ `customRoomName`. Frontend nhúng domain `8x8.vc`, truyền `jwt`, và lấy tên phòng từ response thay vì cắt chuỗi `roomUrl`. Các lỗi còn lại: `GOOGLE_CLIENT_ID` bắt buộc, mật khẩu đăng ký theo SRS 7.1, luồng refresh token ở `api-client`, `ProjectMeetingTab` gọi `join`, chặn user bị khóa ở các phiên WebSocket đang mở. | 1, 3 | ⏳ |
| 9. Bổ sung SRS, hiệu năng, i18n | `fix/srs-gaps` | #15, #24 (N+1), #34, #40, #41, #44, #45, #47, #48 | Không chặn demo; có thể tách tiếp hoặc ghi vào "Hạn chế" của KLTN. Gồm N+1, log và thông báo còn thiếu, i18n cho meeting/notification/activitylog, trích xuất AI chạy async, audit log cho admin, sửa số liệu admin. | 2, 3 | ⏳ |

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
