# Kế hoạch hoàn thiện Chương 7 (mục 7.2 và 7.4)

Mục tiêu: tick `[x]` 7.2 và 7.4 trong `docs/CHECKLIST_BAO_CAO.md`, có minh chứng trong `docs/minh-chung/7.2` và `docs/minh-chung/7.4`. Làm theo phiên, `/clear` giữa các phiên. Phiên nào cần thao tác trên GitHub/AWS thì **người dùng làm phần "Người dùng"**, Claude làm phần "Claude".

Lý do cần người dùng: repo private (API không đọc được khi chưa đăng nhập), máy không có `gh`; AWS console/CLI Claude không có quyền.

## Phiên Q7-A: Số liệu CI/CD (mục 7.2)

Ba chỉ tiêu: (1) tỷ lệ build thành công >= 90%, (2) >= 10 lần triển khai tự động trải đều theo tiến độ, (3) commit -> staging <= 15 phút.

**Người dùng**
1. Cài `gh` (`winget install GitHub.cli`), `gh auth login`.
2. Chạy, lưu vào `docs/minh-chung/7.2/`:
   - `gh run list --workflow ci.yml --limit 300 --json databaseId,conclusion,createdAt,updatedAt,headSha,event,headBranch > ci-runs.json`
   - `gh run list --workflow release.yml --limit 100 --json ... > release-runs.json`
   - `gh run list --workflow deploy.yml --limit 100 --json ... > deploy-runs.json`
3. Chụp ảnh trang Actions (danh sách run, có cột thời gian) vào `docs/minh-chung/7.2/anh/`.

**Claude**
1. Viết `docs/minh-chung/7.2/do_actions.py` (đọc 3 file JSON, `python -I`): tỷ lệ thành công của `ci.yml` (loại run bị huỷ, ghi rõ cách tính), số lần deploy thành công theo tuần (để chứng minh "trải đều"), thời gian từ `createdAt` của release đến `updatedAt` của deploy (commit -> production; ghi rõ TnTask chỉ có một môi trường, "staging" = production).
2. Xuất `ket-qua.json` + `00-thong-tin-do.txt` như các mục `5.1`, `6`.
3. Nếu thiếu: <10 lần deploy hoặc tỷ lệ < 90%, báo trung thực con số thật, không làm đẹp. Cách bù hợp lệ: chạy thêm `workflow_dispatch` của `deploy.yml` (deploy lại tag hiện tại, vô hại) cho đủ 10, nhưng báo cáo ghi đó là lần chạy tay.
4. Sửa dòng 7.2 trong checklist bằng số liệu thật; cập nhật dòng "số lần triển khai ở 7.2" ở mục khớp số liệu (dòng cuối checklist).

## Phiên Q7-B: Giám sát và cảnh báo (mục 7.4, đóng lỗi #97)

Hiện có: Docker healthcheck, `actuator/health`, smoke test trong `deploy.yml`, healthchecks.io cho backup. Chưa có: cảnh báo khi site sập, CloudWatch alarm, AWS Budget.

**Người dùng (AWS console, theo `docs/AWS_RESOURCES.md`, gắn tag `Project=tntask`)**
1. SNS topic `tntask-alerts`, đăng ký email, bấm xác nhận trong thư.
2. CloudWatch alarm trên instance: `StatusCheckFailed` >= 1 (2 chu kỳ 5 phút) -> SNS; `CPUUtilization` > 80% trong 15 phút -> SNS.
3. AWS Budget: ngân sách tháng (ví dụ 20 USD), cảnh báo 80% thực tế và 100% dự báo -> email.
4. Uptime check ngoài (UptimeRobot hoặc healthchecks.io, miễn phí) gọi `https://tntask.duckdns.org/api/v1/actuator/health` mỗi 5 phút, báo email khi lỗi.
5. Kiểm chứng: tạm `docker stop` backend ~6 phút, chờ email "DOWN" của uptime check, rồi `docker start`. Chụp ảnh email, ảnh trang alarm/Budget/monitor vào `docs/minh-chung/7.4/anh/`.
6. Thử reboot VM xác nhận 5 container tự lên (phần còn lại của #97).

**Claude**
1. Viết mục "Giám sát" vào `docs/DEPLOY_RUNBOOK.md` (nguồn log: `docker compose logs`, health check ở đâu, ai nhận cảnh báo, cách tắt cảnh báo giả) và bổ sung `docs/AWS_RESOURCES.md` (tên SNS, alarm, budget để dọn sau bảo vệ).
2. Xoá dòng #97 khỏi `docs/KNOWN_BUGS.md` (theo quy ước đầu file đó) khi 1-6 xong; chưa xong phần nào thì sửa nội dung cho đúng phần còn lại.
3. Viết `docs/minh-chung/7.4/00-mo-ta.md`: bảng "nguồn tín hiệu -> ngưỡng -> kênh báo -> ảnh minh chứng".
4. Tick 7.4 trong checklist.

## Phiên Q7-C: Đưa vào báo cáo

1. Viết phần 7.2 và 7.4 vào `Chuong7_BaoCao.docx` (làm trên bản sao `*_xem-thu`), dùng số liệu thật từ Q7-A và bảng từ Q7-B.
2. Đối chiếu số liệu chéo ở dòng cuối checklist.
3. Chạy `bash scripts/check-doc-refs.sh` trước khi commit.

## Thứ tự và phụ thuộc

Q7-A và Q7-B độc lập, làm song song được. Q7-C chờ cả hai. Việc tốn thời gian nhất: Q7-B bước 5 (chờ cảnh báo) và Q7-A nếu phải bù đủ 10 lần deploy.
