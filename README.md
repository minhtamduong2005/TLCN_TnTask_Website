# TnTask

Nền tảng quản lý dự án và công việc theo nhóm, có trợ lý AI biến tin nhắn chat và biên bản cuộc họp thành gợi ý công việc để người quản lý duyệt. Đây là sản phẩm của khóa luận tốt nghiệp (KLTN).

- Bản đang chạy: https://tntask.duckdns.org
- Nhóm thực hiện: Dương Minh Tâm, Lê Vĩnh Thụy. Giảng viên hướng dẫn: ThS. Vũ Đình Bảo.
- Đặc tả yêu cầu: `docs/SRS.docx` (bản có hình: `docs/bao-cao/SRS.docx`).

## Chức năng chính

| Nhóm | Nội dung |
|---|---|
| Tài khoản và quyền | Đăng nhập bằng email hoặc Google, quên mật khẩu, phân quyền ba tầng (hệ thống, workspace, dự án), trang quản trị hệ thống |
| Workspace và dự án | Tạo workspace và dự án, mời thành viên bằng email, đổi vai trò, chuyển giao khi thành viên rời đi |
| Công việc | Sprint, Backlog, task kèm subtask và phụ thuộc, bảng Kanban đồng bộ thời gian thực qua WebSocket |
| Trao đổi | Chat theo dự án và theo công việc, nhắc tên, đính kèm tệp, thông báo thời gian thực, nhật ký hoạt động |
| Cuộc họp | Họp trực tuyến bằng Jitsi (JaaS), biên bản nhập tay hoặc tạo từ ghi âm |
| Trợ lý AI | Trích xuất công việc từ chat và biên bản họp (Gemini, dự phòng Groq, rồi bóc tách theo từ khóa); tóm tắt tiến độ dự án bằng tiếng Việt và tiếng Anh. Gợi ý chỉ thành công việc khi Project Manager duyệt |
| Dashboard | Tiến độ, tải công việc từng thành viên, so sánh sprint |
| Ngôn ngữ | Giao diện tiếng Việt và tiếng Anh |

## Công nghệ

| Phần | Công nghệ |
|---|---|
| Backend | Java 21, Spring Boot, Spring Security (JWT), JPA, Flyway, STOMP/WebSocket |
| Frontend | React, TypeScript, Vite, Tailwind CSS, i18next, TanStack Query (chat) |
| Dữ liệu | PostgreSQL 16, Redis 7 (giới hạn tần suất) |
| Triển khai | Docker Compose, Caddy (HTTPS), Nginx, GitHub Actions, GHCR, AWS EC2 |

## Cấu trúc thư mục

```
tntask-backend/    Spring Boot, mỗi mô-đun một gói: com.tntask.modules.<module>
tntask-frontend/   React, mỗi tính năng một thư mục: src/features/<feature>
deploy/            Nginx, Caddy, script triển khai, sao lưu, khôi phục, cấu hình AWS
docs/              Tài liệu: đặc tả, kế hoạch theo phiên, runbook, quy ước, lỗi đã biết
scripts/           Kiểm tra quy ước, tham chiếu tài liệu, rate limit (chạy trong CI)
.github/workflows/ ci.yml, release.yml, deploy.yml
docker-compose.yml        Postgres và Redis cho máy cá nhân
docker-compose.prod.yml   Toàn bộ hệ thống cho máy chủ
.env.example              Biến môi trường mẫu cho máy chủ
```

## Chạy ở máy cá nhân

Yêu cầu: Docker, Java 21, Maven 3.9 trở lên (repo không kèm Maven Wrapper), Node.js 20 trở lên.

1. Chạy cơ sở dữ liệu (Postgres cổng 5433, Redis cổng 6380):

   ```
   docker compose up -d
   ```

2. Tạo `tntask-backend/.env` với các biến bắt buộc, ví dụ:

   ```
   SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5433/tntask_db
   SPRING_DATASOURCE_USERNAME=postgres
   SPRING_DATASOURCE_PASSWORD=postgres
   JWT_SECRET=<chuỗi ngẫu nhiên, sinh bằng: openssl rand -hex 32>
   ```

   Các khóa còn lại là tùy chọn: để trống thì chức năng tương ứng chuyển sang chế độ dự phòng.

   | Biến | Tác dụng khi để trống |
   |---|---|
   | `GEMINI_API_KEY`, `GROQ_API_KEY` | AI dùng bóc tách theo từ khóa tiếng Việt |
   | `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | Email (đặt lại mật khẩu, lời mời) được in ra log |
   | `GOOGLE_CLIENT_ID` | Không đăng nhập bằng Google |
   | `CLOUDINARY_*` | Tệp tải lên lưu cục bộ trong `uploads/` |
   | `JAAS_APP_ID`, `JAAS_KID`, `JAAS_PRIVATE_KEY` | Phòng họp dùng meet.jit.si công khai |

3. Chạy backend (API tại `http://localhost:8080/api/v1`, Swagger tại `/api/v1/swagger-ui.html`):

   ```
   cd tntask-backend
   mvn spring-boot:run
   ```

   Flyway tự tạo schema và nạp dữ liệu mẫu (`V3__sample_seed_data.sql`).

4. Chạy frontend (http://localhost:3000, tự chuyển tiếp `/api`, `/ws`, `/uploads` về cổng 8080):

   ```
   cd tntask-frontend
   npm ci
   npm run dev
   ```

### Tài khoản mẫu (chỉ máy cá nhân)

Dữ liệu mẫu tạo sẵn `admin@tntask.dev` (quản trị hệ thống) và các người dùng `elena.rostova@tntask.dev`, `alex.chen@tntask.dev`, `sarah.jenkins@tntask.dev`, cùng 3 workspace. Mật khẩu mặc định của dữ liệu mẫu là `Password123!`. Không dùng các tài khoản này trên môi trường thật.

## Kiểm thử và kiểm tra chất lượng

```
cd tntask-backend && mvn test                      # test đơn vị (Mockito, không cần DB)
cd tntask-frontend && npm run build                # kiểm tra kiểu TypeScript và build
cd tntask-frontend && npm run lint -- --max-warnings 0
cd tntask-frontend && npm run check:i18n           # khóa dịch vi/en khớp nhau
bash scripts/check-convention.sh                   # kiểm tra quy ước lập trình
bash scripts/check-doc-refs.sh                     # kiểm tra tham chiếu trong tài liệu
```

Chạy một test: `mvn test -Dtest=TaskDeadlineSchedulerTest`. CI (`.github/workflows/ci.yml`) chạy thêm Checkstyle, PMD, `npm audit` và gitleaks.

## Triển khai

Máy chủ chạy `docker-compose.prod.yml`: Caddy (HTTPS) đứng trước Nginx, Nginx phục vụ giao diện và chuyển tiếp `/api`, `/ws` về backend, backend dùng PostgreSQL và Redis trong mạng nội bộ. Biến môi trường mẫu nằm ở `.env.example`.

- Push vào `main`: `release.yml` chạy CI, build và đẩy image lên GHCR, rồi `deploy.yml` đưa lên máy chủ, chạy smoke test và tự rollback nếu lỗi.
- Triển khai tay, rollback, giới hạn tần suất: `docs/DEPLOY_RUNBOOK.md`.
- Sao lưu và khôi phục: `docs/RUNBOOK.md` (script ở `deploy/scripts/`).
- Tài nguyên AWS: `docs/AWS_RESOURCES.md`.
- Kiểm tra giới hạn tần suất của Nginx: `bash scripts/ratelimit-smoke.sh <url>` (gửi nhiều lần đăng nhập sai, không chạy khi đang demo).
- Migration Flyway phải tương thích ngược một phiên bản, vì rollback chỉ đổi image, không hoàn tác schema.

## Tài liệu

| Cần biết | Xem |
|---|---|
| Đặc tả yêu cầu và thiết kế | `docs/SRS.docx` |
| Đặc tả chức năng theo mô-đun | `docs/report/*.md` |
| Sơ đồ (triển khai, pipeline, use case) | `docs/Diagrams/` |
| Báo cáo khóa luận và các chương | `docs/bao-cao/` |
| Số liệu và ảnh minh chứng cho báo cáo | `docs/minh-chung/` |
| Quy ước lập trình và các cổng kiểm tra | `docs/CODING_CONVENTION.md`, `docs/CONVENTION_AUDIT.md` |
| Lỗi đã biết, chưa sửa | `docs/KNOWN_BUGS.md` |
| Kế hoạch theo phiên (sửa lỗi, triển khai, CI/CD, sao lưu, chất lượng) | `docs/TnTask_*_Plan.md` |
| Hướng dẫn dịch giao diện | `docs/TnTask_i18n_Guide.md` |
| Ghi chú nghiệp vụ từng mô-đun | `tntask-backend/src/main/java/com/tntask/modules/<module>/CLAUDE.md` |
