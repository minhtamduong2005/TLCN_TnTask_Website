package com.tntask.modules.ai.extraction.service;

import java.text.Normalizer;

import com.tntask.modules.project.entity.ProjectRole;

import com.tntask.modules.chat.entity.ChatMention;

import com.tntask.modules.auth.entity.User;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tntask.common.exception.AppException;
import com.tntask.modules.ai.client.GeminiAiClient;
import com.tntask.modules.ai.suggestion.dto.AiSuggestionResponse;
import com.tntask.modules.ai.suggestion.dto.ConvertSuggestionRequest;
import com.tntask.modules.ai.suggestion.entity.AiSuggestion;
import com.tntask.modules.ai.suggestion.repository.AiSuggestionRepository;
import com.tntask.modules.ai.trace.entity.AiTraceLink;
import com.tntask.modules.ai.trace.repository.AiTraceLinkRepository;
import com.tntask.modules.chat.entity.ChatMessage;
import com.tntask.modules.chat.repository.ChatMessageRepository;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.task.dto.CreateTaskRequest;
import com.tntask.modules.task.dto.TaskDetailResponse;
import com.tntask.modules.task.service.TaskService;
import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingTranscript;
import com.tntask.modules.meeting.entity.TranscriptStatus;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
@Slf4j
@Service
@RequiredArgsConstructor
public class AiExtractionServiceImpl implements AiExtractionService {
    private final ChatMessageRepository chatMessageRepository;
    private final MeetingRepository meetingRepository;
    private final MeetingTranscriptRepository meetingTranscriptRepository;
    private final AiSuggestionRepository aiSuggestionRepository;
    private final AiTraceLinkRepository aiTraceLinkRepository;
    private final ProjectSecurityService projectSecurityService;
    private final TaskService taskService;
    private final ProjectMemberRepository projectMemberRepository;
    private final GeminiAiClient geminiAiClient;
    private final ObjectMapper objectMapper;
    private final ActivityLogService activityLogService;
    private final com.tntask.modules.notification.service.NotificationService notificationService;
    private final com.tntask.modules.auth.repository.UserRepository userRepository;
    /** Loại gợi ý được chuyển thành task; DECISION và RISK chỉ để ghi nhận (#28). */
    private static final Set<String> CONVERTIBLE_TYPES = Set.of("ACTION_ITEM", "REQUIREMENT", "BLOCKER", "DEPENDENCY");
    @Override
    @Transactional
    public List<AiSuggestionResponse> extractActionItemsFromMessage(UUID messageId, UUID currentUserId) {
        ChatMessage message = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn", HttpStatus.NOT_FOUND));
        Project project = projectSecurityService.getAccessibleProject(message.getProject().getId());
        projectSecurityService.requireProjectMember(project, currentUserId);
        // #8: dự án bị tạm đình chỉ hoặc đã lưu trữ thì không trích xuất gợi ý mới.
        // #62: chỉ kiểm tra nhanh (không khóa) trước khi gọi Gemini; khóa và kiểm tra lại trước khi lưu
        projectSecurityService.precheckWritable(project);
        boolean reviewer = canReview(project, currentUserId);
        // Kiểm tra xem đã có gợi ý nào được tạo từ tin nhắn này chưa
        List<AiSuggestion> existing = aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId);
        if (!existing.isEmpty()) {
            return existing.stream().map(s -> mapToResponse(s, reviewer)).toList();
        }
        // 1. Thử gọi Gemini AI thật trước (#14, FR-AI-01, FR-CHAT-06)
        List<AiSuggestion> extractedSuggestions = tryExtractChatActionItemsWithGemini(message);
        boolean fromGemini = extractedSuggestions != null;
        // 2. Fallback về rule-based nếu Gemini chưa có API key hoặc gặp lỗi mạng
        if (extractedSuggestions == null) {
            log.info("[AI] Gemini không khả dụng, fallback sang rule-based extraction cho tin nhắn {}", messageId);
            String content = message.getContent() != null ? message.getContent() : "";
            extractedSuggestions = parseActionItemsFromText(content, message);
            if (extractedSuggestions.isEmpty() && content.isBlank()
                    && message.getAttachments() != null && !message.getAttachments().isEmpty()) {
                String firstFileName = message.getAttachments().get(0).getFileName();
                String attAssignee = message.getSender() != null ? formatMemberWithEmail(message.getSender()) : null;
                extractedSuggestions.add(AiSuggestion.builder()
                        .chatMessageId(messageId)
                        .type("ACTION_ITEM")
                        .title("Kiểm tra tệp đính kèm: " + firstFileName)
                        .description("Xem xét và xử lý tệp đính kèm \"" + firstFileName + "\" được gửi bởi " + (message.getSender() != null ? message.getSender().getFullName() : "thành viên"))
                        .source("CHAT")
                        .sourceReference(firstFileName)
                        .status("PENDING")
                        .suggestedAssignee(attAssignee)
                        .suggestedPriority("MEDIUM")
                        .suggestedDeadline(LocalDate.now().plusDays(3))
                        .build());
            }
        }
        // Lớp bảo vệ (Guardrail): Chặn đứng 100% các task rác không liên quan đến công việc dự án
        List<AiSuggestion> workRelatedSuggestions = extractedSuggestions.stream()
                // Xét từng gợi ý theo nội dung của chính nó, không theo cả tin nhắn: một dòng tán gẫu không được làm mất các việc khác.
                // Mô tả rule-based chứa nguyên tin nhắn nên chỉ xét tiêu đề (là dòng gốc); mô tả Gemini là của riêng gợi ý.
                .filter(s -> isWorkRelatedActionItem(s.getTitle(), fromGemini ? s.getDescription() : null, null))
                .toList();

        // #62: tạm khóa/lưu trữ có thể đã commit trong lúc chờ AI
        projectSecurityService.requireWritable(project);
        List<AiSuggestion> saved = workRelatedSuggestions.isEmpty()
                ? List.of()
                : aiSuggestionRepository.saveAll(workRelatedSuggestions);
        notifyManagersPending(project, currentUserId, saved.size(), "CHAT_MESSAGE", messageId, "tin nhắn chat");
        return saved.stream().map(s -> mapToResponse(s, reviewer)).toList();
    }
    @Override
    @Transactional(readOnly = true)
    public List<AiSuggestionResponse> getSuggestionsForMessage(UUID messageId, UUID currentUserId) {
        ChatMessage message = chatMessageRepository.findById(messageId)
                .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn", HttpStatus.NOT_FOUND));
        Project project = projectSecurityService.getAccessibleProject(message.getProject().getId());
        projectSecurityService.requireProjectMember(project, currentUserId);
        boolean reviewer = canReview(project, currentUserId);
        return aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId)
                .stream()
                .map(s -> mapToResponse(s, reviewer))
                .toList();
    }
    @Override
    @Transactional
    public TaskDetailResponse convertSuggestionToTask(UUID suggestionId, UUID currentUserId) {
        return convertSuggestionToTask(suggestionId, currentUserId, null);
    }

    @Override
    @Transactional
    public TaskDetailResponse convertSuggestionToTask(UUID suggestionId, UUID currentUserId, ConvertSuggestionRequest request) {
        AiSuggestion suggestion = aiSuggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new AppException("Không tìm thấy gợi ý AI", HttpStatus.NOT_FOUND));
        // BR-AI-05: gợi ý đã xử lý (ACCEPTED/EDITED/REJECTED) không quay lại được (#28)
        if (!"PENDING".equalsIgnoreCase(suggestion.getStatus())) {
            throw new AppException("Chỉ có thể chuyển đổi gợi ý đang chờ duyệt", HttpStatus.BAD_REQUEST);
        }
        ChatMessage message = null;
        MeetingTranscript transcript = null;
        Project project;
        String sourceType;
        String sourceLabel;

        if (suggestion.getChatMessageId() != null) {
            message = chatMessageRepository.findById(suggestion.getChatMessageId())
                    .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn gốc của gợi ý", HttpStatus.NOT_FOUND));
            project = projectSecurityService.getAccessibleProject(message.getProject().getId());
            sourceType = "CHAT";
            sourceLabel = "kênh trao đổi chat";
        } else if (suggestion.getMeetingTranscriptId() != null) {
            transcript = meetingTranscriptRepository.findById(suggestion.getMeetingTranscriptId())
                    .orElseThrow(() -> new AppException("Không tìm thấy biên bản cuộc họp gốc của gợi ý", HttpStatus.NOT_FOUND));
            project = projectSecurityService.getAccessibleProject(transcript.getMeeting().getProject().getId());
            sourceType = "MEETING";
            sourceLabel = "cuộc họp trực tuyến: " + transcript.getMeeting().getTitle();
        } else {
            throw new AppException("Gợi ý AI không có nguồn hợp lệ", HttpStatus.BAD_REQUEST);
        }
        // BR-AI-02: quyền duyệt dùng chung cho convert và reject
        requireReviewPermission(project, currentUserId);
        // #8: chặn trước khi tạo task / đổi trạng thái gợi ý
        projectSecurityService.requireWritable(project);
        // DECISION / RISK chỉ để ghi nhận (#28)
        if (suggestion.getType() == null || !CONVERTIBLE_TYPES.contains(suggestion.getType())) {
            throw new AppException("Gợi ý loại " + suggestion.getType() + " chỉ để ghi nhận, không chuyển thành công việc", HttpStatus.BAD_REQUEST);
        }
        // Chống hai yêu cầu chuyển đổi đồng thời: chỉ một yêu cầu đổi được PENDING -> ACCEPTED (#28)
        if (aiSuggestionRepository.markAcceptedIfPending(suggestion.getId()) == 0) {
            throw new AppException("Gợi ý này vừa được người khác xử lý", HttpStatus.CONFLICT);
        }

        // Quyết định các trường giá trị (áp dụng chỉnh sửa nếu có - FR-AI-18)
        String finalTitle = (request != null && request.title() != null && !request.title().isBlank())
                ? request.title().trim()
                : suggestion.getTitle();

        String finalDesc = (request != null && request.description() != null)
                ? request.description()
                : suggestion.getDescription();

        String finalPriority = (request != null && request.priority() != null && !request.priority().isBlank())
                ? request.priority().trim().toUpperCase()
                : suggestion.getSuggestedPriority() != null ? suggestion.getSuggestedPriority() : "MEDIUM";

        LocalDate finalDeadline = request != null && request.deadline() != null
                ? request.deadline()
                : suggestion.getSuggestedDeadline();

        // Tạo công việc mới trong Project
        CreateTaskRequest createRequest = CreateTaskRequest.builder()
                .title(finalTitle)
                .description(finalDesc + "\n\n*(Nguồn: Trích xuất tự động bởi AI từ " + sourceLabel + " | Tham chiếu: " + suggestion.getSourceReference() + ")*")
                .priority(finalPriority)
                .deadline(finalDeadline)
                .label("AI-Extracted")
                .build();

        // Người nhận việc: nếu request có assigneeId thì dùng, nếu không thì tự động nhận diện
        if (request != null && request.assigneeId() != null) {
            createRequest.setAssigneeIds(List.of(request.assigneeId()));
        } else {
            try {
                UUID matchedUserId = resolveAssigneeUserId(suggestion, project, currentUserId, message, transcript);
                createRequest.setAssigneeIds(List.of(matchedUserId));
            } catch (Exception e) {
                log.warn("[AI Convert] Lỗi khi map assignee: {}", e.getMessage());
                createRequest.setAssigneeIds(List.of(currentUserId));
            }
        }
        TaskDetailResponse createdTask = taskService.createTask(project.getId(), currentUserId, createRequest);
        // Cập nhật trạng thái và nội dung AiSuggestion phản ánh bản duyệt cuối cùng
        suggestion.setTitle(finalTitle);
        suggestion.setDescription(finalDesc);
        suggestion.setSuggestedPriority(finalPriority);
        suggestion.setSuggestedDeadline(finalDeadline);
        suggestion.setStatus("ACCEPTED");
        suggestion.setRelatedTaskId(createdTask.getId());
        aiSuggestionRepository.save(suggestion);
        // Ghi vết vào bảng ai_trace_link (BR-AI-06)
        AiTraceLink traceLink = AiTraceLink.builder()
                .aiSuggestionId(suggestion.getId())
                .taskId(createdTask.getId())
                .sourceType(sourceType)
                .sourceReference(suggestion.getSourceReference())
                .build();
        aiTraceLinkRepository.save(traceLink);

        activityLogService.log(
                currentUserId,
                project.getId(),
                ActivityAction.AI_PROPOSAL_CONFIRMED,
                "AI_SUGGESTION",
                // #44: resourceId = task mới, để lịch sử task thấy nguồn gốc AI
                createdTask.getId(),
                createdTask.getTitle(),
                "Phê duyệt đề xuất AI " + suggestion.getId() + " và tạo công việc: " + createdTask.getTitle()
        );

        log.info("Đã chuyển đổi thành công AiSuggestion {} ({}) thành Task {} cho project {}", suggestion.getId(), sourceType, createdTask.getId(), project.getId());
        return createdTask;
    }
    @Override
    @Transactional
    public List<AiSuggestionResponse> extractSignalsFromMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));
        Project meetingProject = projectSecurityService.getAccessibleProject(meeting.getProject().getId());
        projectSecurityService.requireProjectMember(meetingProject, currentUserId);
        // #8: dự án bị tạm đình chỉ hoặc đã lưu trữ thì không trích xuất gợi ý mới
        // #62: chỉ kiểm tra nhanh (không khóa) trước khi gọi Gemini; khóa và kiểm tra lại trước khi lưu
        projectSecurityService.precheckWritable(meetingProject);
        boolean reviewer = canReview(meetingProject, currentUserId);
        MeetingTranscript transcript = meetingTranscriptRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new AppException("Cuộc họp chưa có biên bản thoại (Transcript) để phân tích", HttpStatus.BAD_REQUEST));
        String content = transcript.getContent();
        if (content == null || content.trim().isEmpty()) {
            throw new AppException("Biên bản cuộc họp trống, không thể trích xuất tín hiệu", HttpStatus.BAD_REQUEST);
        }
        // BR-MEET-03: Meeting Intelligence chỉ phân tích khi Transcript ở trạng thái COMPLETED
        if (transcript.getProcessingStatus() != TranscriptStatus.COMPLETED) {
            throw new AppException(
                    "Biên bản cuộc họp chưa hoàn thành xử lý (trạng thái hiện tại: " + transcript.getProcessingStatus()
                    + "). Hãy đảm bảo transcript đã được nộp và có trạng thái COMPLETED trước khi kích hoạt AI phân tích.",
                    HttpStatus.BAD_REQUEST
            );
        }
        // 1. Thử gọi Gemini AI thật trước (#14, FR-AI-06 -> FR-AI-09).
        // Chưa đụng tới gợi ý cũ trong lúc chờ AI, để không giữ khóa hàng làm treo convert/reject.
        List<AiSuggestion> extractedSignals = tryExtractWithGemini(content, transcript, meeting);

        // 2. Fallback về rule-based nếu Gemini chưa có API key hoặc gặp sự cố
        if (extractedSignals == null) {
            log.info("[AI] Gemini không khả dụng, fallback sang rule-based extraction cho cuộc họp {}", meetingId);
            extractedSignals = parseSignalsFromMeetingTranscript(content, transcript);
        }

        // #62: tạm khóa/lưu trữ có thể đã commit trong lúc chờ AI; khóa project trước khi đụng gợi ý (cùng thứ tự với convert)
        projectSecurityService.requireWritable(meetingProject);
        // Hai lần trích xuất đồng thời cho cùng biên bản chạy lần lượt từ đây: lần sau thấy và thay gợi ý PENDING của lần trước
        meetingTranscriptRepository.lockById(transcript.getId());

        // #78: khóa của gợi ý còn chờ lần trước, để chỉ báo cho PM gợi ý thật sự mới
        Set<String> previousPendingKeys = aiSuggestionRepository.findPendingKeysByMeetingTranscriptId(transcript.getId())
                .stream()
                .map(k -> suggestionKey(k.getType(), k.getTitle()))
                .collect(java.util.stream.Collectors.toSet());
        // BR-AI-05 / FR-AI-19 (#28): giữ gợi ý đã xử lý (ACCEPTED/EDITED/REJECTED), chỉ xóa gợi ý còn chờ rồi trích xuất lại.
        // #68: DELETE có điều kiện trên DB, rồi mới đọc phần còn lại, để gợi ý vừa được chấp nhận không bị xóa và vẫn chặn trùng
        aiSuggestionRepository.deletePendingByMeetingTranscriptId(transcript.getId());
        List<AiSuggestion> processed = aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(transcript.getId())
                .stream()
                .filter(s -> !"PENDING".equalsIgnoreCase(s.getStatus()))
                .toList();
        Set<String> processedKeys = processed.stream()
                .map(this::suggestionKey)
                .collect(java.util.stream.Collectors.toSet());

        // 3. Lớp bảo vệ Guardrail 2 lớp: lọc bỏ triệt để các câu tán gẫu, rủ rê ăn uống, ngoài lề
        // Gợi ý trùng (type, title) với gợi ý đã xử lý thì bỏ, để gợi ý đã từ chối không quay lại hàng chờ
        List<AiSuggestion> workRelatedSignals = extractedSignals.stream()
                .filter(s -> isWorkRelatedActionItem(s.getTitle(), s.getDescription(), s.getSourceReference()))
                .filter(s -> !processedKeys.contains(suggestionKey(s)))
                .toList();

        List<AiSuggestion> saved = List.of();
        if (workRelatedSignals.isEmpty()) {
            log.info("[AI Meeting] Không tìm thấy tín hiệu công việc mới nào trong biên bản cuộc họp {}", meetingId);
        } else {
            saved = aiSuggestionRepository.saveAll(workRelatedSignals);
        }
        // #78: trích xuất lại ra đúng các gợi ý cũ thì không gửi thêm thông báo
        int newCount = (int) saved.stream()
                .filter(s -> !previousPendingKeys.contains(suggestionKey(s)))
                .count();
        notifyManagersPending(meeting.getProject(), currentUserId, newCount, "MEETING", meetingId,
                "cuộc họp \"" + meeting.getTitle() + "\"");
        // Gợi ý mới trước, rồi các gợi ý đã xử lý (đã sắp mới nhất trước)
        List<AiSuggestion> all = new ArrayList<>(saved);
        all.addAll(processed);
        return all.stream().map(s -> mapToResponse(s, reviewer)).toList();
    }
    @Override
    @Transactional(readOnly = true)
    public List<AiSuggestionResponse> getSuggestionsForMeeting(UUID meetingId, UUID currentUserId) {
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));
        Project project = projectSecurityService.getAccessibleProject(meeting.getProject().getId());
        projectSecurityService.requireProjectMember(project, currentUserId);
        boolean reviewer = canReview(project, currentUserId);
        MeetingTranscript transcript = meetingTranscriptRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new AppException("Cuộc họp chưa có biên bản thoại", HttpStatus.NOT_FOUND));
        return aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(transcript.getId())
                .stream()
                .map(s -> mapToResponse(s, reviewer))
                .toList();
    }
    private List<AiSuggestion> parseSignalsFromMeetingTranscript(String text, MeetingTranscript transcript) {
        List<AiSuggestion> list = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return list;
        }
        String[] lines = text.split("\n");
        Pattern timePattern = Pattern.compile("\\[?(\\d{1,2}:\\d{2}(?:\\s*-\\s*\\d{1,2}:\\d{2})?)\\]?");
        Pattern speakerPattern = Pattern.compile("(?:\\]|^)\\s*([A-Za-zÀ-ỹ0-9_\\s]{2,25}):\\s*(.+)");
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.length() < 10) {
                continue;
            }
            String timestamp = "[00:00]";
            Matcher timeMatcher = timePattern.matcher(line);
            if (timeMatcher.find()) {
                timestamp = "[" + timeMatcher.group(1).trim() + "]";
            }
            String speaker = null;
            String speechContent = line;
            Matcher speakerMatcher = speakerPattern.matcher(line);
            if (speakerMatcher.find()) {
                speaker = speakerMatcher.group(1).trim();
                speechContent = speakerMatcher.group(2).trim();
            }
            String lower = speechContent.toLowerCase();
            String type = null;
            String title = null;
            if (lower.matches(".*(chốt|thống nhất|quyết định|đồng ý|chọn phương án|thông qua|agree|decision).*")) {
                type = "DECISION";
                title = "Quyết định: " + generateTitle(speechContent);
            } else if (lower.matches(".*(lỗi|bug|block|nghẽn|vướng|kẹt|stuck|không chạy được|fail|sự cố).*")) {
                type = "BLOCKER";
                title = "Điểm nghẽn: " + generateTitle(speechContent);
            } else if (lower.matches(".*(rủi ro|nguy cơ|cảnh báo|chậm tiến độ|overload|hết quota|risk|coi chừng).*")) {
                type = "RISK";
                title = "Cảnh báo rủi ro: " + generateTitle(speechContent);
            } else if (lower.matches(".*(phụ thuộc|cần có|chờ|sau khi xong|depend|prerequisite|trước khi làm).*")) {
                type = "DEPENDENCY";
                title = "Phụ thuộc: " + generateTitle(speechContent);
            } else if (lower.matches(".*(yêu cầu|khách hàng muốn|bổ sung tính năng|cần thêm tính năng|requirement|feature).*")) {
                type = "REQUIREMENT";
                title = "Yêu cầu mới: " + generateTitle(speechContent);
            } else if (lower.matches(".*(cần|hãy|nhờ|phải|làm|fix|sửa|implement|tạo|update|viết|kiểm tra|review|test|sẽ làm).*")) {
                type = "ACTION_ITEM";
                title = "Việc cần làm: " + generateTitle(speechContent);
            }
            if (type != null) {
                if (!isWorkRelatedActionItem(title, speechContent, speechContent)) {
                    log.info("[AI Meeting Guardrail] Rule-based bỏ qua tín hiệu ngoài lề: '{}'", title);
                    continue;
                }
                AiSuggestion suggestion = AiSuggestion.builder()
                        .meetingTranscriptId(transcript.getId())
                        .type(type)
                        .title(title)
                        .description("Tín hiệu trích xuất từ cuộc họp tại mốc thời gian " + timestamp + (speaker != null ? " (" + speaker + ")" : "") + ":\n\"" + speechContent + "\"")
                        .source("MEETING")
                        .sourceReference(timestamp + (speaker != null ? " " + speaker + ": " : " ") + generateTitle(speechContent))
                        .suggestedAssignee(disambiguateMeetingAssignee(speaker, transcript))
                        .status("PENDING")
                        .suggestedPriority(detectPriority(speechContent))
                        .suggestedDeadline(detectDeadlineToDate(speechContent))
                        .build();
                list.add(suggestion);
            }
        }
        return list;
    }
    private LocalDate detectDeadlineToDate(String text) {
        String lower = text.toLowerCase();
        if (lower.contains("hôm nay") || lower.contains("today")) {
            return LocalDate.now();
        }
        if (lower.contains("ngày mai") || lower.contains("tomorrow")) {
            return LocalDate.now().plusDays(1);
        }
        if (lower.contains("tuần sau") || lower.contains("next week")) {
            return LocalDate.now().plusWeeks(1);
        }
        if (lower.contains("thứ sáu") || lower.contains("friday")) {
            return LocalDate.now().plusDays(4);
        }
        return LocalDate.now().plusDays(3);
    }
    @Override
    @Transactional
    public AiSuggestionResponse rejectSuggestion(UUID suggestionId, UUID currentUserId) {
        AiSuggestion suggestion = aiSuggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new AppException("Không tìm thấy gợi ý AI", HttpStatus.NOT_FOUND));

        // BR-AI-05: chỉ từ chối gợi ý còn chờ duyệt (#26)
        if (!"PENDING".equalsIgnoreCase(suggestion.getStatus())) {
            throw new AppException("Chỉ có thể từ chối gợi ý đang chờ duyệt", HttpStatus.BAD_REQUEST);
        }

        // BR-AI-02: cùng quyền với chuyển đổi thành task (#26)
        Project project = resolveSourceProject(suggestion);
        requireReviewPermission(project, currentUserId);
        projectSecurityService.requireWritable(project);
        // Chống từ chối đè lên một lần chuyển đổi đồng thời (#28): chỉ một yêu cầu đổi được trạng thái PENDING
        if (aiSuggestionRepository.markRejectedIfPending(suggestion.getId()) == 0) {
            throw new AppException("Gợi ý này vừa được người khác xử lý", HttpStatus.CONFLICT);
        }
        suggestion.setStatus("REJECTED");
        AiSuggestion saved = aiSuggestionRepository.save(suggestion);
        // #44
        activityLogService.log(
                currentUserId,
                project.getId(),
                ActivityAction.AI_PROPOSAL_REJECTED,
                "AI_SUGGESTION",
                saved.getId(),
                saved.getTitle(),
                "Từ chối đề xuất AI: " + saved.getTitle()
        );
        return mapToResponse(saved, true);
    }

    @Override
    @Transactional
    public AiSuggestionResponse restoreSuggestion(UUID suggestionId, UUID currentUserId) {
        AiSuggestion suggestion = aiSuggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new AppException("Không tìm thấy gợi ý AI", HttpStatus.NOT_FOUND));

        if (!"REJECTED".equalsIgnoreCase(suggestion.getStatus())) {
            throw new AppException("Chỉ có thể khôi phục các gợi ý đã bị bỏ qua (từ chối)", HttpStatus.BAD_REQUEST);
        }

        Project project = resolveSourceProject(suggestion);
        requireReviewPermission(project, currentUserId);
        projectSecurityService.requireWritable(project);

        suggestion.setStatus("PENDING");
        AiSuggestion saved = aiSuggestionRepository.save(suggestion);

        activityLogService.log(
                currentUserId,
                project.getId(),
                ActivityAction.AI_PROPOSAL_CONFIRMED,
                "AI_SUGGESTION",
                saved.getId(),
                saved.getTitle(),
                "Khôi phục đề xuất AI: " + saved.getTitle()
        );

        log.info("[AI] Đã khôi phục thành công đề xuất {} về trạng thái PENDING", saved.getId());
        return mapToResponse(saved, true);
    }

    /**
     * Tìm project nguồn của gợi ý: tin nhắn chat -> project của tin nhắn; biên bản họp -> project của cuộc họp. Project hoặc workspace đã xóa -> 404.
     */
    private Project resolveSourceProject(AiSuggestion s) {
        if (s.getChatMessageId() != null) {
            return projectSecurityService.getAccessibleProject(chatMessageRepository.findById(s.getChatMessageId())
                    .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn gốc của gợi ý", HttpStatus.NOT_FOUND))
                    .getProject().getId());
        }
        if (s.getMeetingTranscriptId() != null) {
            return projectSecurityService.getAccessibleProject(meetingTranscriptRepository.findById(s.getMeetingTranscriptId())
                    .orElseThrow(() -> new AppException("Không tìm thấy biên bản cuộc họp gốc của gợi ý", HttpStatus.NOT_FOUND))
                    .getMeeting().getProject().getId());
        }
        throw new AppException("Gợi ý AI không có nguồn hợp lệ", HttpStatus.BAD_REQUEST);
    }

    /**
     * BR-AI-02: quyền xác nhận/từ chối đề xuất AI là độc quyền của Project Manager (Workspace Owner được coi là PM),
     * cho mọi nguồn (chat và cuộc họp). Convert và reject cùng gọi hàm này (#27).
     */
    private void requireReviewPermission(Project project, UUID userId) {
        projectSecurityService.requireProjectManager(project, userId);
    }
    /** Người dùng có được duyệt gợi ý của project không (trả cho frontend qua canReview). */
    private boolean canReview(Project project, UUID userId) {
        return projectSecurityService.getCurrentUserRole(project, userId) == ProjectRole.PROJECT_MANAGER;
    }
    private List<AiSuggestion> parseActionItemsFromText(String text, ChatMessage message) {
        List<AiSuggestion> list = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return list;
        }
        String[] lines = text.split("\n");
        Pattern actionPattern = Pattern.compile("(?i)(cần|hãy|nhờ|phải|làm|fix|sửa|implement|tạo|update|viết|kiểm tra|review|test|code|lập trình|phát triển|xây dựng|thiết " +
                "kế|cấu hình|setup|cài đặt|triển khai|deploy|tích hợp|integrate|tối ưu|optimize|refactor|xử lý|handle|bổ sung|thêm|add|hoàn thiện|hoàn thành|nghiên " +
                        "cứu|chức năng|module|task|nhiệm vụ)\\s+([^.!?\\n]+)");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.endsWith(":") || trimmed.endsWith("：")) {
                continue; // Bỏ qua câu dẫn mở đầu (ví dụ: "ta cần làm các mục sau:")
            }
            if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.matches("^\\d+\\..*")) {
                // Bullet item -> chắc chắn là 1 action item
                String itemText = trimmed.replaceFirst("^[-*\\d.]+\\s*", "");
                if (itemText.length() > 5) {
                    list.add(buildSuggestion(itemText, message));
                }
            } else {
                Matcher matcher = actionPattern.matcher(trimmed);
                if (matcher.find()) {
                    String actionPart = matcher.group(0);
                    if (actionPart.length() > 6) {
                        list.add(buildSuggestion(actionPart, message));
                    }
                }
            }
        }
        return list;
    }

    private LocalDate parseDeadlineToDate(String text, LocalDate baseDate) {
        if (text == null) {
            return baseDate.plusDays(3);
        }
        String lower = text.toLowerCase();
        if (lower.contains("hôm nay")) {
            return baseDate;
        }
        if (lower.contains("ngày mai")) {
            return baseDate.plusDays(1);
        }
        if (lower.contains("ngày kia") || lower.contains("mốt")) {
            return baseDate.plusDays(2);
        }
        if (lower.contains("tuần sau")) {
            return baseDate.plusWeeks(1);
        }
        if (lower.contains("thứ hai") || lower.contains("thứ 2")) {
            return nextDayOfWeek(baseDate, java.time.DayOfWeek.MONDAY);
        }
        if (lower.contains("thứ ba") || lower.contains("thứ 3")) {
            return nextDayOfWeek(baseDate, java.time.DayOfWeek.TUESDAY);
        }
        if (lower.contains("thứ tư") || lower.contains("thứ 4")) {
            return nextDayOfWeek(baseDate, java.time.DayOfWeek.WEDNESDAY);
        }
        if (lower.contains("thứ năm") || lower.contains("thứ 5")) {
            return nextDayOfWeek(baseDate, java.time.DayOfWeek.THURSDAY);
        }
        if (lower.contains("thứ sáu") || lower.contains("thứ 6")) {
            return nextDayOfWeek(baseDate, java.time.DayOfWeek.FRIDAY);
        }
        if (lower.contains("thứ bảy") || lower.contains("thứ 7")) {
            return nextDayOfWeek(baseDate, java.time.DayOfWeek.SATURDAY);
        }
        if (lower.contains("chủ nhật") || lower.contains("cn")) {
            return nextDayOfWeek(baseDate, java.time.DayOfWeek.SUNDAY);
        }
        return baseDate.plusDays(3);
    }

    private LocalDate nextDayOfWeek(LocalDate date, java.time.DayOfWeek targetDay) {
        int daysUntil = targetDay.getValue() - date.getDayOfWeek().getValue();
        if (daysUntil <= 0) {
            daysUntil += 7;
        }
        return date.plusDays(daysUntil);
    }

    private AiSuggestion buildSuggestion(String rawAction, ChatMessage message) {
        String title = Character.toUpperCase(rawAction.charAt(0)) + rawAction.substring(1);
        if (title.length() > 120) {
            title = title.substring(0, 117) + "...";
        }
                String fallbackAssignee = message.getSender() != null ? formatMemberWithEmail(message.getSender()) : null;
        if (message.getMentions() != null && !message.getMentions().isEmpty() && message.getMentions().get(0).getUser() != null) {
            fallbackAssignee = formatMemberWithEmail(message.getMentions().get(0).getUser());
        }
        LocalDate deadline = parseDeadlineToDate(rawAction, LocalDate.now());

        return AiSuggestion.builder()
                .chatMessageId(message.getId())
                .type("ACTION_ITEM")
                .title(title)
                .description("Action Item được trích xuất từ tin nhắn: \"" + message.getContent() + "\"")
                .source("CHAT")
                .sourceReference(message.getContent().substring(0, Math.min(message.getContent().length(), 400)))
                .status("PENDING")
                .suggestedAssignee(fallbackAssignee)
                .suggestedPriority(detectPriority(rawAction))
                .suggestedDeadline(deadline)
                .build();
    }
    private String generateTitle(String content) {
        String cleaned = content.replaceAll("[\\n\\r]+", " ").trim();
        if (cleaned.length() <= 80) {
            return cleaned;
        }
        return cleaned.substring(0, 77) + "...";
    }
    private String detectPriority(String text) {
        String lower = text.toLowerCase();
        if (lower.contains("gấp") || lower.contains("urgent") || lower.contains("khẩn cấp") || lower.contains("asap")) {
            return "URGENT";
        }
        if (lower.contains("quan trọng") || lower.contains("high") || lower.contains("ngay")) {
            return "HIGH";
        }
        if (lower.contains("khi nào rảnh") || lower.contains("low") || lower.contains("không vội")) {
            return "LOW";
        }
        return "MEDIUM";
    }
    private AiSuggestionResponse mapToResponse(AiSuggestion s, boolean canReview) {
        return AiSuggestionResponse.builder()
                .id(s.getId())
                .relatedTaskId(s.getRelatedTaskId())
                .chatMessageId(s.getChatMessageId())
                .meetingTranscriptId(s.getMeetingTranscriptId())
                .type(s.getType())
                .title(s.getTitle())
                .description(s.getDescription())
                .source(s.getSource())
                .sourceReference(s.getSourceReference())
                .status(s.getStatus())
                .suggestedAssignee(s.getSuggestedAssignee())
                .suggestedPriority(s.getSuggestedPriority())
                .suggestedDeadline(s.getSuggestedDeadline())
                .createdAt(s.getCreatedAt())
                .canReview(canReview)
                .build();
    }
    /**
     * #14: Goi Gemini AI de trich xuat 6 nhom tin hieu tu transcript cuoc hop.
     * Tra ve null neu Gemini khong kha dung (API key chua cau hinh hoac loi mang).
     * Tra ve list (co the rong) neu Gemini da xu ly thanh cong.
     *
     * FR-AI-08: Chunking transcript dai truoc khi gui de phu hop context window.
     * FR-AI-09: Trich xuat 6 nhom: REQUIREMENT, DECISION, ACTION_ITEM, BLOCKER, DEPENDENCY, RISK.
     */
    private List<AiSuggestion> tryExtractWithGemini(String transcriptContent,
                                                    MeetingTranscript transcript,
                                                    Meeting meeting) {
        // FR-AI-08: Chunk transcript neu qua dai (gioi han ~12000 ky tu / chunk ~ 3000 token)
        final int CHUNK_SIZE = 12_000;
        List<String> chunks = new ArrayList<>();
        if (transcriptContent.length() <= CHUNK_SIZE) {
            chunks.add(transcriptContent);
        } else {
            for (int i = 0; i < transcriptContent.length(); i += CHUNK_SIZE) {
                chunks.add(transcriptContent.substring(i, Math.min(i + CHUNK_SIZE, transcriptContent.length())));
            }
        }
        List<AiSuggestion> allSignals = new ArrayList<>();
        boolean geminiUsed = false;
        for (String chunk : chunks) {
            String prompt = buildMeetingExtractionPrompt(chunk, meeting);
            String rawResponse = geminiAiClient.generate(prompt);
            if (rawResponse == null) {
                return null; // Gemini khong kha dung, bao caller fallback
            }
            geminiUsed = true;
            List<AiSuggestion> chunkSignals = parseGeminiMeetingSignals(rawResponse, transcript);
            allSignals.addAll(chunkSignals);
        }
        if (geminiUsed) {
            log.info("[AI] Gemini da trich xuat {} tin hieu tu {} chunk(s) cua cuoc hop '{}'",
                    allSignals.size(), chunks.size(), meeting.getTitle());
        }
        return allSignals;
    }
    /**
     * Xay dung prompt gui Gemini de trich xuat tin hieu nghiep vu tu bien ban cuoc hop.
     * Yeu cau Gemini tra ve JSON array theo Unified Extraction Schema (FR-AI-09).
     */
    private String buildMeetingExtractionPrompt(String transcriptChunk, Meeting meeting) {
        String memberNames = "";
        try {
            if (meeting.getProject() != null) {
                List<ProjectMember> members = projectMemberRepository.findByProjectIdAndStatusWithUser(
                        meeting.getProject().getId(), ProjectMemberStatus.ACTIVE
                );
                memberNames = members.stream()
                        .filter(m -> m.getUser() != null && m.getUser().getFullName() != null)
                        .map(m -> m.getUser().getFullName() + " (" + m.getUser().getEmail() + ")" + (m.getRole() == ProjectRole.PROJECT_MANAGER ? " [PM]" : ""))
                        .collect(java.util.stream.Collectors.joining(", "));
            }
        } catch (Exception ignored) {}

        String projectContext = meeting.getProject() != null ? "Dự án: \"" + meeting.getProject().getName() + "\"\n" : "";
        String membersContext = !memberNames.isBlank() ? "Danh sách thành viên dự án: [" + memberNames + "]\n" : "";

        return """
Ban la AI Tro ly Du an phan tich cuoc hop chuyen nghiep trong he thong TNTASK.
Nhiem vu cua ban la doc bien ban cuoc hop va trich xuat chinh xac cac tin hieu cong viec thuc te theo Unified Extraction Schema.

%sCuoc hop: "%s"
Ngay phan tich (Hom nay): %s
%s
BIEN BAN THOAI CUOC HOP:
%s

QUY TAC 6 NHOM TIN HIEU CHUAN:
- ACTION_ITEM: Dau viec, nhiem vu can thuc hien cu the (co nguoi nhan hoac thoi han ro rang).
- DECISION: Quyet dinh da thong nhat ve kien truc, cong nghe, pham vi hoac quy trinh.
- REQUIREMENT: Yeu cau tinh nang moi hoac thay doi nghiep vu tu khach hang/PM.
- BLOCKER: Su co, loi nghiem trong hoac vuong mac ky thuat dang can tro tien do.
- DEPENDENCY: Su phu thuoc giua cac module, API, database hoac cong viec can xong truoc.
- RISK: Canh bao nguy co ve tai nguyen, cham tien do, he thong qua tai hoac chi phi.

LUU Y NGHIEP VU QUAN TRONG:
1. CHỈ trích xuất các thông tin THỰC SỰ liên quan đến công việc, phát triển phần mềm và quản lý dự án.
2. TUYỆT ĐỐI BỎ QUA các câu chào hỏi xã giao, rủ rê ăn uống, cà phê, hẹn hò, chuyện phiếm hoặc tán gẫu đời sống.
3. Nếu không có bất kỳ công việc, quyết định hay vấn đề nào liên quan đến dự án, hãy trả về mảng rỗng: []
4. Voi suggestedAssignee: Hay xac dinh ro nguoi nhan viec hoac nguoi noi phu trach:
   - BAT BUOC ghi ro Ho Ten kem Email theo dinh dang: "Ho Ten (email)" (vi du: 'Duong Minh Tam (duongminhtam199@gmail.com)' hoac 'Duong Minh Tam \
(23110311@student.hcmute.edu.vn)') de phan biet chinh xac giua cac thanh vien co ten giong nhau trong du an.
   - Uu tien khop ten va email thanh vien du an; neu khong khop thi ghi ten nguoi noi trong bien ban, khong de trong.
5. Quy doi thoi han tuong doi (vd: 'thu Sau toi', 'ngay mai', 'cuoi thang') thanh ngay cu the YYYY-MM-DD dua tren ngay hom nay (%s).

Hay tra ve duy nhat mot JSON array hop le (khong them bat ky chu hay markdown nao ngoai JSON):
[
  {
    "type": "ACTION_ITEM | DECISION | REQUIREMENT | BLOCKER | DEPENDENCY | RISK",
    "title": "Tieu de ngan gon suc tich (duoi 120 ky tu)",
    "description": "Mo ta chi tiet boi canh va yeu cau",
    "sourceReference": "[mm:ss] Ten nguoi noi: noi dung trich dan",
    "suggestedAssignee": "Ten thanh vien du an hoac null",
    "suggestedPriority": "URGENT | HIGH | MEDIUM | LOW",
    "suggestedDeadline": "YYYY-MM-DD hoac null"
  }
]
""".formatted(projectContext, meeting.getTitle(), LocalDate.now(), membersContext, transcriptChunk, LocalDate.now());
    }

    private List<AiSuggestion> parseGeminiMeetingSignals(String jsonResponse, MeetingTranscript transcript) {
        List<AiSuggestion> result = new ArrayList<>();
        try {
            // Trich xuat JSON array tu response (de phong Gemini chen them chu)
            int start = jsonResponse.indexOf('[');
            int end = jsonResponse.lastIndexOf(']');
            if (start == -1 || end == -1 || end <= start) {
                log.warn("[AI] Gemini response khong chua JSON array hop le");
                return result;
            }
            String jsonArray = jsonResponse.substring(start, end + 1);
            List<Map<String, Object>> items = objectMapper.readValue(jsonArray, new TypeReference<>() {});
            if (items == null) {
                return result;
            }
            for (Map<String, Object> item : items) {
                String type = getString(item, "type");
                String title = getString(item, "title");
                if (type == null || title == null) {
                    continue;
                }
                // Validate type nam trong 6 nhom hop le
                if (!List.of("ACTION_ITEM", "DECISION", "REQUIREMENT", "BLOCKER", "DEPENDENCY", "RISK").contains(type)) {
                    continue;
                }
                String sourceRef = getString(item, "sourceReference");
                String desc = getString(item, "description");
                if (!isWorkRelatedActionItem(title, desc, sourceRef)) {
                    log.info("[AI Meeting Guardrail] Gemini trích xuất nội dung không liên quan công việc, bỏ qua: '{}'", title);
                    continue;
                }

                String deadlineStr = getString(item, "suggestedDeadline");
                LocalDate deadline = null;
                if (deadlineStr != null && !deadlineStr.isBlank() && !"null".equalsIgnoreCase(deadlineStr)) {
                    try { deadline = LocalDate.parse(deadlineStr); } catch (Exception ignored) {}
                }
                // BR-AI-04 (#29): chuẩn hóa để không vi phạm NOT NULL / độ dài cột khi lưu
                String normTitle = truncate(title, 120);
                result.add(AiSuggestion.builder()
                        .meetingTranscriptId(transcript.getId())
                        .type(type)
                        .title(normTitle)
                        .description(desc != null && !desc.isBlank() ? desc : normTitle)
                        .source("MEETING")
                        .sourceReference(truncate(sourceRef != null && !sourceRef.isBlank() ? sourceRef : "[00:00]", 500))
                        .suggestedAssignee(truncate(disambiguateMeetingAssignee(getString(item, "suggestedAssignee"), transcript), 255))
                        .status("PENDING")
                        .suggestedPriority(normalizePriority(getString(item, "suggestedPriority"), title + " " + (desc != null ? desc : "")))
                        .suggestedDeadline(deadline)
                        .build());
            }
        } catch (Exception e) {
            log.error("[AI] Khong the parse Gemini response: {}", e.getMessage());
        }
        return result;
    }
    private String suggestionKey(AiSuggestion s) {
        return suggestionKey(s.getType(), s.getTitle());
    }

    private String suggestionKey(String type, String title) {
        return type + "|" + (title == null ? "" : title.trim().toLowerCase(java.util.Locale.ROOT));
    }
    /** Cắt chuỗi về tối đa max ký tự (BR-AI-04: khớp độ dài cột). */
    private static String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        return s.substring(0, max - 3) + "...";
    }
    /** Chuẩn hóa priority Gemini trả về; giá trị lạ thì suy từ nội dung (BR-AI-04). */
    private String normalizePriority(String raw, String contextText) {
        if (raw != null && List.of("URGENT", "HIGH", "MEDIUM", "LOW").contains(raw.toUpperCase(java.util.Locale.ROOT))) {
            return raw.toUpperCase(java.util.Locale.ROOT);
        }
        return detectPriority(contextText != null ? contextText : "");
    }
    private String getString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val == null || "null".equals(val.toString())) {
            return null;
        }
        return val.toString().trim();
    }
    /**
     * Gọi Gemini AI để trích xuất các Action Item từ tin nhắn Chat (SRS FR-AI-01, FR-CHAT-06).
     * Trả về null nếu Gemini không khả dụng (API key chưa cấu hình hoặc lỗi mạng), để caller fallback sang rule-based.
     */
    private List<AiSuggestion> tryExtractChatActionItemsWithGemini(ChatMessage message) {
        String content = message.getContent() != null ? message.getContent().trim() : "";
        List<String> attachmentNames = (message.getAttachments() != null)
                ? message.getAttachments().stream().map(att -> att.getFileName()).toList()
                : List.of();
        if (content.isBlank() && attachmentNames.isEmpty()) {
            return List.of();
        }
        String memberNames = "";
        try {
            List<ProjectMember> activeMembers = projectMemberRepository.findByProjectIdAndStatusWithUser(
                    message.getProject().getId(), ProjectMemberStatus.ACTIVE
            );
            if (activeMembers != null) {
                memberNames = activeMembers.stream()
                        .filter(pm -> pm.getUser() != null && pm.getUser().getFullName() != null)
                        .map(pm -> pm.getUser().getFullName() + " (" + pm.getUser().getEmail() + ")" + (pm.getRole() == ProjectRole.PROJECT_MANAGER ? " [PM]" : ""))
                        .collect(java.util.stream.Collectors.joining(", "));
            }
        } catch (Exception ignored) {}

        List<String> mentionedNames = (message.getMentions() != null)
                ? message.getMentions().stream()
                        .filter(m -> m.getUser() != null && m.getUser().getFullName() != null)
                        .map(m -> m.getUser().getFullName() + " (" + m.getUser().getEmail() + ")")
                        .toList()
                : List.of();

        String prompt = buildChatExtractionPrompt(
                content,
                message.getSender() != null ? formatMemberWithEmail(message.getSender()) : "Người gửi",
                message.getProject() != null ? message.getProject().getName() : "",
                attachmentNames,
                memberNames,
                mentionedNames
        );
        String rawResponse = geminiAiClient.generate(prompt);
        if (rawResponse == null) {
            return null; // Gemini không khả dụng -> Caller fallback
        }
        List<AiSuggestion> signals = parseGeminiChatSignals(rawResponse, message);
        log.info("[AI] Gemini đã trích xuất {} action item(s) từ tin nhắn của '{}'", signals.size(), message.getSender().getFullName());
        return signals;
    }
    private String buildChatExtractionPrompt(String content, String senderName, String projectName, List<String> attachments, String memberNames, List<String> mentionedNames) {
        StringBuilder sb = new StringBuilder();
        sb.append("Bạn là trợ lý AI quản lý dự án chuyên nghiệp trong hệ thống TnTask.\n");
        sb.append("Hãy đọc tin nhắn trao đổi dưới đây và trích xuất các công việc cần làm (Action Items) nếu có.\n\n");
        sb.append("Dự án: \"").append(projectName).append("\"\n");
        sb.append("Người gửi: ").append(senderName).append("\n");
        sb.append("Ngày hôm nay: ").append(LocalDate.now()).append("\n");
        if (memberNames != null && !memberNames.isBlank()) {
            sb.append("Danh sách thành viên dự án: [").append(memberNames).append("]\n");
        }
        if (mentionedNames != null && !mentionedNames.isEmpty()) {
            sb.append("Thành viên được @nhắc tên trong tin nhắn: [").append(String.join(", ", mentionedNames)).append("]\n");
        }
        if (!attachments.isEmpty()) {
            sb.append("Tệp đính kèm: ").append(String.join(", ", attachments)).append("\n");
        }
        sb.append("Nội dung tin nhắn:\n\"").append(content).append("\"\n\n");

        sb.append("LỚP BẢO VỆ CHẶN TÁC VỤ RÁC (STRICT WORK-RELEVANCE GUARDRAIL):\n");
        sb.append("- CHỈ trích xuất khi nội dung là công việc/nhiệm vụ chuyên môn trong dự án (lập trình, sửa lỗi bug, thiết kế UI, viết tài liệu, cấu hình server, kiểm " +
                "thử, phân tích yêu cầu, deploy, database...).\n");
        sb.append("- TUYỆT ĐỐI BỎ QUA VÀ BẮT BUỘC TRẢ VỀ [] đối với:\n");
        sb.append("  + Rủ rê ăn uống, hẹn hò, giải trí cá nhân (ví dụ: 'đi ăn tối với tôi không', 'uống trà sữa nhé', 'đi nhậu không', 'đi cafe', 'xem phim').\n");
        sb.append("  + Đời sống cá nhân, than phiền, tâm trạng (ví dụ: 'buồn ngủ quá', 'mệt thật sự', 'ốm rồi', 'hôm nay mưa to', 'kẹt xe quá').\n");
        sb.append("  + Giao tiếp xã giao, cảm ơn, tán gẫu, trêu đùa (ví dụ: 'chào buổi sáng', 'cảm ơn bạn nhé', 'haha vui thế', 'ok bạn').\n\n");

        sb.append("QUY TẮC PHÂN CÔNG (ASSIGNEE) VÀ HẠN CHÓT (DEADLINE):\n");
        sb.append("1. suggestedAssignee: Hãy xác định rõ người thực hiện nhiệm vụ:\n");
        sb.append("   - BẮT BUỘC ghi rõ Họ Tên kèm Email theo cú pháp: 'Họ Tên (email)' (ví dụ: 'Dương Minh Tâm (duongminhtam199@gmail.com)' hoặc 'Duong Minh Tam " +
                "(23110311@student.hcmute.edu.vn)'), ĐẶC BIỆT khi dự án có nhiều người trùng tên hoặc tên gần giống nhau.\n");
        sb.append("   - Nếu tin nhắn giao việc cho ai (nhắc tên hoặc @mention), hãy gán cho người đó (ưu tiên tuyệt đối thành viên được @nhắc tên trong tin nhắn).\n");
        sb.append("   - Nếu người gửi tự nhận làm ('tôi sẽ...', 'mình sẽ làm...', 'tớ nhận fix bug...'), hãy gán người gửi (").append(senderName).append(").\n");
        sb.append("   - Nếu không rõ, hãy gán cho người được @mention hoặc người gửi kèm email, KHÔNG để null.\n");
        sb.append("2. suggestedDeadline: Hãy quy đổi mốc thời hạn được nhắc đến thành ngày cụ thể định dạng YYYY-MM-DD dựa trên Ngày hôm nay (").append(LocalDate.now()).append("):\n");
        sb.append("   - Ví dụ: 'hôm nay' -> hôm nay, 'ngày mai' -> ngày mai, 'thứ Sáu tới' -> thứ Sáu gần nhất, 'tuần sau' -> +7 ngày.\n");
        sb.append("   - Nếu tin nhắn không đề cập hạn chót, hãy tự động đề xuất một thời hạn hợp lý là 3 ngày kể từ hôm nay (").append(LocalDate.now().plusDays(3)).append("), KHÔNG để null.\n\n");

        sb.append("QUY TẮC ĐỊNH DẠNG:\n");
        sb.append("1. Nếu có công việc dự án hợp lệ, hãy trả về JSON array:\n");
        sb.append("[\n");
        sb.append("  {\n");
        sb.append("    \"title\": \"tiêu đề công việc ngắn gọn (tối đa 120 ký tự)\",\n");
        sb.append("    \"description\": \"mô tả chi tiết nội dung công việc\",\n");
        sb.append("    \"suggestedAssignee\": \"Tên thành viên nhận việc\",\n");
        sb.append("    \"suggestedPriority\": \"URGENT | HIGH | MEDIUM | LOW\",\n");
        sb.append("    \"suggestedDeadline\": \"YYYY-MM-DD\"\n");
        sb.append("  }\n");
        sb.append("]\n");
        sb.append("2. Nếu KHÔNG liên quan đến công việc dự án, hãy trả về mảng rỗng: []\n");
        sb.append("3. Chỉ trả về DUY NHẤT một JSON array hợp lệ, không kèm thêm bất kỳ văn bản giải thích nào khác.");
        return sb.toString();
    }
    private List<AiSuggestion> parseGeminiChatSignals(String jsonResponse, ChatMessage message) {
        List<AiSuggestion> result = new ArrayList<>();
        try {
            int start = jsonResponse.indexOf('[');
            int end = jsonResponse.lastIndexOf(']');
            if (start == -1 || end == -1 || end <= start) {
                log.warn("[AI] Gemini Chat response không chứa JSON array hợp lệ: {}", jsonResponse);
                return result;
            }
            String jsonArray = jsonResponse.substring(start, end + 1);
            List<Map<String, Object>> items = objectMapper.readValue(jsonArray, new TypeReference<>() {});
            if (items == null) {
                return result;
            }
            for (Map<String, Object> item : items) {
                String title = getString(item, "title");
                if (title == null || title.isBlank()) {
                    continue;
                }
                String deadlineStr = getString(item, "suggestedDeadline");
                LocalDate deadline = null;
                if (deadlineStr != null && !deadlineStr.isBlank() && !"null".equalsIgnoreCase(deadlineStr)) {
                    try { deadline = LocalDate.parse(deadlineStr); } catch (Exception ignored) {}
                }
                if (deadline == null) {
                    deadline = LocalDate.now().plusDays(3);
                }
                String desc = getString(item, "description");
                String priority = normalizePriority(getString(item, "suggestedPriority"), title + " " + (desc != null ? desc : ""));
                String sourceRef = message.getContent() != null && !message.getContent().isBlank()
                        ? message.getContent().substring(0, Math.min(message.getContent().length(), 400))
                        : title;
                String chatAssignee = getString(item, "suggestedAssignee");
                chatAssignee = disambiguateChatAssignee(chatAssignee, message);
                // BR-AI-04 (#29): chuẩn hóa để không vi phạm NOT NULL / độ dài cột khi lưu
                String normTitle = truncate(title, 120);
                result.add(AiSuggestion.builder()
                        .chatMessageId(message.getId())
                        .type("ACTION_ITEM")
                        .title(normTitle)
                        .description(desc != null && !desc.isBlank() ? desc : normTitle)
                        .source("CHAT")
                        .sourceReference(truncate(sourceRef, 500))
                        .suggestedAssignee(truncate(chatAssignee, 255))
                        .status("PENDING")
                        .suggestedPriority(priority)
                        .suggestedDeadline(deadline)
                        .build());
            }
        } catch (Exception e) {
            log.error("[AI] Không thể parse Gemini Chat response: {}", e.getMessage());
        }
        return result;
    }

    /** Mẫu câu & từ khóa đời sống cá nhân / ăn uống / giải trí / tán gẫu (guardrail). */
    private static final Pattern NON_WORK_PATTERN = Pattern.compile(
            "ăn tối|ăn trưa|ăn sáng|đi ăn|ăn uống|uống trà|trà sữa|cà phê|cafe|đi nhậu|nhậu nhẹt|uống bia|bia bọt|quán ăn|"
            + "đi chơi|xem phim|hẹn hò|rủ rê|dạo phố|bida|karaoke|quán net|chơi game|đá banh|đá bóng|"
            + "buồn ngủ|đi ngủ|thức khuya|ngủ ngon|mệt mỏi|mệt quá|đau đầu|ốm đau|kẹt xe|tắc đường|thời tiết|mưa to|nắng gắt|"
            + "người yêu|bồ bịch|tán gái|xinh đẹp|đẹp trai|tiền nong|lương lậu|hết tiền|vay tiền|"
            + "với tôi không|với mình không|rảnh không|bận không|đi không ara|nhé ara|nhé bạn|đi thôi|đi nào",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TECH_KEYWORD_PATTERN = Pattern.compile(
            "bug|fix|code|api|deploy|database|git|test|review|task|sprint|release|tài liệu|document|server|docker|frontend|backend",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /**
     * Lớp kiểm duyệt tính liên quan đến công việc dự án (Work-Relevance Guardrail).
     * Chặn đứng 100% các hành động phi công việc: ăn uống, rủ rê cá nhân, giải trí, than phiền đời sống.
     */
    private boolean isWorkRelatedActionItem(String title, String description, String rawContent) {
        if (title == null || title.isBlank()) {
            return false;
        }

        String combined = (title + " " + (description != null ? description : "") + " " + (rawContent != null ? rawContent : ""))
                .toLowerCase().trim();

        // #67: find() thay cho matches() với .* — matches() không qua được ký tự xuống dòng nên nội dung nhiều dòng luôn lọt
        // Ngoại lệ: có thuật ngữ kỹ thuật/dự án rõ ràng thì vẫn giữ
        if (NON_WORK_PATTERN.matcher(combined).find() && !TECH_KEYWORD_PATTERN.matcher(combined).find()) {
            log.info("[AI Guardrail] Đã chặn đề xuất không liên quan đến công việc dự án: '{}'", title);
            return false;
        }
        return title.trim().length() >= 5;
    }

    // =========================================================================
    // HỆ THỐNG ĐỊNH DANH VÀ ÁNH XẠ ASSIGNEE THÔNG MINH TRÁNH NHẦM LẪN THÀNH VIÊN TRÙNG TÊN
    // =========================================================================

    /**
     * #45 (FR-NOTI-01, 3.10.3): có gợi ý mới chờ duyệt → một thông báo cho mỗi người quản lý, trừ người bấm trích xuất.
     */
    private void notifyManagersPending(Project project, UUID actorId, int count, String resourceType, UUID resourceId, String sourceLabel) {
        if (count <= 0) {
            return;
        }
        for (UUID managerId : projectSecurityService.getManagerUserIds(project)) {
            if (managerId.equals(actorId)) {
                continue;
            }
            try {
                notificationService.createNotification(managerId, "AI_SUGGESTION_PENDING", "Có đề xuất AI chờ duyệt",
                        count + " đề xuất AI mới từ " + sourceLabel + " trong dự án \"" + project.getName() + "\" đang chờ bạn xác nhận.",
                        resourceType, resourceId);
            } catch (Exception e) {
                log.warn("Không gửi được thông báo AI_SUGGESTION_PENDING cho {}: {}", managerId, e.getMessage());
            }
        }
    }

    /**
     * Ứng viên assignee: thành viên ACTIVE của dự án, cộng Owner ACTIVE của workspace chưa có dòng project_member (#71),
     * vì Owner được mention và được giao việc như PM (BR-ACL-04). Owner được bọc thành ProjectMember tạm, không lưu.
     * Bỏ tài khoản bị khóa (#46).
     */
    private List<ProjectMember> loadAssigneeCandidates(Project project) {
        List<ProjectMember> members = projectMemberRepository.findByProjectIdAndStatusWithUser(
                project.getId(), ProjectMemberStatus.ACTIVE
        );
        List<ProjectMember> candidates = new ArrayList<>(members == null ? List.of() : members);
        Set<UUID> memberIds = candidates.stream()
                .filter(pm -> pm.getUser() != null)
                .map(pm -> pm.getUser().getId())
                .collect(java.util.stream.Collectors.toSet());
        Set<UUID> ownerIds = new java.util.HashSet<>(projectSecurityService.getUserIdsWithProjectAccess(project));
        ownerIds.removeAll(memberIds);
        if (!ownerIds.isEmpty()) {
            for (User owner : userRepository.findAllById(ownerIds)) {
                candidates.add(ProjectMember.builder()
                        .project(project)
                        .user(owner)
                        .role(ProjectRole.PROJECT_MANAGER)
                        .status(ProjectMemberStatus.ACTIVE)
                        .build());
            }
        }
        return candidates.stream()
                .filter(pm -> pm.getUser() == null || pm.getUser().getStatus() != com.tntask.modules.auth.entity.UserStatus.LOCKED)
                .toList();
    }

    public UUID resolveAssigneeUserId(AiSuggestion suggestion, Project project, UUID currentUserId, ChatMessage message, MeetingTranscript transcript) {
        if (suggestion.getSuggestedAssignee() == null || suggestion.getSuggestedAssignee().isBlank()) {
            return currentUserId;
        }

        List<ProjectMember> activeMembers = loadAssigneeCandidates(project);
        if (activeMembers.isEmpty()) {
            return currentUserId;
        }

        String rawAssignee = suggestion.getSuggestedAssignee().trim();
        // #30: người được mention / người gửi chỉ được chọn khi còn là thành viên ACTIVE của dự án
        Set<UUID> activeIds = activeMembers.stream()
                .filter(pm -> pm.getUser() != null)
                .map(pm -> pm.getUser().getId())
                .collect(java.util.stream.Collectors.toSet());

        // 1. Ưu tiên tuyệt đối: Tìm Email trong rawAssignee (vd: "Duong Minh Tam (23110311@student.hcmute.edu.vn)")
        Matcher emailMatcher = Pattern.compile("(?i)[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}").matcher(rawAssignee);
        if (emailMatcher.find()) {
            String foundEmail = emailMatcher.group().toLowerCase();
            for (ProjectMember pm : activeMembers) {
                if (pm.getUser() != null && pm.getUser().getEmail() != null && foundEmail.equalsIgnoreCase(pm.getUser().getEmail())) {
                    log.info("[AI Assignee] Khớp chính xác theo Email: '{}' -> User {}", foundEmail, pm.getUser().getId());
                    return pm.getUser().getId();
                }
            }
        }

        // 2. Chat Context: Kiểm tra @mentions và người gửi trong ChatMessage nếu suggestion từ Chat
        if (message != null) {
            if (message.getMentions() != null && !message.getMentions().isEmpty()) {
                for (ChatMention mention : message.getMentions()) {
                    if (mention.getUser() != null) {
                        User u = mention.getUser();
                        if (activeIds.contains(u.getId()) && isNameOrEmailMatch(rawAssignee, u)) {
                            log.info("[AI Assignee] Khớp theo @Mention trong Chat: User {} ({})", u.getFullName(), u.getEmail());
                            return u.getId();
                        }
                    }
                }
            }
            if (message.getSender() != null && activeIds.contains(message.getSender().getId())
                    && isNameOrEmailMatch(rawAssignee, message.getSender())) {
                log.info("[AI Assignee] Khớp theo Người gửi trong Chat: User {} ({})", message.getSender().getFullName(), message.getSender().getEmail());
                return message.getSender().getId();
            }
        }

        // 3. Khớp chính xác có dấu (Exact match with Vietnamese accents, case-insensitive)
        String cleanName = rawAssignee.replaceAll("\\(.*?\\)|\\[.*?\\]", "").trim();
        List<ProjectMember> exactMatches = activeMembers.stream()
                .filter(pm -> pm.getUser() != null && pm.getUser().getFullName() != null)
                .filter(pm -> pm.getUser().getFullName().equalsIgnoreCase(cleanName))
                .toList();

        if (exactMatches.size() == 1) {
            log.info("[AI Assignee] Khớp chính xác có dấu: '{}' -> User {}", exactMatches.get(0).getUser().getFullName(), exactMatches.get(0).getUser().getId());
            return exactMatches.get(0).getUser().getId();
        } else if (exactMatches.size() > 1) {
            for (ProjectMember pm : exactMatches) {
                if (pm.getUser().getEmail() != null && rawAssignee.toLowerCase().contains(pm.getUser().getEmail().toLowerCase())) {
                    return pm.getUser().getId();
                }
                if (rawAssignee.toLowerCase().contains("pm") && pm.getRole() == ProjectRole.PROJECT_MANAGER) {
                    return pm.getUser().getId();
                }
            }
            return exactMatches.get(0).getUser().getId();
        }

        // 4. Khớp không dấu chính xác (Normalized exact match)
        String normCleanName = removeAccents(cleanName).toLowerCase();
        List<ProjectMember> normMatches = activeMembers.stream()
                .filter(pm -> pm.getUser() != null && pm.getUser().getFullName() != null)
                .filter(pm -> removeAccents(pm.getUser().getFullName()).equalsIgnoreCase(normCleanName))
                .toList();

        if (normMatches.size() == 1) {
            log.info("[AI Assignee] Khớp chính xác không dấu: '{}' -> User {}", normCleanName, normMatches.get(0).getUser().getId());
            return normMatches.get(0).getUser().getId();
        } else if (normMatches.size() > 1) {
            for (ProjectMember pm : normMatches) {
                if (pm.getUser().getFullName().equalsIgnoreCase(cleanName)) {
                    return pm.getUser().getId();
                }
            }
            for (ProjectMember pm : normMatches) {
                if (pm.getUser().getEmail() != null && rawAssignee.toLowerCase().contains(pm.getUser().getEmail().toLowerCase())) {
                    return pm.getUser().getId();
                }
            }
            return normMatches.get(0).getUser().getId();
        }

        // 5. Khớp Token / Substring thông minh (Scoring-based)
        ProjectMember bestCandidate = null;
        int highestScore = 0;

        for (ProjectMember pm : activeMembers) {
            if (pm.getUser() == null || pm.getUser().getFullName() == null) {
                continue;
            }
            int score = calculateMatchScore(rawAssignee, pm);
            if (score > highestScore) {
                highestScore = score;
                bestCandidate = pm;
            }
        }

        if (bestCandidate != null && highestScore >= 40) {
            log.info("[AI Assignee] Khớp theo điểm số ({}/100): User {}", highestScore, bestCandidate.getUser().getFullName());
            return bestCandidate.getUser().getId();
        }

        return currentUserId;
    }

    public String disambiguateChatAssignee(String rawAssignee, ChatMessage message) {
        if (message == null) {
            return rawAssignee;
        }

        if (rawAssignee != null && rawAssignee.matches("(?i).*\\([a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}\\).*")) {
            return rawAssignee;
        }

        if (message.getMentions() != null && !message.getMentions().isEmpty()) {
            if (rawAssignee == null || rawAssignee.isBlank() || "null".equalsIgnoreCase(rawAssignee)) {
                User u = message.getMentions().get(0).getUser();
                return u != null ? formatMemberWithEmail(u) : rawAssignee;
            }
            for (ChatMention mention : message.getMentions()) {
                if (mention.getUser() != null && isNameOrEmailMatch(rawAssignee, mention.getUser())) {
                    return formatMemberWithEmail(mention.getUser());
                }
            }
        }

        if (rawAssignee == null || rawAssignee.isBlank() || "null".equalsIgnoreCase(rawAssignee)) {
            if (message.getSender() != null) {
                return formatMemberWithEmail(message.getSender());
            }
            return rawAssignee;
        }

        if (message.getSender() != null && isNameOrEmailMatch(rawAssignee, message.getSender())) {
            return formatMemberWithEmail(message.getSender());
        }

        try {
            if (message.getProject() != null) {
                List<ProjectMember> activeMembers = projectMemberRepository.findByProjectIdAndStatusWithUser(
                        message.getProject().getId(), ProjectMemberStatus.ACTIVE
                );
                if (activeMembers != null) {
                    for (ProjectMember pm : activeMembers) {
                        if (pm.getUser() != null && isNameOrEmailMatch(rawAssignee, pm.getUser())) {
                            return formatMemberWithEmail(pm.getUser());
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        return rawAssignee;
    }

    public String disambiguateMeetingAssignee(String rawAssignee, MeetingTranscript transcript) {
        if (rawAssignee == null || rawAssignee.isBlank() || "null".equalsIgnoreCase(rawAssignee)) {
            return rawAssignee;
        }
        if (rawAssignee.matches("(?i).*\\([a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}\\).*")) {
            return rawAssignee;
        }

        try {
            if (transcript != null && transcript.getMeeting() != null && transcript.getMeeting().getProject() != null) {
                List<ProjectMember> activeMembers = projectMemberRepository.findByProjectIdAndStatusWithUser(
                        transcript.getMeeting().getProject().getId(), ProjectMemberStatus.ACTIVE
                );
                if (activeMembers != null) {
                    for (ProjectMember pm : activeMembers) {
                        if (pm.getUser() != null && isNameOrEmailMatch(rawAssignee, pm.getUser())) {
                            return formatMemberWithEmail(pm.getUser());
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        return rawAssignee;
    }

    public String formatMemberWithEmail(User user) {
        if (user == null) {
            return null;
        }
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return user.getFullName() + " (" + user.getEmail() + ")";
        }
        return user.getFullName();
    }

    public boolean isNameOrEmailMatch(String rawQuery, User user) {
        if (user == null || rawQuery == null) {
            return false;
        }
        String q = rawQuery.toLowerCase();
        if (user.getEmail() != null && q.contains(user.getEmail().toLowerCase())) {
            return true;
        }
        String userFullName = user.getFullName();
        if (userFullName == null) {
            return false;
        }

        String cleanName = rawQuery.replaceAll("\\(.*?\\)|\\[.*?\\]", "").trim();
        if (userFullName.equalsIgnoreCase(cleanName)) {
            return true;
        }
        return removeAccents(userFullName).equalsIgnoreCase(removeAccents(cleanName));
    }

    public static String removeAccents(String text) {
        if (text == null) {
            return "";
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD);
        return normalized.replaceAll("\\p{M}", "").replace("đ", "d").replace("Đ", "D");
    }

    private int calculateMatchScore(String rawAssignee, ProjectMember pm) {
        int score = 0;
        User u = pm.getUser();
        String query = rawAssignee.toLowerCase();
        String normQuery = removeAccents(query);

        if (u.getEmail() != null) {
            String emailPrefix = u.getEmail().split("@")[0].toLowerCase();
            if (query.contains(emailPrefix) || normQuery.contains(emailPrefix)) {
                score += 60;
            }
        }

        String memberName = u.getFullName().toLowerCase();
        String normMemberName = removeAccents(memberName);

        if (memberName.contains(query) || query.contains(memberName)) {
            score += 40;
        } else if (normMemberName.contains(normQuery) || normQuery.contains(normMemberName)) {
            score += 30;
        }

        String[] memberTokens = normMemberName.split("\\s+");
        String[] queryTokens = normQuery.split("\\s+");
        if (memberTokens.length > 0 && queryTokens.length > 0) {
            String memberLastName = memberTokens[memberTokens.length - 1];
            for (String qt : queryTokens) {
                if (qt.equalsIgnoreCase(memberLastName) && qt.length() >= 2) {
                    score += 20;
                    break;
                }
            }
        }

        return score;
    }

}
