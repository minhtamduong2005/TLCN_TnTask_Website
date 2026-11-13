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
| `MEETING_INVITATION` | `MeetingServiceImpl.createMeeting` | `MEETING` |
| `PROJECT_MEMBER_ADDED` | `ProjectService.addMember` | `PROJECT` |

Not sent although SRS FR-NOTI-01 lists them: new AI suggestion pending (PM only), meeting about to start, workspace invitation, role change (`PROJECT_ROLE_CHANGED` exists only in the frontend type), task overdue. FR-NOTI-06 (per-type opt-out) is not implemented.

## Behaviors
- `createNotification` is `@Transactional` (joins the caller's transaction), saves, then pushes the `NotificationResponse` to `/topic/user/{userId}/notifications`. The push happens before the caller commits; WS errors are only logged. The service never checks that the recipient is a member of anything — callers must.
- List: newest first, `page`/`size` (size capped by `app.notification.max-page-size`, default 50), plus `unreadCount` across all the user's notifications.
- `markAsRead` looks up by `(id, userId)`, so a user can only touch their own. `markAllAsRead` is one bulk UPDATE.
- `NotificationResponse.isRead` carries `@JsonProperty("isRead")` on the field and on the Lombok getter (`@Getter(onMethod_ = ...)`), so REST and WebSocket payloads use **`isRead`**, matching the frontend (#42, `NotificationResponseJsonTest`).

## Endpoints
`GET /notifications?page=&size=`, `PATCH /notifications/{id}/read`, `PATCH /notifications/read-all`. Any authenticated user, own data only.

## Frontend
- `api/notificationApi.ts` (1:1 with endpoints). `hooks/useNotifications.ts`: plain `useState`, loads page 0 size 30 once, subscribes to `/topic/user/{id}/notifications` via the shared `useSubscription` (`WebSocketAuthInterceptor` only allows a user to subscribe to their own id), prepends incoming items (dedup by id) and bumps the unread count; mark-read is optimistic, errors are only logged.
- `NotificationBell` → `NotificationPopover` (all/unread filter) → `NotificationItemView`. `onNavigate(resourceType, resourceId)` is supplied by `HomePage` (switches the sidebar section; `PROJECT` also selects the project) and `ProjectDetailPage` (switches tab). Neither opens the specific task/message/meeting.
- Components hard-code Vietnamese strings (no `useTranslation`).

Phụ thuộc: none (only `SimpMessagingTemplate`).

Được dùng bởi: task: `NotificationService.createNotification` (`TaskService.createTask / updateTaskStatus / updateTaskAssignees`), `TaskDeadlineScheduler` (`createNotification` + `NotificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter`); chat: `ChatServiceImpl.sendMessage`; meeting: `MeetingServiceImpl.createMeeting`; project: `ProjectService.addMember`; frontend workspace: `HomePage` (`NotificationBell` + `handleNotificationNavigate`); frontend project: `ProjectDetailPage` (`NotificationBell`, `onNavigate` → tab).
