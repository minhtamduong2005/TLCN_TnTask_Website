# Module activitylog (SRS 3.13) — backend + `tntask-frontend/src/features/activitylog`

Append-only project history. Other modules call `ActivityLogService.log(userId, projectId, action, resourceType, resourceId, resourceName, description)`; nothing in the app updates or deletes rows.

## Data
- `ActivityLog` (does not extend `BaseEntity`): `user` (`@ManyToOne` LAZY, FK `ON DELETE RESTRICT` — a user with any log row cannot be hard-deleted), `projectId` (raw UUID, no FK relation), `action` (`ActivityAction` enum as string), `timestamp` (`@CreationTimestamp`), `resourceType` (free string, NOT NULL), `resourceId` (NOT NULL), `resourceName` (snapshot of the name at log time), `description` (Vietnamese free text written by the caller).
- Indexes: `project_id`, `(project_id, timestamp DESC)`, `(resource_type, resource_id, timestamp DESC)`.
- To add an action: add it to `ActivityAction` (stored as string, no migration needed) and to the frontend union in `types/index.ts` plus its key in `shared/utils/activityActionLabel.ts` (`ACTION_KEYS`, `activitylog:actions.*` in both `vi/` and `en/`), its icon/colour in `ActivityTimelineItem`, and its group in `ACTION_GROUPS` of `ProjectActivityLogView`.

## Who logs what
| caller | actions | resourceType / resourceId |
|---|---|---|
| `TaskService.createTask / updateTask / updateTaskStatus / updateTaskAssignees / deleteTask` | `TASK_CREATED/UPDATED/STATUS_CHANGED/ASSIGNED/DELETED` | `TASK` / task id |
| `TaskService.createSubtask / updateSubtask / deleteSubtask` | `SUBTASK_CREATED/STATUS_CHANGED/DELETED` | `TASK` / **parent task id** (so they appear in the task history) |
| `TaskService.updateTaskAssignees` | `TASK_UNASSIGNED`, one row per removed assignee | `TASK` / task id |
| `TaskService.moveTaskToSprint`, `addDependency / removeDependency` | `TASK_UPDATED` | `TASK` / task id |
| `SprintService.createSprint / updateSprint / startSprint / completeSprint / deleteSprint` | `SPRINT_CREATED/UPDATED/STARTED/COMPLETED/DELETED` | `SPRINT` / sprint id |
| `ProjectService.createProject / updateProject / archiveProject / unarchiveProject / deleteProject` | `PROJECT_CREATED/UPDATED/ARCHIVED/UNARCHIVED/DELETED` (a `PUT` that changes `status` logs ARCHIVED/UNARCHIVED instead of UPDATED) | `PROJECT` / project id |
| `ProjectService.addMember / updateMemberRole / removeMember` | `MEMBER_ADDED`, `MEMBER_ROLE_CHANGED`, `MEMBER_REMOVED` | `MEMBER` / target user id |
| `MeetingServiceImpl` create / update (+ remove invitee) / first join / cancel / end / submit transcript | `MEETING_CREATED/UPDATED/STARTED/CANCELLED/ENDED/TRANSCRIPT_SUBMITTED` | `MEETING` / meeting id |
| `AiExtractionServiceImpl.convertSuggestionToTask` | `AI_PROPOSAL_CONFIRMED` | `AI_SUGGESTION` / **created task id** (since #44, so the task history shows its AI origin; the suggestion id is in `description`; older rows hold the suggestion id) |
| `AiExtractionServiceImpl.rejectSuggestion` | `AI_PROPOSAL_REJECTED` | `AI_SUGGESTION` / suggestion id |

Chat messages are not logged (decided in Phiên 9b: FR-LOG-01 does not list them and it would flood the log). No logs from workspace actions; admin actions go to `admin_audit_log` (module admin), not here.

## Behaviors
- `log` (#44) packs its arguments into `ActivityLogCommand` and, through `common/tx/AfterCommit.run`, submits `ActivityLogWriter.write(cmd)` to `activityLogExecutor` only after the caller's transaction commits (no transaction → right away). A rollback writes nothing. `activityLogExecutor` (`config/AsyncConfig`: core 2, max 10, queue 500) uses `CallerRunsPolicy`, so a full queue writes on the calling thread (already after commit) instead of throwing into the business call; a `RejectedExecutionException` (executor shut down) is logged and the row dropped. `ActivityLogWriter.write` is `@Transactional(REQUIRES_NEW)`: missing `userId/projectId/action` or unknown user → warn and skip; any exception is caught and logged. `resourceType` null → `"UNKNOWN"`, `resourceId` null → `projectId`.
- `getProjectLogs`: `requireProjectMember` (every member sees the whole project log), filters `action`, `userId`, `resourceType`, `fromTime`, `toTime` (ISO instants) built by `ActivityLogSpecifications.projectLogs` (a predicate only for each non-null parameter; the old JPQL `:p IS NULL OR ...` returned 500 on PostgreSQL, #56) and run through `ActivityLogRepository.findAll(Specification, Pageable)` with `@EntityGraph(user)`, sorted `timestamp DESC`, page size capped at 100 in the controller. Returns `ActivityLogPageResponse` (`items, page, size, totalElements, totalPages, hasNext`).
- `getTaskLogs`: `requireProjectMember`, all rows of the project whose `resourceId = taskId`, no paging. Does not check that the task exists or belongs to the project (the projectId filter covers it).
- The project is loaded with `ProjectSecurityService.getAccessibleProject` (404 if the project or its workspace is deleted).

## Endpoints
`GET /projects/{projectId}/activity-logs`, `GET /projects/{projectId}/tasks/{taskId}/activity-logs`.

## Frontend
- `api/activityLogApi.ts` 1:1. `ProjectActivityLogView` (project tab `activity`): category chips map to `resourceType` (`TASK | SPRINT | MEMBER | AI_SUGGESTION | PROJECT | MEETING`), plus an action dropdown and "load more" paging (size 20). Filters by actor (dropdown of the `members` prop, passed by `ProjectDetailPage` from `project.members`) and by date range (`<input type="date">`, start/end of the local day sent as ISO `fromTime`/`toTime`; a reversed range is swapped in the request only) (#54). When an action is selected, `resourceType` is not sent, since the action already fixes it. All UI strings use the `activitylog` i18n namespace (#44, Phiên 9d); action labels come from one mapper, `getActivityActionLabel`, shared by the badge and the action dropdown, and relative times from `formatRelativeTime`. `description` is composed by the backend in Vietnamese and shown as is. `TaskActivityHistoryTab` is used inside the task detail modal. `ActivityTimelineItem` renders icon/label per action.
- No React Query, no WebSocket (history is not realtime, per SRS 3.13.1).

Phụ thuộc: project: `ProjectSecurityService.getAccessibleProject / requireProjectMember`, frontend `features/project/types` (`ProjectMember`); auth: `UserRepository.findById` (`ActivityLogWriter`); config: `AsyncConfig` (`activityLogExecutor`); common: `tx/AfterCommit`.

Được dùng bởi: task: `ActivityLogService.log` (`TaskService`, see table); sprint: `SprintService`; project: `ProjectService`; meeting: `MeetingServiceImpl`; ai: `AiExtractionServiceImpl.convertSuggestionToTask / rejectSuggestion`; frontend project: `ProjectDetailPage` → `ProjectActivityLogView` (`members`); frontend task: `TaskDetailModal` → `TaskActivityHistoryTab`.
