# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

TnTask — a team project/task management platform with an AI assistant that turns chat messages and meeting transcripts into task suggestions. It is a graduation thesis (KLTN). The requirements source of truth is `docs/SRS.md`; module numbers in code comments (e.g. "SRS 3.9", "FR-AI-06", "BR-AI-02") refer to it. Code comments, API error messages and commit messages are in Vietnamese.

Repo layout: `tntask-backend/` (Spring Boot), `tntask-frontend/` (React), `docs/` (SRS + per-feature plans).

## Commands

Infrastructure (Postgres on host port **5433**, Redis on **6380**):
```
docker compose up -d
```

Backend (`tntask-backend/`, Java 21; no Maven wrapper — use a global `mvn`). Config comes from `tntask-backend/.env`, loaded automatically by `springboot3-dotenv`.
```
mvn spring-boot:run                                   # API at http://localhost:8080/api/v1, Swagger at /api/v1/swagger-ui.html
mvn test                                              # all tests (Mockito unit tests, no DB needed)
mvn test -Dtest=TaskDeadlineSchedulerTest             # one test class
mvn test -Dtest=AiExtractionServiceTest#testRejectSuggestion_Success   # one test method
```

Frontend (`tntask-frontend/`):
```
npm run dev      # http://localhost:3000, proxies /api, /ws, /uploads to localhost:8080
npm run build    # tsc -b && vite build — the type check; no test runner is configured
npm run lint -- --max-warnings 0   # ESLint, 0 warnings (also in CI)
npm run check:i18n   # vi/en key parity + no hard-coded Vietnamese in features/meeting|notification|activitylog
```

## Backend architecture

Modular monolith, package-by-feature: `com.tntask.modules.<module>/{controller,service,repository,entity,dto}`, one module per SRS section 3.x. The `kanban` and `search` modules are empty placeholders: Kanban logic lives in `modules/task`, and search isn't implemented. Cross-cutting code lives in `common/` (base classes, exceptions, JWT security) and `config/`. `integration/` is empty; the Gemini client is `modules/ai/client/GeminiAiClient`.

**Per-module notes:** before working on a module, read `modules/<module>/CLAUDE.md`. Each file covers that module's backend and its `tntask-frontend/src/features/<module>`. Modules: `auth` (JWT/refresh/reset tokens, Google login, locked users), `workspace` (roles, invitations, BR-WS-01..03 member removal and reassignment), `project` (`ProjectSecurityService`, members, BR-PRJ-02..04), `sprint` (lifecycle, Backlog, quick-create task), `task` (Task/Subtask/Dependency permissions, Kanban WebSocket events, deadline scheduler), `chat` (message kinds, mentions, attachments, chat topics), `ai` (Gemini/fallback extraction, guardrail, convert/reject, assignee matching), `meeting` (lifecycle, Jitsi/JaaS room URL, participants, manual transcript), `notification` (types sent, user topic, `read` JSON field), `activitylog` (who logs what, async writer, filters), `dashboard` (overview, member workload, sprint comparison), `admin` (users, lock/delete, suspension). Each note ends with `Phụ thuộc:` (what the module calls in other modules) and `Được dùng bởi:` (who calls it); when you add or change a cross-module call, update both lines on both sides. Known, unfixed bugs are in `docs/KNOWN_BUGS.md` (conventions at the top of that file). Record bugs there, never in a CLAUDE.md. The fix plan is `docs/TnTask_Bugfix_Plan.md`: when the user says "sửa phiên N", follow its "Cách làm mỗi phiên" section for session N. Deploy, CI/CD and backup are three more session plans, done in this order: `docs/TnTask_Deploy_Plan.md` (phiên D1–D4) → `docs/TnTask_CICD_Plan.md` (C1–C3) → `docs/TnTask_Backup_Plan.md` (B1–B3); the AWS EC2 server for the deploy is already created and hardened (see `docs/AWS_RESOURCES.md`; domain/HTTPS, S3 backup bucket and alarms are still to do); when the user says "làm phiên D2" (or C/B), follow that file's "Cách làm mỗi phiên". Meeting recording (ghi âm → transcript tự động → AI chạy nền, branch `feat/meeting-recording`) is `docs/TnTask_Meeting_Recording_Plan.md` (phiên R1–R4); "làm phiên R2" follows its "Cách làm mỗi phiên". Code quality (clear ESLint/Checkstyle/PMD warnings, patch `npm audit`, add lint/Checkstyle/gitleaks gates to `ci.yml`) is `docs/TnTask_Quality_Plan.md` (phiên Q1–Q4); "làm phiên Q2" follows its "Cách làm mỗi phiên". Coding conventions are in `docs/CODING_CONVENTION.md`: every rule has a code `C-…`, is marked [máy] (a gate enforces it) or [tay] (checked by reading), and has one line in the ledger `docs/CONVENTION_AUDIT.md` (counts over the whole repo, command, exceptions, status); read it before writing code in an area you have not touched. The gates are `ConventionArchTest` (in `mvn test`), `bash scripts/check-convention.sh` and `bash scripts/check-doc-refs.sh` (job `convention` in `ci.yml`); run both scripts before committing. How the convention was derived from the code (observation notes `docs/convention/K<n>.md`) is `docs/TnTask_Convention_Plan.md` (phiên K1–K14); "làm phiên K14" follows its "Cách làm mỗi phiên". Rate limiting (Nginx per-IP + Redis per-user/email in `common/ratelimit`) is `docs/TnTask_RateLimit_Plan.md` (phiên L1–L3); "làm phiên L3" follows its "Cách làm mỗi phiên".

Conventions that span every module:
- **Schema changes need a Flyway migration.** `ddl-auto` is `validate`, so add `src/main/resources/db/migration/V{n}__description.sql` (currently up to V12). `V3__sample_seed_data.sql` holds demo data.
- Entities have a UUID id and JPA-audited `createdAt`/`updatedAt`; 9 of 24 get them by extending `BaseEntity`, the rest declare their own fields. Enum statuses and roles are Java enums stored as strings.
- Controllers return `ResponseEntity<BaseResponse<T>>` (`BaseResponse.ok(data)`). Throw `AppException(message, HttpStatus)` for business errors; `GlobalExceptionHandler` converts exceptions into `BaseResponse` with `success=false`.
- The current user is injected with `@AuthenticationPrincipal UserPrincipal`. Services take `currentUserId` explicitly.

**Two-tier authorization.** Spring Security only checks that the JWT is valid. Permissions inside a workspace or project are checked in code by calling the security services at the start of service methods:
- System level: `SystemRole` = `SYSTEM_ADMIN | USER`. Only `AdminController` uses `@PreAuthorize("hasRole('SYSTEM_ADMIN')")`.
- Workspace level: `WorkspaceRole` = `OWNER | PROJECT_MANAGER | PROJECT_MEMBER`, checked through `WorkspaceSecurityService`. Admins can suspend a workspace (V6).
- Project level: `ProjectRole` = `PROJECT_MANAGER | PROJECT_MEMBER`, checked through `ProjectSecurityService.requireProjectMember / requireProjectManager`. The workspace owner is treated as having manager rights.

**Side effects are explicit calls, not events.** After mutating state, services call:
- `activityLogService.log(userId, projectId, ActivityAction.X, entityType, entityId, entityName, detail)`. It writes only after the caller's transaction commits (on `activityLogExecutor`), so a rollback leaves no log. Add new actions to the `ActivityAction` enum.
- `notificationService.createNotification(...)`. This persists the notification in the caller's transaction and pushes it to `/topic/user/{userId}/notifications` after commit; LOCKED or unknown recipients are skipped (returns null).
- `SimpMessagingTemplate.convertAndSend(...)` for realtime updates. Wrap new pushes in `common/tx/AfterCommit.run(...)` so a rollback sends nothing.

**Realtime.** STOMP over WebSocket at `/ws` (SockJS and raw), plus `/ws-raw`. `WebSocketAuthInterceptor` authenticates CONNECT using the JWT. Topics in use:
- `/topic/projects/{projectId}/tasks`: Kanban/task events
- `/topic/project/{projectId}` and `/topic/task/{taskId}`: chat
- `/topic/project/{projectId}/meetings`: meeting events
- `/topic/user/{userId}/notifications`: notifications

**AI flow (module `ai`).** `AiSuggestionController` calls `AiExtractionService`, which is an interface with `AiExtractionServiceImpl` (10 services have an `Impl`; it is optional, not a rule). It extracts suggestions from a chat message or a meeting transcript. If `GeminiAiClient.generate()` returns null (no API key, or an error), the service falls back to rule-based Vietnamese keyword parsing (`parseDeadlineToDate`, `detectPriority`), and the `isWorkRelatedActionItem` guardrail drops non-work content. Suggestions are stored as `AiSuggestion` (`PENDING`). Human-in-the-loop: `convert-to-task` creates the task through `TaskService.createTask`, marks the suggestion `ACCEPTED` and writes an `AiTraceLink`. Suggestions from meetings can be approved only by a project manager (BR-AI-02).

Other: meetings use Jitsi JaaS (`JAAS_APP_ID`, `JAAS_KID`, `JAAS_PRIVATE_KEY`; the backend signs a per-join JWT, and without `JAAS_APP_ID` rooms fall back to public `meet.jit.si` for dev). Google login needs `GOOGLE_CLIENT_ID` on the backend. File uploads go to Cloudinary, with local files under `uploads/` served at `/uploads/**`. `TaskDeadlineScheduler` sends deadline reminders on a cron from `DEADLINE_REMINDER_*`. If `SPRING_MAIL_USERNAME` is empty, emails such as password-reset links are printed to the console.

## Frontend architecture

- `src/features/<feature>/{api,components,hooks,types}` mirrors the backend modules. Routes are in `src/app/router.tsx`. The `@/` alias maps to `src/`.
- All HTTP calls go through `src/shared/lib/api-client.ts`: an axios instance with base `/api/v1`, a Bearer token read from `localStorage`/`sessionStorage` (`tntask_access_token`), and unwrapping of the backend `message` on errors. A 401 triggers one shared `/auth/refresh` (`refreshAccessToken`, single-flight) and retries the request; only a refresh rejected with 400/401/403 (or a missing token) clears storage and redirects to `/login` — a network error, timeout or 5xx keeps the session (#75). `websocket-client` uses the same refresh: `beforeConnect` calls `getFreshAccessToken()` (refreshes when the token expires within 30 s), and a rejected CONNECT refreshes once then reconnects; a second consecutive rejection stops at `ERROR` (#74). If that refresh fails for a non-auth reason (network, timeout, 5xx), it schedules a reconnect after 5 s · 2^n (max 60 s, reset on connect, cancelled by `disconnect()`) (#84); `beforeConnect` getting no token (session over) ends at `DISCONNECTED`, so the next `subscribe()` after logging in again connects (#85). Responses use the `BaseResponse` shape, so the payload is in `.data.data`.
- Server state is mostly `useState` + `useEffect` calling `<feature>Api.*` (24 of 26 files that call the API); TanStack React Query is used only in `chat`. Realtime uses `shared/lib/websocket-client.ts` and `shared/hooks/useWebSocket.ts` (STOMP), with per-feature hooks such as `features/task/hooks/useTaskWebSocket.ts`.
- `vite.config.ts` defines `global: 'window'`, which `sockjs-client` needs (it is still in `package.json` but no file in `src` imports it; check before removing either). Keep it.

**i18n is mandatory for UI text** (`docs/TnTask_i18n_Guide.md`). Never hard-code display strings. Use `const { t } = useTranslation(['task', 'common'])` with `t('ns:key.path', 'Vietnamese fallback')`. Every key must exist in both `src/i18n/locales/vi/<ns>.json` and `en/<ns>.json`. Keys are dot-separated; each segment starts with a lowercase letter and joins words in camelCase (`feature.section.actionName`), and keys named after an enum value keep its case (C-FE-10). Fixed enum labels go through a central mapper such as `shared/utils/taskStatusLabel.ts`. Dates use `getDateLocale(i18n.language)` (`shared/utils/dateLocale.ts`), relative times `formatRelativeTime` (`shared/utils/relativeTime.ts`). Error/success banners keep a `UiMessage` in state (`shared/utils/uiMessage.ts`: `uiKey`, `uiError`, rendered with `formatUiMessage(t, m)`), never an already-translated string, so they follow a language switch (#88). English plurals use i18next `_one` keys (only in `en/`; `check:i18n` ignores plural suffixes). Run `npm run check:i18n` after adding keys: it also flags hard-coded JSX text and `title`/`placeholder`/`aria-label`/`alt`/`label` strings in the scanned features (a single lowercase word is treated as a Material Symbols icon name).

UI styling follows a "warm minimal brown" look (the old mockup folder was removed from the repo, see commit `edb2b7b`). Repo-local design skills are in `.agents/skills/`.

## Triển khai

Site chạy tại `https://tntask.duckdns.org` (AWS EC2 t3.small, Docker Compose `docker-compose.prod.yml`: Caddy HTTPS → Nginx → backend → postgres/redis, một origin). Image được `release.yml` build và đẩy lên GHCR khi push `main` (cách tay từ laptop: `docs/DEPLOY_RUNBOOK.md` bước C), VM chỉ `pull`. Lệnh deploy: `docs/DEPLOY_RUNBOOK.md`; tài nguyên AWS: `docs/AWS_RESOURCES.md`; hướng dẫn tổng quan: `docs/DEPLOYMENT_FREE_GUIDE.md`. Kế hoạch theo phiên: `TnTask_Deploy_Plan.md` (D1–D4) → `TnTask_CICD_Plan.md` (C1–C3) → `TnTask_Backup_Plan.md` (B1–B3). Biến môi trường prod: `.env.example` (gốc repo). Khi đổi `FRONTEND_URL` phải khớp `https://<domain>`, nếu không REST/WebSocket bị 403.

Giới hạn tần suất: Nginx theo IP (`deploy/nginx/nginx.conf`) + backend theo user/email bằng Redis (`common/ratelimit`, biến `RATE_LIMIT_*`); vượt thì 429 + `Retry-After`; cách nới/gỡ khoá ở `docs/DEPLOY_RUNBOOK.md` mục "Rate limit".

## Backup & khôi phục

`deploy/scripts/backup.sh` (pg_dump + uploads, xoay vòng, mã hoá `age` + đẩy S3 nếu có `BACKUP_S3_BUCKET`; cron hằng đêm `deploy/cron/tntask-backup`; `deploy.sh` gọi `--tag pre-deploy` và dừng nếu lỗi). `deploy/scripts/restore.sh` mặc định khôi phục vào DB mới, đè DB đang chạy phải có `--live --yes-overwrite-live`. Tình huống và lệnh đã diễn tập: `docs/RUNBOOK.md`; thiết lập S3/age: `deploy/aws/README.md`. Khoá riêng age không bao giờ nằm trên VM. `docker compose down -v` xoá DB, không dùng trên VM.

## CI/CD

- `ci.yml`: test backend, build + i18n + ESLint (0 cảnh báo) + `npm audit` mức cao frontend, `quality-backend` (Checkstyle + PMD), `convention` (`scripts/check-convention.sh` + `scripts/check-doc-refs.sh`; `ConventionArchTest` runs in `backend`), `secrets` (gitleaks toàn lịch sử, bỏ qua theo `.gitleaksignore`), docker build (gọi lại từ `release.yml`). `release.yml`: push `main` → CI → đẩy image GHCR (tag sha 7 ký tự + `latest`) → gọi `deploy.yml`. `deploy.yml` (cũng chạy tay bằng `workflow_dispatch` + `image_tag` để rollback/triển khai lại tag cũ): SSH vào VM, đồng bộ compose + `deploy/`, chạy `deploy/scripts/deploy.sh <tag>`, smoke test qua URL công khai, lỗi thì chạy `rollback.sh` (về `.last_good_tag`).
- Environment `production` cần secrets `DEPLOY_HOST`, `DEPLOY_USER`, `DEPLOY_SSH_KEY` (key riêng cho CI), `DEPLOY_KNOWN_HOSTS` và variable `DEPLOY_DOMAIN`.
- **Migration Flyway phải tương thích ngược một phiên bản**: rollback chỉ đổi image, không hoàn tác schema. Migration phá huỷ (drop/rename cột, bảng) cần backup thủ công trước và tách làm 2 lần release.

## Git

Feature branches (`feat/*`) are merged into `develop`; `main` is the release branch.
