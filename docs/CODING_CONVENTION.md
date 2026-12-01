# TnTask: Quy ước lập trình (Coding Convention)

Quy tắc chung của nhóm, rút ra từ cách code đang được viết trong repo và từ `CLAUDE.md`. Công cụ kiểm tra tự động (ESLint, Checkstyle, PMD, gitleaks) cấu hình theo đúng các quy tắc dưới đây; xem mục 7. Khi quy ước và công cụ lệch nhau, sửa cho khớp nhau chứ không bỏ qua cảnh báo.

## 1. Nguyên tắc chung
- Mã nguồn (tên lớp, hàm, biến, bảng, cột) viết bằng **tiếng Anh**. Comment, thông báo lỗi API, commit message và tài liệu viết bằng **tiếng Việt**.
- Comment giải thích **lý do** (quy tắc nghiệp vụ, số bug), không chép lại điều code đã nói. Tham chiếu yêu cầu bằng mã SRS (`FR-AI-06`, `BR-WS-03`) và số lỗi trong `docs/KNOWN_BUGS.md` (`#79`).
- Không để secret, mật khẩu, khóa API trong mã nguồn hay tài liệu. Giá trị thật chỉ nằm trong `.env` (đã bị `.gitignore`); `.env.example` chỉ chứa giá trị mẫu.
- Một thay đổi, một mục đích. Lỗi đã biết mà chưa sửa thì ghi vào `docs/KNOWN_BUGS.md`, không để rải trong comment.

## 2. Backend (Java 21, Spring Boot)
**Cấu trúc.** Modular monolith, package theo tính năng: `com.tntask.modules.<module>/{controller,service,repository,entity,dto}`. Code dùng chung ở `common/` và `config/`. Mỗi module có `CLAUDE.md` ghi nghiệp vụ và phụ thuộc; đổi lời gọi giữa các module thì cập nhật cả hai phía.

**Đặt tên.** Lớp `PascalCase`, hàm và biến `camelCase`, hằng `UPPER_SNAKE_CASE`, package chữ thường. Enum trạng thái/vai trò là Java enum, lưu dạng chuỗi. Tên bảng/cột SQL `snake_case`.

**Phân lớp.**
- Controller mỏng: nhận request, lấy người dùng bằng `@AuthenticationPrincipal UserPrincipal`, gọi service, trả `ResponseEntity<BaseResponse<T>>` (`BaseResponse.ok(data)`).
- Service chứa nghiệp vụ và nhận `currentUserId` tường minh. Không truyền entity ra ngoài controller, dùng DTO.
- Entity kế thừa `BaseEntity` (id UUID, `createdAt`/`updatedAt`).
- Lỗi nghiệp vụ ném `AppException(message, HttpStatus)`; `GlobalExceptionHandler` đổi thành `BaseResponse` với `success=false`. Không bắt rồi nuốt exception, không in stack trace ra response.

**Phân quyền hai tầng.** Spring Security chỉ kiểm JWT hợp lệ. Quyền trong workspace/project kiểm bằng code ở đầu phương thức service qua `WorkspaceSecurityService` và `ProjectSecurityService`. Mọi thao tác ghi gọi `requireWritable` (dự án tạm khóa hoặc đã lưu trữ thì từ chối). Kiểm quyền **trước** khi kiểm tồn tại/trạng thái, để người không có quyền không phân biệt được 404/400/403.

**Tác dụng phụ là lời gọi tường minh.** Sau khi đổi dữ liệu, service gọi `activityLogService.log(...)`, `notificationService.createNotification(...)`, và đẩy WebSocket bằng `SimpMessagingTemplate` bọc trong `AfterCommit.run(...)`, để rollback thì không phát gì. Hành động log mới thêm vào enum `ActivityAction`.

**Cơ sở dữ liệu.** `ddl-auto=validate`: mọi thay đổi schema là một migration Flyway `V{n}__mo_ta.sql`, không sửa migration đã chạy. Migration phải **tương thích ngược một phiên bản** (rollback chỉ đổi image); thao tác phá hủy tách làm hai lần release.

**Kiểm thử.** Test đơn vị JUnit 5 + Mockito, không cần DB, đặt trong `src/test/java` cùng package với lớp được test, tên `<Lop>Test`. Tên hàm test mô tả tình huống: `startSprint_DeletedProject_NotFound`. Sửa lỗi nào thì thêm test cho lỗi đó.

**Định dạng.** Thụt lề 4 dấu cách, không dùng tab, luôn có `{}` cho `if/for/while`, không `import *`, không import thừa, dòng không quá 200 ký tự (Checkstyle).

## 3. Frontend (React 18, TypeScript, Vite)
**Cấu trúc.** `src/features/<feature>/{api,components,hooks,types}` tương ứng module backend; code dùng chung ở `src/shared/{components,hooks,lib,utils}`. Import tuyệt đối qua alias `@/`.

**Đặt tên.** Component và file component `PascalCase.tsx`; hook `useXxx.ts`; hàm/biến `camelCase`; kiểu và interface `PascalCase`. Chuỗi enum phía server (`TODO`, `IN_PROGRESS`) giữ nguyên giá trị.

**Gọi API.** Mọi HTTP đi qua `src/shared/lib/api-client.ts` (axios, tự gắn Bearer token, tự refresh khi 401). Payload nằm ở `.data.data` vì backend trả `BaseResponse`. Dữ liệu server dùng React Query hoặc `api/*Api.ts` theo từng feature; realtime dùng `websocket-client` và hook riêng của feature.

**i18n bắt buộc.** Không viết cứng chuỗi hiển thị. Dùng `t('ns:khoa.con', 'Mặc định tiếng Việt')`, mỗi khóa có đủ ở `locales/vi` và `locales/en`, khóa chữ thường ngăn cách bằng dấu chấm. Nhãn enum qua hàm ánh xạ chung (`taskStatusLabel`), ngày giờ qua `getDateLocale`, thông báo lỗi giữ dạng `UiMessage` chứ không lưu chuỗi đã dịch. Chạy `npm run check:i18n` sau khi thêm khóa.

**React.** Hook chỉ gọi ở cấp cao nhất của component, **trước** mọi `return` sớm (ESLint `react-hooks/rules-of-hooks` là lỗi). Mảng dependency của `useEffect` đầy đủ. Không `console.log` để lại (chỉ `console.error`/`console.warn` cho lỗi thật). Tránh `any`; dùng kiểu cụ thể hoặc `unknown`. So sánh bằng `===`.

**Giao diện.** Theo mockup "warm minimal brown" trong `stitch_tntask_project_workspace_platform/`, dùng Tailwind, không CSS rời cho thứ Tailwind làm được.

## 4. Git
- Nhánh tính năng `feat/*`, sửa lỗi `fix/*`, việc khác `chore/*`; gộp vào `develop`, `main` là nhánh phát hành (push `main` tự triển khai).
- Commit message tiếng Việt, tiền tố kiểu Conventional Commits: `feat:`, `fix:`, `docs:`, `chore:`, `ci:`. Một dòng tiêu đề nêu việc đã làm và số lỗi nếu có (`fix: sửa lỗi nhóm task/sprint #64 #65`).
- Không commit `.env`, khóa riêng, file build (`target/`, `dist/`, `node_modules/`). Không `push --force` lên nhánh dùng chung, không bỏ qua hook.
- Chạy `mvn test` (backend) và `npm run build` + `npm run check:i18n` (frontend) trước khi gộp; CI chạy lại cùng các lệnh đó.

## 5. Bảo mật
- Tài khoản/khóa thật không nằm trong repo. Dữ liệu mẫu (`V3__sample_seed_data.sql`) chỉ là dữ liệu demo, phải đổi hoặc xóa trước khi dùng thật (xem `KNOWN_BUGS.md` #95).
- Mọi đầu vào từ client được kiểm tra ở service (quyền, thuộc cùng project, trạng thái hợp lệ). Không tin `fileUrl`, id, trạng thái do client gửi.
- Token không đặt trong URL; refresh token và token đặt lại mật khẩu không dùng được như access token.
- Quét secret bằng gitleaks trước khi phát hành (mục 7).

## 6. Quy trình sửa lỗi theo phiên
Việc lớn chia thành các "phiên" đánh số trong tệp kế hoạch ở `docs/`, mỗi phiên làm xong thì chạy test, cập nhật `KNOWN_BUGS.md` (chuyển dòng sang mục "Đã sửa", ghi ngày và nhánh) và `CLAUDE.md` của module liên quan.

## 7. Công cụ chất lượng và cách chạy
| Công cụ | Phạm vi | Cấu hình | Lệnh |
|---|---|---|---|
| ESLint 9 + typescript-eslint | Frontend `src/` | `tntask-frontend/eslint.config.js` | `npm run lint` |
| Checkstyle 10 | Backend Java | `tntask-backend/checkstyle.xml` | `mvn org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0:checkstyle -Dcheckstyle.config.location=checkstyle.xml` |
| PMD 7 (bộ quy tắc mặc định của plugin) | Backend Java | mặc định | `mvn org.apache.maven.plugins:maven-pmd-plugin:3.26.0:pmd -Dformat=xml` |
| gitleaks 8 | Toàn repo và lịch sử git | mặc định | `gitleaks git . --log-opts="--all --no-textconv" --redact` và `gitleaks dir . --redact` |
| `npm audit` | Phụ thuộc frontend | | `npm audit` |
| Test | Backend / Frontend | | `mvn test` / `npm run build && npm run check:i18n` |

Ngưỡng: mọi quy tắc đã về 0 cảnh báo và được **CI chặn** (`ci.yml`, chạy khi push `main` và bằng `workflow_dispatch`):
- job `frontend`: `npm run lint -- --max-warnings 0` và `npm audit --audit-level=high`;
- job `quality-backend`: `mvn org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0:check -Dcheckstyle.config.location=checkstyle.xml` và `mvn compile org.apache.maven.plugins:maven-pmd-plugin:3.26.0:check` (phải `compile` trước, nếu không PMD báo nhầm `UnusedPrivateMethod`);
- job `secrets`: gitleaks quét toàn lịch sử (`fetch-depth: 0`). Phát hiện đã phân loại là không phải secret thật nằm trong `.gitleaksignore` (mỗi dòng một fingerprint, kèm comment lý do); thêm dòng mới phải nêu lý do.

Chạy cục bộ trước khi đẩy bằng đúng các lệnh trên (gitleaks: `gitleaks git . --log-opts="--all --no-textconv" --redact`).
