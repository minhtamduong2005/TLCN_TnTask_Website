# TnTask Deploy Plan (Giai đoạn 1/3)

> Thứ tự 3 giai đoạn: **Deploy (file này) → CI/CD (`TnTask_CICD_Plan.md`) → Backup (`TnTask_Backup_Plan.md`)**. Lý do: không tự động hóa được thứ chưa chạy tay thành công; backup chỉ có giá trị khi đã có dữ liệu thật.

**Goal:** Đưa TnTask lên Internet (HTTPS, WebSocket ổn định) để bảo vệ đồ án, theo SRS 2.4.2, 2.5 ("truy cập được qua Internet khi bảo vệ"). Chi phí 0đ.

**Kiến trúc chốt:** một VM Linux chạy Docker Compose gồm `nginx` (HTTPS, serve frontend build, reverse proxy `/api` + `/uploads`), `backend`, `postgres`, `redis`. Một origin duy nhất → không cần CORS, không dính mixed-content. Frontend gọi `baseURL: '/api/v1'` và WebSocket `wss://<host>/api/v1/ws` (tương đối theo host), nên Nginx cùng origin là khớp sẵn, **không cần sửa code frontend**.

**Nhà cung cấp VM:** xem mục "Quyết định cần chốt ở D3". `docs/DEPLOYMENT_FREE_GUIDE.md` (AWS EC2) là bản nháp có sẵn, đã biết các chỗ sai (xem "Sửa guide cũ" cuối file).

## Global Constraints

- Comment code, thông báo lỗi, commit message bằng tiếng Việt. Không thêm Co-Authored-By vào commit/PR (xem memory).
- Secret chỉ ở biến môi trường / `.env` trên VM, **không commit** (SRS NFR-SEC-05). Chỉ commit `.env.example`.
- Schema đổi phải có Flyway migration; phiên này không đổi schema.
- Postgres và Redis **không publish port ra Internet** trong compose prod.
- Mỗi phiên: nhánh `chore/deploy-<tên>` từ `bonus/cleanupprj`, `mvn test` + `npm run build` qua trước khi commit.

## Trạng thái phiên

| Phiên | Việc | Làm sau | Trạng thái |
|---|---|---|---|
| D1 | Đóng gói: Dockerfile backend + frontend, Nginx, actuator health | — | ✅ 2026-11-17 |
| D2 | `docker-compose.prod.yml`, `.env.example`, siết cấu hình (CORS, JVM, volume) | D1 | ✅ 2026-11-17 |
| D3 | Dựng VM + deploy thủ công lần đầu (có bước người làm tay) | D2 | ✅ 2026-11-17 |
| D4 | Nghiệm thu (WebSocket, AI, Jitsi, Google login...) + cập nhật tài liệu/SRS | D3 | 🟡 2026-11-17: tài liệu xong, nghiệm thu bằng curl/SSH xong, còn các mục trình duyệt (xem Kết quả D4) |

## Cách làm mỗi phiên

Người dùng gõ `làm phiên D<n>` sau `/clear`. Claude: (1) đọc file này + `CLAUDE.md` gốc + file được liệt kê trong phiên; (2) tạo nhánh; (3) làm từng task, **kiểm chứng bằng lệnh chạy thật** (`docker build`, `docker compose up`, `curl`) trước khi nói xong; (4) đóng phiên: đánh ✅ + ngày ở bảng, ghi lỗi phát sinh vào `docs/KNOWN_BUGS.md`, gộp 1 commit. Bước nào cần thao tác trên cloud console/VM mà Claude không làm được thì ghi rõ "NGƯỜI LÀM" và dừng chờ.

---

## Phiên D1 — Đóng gói

**Hiện trạng đã kiểm tra:** repo chưa có Dockerfile nào, chưa có `.github/`; `pom.xml` chưa có `spring-boot-starter-actuator`; `docker-compose.yml` chỉ có postgres + redis.

**Files:** tạo `tntask-backend/Dockerfile`, `tntask-backend/.dockerignore`, `tntask-frontend/Dockerfile`, `tntask-frontend/.dockerignore`, `deploy/nginx/nginx.conf`; sửa `tntask-backend/pom.xml`, `SecurityConfig.java`, `application.yml`.

- [x] **D1.1 Backend Dockerfile (multi-stage).** Stage build: `maven:3-eclipse-temurin-21`, `mvn -B -DskipTests package`, cache `~/.m2` bằng `--mount=type=cache`. Stage run: `eclipse-temurin:21-jre`, user không root, `ENTRYPOINT` đọc `JAVA_OPTS`. `.dockerignore` loại `target/`, `uploads/`, `.env`.
- [x] **D1.2 Health endpoint.** Thêm `spring-boot-starter-actuator`; chỉ expose `health` (`management.endpoints.web.exposure.include=health`, `show-details=never`); `management` dùng `context-path` sẵn có nên đường dẫn là `/api/v1/actuator/health`. Thêm `/actuator/health` vào `permitAll` trong `SecurityConfig`. Test: unit test không cần DB, kiểm tra bằng `curl` khi chạy compose ở D2.
- [x] **D1.3 Frontend Dockerfile.** Stage build `node:20-alpine` (`npm ci && npm run build`), stage run `nginx:alpine` copy `dist/`. Không bake URL API vì frontend dùng đường dẫn tương đối.
- [x] **D1.4 `deploy/nginx/nginx.conf`.** `location /` → SPA fallback (`try_files $uri /index.html`); `location /api/` → `proxy_pass http://backend:8080` kèm header `Host`, `X-Forwarded-For/Proto`; `location /api/v1/ws` → thêm `Upgrade`/`Connection "upgrade"`, `proxy_http_version 1.1`, `proxy_read_timeout 3600s` (WebSocket); `location /uploads/` → proxy backend (đường dẫn thật xem `WebMvcConfig`); `client_max_body_size 30m` (khớp `max-request-size` 30MB); cache dài cho `/assets/`, không cache `index.html`.
- [x] **D1.5 Kiểm chứng.** `docker build` cả hai image thành công; `docker run` backend thấy health UP khi nối được DB (chạy cùng `docker-compose.yml` hiện có). Ghi dung lượng image.

**Kết quả D1 (2026-11-17):** `mvn test` 473 test pass. Image backend 596MB, frontend 95MB. Chạy thật trên DB trống `tntask_d1`: Flyway OK, `/api/v1/actuator/health` = UP (trực tiếp và qua Nginx), `/actuator/env` bị chặn 401, F5 route SPA = 200, `/api/v1/ws-raw` qua Nginx trả 101 Upgrade, user `app` ghi được `/app/uploads`.
**Lệch so với kế hoạch (cho D2):** (1) Nginx đặt ở `deploy/nginx/nginx.conf` nhưng được copy vào image frontend (`conf.d/default.conf`); image frontend build với **context = gốc repo**: `docker build -f tntask-frontend/Dockerfile .` (ignore ở `tntask-frontend/Dockerfile.dockerignore`). Vì vậy trong compose prod, service `nginx` chính là image frontend, nối tới host tên `backend:8080`; muốn HTTPS ở D3 thì thêm `listen 443`/chứng chỉ hoặc proxy phía trước. (2) Image backend cài thêm `curl` để dùng cho `healthcheck`. (3) Tắt `management.health.mail` để health không phụ thuộc SMTP.

**Review focus:** Nginx cho WebSocket (thiếu `Upgrade` là lỗi hay gặp nhất), user không root ghi được `uploads/`.

---

## Phiên D2 — Compose production + siết cấu hình

**Files:** tạo `docker-compose.prod.yml`, `.env.example` (gốc repo, mỗi biến một dòng chú thích), sửa `SecurityConfig.java`, `WebSocketConfig.java`; cập nhật `docker-compose.yml` nếu cần.

- [x] **D2.1 `docker-compose.prod.yml`.** 4 service: `nginx` (publish 80/443), `backend`, `postgres`, `redis`. `postgres`/`redis`/`backend` chỉ `expose` trong network nội bộ. `restart: unless-stopped`; `healthcheck` cho backend (curl health) và `depends_on: condition: service_healthy`. Volume: `postgres_data`, `redis_data`, `uploads` (mount vào thư mục `app.upload.dir`). Image backend/frontend lấy từ biến `${IMAGE_TAG}` (để CD ở giai đoạn 2 chỉ cần đổi tag).
- [x] **D2.2 `.env.example`.** Liệt kê đủ biến thật sự có trong `application.yml`: `SPRING_DATASOURCE_URL/USERNAME/PASSWORD`, `SPRING_REDIS_HOST/PORT`, `JWT_SECRET` (**tên đúng là `JWT_SECRET`, không phải `JWT_SECRET_KEY`**), `FRONTEND_URL`, `GEMINI_API_KEY`, `GOOGLE_CLIENT_ID`, `CLOUDINARY_*`, `JAAS_*`, `SPRING_MAIL_*`, `MAIL_FROM`. Ghi chú: để trống mail → link reset in ra log; để trống `JAAS_APP_ID` → dùng `meet.jit.si` công khai.
- [x] **D2.3 CORS/WebSocket origin.** Hiện `SecurityConfig` và `WebSocketConfig` đều `allowedOriginPatterns("*")` kèm `allowCredentials(true)`. Đổi thành đọc từ cấu hình (`app.frontend.url` đã có) với mặc định an toàn; dev (`localhost:3000`) vẫn chạy. Test đơn vị cho bean CORS.
- [x] **D2.4 JVM theo RAM VM.** `JAVA_OPTS=-XX:MaxRAMPercentage=60 -XX:+UseSerialGC` (VM ≤ 1GB RAM) và `mem_limit` cho từng container. Ghi cách chỉnh khi VM lớn hơn.
- [x] **D2.5 Kiểm chứng toàn bộ trên máy local:** `docker compose -f docker-compose.prod.yml up --build`, mở `http://localhost`, đăng nhập, mở Kanban ở 2 tab thấy realtime (WebSocket qua Nginx), upload tệp, `curl /api/v1/actuator/health`. Flyway chạy trên DB trống thành công.

**Kết quả D2 (2026-11-17):** `mvn test` 475 pass (thêm `CorsConfigTest`). Chạy thật `docker compose -p tntaskd2 ... up --build` với port 8081: 4 container healthy, Flyway chạy trên DB trống, `/api/v1/actuator/health` = UP qua Nginx, F5 route SPA = 200, origin lạ bị chặn (REST 403, WebSocket 403), origin đúng WebSocket 101, tệp ghi vào volume `uploads` còn sau `--force-recreate backend` và truy cập được qua `/uploads/`, backend thấy `mem_limit` 896MB, thiếu `JWT_SECRET`/`POSTGRES_PASSWORD`/`FRONTEND_URL` thì compose báo lỗi. Chưa thử đăng nhập + Kanban 2 tab bằng trình duyệt (để D4).
**Lệch/ghi chú cho D3:** (1) Thêm `app.cors.allowed-origins` (`CORS_ALLOWED_ORIGINS`, mặc định = `FRONTEND_URL`); **khi bật HTTPS phải đặt `FRONTEND_URL=https://<domain>`**, nếu không REST/WebSocket từ site bị 403. (2) Thêm `server.forward-headers-strategy=framework` để Spring hiểu `X-Forwarded-Proto` sau Nginx. (3) Compose dùng `IMAGE_BACKEND`/`IMAGE_FRONTEND`/`IMAGE_TAG` (mặc định build local); service `nginx` = image frontend, cổng 443 đã publish nhưng Nginx chưa `listen 443` (làm ở D3.4). (4) Giới hạn RAM cho VM t3.small 2GB: backend 896m, postgres 384m, redis 128m, nginx 64m. (5) Postgres dùng user `tntask` (không phải `postgres`) theo `.env`.

**Review focus:** không còn secret thật trong file commit; `uploads` volume không bị mất khi recreate container.

---

## Phiên D3 — Dựng VM và deploy thủ công

Phiên này **một nửa là thao tác tay của người dùng**; Claude soạn lệnh chính xác và kiểm kết quả người dùng dán lại.

> **Đã chốt (2026-11-17):** dùng **AWS EC2** (còn ~195 USD credit). Máy EC2 đã được dựng và cấu hình xong ngày 2026-11-17 (xem **`docs/AWS_RESOURCES.md`**: Docker, swap, fail2ban đã có). Còn thiếu phần hạ tầng: tên miền + HTTPS, S3 bucket backup, EBS snapshot, cảnh báo CloudWatch. D3 bên dưới chỉ còn phần chạy ứng dụng, và mục "Nhà cung cấp VM" bên dưới chỉ để tham khảo phương án dự phòng.

### Quyết định cần chốt ở D3 (hỏi người dùng đầu phiên)

1. **Nhà cung cấp VM.** Mặc định chọn (a):
   - (a) **AWS EC2** theo guide cũ — nhưng chính sách free tier của AWS đã đổi với tài khoản mới (credit có hạn thay cho 12 tháng cố định, theo hiểu biết của tôi). **Kiểm tra lại trang AWS Free Tier và dùng Budget Alert trước khi tạo.**
   - (b) **Oracle Cloud Always Free** (VM ARM tới 24GB RAM, không hết hạn) — dư RAM cho JVM, nhưng đăng ký có thể khó và đôi khi hết capacity.
   - (c) Máy cá nhân + Cloudflare Tunnel làm phương án dự phòng, không phải chính.
   Chính sách đổi thường xuyên, **xác minh trên trang chính thức trước khi chọn**.
2. **Tên miền + HTTPS.** Chọn một: DuckDNS (miễn phí) + Caddy/Certbot, hoặc Cloudflare Tunnel (HTTPS miễn phí, không cần mở cổng). Vercel không còn cần thiết vì frontend đã nằm sau Nginx.
3. **Dữ liệu seed.** `V3__sample_seed_data.sql` nạp dữ liệu demo (kèm tài khoản mẫu) vào mọi DB Flyway tạo. Quyết định: giữ nguyên cho demo, hay gỡ tài khoản mẫu/đổi mật khẩu sau khi deploy.

### Tasks

- [x] **D3.1 NGƯỜI LÀM:** tạo VM (khuyến nghị ≥ 25GB đĩa), mở cổng 22/80/443, tải key SSH.
- [x] **D3.2** Cài Docker + Compose plugin; nếu RAM ≤ 1GB thì tạo swap 4GB (lệnh có trong guide cũ). **Không build image trên VM nhỏ** (Maven build dễ OOM): build trên laptop, đẩy lên **GHCR** (`docker login ghcr.io`, `docker push`), VM chỉ `pull`.
- [x] **D3.3** Trên VM: clone repo (hoặc chỉ copy `docker-compose.prod.yml`, `deploy/`, `.env`), tạo `.env` thật từ `.env.example` (JWT_SECRET sinh mới bằng `openssl rand -hex 32`, mật khẩu DB mạnh), `docker compose -f docker-compose.prod.yml up -d`.
- [x] **D3.4** Cấu hình HTTPS theo lựa chọn ở trên; cập nhật `FRONTEND_URL` và danh sách origin được phép.
- [x] **D3.5** Chạy smoke test thủ công: health, đăng nhập, tạo project, WebSocket. Ghi lại các lệnh đã chạy vào `docs/` (làm đầu vào cho CD ở giai đoạn 2).

**Kết quả D3 (2026-11-17):** chốt DuckDNS + Caddy, giữ nguyên seed demo. Site: `https://tntask.duckdns.org` (EC2 `13.213.102.2`). Image `939e805` build trên laptop, đẩy GHCR `minhtamduong2005/tntask-{backend,frontend}` (Public). 5 container lên, backend healthy sau ~33s (Flyway chạy trên DB trống), `https://tntask.duckdns.org/api/v1/actuator/health` = UP, chứng chỉ Let's Encrypt do Caddy tự lấy. Các lệnh đã chạy: xem `docs/DEPLOY_RUNBOOK.md`.
**Lệch so với kế hoạch:** thêm service `caddy` (HTTPS) đứng trước `nginx`, nginx không publish cổng; sửa `nginx.conf` giữ `X-Forwarded-Proto` từ Caddy. Chưa làm: smoke test bằng trình duyệt (đăng nhập, tạo project, Kanban 2 tab), chuyển sang D4. Các key tùy chọn (Gemini, Google, Cloudinary, JaaS, mail) chưa điền trong `.env` trên VM.

---

## Phiên D4 — Nghiệm thu và tài liệu

- [ ] **D4.1 Checklist nghiệm thu** (ghi kết quả từng dòng vào cuối file này):
  - HTTPS hợp lệ; F5 ở route con của SPA không 404.
  - Kanban realtime giữa 2 trình duyệt; mất mạng rồi có lại → tự nối lại.
  - Chat, thông báo realtime, upload tệp (Cloudinary hoặc `uploads/`), tệp còn sau khi restart container.
  - AI: tạo suggestion từ chat (có `GEMINI_API_KEY`) và nhánh fallback khi bỏ key.
  - Meeting: tạo phòng, vào phòng (JaaS hoặc `meet.jit.si`).
  - Google login: thêm origin HTTPS của site vào Google Cloud Console (Authorized JavaScript origins).
  - Email reset mật khẩu (nếu cấu hình SMTP).
  - Restart VM → mọi container tự lên (`restart: unless-stopped`).
  - RAM/CPU khi 5–10 người dùng đồng thời không OOM (`docker stats`).
- [x] **D4.2 Cập nhật tài liệu:** sửa `docs/DEPLOYMENT_FREE_GUIDE.md` theo thực tế (xem dưới); sửa `docs/SRS.md` mục 2.4.2/2.4.4/2.5/2.7 cho khớp kiến trúc thật (Nginx + Compose trên VM, không còn Railway/Vercel làm bắt buộc); thêm mục "Triển khai" ngắn vào `CLAUDE.md` gốc kèm trỏ tới 3 file plan.
- [x] **D4.3** Ghi các việc còn lại vào `KNOWN_BUGS.md` / danh sách việc.

## Sửa guide cũ (`DEPLOYMENT_FREE_GUIDE.md`) — các chỗ đã biết là sai

- Biến `JWT_SECRET_KEY` sai, phải là `JWT_SECRET`; thiếu `FRONTEND_URL` và nhiều biến khác.
- `docker compose up -d --build` giả định có service `backend` trong compose và Dockerfile; thực tế **chưa có** (D1/D2 tạo).
- Build image trên t2.micro 1GB sẽ OOM; đổi sang build ở nơi khác rồi pull.
- `docker compose down` trước `up` gây downtime; dùng `pull` + `up -d` là đủ.
- Chuyện "12 tháng miễn phí" của AWS cần xác minh lại theo chính sách hiện hành.
- Mật khẩu Postgres/JWT ví dụ trong guide không được dùng thật.
- Frontend lựa chọn A (S3+CloudFront) làm CORS/WebSocket phức tạp hơn; plan này dùng Nginx cùng origin.

## Kết quả D4 (2026-11-17)

**Đã kiểm bằng lệnh trên site thật `https://tntask.duckdns.org` (curl + SSH):**
- HTTPS hợp lệ (`ssl_verify_result=0`); `http://` chuyển 308 sang `https://`; F5 route con SPA (`/projects/abc`) = 200.
- `/api/v1/actuator/health` = `{"status":"UP"}`; `/api/v1/actuator/env` = 401 (không lộ).
- WebSocket `/api/v1/ws-raw` với Origin đúng = 101 Upgrade; Origin lạ (`https://evil.example`) = 403.
- Đăng nhập sai mật khẩu trả thông báo tiếng Việt đúng định dạng `BaseResponse` (API và DB hoạt động).
- Server: 5 container (caddy, nginx, backend, postgres, redis) lên, backend/postgres/redis healthy. `docker stats` lúc rảnh: backend 403MiB/896MiB, postgres 57MiB/384MiB, redis 8MiB/128MiB, caddy 15MiB, nginx 6MiB; RAM VM dùng 1023/1905MB, swap chưa dùng, đĩa 6.2/29GB, load 0.16.

**Chưa kiểm (cần trình duyệt hoặc thao tác của NGƯỜI LÀM; ghi lại ở `KNOWN_BUGS.md` #95–#97):**
- Đăng nhập thật, tạo project, Kanban realtime 2 tab, mất mạng rồi tự nối lại, chat/thông báo realtime, upload tệp rồi `restart` container (đã kiểm volume `uploads` ở D2 bằng curl).
- AI có key và nhánh fallback, Meeting (đang dùng `meet.jit.si`), Google login, email reset: `.env` trên VM chưa có các key này.
- Reboot VM xem container tự lên (chưa làm vì sẽ ngắt site; cần NGƯỜI LÀM đồng ý: `sudo reboot`, đợi ~1 phút, `docker ps`).
- Tải 5–10 người dùng đồng thời (`docker stats` khi có tải).

**Tài liệu đã sửa:** `docs/SRS.md` (2.4.2, 2.5.2, 2.6.2, NFR sao lưu), `docs/DEPLOYMENT_FREE_GUIDE.md` (viết lại theo thực tế), `CLAUDE.md` gốc (mục "Triển khai"). SRS không có mục 2.7 và 2.4.4 không nhắc Railway/Vercel nên giữ nguyên.
