# Module task (SRS 3.5 + Kanban 3.6) — backend + `tntask-frontend/src/features/task`

All Task, Subtask, Dependency and Kanban logic is in `TaskService` (one class). `modules/kanban` is an empty placeholder. Deadline reminders are in `scheduler/TaskDeadlineScheduler`.

## Data
- `Task` does **not** extend `BaseEntity`: own UUID id, `@CreationTimestamp/@UpdateTimestamp`. Holds `projectId`/`sprintId` as raw UUID columns (no JPA relations). `sprintId = null` means Backlog. No creator/reporter column.
- `priority` and `status` are **strings**, not the `TaskPriority`/`TaskStatus` enums (those enums exist but are unused). Validation is in `validatePriority` / `validateStatus`; the DB also has `CHECK` constraints on both. Priority defaults to `MEDIUM`, status always starts `TODO`.
- Soft delete via `deletedAt`. Every lookup goes through `findByIdAndDeletedAtIsNull`; the project is resolved with `ProjectSecurityService.getAccessibleProject` (404 if the project or its workspace is deleted). Subtask endpoints return 404 when the parent task is soft-deleted.
- `needsReassignment` (V4) is set by the workspace/project member-removal cleanup (BR-WS-03, BR-PRJ-03) and cleared when a PM saves assignees.
- `TaskAssignee`: composite key `(task_id, user_id)`, many assignees per task. `TaskDependency`: `(task_id, depends_on_task_id)` = "task depends on dependsOnTask".
- `Subtask` extends `BaseEntity`; one optional assignee; status string `TODO | DONE` only. Only 2 levels (BR-TASK-05) — enforced structurally, a subtask has no children.

## Permissions (BR-TASK-01/02)
`isPM` = `ProjectSecurityService.getCurrentUserRole(...) == PROJECT_MANAGER` (workspace OWNER counts as PM). `isAssignee` = row exists in `task_assignee`. Update, status change and create/update/delete subtask first call `requireProjectMember` (#17), so a leftover assignee row on a `DONE` task gives no rights to someone removed from the project.
| Action | Rule |
|---|---|
| Create task | any project member; non-PM may only assign themselves |
| List / detail / list subtasks | `requireProjectMember` |
| Update fields | PM or assignee; only PM may change priority or move between sprints |
| Move task to sprint / Backlog (`moveTaskToSprint`) | PM only |
| Change status | PM or assignee |
| Set assignees | PM only |
| Delete task, add/remove dependency | PM only |
| Create / delete subtask | PM or task assignee |
| Update subtask | PM, task assignee, or the subtask's own assignee |

Every write calls `ProjectSecurityService.requireWritable` (suspended project/workspace → 403, `ARCHIVED` → 400). Reads do not.

## Behaviors
- **Sprint rules** (`validateTargetSprint`, `applySprintChange`): every path that sets `sprintId` (create, update, `moveTaskToSprint`, sprint quick-create, sprint assign/remove) checks that the target sprint belongs to the project and is not `COMPLETED`. A `DONE` task cannot leave a `COMPLETED` sprint (keeps closed sprint stats); a reopened task can. Target equal to the current sprint is a no-op.
- **Create**: sprint rules above. Assignee ids may be user ids or `ProjectMember` row ids (`resolveActiveProjectUser`, which also accepts the workspace owner). Notifies each assignee other than the creator (`TASK_ASSIGNED`). This is the entry point AI `convert-to-task` and sprint quick-create use.
- **List** (`GET /projects/{id}/tasks`): dynamic JPQL with filters `sprintId`, `isBacklog`, `status`, `priority`, `assigneeId` (user id or ProjectMember id), `search` (title `LIKE`). Ordered by `createdAt DESC`.
- **Update**: `UpdateTaskRequest.description / deadline / label / sprintId` are `JsonNullable` (#18, `config/JacksonConfig` registers the module): field absent = unchanged, explicit `null` = clear (`sprintId: null` = Backlog). Blank description/label become `null`. `title`/`priority` are plain strings, `null` = unchanged. `TaskDetailModal` sends explicit `null`.
- **Move to sprint** (`moveTaskToSprint`): used by `SprintService.assignTaskToSprint / removeTaskFromSprint`; logs `TASK_UPDATED` and broadcasts `TASK_UPDATED`.
- **Status** (FR-TASK-08): state machine `ALLOWED_STATUS_TRANSITIONS` (SRS 3.5.4): `TODO → IN_PROGRESS|BLOCKED`, `IN_PROGRESS → TODO|REVIEW|BLOCKED`, `REVIEW → IN_PROGRESS|DONE`, `DONE → IN_PROGRESS`, `BLOCKED → IN_PROGRESS`; same status is allowed; anything else → 400. Frontend mirror: `shared/utils/taskStatusTransitions.ts` (`canTransition` disables buttons in `TaskDetailModal`, `NEXT_QUICK_STATUS` for the Bento quick toggle). Plus soft warnings, returned as `warningMessage` (Vietnamese fallback) plus `warningCode` (`DEPENDENCIES_NOT_DONE` | `SUBTASKS_NOT_DONE`) and `warningParams` (`deps` | `count`) in the response and the WS event (#23), translated on the frontend by `shared/utils/taskWarningLabel.ts`: BR-TASK-04 (moving to `IN_PROGRESS` with unfinished dependencies) and BR-TASK-03 (moving to `DONE` with `TODO` subtasks). Notifies all other assignees (`TASK_STATUS_CHANGED`).
- **Assignees** (FR-TASK-05): applied as a diff. Ids already assigned are kept without a membership check; new ids must be active members (others skipped silently); omitted rows are deleted, except on a `DONE` task where rows of users no longer active are always kept (history). Only newly added users (not the actor) get `TASK_ASSIGNED`. Clears `needsReassignment`.
- **Delete**: soft delete; dependency rows in both directions are hard-deleted. Subtasks and assignees stay.
- **Dependency**: same project only; rejects self, duplicates and any cycle (iterative DFS `wouldCreateCycle` over `findDependsOnTaskIdsByTaskId`, with `visited`). Add/remove log `TASK_UPDATED` and broadcast `TASK_UPDATED`; removing a missing dependency → 404.
- **Subtasks**: create/update/delete broadcast `TASK_UPDATED` for the parent task (subtask counts on cards). Activity actions `SUBTASK_CREATED`, `SUBTASK_STATUS_CHANGED` (used for any subtask update), `SUBTASK_DELETED`.
- Response mapping hides assignees who are no longer ACTIVE project members, except on `DONE` tasks/subtasks. `isOverdue` = deadline before `LocalDate.now()` and not `DONE`. Lists go through `toTaskResponses(List<Task>)` (#24), which runs a fixed number of queries for the whole list: assignees (`findByTaskIdInWithUser`), ACTIVE members once per project (`ProjectMemberRepository.findActiveUserIdsByProjectId`), subtask counts (`countTotalAndDoneByTaskIdIn`), dependency counts (`countByTaskIdIn`), sprint names (`findAllById`). A single task (WS event) uses the same path with one element. `loadVisibleAssignees(Collection<Task>)` is public for `SprintService`.

## Realtime (FR-KANBAN-03)
`broadcastTaskEvent` sends `TaskWebSocketEvent` to `/topic/projects/{projectId}/tasks` (note plural `projects`). `WebSocketAuthInterceptor` checks project membership on SUBSCRIBE to this topic (`PROJECT_TASKS_TOPIC_PATTERN`), and rejects any other `/topic/**` that matches no known pattern. Event types: `TASK_CREATED`, `TASK_UPDATED`, `STATUS_UPDATED`, `ASSIGNEES_UPDATED`, `TASK_DELETED`; payload carries a full `TaskResponse` (except delete) plus `updatedByUserId`, `warningMessage`, `warningCode`, `warningParams`. Sent from create, update, move-to-sprint, status, assignees, delete, dependency add/remove and subtask create/update/delete.

## Activity log & notifications
Actions: `TASK_CREATED`, `TASK_UPDATED`, `TASK_STATUS_CHANGED`, `TASK_ASSIGNED`, `TASK_DELETED`, plus the subtask ones above. Notification types: `TASK_ASSIGNED`, `TASK_STATUS_CHANGED`, `TASK_DEADLINE_APPROACHING`.

## Deadline scheduler
`TaskDeadlineScheduler` (cron `app.scheduling.deadline-reminder.cron`, hourly by default) finds non-`DONE` tasks with deadline between today and today + ceil(hoursAhead/24) days whose project is not deleted, archived or suspended and whose workspace is not deleted or suspended (#19). Projects (`findAllById`) and assignees (`findByTaskIdInWithUser`) are loaded once per scan (#58). For each assignee who is still an ACTIVE project member or the workspace OWNER (`ProjectSecurityService.getUserIdsWithProjectAccess`, cached per project), it sends an in-app notification and an email, unless one of the same type for the same task was sent within `cooldown-hours`.

## Frontend
- `api/taskApi.ts` maps one-to-one to the endpoints; components call it directly with `useState` (no React Query).
- `hooks/useTaskWebSocket.ts` is a hand-written STOMP client over native WebSocket on `/api/v1/ws-raw` (not the shared `websocket-client.ts`), with auto-reconnect using exponential backoff (`min(3500 * 2^attempt, 60000)` ms, reset on `CONNECTED`). An `ERROR` frame from the server (e.g. not a member) stops reconnecting until the hook remounts. Used by `KanbanBoardView` and `TaskManagementView`, which apply each event with `utils/taskEventReducer.ts` `applyTaskEvent(prev, event, filters)` (#23): a task that matches the active filters (sprint `ALL`/`BACKLOG`/id, status, priority, assignee `userId`, title search) is upserted, one that no longer matches is removed, `TASK_DELETED` removes, an event without `task` triggers a refetch. Also used by `features/sprint/SprintProgressCard` (#14).
- `KanbanBoardView`: native HTML5 drag-and-drop, client-side `canDrag` (PM or assignee, not archived), optimistic status update with rollback on error, shows the soft warning (`taskWarningLabel`) as an alert. `WorkspaceKanbanPage` / `WorkspaceTaskPage` wrap it with a project picker; `WorkspaceQuickCreateTaskModal` creates through `createTask`.
- `types/index.ts`: `TaskItem`, `TaskDetail`, payloads; `isTaskOverdue` reads `isOverdue`/`overdue` (the DTO serializes both) and falls back to comparing the deadline with today.

## Endpoints
`POST/GET /projects/{projectId}/tasks`, `GET/PUT/DELETE /tasks/{taskId}`, `PATCH /tasks/{taskId}/status`, `PUT /tasks/{taskId}/assignees`, `POST/DELETE /tasks/{taskId}/dependencies/{dependsOnTaskId}`, `POST/GET /tasks/{taskId}/subtasks`, `PUT/DELETE /subtasks/{subtaskId}`.

Phụ thuộc: sprint: `SprintRepository.findById / findByIdAndProjectId / findAllById`, `SprintStatus`; project: `ProjectSecurityService.getAccessibleProject / requireWritable / requireProjectMember / requireProjectManager / getCurrentUserRole / isWorkspaceOwner / getUserIdsWithProjectAccess` (scheduler), `ProjectRepository.findAllById` (scheduler only), `ProjectMemberRepository` (incl. `findActiveUserIdsByProjectId`); auth: `UserRepository`, `EmailService.sendTaskDeadlineReminderEmail` (scheduler); notification: `NotificationService.createNotification`, `NotificationRepository.existsByUserIdAndTypeAndResourceIdAndCreatedAtAfter` (scheduler cooldown); activitylog: `ActivityLogService.log`; frontend: `features/sprint` (`sprintApi`, types), `features/chat/TaskDiscussionTab`, `features/activitylog/TaskActivityHistoryTab`, `features/project` (`projectApi`).

Được dùng bởi: ai: `TaskService.createTask`, `CreateTaskRequest`, `TaskDetailResponse` (convert-to-task); sprint: `TaskService.createTask / moveTaskToSprint / loadVisibleAssignees` (quick-create, assign/remove, assignee lists), `TaskRepository` bulk moves / list / `countByStatusGroupedBySprintIdIn`, `TaskStatusCountProjection`, `TaskAssigneeResponse`; project: `TaskRepository.countByStatusGroupedByProjectIdIn / countOverdueGroupedByProjectIdIn / markNeedsReassignmentByUserInProject`, `TaskStatusCountProjection`, `TaskAssigneeRepository.deleteUncompletedByUserIdAndProjectId`, `SubtaskRepository.unassignUncompletedByUserIdAndProjectId` (BR-PRJ-03); workspace: `…ByUserInWorkspace / …ByUserIdAndWorkspaceId` variants (`WorkspaceMemberService`, BR-WS-03); dashboard: `TaskRepository.count… / countOverdueTasksBy… / getMemberTaskStatsByProjectId(AndUserId) / getSprintTaskStatsByProjectId`; admin: `TaskRepository.count / countByProjectIdAndDeletedAtIsNull / countNotDeletedGroupedByProjectIdIn`; chat: `TaskRepository.findById`, `Task` (JPA relation in `ChatMessage`, `FileAttachment`); config: `WebSocketAuthInterceptor` (`TaskRepository.findById` for `/topic/task/*`); frontend: `features/project/ProjectDetailPage` (`TaskManagementView`, `KanbanBoardView`), `features/sprint/SprintManagementView` (`taskApi`, `TaskDetailModal`, types), `features/sprint/SprintProgressCard` (`useTaskWebSocket`), `features/workspace` (`HomePage`: `WorkspaceTaskPage`, `WorkspaceKanbanPage`, `WorkspaceQuickCreateTaskModal`; bento `BentoPulseDashboard` (`taskApi`), `MyFocusTasksWidget`, `SprintPulseWidget` types).
