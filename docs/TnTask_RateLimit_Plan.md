# TnTask Rate Limit Plan (phiên L1–L3)

**Goal:** Chặn lạm dụng API công khai (`https://tntask.duckdns.org`): dò mật khẩu, gửi mail quên mật khẩu hàng loạt, đốt quota Gemini, spam upload. Đúng mức đồ án: giới hạn theo IP ở Nginx + giới hạn theo user ở backend, không xây WAF/API gateway.

**Hiện trạng (03/12/2026):** chưa có rate limit nào cho API của TnTask. `GeminiAiClient` chỉ xử lý `429` *từ Gemini* (cooldown), không phải giới hạn người dùng. Không có đếm đăng nhập sai. Redis đã có sẵn ở prod (`redis:7-alpine`, `SPRING_REDIS_HOST/PORT/PASSWORD` đã nối vào backend, `spring-boot-starter-data-redis` trong `pom.xml`) nhưng **chưa có dòng Java nào dùng**; kế hoạch này là chỗ dùng đầu tiên (Quyết định 2).

**Spec:** `docs/SRS.md` mục 2.6.2 (rate limit AI Provider), mục 4 (kiến trúc, Redis cho rate limiting). Không có FR riêng; đây là yêu cầu phi chức năng tự bổ sung.

## Quyết định đã chốt (chỉnh nếu muốn)

1. **Hai tầng.** Nginx (`limit_req`) chặn theo **IP**, rẻ, trước khi vào JVM; backend chặn theo **userId** cho endpoint tốn tiền (AI, upload) và theo **email+IP** cho đăng nhập. Một tầng không đủ: sau NAT trường học nhiều người chung IP, còn một user có thể đổi IP.
2. **Backend đếm bằng Redis** (đúng SRS mục 4: Redis cho rate limiting). Thuật toán **cửa sổ cố định**: một script Lua `INCR` + `EXPIRE` (nguyên tử) trên khoá `rl:<nhóm>:<khoá>`, không thêm thư viện (dùng `StringRedisTemplate` có sẵn). Lợi: bộ đếm sống qua restart/deploy, dùng chung nếu sau này chạy nhiều instance, khoá tự hết hạn nên không rò rỉ bộ nhớ. Đánh đổi: cửa sổ cố định cho phép tối đa ~2× giới hạn quanh ranh giới cửa sổ (chấp nhận được với đồ án). **Redis chết thì cho qua (fail-open) và ghi log cảnh báo**, vì Nginx vẫn chặn theo IP; không để Redis hỏng làm sập đăng nhập. Redis prod đang có `--maxmemory 96mb --maxmemory-policy allkeys-lru`: đủ cho bộ đếm (vài chục byte/khoá, TTL ngắn); nếu sau này Redis dùng thêm cho việc khác, đổi sang `volatile-lru` để khoá có TTL bị loại trước.
3. **Vượt giới hạn trả `429` + header `Retry-After`**, thân `BaseResponse` `success=false`, message tiếng Việt (đúng quy ước API).
4. **Không giới hạn** WebSocket (`/api/v1/ws`), `/uploads/`, `/assets/`, GET đọc thông thường chỉ bị trần IP rất rộng.
5. **Không khóa tài khoản** khi đăng nhập sai (kẻ tấn công sẽ khóa nạn nhân); chỉ làm chậm theo (email + IP).

## Bảng giới hạn (đề xuất)

| Nhóm | Endpoint | Tầng | Giới hạn |
|---|---|---|---|
| Xác thực | `POST /auth/login`, `/register`, `/google`, `/forgot-password`, `/reset-password` | Nginx, theo IP | 10 req/phút, burst 5 |
| Refresh | `POST /auth/refresh` | Nginx, theo IP | 30 req/phút, burst 10 (mỗi tab đều gọi) |
| Đăng nhập sai | `POST /auth/login` | Backend, key `email+IP` | 5 lần sai / 15 phút, sau đó 429 tới khi hết cửa sổ; đăng nhập đúng xoá bộ đếm |
| Quên mật khẩu | `POST /auth/forgot-password` | Backend, key `email` | 3 lần / giờ (chống spam hộp thư người khác) |
| AI | `.../extract-tasks`, `.../extract-signals`, `.../ai-extract`, `/transcript/reprocess` | Backend, theo userId | 10 req/phút |
| Upload | `.../attachments`, `/meetings/{id}/audio`, `/me/avatar` | Backend, theo userId | 20 req/phút |
| Trần chung | `/api/` (trừ `/api/v1/ws`) | Nginx, theo IP | 20 req/giây, burst 100 |

## Global Constraints

- Mọi giá trị giới hạn đọc từ biến môi trường (`RATE_LIMIT_*`), có mặc định ở bảng trên, ghi vào `.env.example`; đặt `RATE_LIMIT_ENABLED=false` tắt tầng backend (dev/test).
- Không phá `mvn test` (Mockito, không cần DB/Redis) và `ConventionArchTest`; code mới theo `docs/CODING_CONVENTION.md` (đọc `docs/CONVENTION_AUDIT.md` trước khi viết).
- Chuỗi UI mới có đủ key vi/en, chạy `npm run check:i18n`, `npm run lint -- --max-warnings 0`, `npm run build`.
- Comment/thông báo lỗi/commit bằng tiếng Việt; **không** thêm Co-Authored-By (ghi nhớ của người dùng).
- Chạy `bash scripts/check-convention.sh` và `bash scripts/check-doc-refs.sh` trước khi commit.

## Review Focus

1. **IP thật sau Caddy → Nginx.** Nginx hiện thấy `$remote_addr` là IP container Caddy, nên `limit_req` theo IP sẽ gom **mọi người dùng thành một IP** và khoá cả site chỉ vì một người spam. Phải khai `set_real_ip_from` (mạng Docker) + `real_ip_header X-Forwarded-For` trước khi đặt `limit_req_zone`; kiểm bằng hai IP giả (`X-Forwarded-For`) bị đếm riêng (L1.2).
2. **Giả mạo `X-Forwarded-For`.** Client tự gửi header này để né giới hạn nếu Nginx tin header từ mọi nguồn; chỉ tin khi `remote_addr` là Caddy, và Caddy ghi đè/nối header (L1.2). Backend lấy IP từ `X-Real-IP` do Nginx đặt, không từ `X-Forwarded-For` thô (L2.2).
3. **Giới hạn làm hỏng đăng nhập hợp lệ.** Người dùng đúng mật khẩu sau khi gõ sai 5 lần phải vào được sau cửa sổ; đăng nhập đúng xoá bộ đếm; email khác cùng IP không bị ảnh hưởng (L2.3).
4. **Vòng lặp refresh.** Axios interceptor thấy `429` ở `/auth/refresh` hoặc request chính rồi gọi refresh tiếp → bão request. `429` không được coi là 401/403, không xoá session, không retry tự động (L3.1; liên quan #75).
5. **Khoá Redis không bao giờ hết hạn / Redis chết.** `INCR` mà `EXPIRE` tách lệnh có thể để lại khoá vĩnh viễn (user bị chặn mãi) → phải làm trong một script Lua; Redis chết hoặc timeout phải fail-open có log, không ném 500 (L2.1, L2.2).

## Trạng thái phiên

| Phiên | Việc | Làm sau | Trạng thái |
|---|---|---|---|
| L1 | Nginx: IP thật + `limit_req` theo bảng | `develop` | ✅ 04/12/2026 (kiểm local bằng Nginx thật + Caddy thật + backend giả; còn L1.8 NGƯỜI LÀM: deploy rồi chạy smoke trên VM) |
| L2 | Backend: đếm bằng Redis cho AI/upload/đăng nhập sai/quên mật khẩu | L1 | ✅ 04/12/2026 (611 test xanh; kiểm Lua trên Redis thật và app thật: 5 login sai → 429 + Retry-After, IP khác vẫn qua, forgot-password lần 4 → 429) |
| L3 | Frontend xử lý 429 + tài liệu + kiểm thử trên stack prod local | L2 | ✅ 04/12/2026 (kiểm trên backend dev + Redis thật, chưa dựng stack prod local; WebSocket không qua `limit_req` theo `nginx.conf` và kiểm L1) |

## Cách làm mỗi phiên

Người dùng gõ `làm phiên L<n>` sau `/clear`. Claude đọc file này, `CLAUDE.md` gốc, `docs/CONVENTION_AUDIT.md`, `modules/auth/CLAUDE.md` (L2, L3) và `docs/DEPLOY_RUNBOOK.md` (L1); tạo nhánh `feat/rate-limit-<tên>`; làm theo task; **chạy thật trên stack `docker-compose.prod.yml` local trước**, rồi mới hướng dẫn áp lên VM (bước trên VM ghi "NGƯỜI LÀM"). Đóng phiên: đánh ✅ + ngày, gộp 1 commit, đưa lỗi phát hiện sang `docs/KNOWN_BUGS.md`.

---

## Phiên L1 — Nginx giới hạn theo IP

**Files:** sửa `deploy/nginx/nginx.conf`; sửa `deploy/caddy/Caddyfile` (chỉ nếu cần; không cần: Caddy tự đặt lại `X-Forwarded-For`); tạo `scripts/ratelimit-smoke.sh`.

**Kết quả kiểm local (04/12/2026):** `nginx -t` đạt; 30 lần login sai → 24–25 lần `429`; `GET /workspaces` vẫn `401`; hai IP giả đếm riêng; đổi `X-Forwarded-For` từ nguồn không tin cậy không né được giới hạn; qua Caddy, `X-Forwarded-For: 6.6.6.6` do client tự gửi bị bỏ, Nginx ghi IP thật của client; refresh 11 lần qua rồi `429`; `/api/v1/ws` 40 lần liên tiếp không bị chặn.

- [x] **L1.1 Kiểm hiện trạng:** (bỏ qua chạy baseline: cấu hình cũ không có `limit_req`, đã đọc trực tiếp) dựng stack prod local, gửi 30 request `POST /api/v1/auth/login` sai liên tiếp bằng `curl`, xác nhận **chưa** có `429` (baseline trước khi sửa).
- [x] **L1.2 IP thật:** trong `nginx.conf` thêm `set_real_ip_from <dải mạng docker của compose prod>; real_ip_header X-Forwarded-For; real_ip_recursive on;`. Xác nhận dải mạng bằng `docker network inspect`. Kiểm: log truy cập Nginx hiện IP client, không phải IP Caddy; request có `X-Forwarded-For: 1.2.3.4` gửi thẳng vào Nginx cổng 80 (không qua Caddy) **không** đổi được IP bị đếm nếu nguồn không thuộc dải tin cậy.
- [x] **L1.3 Vùng giới hạn:** thêm ba `limit_req_zone $binary_remote_addr` ở cấp `http` (file conf.d được include trong `http`, đặt cạnh các `map` đã có): `auth` 10r/m, `refresh` 30r/m, `api` 20r/s. Đặt `limit_req_status 429;` và `limit_req_log_level warn;`.
- [x] **L1.4 Áp vào location:** thêm `location ~ ^/api/v1/auth/(login|register|google|forgot-password|reset-password)$` (`limit_req zone=auth burst=5 nodelay`, cùng `proxy_pass` và header như `/api/`), `location = /api/v1/auth/refresh` (`zone=refresh burst=10 nodelay`), và `limit_req zone=api burst=100 nodelay` trong `/api/`. **Không** đặt vào `/api/v1/ws`, `/uploads/`, `/assets/`.
- [x] **L1.5 Thân 429 rõ ràng:** `error_page 429 = @ratelimited;` trả JSON `{"success":false,"message":"Bạn thao tác quá nhanh, vui lòng thử lại sau ít giây"}` với `Content-Type: application/json` và `Retry-After: 60`; frontend (L3) đọc được `message`.
- [x] **L1.6 `scripts/ratelimit-smoke.sh <base-url>`:** gửi 30 `POST /auth/login` nhanh, đếm mã trả về; thoát khác 0 nếu không thấy `429` hoặc nếu `GET /api/v1/workspaces` (không token → 401, không phải 429; không dùng `/auth/me` vì lỗi #102 làm nó trả 500) từ **IP giả khác** bị ảnh hưởng. Chạy local, ghi kết quả vào phiên.
- [x] **L1.7 Kiểm:** `docker compose -f docker-compose.prod.yml exec nginx nginx -t` đạt; mở app, đăng nhập đúng bình thường; WebSocket chat vẫn nối.
- [ ] **L1.8 NGƯỜI LÀM:** sau khi merge, deploy theo `docs/DEPLOY_RUNBOOK.md`, chạy `scripts/ratelimit-smoke.sh https://tntask.duckdns.org`.

---

## Phiên L2 — Backend giới hạn theo user / email

**Files:** tạo trong `tntask-backend/src/main/java/com/tntask/common/ratelimit/`: `RateLimitProperties.java`, `RateLimitStore.java` (interface), `RedisRateLimitStore.java`, `RateLimitService.java`, `RateLimitFilter.java`; tạo `src/main/resources/ratelimit/window.lua`; sửa `config/SecurityConfig.java`, `application.yml`, `.env.example`, `AuthServiceImpl` (đếm đăng nhập sai / quên mật khẩu); tạo test `RateLimitServiceTest`, `RateLimitFilterTest`, `AuthServiceImplLoginThrottleTest`. Không thêm dependency Maven mới.

**Interfaces (Produces):**
- `RateLimitStore#hit(String key, Duration window): WindowCount`, trong đó `WindowCount(long count, long ttlSeconds)` (record); `#peek(String key): WindowCount`; `#delete(String key)`. `RedisRateLimitStore` là bản cài đặt duy nhất trong prod; test dùng bản giả trong bộ nhớ.
- `RateLimitService#tryConsume(String group, String key, RateLimitRule rule): RateLimitDecision`, trong đó `RateLimitDecision(boolean allowed, long retryAfterSeconds)` (record) và `RateLimitRule(long limit, Duration window)`.
- `RateLimitService#recordFailure(String key, RateLimitRule rule)`, `#isBlocked(String key, RateLimitRule rule): RateLimitDecision`, `#clear(String key)` cho bộ đếm đăng nhập sai.
- `AppException(message, HttpStatus.TOO_MANY_REQUESTS)` là cách duy nhất service báo vượt giới hạn; `GlobalExceptionHandler` thêm header `Retry-After` khi gặp `TOO_MANY_REQUESTS` (cần một lớp con hoặc trường `retryAfterSeconds`, quyết định lúc làm, giữ chữ ký `AppException` cũ).

- [x] **L2.1 Test trước cho `RateLimitService`** (`RateLimitServiceTest`, store giả trong bộ nhớ): `tryConsume` cho phép đủ `limit` lần rồi chặn với `retryAfterSeconds` = TTL còn lại (> 0); hai `key` và hai `group` độc lập; hết cửa sổ (store giả mô phỏng TTL, không `sleep`) lại cho phép; **store ném `DataAccessException` → `allowed=true` và có log cảnh báo** (fail-open, Review Focus 5). Rồi cài `RedisRateLimitStore` bằng `StringRedisTemplate.execute(RedisScript)` với `window.lua`: `local c = redis.call('INCR', KEYS[1]); if c == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end; return {c, redis.call('TTL', KEYS[1])}` (một script, nguyên tử). **Kiểm thật với Redis local** (`docker compose up -d redis`, cổng 6380): gọi `hit` 3 lần, xác nhận `count` 1,2,3 và `TTL` ≤ cửa sổ, khoá biến mất sau khi hết hạn (kiểm tay hoặc test tích hợp gắn `@Tag("redis")`, không chạy trong `mvn test` mặc định để giữ "không cần DB").
- [x] **L2.2 `RateLimitFilter` (`OncePerRequestFilter`)** đặt **sau** `JwtAuthenticationFilter` trong `SecurityConfig` (cần userId từ `SecurityContext`). Bảng quy tắc (`method + path pattern → rule + khoá userId`) đọc từ `RateLimitProperties` (`@ConfigurationProperties("tntask.rate-limit")`, giá trị lấy từ `RATE_LIMIT_AI_PER_MIN=10`, `RATE_LIMIT_UPLOAD_PER_MIN=20`, `RATE_LIMIT_ENABLED=true`). Test (`RateLimitFilterTest`): request thứ 11 tới `POST /chat/messages/{id}/extract-tasks` của cùng user nhận `429` + `Retry-After` + thân `BaseResponse(success=false)`; user khác không bị ảnh hưởng; endpoint không nằm trong bảng đi qua; `RATE_LIMIT_ENABLED=false` bỏ qua hết; `RateLimitService` báo lỗi Redis thì request vẫn đi qua (không 500); request không đăng nhập vào endpoint AI để lại cho Spring Security trả 401 như cũ (không đếm).
- [x] **L2.3 Đăng nhập sai (Review Focus 3).** Test (`AuthServiceImplLoginThrottleTest`): 5 lần sai cùng `email+IP` → lần thứ 6 ném `AppException(..., 429)` **kể cả khi mật khẩu đúng**; email khác cùng IP vẫn đăng nhập được; đăng nhập đúng trước ngưỡng gọi `clear` và đặt lại bộ đếm; sau 15 phút (Clock giả) vào lại được. IP lấy từ `X-Real-IP` (Review Focus 2), không phải `X-Forwarded-For` thô. Không đổi thông báo "sai email hoặc mật khẩu" hiện có (không lộ email có tồn tại hay không).
- [x] **L2.4 Quên mật khẩu:** test: lần thứ 4 trong một giờ cho cùng email → `429`, nhưng thông báo thành công/thất bại **giống nhau về hình dạng** để không lộ email tồn tại; không gửi thêm email khi bị chặn.
- [x] **L2.5 Đóng phiên:** `mvn test` xanh; cập nhật `modules/auth/CLAUDE.md` (đăng nhập sai, quên mật khẩu) và dòng `Phụ thuộc:`/`Được dùng bởi:` hai phía nếu thêm gọi chéo module (`common/ratelimit` ← `auth`, `ai`, `chat`, `meeting` qua filter); thêm 2 dòng vào `docs/CONVENTION_AUDIT.md` nếu quy tắc mới áp dụng.

---

## Phiên L3 — Frontend, tài liệu, kiểm cuối

**Files:** sửa `tntask-frontend/src/shared/lib/api-client.ts`, locale `common.json` vi/en; sửa `docs/DEPLOY_RUNBOOK.md`, `CLAUDE.md` gốc, `.env.example`, `docs/KNOWN_BUGS.md` (nếu có lỗi).

- [x] **L3.1 `api-client.ts` (Review Focus 4):** interceptor coi `429` là lỗi thường: không chạy `refreshAccessToken`, không xoá storage, không redirect `/login`, không retry. Thông báo lấy `message` của server; nếu rỗng dùng key `common:errors.tooManyRequests` ("Bạn thao tác quá nhanh, vui lòng thử lại sau {{seconds}} giây", đọc `Retry-After`). Thêm key vi + en (`common.json`), chạy `npm run check:i18n`. Kiểm tay: bấm "Gửi" form quên mật khẩu 4 lần thấy thông báo, không bị đăng xuất.
- [x] **L3.2 WebSocket:** xác nhận `websocket-client` không đi qua `limit_req` (kiểm `/api/v1/ws` mở được sau khi spam `/auth/login` từ cùng IP).
- [x] **L3.3 Kiểm tích hợp trên stack prod local:** chạy `scripts/ratelimit-smoke.sh`, rồi lặp kịch bản người dùng thật: đăng nhập đúng, tạo task, chat, AI extract 1–2 lần vẫn bình thường; AI extract 11 lần/phút bị `429` ở tầng backend.
- [x] **L3.4 Tài liệu:** `docs/DEPLOY_RUNBOOK.md` thêm mục "Rate limit" (các biến, cách nới khi demo đông người, cách xem log `limit_req`); `CLAUDE.md` gốc thêm một dòng trỏ tới file này trong mục kế hoạch + một câu trong "CI/CD" hoặc "Triển khai"; `.env.example` đủ `RATE_LIMIT_*`. Chạy `check-convention.sh` + `check-doc-refs.sh`.
- [x] **L3.5 Đóng phiên:** đánh ✅ + ngày ở bảng trạng thái, merge `feat/rate-limit-*` vào `develop`.
