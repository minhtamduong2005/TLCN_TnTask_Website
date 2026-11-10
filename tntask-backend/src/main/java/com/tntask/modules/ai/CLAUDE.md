# Module ai (SRS 3.9) — backend; frontend calls live in `features/chat` and `features/meeting`

Sub-packages: `client/GeminiAiClient`, `extraction/service/AiExtractionService(+Impl)`, `suggestion/{controller,dto,entity,repository}`, `trace/{entity,repository}`. `AiExtractionServiceImpl` (~2700 lines, padded with blank lines) holds everything: Gemini prompts and parsing, the rule-based fallback, the guardrail, assignee matching, convert and reject. Progress reports (SRS 3.9.7, FR-AI-25..27) are not implemented.

## Data
- `AiSuggestion` (does not extend `BaseEntity`): exactly one source, `chatMessageId` **or** `meetingTranscriptId` (DB check `chk_ai_suggestion_source`). All fields are strings, not enums: `type` `ACTION_ITEM | REQUIREMENT | DECISION | BLOCKER | DEPENDENCY | RISK`, `source` `CHAT | MEETING`, `status` `PENDING | ACCEPTED | EDITED | REJECTED` (DB `CHECK`s on type, source, status). `EDITED` is never set. `sourceReference` (≤500) is a quote or `[mm:ss] Speaker: ...`. `suggestedAssignee` is free text, usually `"Full Name (email)"`. `relatedTaskId` is filled after conversion.
- `AiTraceLink` (BR-AI-06 / FR-AI-21): `(aiSuggestionId, taskId, sourceType, sourceReference)`, written on convert. Nothing reads it yet.

## Gemini client
`GeminiAiClient.generate(prompt)` POSTs to `generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` (`integration.ai.gemini.api-key`, model default `gemini-1.5-flash`), temperature 0.2, `responseMimeType: application/json`. Returns the first candidate's text, or **null** when the key is empty or on any error. Null means "fall back to rules".

## Extraction
- **From a chat message** (`POST /chat/messages/{id}/extract-tasks`, FR-AI-01): any project member. If suggestions already exist for the message they are returned as-is (extract runs once per message). Otherwise: Gemini prompt with content, sender, project name, attachment names, active members (`Name (email) [PM]`) and mentioned users → `parseGeminiChatSignals` (always `ACTION_ITEM`, priority normalized, title ≤120). Fallback `parseActionItemsFromText` (Vietnamese keyword rules, `parseDeadlineToDate`, `detectPriority`); a message with only attachments yields one "Kiểm tra tệp đính kèm" item. Then the `isWorkRelatedActionItem` guardrail filter and save as `PENDING`. Runs synchronously in the request.
- **From a meeting** (`POST /meetings/{id}/extract-signals` or `/ai-extract`, FR-AI-06..09): any project member; transcript must exist, be non-empty and `COMPLETED` (BR-MEET-03 / FR-AI-07). If any suggestion of the transcript is `ACCEPTED`, the existing list is returned; otherwise all existing ones are **deleted** and extraction reruns. Gemini path chunks the transcript into 12 000-char pieces (FR-AI-08); any chunk returning null drops the whole Gemini result and falls back to `parseSignalsFromMeetingTranscript`. The 6 types are validated; the guardrail runs inside the Gemini parser.
- `disambiguateChatAssignee / disambiguateMeetingAssignee` rewrite the raw assignee into `"Name (email)"` using mentions, sender or transcript context.

## Convert and reject (SRS 3.9.5)
- `POST /ai-suggestions/{id}/convert-to-task`: rejects only already-`ACCEPTED`. Meeting suggestions require `requireProjectManager` (BR-AI-02); chat suggestions only `requireProjectMember`. Any `type` can be converted. Builds a `CreateTaskRequest` (title, description + source footer, priority default `MEDIUM`, deadline, label `AI-Extracted`), assignee from `resolveAssigneeUserId` (email in text → mention/sender → exact name → accent-insensitive name → token score ≥40 → else the converter), then calls `TaskService.createTask` — so all task rules (including the deleted-project lookup and `checkProjectActive`), notifications, activity log and the Kanban WS event come from there. Sets `ACCEPTED` + `relatedTaskId`, saves an `AiTraceLink`, logs `AI_PROPOSAL_CONFIRMED`. Always creates a new task: the FR-AI-17 "update existing task" path and FR-AI-18 Edit & Accept are not implemented.
- `PATCH /ai-suggestions/{id}/reject`: sets `REJECTED`. No permission or status check.
- No aggregate pending list (FR-AI-15), no batch trigger (FR-AI-02), no duplicate detection (FR-AI-13).

## Frontend
No `features/ai`. Chat: `features/chat/api/chatApi.ts` + `components/MessageItem.tsx`, type `AiSuggestion` in `features/chat/types/chat.types.ts`. Meeting: `features/meeting/api/meetingApi.ts` (only `/extract-signals` and `/suggestions`, not the `ai-*` aliases) + `MeetingDetailModal.tsx`, separate type `AiMeetingSuggestion` in `features/meeting/types/meeting.types.ts`. `workspace/components/bento/BentoPulseDashboard.tsx` loads the suggestions of the first meeting returned by `getWorkspaceMeetings` and converts them through `meetingApi`.

## Endpoints
`POST /chat/messages/{messageId}/extract-tasks`, `GET /chat/messages/{messageId}/suggestions`, `POST /ai-suggestions/{id}/convert-to-task`, `PATCH /ai-suggestions/{id}/reject`, `POST /meetings/{meetingId}/extract-signals|ai-extract`, `GET /meetings/{meetingId}/suggestions|ai-suggestions`.

Phụ thuộc: task: `TaskService.createTask`; project: `ProjectSecurityService.requireProjectMember / requireProjectManager`, `ProjectMemberRepository.findByProjectIdAndStatusWithUser`; chat: `ChatMessageRepository.findById`, `ChatMessage`, `ChatMention` (+ message mentions/attachments); meeting: `MeetingRepository.findById`, `MeetingTranscriptRepository.findById / findByMeetingId`, `TranscriptStatus`; auth: `User`; activitylog: `ActivityLogService.log` (`AI_PROPOSAL_CONFIRMED`).

Được dùng bởi: meeting: `AiSuggestionRepository.countByMeetingTranscriptId` (`MeetingServiceImpl` detail → `aiSuggestionCount`); frontend: `features/chat` (`chatApi` + `MessageItem`), `features/meeting` (`meetingApi` + `MeetingDetailModal`), `features/workspace/components/bento/BentoPulseDashboard` (via `meetingApi`).
