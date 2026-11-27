package com.tntask.modules.meeting.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tntask.common.tx.AfterCommit;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import com.tntask.modules.ai.client.GeminiAiClient;
import com.tntask.modules.ai.extraction.service.AiExtractionService;
import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingAudio;
import com.tntask.modules.meeting.entity.MeetingParticipant;
import com.tntask.modules.meeting.entity.MeetingStatus;
import com.tntask.modules.meeting.entity.MeetingTranscript;
import com.tntask.modules.meeting.entity.TranscriptAiStatus;
import com.tntask.modules.meeting.entity.TranscriptSource;
import com.tntask.modules.meeting.entity.TranscriptStatus;
import com.tntask.modules.meeting.repository.MeetingAudioRepository;
import com.tntask.modules.meeting.repository.MeetingParticipantRepository;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.meeting.storage.MeetingAudioProperties;
import com.tntask.modules.meeting.storage.MeetingAudioStorage;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Supplier;

/**
 * Job nền tạo biên bản từ ghi âm rồi chạy AI (FR-MEET-05, BR-MEET-02, FR-AI-06, FR-AI-07).
 *
 * <p>Bước 1: đọc file ghi âm của từng người → Gemini chép lời → ghép theo thời gian thành "[mm:ss] Tên: câu"
 * → transcript COMPLETED (hoặc NO_DATA / FAILED). Bước 2: {@code extractSignalsFromMeeting} → ai_status DONE / FAILED.
 *
 * <p>Chống chạy trùng: mỗi bước "nhận việc" bằng một UPDATE có điều kiện ghi {@code processing_started_at = vé};
 * chỉ lần chạy giữ đúng vé mới được ghi kết quả, nên nộp biên bản tay hoặc "Phân tích lại" chen ngang thì
 * kết quả của job cũ bị bỏ. Gemini luôn được gọi ngoài transaction (mỗi lần đọc/ghi DB là một transaction ngắn).
 */
@Slf4j
@Service
public class MeetingRecordingProcessor {

    /** Khoảng cách tối đa (giây) để coi hai câu giống nhau ở hai file là tiếng vọng của cùng một câu. */
    private static final double ECHO_WINDOW_SEC = 3.0;

    private final MeetingRepository meetingRepository;
    private final MeetingTranscriptRepository transcriptRepository;
    private final MeetingAudioRepository audioRepository;
    private final MeetingParticipantRepository participantRepository;
    private final MeetingAudioStorage storage;
    private final MeetingAudioProperties properties;
    private final GeminiAiClient geminiAiClient;
    private final AiExtractionService aiExtractionService;
    private final ProjectSecurityService projectSecurityService;
    private final ActivityLogService activityLogService;
    private final SimpMessagingTemplate messagingTemplate;
    private final TransactionTemplate transactionTemplate;
    private final TaskScheduler taskScheduler;
    private final Executor executor;
    private final ObjectMapper objectMapper;

    public MeetingRecordingProcessor(MeetingRepository meetingRepository,
                                     MeetingTranscriptRepository transcriptRepository,
                                     MeetingAudioRepository audioRepository,
                                     MeetingParticipantRepository participantRepository,
                                     MeetingAudioStorage storage,
                                     MeetingAudioProperties properties,
                                     GeminiAiClient geminiAiClient,
                                     AiExtractionService aiExtractionService,
                                     ProjectSecurityService projectSecurityService,
                                     ActivityLogService activityLogService,
                                     SimpMessagingTemplate messagingTemplate,
                                     TransactionTemplate transactionTemplate,
                                     TaskScheduler taskScheduler,
                                     @Qualifier("meetingAiExecutor") Executor executor,
                                     ObjectMapper objectMapper) {
        this.meetingRepository = meetingRepository;
        this.transcriptRepository = transcriptRepository;
        this.audioRepository = audioRepository;
        this.participantRepository = participantRepository;
        this.storage = storage;
        this.properties = properties;
        this.geminiAiClient = geminiAiClient;
        this.aiExtractionService = aiExtractionService;
        this.projectSecurityService = projectSecurityService;
        this.activityLogService = activityLogService;
        this.messagingTemplate = messagingTemplate;
        this.transactionTemplate = transactionTemplate;
        this.taskScheduler = taskScheduler;
        this.executor = executor;
        this.objectMapper = objectMapper;
    }

    // ===================================================================================
    // Kích hoạt
    // ===================================================================================

    /** Sau khi kết thúc cuộc họp (đã commit): chờ {@code wait-seconds} cho mọi người gửi file rồi tạo biên bản. */
    public void scheduleTranscription(UUID meetingId) {
        // Mọi người đã gửi file trước khi kết thúc (organizer upload rồi mới gọi end) thì không cần chờ
        if (Boolean.TRUE.equals(tx(() -> everyJoinedParticipantHasAudio(meetingId)))) {
            submitTranscription(meetingId);
            return;
        }
        Instant at = Instant.now().plusSeconds(Math.max(0, properties.getWaitSeconds()));
        taskScheduler.schedule(() -> submitTranscription(meetingId), at);
    }

    /**
     * Hook gọi sau khi một file ghi âm đã commit: cuộc họp đã ENDED và mọi người từng vào phòng
     * đều đã gửi ít nhất một file thì chạy ngay, không chờ hết thời gian chờ.
     */
    public void onAudioUploaded(UUID meetingId) {
        Boolean ready = tx(() -> everyJoinedParticipantHasAudio(meetingId));
        if (Boolean.TRUE.equals(ready)) {
            log.info("[Recording] Cuộc họp {} đã đủ file ghi âm, tạo biên bản ngay", meetingId);
            submitTranscription(meetingId);
        }
    }

    /** Đưa bước 1 (rồi tự nối bước AI) vào hàng đợi. Lần thừa (đã có lần khác nhận) tự bỏ khi nhận việc. */
    public void submitTranscription(UUID meetingId) {
        try {
            executor.execute(() -> runTranscription(meetingId));
        } catch (RejectedExecutionException e) {
            log.warn("[Recording] Hàng đợi đầy, không tạo được biên bản cho cuộc họp {}", meetingId);
            failUnclaimedTranscription(meetingId, "Hệ thống đang bận, hãy bấm \"Phân tích lại\"");
        }
    }

    /**
     * Đưa riêng bước AI vào hàng đợi khi người dùng bấm "Phân tích lại". Nơi gọi đã nhận việc trong transaction
     * của request (ai_status = RUNNING, processing_started_at = {@code token}), nên lần bấm thứ hai thấy RUNNING → 409.
     */
    public void submitClaimedAi(UUID meetingId, UUID preferredActorId, Instant token) {
        try {
            executor.execute(() -> runAi(meetingId, preferredActorId, token));
        } catch (RejectedExecutionException e) {
            log.warn("[Recording] Hàng đợi đầy, không chạy được AI cho cuộc họp {}", meetingId);
            try {
                AiJob job = tx(() -> loadAiJob(meetingId, null, token));
                if (job != null) {
                    finishAi(job, TranscriptAiStatus.FAILED, "Hệ thống đang bận, hãy bấm \"Phân tích lại\"");
                }
            } catch (RuntimeException ex) {
                log.error("[Recording] Không đánh FAILED được AI cuộc họp {}: {}", meetingId, ex.getMessage(), ex);
            }
        }
    }

    // ===================================================================================
    // Bước 1: ghi âm → biên bản
    // ===================================================================================

    /** Thông tin một file đã đọc trong transaction (không giữ entity ra ngoài). */
    record AudioMeta(String speaker, String filePath, String mimeType, long sizeBytes, Instant recordingStartedAt) {
    }

    private record TranscriptionJob(UUID transcriptId, Instant token, UUID meetingId, UUID projectId,
                                    String meetingTitle, UUID organizerId, Instant meetingStartedAt,
                                    List<AudioMeta> audios) {
    }

    /** Một câu Gemini trả về. {@code fileIndex} bắt đầu từ 1 (khớp nhãn "File 1" trong prompt). */
    record Segment(int fileIndex, double startSec, String text) {
    }

    void runTranscription(UUID meetingId) {
        TranscriptionJob job;
        try {
            job = tx(() -> claimTranscriptionJob(meetingId));
        } catch (RuntimeException e) {
            log.error("[Recording] Không nhận được job tạo biên bản cho cuộc họp {}: {}", meetingId, e.getMessage(), e);
            return;
        }
        if (job == null) {
            return; // đã có lần khác nhận, hoặc biên bản đã được nộp tay
        }

        try {
            if (job.audios().isEmpty()) {
                finishTranscription(job, "", TranscriptStatus.NO_DATA, null);
                return;
            }
            long totalBytes = job.audios().stream().mapToLong(AudioMeta::sizeBytes).sum();
            if (totalBytes > GeminiAiClient.MAX_INLINE_AUDIO_BYTES) {
                finishTranscription(job, "", TranscriptStatus.FAILED, "Tổng dung lượng ghi âm "
                        + (totalBytes / (1024 * 1024)) + " MB vượt giới hạn "
                        + (GeminiAiClient.MAX_INLINE_AUDIO_BYTES / (1024 * 1024))
                        + " MB của AI; hãy nhập biên bản tay");
                return;
            }
            if (!geminiAiClient.isConfigured()) {
                finishTranscription(job, "", TranscriptStatus.FAILED,
                        "Chưa cấu hình GEMINI_API_KEY hoặc GROQ_API_KEY nên không chép được ghi âm");
                return;
            }

            Instant base = timelineStart(job.meetingStartedAt(), job.audios());
            List<GeminiAiClient.AudioInput> inputs = new ArrayList<>();
            for (int i = 0; i < job.audios().size(); i++) {
                AudioMeta a = job.audios().get(i);
                inputs.add(new GeminiAiClient.AudioInput(
                        buildFileLabel(i + 1, a.speaker(), offsetSeconds(base, a.recordingStartedAt())),
                        a.mimeType(), storage.read(a.filePath())));
            }

            String raw = geminiAiClient.transcribeAudio(inputs, buildPrompt(inputs.size()));
            if (raw == null) {
                finishTranscription(job, "", TranscriptStatus.FAILED,
                        "AI không chép được ghi âm (lỗi gọi Gemini/Groq), hãy thử \"Phân tích lại\"");
                return;
            }

            List<Segment> segments;
            try {
                segments = parseSegments(raw, inputs.size());
            } catch (IllegalArgumentException e) {
                log.warn("[Recording] Kết quả chép lời của cuộc họp {} không hợp lệ: {}", meetingId, e.getMessage());
                finishTranscription(job, "", TranscriptStatus.FAILED,
                        "Kết quả AI không đọc được (" + e.getMessage() + "), hãy thử \"Phân tích lại\"");
                return;
            }

            String content = formatTranscript(segments, job.audios(), base);
            if (content.isBlank()) {
                finishTranscription(job, "", TranscriptStatus.NO_DATA, null);
                return;
            }
            if (finishTranscription(job, content, TranscriptStatus.COMPLETED, null)) {
                runAi(meetingId, null, null);
            }
        } catch (RuntimeException e) {
            log.error("[Recording] Tạo biên bản cho cuộc họp {} lỗi: {}", meetingId, e.getMessage(), e);
            finishTranscription(job, "", TranscriptStatus.FAILED, "Lỗi khi tạo biên bản: " + safeMessage(e));
        }
    }

    private TranscriptionJob claimTranscriptionJob(UUID meetingId) {
        MeetingTranscript transcript = transcriptRepository.findByMeetingId(meetingId).orElse(null);
        if (transcript == null
                || transcript.getSource() != TranscriptSource.AUDIO
                || transcript.getProcessingStatus() != TranscriptStatus.PROCESSING
                || transcript.getProcessingStartedAt() != null) {
            return null;
        }
        Instant token = newToken();
        if (transcriptRepository.claimTranscription(transcript.getId(), token) == 0) {
            return null;
        }
        Meeting meeting = meetingRepository.findById(meetingId).orElse(null);
        if (meeting == null) {
            return null;
        }
        List<AudioMeta> audios = audioRepository.findByMeetingIdWithUser(meetingId).stream()
                .map(MeetingRecordingProcessor::toMeta)
                .toList();
        return new TranscriptionJob(transcript.getId(), token, meetingId, meeting.getProject().getId(),
                meeting.getTitle(), meeting.getOrganizer().getId(), meeting.getStartedAt(), audios);
    }

    private static AudioMeta toMeta(MeetingAudio a) {
        String name = a.getUser().getFullName();
        return new AudioMeta(name == null || name.isBlank() ? a.getUser().getEmail() : name,
                a.getFilePath(), a.getMimeType(), a.getSizeBytes(), a.getRecordingStartedAt());
    }

    /**
     * Ghi kết quả bước 1 nếu vé còn đúng. COMPLETED: ghi nhật ký, xoá file ghi âm (trừ keep-files);
     * FAILED giữ file để chạy lại. Trả true khi ghi được.
     */
    private boolean finishTranscription(TranscriptionJob job, String content, TranscriptStatus status, String error) {
        boolean done;
        try {
            done = Boolean.TRUE.equals(tx(() -> {
                int updated = transcriptRepository.finishTranscription(job.transcriptId(), job.token(), content, status, error);
                if (updated == 0) {
                    return false;
                }
                if (status == TranscriptStatus.COMPLETED) {
                    activityLogService.log(job.organizerId(), job.projectId(), ActivityAction.MEETING_TRANSCRIPT_SUBMITTED,
                            "MEETING", job.meetingId(), job.meetingTitle(),
                            "Biên bản cuộc họp tạo tự động từ ghi âm: " + job.meetingTitle());
                }
                if (status != TranscriptStatus.FAILED && !properties.isKeepFiles()) {
                    audioRepository.deleteByMeetingId(job.meetingId());
                    AfterCommit.run(() -> storage.deleteMeetingDir(job.meetingId()));
                }
                return true;
            }));
        } catch (RuntimeException e) {
            log.error("[Recording] Không lưu được kết quả biên bản cuộc họp {}: {}", job.meetingId(), e.getMessage(), e);
            return false;
        }
        if (!done) {
            log.info("[Recording] Biên bản cuộc họp {} đã đổi trong lúc xử lý, bỏ kết quả của job", job.meetingId());
            return false;
        }
        if (status == TranscriptStatus.FAILED) {
            log.warn("[Recording] Tạo biên bản cuộc họp {} thất bại: {}", job.meetingId(), error);
            broadcast(job.projectId(), job.meetingId(), "MEETING_TRANSCRIPT_FAILED", status, null, error);
        } else {
            broadcast(job.projectId(), job.meetingId(), "MEETING_TRANSCRIPT_READY", status, null, null);
        }
        return status == TranscriptStatus.COMPLETED;
    }

    /** Hàng đợi đầy: nhận việc rồi đánh FAILED ngay, để người dùng thấy nút "Phân tích lại". */
    private void failUnclaimedTranscription(UUID meetingId, String error) {
        try {
            TranscriptionJob job = tx(() -> claimTranscriptionJob(meetingId));
            if (job != null) {
                finishTranscription(job, "", TranscriptStatus.FAILED, error);
            }
        } catch (RuntimeException e) {
            log.error("[Recording] Không đánh FAILED được cuộc họp {}: {}", meetingId, e.getMessage(), e);
        }
    }

    private Boolean everyJoinedParticipantHasAudio(UUID meetingId) {
        Meeting meeting = meetingRepository.findById(meetingId).orElse(null);
        if (meeting == null || meeting.getStatus() != MeetingStatus.ENDED) {
            return false;
        }
        MeetingTranscript transcript = transcriptRepository.findByMeetingId(meetingId).orElse(null);
        if (transcript == null || transcript.getSource() != TranscriptSource.AUDIO
                || transcript.getProcessingStatus() != TranscriptStatus.PROCESSING
                || transcript.getProcessingStartedAt() != null) {
            return false;
        }
        Set<UUID> joined = new HashSet<>();
        for (MeetingParticipant p : participantRepository.findByMeetingIdWithUser(meetingId)) {
            if (p.getJoinedAt() != null && p.getUser() != null) {
                joined.add(p.getUser().getId());
            }
        }
        return !joined.isEmpty() && new HashSet<>(audioRepository.findDistinctUserIdsByMeetingId(meetingId)).containsAll(joined);
    }

    // ===================================================================================
    // Bước 2: biên bản → gợi ý AI
    // ===================================================================================

    private record AiJob(UUID transcriptId, Instant token, UUID meetingId, UUID projectId, UUID actorId) {
    }

    /**
     * Chạy extractSignalsFromMeeting với một người có quyền thật: người bấm "Phân tích lại" (nếu có),
     * rồi organizer (nếu còn trong dự án), rồi một Trưởng dự án / OWNER; không còn ai thì FAILED.
     */
    void runAi(UUID meetingId, UUID preferredActorId, Instant presetToken) {
        AiJob job;
        try {
            job = tx(() -> presetToken != null
                    ? loadAiJob(meetingId, preferredActorId, presetToken)
                    : claimAiJob(meetingId, preferredActorId));
        } catch (RuntimeException e) {
            log.error("[Recording] Không nhận được job AI cho cuộc họp {}: {}", meetingId, e.getMessage(), e);
            return;
        }
        if (job == null) {
            return;
        }
        if (job.actorId() == null) {
            finishAi(job, TranscriptAiStatus.FAILED, "Không còn người tổ chức hay Trưởng dự án nào để chạy phân tích AI");
            return;
        }
        try {
            // Chạy trong transaction riêng của AiExtractionService; job không mở transaction bao ngoài
            aiExtractionService.extractSignalsFromMeeting(meetingId, job.actorId());
            finishAi(job, TranscriptAiStatus.DONE, null);
        } catch (RuntimeException e) {
            log.warn("[Recording] Phân tích AI cuộc họp {} lỗi: {}", meetingId, e.getMessage());
            finishAi(job, TranscriptAiStatus.FAILED, "Phân tích AI lỗi: " + safeMessage(e));
        }
    }

    private AiJob claimAiJob(UUID meetingId, UUID preferredActorId) {
        MeetingTranscript transcript = transcriptRepository.findByMeetingId(meetingId).orElse(null);
        if (transcript == null || transcript.getProcessingStatus() != TranscriptStatus.COMPLETED
                || transcript.getAiStatus() == TranscriptAiStatus.RUNNING) {
            return null;
        }
        Instant token = newToken();
        if (transcriptRepository.claimAi(transcript.getId(), token) == 0) {
            return null;
        }
        return buildAiJob(transcript, meetingId, preferredActorId, token);
    }

    /** Việc AI đã được nơi gọi nhận sẵn: chỉ chạy khi vé vẫn còn đúng (chưa bị nộp tay chen ngang). */
    private AiJob loadAiJob(UUID meetingId, UUID preferredActorId, Instant token) {
        MeetingTranscript transcript = transcriptRepository.findByMeetingId(meetingId).orElse(null);
        if (transcript == null || transcript.getAiStatus() != TranscriptAiStatus.RUNNING
                || !token.equals(transcript.getProcessingStartedAt())) {
            return null;
        }
        return buildAiJob(transcript, meetingId, preferredActorId, token);
    }

    private AiJob buildAiJob(MeetingTranscript transcript, UUID meetingId, UUID preferredActorId, Instant token) {
        Meeting meeting = meetingRepository.findById(meetingId).orElse(null);
        if (meeting == null) {
            return null;
        }
        Project project = meeting.getProject();
        UUID actor = resolveAiActor(project, preferredActorId, meeting.getOrganizer().getId());
        return new AiJob(transcript.getId(), token, meetingId, project.getId(), actor);
    }

    private UUID resolveAiActor(Project project, UUID preferredActorId, UUID organizerId) {
        if (preferredActorId != null && projectSecurityService.getCurrentUserRole(project, preferredActorId) != null) {
            return preferredActorId;
        }
        if (projectSecurityService.getCurrentUserRole(project, organizerId) != null) {
            return organizerId;
        }
        return projectSecurityService.getManagerUserIds(project).stream()
                .sorted()
                .findFirst()
                .orElse(null);
    }

    private void finishAi(AiJob job, TranscriptAiStatus status, String error) {
        boolean done;
        try {
            done = Boolean.TRUE.equals(tx(() ->
                    transcriptRepository.finishAi(job.transcriptId(), job.token(), status, error) > 0));
        } catch (RuntimeException e) {
            log.error("[Recording] Không lưu được trạng thái AI cuộc họp {}: {}", job.meetingId(), e.getMessage(), e);
            return;
        }
        if (done) {
            broadcast(job.projectId(), job.meetingId(), "MEETING_AI_READY", TranscriptStatus.COMPLETED, status, error);
        }
    }

    // ===================================================================================
    // Prompt, đọc kết quả, ghép biên bản (package-private để test)
    // ===================================================================================

    static String buildPrompt(int fileCount) {
        return "Bạn nhận " + fileCount + " file ghi âm của CÙNG MỘT cuộc họp công việc bằng tiếng Việt. "
                + "Mỗi file là micro của MỘT người; trước mỗi file có một dòng ghi số thứ tự file, tên người nói "
                + "và thời điểm file bắt đầu (tính từ đầu cuộc họp).\n"
                + "Nhiệm vụ: chép lại nguyên văn lời nói (tiếng Việt, giữ thuật ngữ tiếng Anh như khi nói), "
                + "không dịch, không tóm tắt, không thêm nội dung.\n"
                + "Quy tắc:\n"
                + "1. Mỗi file chỉ chép lời của chính người sở hữu micro đó (giọng gần và rõ nhất).\n"
                + "2. Một câu nghe được ở nhiều file trong cùng khoảng thời gian là tiếng vọng qua loa: "
                + "chỉ giữ ở file nghe rõ nhất, bỏ ở các file còn lại.\n"
                + "3. Bỏ đoạn im lặng, tiếng ồn, tiếng nhạc, câu không nghe rõ.\n"
                + "4. Tách thành từng câu hoặc từng ý ngắn, mỗi phần có thời điểm bắt đầu tính bằng giây "
                + "kể từ ĐẦU FILE đó (không phải đầu cuộc họp).\n"
                + "Chỉ trả về một mảng JSON, không kèm giải thích, dạng: "
                + "[{\"fileIndex\": 1, \"startSec\": 12.5, \"text\": \"...\"}]. "
                + "fileIndex là số thứ tự file (bắt đầu từ 1). Không có lời nói nào thì trả [].";
    }

    static String buildFileLabel(int fileIndex, String speaker, long offsetSec) {
        return "File " + fileIndex + ": người nói \"" + speaker + "\", bắt đầu ghi ở phút "
                + formatClock(offsetSec) + " của cuộc họp.";
    }

    /**
     * Đọc JSON Gemini trả về. Chấp nhận mảng ở gốc hoặc nằm trong một trường của object, có thể bọc ```json.
     * Phần tử sai (fileIndex ngoài khoảng, thiếu text) bị bỏ; mảng có phần tử mà không phần tử nào hợp lệ thì lỗi.
     *
     * @throws IllegalArgumentException khi không đọc được JSON
     */
    List<Segment> parseSegments(String raw, int fileCount) {
        String json = raw.trim();
        if (json.startsWith("```")) {
            json = json.replaceFirst("^```[a-zA-Z]*\\s*", "").replaceFirst("\\s*```\\s*$", "");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(json);
        } catch (Exception e) {
            throw new IllegalArgumentException("JSON hỏng");
        }
        JsonNode array = root;
        if (root != null && root.isObject()) {
            array = null;
            for (JsonNode child : root) {
                if (child.isArray()) {
                    array = child;
                    break;
                }
            }
        }
        if (array == null || !array.isArray()) {
            throw new IllegalArgumentException("không phải mảng JSON");
        }
        List<Segment> segments = new ArrayList<>();
        for (JsonNode item : array) {
            int fileIndex = item.path("fileIndex").asInt(-1);
            String text = item.path("text").asText("").replaceAll("\\s+", " ").trim();
            Double start = parseSeconds(item.path("startSec"));
            if (fileIndex < 1 || fileIndex > fileCount || text.isEmpty() || start == null) {
                continue;
            }
            segments.add(new Segment(fileIndex, Math.max(0, start), text));
        }
        if (segments.isEmpty() && !array.isEmpty()) {
            throw new IllegalArgumentException("không có câu nào hợp lệ");
        }
        return segments;
    }

    /** Số giây, hoặc chuỗi "mm:ss" phòng khi Gemini trả sai kiểu. */
    private static Double parseSeconds(JsonNode node) {
        if (node.isNumber()) {
            return node.asDouble();
        }
        String s = node.asText("").trim();
        if (s.matches("\\d+(\\.\\d+)?")) {
            return Double.parseDouble(s);
        }
        if (s.matches("\\d{1,3}:\\d{2}")) {
            String[] p = s.split(":");
            return Integer.parseInt(p[0]) * 60.0 + Integer.parseInt(p[1]);
        }
        return null;
    }

    /**
     * Mốc tuyệt đối = recording_started_at(file) + startSec − mốc bắt đầu (âm thì về 0), sắp tăng dần,
     * bỏ câu trùng (tiếng vọng) ở file khác trong vòng {@value #ECHO_WINDOW_SEC} giây, xuất "[mm:ss] Tên: câu".
     */
    static String formatTranscript(List<Segment> segments, List<AudioMeta> audios, Instant base) {
        record Line(double atSec, int fileIndex, String speaker, String text) {
        }
        List<Line> lines = new ArrayList<>();
        for (Segment s : segments) {
            AudioMeta a = audios.get(s.fileIndex() - 1);
            double fileOffset = Duration.between(base, a.recordingStartedAt()).toMillis() / 1000.0;
            lines.add(new Line(Math.max(0, fileOffset + s.startSec()), s.fileIndex(), sanitizeSpeaker(a.speaker()), s.text()));
        }
        lines.sort(Comparator.comparingDouble(Line::atSec).thenComparingInt(Line::fileIndex));

        Map<String, List<Line>> seen = new HashMap<>();
        StringBuilder sb = new StringBuilder();
        for (Line line : lines) {
            String key = line.text().toLowerCase(Locale.ROOT).replaceAll("[\\p{Punct}\\s]+", " ").trim();
            List<Line> same = seen.computeIfAbsent(key, k -> new ArrayList<>());
            boolean echo = same.stream().anyMatch(o -> o.fileIndex() != line.fileIndex()
                    && Math.abs(o.atSec() - line.atSec()) <= ECHO_WINDOW_SEC);
            if (echo) {
                continue;
            }
            same.add(line);
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            sb.append('[').append(formatClock((long) line.atSec())).append("] ")
                    .append(line.speaker()).append(": ").append(line.text());
        }
        return sb.toString();
    }

    /** Mốc 0 của biên bản: lúc cuộc họp bắt đầu, hoặc file bắt đầu sớm nhất nếu chưa có. */
    static Instant timelineStart(Instant meetingStartedAt, List<AudioMeta> audios) {
        if (meetingStartedAt != null) {
            return meetingStartedAt;
        }
        return audios.stream().map(AudioMeta::recordingStartedAt).min(Comparator.naturalOrder()).orElse(Instant.EPOCH);
    }

    private static long offsetSeconds(Instant base, Instant at) {
        return Math.max(0, Duration.between(base, at).getSeconds());
    }

    /** "mm:ss" (phút có thể quá 59, đúng định dạng parser AI đọc: \d{1,2}:\d{2}). */
    static String formatClock(long totalSec) {
        return String.format("%02d:%02d", totalSec / 60, totalSec % 60);
    }

    /** Tên người nói không được chứa ký tự phá định dạng "[mm:ss] Tên: câu". */
    private static String sanitizeSpeaker(String name) {
        String s = name == null ? "" : name.replaceAll("[\\[\\]:\\r\\n]", " ").replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? "Thành viên" : s;
    }

    // ===================================================================================
    // Tiện ích
    // ===================================================================================

    /** Vé = thời điểm hiện tại cắt tới mili giây (cột TIMESTAMPTZ giữ micro giây, so sánh bằng phải khớp). */
    public static Instant newToken() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private <T> T tx(Supplier<T> work) {
        return transactionTemplate.execute(status -> work.get());
    }

    private static String safeMessage(Throwable e) {
        String m = e.getMessage();
        if (m == null || m.isBlank()) {
            return e.getClass().getSimpleName();
        }
        return m.length() > 300 ? m.substring(0, 300) + "…" : m;
    }

    /** Sự kiện trên /topic/project/{projectId}/meetings (đã ra khỏi transaction nên gửi ngay). */
    private void broadcast(UUID projectId, UUID meetingId, String eventType, TranscriptStatus transcriptStatus,
                           TranscriptAiStatus aiStatus, String error) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventType", eventType);
        event.put("meetingId", meetingId.toString());
        event.put("projectId", projectId.toString());
        if (transcriptStatus != null) {
            event.put("transcriptStatus", transcriptStatus.name());
        }
        if (aiStatus != null) {
            event.put("aiStatus", aiStatus.name());
        }
        if (error != null) {
            event.put("message", error);
        }
        AfterCommit.run(() -> messagingTemplate.convertAndSend("/topic/project/" + projectId + "/meetings", event));
    }
}
