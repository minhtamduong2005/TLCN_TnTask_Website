# Module workspace (SRS 3.2) — backend + `tntask-frontend/src/features/workspace`

## Data
- `Workspace`: `name`, `description`, `avatarUrl`, `deletedAt` (soft delete), `suspendedAt` + `suspensionReason` (set by system admins, V6).
- `WorkspaceMember`: unique on (workspace, user). `role` is `OWNER | PROJECT_MANAGER | PROJECT_MEMBER`; `status` is `ACTIVE | REMOVED`. Leaving or being removed only flips `status`, and re-joining reactivates the same row.
- `WorkspaceInvitation`: `email`, `role`, `token` (random UUID), `status` (`PENDING | ACCEPTED | REJECTED | EXPIRED`), `expiresAt` (7 days), `invitedBy`.

## Permissions (`WorkspaceSecurityService`)
`requireActiveMember` / `requireOwnerOrManager` / `requireOwner` throw 403; `getRole` returns null for non-members. `requireActiveMember` (and so `requireOwnerOrManager` / `requireOwner`) first checks `WorkspaceRepository.existsByIdAndDeletedAtIsNull` and throws 404 "Không gian làm việc không tồn tại hoặc đã bị xóa" for a deleted workspace (BR-WS-04), so every workspace-level endpoint (project list, members, invitations, workspace meetings) is blocked. `getRole` does not check `deletedAt`. None of them look at `suspendedAt`; suspension is checked separately by `requireNotSuspended(workspaceId)` / `requireNotSuspendedForUpdate(workspaceId)` (see Rules).

| Action | Who |
|---|---|
| view workspace and members | active member |
| update workspace, invite, list pending invites | OWNER or PROJECT_MANAGER |
| change a member's role, delete workspace | OWNER |
| remove member | OWNER (anyone); PROJECT_MANAGER (only `PROJECT_MEMBER`s) |
| create a project in the workspace | OWNER or PROJECT_MANAGER (`ProjectService.createProject` calls `requireOwnerOrManager`; `ProjectSecurityService.canCreateProjectInWorkspace` exists but is unused) |

The workspace role also matters at project level: an OWNER is treated as `PROJECT_MANAGER` in every project of the workspace, even without a project-member row (BR-ACL-04). See `ProjectSecurityService`.

## Rules
- Creating a workspace makes the creator `OWNER`. More than one OWNER is allowed (via change-role). BR-WS-01/02: you cannot demote, remove, or leave as the **last** active OWNER.
- BR-WS-03, on remove or leave: in the same transaction, the member's unfinished tasks in the workspace get `needs_reassignment=true` (V4), and the user is removed as assignee from unfinished tasks and subtasks (`TaskRepository.markNeedsReassignmentByUserInWorkspace`, `TaskAssigneeRepository.deleteUncompletedByUserIdAndWorkspaceId`, `SubtaskRepository.unassignUncompletedByUserIdAndWorkspaceId`).
- Invitations:
  - You cannot invite someone as OWNER, or an email that is already an active member.
  - Re-inviting an email with a pending invite reuses that invite: the role is updated, and the token and expiry are regenerated.
  - Sending the email is best-effort: errors are logged and not thrown.
  - Accepting requires being logged in with the **same email** as the invite. An expired invite is marked `EXPIRED` when someone tries to accept it. Accepting reactivates an old `REMOVED` row with the invite's role; the user's `project_member` rows stay `REMOVED` (set on remove/leave), so a PM must add them back to each project.
  - Invites of a deleted workspace are hidden from `/invitations/me` and cannot be accepted.
  - The invitee sees pending invites in the app (`GET /workspaces/invitations/me`, `PendingInvitationsBanner`) or opens the email link `/workspace/invitations/:token/accept`.
- Remove/leave also sets every ACTIVE `project_member` row of that user in the workspace's projects (deleted ones included) to `REMOVED` (`ProjectMemberRepository.removeAllActiveByUserIdAndWorkspaceId`, #2), and after commit closes the user's WebSocket sessions that subscribed to any project of the workspace (`WebSocketSessionRegistry.closeUserWorkspaceSessions`, #50). Migration V7 cleaned rows left over from before. `ProjectSecurityService` still never checks workspace membership; it relies on this cascade.
- `changeMemberRole` applies only to `ACTIVE` rows: a `REMOVED` row returns 400 "Không thể thay đổi vai trò của thành viên không còn hoạt động" (#52). A real change notifies the member `WORKSPACE_ROLE_CHANGED` (#45).
- `inviteMember` also sends an in-app `WORKSPACE_INVITATION` (resource = invitation id) when the email belongs to a registered user (#45).
- Update: `description` null clears it; `avatarUrl` null keeps the old value, an empty or blank string clears it, anything else is trimmed and saved (#51). `WorkspaceSettingsPage` sends `avatarUrl.trim()` (possibly `""`).
- Delete is a soft delete of the workspace row only (owner only). Its projects and their data become unreachable (BR-WS-04): `requireActiveMember` returns 404 and `ProjectSecurityService.getAccessibleProject` rejects projects of a deleted workspace. After commit, every user's WebSocket session subscribed to any project of the workspace is closed (`WebSocketSessionRegistry.closeWorkspaceSessions`, #50).
- Suspension = read-only (#8): `ProjectSecurityService.requireWritable` (project or workspace suspended, or `ARCHIVED`) guards every project-scoped write in project, task, sprint, chat, ai and meeting, and `createProject` checks `requireWorkspaceNotSuspended`. Read paths ignore it, and suspension does not close WebSocket sessions.
- Workspace-level writes are blocked too (#60): `WorkspaceSecurityService.requireNotSuspended(workspaceId)` (native `WorkspaceRepository.lockSuspensionState`, `FOR SHARE`, projection `WorkspaceSuspensionState`; empty → 404; suspended → 403 "Không gian làm việc đang bị Quản trị viên hệ thống tạm đình chỉ: <lý do>", default "Vi phạm quy định"), `@Transactional(propagation = MANDATORY)`. Called by `inviteMember`, `acceptInvitation`, `changeMemberRole`, `removeMember`, `leaveWorkspace`; `updateWorkspace` and `deleteWorkspace` use `requireNotSuspendedForUpdate` (`FOR UPDATE`, they update the row itself). `rejectInvitation` is still allowed. The admin's suspension `UPDATE` waits for in-flight writes, and later writes see it. `Workspace` is `@DynamicUpdate` (only changed columns are written), so a stale entity cannot undo a concurrent delete or suspension.
- This module writes no activity log, sends no notifications and pushes no WebSocket messages.

## Frontend
- `WorkspaceContext` (`useWorkspace`) holds the workspace list, the active workspace (`localStorage` key `tntask_active_workspace_id`, which falls back to the first workspace) and `isOwner`/`isManager` from `myRole`. It refetches on the window event `tntask_auth_changed`. Most pages are scoped to the active workspace from this context rather than taking a URL param.
- `components/bento/*` are the dashboard widgets on `HomePage`; they read data from the task, sprint and AI modules. `CommandPaletteModal` is the global quick search/command UI. `BentoPulseDashboard` shows the AI suggestions of the latest meeting **with a transcript** of the selected project (`meetingApi.getProjectMeetings(targetProject.id)`, first with `hasTranscript`), and reloads that project's tasks after a conversion (#53).
- `useWorkspace` is used only inside this feature; `App.tsx` mounts the provider. Other features get `workspaceId` as props from `HomePage`.

Phụ thuộc: auth: UserRepository.findById/findByEmail, EmailService.sendWorkspaceInvitationEmail; notification: NotificationService.createNotification (invite, role change); project: ProjectMemberRepository.removeAllActiveByUserIdAndWorkspaceId; config: WebSocketSessionRegistry.closeUserWorkspaceSessions (remove/leave), WebSocketSessionRegistry.closeWorkspaceSessions (deleteWorkspace); task: TaskRepository.markNeedsReassignmentByUserInWorkspace, TaskAssigneeRepository.deleteUncompletedByUserIdAndWorkspaceId, SubtaskRepository.unassignUncompletedByUserIdAndWorkspaceId.

Được dùng bởi: project: WorkspaceSecurityService.getActiveOwnerIds (ProjectSecurityService.getUserIdsWithProjectAccess, #58), WorkspaceSecurityService.requireNotSuspended (ProjectSecurityService.requireWorkspaceNotSuspended → createProject, #60), WorkspaceSecurityService.requireActiveMember/requireOwnerOrManager/getRole (getRole backs ProjectSecurityService.isWorkspaceOwner, so every project-scoped check in sprint, task, chat, meeting, ai, dashboard, activitylog goes through it), WorkspaceMemberRepository.findByWorkspaceIdAndUserIdAndStatus, WorkspaceRepository.findByIdAndDeletedAtIsNull, Workspace entity; meeting: WorkspaceSecurityService.requireActiveMember/getRole, WorkspaceRole; project: Workspace.isSuspended/getSuspensionReason (ProjectSecurityService.precheckWritable, ProjectDetailResponse.suspended); admin: WorkspaceMemberRepository.findByWorkspaceIdAndStatus (suspension notifications), WorkspaceRepository.searchWorkspacesForAdmin/findByIdAndDeletedAtIsNull/countByDeletedAtIsNull/save, WorkspaceMemberRepository.findWorkspaceIdsWhereUserIsSoleOwner (non-deleted workspaces only, #47)/findAllByUserIdWithWorkspace/deleteAllByUserId/findFirstByWorkspaceIdAndRoleAndStatus/findByWorkspaceIdInAndRoleAndStatusWithUser/countByUserIdAndStatus/countByWorkspaceIdAndStatus/countActiveGroupedByUserIdIn/countActiveGroupedByWorkspaceIdIn; auth: WorkspaceRole; frontend: app/App.tsx (WorkspaceContext), app/router.tsx (HomePage, WorkspaceSettingsPage, AcceptInvitationPage), features/project/components/AddProjectMemberModal (workspaceApi.getMembers, workspace/types).
