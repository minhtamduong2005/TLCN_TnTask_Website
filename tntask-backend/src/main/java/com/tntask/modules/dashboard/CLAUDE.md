# Module dashboard (SRS 3.11) — backend + `tntask-frontend/src/features/dashboard`

Read-only aggregation over task/sprint/project tables. One entity (`AiDashboardInsight`, the saved AI insight); DTOs are Java records plus two native-query projections (`MemberTaskStatsProjection`, `SprintTaskStatsProjection`) whose queries live in `TaskRepository` (both projections live in `task/dto`).

## Endpoints (all `requireProjectMember`; project via `ProjectSecurityService.getAccessibleProject`, 404 if project or workspace deleted)
- `GET /projects/{projectId}/dashboard/overview?sprintId=` (FR-DASH-01, FR-DASH-04): counts per status (`TODO, IN_PROGRESS, REVIEW, DONE, BLOCKED`), total, overdue (`deadline < LocalDate.now()` and not `DONE`), `completionPercent`, ACTIVE sprint count, ACTIVE member count. With `sprintId` the task counts are limited to that sprint (sprint must belong to the project, else 404); sprint/member counts stay project-wide. ~9 count queries per call. Reuses `ProjectTaskStatsResponse` from the project module.
- `GET .../member-workload` (FR-DASH-02, SRS 3.11.3): PM (incl. workspace OWNER) gets every ACTIVE project member, joined with one grouped query over `task_assignee` (non-deleted tasks), sorted by total desc then name. A plain member gets only their own row. Tasks of removed members are not shown; a task with several assignees counts for each.
- `GET .../sprint-comparison` (FR-DASH-03): every sprint of the project (all statuses, including `PLANNED`), ordered by start date, with per-sprint counts from one grouped query and completion percent.
- `GET|POST .../ai-insights?sprintId=&lang=vi|en` (FR-AI-25): `POST` asks Gemini for a JSON summary (tone `ON_TRACK|AT_RISK|CRITICAL`, strengths, risks, recommendations) and falls back to rule-based text when Gemini returns null or bad JSON; `GET` returns the last saved one or null. Saved in `AiDashboardInsight` (V10) **per scope and language** (V12 adds `language`, unique on project/sprint/language); `lang` other than `en*` is treated as `vi`. The prompt and the fallback text exist in both languages (`pick(lang, vi, en)`); the frontend sends `i18n.language`, so switching the UI language shows no insight until it is generated once in that language.

Not implemented: time-range filter (FR-DASH-04 only has the sprint filter), export (FR-DASH-05), the PM-only distinction for the overview ("xem giới hạn") — every member sees the full overview and sprint comparison. No suspension/archive checks (reads only).

## Frontend
- `api/dashboardApi.ts` 1:1. `ProjectDashboardView` (project tab `overview`) with a sprint picker, `MemberWorkloadSection`, `SprintComparisonSection`. Uses i18n. No React Query and no WebSocket: numbers refresh only on reload or picker change.

Phụ thuộc: project: `ProjectSecurityService.getAccessibleProject / requireProjectMember / getCurrentUserRole`, `ProjectMemberRepository.countByProjectIdAndStatus / findByProjectIdAndStatusWithUser / findByProjectIdAndUserIdAndStatus`, `ProjectTaskStatsResponse`; sprint: `SprintRepository.findByIdAndProjectId / countByProjectIdAndStatus / findByProjectIdOrderByStartDateAscCreatedAtDesc`; task: `TaskRepository` count methods and `getMemberTaskStatsByProjectId[AndUserId] / getSprintTaskStatsByProjectId`; ai: `GeminiAiClient` (`DashboardServiceImpl`, insight AI); frontend auth: kiểu `BaseResponse` (`dashboardApi`).

Được dùng bởi: no backend module; frontend project: `ProjectDetailPage` → `ProjectDashboardView`.
