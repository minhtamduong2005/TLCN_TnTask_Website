# Module activitylog (SRS 3.13) — backend + `tntask-frontend/src/features/activitylog`

Append-only project history. Other modules call `ActivityLogService.log(userId, projectId, action, resourceType, resourceId, resourceName, description)`; nothing in the app updates or deletes rows.

## Data
- `ActivityLog` (does not extend `BaseEntity`): `user` (`@ManyToOne` LAZY, FK `ON DELETE RESTRICT` — a user with any log row cannot be hard-deleted), `projectId` (raw UUID, no FK relation), `action` (`ActivityAction` enum as string), `timestamp` (`@CreationTimestamp`), `resourceType` (free string, NOT NULL), `resourceId` (NOT NULL), `resourceName` (snapshot of the name at log time), `description` (Vietnamese free text written by the caller).
- Indexes: `project_id`, `(project_id, timestamp DESC)`, `(resource_type, resource_id, timestamp DESC)`.
- To add an action: add it to `ActivityAction` (stored as string, no migration needed) and to the frontend union in `types/index.ts` plus its label in `ActivityTimelineItem`.

## Who logs what
| caller | actions | resourceType / resourceId |
|---|---|---|
| `TaskService.createTask / updateTask / updateTaskStatus / updateTaskAssignees / deleteTask` | `TASK_CREATED/UPDATED/STATUS_CHANGED/ASSIGNED/DELETED` | `TASK` / task id |
| `TaskService.createSubtask / updateSubtask / deleteSubtask` | `SUBTASK_CREATED/STATUS_CHANGED/DELETED` | `TASK` / **parent task id** (so they appear in the task history) |
| `SprintService.createSprint / startSprint / completeSprint / deleteSprint` | `SPRINT_CREATED/STARTED/COMPLETED/DELETED` | `SPRINT` / sprint id |
| `ProjectService.addMember / updateMemberRole / removeMember` | `MEMBER_ADDED`, `MEMBER_ROLE_CHANGED`, `MEMBER_REMOVED` | `MEMBER` / target user id |
| `AiExtractionServiceImpl.convertSuggestionToTask` | `AI_PROPOSAL_CONFIRMED` | `AI_SUGGESTION` / suggestion id (not the task id) |

`TASK_UNASSIGNED` is defined but never used. No logs from project create/update/archive/delete, sprint update/assign, dependencies, chat, meeting, AI reject, workspace or admin.

## Behaviors
- `log` is `@Async("activityLogExecutor")` (`config/AsyncConfig`: core 2, max 10, queue 500, default abort policy) + `REQUIRES_NEW`. It runs on another thread, so it can commit before — or regardless of — the caller's transaction. Missing `userId/projectId/action` or unknown user → warn and skip; any exception is caught and logged. `resourceType` null → `"UNKNOWN"`, `resourceId` null → `projectId`.
- `getProjectLogs`: `requireProjectMember` (every member sees the whole project log), filters `action`, `userId`, `resourceType`, `fromTime`, `toTime` (ISO instants) built by `ActivityLogSpecifications.projectLogs` (a predicate only for each non-null parameter; the old JPQL `:p IS NULL OR ...` returned 500 on PostgreSQL, #56) and run through `ActivityLogRepository.findAll(Specification, Pageable)` with `@EntityGraph(user)`, sorted `timestamp DESC`, page size capped at 100 in the controller. Returns `ActivityLogPageResponse` (`items, page, size, totalElements, totalPages, hasNext`).
- `getTaskLogs`: `requireProjectMember`, all rows of the project whose `resourceId = taskId`, no paging. Does not check that the task exists or belongs to the project (the projectId filter covers it).
- The project is loaded with `ProjectSecurityService.getAccessibleProject` (404 if the project or its workspace is deleted).

## Endpoints
`GET /projects/{projectId}/activity-logs`, `GET /projects/{projectId}/tasks/{taskId}/activity-logs`.

## Frontend
- `api/activityLogApi.ts` 1:1. `ProjectActivityLogView` (project tab `activity`): category chips map to `resourceType` (`TASK | SPRINT | MEMBER | AI_SUGGESTION`), plus an action dropdown and "load more" paging (size 20). Filters by actor (dropdown of the `members` prop, passed by `ProjectDetailPage` from `project.members`) and by date range (`<input type="date">`, start/end of the local day sent as ISO `fromTime`/`toTime`; a reversed range is swapped in the request only) (#54). When an action is selected, `resourceType` is not sent, since the action already fixes it. New strings use the `activitylog` i18n namespace; the rest of the view is still hard-coded Vietnamese (#44). `TaskActivityHistoryTab` is used inside the task detail modal. `ActivityTimelineItem` renders icon/label per action.
- No React Query, no WebSocket (history is not realtime, per SRS 3.13.1). Apart from the #54 filters, components hard-code Vietnamese strings.

Phụ thuộc: project: `ProjectSecurityService.getAccessibleProject / requireProjectMember`, frontend `features/project/types` (`ProjectMember`); auth: `UserRepository.findById`; config: `AsyncConfig` (`activityLogExecutor`).

Được dùng bởi: task: `ActivityLogService.log` (`TaskService`, see table); sprint: `SprintService`; project: `ProjectService`; ai: `AiExtractionServiceImpl.convertSuggestionToTask`; frontend project: `ProjectDetailPage` → `ProjectActivityLogView` (`members`); frontend task: `TaskDetailModal` → `TaskActivityHistoryTab`.
