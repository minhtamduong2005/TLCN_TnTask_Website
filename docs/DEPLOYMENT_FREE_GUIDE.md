# Hướng dẫn triển khai TnTask trên AWS EC2 (bản đã cập nhật theo thực tế)

> Bản cũ của file này là bản nháp trước khi triển khai và có nhiều chỗ sai (xem mục 5). Nội dung dưới đây khớp với hệ thống đang chạy tại `https://tntask.duckdns.org`. Các lệnh chi tiết nằm ở `docs/DEPLOY_RUNBOOK.md`; tài nguyên AWS đã tạo nằm ở `docs/AWS_RESOURCES.md`. Quá trình làm theo 3 giai đoạn: `TnTask_Deploy_Plan.md` → `TnTask_CICD_Plan.md` → `TnTask_Backup_Plan.md`.

## 1. Kiến trúc thực tế

Một máy ảo EC2 (Ubuntu 24.04, t3.small 2GB RAM, ổ gp3 30GB, vùng `ap-southeast-1`) chạy Docker Compose (`docker-compose.prod.yml`):

```
Internet --HTTPS--> Caddy (80/443, Let's Encrypt tự động)
                      └─> Nginx (SPA + reverse proxy, cùng một origin)
                            ├─ /api, /api/v1/ws  ──> Backend (Spring Boot, :8080)
                            └─ /uploads          ──> Backend
                    Backend ──> PostgreSQL, Redis (chỉ trong mạng Docker, không mở cổng)
```

- Frontend và Backend cùng một origin, nên không cần CORS riêng, không bị mixed-content, WebSocket dùng `wss://<domain>/api/v1/ws`. Không dùng S3/CloudFront và không cần sửa code frontend.
- Image Backend và Frontend được build trên laptop (hoặc CI), đẩy lên GHCR; máy ảo chỉ `pull`. **Không build trên máy ảo nhỏ** vì Maven dễ hết RAM.
- Tên miền: DuckDNS (miễn phí). Postgres và Redis không publish cổng ra ngoài. Secret chỉ nằm trong `~/tntask/.env` trên máy ảo (`chmod 600`), không commit.

## 2. Chi phí và credit

Tài khoản AWS mới dùng credit có hạn (không còn "12 tháng miễn phí cố định"). Máy chạy 24/7 khoảng 25–27 USD/tháng; credit còn ~195 USD (tính đến 2026-11-17) và hết hạn khoảng tháng 7/2027. Không bật máy thừa: khi không dùng thì **Stop** instance (vẫn tốn EBS + Elastic IP khoảng 7 USD/tháng). Sau bảo vệ làm theo thứ tự dọn dẹp trong `AWS_RESOURCES.md`.

## 3. Tóm tắt các bước

1. Tạo EC2, security group (22 từ IP của bạn, 80 và 443 từ Internet), Elastic IP, swap 2GB, Docker + Compose plugin (đã làm, xem `AWS_RESOURCES.md`).
2. Trỏ DuckDNS về Elastic IP.
3. Build và đẩy image lên GHCR (đặt package Public hoặc `docker login` trên máy ảo).
4. Trên máy ảo: copy `docker-compose.prod.yml` và `deploy/`, tạo `.env` từ `.env.example` (`JWT_SECRET` và `POSTGRES_PASSWORD` sinh bằng `openssl rand -hex`), đặt `DOMAIN` và `FRONTEND_URL=https://<domain>`.
5. `docker compose -f docker-compose.prod.yml pull && docker compose -f docker-compose.prod.yml up -d`.
6. Kiểm tra: `curl https://<domain>/api/v1/actuator/health` trả `{"status":"UP"}`.

Cập nhật bản mới: đổi `IMAGE_TAG` trong `.env`, chạy lại `pull` + `up -d` (không cần `down`, tránh gián đoạn).

## 4. Các key tùy chọn

Để trống thì hệ thống dùng nhánh dự phòng: không có `GEMINI_API_KEY` thì AI trích xuất theo luật từ khóa; không có `JAAS_APP_ID` thì phòng họp dùng `meet.jit.si` công khai; không có `SPRING_MAIL_USERNAME` thì link đặt lại mật khẩu in ra log backend; không có `CLOUDINARY_*` thì tệp lưu ở volume `uploads`. Đăng nhập Google cần `GOOGLE_CLIENT_ID` và phải thêm `https://<domain>` vào Authorized JavaScript origins trong Google Cloud Console.

## 5. Những chỗ sai của bản nháp cũ (đã bỏ)

- Biến `JWT_SECRET_KEY` sai, đúng là `JWT_SECRET`; thiếu `FRONTEND_URL`, `DOMAIN` và nhiều biến khác.
- `docker compose up -d --build` trên máy ảo: bản nháp giả định compose đã có service backend và build trên máy, nhưng t2.micro 1GB sẽ hết RAM; nay build ở nơi khác rồi pull.
- `docker compose down` trước `up` gây gián đoạn không cần thiết.
- Mở cổng 8080 và SSH từ mọi nơi: nay chỉ mở 22 từ IP của bạn, 80/443 từ Internet.
- Mật khẩu và JWT ví dụ trong file cũ không được dùng thật.
- Phương án S3 + CloudFront làm CORS và WebSocket phức tạp hơn; kiến trúc hiện tại dùng Nginx cùng origin.
- "12 tháng miễn phí" của AWS không còn đúng với tài khoản mới (xem mục 2).
