# TnTask Convention Plan (viết lại quy ước từ code, khớp 100%)

**Bối cảnh:** `docs/CODING_CONVENTION.md` cũ được viết từ `CLAUDE.md` và trí nhớ, không được kiểm với code, nên có câu đúng, có câu không ai biết đúng hay sai. File đó **đã bị xóa** (còn trong git: `git show HEAD:docs/CODING_CONVENTION.md`). Kế hoạch V1–V6 trước (giữ file cũ rồi kiểm hai chiều) bị thay bằng kế hoạch này. **Không đọc file cũ khi làm các phiên K1–K11** để khỏi bị dẫn dắt; chỉ dùng ở K12 để biết câu nào cũ bị bỏ hoặc đổi.

**Goal:** viết lại `docs/CODING_CONVENTION.md` sao cho mỗi quy tắc: (1) được rút ra từ code đã đọc, kèm số liệu "n trên N chỗ tuân thủ"; (2) có lệnh kiểm đếm lại được; (3) code của repo tuân thủ hoặc sai lệch đã được xử lý (sửa code, ghi `KNOWN_BUGS.md`, hoặc ghi thành ngoại lệ trong quy ước). Không còn câu nào trong quy ước mà không có bằng chứng.

**Architecture:** không đổi ứng dụng. Đọc code theo lát nhỏ (mỗi phiên một lát), mỗi phiên ghi **ghi chú quan sát** vào `docs/convention/K<n>.md`. Phiên K12 gom lại thành quy ước, mỗi quy tắc đều đếm lại trên **toàn repo** (không dựa vào một lát). Quy tắc kiểm máy được thì thành cổng (ArchUnit, script, cấu hình công cụ); phần còn lại ghi rõ là kiểm tay.

**Tech Stack:** `rg` (đếm), ArchUnit, Checkstyle/PMD/ESLint đã có, `scripts/check-convention.sh`.

## Nguyên tắc để "khớp 100%" là thật

1. **Đọc trước, viết sau.** Mỗi phiên bắt đầu bằng liệt kê tệp của lát (`find`/`wc -l`), rồi đọc **từng tệp trong danh sách** (tệp trên 400 dòng đọc theo đoạn, không bỏ đoạn nào). Cuối ghi chú ghi danh sách tệp đã đọc và tổng dòng; tệp không đọc phải nêu lý do.
2. **Quy tắc từ tần suất, không từ ý thích.** Một mẫu thành quy tắc khi tuân thủ ≥ 90% số chỗ áp dụng trên toàn repo. 60–90%: ghi "cần quyết định", hỏi người dùng. Dưới 60%: không thành quy tắc.
3. **Hai loại sai lệch.** *Quy tắc an toàn* (phân quyền, secret, kiểm đầu vào, tác dụng phụ sau commit, Flyway): code lệch thì là **lỗi**, ghi `docs/KNOWN_BUGS.md` theo quy ước đầu file đó, không sửa lẳng lặng. *Quy tắc phong cách*: quy ước theo đa số; số ít chỗ lệch sửa cơ học nếu không đổi hành vi, ngược lại ghi ngoại lệ.
4. **Công cụ là nguồn sự thật cho phần nó kiểm.** Điều Checkstyle/ESLint/PMD đang thực thi được đọc từ `checkstyle.xml`, `eslint.config.js`, cấu hình PMD trong `pom.xml`, không chép từ trí nhớ. Câu quy ước nói công cụ chặn gì thì phải khớp cấu hình đó (V3 của kế hoạch trước từng sai kiểu này).
5. **Mỗi tham chiếu phải có thật.** Mọi đường dẫn, tên lớp, tên hàm, lệnh, tên bước CI viết trong quy ước đều phải tồn tại. K12 có script kiểm điều này.
6. **Giới hạn phải ghi thật.** Phần kiểm tay chỉ chứng minh "không thấy vi phạm trong những gì đã đọc theo danh sách ghi trong ghi chú"; quy ước ghi rõ câu nào kiểm máy, câu nào kiểm tay.

## Định dạng ghi chú `docs/convention/K<n>.md`

Mỗi phiên tạo một file, các mục:
- **Đã đọc:** danh sách tệp (hoặc thư mục + số tệp) và tổng dòng.
- **Quan sát:** bảng `Mẫu | Ví dụ (tệp:dòng) | Số chỗ theo mẫu / số chỗ áp dụng trong lát | Lệnh đếm`. Chỉ ghi mẫu thấy lặp lại, kèm cả mẫu ngược nhau nếu có (ví dụ 18 service dùng A, 4 dùng B).
- **Sai lệch:** từng chỗ lệch với một mẫu chiếm đa số, kèm tệp:dòng và loại (an toàn / phong cách).
- **Quy tắc ứng viên:** câu viết sẵn bằng tiếng Việt, mã tạm `C-<mục>-<số>`, để K12 gom.
- **Câu hỏi cho người dùng:** mẫu chia đôi.

## Global Constraints

- Tiếng Việt cho comment/commit; không Co-Authored-By. Không push `main`.
- Không đổi hành vi ứng dụng trong các phiên K1–K11 trừ sửa cơ học chỉ về phong cách. Mọi sửa phải giữ `mvn test`, `npm run build`, `npm run check:i18n`, `npm run lint -- --max-warnings 0` đạt.
- Không tắt hay nới quy tắc công cụ để số về 0.
- Mỗi phiên tách nhánh `chore/convention-<tên>` từ `develop`, commit tách (`docs:` cho ghi chú, `chore:`/`fix:` cho sửa code), gộp vào `develop`, hỏi người dùng trước khi sang phiên tiếp.

## Review Focus

1. **Đọc lướt rồi ghi "đúng".** Chống bằng nguyên tắc 1 và danh sách tệp đã đọc; K13 lấy mẫu kiểm lại.
2. **Đếm trên lát nhỏ, suy ra toàn repo.** Một mẫu thấy 10/10 trong một lát có thể là 10/40 toàn repo. K12 đếm lại mọi quy tắc trên toàn repo bằng lệnh ghi trong ghi chú.
3. **Quy tắc ArchUnit/script viết lỏng nên luôn xanh.** Mỗi kiểm máy mới phải thử một vi phạm cố ý và thấy đỏ rồi hoàn lại (K12).
4. **Ép quy ước cho khớp code sai.** Quy tắc an toàn không bao giờ hạ cho khớp code; ghi lỗi.
5. **Quy ước nói công cụ chặn mà công cụ không chặn** (hoặc ngược lại). K11 và K12 đối chiếu từng dòng.

## Trạng thái phiên

| Phiên | Lát đọc | Ước lượng | Trạng thái |
|---|---|---|---|
| K1 | Công cụ và cấu hình hiện có: `checkstyle.xml`, `eslint.config.js`, PMD/`pom.xml`, `.gitleaksignore`, `application.yml`, `package.json` scripts; dựng thư mục `docs/convention/` | nhỏ | ✅ 2026-12-01: 9 tệp cấu hình đọc, 5 quy tắc ứng viên, 0 sai lệch an toàn, 2 sai lệch phong cách, 0 câu hỏi mở |
| K2 | Backend `common/` + `config/` (25 tệp) + kiểm đếm xuyên suốt: số controller/service/entity/dto/repository, quy ước đặt tên lớp (`*Request`, `*Response`, `*Dto`…) | nhỏ | ✅ 2026-12-01: 26 tệp đọc (1565 dòng) + đếm toàn backend (245 tệp), 14 quy tắc BE + 4 SEC ứng viên, 2 sai lệch an toàn (#100, #101), 6 sai lệch phong cách, 3 câu hỏi (mặc định bỏ), 1 chưa kết luận (D7, chuyển K5/K7) |
| K3 | Backend modules `auth`, `admin`, `notification`, `activitylog` (57 tệp, ~4,0k dòng) | vừa | ✅ 2026-12-01: 57 tệp đọc (4044 dòng), 10 quy tắc ứng viên (C-BE-15..18, C-SEC-05..10), 7 sai lệch an toàn (#102–#108), 6 sai lệch phong cách + 1 tài liệu, 3 câu hỏi (Q1 log tiếng Việt 67–78%, Q2, Q3) |
| K4 | Backend modules `workspace`, `project`, `sprint` (58 tệp, ~4,4k dòng) | vừa | ✅ 2026-12-01: 58 tệp đọc (4401 dòng), 10 quy tắc ứng viên (C-BE-19..24, C-SEC-11..14, 2 trong đó chờ sửa code), 4 sai lệch an toàn (#109–#112), 9 sai lệch phong cách/tài liệu, 3 câu hỏi (Q1 kiểu DTO, Q2 404, Q3 không cần hỏi) |
| K5 | Backend modules `task`, `chat` (49 tệp, ~4,3k dòng) | vừa | ✅ 2026-12-01: 49 tệp đọc (4289 dòng), 9 quy tắc ứng viên (C-BE-25..29, C-SEC-15..17 + cập nhật C-SEC-13/14), 6 sai lệch an toàn (#113–#118), 11 sai lệch phong cách/tài liệu, 3 câu hỏi (Q1 message ở endpoint đọc, Q2 404, Q3 phiên sửa mã) |
| K6 | Backend modules `ai`, `dashboard` (23 tệp, ~3,4k dòng) | vừa | ✅ 2026-12-01: 23 tệp đọc (3353 dòng), 8 quy tắc ứng viên (C-BE-30..34, C-SEC-18..20 + cập nhật C-SEC-13), 4 sai lệch an toàn (#119–#122) + cập nhật #118, 14 sai lệch phong cách/tài liệu, 3 câu hỏi (Q1 message endpoint ghi, Q2 404, Q3 phiên sửa mã) |
| K7 | Backend module `meeting` (32 tệp, ~3,3k dòng) | vừa | ✅ 2026-12-01: 32 tệp đọc (3339 dòng), 7 quy tắc ứng viên mới/cập nhật (C-BE-35..38, C-SEC-21..23) + cập nhật C-SEC-13/14/19, C-BE-34, 2 lỗi an toàn mới (#123, #124) + mở rộng #118, 15 sai lệch (M1–M15, phần lớn phong cách/tài liệu), 3 câu hỏi (Q1 404 chỉ 59%, Q2 mã 201/200, Q3 phiên sửa mã) |
| K8 | Backend test (43 tệp, ~12k dòng) + migration `V1–V11` + `src/main/resources` | vừa | ✅ 2026-12-01: 11 migration + `application.yml` đọc nguyên văn (928 dòng), 43 test quét cấu trúc bằng `rg` (11998 dòng; chỉ 2 tệp đọc nguyên văn, K14 lấy mẫu); `mvn test` 575 đạt, V1–V11 + `validate` chạy thật trên DB trống khớp; 15 quy tắc ứng viên (C-TEST-01..05, C-DB-01..08, C-CFG-01..02), 1 lỗi an toàn mới (#125) + mở rộng #101, 8 sai lệch phong cách/tài liệu (T3, T4 trùng #95, #63), 5 câu hỏi (Q1 `uq_` 67%, Q2 đổi tên test, Q3 `CHECK` enum 80%, Q4 CI chạy Flyway, Q5 assertion) |
| K9 | Frontend `app/`, `shared/`, `i18n/`, `styles/`, `main.tsx`, cấu hình Vite/TS/Tailwind | vừa | ✅ 2026-12-01: 37 tệp mã/cấu hình đọc nguyên (3044 dòng) + 26 JSON locale quét bằng script (3028 dòng; không đọc từng giá trị); `build`, `check:i18n`, `lint` đạt; 14 quy tắc ứng viên (C-FE-01..14, 4 chưa thành quy tắc), 3 lỗi mới (#126 44 khóa i18n thiếu, #127 class Tailwind v4 không sinh CSS, #128 chuỗi cứng ở api-client) + mở rộng #94, 14 sai lệch (F1..F14), 5 câu hỏi (Q1 khóa i18n camelCase 67% so với "lowercase" 30% trong CLAUDE.md, Q2 storage, Q3 UiMessage, Q4 shared→features, Q5 phiên sửa mã) |
| K10 | Frontend features nhóm 1: `auth`, `admin`, `workspace`, `project`, `sprint`, `landing` | vừa | ✅ 2026-12-01: 52 tệp/13 992 dòng, **chỉ ~6% đọc từng dòng, còn lại quét `rg`/`node`** (K14 cần lấy mẫu đọc); 8 mã C-FE-15..22 (2 thành quy tắc: 15, 18; 2 gộp vào C-FE-01/04: 16, 17; 1 chờ đếm ở K11: 19; 3 chưa thành quy tắc: 20, 21, 22), 1 lỗi mới (#129 i18n: `ResetPasswordPage` không i18n, 39 chuỗi lỗi cứng, 31 state lưu chuỗi đã dịch), đính chính K9 (`UiMessage` chỉ 6 tệp, không phải 48), 14 sai lệch (M1..M14), 4 câu hỏi (Q1 `UiMessage`, Q2 `alert`, Q3 phiên sửa mã, Q4 vòng phụ thuộc) |
| K11 | Frontend features nhóm 2: `task`, `chat`, `meeting`, `notification`, `activitylog`, `dashboard` | vừa ✅ 2026-12-01: 55 tệp/16 027 dòng, **chỉ ~4% đọc từng dòng, còn lại quét `rg`/`node`** (K14 cần lấy mẫu đọc); build/check:i18n/lint đạt; 5 mã C-FE-23..28 (3 thành quy tắc: 23, 24, 25; 26 cập nhật C-FE-18 đạt đúng 90%; 27, 28 chưa thành quy tắc), 2 lỗi mới (#130 i18n 92 chuỗi cứng ở `task`/`chat`/`dashboard` ngoài phạm vi `check:i18n`, #131 `useTaskWebSocket` không làm mới token) + #49 đã có, 17 sai lệch (N1..N17), 5 câu hỏi (Q1 `alert`, Q2 tên tệp kiểu 73%, Q3 `UiMessage`, Q4 React Query chỉ ở `chat`, Q5 phiên sửa mã); C-FE-19 của K10 thành C-FE-25 (đã đếm toàn FE: `confirm` 0, `alert` 45) |
| K12 | Ngoài mã ứng dụng: Git (lịch sử, nhánh), `ci.yml`/`release.yml`/`deploy.yml`, `deploy/`, `scripts/`, `docker-compose*`, `.env.example`, `CLAUDE.md` gốc và 12 `CLAUDE.md` module (so `Phụ thuộc:`/`Được dùng bởi:` với import thật) | vừa | ✅ 2026-12-01: 3 workflow + 4 script + `.env.example`/`.gitignore`/`.gitleaksignore` đọc, `backup.sh`/`restore.sh` chỉ đọc đoạn; 165 commit (119 thường) đếm toàn lịch sử; gitleaks cục bộ qua Docker thoát 0 (244 commit); 12 `CLAUDE.md` module + gốc quét đường dẫn (105) và tên lớp (358) và import chéo module; 10 quy tắc ứng viên (C-GIT-01..04, C-CI-01..03, C-SEC-24..26, C-DOC-01..03), 1 lỗi mới (#132 `uploads/` bị theo dõi trong Git), 10 sai lệch (G1..G10), 8 chỗ tài liệu cần sửa (T1..T8, gồm `stitch_…` đã xóa và "build trên laptop" cũ), 1 vòng phụ thuộc `task ↔ dashboard`, 5 câu hỏi (Q1 CI chỉ chạy ở `main`, Q2 commit, Q3 nhánh cũ còn `Co-Authored-By`, Q4 `stitch_…`, Q5 vòng phụ thuộc) |
| K13 | **Tổng hợp:** viết `CODING_CONVENTION.md`, cổng tự động, kiểm tham chiếu, cập nhật báo cáo và `CLAUDE.md` | lớn nhưng không đọc code mới | ✅ 2026-12-01: 91 quy tắc (38 an toàn, 53 phong cách; 51 máy, 40 tay); 67 đạt, 10 ngoại lệ, 14 chờ sửa (23 lỗi trong `KNOWN_BUGS.md`); 16 mục hướng dẫn; `ConventionArchTest` 11 quy tắc, `check-convention.sh` 36 mã, `check-doc-refs.sh` 4 nhóm, tất cả thử đỏ rồi hoàn lại; job `convention` trong `ci.yml` (chưa chạy trên runner); sửa cơ học: 2 `eslint-disable` thiếu lý do, 11 chỗ `CLAUDE.md` module lệch import; 4 câu hỏi 60–90% đã trả lời (Q: mã chờ sửa, log, khóa i18n, mẫu còn lại) |
| K14 | **Kiểm độc lập:** lấy mẫu kiểm lại, thử vi phạm cố ý, chốt | vừa | ✅ 2026-12-01: 15 quy tắc kiểm lại (9 khớp, 6 lệch: `C-BE-04`, `C-BE-14`, `C-SEC-08`, `C-SEC-22`, `C-FE-10`, `C-FE-12`), 1 lỗi an toàn mới (#133), 0 sửa code; phụ lục K14.1 và K14.2 trong `CONVENTION_AUDIT.md`; số trạng thái 64 đạt / 12 ngoại lệ / 15 chờ sửa; hai script đạt |

K3–K8 độc lập nhau, K10–K11 độc lập nhau; K1 và K2 làm trước, K13 sau cùng của nhóm đọc, K14 sau K13.

## Cách làm mỗi phiên

Người dùng gõ `làm phiên K<n>` sau `/clear`. Claude đọc file này, `CLAUDE.md` gốc và `modules/<module>/CLAUDE.md` của lát (nhưng **không** đọc file quy ước cũ); tạo nhánh; làm các bước; cuối phiên cập nhật bảng trạng thái (ngày, số tệp đã đọc, số mẫu, số sai lệch an toàn / phong cách, số câu hỏi mở), commit, rồi hỏi người dùng trước khi gộp.

---

## K1: Công cụ và cấu hình hiện có

**Files:** tạo `docs/convention/K1.md`. Đọc `tntask-backend/checkstyle.xml`, phần plugin trong `tntask-backend/pom.xml`, `tntask-frontend/eslint.config.js`, `tntask-frontend/package.json` (scripts), `tsconfig*.json`, `tailwind.config.*`, `.gitleaksignore`, `.github/workflows/ci.yml`.

- [ ] **K1.1** Liệt kê từng quy tắc mà mỗi công cụ **thực sự** bật (đọc cấu hình, không đoán): Checkstyle (module nào, mức nào, tham số như độ dài dòng), PMD (bộ quy tắc mặc định hay `ruleset` riêng; loại trừ nào), ESLint (từng rule + mức, `eslint-disable` còn lại bao nhiêu và có lý do không: `rg -c "eslint-disable"`), `tsconfig` (`strict`, `noUnused*`), gitleaks (mặc định hay `.gitleaks.toml`).
- [ ] **K1.2** Chạy lại từng công cụ ở máy, ghi số cảnh báo (đang kỳ vọng 0) kèm lệnh đúng như `ci.yml`. Lệnh nào khác `ci.yml` thì ghi.
- [ ] **K1.3** Tạo `docs/convention/README.md`: định dạng ghi chú (mục trên), mã quy tắc, quy ước ghi bằng chứng. Ghi vào `K1.md` bảng "công cụ → quy tắc nó chặn" (K13 dùng làm mục "Công cụ").
- [ ] **K1.4** Cập nhật bảng trạng thái, commit.

## K2: `common/`, `config/` và số liệu xuyên suốt backend

**Files:** tạo `docs/convention/K2.md`. Đọc toàn bộ `tntask-backend/src/main/java/com/tntask/common` và `config` (25 tệp), `TnTaskApplication`.

- [ ] **K2.1** Đọc từng tệp; ghi vai trò (`BaseEntity`, `BaseResponse`, `AppException`, `GlobalExceptionHandler`, `AfterCommit`, `UserPrincipal`, JWT, WebSocket, async executor…) và cách các lớp khác được kỳ vọng dùng chúng (chữ ký, phương thức).
- [ ] **K2.2** Số liệu toàn backend bằng `rg`/`find` (ghi cả lệnh): số controller, service (interface+Impl hay lớp), repository, entity, DTO; tệp theo thư mục con có lệch cấu trúc `{controller,service,repository,entity,dto}` không (thư mục lạ: `client`, `exception`, `scheduler`…).
- [ ] **K2.3** Đặt tên: hậu tố lớp (`*Controller`, `*Service`, `*ServiceImpl`, `*Repository`, `*Request`, `*Response`, `*Dto`), tên hàm controller (`getX`, `createX`), tên route (số nhiều/số ít, kebab-case), tên enum và hằng. Đếm từng mẫu trên toàn backend.
- [ ] **K2.4** Chú thích: `@Transactional` ở lớp hay phương thức (đếm), `@Valid` + Bean Validation trên DTO (đếm DTO có/không), Lombok dùng thế nào (`@Getter/@Setter/@Builder/@Data`, đếm), `@Slf4j` và mức log, `Optional` xử lý (`orElseThrow(() -> new AppException(...))` đếm so với `.get()`).
- [ ] **K2.5** Ghi sai lệch, quy tắc ứng viên, câu hỏi. Commit.

## K3–K7: Đọc từng module backend

Cùng một khuôn cho mỗi phiên; lát và tệp theo bảng trạng thái. Với mỗi module trong lát:

**Files:** tạo `docs/convention/K<n>.md`; đọc `modules/<module>/CLAUDE.md` rồi mọi tệp `.java` của module.

- [ ] **K<n>.1 Liệt kê và đọc:** `find modules/<module> -name '*.java' | xargs wc -l`; đọc từng tệp theo thứ tự `entity → repository → dto → service → controller`. Ghi danh sách đã đọc.
- [ ] **K<n>.2 Controller:** với từng endpoint ghi: kiểu trả, cách lấy người dùng, có `@Valid` không, logic nào ngoài việc gọi service (điều kiện, vòng lặp, repository); đếm theo mẫu.
- [ ] **K<n>.3 Service, phân quyền:** với từng phương thức public: ghi nó là **đọc hay ghi**, có gọi `require*` (loại nào, ở dòng thứ mấy), có `requireWritable` không, kiểm quyền đứng **trước hay sau** lần tra theo id đầu tiên. Lập bảng `phương thức | đọc/ghi | require* | requireWritable | thứ tự`. Đây là dữ liệu cho các quy tắc an toàn; phương thức ghi thiếu kiểm quyền là sai lệch **an toàn**.
- [ ] **K<n>.4 Service, tác dụng phụ:** từng phương thức ghi: có `activityLogService.log` (hằng `ActivityAction` nào), `notificationService.createNotification`, đẩy WebSocket (có bọc `AfterCommit.run` không), `@Transactional` ở đâu. Lập bảng cùng dòng với K<n>.3. Mọi `convertAndSend` trần là sai lệch an toàn.
- [ ] **K<n>.5 Lỗi và đầu vào:** `throw` loại nào (`AppException` với mã nào, `RuntimeException` trần, v.v.), `catch` có nuốt không, id/`fileUrl`/trạng thái từ DTO có kiểm thuộc cùng workspace/project trước khi dùng không, thông báo lỗi tiếng Việt hay không.
- [ ] **K<n>.6 Dependency giữa module:** `rg "import com.tntask.modules\.(?!<module>)"` trong module, liệt kê module phụ thuộc, so với dòng `Phụ thuộc:` trong `CLAUDE.md` của module (lệch ghi vào ghi chú, K12 sửa cả hai phía).
- [ ] **K<n>.7 Sai lệch an toàn:** vào `docs/KNOWN_BUGS.md` theo quy ước đầu file đó (kiểm trùng với bug đã có trước khi thêm). Sai lệch phong cách chỉ ghi vào ghi chú.
- [ ] **K<n>.8** Cập nhật bảng trạng thái, commit.

## K8: Test, migration, tài nguyên backend

**Files:** tạo `docs/convention/K8.md`. Đọc 43 tệp test, `db/migration/V1…V11`, `application.yml`.

- [ ] **K8.1 Test:** vị trí (cùng package với lớp được test?), hậu tố `Test`, kiểu (`@ExtendWith(MockitoExtension)` hay `@SpringBootTest`: đếm), mẫu đặt tên hàm test (đếm `<tình huống>_<kết quả>` so với `testXxx` so với mẫu khác), `@DisplayName`, cấu trúc given/when/then, test nào cần DB. Số test chạy (`mvn test`).
- [ ] **K8.2 Migration:** tên (`V{n}__mô_tả`, hoa/thường, tiếng Anh hay Việt), có liên tục không, từng migration có thao tác phá hủy (`DROP`, `RENAME`, `NOT NULL` thêm vào cột có sẵn) không, tên bảng/cột/khóa/chỉ mục (`snake_case`, tiền tố `idx_`/`fk_`/`uk_`), kiểu `id` (UUID), cột audit; entity so với schema (đã có `ddl-auto=validate`; chạy backend một lần để xác nhận khớp). Ghi `git log --follow` xem có migration nào bị sửa sau khi tạo.
- [ ] **K8.3 `application.yml`:** biến lấy từ môi trường hay giá trị cứng, giá trị mặc định có chứa secret không (đối chiếu `.env.example`).
- [ ] **K8.4** Ghi chú, sai lệch, commit.

## K9: Frontend nền (`app/`, `shared/`, `i18n/`, `styles/`, cấu hình)

**Files:** tạo `docs/convention/K9.md`. Đọc mọi tệp trong `tntask-frontend/src/{app,shared,i18n,styles}`, `main.tsx`, `vite.config.ts`, `tsconfig*.json`, `scripts/check-i18n*`.

- [ ] **K9.1 Đọc từng tệp** (đo `wc -l` trước, ghi danh sách). Vai trò của `api-client`, `websocket-client`, `uiMessage`, `taskStatusLabel`, `dateLocale`, `relativeTime`, router, provider.
- [ ] **K9.2 Đặt tên và cấu trúc:** tên tệp theo loại thư mục (component `PascalCase.tsx`, hook `useXxx`, util `camelCase.ts`: đếm từng mẫu), thư mục dưới `shared/`, export (default hay named: đếm), `type` hay `interface` (đếm).
- [ ] **K9.3 i18n:** cấu trúc `locales/{vi,en}/<ns>.json`, quy tắc đặt khóa (đếm khóa không khớp `^[a-z0-9_]+(\.[a-z0-9_]+)*$`), namespace theo feature, script `check:i18n` kiểm cụ thể những gì (đọc script, ghi **phạm vi quét thật**, ví dụ chỉ 3 feature).
- [ ] **K9.4 Mẫu dùng chung:** HTTP chỉ qua `api-client` (`rg "import axios|fetch\("`), `localStorage`/`sessionStorage` chỉ ở đâu, `console.*` (đếm), `any` (đếm), `as ` ép kiểu (đếm), `eslint-disable` còn lại.
- [ ] **K9.5** Ghi chú, sai lệch, commit.

## K10 và K11: Frontend theo feature

Cùng khuôn; lát theo bảng. Với mỗi feature trong lát:

**Files:** tạo `docs/convention/K<n>.md`; đọc `modules/<feature>/CLAUDE.md` (phần frontend) và mọi tệp `.ts/.tsx` của `src/features/<feature>`.

- [ ] **K<n>.1 Liệt kê và đọc** như K3. Ghi tệp lớn nhất (tệp trên 400 dòng là ứng viên "component quá to": đếm, không đặt ngưỡng nếu không có mẫu đa số).
- [ ] **K<n>.2 Cấu trúc:** thư mục thật so với `{api,components,hooks,types}`; tệp lệch chỗ; đặt tên tệp/hàm/hook.
- [ ] **K<n>.3 Gọi API và trạng thái:** `api/*Api.ts` dùng `api-client`, đọc `.data.data`; dữ liệu server dùng React Query hay `useEffect` + `useState` (đếm); khóa query (`queryKey`) đặt thế nào; WebSocket đi qua `websocket-client`/hook của feature; có cập nhật cache sau mutation không.
- [ ] **K<n>.4 i18n:** mọi chuỗi hiển thị: `t()` hay cứng (kể cả `title`, `placeholder`, `aria-label`, `alt`, `confirm(`/`alert(`); nhãn enum qua mapper; ngày giờ qua `getDateLocale`/`formatRelativeTime` hay `toLocale*`/`date-fns` trực tiếp; lỗi giữ `UiMessage` hay chuỗi đã dịch (`rg "setError\("`). Phạm vi `check:i18n` có bao phủ feature này không.
- [ ] **K<n>.5 React:** thứ tự hook so với `return` sớm, `eslint-disable` còn lại (lý do?), `key` trong danh sách, `useMemo/useCallback` dùng thế nào (đếm), props kiểu `interface` hay `type`.
- [ ] **K<n>.6 Tailwind:** `style={{`, tệp `.css` rời, màu hex cứng so với token theme (đếm).
- [ ] **K<n>.7 Dependency giữa feature:** import từ feature khác (`rg "@/features/(?!<feature>)"`); so với dòng `Phụ thuộc:`.
- [ ] **K<n>.8** Sai lệch an toàn (ví dụ gửi dữ liệu nhạy cảm qua URL, lưu token sai chỗ) vào `KNOWN_BUGS.md`; cập nhật bảng trạng thái; commit.

## K12: Git, CI, triển khai, tài liệu

**Files:** tạo `docs/convention/K12.md`. Đọc `.github/workflows/*.yml`, `deploy/**`, `docker-compose*.yml`, `.env.example`, `.gitignore`, `.gitleaksignore`, `CLAUDE.md` gốc và 12 `CLAUDE.md` module, `docs/KNOWN_BUGS.md` (đầu file), các tệp `docs/TnTask_*_Plan.md` (chỉ phần "Cách làm mỗi phiên").

- [ ] **K12.1 Lịch sử Git:** `git log --format=%s` toàn bộ: tỉ lệ có tiền tố `feat|fix|docs|chore|ci|test|refactor` (đếm từng loại), tỉ lệ tiếng Việt (đếm; lấy mẫu 50 commit để đánh giá bằng tay, ghi cách làm), độ dài tiêu đề, commit gộp; tên nhánh (`git branch -a`, `git log --merges`); có `Co-Authored-By` không (theo ghi nhớ của người dùng: không).
- [ ] **K12.2 CI/CD:** từng job và từng bước trong `ci.yml`, `release.yml`, `deploy.yml`: nó chạy lệnh gì, kích hoạt khi nào (`push main`, `workflow_dispatch`, có `pull_request` không). Đối chiếu với các câu nói về CI trong `CLAUDE.md` gốc.
- [ ] **K12.3 Bí mật và cấu hình:** `.gitignore` chặn gì; `git ls-files` có `.env`, `target/`, `dist/`, `node_modules/`, `uploads/` không; `.env.example` chỉ giá trị mẫu; gitleaks cục bộ (lệnh trong `ci.yml`) thoát mấy; `.gitleaksignore` mỗi dòng có lý do không.
- [ ] **K12.4 Tài liệu:** mỗi `CLAUDE.md` module: các dòng `Phụ thuộc:`/`Được dùng bởi:` so với import thật (dữ liệu từ K3–K7 và K10–K11); các câu quan trọng khác (đường dẫn, tên lớp) có tồn tại không (`test -e`/`rg`). Danh sách lệch để K13 sửa cả hai phía.
- [ ] **K12.5** Ghi chú, sai lệch, commit.

## K13: Tổng hợp thành quy ước và cổng tự động

**Files:** tạo `docs/CODING_CONVENTION.md`, `docs/CONVENTION_AUDIT.md`, `scripts/check-convention.sh`, `scripts/check-doc-refs.sh`, `tntask-backend/src/test/java/com/tntask/ConventionArchTest.java`; sửa `pom.xml` (ArchUnit), `.github/workflows/ci.yml`, `CLAUDE.md` gốc, `CLAUDE.md` module (lệch ở K12.4), `docs/BAO_CAO_CHAT_LUONG.md`, `docs/TnTask_Quality_Plan.md` (dòng tham chiếu).

**Interfaces:** `CONVENTION_AUDIT.md` là sổ cái, mỗi quy tắc một dòng: `mã | câu quy tắc | loại (an toàn/phong cách) | cách kiểm (máy: lệnh/test; tay: danh sách tệp đã đọc) | tuân thủ toàn repo (n/N) | ngoại lệ | trạng thái`. `scripts/check-convention.sh` thoát 0 khi mọi kiểm bằng lệnh đạt. `scripts/check-doc-refs.sh` thoát 0 khi mọi tham chiếu (đường dẫn, tên lớp/hàm trong backtick) của `CODING_CONVENTION.md` tồn tại.

- [ ] **K13.1 Gom ứng viên:** đọc `docs/convention/K1…K12.md`; gộp ứng viên trùng, loại mẫu dưới 60%, đưa mẫu 60–90% vào danh sách "cần quyết định" và **hỏi người dùng** trước khi chốt (dùng AskUserQuestion, nhóm vài câu một lần).
- [ ] **K13.2 Đếm lại toàn repo:** với từng quy tắc đã giữ, chạy lệnh đếm trên **toàn repo** (không dùng số của lát), ghi n/N vào sổ cái. Số lệch với ghi chú lát thì tin số mới và giải thích.
- [ ] **K13.3 Xử lý sai lệch còn lại:** quy tắc an toàn: đã có trong `KNOWN_BUGS.md`; phong cách: sửa cơ học số ít chỗ lệch hoặc thêm ngoại lệ (liệt kê tệp) vào quy ước.
- [ ] **K13.4 Viết `CODING_CONVENTION.md`:** dòng đầu "Khớp với code ở commit `<hash>`, xem `CONVENTION_AUDIT.md`"; các mục: nguyên tắc chung, backend, frontend, test, migration, Git/CI, bảo mật, công cụ (từ K1, đúng cấu hình thật); mỗi quy tắc có mã `C-…` và dấu **[máy]** hoặc **[tay]**; mục riêng "Hướng dẫn (không kiểm được)" cho câu mơ hồ; mục "Ngoại lệ đã biết". Không câu nào không có dòng sổ cái.
- [ ] **K13.5 Cổng máy:** `scripts/check-convention.sh` cho các quy tắc kiểm bằng lệnh (đặt tên tệp, migration, không tệp cấm trong git, không import tương đối sâu, `axios` chỉ ở nơi được phép, v.v.: đúng những gì quy ước chốt); `ConventionArchTest` cho quy tắc phân lớp (controller không phụ thuộc repository, entity kế thừa `BaseEntity`, v.v.); `scripts/check-doc-refs.sh` kiểm tham chiếu. Mỗi quy tắc máy: thử một vi phạm cố ý, thấy **đỏ**, hoàn lại (ghi vào sổ cái).
- [ ] **K13.6 CI:** thêm bước `bash scripts/check-convention.sh && bash scripts/check-doc-refs.sh` vào job `quality-backend` (hoặc job `convention` mới); `ConventionArchTest` chạy trong `mvn test`. Chạy `workflow_dispatch` trên nhánh, các job xanh.
- [ ] **K13.7 Đồng bộ tài liệu:** sửa `CLAUDE.md` gốc (bỏ dòng V1–V6, trỏ K1–K14 và quy ước mới), sửa các `CLAUDE.md` module lệch (hai phía), sửa tham chiếu trong `TnTask_Quality_Plan.md`, `checkstyle.xml`/`eslint.config.js` nếu có comment trỏ mục cũ; `BAO_CAO_CHAT_LUONG.md` mục 5 viết lại theo số thật (số quy tắc, máy/tay, sai lệch, đã sửa, ngoại lệ, còn mở).
- [ ] **K13.8** `mvn test`, `npm run build`, `check:i18n`, `lint --max-warnings 0`, hai script đều đạt. Commit tách nhóm.

## K14: Kiểm độc lập và chốt

- [x] **K14.1 Lấy mẫu:** chọn ngẫu nhiên 15 quy tắc (cả an toàn lẫn phong cách, đủ backend/frontend/Git); với mỗi cái chạy lại lệnh, tự tìm **phản ví dụ** bằng cách đọc 3 tệp mới chưa trích trong ghi chú; mọi sai lệch ghi vào sổ cái và sửa quy ước hoặc code.
- [x] **K14.2 Đọc cũ so mới:** `git show HEAD:docs/CODING_CONVENTION.md` đặt cạnh bản mới; với mỗi câu cũ bị bỏ hoặc đổi, ghi lý do vào phụ lục `CONVENTION_AUDIT.md` ("câu cũ sai/không kiểm được vì…"). Đây cũng là bằng chứng cho thầy rằng bản mới là rút từ code.
- [x] **K14.3** Kiểm thêm một lần mọi tham chiếu và công cụ; dựng lại gói nộp (báo cáo, báo cáo gốc công cụ, cấu hình, `CODING_CONVENTION.md`, `CONVENTION_AUDIT.md`, scripts, `ci/`). Cập nhật bảng trạng thái.

---

## Tiêu chí hoàn tất

- Mọi dòng sổ cái có trạng thái "đạt", "ngoại lệ đã ghi trong quy ước" hoặc "lỗi đã vào `KNOWN_BUGS.md`"; không dòng nào "chưa kiểm". Không câu quy tắc nào trong quy ước thiếu dòng sổ cái.
- Quy ước ghi rõ câu nào kiểm máy, câu nào kiểm tay, câu nào là hướng dẫn; các cổng máy nằm trong CI và đã thử đỏ.
- Mọi tham chiếu trong quy ước tồn tại (script kiểm xanh).
- Giới hạn nói thẳng: phần kiểm tay chỉ chứng minh "không thấy vi phạm trong các tệp đã đọc theo danh sách ghi trong `docs/convention/`".
