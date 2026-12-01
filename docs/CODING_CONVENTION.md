Khớp với code ở commit `a7213c1`, xem `docs/CONVENTION_AUDIT.md`.

# TnTask: Quy ước lập trình

Quy ước này **rút ra từ code đã đọc**, không phải từ trí nhớ: mỗi quy tắc có mã `C-…`, một dòng trong sổ cái `docs/CONVENTION_AUDIT.md` (số tuân thủ n/N đếm trên toàn repo, lệnh kiểm, ngoại lệ, trạng thái) và ghi chú quan sát trong `docs/convention/K1…K12.md`. Kế hoạch thực hiện: `docs/TnTask_Convention_Plan.md`.

- **[máy]**: một công cụ chặn được (`ConventionArchTest`, `scripts/check-convention.sh`, `scripts/check-doc-refs.sh`, ESLint, Checkstyle, `check:i18n`). Mỗi cổng máy đã thử một vi phạm cố ý và thấy đỏ.
- **[tay]**: chỉ kiểm bằng đọc. Giới hạn nói thẳng: phần kiểm tay chỉ chứng minh "không thấy vi phạm trong các tệp đã đọc theo danh sách ghi trong `docs/convention/`".
- Ngưỡng thành quy tắc: tuân thủ ≥ 90% số chỗ áp dụng. Mẫu 60–90% không thành quy tắc trừ khi người dùng chốt (xem "Hướng dẫn"); quy tắc an toàn không bao giờ hạ cho khớp code.
- Quy tắc ghi "code chưa tuân thủ" là **mục tiêu**: code lệch đã nằm trong `docs/KNOWN_BUGS.md`, chưa có cổng máy cho đến khi sửa.

## Nguyên tắc chung

- `C-GEN-01` **[tay]** Thông báo lỗi nghiệp vụ trả về client, comment và tiêu đề commit viết bằng tiếng Việt; tên định danh trong code bằng tiếng Anh. Tên công cụ, tên tệp, mã lỗi giữ nguyên.
- `C-GEN-02` **[tay]** Quy tắc an toàn (phân quyền, secret, kiểm đầu vào, tác dụng phụ sau commit, Flyway) không hạ cho khớp code: code lệch thì ghi `docs/KNOWN_BUGS.md`, không sửa quy ước.

## Backend

- `C-BE-01` **[máy]** Controller trả `ResponseEntity<BaseResponse<T>>` bằng `BaseResponse.ok(...)`; ngoại lệ duy nhất là tải tệp trả `byte[]`.
- `C-BE-03` **[tay]** Lỗi nghiệp vụ ném `AppException` hoặc lớp con (`ResourceNotFoundException`, `UnauthorizedException`, `DuplicateResourceException`) với thông báo tiếng Việt; `IllegalStateException`/`IllegalArgumentException` chỉ cho lỗi cấu hình hoặc nội bộ.
- `C-BE-04` **[tay]** Phương thức công khai của service nghiệp vụ có `@Transactional` của Spring (`readOnly = true` cho phương thức đọc, trần cho phương thức ghi), không đặt trên lớp và không đặt ở controller.
- `C-BE-05` **[máy]** `Optional` từ repository xử lý bằng `.orElseThrow(...)`, không `.get()`.
- `C-BE-06` **[máy]** Thân yêu cầu có thể sai (`@RequestBody` của DTO có ràng buộc) đi kèm `@Valid`. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #123)*
- `C-BE-07` **[máy]** Đoạn literal của route viết chữ thường kebab-case; biến đường dẫn camelCase.
- `C-BE-08` **[máy]** Cột enum lưu bằng `@Enumerated(EnumType.STRING)`.
- `C-BE-09` **[máy]** Entity dùng `@Getter @Setter @Builder`, không `@Data`.
- `C-BE-10` **[tay]** Thời điểm dùng `java.time.Instant`; `LocalDateTime`/`Date` chỉ khi API thư viện bắt buộc.
- `C-BE-11` **[máy]** Tiêm phụ thuộc bằng constructor (`@RequiredArgsConstructor`); `@Autowired` chỉ cho bean tùy chọn.
- `C-BE-12` **[máy]** Log bằng `@Slf4j`; không `System.out`, không `printStackTrace`.
- `C-BE-14` **[tay]** Người dùng hiện tại lấy bằng `@AuthenticationPrincipal UserPrincipal`; service nhận `currentUserId` tường minh.
- `C-BE-16` **[máy]** Thông báo in-app tạo qua `NotificationService.createNotification`, không `notificationRepository.save` ngoài module `notification`.
- `C-BE-17` **[máy]** Nhật ký project ghi qua `ActivityLogService.log`, không `activityLogRepository.save` ngoài module `activitylog`.
- `C-BE-22` **[tay]** Thao tác ghi cấp project (project, sprint, task) gọi `ActivityLogService.log` với `ActivityAction` riêng; thao tác cấp workspace không ghi nhật ký (vì `activity_log` gắn `projectId`).
- `C-BE-33` **[tay]** `GeminiAiClient.generate` trả `null` khi không có kết quả và người gọi phải có đường dự phòng (quy tắc từ khóa ở `ai`, mẫu cố định ở `dashboard`).
- `C-BE-36` **[tay]** Thao tác ghi qua REST trả `BaseResponse.ok("<thông báo tiếng Việt>", data)` kèm thông báo; endpoint đọc có thể không kèm.
- `C-BE-38` **[tay]** Việc chạy nền (`@Scheduled`): cấu hình lấy qua placeholder có mặc định `${app....:giá trị}`; thân job bắt ngoại lệ và ghi log để job không chết.

## Phân lớp (ArchUnit)

- `C-ARCH-01` **[máy]** Controller không phụ thuộc repository (controller không có logic truy cập dữ liệu).
- `C-ARCH-02` **[máy]** Entity, repository, service không phụ thuộc controller.
- `C-ARCH-03` **[máy]** Repository không phụ thuộc service.
- `C-ARCH-04` **[máy]** Chỉ dùng `org.springframework.transaction.annotation.Transactional`, không `jakarta.transaction.Transactional`.
- `C-ARCH-05` **[máy]** Controller không có `@Transactional`.
- `C-ARCH-06` **[máy]** Mỗi `@RestController` trong `modules` có `@Tag`.
- `C-ARCH-07` **[máy]** Mỗi phương thức có `@GetMapping/@PostMapping/@PutMapping/@PatchMapping/@DeleteMapping` trong controller của `modules` có `@Operation`.
- `C-ARCH-08` **[máy]** Chỉ gói `ai.client` tham chiếu `GroqAiClient`; mọi lời gọi mô hình AI đi qua `GeminiAiClient`.
- `C-ARCH-09` **[máy]** Service của `meeting` không tự dò `ProjectMemberRepository`; quyền người tổ chức đi qua `ProjectSecurityService` (#37).
- `C-ARCH-10` **[máy]** `task` không phụ thuộc `dashboard` (dashboard đọc task, không ngược lại). Các module khác phụ thuộc lẫn nhau tự do nên không có quy tắc "không vòng" toàn cục.
- `C-ARCH-11` **[máy]** Lớp `@Entity` nằm trong gói `entity`.

## Bảo mật

- `C-SEC-01` **[tay]** Thông báo lỗi 500 không chứa `ex.getMessage()` và lỗi được ghi log. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #100)*
- `C-SEC-02` **[tay]** `JWT_SECRET` bắt buộc ≥ 32 byte, không có mặc định cứng.
- `C-SEC-03` **[tay]** Token qua query string chỉ cho đường dẫn tải tệp đính kèm.
- `C-SEC-04` **[tay]** WebSocket: CONNECT bắt buộc Bearer hợp lệ, SUBSCRIBE kiểm thành viên theo mẫu topic và từ chối topic lạ, SEND chỉ vào `/app/**`.
- `C-SEC-05` **[tay]** Mọi endpoint `/admin/**` được bảo vệ bằng `@PreAuthorize("hasRole('SYSTEM_ADMIN')")` ở cấp lớp; service admin không tự kiểm vai trò hệ thống.
- `C-SEC-06` **[tay]** Thao tác admin đổi tài khoản/workspace/project ghi một dòng `AdminAuditLog` trong cùng giao dịch.
- `C-SEC-07` **[tay]** Admin hoạt động cuối cùng không bị khóa/hạ quyền/xóa (khóa hàng theo `id` để tránh deadlock).
- `C-SEC-08` **[tay]** `page`/`size` từ client được kẹp (`page ≥ 0`, `1 ≤ size ≤ 100`) trước khi dựng `PageRequest`. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #103)*
- `C-SEC-09` **[tay]** Giá trị chèn vào HTML của email phải được thoát ký tự. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #105)*
- `C-SEC-10` **[tay]** `avatarUrl` do client gửi phải qua `isTrustedFileUrl` hoặc ràng buộc tương đương. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #106, #111)*
- `C-SEC-11` **[tay]** `requireWritable*`/`requireNotSuspended*` chạy trong giao dịch đang mở (`Propagation.MANDATORY`) và đứng trước thay đổi đầu tiên của phương thức ghi.
- `C-SEC-12` **[tay]** Id con do client gửi (`memberId`, `sprintId`, `moveToSprintId`, assignee, task, tin gốc, người được nhắc) phải được kiểm thuộc workspace/project của đường dẫn trước khi dùng.
- `C-SEC-13` **[tay]** Kiểm quyền (`requireProjectMember`, `requireProjectManager`) đứng trước kiểm trạng thái ghi (`requireWritable*`/`requireNotSuspended*`). *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #109, #116, #117)*
- `C-SEC-14` **[tay]** Mọi chuỗi từ client lưu vào cột `VARCHAR(n)` (và chuỗi chỉnh sửa gửi sang đường tạo bản ghi khác) có `@Size` bằng độ dài cột. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #104, #111, #115, #120, #123)*
- `C-SEC-15` **[tay]** Đẩy realtime sau commit: `convertAndSend` trong giao dịch phải bọc `AfterCommit.run` hoặc đi qua `NotificationService`/`ActivityLogService`/`WebSocketSessionRegistry`. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #113)*
- `C-SEC-17` **[tay]** `fileUrl` do client gửi chỉ được lưu sau `CloudinaryService.isTrustedFileUrl`, và loại tệp có thể chạy script phải tải với `Content-Disposition: attachment`. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #114)*
- `C-SEC-18` **[máy]** Khóa API của nhà cung cấp AI chỉ gửi bằng header, không nằm trong URL hay log; khóa đọc từ `integration.ai.*.api-key`, mặc định rỗng.
- `C-SEC-19` **[tay]** Mọi thao tác ghi do người dùng gọi qua REST gọi `ProjectSecurityService.requireWritable` (hoặc `precheck` + `require`). *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #121)*
- `C-SEC-21` **[máy]** Quyền "người tổ chức" của cuộc họp chỉ còn khi vẫn là thành viên dự án; một hàm duy nhất (`isOrganizerOrManager`) cho cả `require…`, `canManage`, `moderator`.
- `C-SEC-22` **[tay]** Tệp tải lên lưu ra đĩa: danh sách trắng MIME, kiểm chữ ký byte, tên do server sinh, giới hạn kích thước/thời lượng/số lượng, thư mục ngoài `uploads/`, chuẩn hóa đường dẫn chặn thoát thư mục gốc, xóa khi rollback. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #114, #133)*
- `C-SEC-24` **[máy]** gitleaks quét toàn lịch sử trong CI; mọi ngoại lệ ghi vào `.gitleaksignore`, mỗi khối có chú thích lý do.
- `C-SEC-25` **[máy]** Git không theo dõi `.env`, `target/`, `dist/`, `node_modules/` và `uploads/`. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #132)*
- `C-SEC-26` **[máy]** Mọi biến `${VAR}` của `docker-compose.prod.yml` có trong `.env.example`; `.env.example` chỉ chứa giá trị mẫu.

## Migration và cấu hình

- `C-DB-01` **[máy]** Migration đặt tên `V{n}__mo_ta_snake_case_tieng_anh.sql`, `{n}` liên tục không hở.
- `C-DB-02` **[máy]** Migration chỉ thêm (bảng, cột, chỉ mục, giá trị cho `CHECK`); không `DROP TABLE|COLUMN`, `RENAME`, `SET NOT NULL`; `ADD COLUMN ... NOT NULL` luôn kèm `DEFAULT`. Tương thích ngược một phiên bản vì rollback chỉ đổi image.
- `C-DB-03` **[tay]** Bảng và cột `snake_case`; tên bảng số ít.
- `C-DB-04` **[tay]** Khóa chính bảng thực thể là `id UUID DEFAULT gen_random_uuid()`; bảng liên kết dùng khóa phức hợp.
- `C-DB-05` **[máy]** Cột thời điểm là `TIMESTAMPTZ`, cột ngày là `DATE`.
- `C-DB-06` **[máy]** Chỉ mục thường đặt tên `idx_<bảng>_<cột>`.
- `C-DB-07` **[tay]** Khóa ngoại luôn khai báo `ON DELETE`.
- `C-DB-08` **[tay]** Migration đã áp dụng thì không sửa nội dung. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #101)*
- `C-DB-09` **[tay]** Ràng buộc/chỉ mục duy nhất mới đặt tên `uq_<bảng>_<cột>`; cột lưu enum Java thêm `CHECK (... IN (...))` trong migration mới. Áp dụng cho migration mới; tên cũ giữ nguyên.
- `C-CFG-02` **[máy]** Khóa bí mật trong `application.yml` không có giá trị mặc định thật (không mặc định hoặc mặc định rỗng).

## Test backend

- `C-TEST-01` **[máy]** Tệp test nằm trong `src/test/java`, cùng package với lớp được test, tên kết thúc `Test.java`.
- `C-TEST-02` **[máy]** Test đơn vị không khởi động Spring, không dùng DB (`@SpringBootTest`, `@DataJpaTest`, `@WebMvcTest`, `@Autowired`): Mockito thuần.
- `C-TEST-03` **[tay]** Tên hàm test của test mới có dạng `<hàm>_<tình huống>[_<kết quả>]` (có dấu `_`), không tiền tố `test`.
- `C-TEST-04` **[máy]** Id trong test sinh bằng `UUID.randomUUID()`.

## Frontend

- `C-FE-01` **[máy]** Component React: tệp `PascalCase.tsx` trong `components/`; `export const Xxx: React.FC<XxxProps>` (export có tên), props là `interface XxxProps`.
- `C-FE-02` **[máy]** Hook là `useXxx.ts(x)` đặt trong `hooks/`.
- `C-FE-03` **[máy]** Mỗi feature có `api/<f>Api.ts` xuất đối tượng `<f>Api`; mọi HTTP qua `apiClient` (`shared/lib/api-client.ts`), không `fetch`, `axios` chỉ import ở `api-client`.
- `C-FE-04` **[máy]** Dạng đối tượng/props khai báo bằng `interface`, hợp và bí danh bằng `type`; không dùng `enum` của TypeScript.
- `C-FE-05` **[máy]** Export có tên, không `export default`.
- `C-FE-06` **[máy]** Không `@ts-ignore`, `@ts-nocheck`, `@ts-expect-error`; không `any` (ESLint `no-explicit-any`).
- `C-FE-07` **[máy]** Mọi `eslint-disable` chỉ cho `react-hooks/exhaustive-deps` dạng `-next-line` và có lý do sau ` -- `.
- `C-FE-08` **[máy]** Không `console.log/info/debug`; `console.warn/error` chỉ cho lỗi thật (ESLint `no-console` cho phép `warn`, `error`).
- `C-FE-09` **[máy]** Chữ hiển thị qua `t('<ns>:<khóa>', '<tiếng Việt>')`, không chuỗi cứng; mọi khóa có trong `vi/` và `en/`; nhãn enum đi qua mapper trung tâm. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #126, #129, #130, #128, #94)*
- `C-FE-10` **[tay]** Khóa i18n: mỗi đoạn bắt đầu bằng chữ thường, chữ hoa chỉ để ngăn từ ghép (`camelCase`); khóa theo giá trị enum giữ nguyên chữ hoa.
- `C-FE-11` **[máy]** Mỗi namespace có đủ `vi/<ns>.json` và `en/<ns>.json` cùng tập khóa (bỏ hậu tố số nhiều).
- `C-FE-12` **[tay]** Ngày dùng `getDateLocale(i18n.language)`, thời gian tương đối `formatRelativeTime`; nhãn enum cố định qua mapper (vd `taskStatusLabel`).
- `C-FE-25` **[máy]** Không dùng `confirm()`/`window.confirm()` của trình duyệt; xác nhận qua `useConfirmDialog` (`shared/components/ConfirmModal`).

## Git và CI

- `C-GIT-01` **[tay]** Tiêu đề commit thường có tiền tố `feat|fix|docs|chore|ci|test|refactor|perf|style|build|revert` rồi dấu hai chấm (áp dụng cho commit từ nay, không viết lại lịch sử).
- `C-GIT-02` **[tay]** Tiêu đề commit viết bằng tiếng Việt (tên công cụ, tên tệp, mã lỗi giữ nguyên).
- `C-GIT-03` **[máy]** Không có dòng `Co-Authored-By` trong lịch sử của `develop` và `main`.
- `C-GIT-04` **[tay]** Nhánh `<loại>/<tên-kebab-case>` (loại `feat|fix|chore|docs`); gộp vào `develop` bằng commit gộp (không squash/rebase), rồi `develop` → `main` bằng commit gộp.
- `C-CI-01` **[máy]** Trước khi gộp vào `main`, CI chạy `mvn test` (gồm `ConventionArchTest`), `npm run build`, `check:i18n`, `lint --max-warnings 0`, `npm audit --audit-level=high`, Checkstyle, PMD, gitleaks, `check-convention.sh`, `check-doc-refs.sh`, docker build.
- `C-CI-02` **[máy]** Đẩy `main` → image GHCR (tag sha 7 ký tự + `latest`) → deploy → smoke test → rollback tự động về `.last_good_tag` khi lỗi.
- `C-CI-03` **[tay]** Migration Flyway tương thích ngược một phiên bản; migration phá huỷ cần backup thủ công và tách làm hai lần release. *(code chưa tuân thủ: lỗi trong KNOWN_BUGS (chờ sửa) #125)*

## Tài liệu

- `C-DOC-01` **[máy]** Mọi đường dẫn và tên lớp/hàm viết trong dấu backtick của `CODING_CONVENTION.md` tồn tại trong repo.
- `C-DOC-02` **[máy]** Mỗi module có `CLAUDE.md` kết thúc bằng hai dòng `Phụ thuộc:` và `Được dùng bởi:`; module nêu trong hai dòng khớp import thật giữa các module.
- `C-DOC-03` **[máy]** Lỗi đã biết nằm trong `docs/KNOWN_BUGS.md`, không nằm trong `CLAUDE.md`.

## Công cụ

Đọc từ cấu hình thật (K1), không từ trí nhớ.

| Công cụ | Cấu hình thật | Chặn gì |
|---|---|---|
| Checkstyle 3.6.0 | `tntask-backend/checkstyle.xml` (`severity=error`; gọi thẳng, `pom.xml` không khai báo) | thiếu xuống dòng cuối tệp, tab, dòng > 200 ký tự, tên package/type/method/member/biến/hằng sai mẫu, `import *`, import thừa, thiếu `{}`, khối rỗng không comment, `equals` thiếu `hashCode`, thứ tự/thừa modifier, `1l`, `int a[]`, nhiều lệnh một dòng, `switch` thiếu `default`, biểu thức boolean thừa. Không bật thụt đầu dòng, Javadoc, độ dài hàm, thứ tự import |
| PMD 3.26.0 | bộ quy tắc mặc định của plugin, không có ruleset riêng; cần `mvn compile` trước | theo bộ mặc định (không liệt kê từng quy tắc) |
| ESLint | `tntask-frontend/eslint.config.js` (flat config) + `--max-warnings 0` | `@eslint/js` và `typescript-eslint` recommended, `react-hooks/rules-of-hooks` (error), `exhaustive-deps`, `eqeqeq`, `no-console` (cho phép `warn`, `error`), `no-unused-vars` (bỏ `_`), `no-explicit-any`, `prefer-const`. Chưa bật `eslint-plugin-react`, `jsx-a11y`, `import/*`, `no-restricted-imports` |
| TypeScript | `tsconfig.json` (một tệp) | `strict`, `noUnusedLocals`, `noUnusedParameters`, `noFallthroughCasesInSwitch`; `npm run build` = `tsc -b && vite build` |
| `check:i18n` | `tntask-frontend/scripts/check-i18n.mjs` | so khóa `vi`/`en` mọi namespace; chữ cứng chỉ ở `meeting`, `notification`, `activitylog` |
| `npm audit` | `--audit-level=high` trong CI | lỗ hổng mức cao |
| gitleaks 8.30.1 | cấu hình mặc định + `.gitleaksignore` | secret trong toàn lịch sử git |
| ArchUnit 1.4.1 | `ConventionArchTest` (trong `mvn test`) | các quy tắc `C-ARCH-*` |
| `scripts/check-convention.sh` | chạy trong CI sau Checkstyle/PMD | các quy tắc ghi "máy" ở trên |
| `scripts/check-doc-refs.sh` | chạy trong CI | `C-DOC-*` |

Lệnh chạy ở máy giống CI:

```
cd tntask-backend && mvn test && mvn -B org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0:check -Dcheckstyle.config.location=checkstyle.xml && mvn -B compile org.apache.maven.plugins:maven-pmd-plugin:3.26.0:check
cd tntask-frontend && npm run build && npm run check:i18n && npm run lint -- --max-warnings 0 && npm audit --audit-level=high
bash scripts/check-convention.sh && bash scripts/check-doc-refs.sh
```

## Hướng dẫn (không kiểm được)

Các mẫu dưới 90%, hoặc chưa đủ bằng chứng, hoặc người dùng quyết định không đặt quy tắc. Không có mã `C-…`, không có cổng.

- Thông báo in-app/nhật ký ghép chuỗi tiếng Việt không chèn mã enum thô (6 chỗ vi phạm ở `task`, `ai`, `meeting`; chưa thành quy tắc vì chưa đếm được số thông điệp áp dụng).
- Ngôn ngữ của log (`log.info("...")`): 137/175 (78%) tiếng Việt toàn backend. Không đặt quy tắc (quyết định K13); chỉ thông báo hiển thị cho người dùng là tiếng Việt (C-GEN-01).
- 404 bằng `ResourceNotFoundException` hay `AppException(.., NOT_FOUND)`: 29 so với 44 (40%/60%), `GlobalExceptionHandler` xử lý như nhau. Cả hai được chấp nhận.
- Kiểu DTO: `record` 23 tệp, lớp Lombok còn lại; không kiểu nào ≥ 60%. DTO mới ưu tiên `record`; request nhận từ client không cần `@Builder`.
- Service có interface + `Impl`: 10/23 (43%). Tùy chọn; service mới dùng lớp trực tiếp.
- `assertThrows` (JUnit, 30 tệp) hay `assertThatThrownBy` (AssertJ, 7 tệp): cả hai chấp nhận, không tệp nào dùng cả hai.
- Mã trạng thái: `POST` tạo bản ghi mới trả `201`, `POST` hành động trả `200`, chạy nền trả `202` (meeting đạt; `ai` trả `200` cho `POST` tạo, chưa thống nhất).
- Báo lỗi/thành công thao tác bằng `alert()` hay banner: chưa thống nhất (`alert` 45 chỗ, `confirm` 0). Không cấm `alert`; thêm thành phần toast là ngoài phạm vi.
- Banner lỗi/thành công nên lưu `UiMessage` (`shared/utils/uiMessage.ts`) để theo kịp đổi ngôn ngữ (#88): quy tắc mục tiêu, hiện 9 so với 43 tệp lưu chuỗi đã dịch; sửa ở phiên i18n riêng.
- Dữ liệu server ở frontend: mẫu thực tế là `useState` + `useEffect` + `xxxApi.*` (24/26 tệp gọi API); TanStack React Query chỉ dùng ở `chat` (2 tệp). Không ép chuyển.
- Tên tệp kiểu feature: `types/index.ts` 8/11 (73%), `types/<f>.types.ts` 3/11: cả hai chấp nhận.
- Token và khóa `tntask_*` trong storage: 5 tệp đọc `tntask_access_token`, 11 tệp dùng storage; không gom vào một mô-đun, không đặt cổng.
- `shared` phụ thuộc ngược `features` (4 import, 3 tệp, trong đó `EditAiSuggestionModal`): không cấm; feature ghép (`HomePage`, `ProjectDetailPage`) được import mọi feature.
- Khóa cấu hình đổi theo môi trường nên dùng `${BIẾN:mặc_định}`: 70/80 (87,5%), 10 khóa cứng đều là hằng hạ tầng.
- Assertion test ghi bị từ chối: kiểm cả mã HTTP của `AppException` và `verify(..., never()).save(..)`; chưa đủ bằng chứng để thành quy tắc (`getStatus()` 140 chỗ).
- Khóa queryKey của React Query: `[feature, loại, id]` (chỉ `chat`, 3/3).

## Ngoại lệ đã biết

- `ChatController.downloadAttachment` trả `byte[]` (C-BE-01).
- `UpdateMeetingRequest` thiếu `@Valid`; `required = false` ở `AiSuggestionController:60`, `SprintController:105` (C-BE-06, #123).
- `EmailServiceImpl:20` `@Autowired(required = false)` (C-BE-11); `TnTaskApplication` dùng `System.out` ở bootstrap (C-BE-12).
- `JwtTokenProvider`, `JaaSTokenService` dùng `Date`; `AiDashboardInsightsResponse`, `DashboardServiceImpl` dùng `LocalDateTime` (C-BE-10).
- `AdminServiceImpl` đặt `@Transactional(readOnly = true)` trên lớp, phương thức ghi đè bằng `@Transactional` riêng (C-BE-04).
- `AdminController` có 6 endpoint đọc không dùng `@AuthenticationPrincipal` vì quyền kiểm bằng `@PreAuthorize` ở lớp (C-BE-14).
- `DashboardServiceImpl.generateAiInsights`, `MeetingRecordingProcessor`, `MeetingRecordingWatchdog` dùng `TransactionTemplate` thay `@Transactional` (C-BE-04).
- 3 endpoint ghi của `ai` (`extract-tasks`, `convert-to-task`, `reject`) chưa trả thông báo (C-BE-36).
- `cancel`, `end`, `leave` của meeting không gọi đủ `requireWritable` (C-SEC-19).
- Migration V9, V10 không có `DEFAULT gen_random_uuid()` (C-DB-04); 3 ràng buộc duy nhất tự sinh tên và 6 cột enum cũ không `CHECK` (C-DB-09).
- `MeetingRoomModal` import `axios` chỉ để `isAxiosError` (C-FE-03); `app/App.tsx`, `i18n/index.ts` có `export default` (C-FE-05).
- `uploads/` còn 3 tệp trong Git, ngưỡng không được tăng (C-SEC-25, #132).
- CI không chạy theo `pull_request`/`push` vào `develop` (C-CI-01).
- 5 nhánh cũ chưa gộp còn `Co-Authored-By`, không được gộp vào `develop` (C-GIT-03).

Lỗi chưa sửa (khác ngoại lệ) nằm trong `docs/KNOWN_BUGS.md`; sổ cái ghi số `#` tương ứng.
