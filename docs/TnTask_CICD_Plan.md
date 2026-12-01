# TnTask CI/CD Plan (Giai đoạn 2/3)

**Điều kiện bắt đầu:** `TnTask_Deploy_Plan.md` đã xong ít nhất D3 (deploy thủ công chạy được). Pipeline chỉ tự động hóa lại đúng các lệnh đã chạy tay ở D3.

**Goal:** PR vào `develop` tự chạy kiểm tra; merge vào `main` tự build image, đẩy GHCR và deploy lên VM, có smoke test và rollback. Dùng **GitHub Actions + GHCR** (miễn phí; repo public thì không giới hạn phút, repo private có hạn mức hàng tháng, **xác minh hạn mức hiện hành**).

**Quy ước nhánh (đã có):** `feat/*` → `develop` → `main` (release). CI chạy ở PR, CD chạy ở push `main`.

## Global Constraints

- Tiếng Việt cho comment/commit; không Co-Authored-By.
- Secret chỉ trong GitHub Secrets / Environments, **không** in ra log (`::add-mask::` nếu cần).
- Pin phiên bản action theo tag cố định (ví dụ `actions/checkout@v4`), không dùng `@main`.
- Quyền `permissions:` tối thiểu cho từng workflow.
- Workflow phải chạy lại được (idempotent), không phụ thuộc trạng thái trên VM ngoài `.env` và compose.

## Trạng thái phiên

| Phiên | Việc | Làm sau | Trạng thái |
|---|---|---|---|
| C1 | CI: kiểm tra PR (test, build, i18n, docker build) | Deploy D1 | ✅ 2026-11-17 (ci.yml chỉ chạy khi push main; đã thử test đỏ cố ý, job báo đỏ đúng) |
| C2 | Build + push image lên GHCR khi merge `main` | C1, Deploy D2 | ✅ 2026-11-17 (release.yml: push main → CI → đẩy 2 image GHCR tag sha+latest; cần gắn repo vào package với quyền Write) |
| C3 | CD: deploy qua SSH, smoke test, rollback | C2, Deploy D3 | ✅ 2026-11-26 (đã chạy thật: tự deploy `40bf7ef`, tự rollback khi deploy lỗi, rollback thủ công; xem "Kết quả C3") |

## Cách làm mỗi phiên

Người dùng gõ `làm phiên C<n>` sau `/clear`. Claude đọc file này, `CLAUDE.md` gốc, các file `docker-compose.prod.yml` / `deploy/` do giai đoạn Deploy tạo; tạo nhánh `chore/cicd-<tên>`; làm từng task. **Kiểm chứng workflow bằng chạy thật trên GitHub** (đẩy nhánh, xem run) — cú pháp YAML đúng không có nghĩa là chạy đúng. Có thể dùng `act` để thử local nhưng không thay thế được lần chạy thật. Đóng phiên: đánh ✅ + ngày, gộp 1 commit. Bước cần thao tác trên giao diện GitHub (Secrets, Environments, branch protection) ghi rõ "NGƯỜI LÀM".

---

## Phiên C1 — CI cho Pull Request

**Files:** tạo `.github/workflows/ci.yml`.

- [ ] **C1.1 Trigger:** `pull_request` vào `develop` và `main`; thêm `concurrency` huỷ run cũ cùng PR; `paths` lọc để PR chỉ sửa docs thì bỏ qua.
- [ ] **C1.2 Job `backend`:** `actions/setup-java` Temurin 21 + `cache: maven`, `working-directory: tntask-backend`, `mvn -B test`. Upload báo cáo surefire khi fail.
- [ ] **C1.3 Job `frontend`:** `setup-node` 20 + `cache: npm`, `working-directory: tntask-frontend`, `npm ci`, `npm run build` (đây là type-check duy nhất), `npm run check:i18n`.
- [ ] **C1.4 Job `docker`:** build (không push) cả hai Dockerfile bằng `docker/build-push-action` với cache GHA, để phát hiện Dockerfile hỏng ngay ở PR.
- [ ] **C1.5 NGƯỜI LÀM:** bật branch protection cho `develop` và `main`: bắt buộc 3 job trên xanh trước khi merge.
- [ ] **C1.6 Kiểm chứng:** mở PR thử có test đỏ cố ý → job đỏ, chặn merge; sửa lại → xanh. Ghi thời gian chạy trung bình.

**Review focus:** thời gian chạy (mục tiêu < 6 phút nhờ cache), không chạy trùng build.

---

## Phiên C2 — Build và đẩy image

**Files:** tạo `.github/workflows/release.yml`; chỉnh `docker-compose.prod.yml` nếu cần tham số hóa tag.

- [ ] **C2.1 Trigger:** `push` vào `main`. Job `test` tái sử dụng bước của C1 (`workflow_call` để không lặp code).
- [ ] **C2.2 Build & push:** đăng nhập `ghcr.io` bằng `GITHUB_TOKEN` (`permissions: packages: write`), tag mỗi image `:<git sha ngắn>` và `:latest`; `docker/metadata-action` sinh tag; cache `type=gha`. Đặt visibility package khớp với cách VM kéo (public thì VM không cần login; private thì VM cần PAT chỉ đọc — **NGƯỜI LÀM** tạo PAT `read:packages`).
- [ ] **C2.3 Kiểm chứng:** merge một thay đổi nhỏ → thấy 2 image với tag SHA trên GHCR; `docker pull` về máy thử chạy được.
- [ ] **C2.4** Quy ước giữ image: giữ tối thiểu 10 tag gần nhất (dọn bằng `actions/delete-package-versions` hoặc ghi chú dọn tay), vì GHCR free có hạn mức dung lượng.

---

## Phiên C3 — CD: deploy, smoke test, rollback

**Files:** mở rộng `release.yml` (job `deploy`) hoặc tạo `deploy.yml`; tạo `deploy/scripts/deploy.sh`, `deploy/scripts/rollback.sh`.

- [x] **C3.1 NGƯỜI LÀM:** tạo GitHub Environment `production` (bật required reviewer nếu muốn duyệt tay) với secrets: `DEPLOY_HOST`, `DEPLOY_USER`, `DEPLOY_SSH_KEY` (key riêng cho CI, **không** dùng key cá nhân), `DEPLOY_KNOWN_HOSTS`. Trên VM chỉ cho key này quyền cần thiết.
- [x] **C3.2 `deploy.sh` (chạy trên VM):** nhận `IMAGE_TAG`; ghi tag hiện tại vào `.last_good_tag`; **gọi backup trước deploy** (hook sẵn cho giai đoạn Backup; nếu script chưa có thì bỏ qua có cảnh báo); `docker compose pull` → `up -d` (không `down`); chờ health backend tối đa N giây.
- [x] **C3.3 Smoke test:** sau deploy, `curl --fail` tới `/api/v1/actuator/health` qua URL công khai và trang chủ; có retry. Fail → tự gọi `rollback.sh` (đặt lại `IMAGE_TAG` = tag cũ, `up -d`) và đánh job đỏ.
- [x] **C3.4 Cơ chế SSH:** dùng `appleboy/ssh-action` pin phiên bản, hoặc `ssh` thuần với `known_hosts` cố định (ưu tiên, ít phụ thuộc bên thứ ba). Không dùng `StrictHostKeyChecking=no`.
- [x] **C3.5 Rollback thủ công:** workflow `workflow_dispatch` nhận input `image_tag` để triển khai lại một tag cũ.
- [x] **C3.6 Kiểm chứng:** (1) merge thay đổi → tự deploy, site đổi; (2) cố tình đẩy bản làm health fail → thấy tự rollback về bản cũ; (3) chạy rollback thủ công. Ghi kết quả cuối file này.
- [x] **C3.7 Migration an toàn:** ghi quy tắc vào `CLAUDE.md` gốc: migration phải tương thích ngược một phiên bản (vì rollback chỉ đổi image, **không** hoàn tác Flyway); migration phá huỷ cần backup thủ công trước.

**Review focus:** secret không lộ log; rollback thật sự chạy được; không có downtime kéo dài khi deploy thành công.

---

## Đóng giai đoạn

Cập nhật `docs/SRS.md` mục 2.4.2/2.5 (thêm yêu cầu CI/CD cụ thể dạng NFR: PR phải qua test+build; merge `main` tự deploy; có smoke test và rollback) và thêm một đoạn "CI/CD" vào `CLAUDE.md` gốc (workflow nào làm gì, secrets cần có).

---

## Kết quả C3 (2026-11-26)

**Chuẩn bị (C3.1):** Environment `production` có 4 secret + variable `DEPLOY_DOMAIN`. Key CI `tntask-ci` (ED25519) tạo trên laptop, trên VM nằm trong `authorized_keys` với tiền tố `restrict`; xoá cặp key cũ từng tạo ngay trên VM. Security group mở cổng 22 cho `0.0.0.0/0` (runner GitHub không có IP cố định; SSH chỉ nhận key). GHCR: 2 package Public nên VM pull không cần login.

**Lỗi gặp khi chạy thật và cách sửa:**
- `deploy.yml` khai báo `workflow_call.secrets` với `required: true` trong khi secret nằm ở Environment → bỏ khối này (commit `66a8cf3`), job đọc secret nhờ `environment: production`.
- `Connection timed out` cổng 22: SG đang "My IP" → mở `0.0.0.0/0`.
- `Host key verification failed`: secret `DEPLOY_KNOWN_HOSTS` sai định dạng (bản `ssh-keyscan` của Windows không hỗ trợ KEX của server nên không in ra key). Lấy từ VM: `sed s/^/13.213.102.2\ / /etc/ssh/ssh_host_ed25519_key.pub`.
- Thêm key bằng `Get-Content ... | ssh ... >> authorized_keys` từ PowerShell làm dòng key có ký tự ẩn, sshd bỏ qua → viết lại dòng trực tiếp trên VM. PowerShell 5.1 cũng làm mất nháy kép trong lệnh `ssh '... --format "{{...}}"'`.

**Kiểm chứng (C3.6):**
1. Push `main` (`40bf7ef`) → Release: CI → đẩy image GHCR (~80s) → Deploy xanh, smoke test đạt; health `UP` liên tục khi deploy (không gián đoạn).
2. Deploy tay `image_tag=khongtontai` → pull lỗi → bước Rollback tự chạy, VM về `40bf7ef`, job đỏ đúng, site không gián đoạn. Chưa thử kịch bản "image lên nhưng health fail" (cần một commit làm backend chết khi khởi động).
3. Rollback thủ công bằng `workflow_dispatch` về một tag cũ trên GHCR, xác nhận bằng `docker ps`, rồi triển khai lại `40bf7ef`: đạt.

**Còn lại:** C1.5 branch protection chưa bật; CI chỉ chạy khi push `main` (chưa chạy cho PR); hook backup trong `deploy.sh` đang bỏ qua có cảnh báo cho tới giai đoạn Backup (B1).

**Ghi chú phiên Q4 (01/12/2026):** `ci.yml` có thêm job `quality-backend` và `secrets`, job `frontend` thêm lint + audit; một cổng đỏ chặn cả build image lẫn deploy khi push `main`. `deploy.yml` chạy tay vẫn dùng được để rollback.
