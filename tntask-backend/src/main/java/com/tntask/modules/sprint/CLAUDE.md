# Module sprint (SRS 3.4) — backend + `tntask-frontend/src/features/sprint`

## Data
- `Sprint`: `project`, `name`, `goal` (optional), `startDate`, `endDate` (both required; the DB check `chk_sprint_dates` requires `end_date > start_date`), `status` `PLANNED | ACTIVE | COMPLETED`. There is no soft delete: deleting a sprint removes the row.
- Tasks point to a sprint through `task.sprint_id` (`ON DELETE SET NULL`). `sprint_id IS NULL` means the task is in the project's **Backlog**. The bulk moves are JPQL updates in `TaskRepository`: `moveIncompleteTasksToSprint`, `moveIncompleteTasksToBacklog` ("incomplete" means `status != 'DONE'`), `moveAllTasksToBacklog`. Moving a single task goes through `TaskService.moveTaskToSprint`.
- Sprint dates are not checked against the project's dates.

## Lifecycle
`PLANNED → ACTIVE → COMPLETED`, never backwards.
- Start: only from `PLANNED`, and only if the project has no other `ACTIVE` sprint. One active sprint per project is checked in code and enforced by the partial unique index `uq_sprint_one_active_per_project` (V8); a concurrent start that hits the index (`saveAndFlush` → `DataIntegrityViolationException`) returns the same 400.
- Complete: only from `ACTIVE`. Unfinished tasks go to `moveToSprintId`, which must be a `PLANNED` sprint of the same project; if it is omitted, they go to the Backlog. `DONE` tasks stay in the completed sprint.
- Update: name, goal and dates. Not allowed once `COMPLETED`.
- Delete: only `PLANNED` (SRS 3.4.3); `ACTIVE`/`COMPLETED` → 400. Its tasks are moved to the Backlog first, then the row is deleted.

## Permissions and guards
Checks go through `ProjectSecurityService` (see `modules/project/CLAUDE.md`).
- Project manager (or workspace OWNER): create, update, start, complete, delete, assign a task to a sprint, remove a task from a sprint (the last two checked inside `TaskService.moveTaskToSprint`).
- Project member: list sprints, sprint detail, progress, Backlog, and quick-create task.
- Every write first calls `ProjectSecurityService.requireWritable`, which rejects a suspended project, a suspended workspace and an `ARCHIVED` project (BR-PRJ-04, #8). Reads skip this check.
- `getValidSprint` loads by id, then calls `ProjectSecurityService.getAccessibleProject(sprint.getProject().getId())`, so every sprint-id endpoint returns 404 when the project or its workspace is deleted.

## Quick-create task
`POST /projects/{projectId}/tasks/quick?sprintId=` builds a `CreateTaskRequest` and calls `TaskService.createTask` (#9), so it gets the same sprint/priority/assignee checks (non-member assignee → 400), activity log, notifications and WebSocket event. Status is always `TODO`. Returns `SprintTaskResponse`.

## Assign / remove task
`assignTaskToSprint` and `removeTaskFromSprint` call `TaskService.moveTaskToSprint` (PM only, sprint rules, log + WS; see `modules/task/CLAUDE.md`). `removeTaskFromSprint` checks PM rights first (#66), then that the task is in that sprint (400).

## Side effects
Activity log: `SPRINT_CREATED`, `SPRINT_UPDATED` (#44), `SPRINT_STARTED`, `SPRINT_COMPLETED`, `SPRINT_DELETED`. Quick-create and assign/remove log and push WebSocket events through `TaskService`; this module itself sends no notifications and pushes no WebSocket messages.

## Responses
- `SprintSummaryResponse` and `SprintDetailResponse` include `stats`, task counts per status. Lists compute them for every sprint in one `GROUP BY` query (`TaskRepository.countByStatusGroupedBySprintIdIn`, #15). The detail also lists its tasks.
- `SprintProgressResponse`: `daysTotal`, `daysRemaining` (negative once past `endDate`), `isOverdue` (past `endDate` and not `COMPLETED`), and `stats`.
- `SprintTaskResponse.assignees` hides assignees who are no longer ACTIVE project members, except on `DONE` tasks. Loaded for the whole list through `TaskService.loadVisibleAssignees` (#15).

## Endpoints
`POST/GET /projects/{projectId}/sprints` (`?status=`), `GET/PUT/DELETE /sprints/{sprintId}`, `PATCH /sprints/{sprintId}/start`, `PATCH /sprints/{sprintId}/complete` (body `{ moveToSprintId? }`), `GET /sprints/{sprintId}/progress`, `GET /projects/{projectId}/backlog`, `POST/DELETE /sprints/{sprintId}/tasks/{taskId}`, `POST /projects/{projectId}/tasks/quick`.

## Frontend
- `api/sprintApi.ts` maps one-to-one to the endpoints above. There are no hooks and no React Query: components call `sprintApi` directly with `useState`/`useEffect`.
- `SprintManagementView` is the `sprints` tab of `ProjectDetailPage`. It loads sprints and the Backlog together, and supports start, delete, quick-create into the Backlog and moving a task into a sprint. `SprintCard` loads its own sprint detail, quick-creates into the sprint and removes tasks. `CompleteSprintModal` lets the user choose a target sprint or the Backlog.
- `SprintProgressCard` (props `sprintId`, `projectId`) fetches progress on mount and listens to `/topic/projects/{projectId}/tasks` via `useTaskWebSocket`: any task event of the project reloads progress after a 500 ms debounce, without the spinner (FR-SPR-08, #14). It does not filter by sprint, because a task moved out of the sprint only carries its new `sprintId`.

Phụ thuộc: project: `ProjectSecurityService.getAccessibleProject / requireWritable / requireProjectMember / requireProjectManager / getCurrentUserRole / isWorkspaceOwner`; task: `TaskService.createTask / moveTaskToSprint / loadVisibleAssignees`, `TaskRepository` (bulk moves, `findBySprintId… / findByProjectIdAndSprintIdIsNull…`, `countByStatusGroupedBySprintIdIn`, `findById`, `findByIdAndDeletedAtIsNull`), `TaskStatusCountProjection`, `TaskAssigneeResponse`, `CreateTaskRequest`, `TaskDetailResponse`; activitylog: `ActivityLogService.log`; frontend: `features/task` (`taskApi`, `TaskDetailModal`, `useTaskWebSocket`, types), `features/project` (`projectApi`); frontend auth: kiểu `BaseResponse` và `authApi` (`SprintManagementView`).

Được dùng bởi: task: `SprintRepository.findById / findByIdAndProjectId / findAllById`, `Sprint`, `SprintStatus` (`TaskService.validateTargetSprint / applySprintChange / toTaskResponses`); project: `SprintRepository.countByProjectIdAndStatus / countByStatusGroupedByProjectIdIn` (`ProjectService` detail / list); dashboard: `SprintRepository.countByProjectIdAndStatus / findByIdAndProjectId / findByProjectIdOrderByStartDateAscCreatedAtDesc`, `Sprint`, `SprintStatus`; frontend: `features/project/ProjectDetailPage` (`SprintManagementView`), `features/task` (`KanbanBoardView`, `TaskManagementView`, `WorkspaceQuickCreateTaskModal`: `sprintApi` + types), `features/dashboard/ProjectDashboardView` (`sprintApi`), `features/workspace/bento` (`BentoPulseDashboard`, `SprintPulseWidget`).
