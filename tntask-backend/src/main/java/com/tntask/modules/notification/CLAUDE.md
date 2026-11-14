# Module notification (SRS 3.10) — backend + `tntask-frontend/src/features/notification`

A passive sink: other modules call `NotificationService.createNotification(userId, type, title, content, resourceType, resourceId)`. This module creates no notifications by itself.

## Data
- `Notification` (does not extend `BaseEntity`): `userId` (raw UUID, FK `ON DELETE CASCADE`), `type` and `resourceType` are free **strings** (no enum), `title`, `content` (TEXT, NOT NULL), `isRead`, `createdAt`, `resourceId`. Index `(user_id, is_read)`. No `projectId`/`workspaceId` column, no delete, no expiry.
- `title`/`content` are composed by the caller and copy business text (task title, message content, meeting title), not just a reference.

## Types sent today
| type | sender | resourceType |
|---|---|---|
| `TASK_ASSIGNED` | `TaskService.createTask / updateTaskAssignees` | `TASK` |
| `TASK_STATUS_CHANGED` | `TaskService.updateTaskStatus` | `TASK` |
| `TASK_DEADLINE_APPROACHING` | `TaskDeadlineScheduler` (dedup with `existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter`) | `TASK` |
| `CHAT_MENTION` | `ChatServiceImpl.sendMessage` | `CHAT_MESSAGE` |
| `TASK_OVERDUE` | `TaskDeadlineScheduler.scanAndNotifyOverdue` (once per user and task, `existsByUserIdAndTypeAndResourceId`; in-app only) | `TASK` |
| `MEETING_INVITATION` | `MeetingServiceImpl.createMeeting / updateMeeting` (new invitees) | `MEETING` |
| `MEETING_CANCELLED`, `MEETING_ENDED` | `MeetingServiceImpl.cancelMeeting / endMeeting` (every participant except the actor) | `MEETING` |
| `MEETING_STARTING_SOON` | `meeting/scheduler/MeetingReminderScheduler` (once per user and meeting) | `MEETING` |
| `AI_SUGGESTION_PENDING` | `AiExtractionServiceImpl` after an extraction saves ≥1 `PENDING` suggestion; one per manager (`ProjectSecurityService.getManagerUserIds`) except the actor | `CHAT_MESSAGE` / message id, or `MEETING` / meeting id |
| `PROJECT_MEMBER_ADDED` | `ProjectService.addMember` | `PROJECT` |
| `PROJECT_ROLE_CHANGED` | `ProjectService.updateMemberRole` | `PROJECT` |
| `WORKSPACE_INVITATION` | `WorkspaceInvitationService.inviteMember` (only when the email has an account) | `WORKSPACE_INVITATION` / invitation id |
| `WORKSPACE_ROLE_CHANGED` | `WorkspaceMemberService.changeMemberRole` | `WORKSPACE` |
| `SYSTEM_ROLE_CHANGED`, `ACCOUNT_UNLOCKED` | `AdminServiceImpl.updateSystemRole / updateUserStatus` | `USER` |
| `WORKSPACE_SUSPENDED/UNSUSPENDED` | `AdminServiceImpl.toggleWorkspaceSuspension` (every ACTIVE workspace member) | `WORKSPACE` |
| `PROJECT_SUSPENDED/UNSUSPENDED` | `AdminServiceImpl.toggleProjectSuspension` (`getUserIdsWithProjectAccess`) | `PROJECT` |

FR-NOTI-06 (per-type opt-out) is not implemented.

## Behaviors
- `createNotification` is `@Transactional` (joins the caller's transaction). Recipient missing or `LOCKED` → nothing saved or pushed, returns `null` (#46). Otherwise it saves, then pushes the `NotificationResponse` to `/topic/user/{userId}/notifications` through `common/tx/AfterCommit` — only after the caller commits, nothing on rollback (#45); WS errors are only logged. It does not check membership — callers must. A caller's read-only transaction would not flush the insert, so schedulers that notify run in a normal `@Transactional`.
- List: newest first, `page`/`size` (size capped by `app.notification.max-page-size`, default 50), plus `unreadCount` across all the user's notifications.
- `markAsRead` looks up by `(id, userId)`, so a user can only touch their own. `markAllAsRead` is one bulk UPDATE.
- `NotificationResponse.isRead` carries `@JsonProperty("isRead")` on the field and on the Lombok getter (`@Getter(onMethod_ = ...)`), so REST and WebSocket payloads use **`isRead`**, matching the frontend (#42, `NotificationResponseJsonTest`).

## Endpoints
`GET /notifications?page=&size=`, `PATCH /notifications/{id}/read`, `PATCH /notifications/read-all`. Any authenticated user, own data only.

## Frontend
- `api/notificationApi.ts` (1:1 with endpoints). `hooks/useNotifications.ts`: plain `useState`, loads page 0 size 30 once, subscribes to `/topic/user/{id}/notifications` via the shared `useSubscription` (`WebSocketAuthInterceptor` only allows a user to subscribe to their own id), prepends incoming items (dedup by id) and bumps the unread count; mark-read is optimistic, errors are only logged.
- `NotificationBell` → `NotificationPopover` (all/unread filter) → `NotificationItemView`. `onNavigate(resourceType, resourceId)` is supplied by `HomePage` (switches the sidebar section; `PROJECT` also selects the project) and `ProjectDetailPage` (switches tab). Neither opens the specific task/message/meeting.
- All UI strings go through the `notification` i18n namespace (`badge.*`, `bell.*`, `popover.*`, `item.*`); relative times use the shared `shared/utils/relativeTime.ts` (`formatRelativeTime`, keys `common:time.*`) (#45, Phiên 9d). `title`/`content` are composed by the backend in Vietnamese and shown as is. `HomePage.handleNotificationNavigate` sends `WORKSPACE` / `WORKSPACE_INVITATION` to the overview (where `PendingInvitationsBanner` is).

Phụ thuộc: auth: `UserRepository.findById` (recipient status); common: `tx/AfterCommit`; `SimpMessagingTemplate`.

Được dùng bởi: task: `NotificationService.createNotification` (`TaskService.createTask / updateTaskStatus / updateTaskAssignees`), `TaskDeadlineScheduler` (`createNotification` + `NotificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter`); chat: `ChatServiceImpl.sendMessage`; meeting: `MeetingServiceImpl.createMeeting / updateMeeting / cancelMeeting / endMeeting`, `MeetingReminderScheduler` (+ `NotificationRepository.existsByUserIdAndTypeAndResourceId`); project: `ProjectService.addMember / updateMemberRole`; ai: `AiExtractionServiceImpl` (`AI_SUGGESTION_PENDING`); workspace: `WorkspaceInvitationService.inviteMember`, `WorkspaceMemberService.changeMemberRole`; admin: `AdminServiceImpl`; task scheduler also `existsByUserIdAndTypeAndResourceId` (overdue); frontend workspace: `HomePage` (`NotificationBell` + `handleNotificationNavigate`); frontend project: `ProjectDetailPage` (`NotificationBell`, `onNavigate` → tab).
