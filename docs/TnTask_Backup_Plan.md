# TnTask Backup & Recovery Plan (Giai đoạn 3/3)

**Điều kiện bắt đầu:** deploy đã chạy (Deploy D3). Nếu Postgres dùng bản free có hạn xoá dữ liệu, hoặc đã nhập dữ liệu demo quan trọng, **làm B1 ngay sau D3** thay vì đợi CI/CD.

**Goal:** Có bản sao lưu tự động, có bản lưu ngoài VM, và **đã thử khôi phục thành công** (bản backup chưa từng restore thì chưa tính là backup). Đúng mức SRS yêu cầu (mục 4, "sao lưu cơ bản", ưu tiên Task/Sprint/Project và `AITraceLink`), không xây DR cấp doanh nghiệp.

**Phạm vi dữ liệu cần giữ:**
1. **PostgreSQL**: toàn bộ dữ liệu nghiệp vụ.
2. **Thư mục `uploads/`** (volume `uploads` trong compose prod): tệp đính kèm lưu local. Nếu dùng Cloudinary cho mọi tệp thì phần này nhỏ, nhưng vẫn cần backup nếu còn tệp local.
3. **`.env` của VM**: chứa secret, backup riêng tay và **không** đưa vào cùng nơi lưu dữ liệu công khai. Redis chỉ là cache/dữ liệu tạm: **không backup**.

**Mục tiêu (đề xuất, chỉnh nếu muốn):** RPO ≤ 24h (dump mỗi đêm + dump trước mỗi lần deploy), RTO ≤ 30 phút.

## Global Constraints

- Backup luôn được mã hoá hoặc lưu ở nơi riêng tư; không bao giờ đẩy dump vào repo Git.
- Script phải thoát lỗi khác 0 khi thất bại và báo ra log, không im lặng.
- Restore chỉ được thử vào DB/stack **tách biệt**, không đè lên DB đang chạy khi chưa xác nhận.
- Tiếng Việt cho comment/commit; không Co-Authored-By.

## Trạng thái phiên

| Phiên | Việc | Làm sau | Trạng thái |
|---|---|---|---|
| B1 | Script backup + lịch chạy + xoay vòng | Deploy D3 | ✅ 2026-11-28 (chạy thử local; chưa cài cron trên VM) |
| B2 | Lưu ngoài VM (S3) + mã hoá age | B1 | ✅ 2026-11-28 (S3 thật, role EC2, mã hoá age, cron đã bật) |
| B3 | Diễn tập khôi phục + runbook + nối vào CD | B2, (CI/CD C3 nếu đã có) | ✅ 2026-11-28 (diễn tập local + VM thật qua S3/age đạt; còn B3.3 mất VM thật: NGƯỜI LÀM) |

## Cách làm mỗi phiên

Người dùng gõ `làm phiên B<n>` sau `/clear`. Claude đọc file này, `CLAUDE.md` gốc, `docker-compose.prod.yml`, `.env.example`; tạo nhánh `chore/backup-<tên>`; làm task; **chạy thật trên stack local trước** (`docker-compose.prod.yml` chạy được ở máy dev), rồi mới hướng dẫn áp lên VM. Bước trên cloud console/VM ghi rõ "NGƯỜI LÀM". Đóng phiên: đánh ✅ + ngày, gộp 1 commit.

---

## Phiên B1 — Backup cục bộ tự động

**Files:** tạo `deploy/scripts/backup.sh`, `deploy/scripts/backup.env.example` (nếu cần), cập nhật `docker-compose.prod.yml` hoặc tạo crontab mẫu `deploy/cron/tntask-backup`.

- [x] **B1.1 `backup.sh`:** `docker compose exec -T postgres pg_dump -U $USER -Fc $DB` (định dạng custom, nén, restore được từng phần) ra `backups/db-<UTC timestamp>.dump`; tar `uploads/` thành `backups/uploads-<timestamp>.tar.gz`. Dùng `set -euo pipefail`, ghi ra tệp tạm rồi `mv` để không để lại bản dở dang; kiểm tra kích thước > 0 và `pg_restore --list` đọc được.
- [x] **B1.2 Xoay vòng:** giữ 7 bản hằng ngày + 4 bản hằng tuần (script hoặc `find -mtime`); không bao giờ xoá khi bản mới tạo thất bại.
- [x] **B1.3 Lịch chạy:** cron trên VM hằng đêm (ví dụ 02:00 giờ VN), log vào `backups/backup.log`. Ghi rõ cách xem log và cách biết backup đã lỡ chạy (kiểm tra tuổi tệp mới nhất).
- [x] **B1.4 Backup theo yêu cầu:** `backup.sh --tag pre-deploy` dùng được từ CD (C3.2) và chạy tay trước thay đổi lớn.
- [x] **B1.5 Kiểm chứng local:** nạp dữ liệu mẫu, chạy script, xác nhận tệp sinh ra và `pg_restore --list` liệt kê đủ bảng chính (đặc biệt `tasks`, `sprints`, `projects`, bảng `AiTraceLink`).

---

## Phiên B2 — Lưu ngoài VM (S3)

Backup chỉ nằm trên VM thì mất VM là mất cả hai. **Đích đã chốt: Amazon S3** (cùng tài khoản AWS, vùng `ap-southeast-1`), vì VM đã có IAM role nên **không cần khoá API** lưu trên VM; chi phí vài MB-GB là gần 0 so với credit. Đã bỏ phương án Cloudflare R2/`rclone`.

Thiết kế: `backup.sh` đọc `BACKUP_S3_BUCKET`, `BACKUP_AGE_RECIPIENT` (và tuỳ chọn `BACKUP_S3_PREFIX`, `BACKUP_HEALTHCHECK_URL`) từ biến môi trường hoặc `.env`. Sau khi backup cục bộ thành công: mã hoá từng tệp bằng `age` (khoá công khai) → `aws s3 cp` → kiểm tra kích thước bằng `head-object`. **Không bao giờ đẩy tệp chưa mã hoá**: có bucket mà thiếu recipient thì script lỗi. Upload lỗi thì script thoát khác 0 (bản cục bộ vẫn giữ).

Công cụ trên VM: `age` (`sudo apt install -y age`) và AWS CLI v2 (bản cài chính thức, `apt` của Ubuntu 24.04 không còn `awscli`).

- [x] **B2.1 NGƯỜI LÀM:** tạo bucket S3 riêng tư (Block Public Access bật, **Versioning bật**, mã hoá mặc định SSE-S3), gắn tag `Project=tntask`; thêm quyền cho `tntask-ec2-role` theo `deploy/aws/backup-s3-policy.json` (chỉ `PutObject`/`GetObject`/`ListBucket`, **không có DeleteObject**); đặt vòng đời theo `deploy/aws/backup-s3-lifecycle.json` (xoá bản hiện tại sau 30 ngày, bản cũ sau 7 ngày). Lệnh chi tiết ở `deploy/aws/README.md`.
- [x] **B2.2 Mã hoá trước khi đẩy:** `age`, khoá công khai trên VM (`BACKUP_AGE_RECIPIENT`), **khoá riêng sinh trên laptop và cất ngoài VM** (trình quản lý mật khẩu + USB). Mất khoá = mất khả năng đọc backup.
- [x] **B2.3 Đẩy bằng `aws s3 cp`** sau mỗi lần backup, kiểm tra kích thước; lỗi upload làm script thất bại và ghi log.
- [x] **B2.4 Cảnh báo lỗi:** `BACKUP_HEALTHCHECK_URL` (healthchecks.io gói free): ping khi thành công, ping `/fail` khi lỗi; không ping tự động trong 1 ngày cũng báo, bắt được trường hợp cron không chạy.
- [x] **B2.5 Backup `.env`:** hướng dẫn người dùng tự cất bản sao mã hoá của `.env` ở nơi riêng (trình quản lý mật khẩu), ghi ở `deploy/aws/README.md`; **không** tự động đẩy secret lên bucket.
- [x] **B2.6 Kiểm chứng:** chạy end-to-end (local dùng MinIO thay S3), tải bản về, giải mã bằng khoá riêng, `pg_restore --list` đọc được. Đã chạy 2026-11-28: upload + giải mã đạt, khoá sai bị từ chối, thiếu recipient/S3 chết đều thoát 1, ping healthcheck đúng. **Còn lại cho NGƯỜI LÀM:** lặp lại một lần với S3 thật sau khi tạo bucket (B2.1).

---

## Phiên B3 — Diễn tập khôi phục và runbook

- [x] **B3.1 `deploy/scripts/restore.sh`:** nhận đường dẫn/tên bản backup (tải + giải mã từ bucket nếu cần), tạo DB mới hoặc dùng `--target-db`, `pg_restore --clean --if-exists --no-owner`, giải nén `uploads/`. Có cờ xác nhận bắt buộc nếu đích là DB đang chạy.
- [x] **B3.2 Diễn tập 1 — local:** từ bản backup lấy ở B2, khôi phục vào stack mới hoàn toàn (máy sạch hoặc Compose project name khác); app lên, đăng nhập được, dữ liệu và tệp đính kèm còn nguyên. Đo thời gian thực tế so với RTO.
- [ ] **B3.3 Diễn tập 2 — mất VM:** (NGƯỜI LÀM) mô phỏng dựng VM mới theo `TnTask_Deploy_Plan.md` D3 + restore từ bucket; ghi các chỗ vướng.
- [x] **B3.4 Kiểm tra tương thích Flyway:** restore dump cũ rồi chạy app bản mới: Flyway `validate-on-migrate` có chấp nhận lịch sử migration không; ghi cách xử khi lệch.
- [x] **B3.5 Runbook `docs/RUNBOOK.md`:** các tình huống: (1) lỡ xoá dữ liệu → restore từ bản nào; (2) VM chết → dựng lại; (3) deploy hỏng → rollback image (CD) + khi nào cần restore DB; (4) mất khoá giải mã. Mỗi tình huống có lệnh cụ thể đã được chạy thử.
- [x] **B3.6 Nối vào CD (nếu giai đoạn CI/CD đã xong):** xác nhận `deploy.sh` gọi `backup.sh --tag pre-deploy` và **dừng deploy nếu backup thất bại**.
- [x] **B3.7 Cập nhật `docs/SRS.md` mục 4 (sao lưu):** thay câu "tận dụng backup của Railway" bằng quy trình thật (dump hằng đêm + offsite mã hoá + đã diễn tập), và thêm dòng tóm tắt vào `CLAUDE.md` gốc.

**Review focus:** restore thật sự đã chạy (không chỉ viết script); khoá giải mã không nằm trên VM; backup lỗi không im lặng.

---

## Ghi chú rủi ro

- Postgres chạy container với volume: `docker compose down -v` **xoá dữ liệu**. Ghi cảnh báo này trong runbook; CD không bao giờ dùng `-v`.
- Dump khi app đang ghi vẫn nhất quán (`pg_dump` dùng snapshot), không cần dừng app.
- Dung lượng đĩa VM nhỏ: kiểm tra `df -h` định kỳ, xoay vòng phải thực sự chạy.
