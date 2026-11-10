# Module project (SRS 3.3) — backend + `tntask-frontend/src/features/project`

## Data
- `Project`: belongs to exactly one `Workspace`. `name`, `description`, `startDate` (required), `endDate` (optional, must not be before `startDate`), `status` `ACTIVE | ARCHIVED`, `deletedAt` (soft delete), `suspendedAt` + `suspensionReason` (set by system admins, V6). Helpers: `isDeleted()`, `isArchived()`, `isSuspended()`.
- `ProjectMember`: unique on (project, user). `role` is `PROJECT_MANAGER | PROJECT_MEMBER`; `status` is `ACTIVE | REMOVED`. Removing a member only flips `status`, and re-adding reactivates the same row with the new role.
- Every lookup by project id goes through `ProjectSecurityService.getAccessibleProject(projectId)` (query `ProjectRepository.findAccessibleById`, `JOIN FETCH` workspace): 404 "Không tìm thấy Dự án hoặc dự án đã bị xóa" when the project **or its workspace** has `deletedAt`. It only looks the project up; membership is still checked by `requireProjectMember` / `requireProjectManager`. Paths that start from a child id (sprint, task, message, attachment, meeting, activity log, WebSocket SUBSCRIBE) take the child's `projectId` and call it too. Admin (`AdminServiceImpl`) and the deadline scheduler still use the repository directly.

## Permissions (`ProjectSecurityService`)
Other modules (sprint, task, chat, meeting, ai, dashboard, activitylog, plus `config/WebSocketAuthInterceptor` on SUBSCRIBE) use this service for every project-scoped check.
- `getCurrentUserRole(project, userId)`: a workspace OWNER gets `PROJECT_MANAGER` (BR-ACL-04). Otherwise it returns the role from the ACTIVE `ProjectMember` row, or null.
- `requireProjectMember` / `requireProjectManager` throw 403. Both let the workspace OWNER through without a member row.
- `canCreateProjectInWorkspace`: workspace OWNER or workspace `PROJECT_MANAGER`. It is unused; `createProject` calls `WorkspaceSecurityService.requireOwnerOrManager` instead.
- The project role is independent of the workspace role (BR-PRJ-01). A workspace `PROJECT_MANAGER` sees only the projects they are a member of; only the OWNER sees every project (`ProjectRepository.findAccessibleProjects[ByStatus]`).
- None of these checks look at workspace membership, `deletedAt` or suspension; deletion is handled earlier by `getAccessibleProject` (see Data).

| Action | Who |
|---|---|
| create project | workspace OWNER or workspace PROJECT_MANAGER; the creator becomes the project's `PROJECT_MANAGER` |
| list projects in a workspace | any active workspace member; the result contains only the projects they can access |
| view detail and members | project member (or workspace OWNER) |
| update, archive, unarchive, delete | project manager (or workspace OWNER) |
| add member, change role, remove member | project manager (or workspace OWNER) |

## Rules
- BR-PRJ-02: you can add only an ACTIVE workspace member to a project.
- You cannot demote or remove the **last** active `PROJECT_MANAGER`, unless the actor is the workspace OWNER. When the OWNER does it, the project can end up with no manager row; the OWNER still has manager rights.
- BR-PRJ-03, on remove: in the same transaction, the member's unfinished tasks in the project get `needs_reassignment=true`, and the user is removed as assignee from unfinished tasks and subtasks (`TaskRepository.markNeedsReassignmentByUserInProject`, `TaskAssigneeRepository.deleteUncompletedByUserIdAndProjectId`, `SubtaskRepository.unassignUncompletedByUserIdAndProjectId`). This mirrors the workspace-level BR-WS-03 cleanup.
- Archive (BR-PRJ-04) is a status flag. `PUT /projects/{id}` can also set `status`. This service still allows updates and member changes on an archived project. Blocking new Sprints/Tasks is done in `SprintService` / `TaskService` (`checkProjectActive`).
- Delete is a soft delete of the project row only (`deletedAt`). Sprints, tasks, chat and meetings are not touched, but they become unreachable because every lookup goes through `getAccessibleProject` (FR-PRJ-06).
- Side effects: add member sends a `PROJECT_MEMBER_ADDED` notification to the added user (best-effort). Add, role change and remove write `MEMBER_ADDED` / `MEMBER_ROLE_CHANGED` / `MEMBER_REMOVED` activity logs. Creating, updating, archiving and deleting a project write no log and push no WebSocket message.
- `ProjectSummaryResponse` / `ProjectDetailResponse` carry `currentUserRole` (not `myRole` as in workspace DTOs), member count (summary) or the member list (detail), `taskStats` (`ProjectTaskStatsResponse`: counts per status, overdue, `completionPercent`; reused by the dashboard), `overdueTasksCount`, and `activeSprintsCount`. These are computed with several count queries per project.

## Endpoints
`POST/GET /workspaces/{workspaceId}/projects` (`?status=`), `GET/PUT/DELETE /projects/{id}`, `PATCH /projects/{id}/archive|unarchive`, `GET/POST /projects/{id}/members`, `PATCH /projects/{id}/members/{memberId}/role`, `DELETE /projects/{id}/members/{memberId}`. `memberId` is the `ProjectMember` row id, not the user id.

## Frontend
- `api/projectApi.ts` maps one-to-one to the endpoints above. There is no `hooks/` folder and no React Query here: components call `projectApi` directly with `useState`/`useEffect`.
- The project pages have no route. `HomePage` (workspace module) renders `ProjectListPage` or `ProjectDetailPage` depending on `selectedProjectId`, and remembers the last project in `localStorage` (`tntask_last_selected_project`, `tntask_last_project_{workspaceId}`).
- `ProjectDetailPage` is the project's shell, with tabs `overview | kanban | tasks | sprints | chat | meetings | activity | members | settings`. The tabs render components from other features; for example `sprints` renders `SprintManagementView`.
- Other features use `projectApi.getWorkspaceProjects` (project pickers) and `getProjectDetail` (its `members` list feeds assignee/invitee pickers).

Phụ thuộc: config: WebSocketSessionRegistry.closeUserProjectSessions (removeMember, after commit, #50); workspace: WorkspaceSecurityService.requireActiveMember/requireOwnerOrManager/getRole, WorkspaceMemberRepository.findByWorkspaceIdAndUserIdAndStatus, WorkspaceRepository.findByIdAndDeletedAtIsNull; auth: UserRepository.findById; task: TaskRepository.markNeedsReassignmentByUserInProject/countByProjectIdAndDeletedAtIsNull/countByProjectIdAndStatusAndDeletedAtIsNull/countOverdueTasksByProjectId, TaskAssigneeRepository.deleteUncompletedByUserIdAndProjectId, SubtaskRepository.unassignUncompletedByUserIdAndProjectId; sprint: SprintRepository.countByProjectIdAndStatus; notification: NotificationService.createNotification; activitylog: ActivityLogService.log.

Được dùng bởi: sprint, task: ProjectSecurityService.getAccessibleProject, ProjectSecurityService.requireProjectMember/requireProjectManager/getCurrentUserRole/isWorkspaceOwner, ProjectMemberRepository.existsByProjectIdAndUserIdAndStatus/findById, Project.isSuspended/isArchived; chat: ProjectSecurityService.getAccessibleProject/requireProjectMember; meeting: ProjectSecurityService.getAccessibleProject/requireProjectMember/getCurrentUserRole/isWorkspaceOwner; ai: ProjectSecurityService.getAccessibleProject/requireProjectMember/requireProjectManager, ProjectMemberRepository.findByProjectIdAndStatusWithUser; dashboard: ProjectSecurityService.getAccessibleProject/requireProjectMember/getCurrentUserRole, ProjectMemberRepository.countByProjectIdAndStatus/findByProjectIdAndStatusWithUser/findByProjectIdAndUserIdAndStatus, ProjectTaskStatsResponse.of; activitylog: ProjectSecurityService.getAccessibleProject/requireProjectMember; task scheduler: ProjectRepository.findAccessibleById, ProjectSecurityService.getCurrentUserRole; workspace: ProjectMemberRepository.removeAllActiveByUserIdAndWorkspaceId (BR-WS-03 cascade); config/WebSocketAuthInterceptor: ProjectSecurityService.getAccessibleProject/requireProjectMember; admin: ProjectRepository.searchProjectsForAdmin/findByIdAndDeletedAtIsNull/save/count*, ProjectMemberRepository.findAllByUserIdWithProject/countBy*/deleteAll; frontend: features/workspace (HomePage, CommandPaletteModal, bento), chat (ProjectChatView, WorkspaceChatHub, QuickChatFloatingWidget), meeting (CreateMeetingModal, WorkspaceMeetingHub, ProjectMeetingTab), task (WorkspaceKanbanPage, WorkspaceTaskPage, WorkspaceQuickCreateTaskModal), dashboard (types/index, ProjectDashboardView) via projectApi.getWorkspaceProjects/getProjectDetail and project/types.
