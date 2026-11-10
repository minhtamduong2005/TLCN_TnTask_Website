# Module admin (SRS 3.12) — backend + `tntask-frontend/src/features/admin`

System-administrator console. No entities of its own: it reads/writes `User`, `Workspace`, `Project` and membership rows directly through other modules' repositories (it does not go through their services).

## Permissions
`AdminController` is annotated `@PreAuthorize("hasRole('SYSTEM_ADMIN')")` at class level — the only use of method security in the app. `systemRole` is reloaded from the DB on every request (`JwtAuthenticationFilter`), so promoting/demoting takes effect immediately. SRS 3.12.4: admins see only metadata (names, roles, counts), never task/chat/meeting content — the API respects that.

## Behaviors
- **Overview** (FR-ADMIN-04): user counts (total, ACTIVE, LOCKED, SYSTEM_ADMIN), non-deleted workspaces, non-deleted projects (total / ACTIVE / ARCHIVED), and `taskRepository.count()` (all rows, including soft-deleted tasks).
- **Users** (FR-ADMIN-01): search by name/email (`LOWER ... LIKE`), filter `status`, `role`; page size 1..100. Each row runs 2 count queries (active workspaces, active projects). Detail adds every workspace/project membership row (any status) as a read-only audit list.
- **Lock/unlock** (FR-ADMIN-02) and **change system role**: just set the field; cannot target yourself. Lock blocks the HTTP filter and new WebSocket CONNECTs (`WebSocketAuthInterceptor`), but memberships, assignments and already-open WS sessions are untouched. No audit log, no notification (only `log.info`).
- **Delete user** (FR-ADMIN-03): cannot delete yourself or a user who is the sole ACTIVE OWNER of any workspace (`findWorkspaceIdsWhereUserIsSoleOwner`, which does not exclude deleted workspaces). Hard-deletes their project/workspace member rows, then the user; any `ON DELETE RESTRICT` FK (task assignee, chat sender, meeting organizer or participant — invitees too, activity log) raises `DataIntegrityViolationException`, which is turned into a 400 telling the admin to lock instead, and the whole transaction rolls back. In practice only accounts with no history can be deleted. Rows that go with the user: notifications, chat mentions, invitations they sent (`CASCADE`); subtask `assignee_id` → `NULL`.
- **Workspaces / projects**: paged lists (default size 15) with keyword, `suspended` filter and, for projects, `workspaceId`; deleted rows excluded (projects are filtered by their own `deletedAt` only). Each row runs owner/member/project/task count queries. `PATCH .../suspension` `{suspended, reason}` sets or clears `suspendedAt` + `suspensionReason` (default reason "Quản trị viên hệ thống tạm đình chỉ"). What suspension actually blocks is decided in `TaskService.checkProjectActive` / `SprintService.checkProjectActive` (see workspace and task notes); no other module reads `suspendedAt`, and no non-admin frontend shows it.
- Lists return Spring `Page<T>` serialized as-is (`content, totalElements, totalPages, size, number, first, last, empty`).

## Endpoints (`/admin`)
`GET /overview`, `GET /users`, `GET /users/{id}`, `PATCH /users/{id}/status` `{status}`, `PATCH /users/{id}/role` `{systemRole}`, `DELETE /users/{id}`, `GET /workspaces`, `PATCH /workspaces/{id}/suspension`, `GET /projects`, `PATCH /projects/{id}/suspension`.

## Frontend
- `api/adminApi.ts` 1:1; `types/index.ts` has `PageResponse<T>` matching Spring's page JSON. Routes under `/admin` wrapped by `AdminGuard`, which checks `systemRole === 'SYSTEM_ADMIN'` from the stored user, refreshes it via `/auth/me`, and offers logout otherwise. Pages: `AdminOverviewPage`, `AdminUsersPage` (+ `AdminUserAuditModal`), `AdminWorkspacesPage` (workspaces and their projects), shared confirm/feedback modals. Uses i18n.

Phụ thuộc: auth: `UserRepository.searchUsers / countByStatus / countBySystemRole`; workspace: `WorkspaceRepository.searchWorkspacesForAdmin / findByIdAndDeletedAtIsNull`, `WorkspaceMemberRepository.findAllByUserIdWithWorkspace / findWorkspaceIdsWhereUserIsSoleOwner / findFirstByWorkspaceIdAndRoleAndStatus / count*`; project: `ProjectRepository.searchProjectsForAdmin / findByIdAndDeletedAtIsNull / count*`, `ProjectMemberRepository.findAllByUserIdWithProject / count*`; task: `TaskRepository.count / countByProjectIdAndDeletedAtIsNull`.

Được dùng bởi: no backend module calls `AdminService`; its suspension fields (`Workspace/Project.suspendedAt, suspensionReason`) are read by task: `TaskService.checkProjectActive`, sprint: `SprintService.checkProjectActive`; user lock (`UserStatus.LOCKED`) is enforced by common: `JwtAuthenticationFilter` and config: `WebSocketAuthInterceptor`; frontend: `app/router.tsx` (`/admin/*` routes).
