# Module meeting (SRS 3.8) — backend + `tntask-frontend/src/features/meeting`

Only `MeetingService` + `MeetingServiceImpl`. Meeting Intelligence (extract / list / convert suggestions from a transcript) lives in module `ai`; see its `CLAUDE.md`.

## Data
- `Meeting` (extends `BaseEntity`): `project`, `organizer`, `title`, `scheduledTime` (required), `startedAt`, `endedAt`, `status` `SCHEDULED | ONGOING | ENDED | CANCELLED`, `roomUrl`. No soft delete; nothing ever deletes a meeting (cancel is a status). Cascades to `participants` and the one `transcript`.
- `MeetingParticipant` (not `BaseEntity`): unique (meeting, user). `status` `INVITED | JOINED | DECLINED`, `joinedAt`, `leftAt`. `DECLINED` is never set. The organizer is inserted as `INVITED` (no `joinedAt`) at creation time and becomes `JOINED` only through `join` (#39). `leftAt` is set by `leave` and cleared by the next `join`; `joinedAt` keeps the first join.
- `MeetingTranscript` (not `BaseEntity`): one per meeting (`meeting_id` unique), `content` TEXT, `processingStatus` `PROCESSING | COMPLETED | FAILED`, `createdAt`. In practice always `COMPLETED`: there is no automatic Recording/Speech-to-Text collection (FR-MEET-05, BR-MEET-02); the transcript is typed or pasted by a user (format `[mm:ss] Speaker: ...`, which the AI parsers rely on).
- `AiSuggestion.meetingTranscriptId` points to the transcript (FK `ON DELETE SET NULL`).

## Room URL (JaaS / Jitsi)
`createMeeting` names the room `tntask-` + 32 random hex (server-generated; there is no custom room name). `JaaSProperties` (`integration.jaas.*`): `app-id` (`JAAS_APP_ID`), `kid` (`JAAS_KID`), `private-key` (`JAAS_PRIVATE_KEY`, PEM PKCS#8; a one-line value with literal `\n` is accepted). `JaaSTokenService` loads the key at startup: no `app-id` → JaaS off (dev, public `meet.jit.si` rooms, logged as a warning); `app-id` set but `kid`/key missing or unreadable (PKCS#1 included) → startup fails.

When JaaS is on, `roomUrl = https://8x8.vc/{appId}/{room}`, otherwise `https://meet.jit.si/{room}`. `join` returns `MeetingJoinResponse {participant, domain, roomName, jwt, externalApiUrl, roomUrl}`. The domain follows the **current** config, and the room name is the last segment of the stored `roomUrl`, so a meeting created before JaaS was enabled is moved to 8x8 on its next join (`roomUrl` is rewritten). With JaaS: `domain=8x8.vc`, `roomName={appId}/{room}`, `externalApiUrl=https://8x8.vc/{appId}/external_api.js`, and `jwt` is an RS256 token signed only after every join check (header `kid`; `aud=jitsi` as a string, `iss=chat`, `sub=appId`, `room` without the appId prefix, `nbf` = now − 10 s, `exp` = now + 2 h, `context.user = {id, name, email, avatar, moderator: "true"|"false"}`, `context.features` all `"false"`). Moderator = organizer (still a project member), project `PROJECT_MANAGER` or workspace OWNER (`isOrganizerOrManager`). Without JaaS, `jwt` is null and the room is public.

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
| leave | project member with a participant row (else 404 "Bạn chưa tham gia cuộc họp này"); no `requireWritable`, so leaving always works |

- Every meeting-id operation goes through `getAccessibleMeeting` (`findById`, then `ProjectSecurityService.getAccessibleProject`), and create / project list call `getAccessibleProject(projectId)`: 404 when the project or its workspace is deleted.
- Suspension / archive (#8, #38), checked after the permission check: create, update, join and submit transcript call `ProjectSecurityService.requireWritable` (suspended → 403, `ARCHIVED` → 400). End and cancel call only `requireNotSuspended`, so a meeting left open when the project was archived can still be closed. Reads are not blocked.
- Invitees (`invitedUserIds` on create/update) must be project members or the workspace OWNER (`requireInviteesInProject`, checked before anything is saved): otherwise 400 "Người được mời phải là thành viên của dự án" (#37). `createMeeting` deduplicates `invitedUserIds` (`LinkedHashSet`, order kept) before the check and the save loop, so a repeated id no longer hits the unique (meeting, user) constraint (#55); a `null` id still throws a 500 (#73). Unknown user ids are still skipped silently. Update can add invitees but not remove them.

## Side effects
- Create: `notificationService.createNotification(invitee, "MEETING_INVITATION", ..., "MEETING", meetingId)` for each invitee (best-effort, try/catch). Update (new invitees), cancel and end send no notifications.
- WebSocket `/topic/project/{projectId}/meetings` (covered by `PROJECT_TOPIC_PATTERN` in `WebSocketAuthInterceptor`): `{eventType: MEETING_CANCELLED | MEETING_ENDED, meetingId, projectId, message, endedAt?}`. No event for create, update, join or transcript.
- No activity log for any meeting action.

## Responses
`MeetingResponse` (list item) carries `participantCount`, `hasTranscript`, `transcriptStatus`; list endpoints batch-load transcripts (`findByMeetingIdIn`) and participant counts (`MeetingParticipantRepository.countGroupedByMeetingIdIn`), and the 4 list finders fetch project, workspace and organizer with `@EntityGraph` (#41). `MeetingDetailResponse` adds `participants`, `transcript` and `aiSuggestionCount` (`AiSuggestionRepository.countByMeetingTranscriptId`).

## Endpoints
`POST/GET /projects/{projectId}/meetings` (`?status=`), `GET /workspaces/{workspaceId}/meetings` (`?status=`), `GET/PUT/DELETE /meetings/{id}` (DELETE = cancel), `POST /meetings/{id}/join` (returns `MeetingJoinResponse`), `POST /meetings/{id}/leave`, `POST /meetings/{id}/end`, `POST/GET /meetings/{id}/transcript`. AI: `POST /meetings/{id}/extract-signals|ai-extract`, `GET /meetings/{id}/suggestions|ai-suggestions` (module `ai`).

## Frontend
- `api/meetingApi.ts` maps the endpoints above plus the AI calls (`extractSignals`, `getSuggestions`, `convertSuggestionToTask`, `rejectSuggestion`). `types/meeting.types.ts` mirrors the DTOs (`MeetingItem`, `MeetingDetail`, `AiMeetingSuggestion`). No `hooks/`, no React Query: components call `meetingApi` with `useState`/`useEffect`.
- `ProjectMeetingTab` (project tab `meetings`) and `WorkspaceMeetingHub` (workspace-wide list) open `MeetingRoomModal`. Every way of opening a room (list button, instant meeting, after create, from the detail modal) calls `joinMeeting` first (`openRoom` / `handleJoinMeeting`) and passes the `MeetingJoinInfo` to the modal.
- `MeetingRoomModal` embeds `joinInfo.domain` / `roomName` / `jwt`, loads `external_api.js` from `joinInfo.externalApiUrl` (iframe fallback: `roomUrl?jwt=...`), and calls `leaveMeeting` (best-effort) in an effect cleanup when it closes or unmounts. `onClose` is kept in a ref so a parent re-render does not rebuild the Jitsi iframe.
- `MeetingRoomModal` subscribes to `/topic/project/{projectId}/meetings` and also polls `getMeetingDetail` every 3 s; on `ENDED`/`CANCELLED` it force-exits the room. The "end" button shows for organizer or PM.
- `MeetingDetailModal`: transcript editor (`submitTranscript`) and AI tab. Opening the AI tab with a transcript and no loaded suggestions calls `extractSignals` automatically — this is the only "automatic" trigger of FR-AI-06.
- The feature mostly does not use i18n: strings are hard-coded Vietnamese, except `MeetingDetailModal` and `meeting:room.joinFailed`.
- `BentoPulseDashboard` (HomePage) takes `getProjectMeetings(selectedProjectId)` and shows the AI suggestions of the first (latest `scheduledTime`) meeting with `hasTranscript`; empty if none, load errors are `console.warn`ed (#53).

Phụ thuộc: project: `ProjectSecurityService.getAccessibleProject / requireProjectMember / getCurrentUserRole / isWorkspaceOwner / requireWritable / requireNotSuspended`; workspace: `WorkspaceSecurityService.requireActiveMember / getRole`, `WorkspaceRole`; auth: `UserRepository.findById`; notification: `NotificationService.createNotification` (`MEETING_INVITATION`); ai: `AiSuggestionRepository.countByMeetingTranscriptId`; config: `JaaSProperties` (through `JaaSTokenService`); WebSocket `SimpMessagingTemplate`.

Được dùng bởi: ai: `MeetingRepository.findById`, `MeetingTranscriptRepository.findByMeetingId / findById` (`AiExtractionServiceImpl.extractSignalsFromMeeting / getSuggestionsForMeeting / convertSuggestionToTask`); config: `WebSocketAuthInterceptor` (`PROJECT_TOPIC_PATTERN` guards the meetings topic); frontend workspace: `HomePage` → `WorkspaceMeetingHub`, `bento/BentoPulseDashboard` → `meetingApi.getProjectMeetings / getSuggestions / convertSuggestionToTask`, `bento/AiSignalsRadarWidget` (types); frontend project: `ProjectDetailPage` → `ProjectMeetingTab`.
