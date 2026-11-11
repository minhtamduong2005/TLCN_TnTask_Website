# Module meeting (SRS 3.8) — backend + `tntask-frontend/src/features/meeting`

Only `MeetingService` + `MeetingServiceImpl`. Meeting Intelligence (extract / list / convert suggestions from a transcript) lives in module `ai`; see its `CLAUDE.md`.

## Data
- `Meeting` (extends `BaseEntity`): `project`, `organizer`, `title`, `scheduledTime` (required), `startedAt`, `endedAt`, `status` `SCHEDULED | ONGOING | ENDED | CANCELLED`, `roomUrl`. No soft delete; nothing ever deletes a meeting (cancel is a status). Cascades to `participants` and the one `transcript`.
- `MeetingParticipant` (not `BaseEntity`): unique (meeting, user). `status` `INVITED | JOINED | DECLINED`, `joinedAt`, `leftAt`. `DECLINED` and `leftAt` are never set. The organizer is inserted as `JOINED` with `joinedAt = now` at creation time.
- `MeetingTranscript` (not `BaseEntity`): one per meeting (`meeting_id` unique), `content` TEXT, `processingStatus` `PROCESSING | COMPLETED | FAILED`, `createdAt`. In practice always `COMPLETED`: there is no automatic Recording/Speech-to-Text collection (FR-MEET-05, BR-MEET-02); the transcript is typed or pasted by a user (format `[mm:ss] Speaker: ...`, which the AI parsers rely on).
- `AiSuggestion.meetingTranscriptId` points to the transcript (FK `ON DELETE SET NULL`).

## Room URL (JaaS / Jitsi)
`createMeeting` builds the room name from `customRoomName` (lowercased, `[^a-z0-9_-]` → `-`) or `tntask-{first 8 chars of projectId}-{8 random hex}`. If `integration.jaas.app-id` is set (`JaaSProperties.isConfigured()`), `roomUrl = https://8x8.vc/{appId}/{room}`, else `https://meet.jit.si/{room}`. `JaaSProperties.apiKey` is never used: no JaaS JWT is signed, so the room itself is not access-controlled. The frontend always embeds `meet.jit.si` (`external_api.js`, iframe fallback) and derives the room name by stripping `https://meet.jit.si/` from `roomUrl`.

## Lifecycle
`SCHEDULED → ONGOING` (first `join`, sets `startedAt`) `→ ENDED` (`end`, sets `endedAt`, and `startedAt` if still null). `SCHEDULED → ENDED` is allowed directly. `SCHEDULED → CANCELLED` only (cancel rejects ONGOING/ENDED/CANCELLED). Edit only while `SCHEDULED`. Transcript only when `ENDED`, and can be resubmitted (overwrites `content`) at any time after. There is no automatic end when everyone leaves, and no scheduler that touches meetings.

## Permissions
| Action | Who |
|---|---|
| create | any project member (or workspace OWNER) — SRS leaves it to "7.6" |
| list by project | project member |
| list by workspace | any ACTIVE workspace member; returns only meetings of non-deleted projects the user can access: the workspace OWNER sees every project, everyone else only projects where they are an ACTIVE `project_member` (`MeetingRepository.findAccessibleByWorkspaceId[AndStatus]`, BR-PRJ-05 / BR-ACL-04) |
| detail, get transcript | project member |
| update, cancel, end, submit transcript | organizer, project `PROJECT_MANAGER`, or workspace OWNER (`requireOrganizerOrManager`; the organizer counts only while still a project member, #37) |
| join | project member (`requireProjectMember`, #37), and organizer or anyone with a participant row (BR-MEET-01) |

- Every meeting-id operation goes through `getAccessibleMeeting` (`findById`, then `ProjectSecurityService.getAccessibleProject`), and create / project list call `getAccessibleProject(projectId)`: 404 when the project or its workspace is deleted.
- Suspension / archive (#8, #38), checked after the permission check: create, update, join and submit transcript call `ProjectSecurityService.requireWritable` (suspended → 403, `ARCHIVED` → 400). End and cancel call only `requireNotSuspended`, so a meeting left open when the project was archived can still be closed. Reads are not blocked.
- Invitees (`invitedUserIds` on create/update) must be project members or the workspace OWNER (`requireInviteesInProject`, checked before anything is saved): otherwise 400 "Người được mời phải là thành viên của dự án" (#37). `createMeeting` deduplicates `invitedUserIds` (`LinkedHashSet`, order kept) before the check and the save loop, so a repeated id no longer hits the unique (meeting, user) constraint (#55); a `null` id still throws a 500 (#73). Unknown user ids are still skipped silently. Update can add invitees but not remove them.

## Side effects
- Create: `notificationService.createNotification(invitee, "MEETING_INVITATION", ..., "MEETING", meetingId)` for each invitee (best-effort, try/catch). Update (new invitees), cancel and end send no notifications.
- WebSocket `/topic/project/{projectId}/meetings` (covered by `PROJECT_TOPIC_PATTERN` in `WebSocketAuthInterceptor`): `{eventType: MEETING_CANCELLED | MEETING_ENDED, meetingId, projectId, message, endedAt?}`. No event for create, update, join or transcript.
- No activity log for any meeting action.

## Responses
`MeetingResponse` (list item) carries `participantCount`, `hasTranscript`, `transcriptStatus`; list endpoints batch-load transcripts (`findByMeetingIdIn`), but participants, project, workspace and organizer are lazy-loaded per meeting. `MeetingDetailResponse` adds `participants`, `transcript` and `aiSuggestionCount` (`AiSuggestionRepository.countByMeetingTranscriptId`).

## Endpoints
`POST/GET /projects/{projectId}/meetings` (`?status=`), `GET /workspaces/{workspaceId}/meetings` (`?status=`), `GET/PUT/DELETE /meetings/{id}` (DELETE = cancel), `POST /meetings/{id}/join`, `POST /meetings/{id}/end`, `POST/GET /meetings/{id}/transcript`. AI: `POST /meetings/{id}/extract-signals|ai-extract`, `GET /meetings/{id}/suggestions|ai-suggestions` (module `ai`).

## Frontend
- `api/meetingApi.ts` maps the endpoints above plus the AI calls (`extractSignals`, `getSuggestions`, `convertSuggestionToTask`, `rejectSuggestion`). `types/meeting.types.ts` mirrors the DTOs (`MeetingItem`, `MeetingDetail`, `AiMeetingSuggestion`). No `hooks/`, no React Query: components call `meetingApi` with `useState`/`useEffect`.
- `ProjectMeetingTab` (project tab `meetings`) and `WorkspaceMeetingHub` (workspace-wide list) open `MeetingRoomModal`. Only `WorkspaceMeetingHub` calls `joinMeeting` first; `ProjectMeetingTab` opens the room directly (also right after creating), so status stays `SCHEDULED` and attendance is not recorded.
- `MeetingRoomModal` subscribes to `/topic/project/{projectId}/meetings` and also polls `getMeetingDetail` every 3 s; on `ENDED`/`CANCELLED` it force-exits the room. The "end" button shows for organizer or PM.
- `MeetingDetailModal`: transcript editor (`submitTranscript`) and AI tab. Opening the AI tab with a transcript and no loaded suggestions calls `extractSignals` automatically — this is the only "automatic" trigger of FR-AI-06.
- The feature does not use i18n: every string is hard-coded Vietnamese.
- `BentoPulseDashboard` (HomePage) takes `getProjectMeetings(selectedProjectId)` and shows the AI suggestions of the first (latest `scheduledTime`) meeting with `hasTranscript`; empty if none, load errors are `console.warn`ed (#53).

Phụ thuộc: project: `ProjectSecurityService.getAccessibleProject / requireProjectMember / getCurrentUserRole / isWorkspaceOwner / requireWritable / requireNotSuspended`; workspace: `WorkspaceSecurityService.requireActiveMember / getRole`, `WorkspaceRole`; auth: `UserRepository.findById`; notification: `NotificationService.createNotification` (`MEETING_INVITATION`); ai: `AiSuggestionRepository.countByMeetingTranscriptId`; config: `JaaSProperties`; WebSocket `SimpMessagingTemplate`.

Được dùng bởi: ai: `MeetingRepository.findById`, `MeetingTranscriptRepository.findByMeetingId / findById` (`AiExtractionServiceImpl.extractSignalsFromMeeting / getSuggestionsForMeeting / convertSuggestionToTask`); config: `WebSocketAuthInterceptor` (`PROJECT_TOPIC_PATTERN` guards the meetings topic); frontend workspace: `HomePage` → `WorkspaceMeetingHub`, `bento/BentoPulseDashboard` → `meetingApi.getProjectMeetings / getSuggestions / convertSuggestionToTask`, `bento/AiSignalsRadarWidget` (types); frontend project: `ProjectDetailPage` → `ProjectMeetingTab`.
