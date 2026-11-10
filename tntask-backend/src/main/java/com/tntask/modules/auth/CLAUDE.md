# Module auth (SRS 3.1) — backend + `tntask-frontend/src/features/auth`

## Data
- `User` (table `"user"`, quoted because `user` is reserved in Postgres): `email` unique and always stored trimmed and lowercased, `passwordHash` NOT NULL, `fullName`, `avatarUrl`, `status` (`ACTIVE | LOCKED`), `systemRole` (`USER | SYSTEM_ADMIN`). There is no email verification and no soft delete.
- Google sign-up creates the user with a random BCrypt password, so Google users must go through forgot-password to get a usable password.

## Tokens (`common/security/JwtTokenProvider`)
All tokens are HS256 JWTs signed with the same key (`JWT_SECRET`, base64). `JWT_SECRET` is required: there is no default, and startup fails with `IllegalStateException` if it is empty or decodes to fewer than 32 bytes.
- access: `sub`=userId, claims `email`, `role` and `type=ACCESS`, lifetime `JWT_EXPIRATION` (24h). Tokens issued before the `type` claim existed are still accepted as access tokens until they expire.
- refresh: `sub`, `type=REFRESH`, lifetime 7 days. `/auth/refresh` returns a new access token and **reuses the same refresh token** (no rotation).
- password reset: `type=PASSWORD_RESET`, `ph` = first 16 chars of the current BCrypt hash, 15 min. A token becomes one-time because changing the password changes the hash prefix, so there is no token table.

`JwtAuthenticationFilter` reads the token from `Authorization: Bearer`; the `?token=` query param is accepted **only** on `GET /chat/attachments/{uuid}/download` (servlet path pattern `QUERY_TOKEN_PATH`), because the download opens in a new tab without headers. It reloads the user from the DB on every request and rejects `LOCKED` users with 401. Because of that, changes to lock state and `systemRole` take effect immediately; the `role` claim in the token is never trusted. `config/WebSocketAuthInterceptor` does the same check once, on STOMP CONNECT (`CustomUserDetailsService.loadUserById`). Both call `TokenProvider.validateAccessToken` (signature + expiry + `type` null or `ACCESS`), so refresh and password-reset tokens are rejected; `/auth/refresh` calls `validateRefreshToken` (`type=REFRESH`). `validateToken` (signature + expiry only) is internal to `JwtTokenProvider`.

## Rules
- Login, refresh, profile updates, password changes and avatar changes all reject `LOCKED` users. Forgot-password silently does nothing for unknown or locked emails (OWASP: don't reveal whether an account exists).
- Password complexity (SRS 7.1) is checked in the service for change/reset (`validatePasswordComplexity`: at least 8 chars, upper, lower, digit). Registration only checks `@Size(min = 6)` in `RegisterRequest`, so it is weaker than SRS 7.1.
- Profile: only `fullName` and `avatarUrl` can be changed. For `avatarUrl`: null = keep, "" = remove. Avatar upload: max 5MB, goes to Cloudinary (`CloudinaryService`), and the old image is deleted first.
- `EmailServiceImpl` is `@Async`. If `SPRING_MAIL_USERNAME` is empty, it logs the link (reset or workspace invite) instead of sending.
- Google login (`GoogleAuthService`) validates the ID token through Google's `tokeninfo` endpoint, requires `email_verified`, and checks `aud` **only if `GOOGLE_CLIENT_ID` is set** on the backend.

## Endpoints (`/auth/**` is `permitAll` in SecurityConfig, including `/auth/me*`)
`POST register | login | google | refresh | forgot-password | reset-password`, `GET /me`, `PUT /me/profile`, `PUT /me/password`, `POST|DELETE /me/avatar`.

## Frontend
- `authApi.saveAuthSession(auth, rememberMe)` writes `tntask_access_token`, `tntask_refresh_token` and `tntask_user` to localStorage (remember me) or sessionStorage, and clears the other storage. It dispatches the window event `tntask_auth_changed`, which `WorkspaceContext` listens to.
- `authApi.refresh` exists but nothing calls it. When the access token expires, `api-client` gets a 401 and logs the user out.
- Other features read the session through `authApi.getStoredUser` / `isAuthenticated` / `clearAuthSession`, and every `features/*/api` imports `BaseResponse` from `auth/types`.

Phụ thuộc: workspace: WorkspaceRole (in `EmailService.sendWorkspaceInvitationEmail`).

Được dùng bởi: common/security: CustomUserDetailsService (UserRepository.findById/findByEmail, used by JwtAuthenticationFilter and WebSocketAuthInterceptor); workspace: UserRepository.findById/findByEmail, EmailService.sendWorkspaceInvitationEmail; project, sprint, task, chat, meeting, activitylog: UserRepository.findById, User entity; task: EmailService.sendTaskDeadlineReminderEmail (TaskDeadlineScheduler); chat: CloudinaryService.uploadFile/downloadFile/isTrustedFileUrl; admin: UserRepository.searchUsers/count/countByStatus/countBySystemRole/save/delete, UserStatus, SystemRole; frontend: authApi.getStoredUser/isAuthenticated/clearAuthSession (admin, chat, meeting, sprint, notification, workspace, project, landing), auth/types (every features/*/api), auth pages in app/router.tsx.
