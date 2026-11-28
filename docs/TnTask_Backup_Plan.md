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
| B2 | Lưu ngoài VM (offsite) + mã hoá | B1 | ☐ |
| B3 | Diễn tập khôi phục + runbook + nối vào CD | B2, (CI/CD C3 nếu đã có) | ☐ |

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

## Phiên B2 — Lưu ngoài VM

Backup chỉ nằm trên VM thì mất VM là mất cả hai. Chọn một đích miễn phí (xác minh hạn mức hiện hành; hỏi người dùng đầu phiên):

- **Cloudflare R2** (khoảng 10GB free, tương thích S3, thường không tính phí egress) qua `rclone`. **Mặc định.**
- Google Drive qua `rclone` (dễ có sẵn tài khoản, quản lý token phức tạp hơn).
- Một repo/bucket riêng tư khác (không khuyến nghị dùng Git cho dump lớn).

- [ ] **B2.1 NGƯỜI LÀM:** tạo bucket/đích và khoá API quyền tối thiểu (chỉ ghi + liệt kê, hạn chế xoá nếu có thể).
- [ ] **B2.2 Mã hoá trước khi đẩy:** `age` hoặc `gpg` với khoá công khai; khoá riêng giữ **ngoài VM** (người dùng tự cất, ghi rõ trong runbook). Mất khoá = mất khả năng đọc backup.
- [ ] **B2.3 Đẩy bằng `rclone copy`** sau mỗi lần backup; chính sách vòng đời trên bucket (ví dụ giữ 30 ngày). Lỗi upload phải làm script thất bại và để lại cảnh báo trong log.
- [ ] **B2.4 Cảnh báo lỗi (tùy chọn nhưng nên có):** gửi thông báo khi backup hoặc upload thất bại (healthchecks.io gói free hoặc Discord/Telegram webhook): backup im lặng hỏng là lỗi hay gặp nhất.
- [ ] **B2.5 Backup `.env`:** hướng dẫn người dùng tự cất bản sao mã hoá của `.env` ở nơi riêng (trình quản lý mật khẩu), ghi vào runbook; **không** tự động đẩy secret lên bucket chung.
- [ ] **B2.6 Kiểm chứng:** chạy end-to-end, tải bản về máy khác, giải mã được.

---

## Phiên B3 — Diễn tập khôi phục và runbook

- [ ] **B3.1 `deploy/scripts/restore.sh`:** nhận đường dẫn/tên bản backup (tải + giải mã từ bucket nếu cần), tạo DB mới hoặc dùng `--target-db`, `pg_restore --clean --if-exists --no-owner`, giải nén `uploads/`. Có cờ xác nhận bắt buộc nếu đích là DB đang chạy.
- [ ] **B3.2 Diễn tập 1 — local:** từ bản backup lấy ở B2, khôi phục vào stack mới hoàn toàn (máy sạch hoặc Compose project name khác); app lên, đăng nhập được, dữ liệu và tệp đính kèm còn nguyên. Đo thời gian thực tế so với RTO.
- [ ] **B3.3 Diễn tập 2 — mất VM:** (NGƯỜI LÀM) mô phỏng dựng VM mới theo `TnTask_Deploy_Plan.md` D3 + restore từ bucket; ghi các chỗ vướng.
- [ ] **B3.4 Kiểm tra tương thích Flyway:** restore dump cũ rồi chạy app bản mới: Flyway `validate-on-migrate` có chấp nhận lịch sử migration không; ghi cách xử khi lệch.
- [ ] **B3.5 Runbook `docs/RUNBOOK.md`:** các tình huống: (1) lỡ xoá dữ liệu → restore từ bản nào; (2) VM chết → dựng lại; (3) deploy hỏng → rollback image (CD) + khi nào cần restore DB; (4) mất khoá giải mã. Mỗi tình huống có lệnh cụ thể đã được chạy thử.
- [ ] **B3.6 Nối vào CD (nếu giai đoạn CI/CD đã xong):** xác nhận `deploy.sh` gọi `backup.sh --tag pre-deploy` và **dừng deploy nếu backup thất bại**.
- [ ] **B3.7 Cập nhật `docs/SRS.md` mục 4 (sao lưu):** thay câu "tận dụng backup của Railway" bằng quy trình thật (dump hằng đêm + offsite mã hoá + đã diễn tập), và thêm dòng tóm tắt vào `CLAUDE.md` gốc.

**Review focus:** restore thật sự đã chạy (không chỉ viết script); khoá giải mã không nằm trên VM; backup lỗi không im lặng.

---

## Ghi chú rủi ro

- Postgres chạy container với volume: `docker compose down -v` **xoá dữ liệu**. Ghi cảnh báo này trong runbook; CD không bao giờ dùng `-v`.
- Dump khi app đang ghi vẫn nhất quán (`pg_dump` dùng snapshot), không cần dừng app.
- Dung lượng đĩa VM nhỏ: kiểm tra `df -h` định kỳ, xoay vòng phải thực sự chạy.
