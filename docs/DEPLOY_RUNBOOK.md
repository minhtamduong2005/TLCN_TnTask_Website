# Runbook deploy TnTask lên EC2 (D3)

Server: xem `docs/AWS_RESOURCES.md` (EC2 `tntask-server`, Elastic IP `13.213.102.2`, key `C:\Users\duong\.ssh\tntask-key.pem`, user `ubuntu`). Image đẩy lên GHCR của `minhtamduong2005`. **Không dán secret vào file này.**

Kiến trúc: Caddy (HTTPS, cổng 80/443) → nginx (SPA + proxy) → backend → postgres/redis. Xem `docker-compose.prod.yml`.

## Bước A. NGƯỜI LÀM: DuckDNS (một lần)
1. Vào https://www.duckdns.org, đăng nhập, tạo subdomain (ví dụ `tntask`), điền IP `13.213.102.2`, bấm update.
2. Kiểm tra: `nslookup tntask.duckdns.org` ra `13.213.102.2`.
3. `DOMAIN=tntask.duckdns.org`, `FRONTEND_URL=https://tntask.duckdns.org` (dùng ở bước D).

## Bước B. NGƯỜI LÀM: token GHCR (một lần)
GitHub → Settings → Developer settings → Personal access tokens (classic) → quyền `write:packages` (và `read:packages`). Lưu token, không commit.

## Bước C. Build và đẩy image (laptop, gốc repo)
```
export TAG=$(git rev-parse --short HEAD)
echo <TOKEN> | docker login ghcr.io -u minhtamduong2005 --password-stdin
docker build -t ghcr.io/minhtamduong2005/tntask-backend:$TAG tntask-backend
docker build -t ghcr.io/minhtamduong2005/tntask-frontend:$TAG -f tntask-frontend/Dockerfile .
docker push ghcr.io/minhtamduong2005/tntask-backend:$TAG
docker push ghcr.io/minhtamduong2005/tntask-frontend:$TAG
```
Sau đó trên GitHub → Packages → từng package → Package settings → đổi sang **Public** (để VM pull không cần đăng nhập), hoặc `docker login ghcr.io` trên VM bằng token `read:packages`.

## Bước D. Trên VM
Từ laptop copy file cần thiết:
```
scp -i ~/.ssh/tntask-key.pem docker-compose.prod.yml ubuntu@13.213.102.2:~/tntask/
scp -i ~/.ssh/tntask-key.pem -r deploy ubuntu@13.213.102.2:~/tntask/
```
SSH vào VM, tạo `~/tntask/.env` từ `.env.example` (copy nội dung rồi sửa):
- `IMAGE_BACKEND`, `IMAGE_FRONTEND` = `ghcr.io/minhtamduong2005/tntask-backend|frontend`, `IMAGE_TAG` = `$TAG`
- `DOMAIN`, `FRONTEND_URL=https://...`
- `POSTGRES_PASSWORD=$(openssl rand -hex 24)`, `JWT_SECRET=$(openssl rand -hex 32)`
- `GEMINI_API_KEY`, `GOOGLE_CLIENT_ID`, `CLOUDINARY_*`... nếu có (để trống thì dùng nhánh dự phòng)
Rồi: `chmod 600 .env && cd ~/tntask && docker compose -f docker-compose.prod.yml pull && docker compose -f docker-compose.prod.yml up -d`.

## Bước E. Smoke test
```
docker compose -f docker-compose.prod.yml ps
curl -s https://<DOMAIN>/api/v1/actuator/health
curl -sI https://<DOMAIN>/projects/x | head -1
```
Trình duyệt: đăng nhập, tạo project, mở Kanban 2 tab xem realtime.

## Cập nhật bản mới
Build/push tag mới (bước C), sửa `IMAGE_TAG` trong `.env`, chạy lại `pull` + `up -d`.

## Rate limit

Hai tầng (kế hoạch `docs/TnTask_RateLimit_Plan.md`):
- **Nginx, theo IP** (`deploy/nginx/nginx.conf`): xác thực 10 req/phút (burst 5), refresh 30 req/phút (burst 10), trần chung `/api/` 20 req/giây (burst 100); WebSocket, `/uploads/`, `/assets/` không bị giới hạn. Vượt thì `429` JSON kèm `Retry-After`. Xem log: `docker compose -f docker-compose.prod.yml logs nginx | grep "limiting requests"`.
- **Backend, Redis**: AI 10 lần/phút và upload 20 lần/phút theo user; đăng nhập sai 5 lần/15 phút theo email+IP; quên mật khẩu 3 lần/giờ theo email. Biến trong `.env` (mẫu ở `.env.example`): `RATE_LIMIT_ENABLED`, `RATE_LIMIT_AI_PER_MIN`, `RATE_LIMIT_UPLOAD_PER_MIN`, `RATE_LIMIT_LOGIN_MAX_FAILURES`, `RATE_LIMIT_LOGIN_WINDOW_MIN`, `RATE_LIMIT_FORGOT_PER_HOUR`.
- **Nới khi demo đông người** (cùng một IP, ví dụ wifi lớp): tăng `RATE_LIMIT_AI_PER_MIN`/`UPLOAD_PER_MIN` trong `.env` rồi `docker compose -f docker-compose.prod.yml up -d backend`. Tầng Nginx đổi `rate=` trong `nginx.conf` rồi `exec nginx nginx -s reload`.
- **Gỡ khoá một người dùng** (ví dụ gõ sai mật khẩu 5 lần): `docker compose -f docker-compose.prod.yml exec redis redis-cli --scan --pattern 'rl:login:*'` rồi `DEL` khoá đó (thêm `-a $SPRING_REDIS_PASSWORD` nếu Redis có mật khẩu). Redis chết thì tầng backend cho qua (fail-open), Nginx vẫn chặn theo IP.
- Kiểm: `bash scripts/ratelimit-smoke.sh https://tntask.duckdns.org`.

## Sự cố thường gặp
- Caddy không lấy được chứng chỉ: DNS chưa trỏ đúng, hoặc security group chưa mở 80/443. Xem `docker compose logs caddy`.
- REST/WebSocket 403: `FRONTEND_URL` chưa đúng `https://<DOMAIN>`.
- Backend OOM: xem `docker stats`, chỉnh `BACKEND_MEM_LIMIT`.
