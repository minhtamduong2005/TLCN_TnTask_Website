# Giải thích Deploy và CI/CD của TnTask

Tài liệu này kể lại toàn bộ đường đi của mã nguồn từ laptop tới site `https://tntask.duckdns.org`. Mỗi bước gồm hai phần: **Làm gì** (đã làm gì, ở file nào) và **Tại sao** (lý do chọn cách đó, cách khác bị loại vì sao).

Chi tiết từng phiên làm việc: `TnTask_Deploy_Plan.md` (D1–D4), `TnTask_CICD_Plan.md` (C1–C3). Lệnh chạy tay: `DEPLOY_RUNBOOK.md`. Tài nguyên AWS: `AWS_RESOURCES.md`.

---

## 1. Bức tranh tổng thể

**Luồng phát hành** (từ commit tới site):

```
feat/* ──► develop ──► main ──push──► GitHub Actions: release.yml
                                        │
                                        ├─ 1. ci.yml: test backend, build frontend, i18n, docker build
                                        ├─ 2. build 2 image, đẩy lên GHCR (tag = sha 7 ký tự + latest)
                                        └─ 3. deploy.yml: SSH vào VM
                                               ├─ đồng bộ docker-compose.prod.yml + deploy/
                                               ├─ deploy.sh <tag>: pull image, up -d, chờ backend healthy
                                               ├─ smoke test qua URL công khai
                                               └─ lỗi ở bước nào → rollback.sh về tag trước
```

**Luồng một request** (khi site đang chạy, trên một VM EC2 t3.small):

```
Trình duyệt ──HTTPS──► Caddy (:443, tự lấy chứng chỉ Let's Encrypt)
                         └──► Nginx (SPA tĩnh + reverse proxy)
                                ├─ /            → file build React
                                ├─ /api/, /uploads/ → backend:8080
                                └─ /api/v1/ws   → backend:8080 (WebSocket)
                                                   └──► Postgres, Redis (mạng nội bộ)
```

Chỉ Caddy mở cổng ra Internet (80/443). Nginx, backend, Postgres, Redis chỉ nói chuyện với nhau trong mạng nội bộ của Docker Compose.

---

## 2. Giai đoạn Deploy (D1–D4): chạy được bằng tay trước đã

**Tại sao làm Deploy trước CI/CD:** không thể tự động hoá một việc chưa từng chạy tay thành công. Nếu viết CI/CD ngay, khi lỗi sẽ không biết lỗi do pipeline hay do bản thân cách triển khai.

### D1. Đóng gói ứng dụng thành image

**Làm gì**
- `tntask-backend/Dockerfile` dạng multi-stage. Stage 1 dùng Maven build ra file jar (cache thư mục `~/.m2`). Stage 2 chỉ chứa JRE và file jar, chạy bằng user `app` thay vì root. Tham số JVM đọc từ biến `JAVA_OPTS`.
- `tntask-frontend/Dockerfile`: stage 1 dùng Node build React (`npm ci && npm run build`), stage 2 là `nginx:alpine` chứa thư mục `dist/` cùng file `deploy/nginx/nginx.conf`.
- Thêm Spring Boot Actuator, chỉ mở endpoint `/api/v1/actuator/health`.
- `deploy/nginx/nginx.conf`: SPA fallback (`try_files … /index.html`), proxy `/api/` và `/uploads/`, nâng cấp WebSocket cho `/api/v1/ws`, `client_max_body_size 30m`, cache 1 năm cho `/assets/`, không cache `index.html`.

**Tại sao**
- *Multi-stage:* image chạy không mang theo Maven, Node hay mã nguồn, nên nhẹ hơn và ít lỗ hổng hơn.
- *User không phải root:* nếu ứng dụng bị chiếm quyền thì kẻ tấn công không có quyền root trong container.
- *Health endpoint:* là tín hiệu duy nhất để Docker, `deploy.sh` và smoke test biết backend "đã sẵn sàng thật" chứ không chỉ "process đang chạy". Chỉ mở `health` để không lộ `env` hay `beans`. Đã kiểm: `/actuator/env` trả 401.
- *Frontend không nhúng sẵn URL API:* frontend gọi đường dẫn tương đối `/api/v1`, nên cùng một image chạy được ở mọi domain.
- *SPA fallback:* nếu thiếu, bấm F5 ở `/projects/abc` sẽ ra 404 vì không có file nào tên như vậy.
- *WebSocket cần cấu hình riêng:* Nginx mặc định không chuyển tiếp header `Upgrade`, nên Kanban và chat realtime sẽ không kết nối được.
- *Cache:* tên file trong `/assets/` có kèm hash nên cache lâu được. `index.html` thì không cache, để người dùng luôn nhận bản mới sau mỗi lần deploy.
- *30m:* khớp với `max-request-size` của Spring. Nếu Nginx đặt nhỏ hơn thì upload sẽ bị chặn trước khi tới backend.

### D2. Compose production và siết cấu hình

**Làm gì**
- `docker-compose.prod.yml` gồm 5 service: `caddy`, `nginx`, `backend`, `postgres`, `redis`. Mọi service có `restart: unless-stopped`. Backend, Postgres, Redis có healthcheck, và service khởi động sau đợi service trước *healthy* (`depends_on: condition: service_healthy`).
- Volume giữ dữ liệu giữa các lần tạo lại container: `postgres_data`, `redis_data`, `uploads`, `caddy_data`.
- Image lấy theo biến `${IMAGE_BACKEND}:${IMAGE_TAG}`.
- `.env.example` ở gốc repo liệt kê đủ biến. Biến bắt buộc dùng cú pháp `${VAR:?...}`.
- CORS và origin của WebSocket đổi từ `*` sang đọc `FRONTEND_URL` / `CORS_ALLOWED_ORIGINS`. Thêm `server.forward-headers-strategy=framework`.
- Giới hạn RAM theo VM 2GB: backend 896m (JVM dùng 60% số đó, SerialGC), Postgres 384m, Redis 128m, Nginx và Caddy 64m mỗi cái.

**Tại sao**
- *Chỉ publish cổng của Caddy:* Postgres và Redis không bao giờ lộ ra Internet.
- *Healthcheck và `depends_on`:* backend chạy Flyway ngay khi khởi động. Nếu Postgres chưa sẵn sàng thì backend sẽ chết.
- *Volume:* khi deploy, container bị xoá và tạo lại. Dữ liệu và file upload nằm ngoài container mới không bị mất.
- *`IMAGE_TAG` là biến:* để deploy hay rollback chỉ cần đổi **một dòng** trong `.env`. Đây là nền tảng cho CD ở giai đoạn sau.
- *`:?` cho biến bắt buộc:* thiếu `JWT_SECRET` hay mật khẩu DB thì Compose báo lỗi ngay, không khởi động với giá trị rỗng.
- *Bỏ `*` trong CORS:* `*` đi kèm `allowCredentials(true)` cho phép mọi website gọi API bằng phiên đăng nhập của người dùng. Đã kiểm: Origin lạ bị trả 403.
- *`forward-headers-strategy`:* phía sau proxy, Spring cần đọc `X-Forwarded-Proto` thì mới biết request gốc là HTTPS.
- *Giới hạn RAM:* trên VM 2GB, nếu một container ăn hết RAM thì Linux có thể diệt nhầm Postgres. Giới hạn từng container khiến sự cố chỉ ảnh hưởng đúng container gây ra nó.

### D3. Dựng VM và deploy thủ công lần đầu

**Làm gì**
- EC2 t3.small (Ubuntu 24.04, ổ 30GB mã hoá) ở Singapore, gắn Elastic IP `13.213.102.2`, domain `tntask.duckdns.org`. Security group mở 22, 80, 443.
- Cài Docker. Image **build trên laptop**, đẩy lên GHCR, VM chỉ `pull`.
- Thêm Caddy đứng trước Nginx để có HTTPS tự động.
- Tạo `~/tntask/.env` trên VM: `JWT_SECRET` và mật khẩu DB sinh ngẫu nhiên, `chmod 600`.

**Tại sao**
- *Không build trên VM:* build Maven trên máy 2GB RAM dễ bị hết bộ nhớ (OOM) và làm site đang chạy chậm theo. Build ở nơi khác rồi đẩy image lên cũng là cách CI sẽ làm sau này.
- *Caddy thay vì certbot:* Caddy tự xin và tự gia hạn chứng chỉ Let's Encrypt, không cần cron, cấu hình chỉ 3 dòng.
- *Elastic IP và DuckDNS:* IP không đổi khi VM khởi động lại, và DuckDNS cho tên miền miễn phí đủ để có HTTPS.
- *Secret chỉ nằm trong `.env` trên VM:* không bao giờ commit lên repo.

### D4. Nghiệm thu và tài liệu

**Làm gì:** kiểm trên site thật bằng `curl` và SSH: HTTPS hợp lệ, HTTP chuyển 308 sang HTTPS, F5 ở route con trả 200, health `UP`, WebSocket với Origin đúng trả 101 và Origin lạ trả 403, theo dõi RAM bằng `docker stats` (khoảng 1GB trên 1.9GB). Sửa SRS, guide triển khai và `CLAUDE.md` cho khớp kiến trúc thật.

**Tại sao:** "container đang chạy" chưa có nghĩa là "người dùng dùng được". Mỗi dòng nghiệm thu kiểm một chỗ dễ hỏng mà lỗi không tự lộ ra: chứng chỉ, SPA fallback, WebSocket, CORS. Những mục cần trình duyệt hoặc key bên ngoài (Gemini, Google login, SMTP) chưa nghiệm thu được, đã ghi vào `KNOWN_BUGS.md`.

---

## 3. Giai đoạn CI/CD (C1–C3): tự động hoá những gì đã chạy tay

### C1. CI: chặn bản lỗi trước khi phát hành (`.github/workflows/ci.yml`)

**Làm gì:** ba job chạy song song.
- `backend`: Java 21 Temurin, cache Maven, `mvn -B test`. Khi lỗi thì upload báo cáo surefire.
- `frontend`: Node 20, `npm ci`, `npm run build` (gồm `tsc`), `npm run check:i18n`.
- `docker`: build cả hai Dockerfile nhưng không push, dùng cache của GitHub Actions.

**Tại sao**
- *Ba job song song:* nhanh hơn, và khi đỏ thì nhìn là biết hỏng phần nào.
- *`npm run build`:* dự án không có ESLint hay test runner cho frontend, nên đây là lần kiểm tra kiểu (type check) duy nhất.
- *`check:i18n`:* bắt lỗi thiếu key vi/en hoặc chữ tiếng Việt viết cứng trong giao diện. Đây là quy ước bắt buộc của dự án.
- *Build Docker:* Dockerfile hỏng (thiếu file, sai đường dẫn) sẽ lộ ra ngay ở CI, không đợi tới lúc deploy.
- *Hiện chỉ chạy khi push `main`* (do `release.yml` gọi lại), chưa chạy cho từng PR. Đây là lựa chọn để tiết kiệm phút chạy Actions. Đã thử đẩy một test lỗi cố ý: job báo đỏ đúng.

### C2. Build và đẩy image (`.github/workflows/release.yml`)

**Làm gì:** push vào `main` thì gọi `ci.yml` (job `test`). CI xanh mới chạy job `push-images`: đăng nhập GHCR bằng `GITHUB_TOKEN`, build hai image, gắn tag **sha 7 ký tự** và `latest`, rồi đẩy lên `ghcr.io/minhtamduong2005/tntask-backend|frontend`. Hai package để Public.

**Tại sao**
- *`ci.yml` được gọi lại qua `workflow_call`:* không lặp code, và không có cách nào đẩy image mà bỏ qua test.
- *Tag theo sha:* mỗi image ứng với đúng một commit, nên rollback hay truy vết lỗi đều chỉ đích danh được. `latest` chỉ để tiện tay, deploy không bao giờ dùng `latest`.
- *`GITHUB_TOKEN`:* token tự sinh cho mỗi lần chạy và hết hạn sau đó, không phải tạo hay lưu PAT lâu dài.
- *Package Public:* VM pull không cần đăng nhập, nên trên VM không phải lưu token nào. Image không chứa secret (secret nằm trong `.env` trên VM), nên để public không lộ gì.

### C3. CD: deploy, smoke test, rollback (`.github/workflows/deploy.yml`, `deploy/scripts/`)

**Làm gì**, theo đúng thứ tự trong `deploy.yml`:

| Bước | Làm gì | Tại sao |
|---|---|---|
| Kiểm tra tag và biến | Tag phải khớp `^[A-Za-z0-9._-]+$`; `DEPLOY_DOMAIN` phải có | Tag được ghép vào lệnh chạy trên VM, nên phải chặn ký tự lạ để không bị chèn lệnh. Thiếu domain thì smoke test vô nghĩa. |
| Cấu hình SSH | Ghi key từ secret ra file `600`; `known_hosts` lấy từ secret; `StrictHostKeyChecking yes` | Xác minh đúng là VM của mình. Nếu bỏ kiểm tra host key, kẻ giả mạo server có thể nhận được lệnh deploy. |
| Đồng bộ file | `scp` file compose và `tar` thư mục `deploy/` lên `~/tntask` | Cấu hình trên VM luôn khớp với commit đang deploy, không phải sửa tay trên VM. |
| Deploy | `deploy.sh <tag>` | Xem bên dưới. |
| Smoke test | `curl --fail` health (phải chứa `"UP"`) **và** trang chủ, qua URL HTTPS công khai, thử 12 lần, mỗi lần cách 10 giây | Kiểm từ góc nhìn người dùng: qua DNS, Caddy, Nginx rồi mới tới backend. Backend healthy bên trong nhưng proxy hỏng vẫn phải bị coi là lỗi. Thử lại nhiều lần vì Caddy và JVM cần vài giây để ổn định. |
| Rollback | Chạy khi bước Deploy **hoặc** Smoke test lỗi: `rollback.sh` | Khôi phục tự động, không cần người thức canh. Job vẫn báo đỏ để mình biết đã có sự cố. |

`deploy.sh` (chạy trên VM):
1. Lưu tag đang chạy vào `.last_good_tag`. Chỉ ghi khi tag cũ khác tag mới, để chạy lại cùng một tag không ghi đè mất bản tốt trước đó.
2. Gọi `backup.sh` nếu có. Nếu backup lỗi thì **dừng deploy**. Hiện script này chưa có nên bước này bỏ qua kèm cảnh báo, sẽ có ở giai đoạn Backup (B1).
3. Sửa `IMAGE_TAG` trong `.env`, chạy `docker compose pull backend nginx`, rồi `up -d`. **Không chạy `down`.**
4. Chờ backend `healthy`, tối đa 180 giây. Quá hạn thì in 50 dòng log cuối của backend và trả mã lỗi.

`rollback.sh`: đọc `.last_good_tag`, đặt lại `IMAGE_TAG`, chạy `pull` và `up -d`, rồi chờ healthy.

**Tại sao thiết kế như vậy**
- *Rollback chỉ đổi image:* vì image bất biến và có tag theo sha, rollback chỉ là "chạy lại bản cũ", nhanh và chắc chắn.
- *`up -d` thay vì `down`:* Compose chỉ tạo lại container có image thay đổi. Postgres, Redis, Caddy vẫn chạy, nên deploy thành công gần như không gián đoạn. Đã đo: health luôn `UP` trong suốt lần deploy.
- *`concurrency: deploy-production`, không huỷ run đang chạy:* hai lần deploy chồng nhau sẽ làm hỏng `.env` và `.last_good_tag`. Run sau phải xếp hàng chờ.
- *`workflow_dispatch` với `image_tag`:* có nút rollback hoặc triển khai lại bất kỳ tag nào trên GHCR ngay trong giao diện GitHub, không cần SSH.
- *Migration phải tương thích ngược một phiên bản:* rollback không hoàn tác Flyway. Nếu bản mới xoá hay đổi tên cột, bản cũ chạy lại trên schema mới sẽ lỗi. Migration phá huỷ phải backup trước và tách thành hai lần phát hành. Quy tắc này đã ghi trong `CLAUDE.md`.

**Secrets** (Environment `production` trên GitHub):

| Tên | Nội dung | Tại sao để ở Environment |
|---|---|---|
| `DEPLOY_HOST` / `DEPLOY_USER` | `13.213.102.2` / `ubuntu` | Gom mọi thông tin production vào một chỗ. Có thể bật Required reviewers để duyệt tay trước khi deploy. |
| `DEPLOY_SSH_KEY` | Private key `tntask-ci` | Key **riêng** cho CI. Lộ thì chỉ cần xoá một dòng trong `authorized_keys`, key cá nhân không bị ảnh hưởng. |
| `DEPLOY_KNOWN_HOSTS` | `13.213.102.2 ssh-ed25519 AAAA…` | Dùng cho kiểm tra host key nghiêm ngặt (xem bảng các bước ở trên). |
| `DEPLOY_DOMAIN` (variable) | `tntask.duckdns.org` | Không phải bí mật. Dùng cho smoke test. |

Trên VM, key CI được thêm với tiền tố `restrict` (không cho port forwarding, agent forwarding hay PTY), chỉ đủ quyền chạy lệnh và chép file.

---

## 4. Những gì học được khi chạy thật

Mỗi lỗi dưới đây chỉ lộ ra khi chạy trên GitHub và VM thật. Cú pháp YAML đúng không có nghĩa là chạy đúng.

| Triệu chứng | Nguyên nhân | Sửa |
|---|---|---|
| (Phòng trước) Báo thiếu secret khi `release.yml` gọi `deploy.yml` | `workflow_call.secrets` khai báo `required: true`, nhưng secret nằm ở Environment, không phải ở repo | Bỏ khối khai báo. Job có `environment: production` nên tự đọc được secret. |
| `Connection timed out` ở cổng 22 | Security group chỉ cho "My IP". Runner GitHub mỗi lần chạy có một IP khác. IP nhà cũng đổi theo wifi. | Mở 22 cho `0.0.0.0/0`. SSH chỉ nhận key nên bot dò mật khẩu không vào được. Phương án chặt hơn để sau: workflow mở tạm IP của runner, hoặc dùng AWS SSM. |
| `Host key verification failed` | Secret `known_hosts` sai định dạng. `ssh-keyscan` trên Windows không hỗ trợ kiểu trao đổi khoá (KEX) của server nên không in ra key. | Lấy key thẳng từ `/etc/ssh/ssh_host_ed25519_key.pub` trên VM, thêm IP vào đầu dòng. |
| Key CI có trong `authorized_keys` mà vẫn bị từ chối | Pipe từ PowerShell (`Get-Content … \| ssh`) chèn ký tự ẩn vào dòng key | Viết lại dòng key trực tiếp trên VM bằng `echo`. |
| Lệnh `ssh '… --format "{{…}}"'` không ra gì | PowerShell 5.1 làm mất dấu nháy kép khi truyền tham số cho chương trình ngoài | Tránh nháy kép bên trong lệnh, ví dụ dùng `docker images \| grep tntask`. |

**Kiểm chứng đã làm (2026-11-26):**
1. Push `main` (`40bf7ef`): CI chạy, image lên GHCR sau khoảng 80 giây, Deploy xanh, smoke test đạt, site không gián đoạn.
2. Deploy tay với `image_tag=khongtontai`: pull lỗi, bước Rollback tự chạy về `40bf7ef`, job đỏ đúng như mong muốn.
3. Rollback tay về một tag cũ rồi triển khai lại `40bf7ef`: đạt.

---

## 5. Thao tác hằng ngày

| Muốn | Làm |
|---|---|
| Phát hành bản mới | Merge vào `main`, push. Mọi thứ còn lại tự chạy. Xem kết quả ở tab Actions, run "Release". |
| Quay về bản cũ | Actions → **Deploy** → Run workflow → nhập `image_tag` (sha 7 ký tự có trên GHCR) |
| Xem bản đang chạy | `ssh … 'grep IMAGE_TAG ~/tntask/.env; docker ps'` |
| Deploy đỏ | Mở log của bước bị đỏ. Bước Rollback đã chạy thì site đang ở bản cũ. Sửa lỗi rồi push lại. |
| Đổi migration CSDL | Bảo đảm bản trước vẫn chạy được trên schema mới. Nếu phá huỷ (drop, rename) thì backup tay trước và tách làm hai lần phát hành. |

## 6. Giới hạn hiện tại

- Chưa bật branch protection (C1.5). CI chưa chạy cho PR, chỉ chạy khi push `main`.
- Chưa thử kịch bản "image lên được nhưng health fail". Mới thử kịch bản "pull lỗi".
- Chưa có backup tự động. `deploy.sh` đã có chỗ gọi sẵn, chờ giai đoạn Backup (B1–B3).
- Một VM duy nhất: VM chết thì site chết. Với quy mô đồ án thì chấp nhận được. Cách khôi phục sẽ có trong runbook ở B3.
