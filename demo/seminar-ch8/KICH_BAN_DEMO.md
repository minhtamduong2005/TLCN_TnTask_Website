# Kịch bản demo — Chủ đề 8: Reliability, Observability & Production Readiness

Demo trên chính đồ án **TnTask**, chạy ở localhost. Ba tình huống thầy gợi ý:

| # | Tình huống | Trụ cột | Cách gây lỗi |
|---|---|---|---|
| 1 | API bên ngoài (Gemini) bị timeout | Reliability — Timeout, Fallback, Graceful Degradation | Gemini "giả" ở máy mình trả lời chậm 120 s |
| 2 | Database tạm thời không truy cập được | Observability + Production Readiness — Health Check | `docker pause tntask-postgres` |
| 3 | Service bị restart | Production Readiness — Graceful shutdown, khôi phục | Ctrl+C backend khi đang có request |

Mỗi tình huống đi theo 4 nhịp: **Gây lỗi → Quan sát → Sửa trực tiếp (gõ tay) → Chạy lại so sánh**.
Code trên nhánh `demo/seminar-ch8-reliability` đang ở trạng thái **"trước khi sửa"**; các bản sửa nằm trong file này để bạn gõ khi demo.

> Các con số trong file là số **đo thật** trên máy dev ngày 20/11/2026. Máy khác có thể lệch vài trăm ms, nhưng hình dạng kết quả giống nhau.

---

## 0. Chuẩn bị (làm trước buổi, ~10 phút)

```powershell
git switch demo/seminar-ch8-reliability
docker compose up -d                 # Postgres :5433, Redis :6380
```

Mở **4 terminal** (đặt tên cho dễ nhìn), tất cả ở thư mục gốc repo:

| Terminal | Vai trò | Lệnh |
|---|---|---|
| **T1 — Gemini giả** | API bên ngoài | `python demo/seminar-ch8/slow_gemini.py` |
| **T2 — Backend** | TnTask | `cd tntask-backend` rồi `mvn spring-boot:run "-Dspring-boot.run.profiles=demo"` |
| **T3 — Đo** | "sinh viên" + máy đo | lệnh `python demo/seminar-ch8/tntask_demo.py ...` |
| **T4 — Điều khiển** | gây lỗi | `curl.exe ...`, `docker ...` |

- Profile `demo` (`tntask-backend/src/main/resources/application-demo.yml`) trỏ Gemini sang `http://localhost:9999` và bật chi tiết health. Không cần API key thật, không cần mạng.
- Trong PowerShell 5.1 phải gõ **`curl.exe`** (vì `curl` là alias của `Invoke-WebRequest`).
- Đổi độ trễ Gemini giả bất cứ lúc nào: `curl.exe "localhost:9999/delay?s=120"` (về bình thường: `?s=0`).
- `tntask_demo.py` đăng nhập bằng tài khoản mẫu `alex.chen@tntask.dev / Password123!`, dự án "Core Platform V2". Lỗi 403 thì đổi bằng `--email`/`--project`.
- Thử trước một lượt: `python demo/seminar-ch8/tntask_demo.py one` phải ra `OK 200 ... -> gợi ý từ Gemini`.
- (Tuỳ chọn) chạy thêm frontend `npm run dev` để cho thầy xem giao diện.

---

## 1. Mở đầu (~1 phút)

> 🎤 **Nói:** "Trong báo cáo, nhóm em đã phân tích 3 trụ cột: Reliability, Observability và Production Readiness. Phần này nhóm em kiểm chứng trên chính đồ án TnTask. Nhóm em sẽ cố tình gây ra 3 sự cố thầy gợi ý, quan sát hệ thống phản ứng thế nào, sửa trực tiếp rồi đo lại. Toàn bộ chạy ở localhost: Gemini được thay bằng một server giả mà nhóm em chỉnh được độ trễ."

---

## 2. Tình huống 1 — API bên ngoài (Gemini) bị timeout (~6 phút)

**Bối cảnh trong TnTask:** người dùng bấm "Trích xuất AI" trên một tin nhắn chat → backend gọi Gemini để gợi ý task. Nếu Gemini không dùng được, code đã có sẵn **fallback** sang bộ quy tắc từ khoá tiếng Việt.

### 2.1. Gây lỗi

T4:
```powershell
curl.exe "localhost:9999/delay?s=120"      # Gemini "treo" 120 giây
```
T3 — 12 người cùng bấm trích xuất AI, đồng thời đo một API bình thường (xem chi tiết dự án):
```powershell
python demo/seminar-ch8/tntask_demo.py storm --n 12
```

### 2.2. Quan sát (kết quả đo thật)

```
15:59:31  [SV 01..12] gửi yêu cầu trích xuất AI...
16:00:01  [SV 09] ERR 500  30034ms  Lỗi hệ thống: Could not open JPA EntityManager for transaction
16:00:01  [SV 10] ERR 500  30046ms  Lỗi hệ thống: Could not open JPA EntityManager for transaction
16:00:02        [API dự án - không dùng AI] ERR 401  30036ms  Phiên đăng nhập đã hết hạn hoặc không hợp lệ...
16:00:34        [API dự án - không dùng AI] ERR 401  30022ms  ...
16:01:31  [SV 01] OK 200  120096ms  -> gợi ý từ Gemini      (10 người còn lại cũng phải đợi 120 s)
TỔNG KẾT: 10/12 request thành công, request chậm nhất 120.1s
```
Log backend (T2) — chỉ ra ngay ở dòng này:
```
HikariPool-1 - Connection is not available, request timed out after 30003ms (total=10, active=10, idle=0, waiting=5)
```
T1 cho thấy stub đang "giữ 12 request".

> 🎤 **Nói — phân tích:**
> 1. "Code gọi Gemini **không đặt timeout**, nên nó chờ đúng bằng thời gian Gemini treo: 120 giây. Đây là khuyết điểm 1 trong báo cáo."
> 2. "Hàm trích xuất có `@Transactional` và gọi Gemini **bên trong transaction**, nên trong lúc chờ nó giữ luôn một kết nối DB. Pool chỉ có 10 kết nối, vì vậy 10 request AI treo là đủ chiếm hết. Request thứ 11, 12 chờ 30 giây rồi lỗi 500."
> 3. "Nghiêm trọng nhất: **API xem dự án không hề dùng AI** cũng chết theo. Lỗi của một tính năng phụ kéo sập cả hệ thống, đúng là *cascading failure*, chính là thứ Bulkhead/Timeout sinh ra để ngăn."
> 4. "Observability: lỗi trả về cho người dùng là **401 'phiên đăng nhập hết hạn'**, **sai bản chất**. Bộ lọc JWT nuốt exception DB rồi coi như chưa đăng nhập. Ai đọc thông báo này sẽ đi tìm lỗi ở phần đăng nhập. Log thì có nói đúng (`active=10, idle=0`), nhưng không có trace ID để nối với request của người dùng cụ thể."
> 5. (Nếu mở frontend) "Frontend có timeout 15 giây nên giao diện báo lỗi sau 15 giây, nhưng server vẫn giữ kết nối thêm 105 giây nữa: **timeout giữa các tầng không khớp nhau**. Người dùng bấm lại → càng nhiều request treo → *retry storm*."

### 2.3. Sửa — đặt timeout cho lời gọi Gemini (gõ trực tiếp)

File `tntask-backend/src/main/java/com/tntask/modules/ai/client/GeminiAiClient.java`

Thêm import:
```java
import org.springframework.http.client.SimpleClientHttpRequestFactory;
```
Trong constructor, thay dòng `this.restClient = RestClient.builder().build();` bằng:
```java
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000); // tối đa 3s để kết nối tới Gemini
        factory.setReadTimeout(5_000);    // tối đa 5s chờ Gemini trả lời, quá thì bỏ -> fallback
        this.restClient = RestClient.builder().requestFactory(factory).build();
```
T2: `Ctrl+C` (Windows hỏi *Terminate batch job (Y/N)?* → `Y`) rồi chạy lại lệnh `mvn spring-boot:run "-Dspring-boot.run.profiles=demo"`.

> 🎤 **Nói trong lúc chờ khởi động:** "Không cần sửa logic fallback, vì code đã có. Khi timeout xảy ra, `generate()` trả về null, và service tự chuyển sang bộ quy tắc. Đây là **Graceful Degradation**: tính năng phụ (AI thông minh) giảm chất lượng, còn tính năng chính vẫn chạy. Con số 5 giây nên chọn dựa trên p95/p99 thật của Gemini, như mục 2.5.1 báo cáo."

### 2.4. Chạy lại (Gemini vẫn đang treo 120 s)

```powershell
python demo/seminar-ch8/tntask_demo.py storm --n 12
```
```
16:02:31  [SV 10] OK 200  5257ms  -> gợi ý từ FALLBACK rule-based (Gemini không trả lời kịp)
... (10 người đầu đều ~5.3 s)
16:02:31        [API dự án - không dùng AI] OK 200  3706ms
16:02:33        [API dự án - không dùng AI] OK 200    45ms
16:02:36  [SV 11] OK 200  10315ms -> gợi ý từ FALLBACK ...
TỔNG KẾT: 12/12 request thành công, request chậm nhất 10.3s
```
T1 in "Bên gọi đã bỏ cuộc trước khi nhận trả lời", tức là TnTask chủ động cắt.

| | Trước | Sau |
|---|---|---|
| Request AI thành công | 10/12 | **12/12** (dùng fallback) |
| Thời gian chờ lâu nhất | 120 s | **10 s** |
| API không liên quan AI | treo 30 s, trả 401 sai | chậm tối đa 3.7 s, rồi bình thường |

> 🎤 **Nói — điều chưa hoàn hảo (thầy hay hỏi):** "API dự án vẫn có một nhịp chậm 3.7 s, và 2 người cuối mất 10 s, vì 10 kết nối DB vẫn bị giữ trong 5 s chờ. Timeout chỉ **giới hạn thiệt hại**. Cách sửa tận gốc là **gọi Gemini ở ngoài transaction**: đọc dữ liệu → trả kết nối → gọi AI → mở transaction mới để lưu. Bước tiếp theo là thêm **Circuit Breaker** (ví dụ Resilience4j): khi Gemini lỗi liên tục thì ngắt mạch, trả fallback ngay lập tức mà không cần chờ 5 s mỗi lần."

T4: `curl.exe "localhost:9999/delay?s=0"` để Gemini khỏe lại trước khi sang tình huống 2.

---

## 3. Tình huống 2 — Database tạm thời không truy cập được (~6 phút)

### 3.1. Gây lỗi

T3 — máy đo, cứ 2 giây gọi đồng thời 4 endpoint:
```powershell
python demo/seminar-ch8/tntask_demo.py probe  
```
Đợi 2–3 dòng xanh rồi T4:
```powershell
docker pause tntask-postgres       # DB "đơ": vẫn nhận kết nối TCP nhưng không trả lời
```
Để khoảng 30–40 s, rồi:
```powershell
docker unpause tntask-postgres
```

> 🎤 **Nói:** "Nhóm em dùng `pause` thay vì `stop` vì nó giống sự cố thật hơn, như mạng chập chờn hay DB bị khóa. Dừng hẳn thì hệ thống báo lỗi ngay; treo mới là tình huống nguy hiểm."

### 3.2. Quan sát (đo thật)

```
16:02:48    API dự án  OK  200    36ms
            health     OK  200     8ms  UP
            liveness   ERR 404     3ms                <- chưa có endpoint
            readiness  ERR 404     3ms
            (pause DB)
16:03:20    API dự án  ERR 401 30028ms  Phiên đăng nhập đã hết hạn hoặc không hợp lệ...
            health     ERR 503 30034ms  DOWN (DOWN: db)
            (unpause DB)
16:03:40    API dự án  OK  200 20244ms              <- request kẹt được giải phóng
16:03:40    API dự án  OK  200    35ms              <- tự hồi phục, KHÔNG cần restart
```

> 🎤 **Nói — phân tích:**
> 1. "Mọi request treo **30 giây** (mặc định của HikariCP) mới báo lỗi. Trong 30 giây đó mỗi request chiếm một luồng xử lý; nếu đông người thì server cạn luồng, giống tình huống đăng ký học phần trong báo cáo."
> 2. "Người dùng lại nhận **401 'phiên hết hạn'**, sai bản chất. Đúng ra phải là **503 Service Unavailable**: lỗi tạm thời, thử lại sau."
> 3. "Chỉ có một endpoint `/health` chung, và chính nó cũng treo 30 giây. Hạ tầng (Docker, Kubernetes, load balancer) không phân biệt được hai việc: *ứng dụng chết, cần restart* và *ứng dụng sống nhưng tạm chưa phục vụ được*. Trong Kubernetes, nếu dùng endpoint này làm liveness thì DB lỗi sẽ làm pod bị **restart oan liên tục**."
> 4. "Điểm tốt: khi DB sống lại, pool kết nối tự hồi phục, không cần restart. Đó là **Recoverability** sẵn có."

### 3.3. Sửa (gõ trực tiếp) — 3 chỗ

**(a) `tntask-backend/src/main/resources/application.yml`** — fail-fast cho DB, thêm vào dưới `driver-class-name` của `spring.datasource`:
```yaml
    hikari:
      connection-timeout: 3000      # chờ mượn kết nối tối đa 3s (mặc định 30s)
      validation-timeout: 2000
      data-source-properties:
        connectTimeout: 3           # giây: mở kết nối mới tới Postgres
        socketTimeout: 15           # giây: một truy vấn treo quá 15s thì cắt
```
và tách health check, trong `management.endpoint.health` (dưới `show-details: never`):
```yaml
      probes:
        enabled: true               # mở /actuator/health/liveness và /readiness
      group:
        readiness:
          include: readinessState,db
```

**(b) `common/exception/GlobalExceptionHandler.java`** — DB lỗi thì trả 503 và **ghi log**. Thêm `@Slf4j` trên `@RestControllerAdvice`, các import:
```java
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.CannotCreateTransactionException;
```
và handler (đặt **trước** handler `Exception.class`):
```java
    @ExceptionHandler({DataAccessException.class, CannotCreateTransactionException.class})
    public ResponseEntity<BaseResponse<Object>> handleDatabaseUnavailable(Exception ex) {
        log.error("Không truy cập được cơ sở dữ liệu", ex);
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", "5")
                .body(BaseResponse.error("Hệ thống tạm thời không truy cập được dữ liệu, vui lòng thử lại sau."));
    }
```

**(c) `common/security/JwtAuthenticationFilter.java`** — không biến lỗi DB thành 401. Import:
```java
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.CannotCreateTransactionException;
```
Thêm một nhánh `catch` **trước** `catch (Exception ex)`:
```java
        } catch (DataAccessException | CannotCreateTransactionException ex) {
            // DB không truy cập được: trả 503 đúng bản chất, không giả làm 401 "phiên hết hạn"
            log.error("Không truy cập được DB khi xác thực {} {}", request.getMethod(), request.getRequestURI(), ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setHeader("Retry-After", "5");
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"success\":false,\"message\":\"Hệ thống tạm thời không truy cập được dữ liệu, vui lòng thử lại sau.\",\"data\":null}");
            return;
```
Restart backend (T2: Ctrl+C → Y → chạy lại).

### 3.4. Chạy lại

T3 `probe`, T4 `docker pause tntask-postgres` → ~30 s → `docker unpause tntask-postgres`:
```
16:05:17    API dự án  OK  200    40ms
            liveness   OK  200    28ms  UP           <- đã có
            readiness  OK  200    30ms  UP
            (pause DB)
16:05:27    API dự án  ERR 503  3013ms  Hệ thống tạm thời không truy cập được dữ liệu, vui lòng thử lại sau.
            health     ERR 503  4028ms  DOWN (DOWN: db)
            liveness   OK  200     4ms  UP           <- tiến trình vẫn sống: KHÔNG restart
            readiness  ERR 503  3013ms  DOWN (DOWN: db)  <- tạm ngừng nhận traffic
            (unpause DB)
16:05:49    mọi thứ OK 200 trong ~0.4 s
```

| | Trước | Sau |
|---|---|---|
| Thời gian chờ khi DB lỗi | 30 s | **3 s** (fail fast) |
| Mã lỗi trả về | 401 "phiên hết hạn" (sai) | **503 + Retry-After** (đúng bản chất) |
| Health check | 1 endpoint gộp, treo 30 s | **liveness UP / readiness DOWN** |
| Log lỗi 500 chung | không ghi | có `log.error` kèm stack trace |
| Tự hồi phục khi DB lên lại | có | có (~0.4 s) |

> 🎤 **Nói:** "Đây đúng là phần Liveness/Readiness trong báo cáo mục 2.6. Liveness chỉ trả lời câu hỏi *tiến trình còn sống không*, nên **không được** phụ thuộc DB. Readiness trả lời *có nên gửi traffic vào không*, nên có DB. Mã 503 kèm `Retry-After` giúp client và load balancer biết đây là lỗi tạm thời. Fail fast sau 3 giây thay vì 30 giây giúp giải phóng luồng xử lý, nên server không bị cạn tài nguyên khi đông người."

---

## 4. Tình huống 3 — Service bị restart (~5 phút)

**Bối cảnh:** mỗi lần deploy phiên bản mới (CI/CD của nhóm chạy `docker compose up` với image mới), backend bị tắt rồi bật lại. Câu hỏi: người dùng đang thao tác dở thì sao?

### 4.1. Gây lỗi — restart khi đang có request

T4: `curl.exe "localhost:9999/delay?s=4"` (Gemini trả lời sau 4 s, kịp trước timeout 5 s)
T3:
```powershell
python demo/seminar-ch8/tntask_demo.py one
```
**Ngay khi T3 in dòng `gửi yêu cầu trích xuất AI...`**, bấm `Ctrl+C` ở T2.

### 4.2. Quan sát (đo thật)

```
16:14:25  [request] gửi yêu cầu trích xuất AI...
16:14:29  [request] --- no-resp  3101ms  RemoteDisconnected: Remote end closed connection without response
```
Log T2: không có dòng "graceful"; pool DB đóng ngay (`HikariPool-1 - Shutdown completed`).

Chạy lại backend và để T3 chạy `probe` trong lúc khởi động:
- Trong ~10 s (`Started TnTaskApplication in 10.2 seconds`) máy đo báo `no-resp`: **downtime ≈ thời gian khởi động**.
- Khi backend lên, `probe` chạy tiếp **với token cũ, không cần đăng nhập lại**, vì JWT là stateless và secret nằm trong biến môi trường (Twelve-Factor: *stateless processes*, *config in env*).
- (Nếu mở frontend) WebSocket tự kết nối lại với thời gian chờ tăng dần (5 s · 2^n, tối đa 60 s), không cần F5. Đây là *exponential backoff* phía client.

> 🎤 **Nói — phân tích:** "Restart là chuyện bình thường, xảy ra mỗi lần deploy. Dữ liệu không mất vì nằm trong Postgres, và phiên đăng nhập không mất vì JWT stateless. Nhưng **request đang chạy dở thì bị cắt ngang**: người dùng thấy lỗi dù chẳng có gì hỏng cả. Ứng dụng tắt kiểu 'rút điện' chứ không 'đóng cửa hàng tử tế'."

### 4.3. Sửa — graceful shutdown (gõ trực tiếp)

`tntask-backend/src/main/resources/application.yml`:
```yaml
server:
  port: ${SERVER_PORT:8080}
  shutdown: graceful                # khi tắt: ngừng nhận request mới, chờ request đang chạy xong
```
và trong `spring:` (ngay trên `application:`):
```yaml
  lifecycle:
    timeout-per-shutdown-phase: 20s # chờ tối đa 20s rồi mới tắt hẳn
```
Restart backend.

### 4.4. Chạy lại (T4 vẫn `delay?s=4`, T3 `one`, Ctrl+C ở T2 ngay khi thấy "gửi yêu cầu")

```
[request] gửi yêu cầu trích xuất AI...
[request] OK 200  ~4100ms  -> gợi ý từ Gemini         <- request dở vẫn hoàn thành dù backend đang tắt
```
Log T2:
```
Commencing graceful shutdown. Waiting for active requests to complete
Graceful shutdown complete
HikariPool-1 - Shutdown initiated...
```
Trong lúc đang tắt, request **mới** bị từ chối ngay (không nhận thêm việc).

> 🎤 **Nói:** "Graceful shutdown: ngừng nhận khách mới, phục vụ xong khách đang ở trong rồi mới đóng cửa. Khi đưa lên production với Docker, cần đặt `stop_grace_period` của container lớn hơn 20 s, vì mặc định Docker chỉ chờ 10 s rồi giết hẳn. Muốn **không có downtime 10 s** khi khởi động thì cần chạy 2 bản backend sau load balancer và dùng readiness để chuyển traffic (rolling/blue-green, mức *four nines* trong bảng The Nines). Hệ thống hiện tại của nhóm chạy 1 instance trên EC2 nên chấp nhận vài giây downtime mỗi lần deploy."

> ⚠️ Khi chạy bằng `mvn spring-boot:run`, Maven chỉ chờ tiến trình con khoảng 5 s sau Ctrl+C rồi giết hẳn. Vì vậy delay để 4 s là vừa; đừng tăng lên 10 s.

---

## 5. Tổng kết (~2 phút)

| Tình huống | Hành vi ban đầu | Sau khi sửa | Khái niệm trong báo cáo |
|---|---|---|---|
| Gemini treo | Chờ 120 s, chiếm hết pool DB, API khác sập theo | Cắt sau 5 s, fallback, 12/12 thành công | Timeout, Fallback, Graceful Degradation, Cascading failure |
| DB đơ | Treo 30 s, báo sai "401 hết phiên", 1 health chung | 503 sau 3 s, liveness UP / readiness DOWN, có log | Fail fast, Health probes, Observability (lỗi đúng bản chất) |
| Restart | Cắt ngang request đang chạy | Chờ request xong rồi tắt; phiên giữ nguyên | Graceful shutdown, Stateless, Recoverability |

> 🎤 **Nói:** "Tất cả chức năng đều chạy đúng trên localhost từ trước, đúng cái bẫy 'chạy được trên localhost' ở mục 1.1. Chỉ khi chủ động gây lỗi, nhóm em mới thấy: thiếu một dòng timeout làm cả hệ thống sập; thiếu phân loại lỗi làm thông báo sai bản chất; thiếu graceful shutdown làm người dùng mất request mỗi lần deploy. Các bản sửa đều chỉ vài dòng cấu hình và code, nhưng phải *nghĩ tới* thì mới làm."

**Đối chiếu Bộ 5 câu hỏi (mục 7 báo cáo) cho TnTask — trả lời trung thực:**
1. Timeout: trước demo **chưa có** cho Gemini; DB dùng mặc định 30 s → đã sửa trong demo.
2. P95/P99: **chưa có** dashboard đo (hướng tiếp theo: Micrometer + Prometheus/Grafana).
3. `/health/live` và `/health/ready`: trước **chưa tách** → đã tách trong demo; DB mất kết nối → 503.
4. Truy vết: log có thông tin pool/stack trace nhưng **chưa có trace ID** (hướng tiếp theo: Micrometer Tracing/OpenTelemetry, MDC).
5. Restore backup: kế hoạch backup có (phiên B1–B3) nhưng **chưa diễn tập restore**, chưa đo RTO/RPO.

---

## 6. Câu hỏi thầy có thể hỏi

- **"Sao không dùng Circuit Breaker như báo cáo?"** → Timeout + fallback là mức tối thiểu và đủ để không sập. Circuit Breaker (Resilience4j) giúp thêm khi Gemini lỗi kéo dài: sau N lỗi liên tiếp sẽ trả fallback ngay, không phải chờ 5 s mỗi lần, và thử lại kiểu half-open.
- **"Chọn 5 giây dựa vào đâu?"** → Chuẩn là lấy p99 thời gian trả lời thật của Gemini rồi cộng thêm biên. TnTask chưa đo p99 (câu hỏi 2), nên 5 s là con số ước lượng, cần đo từ log thật rồi chỉnh lại.
- **"Tại sao fix rồi API khác vẫn chậm 3.7 s?"** → Vì Gemini được gọi bên trong transaction, nên vẫn giữ kết nối DB trong 5 s. Cách sửa tận gốc là tách lời gọi ra khỏi transaction (Bulkhead về tài nguyên).
- **"Liveness có kiểm DB không?"** → Không. Nếu có, DB lỗi sẽ làm mọi pod bị restart cùng lúc mà không giải quyết được gì (restart không chữa được DB) → CrashLoopBackOff.
- **"Pause với stop DB khác gì?"** → `stop`: kết nối bị từ chối ngay, nên fail nhanh. `pause`: kết nối được nhận nhưng không có trả lời, nên treo; đây là trường hợp khó hơn và cần `socketTimeout`/`connectTimeout`.
- **"Có retry không?"** → Gemini client chỉ thử một lần với model dự phòng khi gặp 429/5xx (không retry khi timeout, tránh retry storm). Frontend thì WebSocket có backoff tăng dần.

---

## 7. Sự cố khi demo & dọn dẹp

- **403 khi chạy `tntask_demo.py`**: tài khoản không thuộc dự án → `--email <email thành viên> --project <id>`.
- **Backend không lên sau khi sửa**: đọc lỗi biên dịch ở T2 (thường là thiếu import hoặc thụt lề YAML). Bản đúng nằm ngay trong file này.
- **Quên unpause DB**: `docker unpause tntask-postgres`.
- **Muốn demo lại từ đầu**: `git restore tntask-backend` (xoá các bản sửa gõ tay, giữ nguyên phần chuẩn bị demo).
- Kết thúc: Ctrl+C ở T1, T2; `curl.exe "localhost:9999/delay?s=0"` không cần nữa.

Các lỗi phát hiện qua demo đã ghi vào `docs/KNOWN_BUGS.md` (#98–#101).
