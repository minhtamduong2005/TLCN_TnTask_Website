# Module sprint (SRS 3.4) — backend + `tntask-frontend/src/features/sprint`

## Data
- `Sprint`: `project`, `name`, `goal` (optional), `startDate`, `endDate` (both required; the DB check `chk_sprint_dates` requires `end_date > start_date`), `status` `PLANNED | ACTIVE | COMPLETED`. There is no soft delete: deleting a sprint removes the row.
- Tasks point to a sprint through `task.sprint_id` (`ON DELETE SET NULL`). `sprint_id IS NULL` means the task is in the project's **Backlog**. The bulk moves are JPQL updates in `TaskRepository`: `moveIncompleteTasksToSprint`, `moveIncompleteTasksToBacklog` ("incomplete" means `status != 'DONE'`), `moveAllTasksToBacklog`, `assignTaskToSprint`, `removeTaskFromSprint`.
- Sprint dates are not checked against the project's dates.

## Lifecycle
`PLANNED → ACTIVE → COMPLETED`, never backwards.
- Start: only from `PLANNED`, and only if the project has no other `ACTIVE` sprint. One active sprint per project is enforced in code only; there is no DB constraint.
- Complete: only from `ACTIVE`. Unfinished tasks go to `moveToSprintId`, which must be a `PLANNED` sprint of the same project; if it is omitted, they go to the Backlog. `DONE` tasks stay in the completed sprint.
- Update: name, goal and dates. Not allowed once `COMPLETED`.
- Delete: not allowed while `ACTIVE`. All of its tasks (including `DONE`) are moved to the Backlog first, then the row is deleted.

## Permissions and guards
Checks go through `ProjectSecurityService` (see `modules/project/CLAUDE.md`).
- Project manager (or workspace OWNER): create, update, start, complete, delete, assign a task to a sprint, remove a task from a sprint.
- Project member: list sprints, sprint detail, progress, Backlog, and quick-create task.
- Every write first calls `ProjectSecurityService.requireWritable`, which rejects a suspended project, a suspended workspace and an `ARCHIVED` project (BR-PRJ-04, #8). Reads skip this check.
- `getValidSprint` loads by id, then calls `ProjectSecurityService.getAccessibleProject(sprint.getProject().getId())`, so every sprint-id endpoint returns 404 when the project or its workspace is deleted.

## Quick-create task
`POST /projects/{projectId}/tasks/quick?sprintId=` creates a task directly with `taskRepository.save`, **without** going through `TaskService.createTask`. A non-PM may assign only themselves. Assignee ids can be user ids or `ProjectMember` row ids, and ids that are not active members are silently skipped (`resolveActiveProjectUser`). See `docs/KNOWN_BUGS.md` (#9) for what this path skips.

## Side effects
Activity log: `SPRINT_CREATED`, `SPRINT_STARTED`, `SPRINT_COMPLETED`, `SPRINT_DELETED`. Updating a sprint, assigning or removing tasks, and quick-create write no log. This module sends no notifications and pushes no WebSocket messages.

## Responses
- `SprintSummaryResponse` and `SprintDetailResponse` include `stats`, task counts per status computed with 6 count queries. The detail also lists its tasks.
- `SprintProgressResponse`: `daysTotal`, `daysRemaining` (negative once past `endDate`), `isOverdue` (past `endDate` and not `COMPLETED`), and `stats`.
- `SprintTaskResponse.assignees` hides assignees who are no longer ACTIVE project members, except on `DONE` tasks.

## Endpoints
`POST/GET /projects/{projectId}/sprints` (`?status=`), `GET/PUT/DELETE /sprints/{sprintId}`, `PATCH /sprints/{sprintId}/start`, `PATCH /sprints/{sprintId}/complete` (body `{ moveToSprintId? }`), `GET /sprints/{sprintId}/progress`, `GET /projects/{projectId}/backlog`, `POST/DELETE /sprints/{sprintId}/tasks/{taskId}`, `POST /projects/{projectId}/tasks/quick`.

## Frontend
- `api/sprintApi.ts` maps one-to-one to the endpoints above. There are no hooks and no React Query: components call `sprintApi` directly with `useState`/`useEffect`.
- `SprintManagementView` is the `sprints` tab of `ProjectDetailPage`. It loads sprints and the Backlog together, and supports start, delete, quick-create into the Backlog and moving a task into a sprint. `SprintCard` loads its own sprint detail, quick-creates into the sprint and removes tasks. `CompleteSprintModal` lets the user choose a target sprint or the Backlog.
- `SprintProgressCard` fetches progress once on mount. It does not subscribe to WebSocket updates.

Phụ thuộc: project: `ProjectSecurityService.getAccessibleProject / requireWritable / requireProjectMember / requireProjectManager / getCurrentUserRole / isWorkspaceOwner`, `ProjectMemberRepository` (`resolveActiveProjectUser`); task: `TaskRepository` (bulk moves, `findBySprintId… / findByProjectIdAndSprintIdIsNull…`, `countBySprintId…`, `findById`, `save`), `TaskAssigneeRepository.findByTaskIdWithUser / save`, `TaskAssigneeResponse`; auth: `UserRepository`; activitylog: `ActivityLogService.log`; frontend: `features/task` (`taskApi`, `TaskDetailModal`, types), `features/project` (`projectApi`).

Được dùng bởi: task: `SprintRepository.findById / findByIdAndProjectId`, `SprintStatus` (`TaskService.createTask / updateTask`); project: `SprintRepository.countByProjectIdAndStatus` (`ProjectService` summary); dashboard: `SprintRepository.countByProjectIdAndStatus / findByIdAndProjectId / findByProjectIdOrderByStartDateAscCreatedAtDesc`, `Sprint`, `SprintStatus`; frontend: `features/project/ProjectDetailPage` (`SprintManagementView`), `features/task` (`KanbanBoardView`, `TaskManagementView`, `WorkspaceQuickCreateTaskModal`: `sprintApi` + types), `features/dashboard/ProjectDashboardView` (`sprintApi`), `features/workspace/bento` (`BentoPulseDashboard`, `SprintPulseWidget`).
