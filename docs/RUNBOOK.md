# Runbook sự cố & khôi phục TnTask

Triển khai thường ngày: `docs/DEPLOY_RUNBOOK.md`. Backup: `deploy/scripts/backup.sh` (B1/B2), thiết lập S3/age: `deploy/aws/README.md`. Khôi phục: `deploy/scripts/restore.sh`. Mục tiêu: RPO ≤ 24h, RTO ≤ 30 phút.

Mọi lệnh chạy trong `~/tntask` trên VM, trừ khi ghi khác. Viết tắt: `DC="docker compose -f docker-compose.prod.yml --env-file .env"`.

> **CẢNH BÁO:** `docker compose down -v` **xoá volume** (mất DB). Không bao giờ dùng `-v` trên VM. CD cũng không dùng.

## Đã diễn tập (2026-11-28, local, image `d2test`)

| Kiểm thử | Kết quả |
|---|---|
| backup → stack mới hoàn toàn (project khác, DB trống) → `restore.sh --live --yes-overwrite-live` + `--uploads` | Đăng nhập được, số dòng khớp nguồn (6 user, 7 task), tệp uploads còn. Restore ~2s, tổng từ stack trống đến backend healthy ~35s (DB nhỏ; RTO thực tế do dựng VM + kéo image) |
| Thiếu cờ bảo vệ khi đích là DB đang chạy | `restore.sh` từ chối, thoát 1 |
| Dump cũ thiếu migration V9, chạy app mới | Flyway tự áp V9, app healthy |
| Dump có checksum migration lệch | App **không khởi động** (xem mục 5) |
| backup khi postgres chưa chạy | thoát 1 (deploy.sh sẽ dừng, thoát 3) |

Diễn tập trên VM thật (2026-11-28, EC2, S3 thật): `backup.sh --tag manual` → `restore.sh db-manual-<ts>.dump.age --s3 --identity <khoá>` vào DB mới. Tải S3, giải mã age và `pg_restore` đều đạt (restore 0s với DB nhỏ), số dòng khớp DB đang chạy (7 user, 11 task, 4 project). Khoá riêng xoá khỏi VM sau khi xong.

Chưa diễn tập: restore `uploads` từ S3 và mất VM thật (B3.3, NGƯỜI LÀM). Lưu ý khi chạy: thay `<ts>` bằng tên thật, không gõ nguyên.

## 1. Lỡ xoá/sửa nhầm dữ liệu

Chọn bản **trước** thời điểm lỗi gần nhất: bản local `ls -lt backups/db-*` hoặc trên S3 `aws s3 ls s3://$BUCKET/tntask/`. Bản `pre-deploy` nằm ngay trước mỗi lần deploy.

Khôi phục vào **DB mới** để xem/đối chiếu trước, không đụng DB đang chạy:
```
deploy/scripts/restore.sh backups/db-daily-<ts>.dump
# in tên DB mới tntask_restore_<ts> và số dòng các bảng chính
```
Lấy lại đúng dữ liệu cần (ví dụ `pg_dump -t task` từ DB mới rồi nạp vào DB chạy) hoặc nếu chấp nhận mất mọi thay đổi sau bản backup thì đè hẳn:
```
deploy/scripts/backup.sh --tag before-restore       # giữ lại hiện trạng phòng khi cần
deploy/scripts/restore.sh backups/db-daily-<ts>.dump --live --yes-overwrite-live \
   [--uploads backups/uploads-daily-<ts>.tar.gz --uploads-volume tntask_uploads]
$DC up -d backend
```
`--live` tự dừng backend rồi tạo lại DB. Bản chỉ có trên S3: thêm `--s3 --identity <khoá riêng>` và dùng tên `db-daily-<ts>.dump.age` (xem mục 4 về khoá).

## 2. VM chết, dựng lại từ đầu

1. Dựng VM mới theo `docs/TnTask_Deploy_Plan.md` (D1–D3) và `docs/DEPLOY_RUNBOOK.md` bước C–D. Cài `age`, AWS CLI v2, gắn role `tntask-ec2-role` (`deploy/aws/README.md` mục 3). Nếu đổi IP: cập nhật DuckDNS và Elastic IP.
2. Dựng `.env` từ bản sao mã hoá cất ở trình quản lý mật khẩu (`age -d -i tntask-backup.key env.age > .env; chmod 600 .env`). **`JWT_SECRET` và `POSTGRES_PASSWORD` nên giữ nguyên** (đổi JWT_SECRET thì mọi người phải đăng nhập lại).
3. Chỉ bật DB: `$DC up -d postgres redis`.
4. Chép khoá riêng lên VM **tạm thời**: `scp -i <pem> tntask-backup.key ubuntu@<ip>:/tmp/`
5. Khôi phục bản mới nhất từ S3 (xem tên: `aws s3 ls s3://$BUCKET/tntask/ | sort | tail`):
   ```
   deploy/scripts/restore.sh db-daily-<ts>.dump.age --s3 --identity /tmp/tntask-backup.key --live --yes-overwrite-live
   ```
   Với uploads (nếu có), `restore.sh` chỉ nhận tệp `.tar.gz` đã giải nén: `aws s3 cp s3://$BUCKET/tntask/uploads-daily-<ts>.tar.gz.age /tmp/ && age -d -i /tmp/tntask-backup.key -o /tmp/uploads.tar.gz /tmp/uploads-daily-<ts>.tar.gz.age`, rồi thêm `--uploads /tmp/uploads.tar.gz --uploads-volume tntask_uploads` vào lệnh DB ở trên.
6. **Xoá khoá riêng khỏi VM:** `shred -u /tmp/tntask-backup.key` (và các bản giải mã trong `/tmp`).
7. `$DC up -d` rồi smoke test (DEPLOY_RUNBOOK bước E). Chạy lại `deploy/scripts/backup.sh --tag manual` và cài lại cron (`deploy/cron/tntask-backup`).

## 3. Deploy hỏng

- CD tự `rollback.sh` về `.last_good_tag` khi smoke test lỗi. Chạy tay: workflow `deploy.yml` với `image_tag` cũ, hoặc trên VM `deploy/scripts/rollback.sh`.
- Rollback chỉ đổi image, **không hoàn tác schema**. Cần restore DB chỉ khi migration của bản lỗi đã làm hỏng/mất dữ liệu: lấy bản `pre-deploy` ngay trước lần deploy đó và làm theo mục 1 (`--live`), sau đó rollback image về bản trước. Migration phải tương thích ngược một phiên bản (xem CLAUDE.md).
- `deploy.sh` chạy `backup.sh --tag pre-deploy` trước và **dừng deploy (thoát 3) nếu backup lỗi**: sửa nguyên nhân (đĩa đầy, S3, postgres) rồi deploy lại.

## 4. Mất khoá giải mã age

- Còn khoá ở trình quản lý mật khẩu/USB: dùng bình thường.
- **Mất cả hai: các bản trên S3 không đọc được, không có cách phục hồi.** Còn lại là bản **không mã hoá** trên VM (`backups/db-*.dump`, giữ 7 ngày + 4 tuần) nếu VM còn sống. Khi đó ngay lập tức:
  1. `age-keygen -o tntask-backup.key` mới, cất ở 2 nơi (quản lý mật khẩu + USB).
  2. Đổi `BACKUP_AGE_RECIPIENT` trong `.env` VM sang khoá công khai mới.
  3. Chạy `deploy/scripts/backup.sh --tag manual` để có bản mã hoá bằng khoá mới.
- Khoá cũ không đọc được bản mới và ngược lại: bản cũ chỉ đọc được bằng khoá cũ.

## 5. App không khởi động sau restore (Flyway)

Xem log: `$DC logs backend | grep -A4 FlywayValidateException`.

- **Dump cũ hơn bản app** (thiếu migration mới): bình thường, Flyway tự áp migration còn thiếu khi khởi động (đã thử V9).
- **Checksum lệch** (`Migration checksum mismatch for migration version N`): xảy ra khi sửa một migration đã áp dụng. App từ chối chạy. Cách xử: nếu thay đổi chỉ là format/comment và schema đúng, sửa `flyway_schema_history.checksum` bằng giá trị "Resolved locally" trong log (`UPDATE flyway_schema_history SET checksum=<số> WHERE version='N'`); không thì khôi phục bản app tương ứng với dump. Không sửa migration cũ nữa, hãy thêm migration mới.
- **Dump mới hơn app** (có migration mà app không biết): app cũ từ chối chạy hoặc bỏ qua; deploy lại đúng image mới hơn.
- Hibernate `ddl-auto=validate`: nếu báo thiếu cột/bảng thì schema và image không khớp, xử như trên.

## Kiểm tra định kỳ

- Backup còn chạy: `ls -lt backups/db-daily-* | head -1` (tuổi < 26h); healthchecks.io báo nếu quá hạn.
- Đĩa: `df -h /` (script từ chối chạy nếu < 500MB trống).
- Ít nhất mỗi quý: diễn tập mục 1 vào DB mới (`restore.sh <dump>` không cờ, xoá DB thử sau đó).
