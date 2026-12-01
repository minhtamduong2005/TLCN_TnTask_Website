# TnTask Quality Plan (giảm cảnh báo, vá phụ thuộc, kiểm tự động trong CI)

**Điều kiện bắt đầu:** commit `64a0705` (ESLint, Checkstyle, `CODING_CONVENTION.md`) đã nằm trong `develop`. Các phiên đều tách nhánh từ `develop`.

**Goal:** đưa số cảnh báo ESLint/Checkstyle/PMD về 0, `npm audit` không còn mức cao, và để `ci.yml` tự chặn khi vi phạm quy ước hoặc lộ secret, thay vì chỉ có báo cáo nộp một lần.

**Architecture:** không đổi kiến trúc ứng dụng. Mỗi phiên là một nhánh `chore/quality-*` độc lập, gộp vào `develop` rồi `main`. Phiên Q4 (cổng CI) chạy sau cùng vì chỉ bật chặn được khi mức nền đã về 0.

**Tech Stack:** ESLint 9 + typescript-eslint, Checkstyle 10 (`checkstyle.xml`), PMD 7 (bộ mặc định của `maven-pmd-plugin:3.26.0`), gitleaks 8.30.1, `npm audit`, GitHub Actions.

**Spec:** `docs/CODING_CONVENTION.md` (quy ước), báo cáo `BAO_CAO_CHAT_LUONG.md` (số liệu nền, ngày 01/12/2026).

## Số liệu nền (01/12/2026)

| Nguồn | Hiện tại |
|---|---|
| ESLint | 0 lỗi, 169 cảnh báo: `no-explicit-any` 143 (khoảng 105 là `catch (err: any)`), `exhaustive-deps` 21, `no-console` 4, `no-unused-vars` 1 |
| Checkstyle | 80: `NeedBraces` 44, `LineLength` 18, `AvoidStarImport` 17, `MissingSwitchDefault` 1 |
| PMD | 27: `UnnecessaryFullyQualifiedName` 18, `UselessParentheses` 6, `CollapsibleIfStatements` 2, `UnusedFormalParameter` 1 |
| `npm audit` | 7: cao `vite`, `follow-redirects`, `source-map-js`; trung bình `esbuild`, `react-router`, `react-router-dom`, `postcss-selector-parser` |
| gitleaks | 0 secret thật; 5 phát hiện đã phân loại là không phải secret thật (mã lời mời mẫu trong `V3__sample_seed_data.sql`, khóa ví dụ trong một bản cũ của `DEPLOYMENT_FREE_GUIDE.md`) |

## Global Constraints

- Tiếng Việt cho comment/commit; không Co-Authored-By.
- Không đổi hành vi ứng dụng: mỗi phiên kết thúc với `mvn test` (555 test) và `npm run build` + `npm run check:i18n` vẫn đạt.
- Không tắt quy tắc để cho số về 0. Chỉ dùng `eslint-disable-next-line` / `@SuppressWarnings` khi vi phạm là cố ý, và kèm comment nêu lý do.
- Không `npm audit fix --force` (nâng cấp mù). Nâng cấp từng gói, nêu phiên bản đích.
- Phiên bản đích đã kiểm tra trên registry ngày 01/12/2026: `vite@6.4.6` (sửa GHSA-4w7w-66w2-5vf9 và esbuild ≤0.24.2, `@vitejs/plugin-react@4.7.0` hỗ trợ Vite 6, Node 20 vẫn dùng được); `react-router-dom@7.18.7` (sửa open redirect, Node ≥20, React ≥18). Không chọn Vite 8: cần Node ≥20.19 và `@vitejs/plugin-react@6`, đổi nhiều hơn mức cần để hết cảnh báo.
- `vite.config.ts` giữ `define: { global: 'window' }` (`sockjs-client` cần).
- Frontend không có test runner (CLAUDE.md): kiểm bằng `tsc`/ESLint, `check:i18n` và kiểm tay các luồng nêu trong từng phiên. Không thêm test runner trong kế hoạch này.

## Review Focus

Các tình huống kế hoạch này dễ làm hỏng mà không có test nào bắt:
1. **Vite 6: proxy và SockJS.** `/api`, `/ws`, `/uploads` vẫn proxy sang `localhost:8080`, chat realtime vẫn kết nối (Q1.3 kiểm tay).
2. **react-router 7: route con và đường dẫn tương đối.** Link/`useNavigate` trong route lồng nhau và route `*` đổi cách phân giải đường dẫn tương đối; kiểm điều hướng từ thông báo, từ workspace sang project (Q1.4).
3. **`catch (err)` thành `unknown`.** Chỗ nào đọc `err.response.data.message` sẽ lỗi biên dịch hoặc, nếu ép kiểu bừa, đổi thông báo lỗi người dùng thấy; sau Q2 thông báo lỗi giữ nguyên nội dung (Q2.2).
4. **Mở rộng `import *`.** Hai gói cùng có một tên lớp thì mở rộng sinh import mơ hồ; trình biên dịch bắt được, nhưng thêm `{}` cho `if` một dòng có `else` treo thì đổi ý nghĩa; chạy `mvn test` sau từng nhóm (Q3.2, Q3.3).
5. **gitleaks trong CI với bản checkout nông.** `actions/checkout` mặc định chỉ lấy 1 commit nên gitleaks "đạt" mà không quét lịch sử; bắt buộc `fetch-depth: 0` và `--log-opts="--all --no-textconv"` (Q4.3).

## Trạng thái phiên

| Phiên | Việc | Làm sau | Trạng thái |
|---|---|---|---|
| Q1 | Vá phụ thuộc: `npm audit` không còn mức cao | `develop` có `64a0705` | ✅ 01/12/2026: 7 lỗ hổng (3 cao, 4 trung bình) → 0; vite 6.4.6, react-router-dom 7.18.7; build + check:i18n đạt; chưa kiểm tay dev/docker (xem ghi chú) |
| Q2 | ESLint frontend về 0 cảnh báo | Q1 (cùng `package.json`) | ✅ 01/12/2026: 169 cảnh báo → 0 (`lint --max-warnings 0` thoát 0); `extractErrorText`/`extractServerMessage` trong `uiMessage.ts`; 21 `exhaustive-deps`: 1 sửa bằng `useMemo`, 20 giữ cố ý kèm lý do; build + check:i18n đạt; chưa kiểm tay UI |
| Q3 | Checkstyle + PMD backend về 0 cảnh báo | độc lập với Q1, Q2 | ✅ 01/12/2026: Checkstyle 80 → 0, PMD 27 → 0 (`checkstyle:check` và `pmd:check` thoát 0); `severity` = `error` (thử chèn import thừa thì thoát 1); `mvn test` 555 đạt; `switch` của `GeminiAiClient` thêm `default`; `requireReviewPermission` bỏ tham số thừa; chuỗi/JPQL/CSS dài được ngắt dòng (text block chỉ đổi khoảng trắng); `BAO_CAO_CHAT_LUONG.md` không có trong repo nên chưa cập nhật mục 2.2, 2.3 |
| Q4 | Cổng chất lượng trong `ci.yml` (lint, Checkstyle, PMD, gitleaks, audit) | Q1, Q2, Q3 | ✅ 01/12/2026: job `frontend` thêm lint + audit, thêm job `quality-backend`, `secrets`; `.gitleaksignore` 5 fingerprint, gitleaks cục bộ thoát 0 (trước: 5), chuỗi `ghp_` giả thoát 1; 4 lệnh cổng chạy cục bộ đều thoát 0; chạy tay `workflow_dispatch` trên nhánh: 5 job xanh (lần đầu `quality-backend` đỏ vì PMD cần `mvn compile` trước, đã sửa); chưa thử ba vi phạm cố ý (Q4.5) vì `ci.yml` không chạy theo PR; Q4.6 (branch protection) là việc người dùng |

## Cách làm mỗi phiên

Người dùng gõ `làm phiên Q<n>` sau `/clear`. Claude đọc file này, `CLAUDE.md` gốc, `docs/CODING_CONVENTION.md`; tạo nhánh `chore/quality-<tên>` từ `develop`; làm từng bước theo thứ tự, chạy lệnh kiểm chứng của bước; commit tách theo nhóm việc (message tiếng Việt, tiền tố `chore:`/`fix:`); cuối phiên cập nhật bảng "Trạng thái phiên" (ngày, kết quả số liệu trước/sau). Bước ghi **NGƯỜI LÀM** do người dùng thực hiện. Không push `main` (push `main` tự deploy); gộp vào `develop` rồi hỏi người dùng trước khi gộp tiếp.

---

## Phiên Q1: Vá phụ thuộc frontend

**Files:** sửa `tntask-frontend/package.json`, `package-lock.json`; có thể sửa `src/app/router.tsx` và vài file dùng `react-router-dom` (17 file).

**Interfaces:** Produces: `npm audit --audit-level=high` thoát mã 0 (Q4 dùng làm cổng CI).

- [ ] **Q1.1 Mức nền:** `npm audit --json > /tmp/audit-before.json`; `npm run build` và `npm run check:i18n` đạt. Ghi số lỗ hổng theo mức.
- [ ] **Q1.2 Bản vá không đổi phiên bản lớn:** `npm audit fix` (không `--force`). Kỳ vọng: hết `follow-redirects`, `source-map-js`, `postcss-selector-parser`; còn `vite`, `esbuild`, `react-router`, `react-router-dom`. Commit.
- [ ] **Q1.3 Vite:** `npm i -D vite@^6.4.6 @vitejs/plugin-react@^4.7.0`. `npm run build` đạt. Kiểm tay: `npm run dev`, mở `http://localhost:3000`, đăng nhập (backend chạy), mở một project, gửi một tin chat và thấy tin tới realtime ở tab thứ hai (kiểm SockJS/`global: 'window'` và proxy `/ws`). Build image: `docker build -f tntask-frontend/Dockerfile -t tntask-frontend:q1 .` đạt. Commit.
- [ ] **Q1.4 react-router:** `npm i react-router-dom@^7.18.7`. Các import `from 'react-router-dom'` vẫn hợp lệ ở v7. `npm run build` đạt. Kiểm tay các luồng: đăng nhập rồi vào `/`; vào một project qua URL trực tiếp; bấm một thông báo để chuyển mục/tab; đăng xuất rồi vào route cần đăng nhập thì bị chuyển về `/login`; một route có `*` nếu có (xem `src/app/router.tsx`). Bỏ cờ `future` trong `createBrowserRouter` nếu còn (v7 đã bật mặc định). Commit.
- [ ] **Q1.5 Kết quả:** `npm audit --audit-level=high` thoát 0. Mục nào còn lại (nếu có) ghi lý do và gói cần chờ bản vá vào `BAO_CAO_CHAT_LUONG.md` mục 4. Cập nhật bảng trạng thái.

---

## Phiên Q2: ESLint frontend về 0 cảnh báo

**Files:** tạo `tntask-frontend/src/shared/utils/errorMessage.ts`; sửa khoảng 57 file có cảnh báo (nhiều nhất: `TaskDetailModal.tsx` 12, `MeetingDetailModal.tsx` 11, `WorkspaceSettingsPage.tsx` 8, `websocket-client.ts` 8, `ProjectDetailPage.tsx` 7).

**Interfaces:** Produces: `extractErrorText(err: unknown): string | undefined` trong `shared/utils/uiMessage.ts` (trả `response.data.message` rồi `message` nếu là chuỗi không rỗng); `uiError` gọi lại hàm này (giữ nguyên hành vi). Bước Q2.2 thay mọi `err?.response?.data?.message` (43 chỗ) bằng `extractErrorText(err)`. Q4 dùng lệnh `npm run lint -- --max-warnings 0`.

- [ ] **Q2.1 Hàm dùng chung:** tách logic đọc thông báo lỗi trong `uiError` (`shared/utils/uiMessage.ts:19-23`) thành `extractErrorText` được export; `uiError` giữ nguyên chữ ký và kết quả. Kiểm: `npm run build` đạt.
- [ ] **Q2.2 `catch (x: any)` (khoảng 105 chỗ):** đổi thành `catch (x)`; chỗ đọc `x?.response?.data?.message || fallback` đổi thành `extractErrorText(x) ?? fallback`; chỗ khác đọc trường lỗi thì thu hẹp kiểu bằng `axios.isAxiosError`. Làm theo nhóm thư mục (`features/admin`, `features/meeting`, `features/task`, ...), mỗi nhóm `npm run build` đạt rồi commit. Thông báo lỗi hiển thị phải giữ nguyên chữ (kiểm tay vài màn hình: tạo task trùng quyền, nộp biên bản lỗi).
- [ ] **Q2.3 `any` còn lại (khoảng 38 chỗ, chủ yếu `websocket-client.ts`, props, `as any`):** thay bằng kiểu cụ thể (`unknown`, kiểu frame STOMP của `@stomp/stompjs`, generic). Không dùng `as unknown as X` để lách.
- [ ] **Q2.4 `react-hooks/exhaustive-deps` (21):** với từng chỗ chọn một cách: thêm phụ thuộc (bọc hàm bằng `useCallback`), hoặc nếu cố ý chạy một lần thì thêm `// eslint-disable-next-line react-hooks/exhaustive-deps` kèm lý do trên cùng dòng. Chú ý effect gọi API: thêm phụ thuộc có thể làm gọi lặp; kiểm tay các modal đã dời hook ở `64a0705` (`AdminUserAuditModal`, `MeetingDetailModal`).
- [ ] **Q2.5 `no-console` (4, `websocket-client.ts`) và `no-unused-vars` (1):** bỏ `console.log`, hoặc đổi thành `console.warn` nếu là cảnh báo thật; xóa biến thừa.
- [ ] **Q2.6 Kiểm chứng:** `npm run lint -- --max-warnings 0` thoát 0; `npm run build`, `npm run check:i18n` đạt. Cập nhật bảng trạng thái và mục 2.1 của báo cáo.

---

## Phiên Q3: Checkstyle + PMD backend về 0 cảnh báo

**Files:** sửa khoảng 25 file Java (nhiều nhất: `AiExtractionServiceImpl.java` 30, `TaskDeadlineScheduler.java` 9); sửa `tntask-backend/checkstyle.xml`.

**Interfaces:** Produces: `checkstyle:check` và `pmd:check` thoát mã 0 (Q4 dùng làm cổng CI); `checkstyle.xml` có `severity` là `error`.

- [ ] **Q3.1 Mức nền:** chạy lại hai báo cáo (lệnh trong `CODING_CONVENTION.md` mục "Công cụ"); số liệu phải là 80 và 27. `mvn test` đạt 555.
- [ ] **Q3.2 `NeedBraces` (44) và `MissingSwitchDefault` (1):** thêm `{}` cho từng `if/else/for` một dòng; thêm `default` cho `switch` (ném `IllegalStateException` hoặc nhánh an toàn tùy ngữ cảnh, theo dòng được báo). Chú ý `else` treo. Có thể dùng OpenRewrite (`rewrite-maven-plugin`, recipe `NeedBraces` của `rewrite-static-analysis`; kiểm tên recipe trước khi chạy) hoặc sửa tay. `mvn test` đạt. Commit.
- [ ] **Q3.3 `AvoidStarImport` (17):** mở rộng thành import tường minh theo các lớp đang dùng (IDE "optimize imports" hoặc OpenRewrite `OrderImports` với `classCountToUseStarImport` rất lớn). `mvn -q compile` đạt. Commit.
- [ ] **Q3.4 `LineLength` (18):** ngắt dòng quá 200 ký tự (câu thông báo nối chuỗi, comment dài), giữ nguyên nội dung chuỗi. `mvn test` đạt. Commit.
- [ ] **Q3.5 PMD (27):** `UnnecessaryFullyQualifiedName` (18): thêm `import` và bỏ tên đầy đủ; `UselessParentheses` (6) và `CollapsibleIfStatements` (2): sửa theo dòng được báo; `UnusedFormalParameter` (1, `AiExtractionServiceImpl` quanh dòng 520): kiểm xem tham số có thuộc chữ ký công khai hay phương thức riêng; riêng thì bỏ tham số và sửa nơi gọi. `mvn test` đạt. Commit.
- [ ] **Q3.6 Đặt ngưỡng:** đổi `<property name="severity" value="warning"/>` thành `error` trong `checkstyle.xml`. Kiểm chứng: `mvn org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0:check -Dcheckstyle.config.location=checkstyle.xml` thoát 0 và `mvn org.apache.maven.plugins:maven-pmd-plugin:3.26.0:check` thoát 0. Thử chèn một `import` thừa: lệnh thoát khác 0; hoàn lại. Cập nhật bảng trạng thái và mục 2.2, 2.3 của báo cáo.

---

## Phiên Q4: Cổng chất lượng trong `ci.yml`

**Files:** sửa `.github/workflows/ci.yml`; tạo `.gitleaksignore`; sửa `docs/CODING_CONVENTION.md` (mục "Công cụ"), `CLAUDE.md` gốc (mục CI/CD), `docs/TnTask_CICD_Plan.md` (ghi chú).

**Interfaces:** Consumes: `npm run lint -- --max-warnings 0` (Q2), `checkstyle:check` / `pmd:check` (Q3), `npm audit --audit-level=high` (Q1). Produces: tên job dùng cho branch protection: `backend`, `frontend`, `quality-backend`, `secrets`.

`release.yml` gọi `ci.yml`, nên một cổng đỏ chặn cả build image lẫn deploy lúc push `main`. Chủ ý: nhưng `deploy.yml` chạy tay (`workflow_dispatch` với `image_tag`) không qua CI, vẫn dùng được để rollback khi cổng đỏ.

- [ ] **Q4.1 Job `frontend`:** thêm hai bước sau `npm run check:i18n`: `npm run lint -- --max-warnings 0` và `npm audit --audit-level=high`.
- [ ] **Q4.2 Job `quality-backend` mới** (Temurin 21, cache maven, `working-directory: tntask-backend`): chạy `mvn -B org.apache.maven.plugins:maven-checkstyle-plugin:3.6.0:check -Dcheckstyle.config.location=checkstyle.xml` rồi `mvn -B org.apache.maven.plugins:maven-pmd-plugin:3.26.0:check`. Khi lỗi, upload `target/checkstyle-result.xml` và `target/pmd.xml` bằng `actions/upload-artifact@v4`.
- [ ] **Q4.3 Job `secrets` mới:** `actions/checkout@v4` với `fetch-depth: 0`; tải `gitleaks_8.30.1_linux_x64.tar.gz` và `gitleaks_8.30.1_checksums.txt` từ trang release chính thức, kiểm `sha256sum --check --ignore-missing`, giải nén vào thư mục tạm; chạy `gitleaks git . --log-opts="--all --no-textconv" --redact --no-banner` (mã thoát khác 0 khi có phát hiện). `permissions: contents: read`.
- [ ] **Q4.4 `.gitleaksignore`:** chạy cục bộ `gitleaks git . --log-opts="--all --no-textconv" --redact --report-format json --report-path <tạm>`; chép 5 giá trị `Fingerprint` của các phát hiện đã phân loại (mục 3 báo cáo: mã lời mời mẫu `V3`, khóa ví dụ trong bản cũ của `DEPLOYMENT_FREE_GUIDE.md`) vào `.gitleaksignore`, mỗi dòng một fingerprint kèm dòng comment lý do. Chạy lại: thoát 0.
- [ ] **Q4.5 Kiểm chứng:** mở PR thử vào `develop` với ba vi phạm cố ý ở ba commit riêng: `console.log('x')` trong một file `.tsx` (job `frontend` đỏ), một `import` thừa trong file Java (job `quality-backend` đỏ), một chuỗi giả dạng token GitHub (`ghp_` + 36 ký tự ngẫu nhiên) trong một file mới (job `secrets` đỏ). Nếu GitHub push protection chặn dòng thứ ba thì chứng minh bằng chạy gitleaks cục bộ trên commit đó. Sau đó đóng PR, xóa nhánh. Ghi thời gian chạy của ba job mới.
- [ ] **Q4.6 NGƯỜI LÀM:** thêm `quality-backend` và `secrets` vào danh sách check bắt buộc của branch protection trên `develop` và `main` (nếu branch protection đã bật ở C1.5).
- [ ] **Q4.7 Tài liệu:** `CODING_CONVENTION.md` mục "Công cụ": bỏ câu "cảnh báo không chặn việc gộp", ghi các cổng CI và lệnh chạy cục bộ; `CLAUDE.md` mục CI/CD: thêm một câu về 3 job mới và `.gitleaksignore`; bảng trạng thái của file này. Commit.
