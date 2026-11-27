# TnTask Meeting Recording Plan — Ghi âm, transcript tự động và AI chạy nền

**Goal:** Đáp ứng FR-MEET-05 / BR-MEET-02 (thu transcript tự động), FR-AI-06 (AI tự kích hoạt khi transcript `COMPLETED`), FR-AI-07 (không có dữ liệu thì báo "Không có dữ liệu phân tích"). Phạm vi là **demo cuộc họp 3–5 phút**, không cần chịu tải cuộc họp dài. Giải quyết phần còn lại của #40 trong `docs/KNOWN_BUGS.md`.

**Luồng đã chốt:**
```
Vào phòng (đồng ý ghi âm) → trình duyệt mỗi người ghi micro của mình (MediaRecorder, 1 file/lần vào phòng)
Rời phòng / nhận MEETING_ENDED → dừng ghi, upload file
Bấm "Kết thúc" → transcript = PROCESSING                      UI: "Đang tạo biên bản…"
Job nền (chờ đủ file hoặc tối đa ~20 s):
  bước 1: Gemini audio → câu thoại, ghép theo thời gian → "[mm:ss] Tên: ..." → COMPLETED   WS: MEETING_TRANSCRIPT_READY
  bước 2: extractSignalsFromMeeting (code hiện có) → ai_status DONE                        WS: MEETING_AI_READY
PM duyệt / từ chối từng gợi ý  ← chỉ chỗ này cần người bấm
```
Không có nút thứ hai để "tạo gợi ý". Nút **"Phân tích lại"** chỉ hiện khi lỗi hoặc khi biên bản được sửa tay. Nhập/dán biên bản tay và mẫu biên bản demo vẫn giữ làm đường dự phòng.

**Vì sao ghi theo từng người:** phòng Jitsi nằm trong iframe khác origin (8x8.vc), trang TnTask không lấy được âm thanh của phòng. Mỗi người tự ghi micro của mình thì miễn phí, và biết chắc ai nói câu nào (mỗi file thuộc một user), không cần Gemini đoán người nói.

## Global Constraints

- Tiếng Việt cho comment, thông báo lỗi, commit; không Co-Authored-By.
- Theo `CLAUDE.md` gốc: thay đổi schema = migration Flyway (bắt đầu từ **V11**, V10 đã dùng cho `ai_dashboard_insight`), migration phải tương thích ngược một phiên bản (rollback chỉ đổi image). Chỉ **thêm** cột/bảng/giá trị, không xoá hay đổi tên.
- **File âm thanh không bao giờ được phục vụ công khai.** `/uploads/**` đang `permitAll` (`SecurityConfig`, `WebMvcConfig`), nên lưu ở thư mục riêng (`app.meeting-audio.dir`, mặc định `data/meeting-audio`), ngoài `uploads/`, không đẩy lên Cloudinary. Trên prod phải có volume riêng trong `docker-compose.prod.yml`.
- Đẩy WebSocket sau commit bằng `AfterCommit.run(...)`. Job nền không chạy trong transaction của request.
- Gọi Gemini **không** nằm trong `@Transactional` của job (bài học #98: giữ kết nối DB suốt lúc chờ AI).
- i18n bắt buộc cho mọi chuỗi UI mới (namespace `meeting`, đủ vi/en), chạy `npm run check:i18n`.
- Mỗi phiên kết thúc: `mvn test` xanh (phiên backend), `npm run build` + `npm run check:i18n` xanh (phiên frontend).

## Trạng thái phiên

| Phiên | Việc | Làm sau | Trạng thái |
|---|---|---|---|
| R1 | Backend: schema, lưu file ghi âm, API upload | — | ✅ 2026-11-26 |
| R2 | Backend: job nền (Gemini audio → transcript → AI), sự kiện, chạy lại | R1 | ✅ 2026-11-26 |
| R3 | Frontend: ghi âm trong phòng họp và upload | R1 | ✅ 2026-11-26 |
| R4 | Frontend: trạng thái transcript/AI, bỏ tự trích xuất, kiểm chứng end-to-end, tài liệu | R2, R3 | ✅ 2026-11-27 |

## Cách làm mỗi phiên

Người dùng gõ `làm phiên R<n>` sau `/clear`. Claude đọc file này, `CLAUDE.md` gốc, `tntask-backend/src/main/java/com/tntask/modules/meeting/CLAUDE.md` và `modules/ai/CLAUDE.md`. Làm trên nhánh `feat/meeting-recording` (đã tạo từ `develop`). Làm lần lượt từng task, đánh `[x]` khi xong. Bước cần thao tác tay (thiết bị thật, micro, khoá API, VM) ghi rõ "NGƯỜI LÀM". Lỗi phát hiện mà không sửa trong phiên thì ghi vào `docs/KNOWN_BUGS.md`, không ghi vào CLAUDE.md. Đóng phiên: đánh ✅ + ngày ở bảng trên, cập nhật CLAUDE.md của module bị đụng (kể cả hai dòng `Phụ thuộc:` / `Được dùng bởi:` nếu thêm lời gọi chéo module), gộp 1 commit `feat: phiên R<n> ...`.

---

## Phiên R1 — Schema, lưu file ghi âm, API upload

**Files:** tạo `db/migration/V11__meeting_recording.sql`, entity `MeetingAudio` + `MeetingAudioRepository` (module `meeting`), `MeetingAudioStorage` (ghi/đọc/xoá file), mở rộng `MeetingController` / `MeetingService(Impl)`, `application.yml`, `docker-compose.prod.yml`, `.env.example`; test trong `src/test/.../meeting`.

- [x] **R1.1 Migration V11** (V10 đã có):
  - Bảng `meeting_audio`: `id`, `meeting_id` (FK `ON DELETE CASCADE`), `user_id` (FK `ON DELETE CASCADE`: là dữ liệu tạm, không được chặn xoá user như `meeting_participant`, #47), `file_path`, `mime_type`, `size_bytes`, `recording_started_at` (TIMESTAMPTZ, giờ client), `duration_ms`, `created_at`. Một user có thể có nhiều file (vào lại phòng = file mới).
  - `meeting_transcript`: thêm `source` (`MANUAL | AUDIO`, mặc định `MANUAL`), `ai_status` (`NONE | RUNNING | DONE | FAILED`, mặc định `NONE`), `error_message` (nullable). Thay ràng buộc CHECK của `processing_status` để thêm `NO_DATA` (FR-AI-07). Dữ liệu cũ giữ nguyên.
  - Cập nhật enum Java tương ứng (`TranscriptStatus.NO_DATA`, enum mới `TranscriptSource`, `TranscriptAiStatus`).
- [x] **R1.2 Lưu file:** `MeetingAudioStorage` ghi vào `{app.meeting-audio.dir}/{meetingId}/{uuid}.webm`. Tên file do server sinh, không dùng tên client gửi. Có hàm xoá cả thư mục của một cuộc họp.
- [x] **R1.3 API** `POST /meetings/{id}/audio` (multipart: `file`, `recordingStartedAt` epoch ms, `durationMs`):
  - quyền: `getAccessibleMeeting` → `requireProjectMember` → user phải có dòng participant với `joinedAt` khác null; `requireWritable`;
  - trạng thái: cuộc họp `ONGOING`, hoặc `ENDED` và transcript chưa qua bước 1 (chưa `COMPLETED`/`NO_DATA`); muộn hơn thì 409 "Biên bản đã được tạo, không nhận thêm ghi âm";
  - kiểm tra: MIME `audio/webm` / `audio/ogg` / `audio/mp4` (Safari), kích thước ≤ 15 MB (`app.meeting-audio.max-bytes`), `durationMs` ≤ 30 phút; file rỗng → 400;
  - trả `{ id, receivedCount }`. Sau khi lưu, gọi hook "đủ file chưa" mà R2 sẽ cài (R1 để trống, chỉ là một phương thức gọi sau commit).
- [x] **R1.4 Cấu hình:** `app.meeting-audio.dir`, `max-bytes`, `enabled` (env `MEETING_AUDIO_*`). Prod: thêm volume `meeting_audio:/app/data/meeting-audio` cho backend trong `docker-compose.prod.yml`, ghi biến vào `.env.example`. `client_max_body_size 30m` của `deploy/nginx/nginx.conf` đã đủ, chỉ cần xác nhận.
- [x] **R1.5 Test (Mockito):** upload đúng; không phải participant đã vào phòng → 403/404; cuộc họp `SCHEDULED`/`CANCELLED` → 400; transcript đã `COMPLETED` → 409; MIME sai, file quá lớn → 400.

**Review focus:** file không lộ ra URL công khai; FK của `meeting_audio` không chặn xoá user; migration chạy được trên DB đã có dữ liệu (thử `mvn spring-boot:run` với DB dev hiện tại).

**Ghi chú R1 (2026-11-26):**
- Upload nằm ở service riêng `MeetingAudioService` (không nhồi vào `MeetingServiceImpl`); hook R2 là `MeetingRecordingProcessor.onAudioUploaded(meetingId)`, gọi sau commit.
- Thêm so với kế hoạch: cột `meeting_transcript.processing_started_at` (cho R2.6 phát hiện job treo), giới hạn `max-files-per-user` = 10, kiểm tra chữ ký byte đầu file (webm/ogg/mp4), rollback thì xoá file vừa ghi. `ENDED` mà chưa có transcript `AUDIO` → 409 (R2 tạo transcript `PROCESSING` trong `endMeeting` thì upload sau khi kết thúc mới được nhận).
- Migration xoá CHECK cũ của `processing_status` theo nội dung ràng buộc (khối `DO`), không giả định tên.
- **NGƯỜI LÀM:** lúc làm R1 Docker không chạy nên chưa thử V11 trên DB dev. Bật Docker, `docker compose up -d`, `mvn spring-boot:run` trong `tntask-backend/`, xem log Flyway "Successfully applied 1 migration ... v11" và app khởi động (Hibernate `validate` khớp schema).

---

## Phiên R2 — Job nền: Gemini audio → transcript → AI

**Files:** `GeminiAiClient` (thêm hàm gọi audio), service mới `MeetingRecordingProcessor` (module `meeting`), `AsyncConfig` (executor `meetingAiExecutor`), `MeetingServiceImpl.endMeeting / submitTranscript`, `MeetingController` (API chạy lại), `AiExtractionService` (nếu cần tách phần không transaction), test.

- [x] **R2.1 `GeminiAiClient.transcribeAudio(List<AudioInput>, String prompt)`:** gửi nhiều phần `inline_data` (base64, `mime_type`) cùng một request, mỗi phần có một phần `text` đứng trước ghi người nói và mốc thời gian. Read timeout riêng **90 s** (request factory riêng; client văn bản giữ 20 s), có thử `fallback-model` khi 429/5xx giống `generate`. Không có API key → trả null. Tổng dung lượng inline giữ dưới giới hạn của Gemini (**kiểm tra giới hạn hiện hành**); vượt thì báo lỗi rõ ràng, không cắt file.
- [x] **R2.2 Prompt + ghép kết quả:** yêu cầu Gemini trả JSON `[{fileIndex, startSec, text}]`, tiếng Việt, bỏ câu trùng do tiếng vọng giữa các file chồng thời gian, bỏ đoạn im lặng. Backend tính mốc tuyệt đối = `recording_started_at(file) + startSec − meeting.startedAt` (âm thì về 0), gắn tên người nói từ `user` của file, sắp xếp, xuất `[mm:ss] Tên: câu` (đúng định dạng các parser AI đang đọc). JSON hỏng → `FAILED` kèm `error_message`.
- [x] **R2.3 Kích hoạt:**
  - `endMeeting`: nếu `app.meeting-audio.enabled` và chưa có transcript thì tạo transcript `PROCESSING`, `source=AUDIO`; sau commit lên lịch job với độ trễ `app.meeting-audio.wait-seconds` (mặc định 20 s).
  - Hook "đủ file" của R1: khi mọi participant có `joinedAt` đều đã có ít nhất một file thì chạy job ngay, không chờ hết thời gian.
  - Job chỉ chạy một lần cho mỗi transcript: chuyển trạng thái có điều kiện (`UPDATE ... WHERE processing_status='PROCESSING' AND ai_status='NONE'` hoặc khoá hàng), tránh lỗi kiểu #81.
- [x] **R2.4 Job (`@Async("meetingAiExecutor")`, core 1, max 2, `CallerRunsPolicy` không dùng: hàng đợi đầy thì đánh `FAILED`):**
  1. Không có file nào → `NO_DATA`, gửi WS, dừng.
  2. Đọc file, gọi `transcribeAudio` (ngoài transaction). Lỗi/null → `FAILED` + `error_message`.
  3. Lưu `content`, `COMPLETED`, ghi activity log `MEETING_TRANSCRIPT_SUBMITTED` (actor = organizer, chi tiết "tự động từ ghi âm"), WS `MEETING_TRANSCRIPT_READY`.
  4. `ai_status=RUNNING` → gọi `extractSignalsFromMeeting(meetingId, organizerId)`. Organizer không còn quyền (bị loại khỏi project) thì dùng một PM của project; không còn ai → `ai_status=FAILED`. Thành công → `DONE`, WS `MEETING_AI_READY`; lỗi → `FAILED`.
  5. Xoá file âm thanh sau khi transcript `COMPLETED` (giữ lại khi `FAILED` để chạy lại). Có cờ `app.meeting-audio.keep-files` cho lúc debug.
- [x] **R2.5 Chạy lại** `POST /meetings/{id}/transcript/reprocess` (organizer/PM/owner, `requireWritable`): transcript `FAILED` thì chạy lại từ bước 2; `COMPLETED` mà `ai_status` `FAILED` hoặc biên bản đã sửa tay thì chỉ chạy bước 4. Đang chạy → 409.
- [x] **R2.6 Treo do khởi động lại server:** lúc khởi động, transcript `PROCESSING` hoặc `ai_status=RUNNING` quá 10 phút → `FAILED` ("Bị gián đoạn, hãy chạy lại").
- [x] **R2.7 Nộp tay:** `submitTranscript` vẫn dùng được: đặt `source=MANUAL`, `ai_status=NONE`, ghi đè cả khi đang `PROCESSING`/`FAILED` (job đang chạy thấy trạng thái đổi thì bỏ kết quả của mình).
- [x] **R2.8 Response + WS:** `MeetingTranscriptDto` / `MeetingDetailResponse` / `MeetingResponse` thêm `source`, `aiStatus`, `errorMessage`, `audioCount`. Sự kiện mới trên `/topic/project/{projectId}/meetings`: `MEETING_TRANSCRIPT_READY`, `MEETING_TRANSCRIPT_FAILED`, `MEETING_AI_READY` (kèm `meetingId`).
- [x] **R2.9 Test:** mock `GeminiAiClient`: không file → `NO_DATA`; Gemini null → `FAILED`; ghép đúng thứ tự và mốc `[mm:ss]` với 2 file lệch giờ bắt đầu; job không chạy hai lần; AI lỗi → transcript vẫn `COMPLETED`, `ai_status=FAILED`; reprocess đúng quyền và trạng thái.

**Review focus:** không gọi Gemini trong transaction; không chạy trùng job; actor của bước AI có quyền thật; file bị xoá đúng lúc.

**Ghi chú R2 (2026-11-26):**
- Giới hạn Gemini đã kiểm tra (tài liệu audio understanding, 11/2026): cả request inline tối đa **20 MB** gồm prompt; trang file-input chung ghi 100 MB nhưng trang audio vẫn ghi 20 MB nên chọn mức thấp. `MAX_INLINE_AUDIO_BYTES` = 14 MB dữ liệu gốc (base64 ×4/3 ≈ 18,7 MB). Demo 3–5 phút ở 24 kbps chỉ ~1 MB/người.
- Không có cột mới: `processing_started_at` làm "vé" của lần chạy (UPDATE có điều kiện nhận việc, chỉ vé khớp mới ghi kết quả). Job gửi thẳng vào `meetingAiExecutor` (không dùng `@Async` tự gọi), hẹn giờ bằng `TaskScheduler` của Spring Boot. Watchdog (`MeetingRecordingWatchdog`) chạy lúc khởi động và mỗi 5 phút; lúc khởi động hẹn lại các biên bản đang chờ mà chưa ai nhận.
- Thêm so với kế hoạch: backend bỏ câu trùng (tiếng vọng) giữa hai file trong 3 s; NO_DATA cả khi có file nhưng Gemini trả `[]`; nộp tay xoá luôn ghi âm tạm; sự kiện WS kèm `transcriptStatus` / `aiStatus` / `message`.
- `extractSignalsFromMeeting` vẫn là một transaction bao cả lúc chờ Gemini (có từ trước, ghi #98); job không mở transaction bao ngoài. Việc nhỏ còn lại ghi #99.
- **Kiểm chứng trên app thật (2026-11-26, DB dev + `GEMINI_API_KEY` thật, script gọi REST):** Flyway áp V10 + V11, app khởi động không lỗi wiring. Kết thúc không ghi âm → `PROCESSING` → `NO_DATA` sau 20 s; reprocess `NO_DATA` → 400, thành viên thường → 403; upload sau `NO_DATA` → 409; nộp tay → `MANUAL`, reprocess → AI `DONE` (có gợi ý), bấm lần hai ngay → 409; webm giả upload trước khi kết thúc → job chạy ngay (~1 s), Gemini nhận đúng định dạng request và trả 400 "media ... malformed" → `FAILED`, reprocess chạy lại được; watchdog lúc khởi động đánh `FAILED` job treo 11 phút và hẹn lại job chưa ai nhận (chạy xong sau 20 s). Hai lỗi tìm ra lúc này đã sửa: reprocess AI bấm hai lần đều lọt (nay nhận việc ngay trong request), và kết thúc khi mọi người đã gửi file vẫn chờ 20 s (nay chạy ngay). Chưa thử giọng nói thật (không có ffmpeg/micro): để R4.5.

---

## Phiên R3 — Frontend: ghi âm trong phòng họp

**Files:** hook mới `features/meeting/hooks/useMeetingRecorder.ts`, `MeetingRoomModal.tsx`, `api/meetingApi.ts`, `types/meeting.types.ts`, `i18n/locales/{vi,en}/meeting.json`.

- [x] **R3.1 Đồng ý ghi âm:** trước khi nhúng Jitsi, `MeetingRoomModal` hỏi "Cuộc họp này được ghi âm để tạo biên bản tự động" với hai nút Đồng ý / Vào không ghi âm. Trong phòng hiện chấm đỏ "Đang ghi âm" (hoặc "Không ghi âm").
- [x] **R3.2 `useMeetingRecorder`:** `getUserMedia({audio: {echoCancellation: true, noiseSuppression: true}})` (stream riêng, Jitsi vẫn dùng micro bình thường), `MediaRecorder` chọn MIME đầu tiên được hỗ trợ trong `audio/webm;codecs=opus` → `audio/ogg;codecs=opus` → `audio/mp4`, `audioBitsPerSecond` 24000. Thu các mảnh vào mảng, lúc dừng gộp thành một Blob. Ghi `recordingStartedAt = Date.now()` lúc bắt đầu.
- [x] **R3.3 Tắt micro trong Jitsi = không ghi:** nghe sự kiện `audioMuteStatusChanged` của Jitsi External API và đặt `track.enabled = false/true`. Dùng cách này, **không** dùng `pause()`, để file vẫn giữ đúng dòng thời gian (ghi im lặng) và mốc `[mm:ss]` không bị lệch. Phòng fallback iframe (không có External API) thì không ghi âm.
- [x] **R3.4 Dừng và upload** trong mọi trường hợp rời phòng: đóng modal, nhận `MEETING_ENDED`/`CANCELLED` (đường tự thoát hiện có), organizer bấm "Kết thúc" (**upload xong rồi mới gọi `endMeeting`**, để file của organizer kịp vào job). Upload một lần, thử lại 1 lần nếu lỗi mạng. Gọi trước `leaveMeeting` hiện có. `beforeunload`: thử `navigator.sendBeacon` không được vì cần Bearer token, nên chấp nhận mất file khi đóng tab (ghi rõ trong CLAUDE.md module).
- [x] **R3.5 Dọn dẹp:** dừng mọi track micro khi đóng modal (tắt đèn micro của trình duyệt); không để effect chạy hai lần tạo hai recorder (StrictMode); listener của lần mở cũ không được upload sau khi lần mới đã bắt đầu (cùng kiểu bảo vệ như #86).
- [x] **R3.6 Trình duyệt không hỗ trợ / bị từ chối quyền micro:** vào phòng bình thường, hiện "Không ghi âm được trên trình duyệt này" (i18n), không chặn cuộc họp.
- [x] **R3.7** `npm run build` + `npm run check:i18n` xanh.

**Review focus:** không ghi lúc người dùng đã tắt micro; upload trước `endMeeting`; không rò track micro sau khi đóng phòng.

**Ghi chú R3 (2026-11-26):**
- Ghi âm bắt đầu ngay trong sự kiện bấm "Đồng ý" (không trong effect, nên StrictMode không tạo hai recorder); Jitsi chỉ được nhúng sau khi người dùng chọn. Track micro để `enabled = false` cho tới `videoConferenceJoined`, lúc đó lấy `isAudioMuted()` rồi bám theo `audioMuteStatusChanged`.
- Mỗi lần `start` là một phiên riêng; `stopAndUpload` / `discard` tách phiên ra ngay (đồng bộ), nên gọi lần hai không làm gì và upload muộn của lần mở cũ không đụng tới lần mở mới. Listener Jitsi của lần chạy cũ bị chặn bằng cờ `cancelled` như #86.
- Thêm so với kế hoạch: organizer bấm "Kết thúc" mà API lỗi thì ghi tiếp sang file mới (file cũ đã gửi); "Không có quyền dùng micro" tách khỏi "trình duyệt không hỗ trợ"; phòng có JWT mà không tải được External API (khung lỗi + "Thử lại") vẫn giữ phiên ghi, chỉ phòng công khai rơi về iframe mới bỏ ghi. Types frontend thêm `NO_DATA`, `source`, `aiStatus`, `errorMessage`, `audioCount`.
- Không tự dừng ghi ở 30 phút phía trình duyệt (backend trả 400, file mất): ngoài phạm vi demo 3–5 phút.
- Chưa thử trên trình duyệt thật với micro (cần thiết bị): để R4.5, **NGƯỜI LÀM**.

---

## Phiên R4 — UI trạng thái, bỏ tự trích xuất, kiểm chứng, tài liệu

**Files:** `MeetingDetailModal.tsx`, `ProjectMeetingTab.tsx`, `WorkspaceMeetingHub.tsx`, `shared/utils/meetingLabel.ts`, `meetingApi.ts`, i18n; `modules/meeting/CLAUDE.md`, `modules/ai/CLAUDE.md`, `docs/KNOWN_BUGS.md`, `docs/SRS.md` (nếu cần ghi cách đáp ứng).

- [x] **R4.1 Bỏ tự trích xuất khi mở tab AI** (`useEffect` gọi `handleExtractSignals` trong `MeetingDetailModal`, khoảng dòng 182). Tab AI chỉ đọc `aiStatus` và danh sách gợi ý. Lý do: khi đã có job nền, mở tab AI lúc job đang chạy sẽ trích xuất hai lần, gửi trùng thông báo cho PM (#78) và tốn quota.
- [x] **R4.2 Hiển thị trạng thái:**
  - transcript `PROCESSING` → "Đang tạo biên bản từ ghi âm…" (có vòng xoay);
  - `COMPLETED` + `aiStatus=RUNNING` → hiện biên bản, tab AI "Đang phân tích AI…";
  - `NO_DATA` → "Không có dữ liệu phân tích" + ô nhập biên bản tay (FR-AI-07);
  - `FAILED` / `aiStatus=FAILED` → thông báo lỗi + nút **"Phân tích lại"** (`reprocess`), chỉ hiện cho organizer/PM;
  - biên bản có `source=AUDIO` hiện nhãn "Tạo tự động từ ghi âm".
  Nhãn trạng thái đi qua `meetingLabel.ts`. Banner lỗi dùng `UiMessage` (#88).
- [x] **R4.3 Realtime:** `MeetingDetailModal` (khi đang mở) và `ProjectMeetingTab` nghe 3 sự kiện mới và tải lại chi tiết/danh sách. Thêm polling dự phòng 5 s khi đang `PROCESSING`/`RUNNING`, dừng khi hết trạng thái chờ.
- [x] **R4.4 Nút "Phân tích lại" khi sửa biên bản tay:** sau khi lưu biên bản tay, hiện nút để PM tự chạy AI (thay cho việc tự gọi khi mở tab).
- [x] **R4.5 Kiểm chứng end-to-end — NGƯỜI LÀM** (cần 2 thiết bị có micro, đeo tai nghe, có `GEMINI_API_KEY`):
  1. Tạo cuộc họp, 2 người vào phòng, đồng ý ghi âm, nói 2–3 phút theo kịch bản có từ khoá công việc (ví dụ "Tâm làm API đăng nhập, hạn thứ Sáu, ưu tiên cao").
  2. Organizer bấm Kết thúc → thấy "Đang tạo biên bản…" → biên bản đúng tên người nói, mốc giờ tăng dần → "Đang phân tích AI…" → có gợi ý. Đo thời gian từ lúc bấm tới lúc có gợi ý (mục tiêu < 60 s).
  3. Một người tắt micro một đoạn → đoạn đó không có trong biên bản.
  4. Không ai đồng ý ghi âm → `NO_DATA`, nhập tay được.
  5. Tạm bỏ `GEMINI_API_KEY` → `FAILED`, bấm "Phân tích lại" sau khi trả lại key thì chạy được.
  Ghi kết quả vào cuối file này.
- [x] **R4.6 Tài liệu:** cập nhật `modules/meeting/CLAUDE.md` (Data, Lifecycle, Side effects, Endpoints, Frontend, `Phụ thuộc` / `Được dùng bởi` với lời gọi sang `ai`) và `modules/ai/CLAUDE.md` (gọi từ job nền, actor organizer/PM, bỏ tự trích xuất ở frontend). Trong `KNOWN_BUGS.md`: cập nhật #40 (phần đã đáp ứng, phần còn lại: mất file khi đóng tab, chất lượng phụ thuộc tai nghe, chỉ phù hợp cuộc họp ngắn). Cập nhật kịch bản demo nếu có.
- [x] **R4.7** `mvn test`, `npm run build`, `npm run check:i18n` xanh.

**Ghi chú R4 (2026-11-26):**
- Bỏ `useEffect` tự trích xuất (nó còn nằm sau `if (!isOpen) return null`, sai thứ tự hook). Nút "Kích hoạt AI trích xuất" thay bằng **"Phân tích lại"** (`POST /transcript/reprocess`) ở cả tab Biên bản và tab AI, chỉ hiện cho organizer / `canManageInvitees` và chỉ khi backend sẽ nhận (`FAILED` + `AUDIO`, hoặc `COMPLETED` trừ `AUDIO` + `DONE`, không có bước nào đang chạy). `meetingApi.extractSignals` giữ lại nhưng không còn ai gọi.
- Tải lại nền (WS / polling 5 s) không hiện vòng xoay, không ghi đè biên bản người dùng đang gõ, bỏ phản hồi của cuộc họp đã đóng. Đang `PROCESSING` vẫn nhập tay được (nộp tay thắng job, R2.7).
- Thêm so với kế hoạch: nhãn trạng thái trên thẻ cuộc họp ở `ProjectMeetingTab` và `WorkspaceMeetingHub` (`getMeetingPipelineLabel`); `ProjectMeetingTab` tải lại im lặng khi có sự kiện và poll 5 s khi có cuộc họp đang chờ; `BentoPulseDashboard` chỉ lấy cuộc họp có biên bản `COMPLETED`. Câu gợi ý `noSignalsHint` đổi theo nút mới.
- `WorkspaceMeetingHub` không biết vai trò project, nên ở đó chỉ organizer thấy "Phân tích lại" (backend vẫn cho PM/owner).
- `npm run build`, `npm run check:i18n`, `mvn test` xanh. Chưa chạy UI trên trình duyệt: gộp vào R4.5.

---

## Kết quả kiểm chứng

**R4.5 (2026-11-27, người dùng tự thử trên trình duyệt thật với micro):** luồng ghi âm → biên bản → AI chạy đạt, người dùng xác nhận OK. Hai lỗi phát hiện trong lúc thử, đã sửa ở commit `9bad651`:
- Biên bản đúng nhưng gợi ý AI "kém thông minh": `gemini-3.5-flash` trả 503 "high demand" nên kết quả rơi về bộ luật. `GeminiAiClient` nay thử model chính → dự phòng nhiều vòng, có chờ (2 s, 5 s), và coi phản hồi rỗng là lỗi tạm thời.
- File ghi âm của biên bản `FAILED` (và cuộc họp không kết thúc) nằm mãi trên đĩa. Watchdog nay xoá sau `MEETING_AUDIO_RETENTION_DAYS` (7) ngày và dọn thư mục mồ côi. Dữ liệu thử "R2 test audio giả" đã xoá khỏi DB dev.
