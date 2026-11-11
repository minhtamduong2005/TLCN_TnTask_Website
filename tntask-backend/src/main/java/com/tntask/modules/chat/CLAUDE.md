# Module chat (SRS 3.7) — backend + `tntask-frontend/src/features/chat`

All logic is in `ChatServiceImpl` (behind the `ChatService` interface). There is no edit or delete of messages.

## Data
- `ChatMessage` does **not** extend `BaseEntity`: own UUID id, `sentAt` (`@CreationTimestamp`), no `updatedAt`, no soft delete. JPA relations to `Project` (required), `Task` (optional), `User` sender, `parentMessage` (self, optional).
- One table holds three kinds of message:
  - project channel: `task = null`, `parentMessage = null`
  - task discussion (FR-CHAT-02): `task` set, `parentMessage = null`
  - thread reply (FR-CHAT-03): `parentMessage` set; always the parent's `task` (one level only)
- `ChatMention`: composite key `(chat_message_id, user_id)`.
- `FileAttachment`: belongs to a `chatMessage` or (column exists, unused by chat code) a `task`. Stores only metadata + `fileUrl`; the file itself was uploaded beforehand.

## Permissions (BR-CHAT-02)
Every operation calls `ProjectSecurityService.requireProjectMember` on the message's project; PM and member have the same rights. Every path resolves the project with `ProjectSecurityService.getAccessibleProject` (404 if the project or its workspace is deleted), including paths that start from a message, task or attachment id; tasks are loaded with `findByIdAndDeletedAtIsNull`. `getAttachment` returns 404 "Không tìm thấy tệp đính kèm" when no live project can be found (no message and no live task). `sendMessage` (REST and STOMP) and `uploadChatAttachment` call `ProjectSecurityService.requireWritable` after the membership check (#8): a suspended or archived project is read-only, nothing is saved, uploaded or broadcast. Reads are not blocked.

## Behaviors
- **Send** (REST `POST /projects/{id}/messages` or STOMP `/app/chat.send`, same `sendMessage`): content or at least one attachment required; content is trimmed. `taskId` must belong to the project; `parentMessageId` must belong to the project and be a top-level message (replying to a reply → 400); a reply takes the parent's task, and a request `taskId` different from it → 400 (#33). Mentions: ids are deduplicated; an id that is not an ACTIVE member of the project (`ProjectSecurityService.getCurrentUserRole` null; a workspace owner counts) is skipped silently (BR-CHAT-01, #30); the rest are saved and get a `CHAT_MENTION` notification (except the sender). Attachments are saved from the client-supplied metadata as-is.
- **History** (FR-CHAT-06): cursor pagination on `sentAt` (`before`, `size` clamped to 1..100, default 30), newest first, top-level messages only. Response has `messages`, `hasMore`, `nextCursor` (= `sentAt` of the oldest returned), `totalReturned`.
- **Thread**: `GET /messages/{id}/thread` returns all replies oldest first, unpaged. Each message response carries `replyCount`.
- **Search**: `LIKE %keyword%` (case-insensitive, `%`, `_`, `!` escaped with `ESCAPE '!'`), limit clamped to 1..50. Without `taskId`: channel messages only (`task IS NULL`, including their thread replies, `searchChannelMessages`); with `taskId`: that task's messages (`searchTaskMessages`; task must be live and in the project). Two queries instead of one with `:taskId IS NULL`, which Postgres cannot type for a null UUID.
- **Upload** (FR-CHAT-05): `POST /projects/{id}/attachments` (multipart, ≤25 MB) uploads to Cloudinary folder `tntask/chat/{projectId}` and returns metadata only; nothing is persisted until the client sends a message with it.
- **Send with attachments**: `sendMessage` rejects the whole message with 400 "Tệp đính kèm không hợp lệ" (before saving anything) if any `fileUrl` fails `CloudinaryService.isTrustedFileUrl`: it must be a local `/uploads/...` or `/api/v1/uploads/...` path that stays inside `uploadDir` after `normalize()`, or `https://res.cloudinary.com/{cloudName}/...` of the configured account.
- **Download**: `GET /chat/attachments/{id}/download?inline=` proxies the bytes through `CloudinaryService.downloadFile(fileUrl)` (local file inside `uploadDir`, Cloudinary API, or an HTTPS GET of our own Cloudinary URL) so private Cloudinary assets work. `downloadFile` re-checks `isTrustedFileUrl` and returns 400 for anything else, including old rows already in the DB. This is the only endpoint that accepts `?token=` (see auth).
- Response mapping runs 3 queries per message (reply count, mentions, attachments).
- No activity log is written for chat.

## Realtime
`broadcastMessage` sends the `ChatMessageResponse` to `/topic/project/{projectId}` (always, including task and thread messages), `/topic/task/{taskId}` when a task is set, and `/topic/message/{parentId}/replies` for replies. `WebSocketAuthInterceptor` handles SUBSCRIBE for all three patterns by resolving the project, recording (session, subscription id, project) in `WebSocketSessionRegistry`, then checking membership; if that fails the record is removed (#57). A denied SUBSCRIBE is dropped silently (`preSend` returns `null`, logged as a warning): no `ERROR` frame, the connection and its other subscriptions (notifications) stay up. UNSUBSCRIBE removes the record. A client `SEND` is accepted only for `/app/**` (`@MessageMapping`); a `SEND` to `/topic`, `/queue` or `/user` is dropped, otherwise the simple broker would rebroadcast it unchecked (#59). The subscription registry keeps the first record for a duplicate subscription id, as Spring's broker does. Sessions are closed after commit when the user is removed from the project or workspace, or when the project/workspace is deleted (#50). The shared `websocket-client.ts` stops auto-reconnect after a STOMP `ERROR` frame (now only a rejected CONNECT) and reconnects on the next `subscribe`/mount. STOMP send errors are not reported back to the client (no `@MessageExceptionHandler`, no user queue).

## Frontend
- `api/chatApi.ts`: the REST endpoints above plus the AI calls for chat (`extractTasksFromMessage`, `getSuggestionsForMessage`, `convertSuggestionToTask`, `rejectSuggestion`; see `modules/ai/CLAUDE.md`). There is no `features/ai`.
- `hooks/useChatMessages.ts`: React Query `useInfiniteQuery` keyed `['chat','project',projectId]` or `['chat','task',taskId]`; subscribes via the shared `useWebSocket`/`useSubscription` to the project topic and the task topic, filters by `taskId`, dedups by id, sorts by `sentAt`. Replies only bump the parent's `replyCount`. Sending is optimistic (`temp-*` id, `isPending`); it goes over STOMP when connected and falls back to REST only if the frame could not be sent. The pending message is matched to the echo by content + sender.
- `hooks/useThreadReplies.ts`: `useQuery` keyed `['chat','thread',parentId]`, subscribes to `/topic/message/{id}/replies`.
- `components/MessageItem.tsx` hosts the "extract tasks with AI" button and the suggestion accept/reject UI.

## Endpoints
`POST/GET /projects/{projectId}/messages`, `GET /projects/{projectId}/messages/search?keyword=&taskId=&limit=`, `GET /tasks/{taskId}/messages`, `GET /messages/{messageId}/thread`, `POST /projects/{projectId}/attachments`, `GET /chat/attachments/{attachmentId}/download`. STOMP: `/app/chat.send`.

Phụ thuộc: project: `ProjectSecurityService.getAccessibleProject / requireProjectMember / requireWritable / getCurrentUserRole`; task: `TaskRepository.findByIdAndDeletedAtIsNull`, `Task` (JPA relation); auth: `UserRepository`, `CloudinaryService.uploadFile / downloadFile / isTrustedFileUrl`; notification: `NotificationService.createNotification` (`CHAT_MENTION`); frontend: `features/auth` (`authApi`), `features/project` (`projectApi`, types).

Được dùng bởi: ai: `ChatMessageRepository.findById`, `ChatMessage`, `ChatMention` (extract/convert); config: `WebSocketAuthInterceptor` (`ChatMessageRepository.findById` for `/topic/message/*/replies`); frontend: `features/project/ProjectDetailPage` (`ProjectChatView`), `features/task/TaskDetailModal` (`TaskDiscussionTab`), `features/workspace/HomePage` (`WorkspaceChatHub`, `QuickChatFloatingWidget`).
