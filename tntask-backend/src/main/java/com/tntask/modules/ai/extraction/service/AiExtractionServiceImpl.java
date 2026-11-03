package com.tntask.modules.ai.extraction.service;



import com.fasterxml.jackson.core.type.TypeReference;



import com.fasterxml.jackson.databind.ObjectMapper;



import com.tntask.common.exception.AppException;



import com.tntask.modules.ai.client.GeminiAiClient;



import com.tntask.modules.ai.suggestion.dto.AiSuggestionResponse;



import com.tntask.modules.ai.suggestion.entity.AiSuggestion;



import com.tntask.modules.ai.suggestion.repository.AiSuggestionRepository;



import com.tntask.modules.ai.trace.entity.AiTraceLink;



import com.tntask.modules.ai.trace.repository.AiTraceLinkRepository;



import com.tntask.modules.chat.entity.ChatMessage;



import com.tntask.modules.chat.repository.ChatMessageRepository;



import com.tntask.modules.project.entity.Project;



import com.tntask.modules.project.service.ProjectSecurityService;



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



import java.time.LocalDate;



import java.util.ArrayList;



import java.util.List;



import java.util.Map;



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



    private final GeminiAiClient geminiAiClient;



    private final ObjectMapper objectMapper;



    @Override



    @Transactional



    public List<AiSuggestionResponse> extractActionItemsFromMessage(UUID messageId, UUID currentUserId) {



        ChatMessage message = chatMessageRepository.findById(messageId)



                .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn", HttpStatus.NOT_FOUND));



        Project project = message.getProject();



        projectSecurityService.requireProjectMember(project, currentUserId);



        // Kiểm tra xem đã có gợi ý nào được tạo từ tin nhắn này chưa



        List<AiSuggestion> existing = aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId);



        if (!existing.isEmpty()) {



            return existing.stream().map(this::mapToResponse).toList();



        }



        // 1. Thử gọi Gemini AI thật trước (#14, FR-AI-01, FR-CHAT-06)



        List<AiSuggestion> extractedSuggestions = tryExtractChatActionItemsWithGemini(message);



        // 2. Fallback về rule-based nếu Gemini chưa có API key hoặc gặp lỗi mạng



        if (extractedSuggestions == null) {



            log.info("[AI] Gemini không khả dụng, fallback sang rule-based extraction cho tin nhắn {}", messageId);



            String content = message.getContent() != null ? message.getContent() : "";



            extractedSuggestions = parseActionItemsFromText(content, message);



            if (extractedSuggestions.isEmpty() && content.isBlank()



                    && message.getAttachments() != null && !message.getAttachments().isEmpty()) {



                String firstFileName = message.getAttachments().get(0).getFileName();



                extractedSuggestions.add(AiSuggestion.builder()



                        .chatMessageId(messageId)



                        .type("ACTION_ITEM")



                        .title("Kiểm tra tệp đính kèm: " + firstFileName)



                        .description("Xem xét và xử lý tệp đính kèm \"" + firstFileName + "\" được gửi bởi " + message.getSender().getFullName())



                        .source("CHAT")



                        .sourceReference(firstFileName)



                        .status("PENDING")



                        .suggestedPriority("MEDIUM")



                        .suggestedDeadline(LocalDate.now().plusDays(3))



                        .build());



            }



        }



        // Lớp bảo vệ (Guardrail): Chặn đứng 100% các task rác không liên quan đến công việc dự án



        List<AiSuggestion> workRelatedSuggestions = extractedSuggestions.stream()



                .filter(s -> isWorkRelatedActionItem(s.getTitle(), s.getDescription(), message.getContent()))



                .toList();







        List<AiSuggestion> saved = workRelatedSuggestions.isEmpty()



                ? List.of()



                : aiSuggestionRepository.saveAll(workRelatedSuggestions);



        return saved.stream().map(this::mapToResponse).toList();



    }



    @Override



    @Transactional(readOnly = true)



    public List<AiSuggestionResponse> getSuggestionsForMessage(UUID messageId, UUID currentUserId) {



        ChatMessage message = chatMessageRepository.findById(messageId)



                .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn", HttpStatus.NOT_FOUND));



        projectSecurityService.requireProjectMember(message.getProject(), currentUserId);



        return aiSuggestionRepository.findByChatMessageIdOrderByCreatedAtDesc(messageId)



                .stream()



                .map(this::mapToResponse)



                .toList();



    }



    @Override



    @Transactional



    public TaskDetailResponse convertSuggestionToTask(UUID suggestionId, UUID currentUserId) {



        AiSuggestion suggestion = aiSuggestionRepository.findById(suggestionId)



                .orElseThrow(() -> new AppException("Không tìm thấy gợi ý AI", HttpStatus.NOT_FOUND));



        if ("ACCEPTED".equalsIgnoreCase(suggestion.getStatus())) {



            throw new AppException("Gợi ý này đã được chuyển đổi thành công việc", HttpStatus.BAD_REQUEST);



        }



        Project project;



        String sourceType;



        String sourceLabel;



        if (suggestion.getChatMessageId() != null) {



            ChatMessage message = chatMessageRepository.findById(suggestion.getChatMessageId())



                    .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn gốc của gợi ý", HttpStatus.NOT_FOUND));



            project = message.getProject();



            sourceType = "CHAT";



            sourceLabel = "kênh trao đổi chat";



        } else if (suggestion.getMeetingTranscriptId() != null) {



            MeetingTranscript transcript = meetingTranscriptRepository.findById(suggestion.getMeetingTranscriptId())



                    .orElseThrow(() -> new AppException("Không tìm thấy biên bản cuộc họp gốc của gợi ý", HttpStatus.NOT_FOUND));



            project = transcript.getMeeting().getProject();



            sourceType = "MEETING";



            sourceLabel = "cuộc họp trực tuyến: " + transcript.getMeeting().getTitle();



        } else {



            throw new AppException("Gợi ý AI không có nguồn hợp lệ", HttpStatus.BAD_REQUEST);



        }



        // BR-AI-02: Đề xuất từ cuộc họp chỉ được duyệt bởi Project Manager



        // Đề xuất từ Chat: tất cả thành viên Project có thể chuyển đổi



        if ("MEETING".equals(sourceType)) {



            projectSecurityService.requireProjectManager(project, currentUserId);



        } else {



            projectSecurityService.requireProjectMember(project, currentUserId);



        }



        // Tạo công việc mới trong Project



        CreateTaskRequest createRequest = CreateTaskRequest.builder()



                .title(suggestion.getTitle())



                .description(suggestion.getDescription() + "\n\n*(Nguồn: Trích xuất tự động bởi AI từ " + sourceLabel + " | Tham chiếu: " + suggestion.getSourceReference() + ")*")



                .priority(suggestion.getSuggestedPriority() != null ? suggestion.getSuggestedPriority() : "MEDIUM")



                .deadline(suggestion.getSuggestedDeadline())



                .label("AI-Extracted")



                .build();



        TaskDetailResponse createdTask = taskService.createTask(project.getId(), currentUserId, createRequest);



        // Cập nhật trạng thái AiSuggestion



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



        log.info("Đã chuyển đổi thành công AiSuggestion {} ({}) thành Task {} cho project {}", suggestion.getId(), sourceType, createdTask.getId(), project.getId());



        return createdTask;



    }



    @Override



    @Transactional



    public List<AiSuggestionResponse> extractSignalsFromMeeting(UUID meetingId, UUID currentUserId) {



        Meeting meeting = meetingRepository.findById(meetingId)



                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));



        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);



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



        // Kiểm tra xem đã có gợi ý nào được tạo từ Transcript này chưa



        List<AiSuggestion> existing = aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(transcript.getId());



        if (!existing.isEmpty()) {



            return existing.stream().map(this::mapToResponse).toList();



        }



        // Thử Gemini AI trước (#14: tích hợp AI thật thay vì regex)



        List<AiSuggestion> extractedSignals = tryExtractWithGemini(content, transcript, meeting);



        // Fallback về rule-based nếu Gemini chưa có API key hoặc gặp lỗi



        if (extractedSignals == null) {



            log.info("[AI] Gemini không khả dụng, fallback sang rule-based extraction cho cuộc họp {}", meetingId);



            extractedSignals = parseSignalsFromMeetingTranscript(content, transcript);



        }



        if (extractedSignals.isEmpty()) {



            // Gợi ý tổng kết mặc định nếu không khớp mẫu câu cụ thể



            extractedSignals.add(AiSuggestion.builder()



                    .meetingTranscriptId(transcript.getId())



                    .type("ACTION_ITEM")



                    .title("Tổng hợp công việc sau cuộc họp " + meeting.getTitle())



                    .description("Nội dung được AI trích xuất từ cuộc họp \"" + meeting.getTitle() + "\":\n\n" + generateTitle(content))



                    .source("MEETING")



                    .sourceReference("[00:00]")



                    .status("PENDING")



                    .suggestedPriority(detectPriority(content))



                    .suggestedDeadline(LocalDate.now().plusDays(3))



                    .build());



        }



        List<AiSuggestion> saved = aiSuggestionRepository.saveAll(extractedSignals);



        return saved.stream().map(this::mapToResponse).toList();



    }



    @Override



    @Transactional(readOnly = true)



    public List<AiSuggestionResponse> getSuggestionsForMeeting(UUID meetingId, UUID currentUserId) {



        Meeting meeting = meetingRepository.findById(meetingId)



                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));



        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);



        MeetingTranscript transcript = meetingTranscriptRepository.findByMeetingId(meetingId)



                .orElseThrow(() -> new AppException("Cuộc họp chưa có biên bản thoại", HttpStatus.NOT_FOUND));



        return aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(transcript.getId())



                .stream()



                .map(this::mapToResponse)



                .toList();



    }



    private List<AiSuggestion> parseSignalsFromMeetingTranscript(String text, MeetingTranscript transcript) {



        List<AiSuggestion> list = new ArrayList<>();



        if (text == null || text.isBlank()) return list;



        String[] lines = text.split("\n");



        Pattern timePattern = Pattern.compile("\\[?(\\d{1,2}:\\d{2}(?:\\s*-\\s*\\d{1,2}:\\d{2})?)\\]?");



        Pattern speakerPattern = Pattern.compile("(?:\\]|^)\\s*([A-Za-zÀ-ỹ0-9_\\s]{2,25}):\\s*(.+)");



        for (String rawLine : lines) {



            String line = rawLine.trim();



            if (line.isEmpty() || line.length() < 10) continue;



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



                AiSuggestion suggestion = AiSuggestion.builder()



                        .meetingTranscriptId(transcript.getId())



                        .type(type)



                        .title(title)



                        .description("Tín hiệu trích xuất từ cuộc họp tại mốc thời gian " + timestamp + (speaker != null ? " (" + speaker + ")" : "") + ":\n\"" + speechContent + "\"")



                        .source("MEETING")



                        .sourceReference(timestamp + (speaker != null ? " " + speaker + ": " : " ") + generateTitle(speechContent))



                        .suggestedAssignee(speaker)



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



        suggestion.setStatus("REJECTED");



        AiSuggestion saved = aiSuggestionRepository.save(suggestion);



        return mapToResponse(saved);



    }



    private List<AiSuggestion> parseActionItemsFromText(String text, ChatMessage message) {



        List<AiSuggestion> list = new ArrayList<>();



        if (text == null || text.isBlank()) return list;



        String[] lines = text.split("\n");



        Pattern actionPattern = Pattern.compile("(?i)(cần|hãy|nhờ|phải|làm|fix|sửa|implement|tạo|update|viết|kiểm tra|review|test)\\s+([^.!?\\n]+)");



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



    private AiSuggestion buildSuggestion(String rawAction, ChatMessage message) {



        String title = Character.toUpperCase(rawAction.charAt(0)) + rawAction.substring(1);



        if (title.length() > 120) {



            title = title.substring(0, 117) + "...";



        }



        return AiSuggestion.builder()



                .chatMessageId(message.getId())



                .type("ACTION_ITEM")



                .title(title)



                .description("Action Item được trích xuất từ tin nhắn:\n\"" + message.getContent() + "\"")



                .source("CHAT")



                .sourceReference(message.getContent().substring(0, Math.min(message.getContent().length(), 400)))



                .status("PENDING")



                .suggestedPriority(detectPriority(rawAction))



                .suggestedDeadline(LocalDate.now().plusDays(3))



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



    private AiSuggestionResponse mapToResponse(AiSuggestion s) {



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



            String prompt = buildMeetingExtractionPrompt(chunk, meeting.getTitle());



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



    private String buildMeetingExtractionPrompt(String transcriptChunk, String meetingTitle) {



        return "Ban la AI phan tich cuoc hop chuyen nghiep. Hay doc bien ban cuoc hop duoi day va trich xuat cac tin hieu nghiep vu quan trong.\n\n"



                + "Cuoc hop: \"" + meetingTitle + "\"\n\n"



                + "BIEN BAN:\n" + transcriptChunk + "\n\n"



                + "Hay tra ve mot JSON array (va chi JSON array, khong them chu nao khac) theo dinh dang:\n"



                + "[\n"



                + "  {\n"



                + "    \"type\": \"ACTION_ITEM | DECISION | REQUIREMENT | BLOCKER | DEPENDENCY | RISK\",\n"



                + "    \"title\": \"tieu de ngan gon (toi da 120 ky tu)\",\n"



                + "    \"description\": \"mo ta chi tiet\",\n"



                + "    \"sourceReference\": \"[mm:ss] Ten nguoi noi: noi dung trich dan\",\n"



                + "    \"suggestedAssignee\": \"ten nguoi duoc giao viec (neu co, null neu khong ro)\",\n"



                + "    \"suggestedPriority\": \"URGENT | HIGH | MEDIUM | LOW\",\n"



                + "    \"suggestedDeadline\": \"YYYY-MM-DD hoac null\"\n"



                + "  }\n"



                + "]\n\n"



                + "Chi trich xuat tin hieu ro rang, co can cu trong bien ban. Bo qua cac cau giao tiep thong thuong.";



    }



    /**



     * Parse JSON response tu Gemini thanh danh sach AiSuggestion.



     */



    @SuppressWarnings("unchecked")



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



                if (type == null || title == null) continue;



                // Validate type nam trong 6 nhom hop le



                if (!List.of("ACTION_ITEM", "DECISION", "REQUIREMENT", "BLOCKER", "DEPENDENCY", "RISK").contains(type)) {



                    continue;



                }



                String deadlineStr = getString(item, "suggestedDeadline");



                LocalDate deadline = null;



                if (deadlineStr != null && !deadlineStr.isBlank() && !"null".equalsIgnoreCase(deadlineStr)) {



                    try { deadline = LocalDate.parse(deadlineStr); } catch (Exception ignored) {}



                }



                result.add(AiSuggestion.builder()



                        .meetingTranscriptId(transcript.getId())



                        .type(type)



                        .title(title.length() > 120 ? title.substring(0, 117) + "..." : title)



                        .description(getString(item, "description"))



                        .source("MEETING")



                        .sourceReference(getString(item, "sourceReference") != null



                                ? getString(item, "sourceReference") : "[00:00]")



                        .suggestedAssignee(getString(item, "suggestedAssignee"))



                        .status("PENDING")



                        .suggestedPriority(getString(item, "suggestedPriority") != null



                                ? getString(item, "suggestedPriority") : "MEDIUM")



                        .suggestedDeadline(deadline)



                        .build());



            }



        } catch (Exception e) {



            log.error("[AI] Khong the parse Gemini response: {}", e.getMessage());



        }



        return result;



    }



    private String getString(Map<String, Object> map, String key) {



        Object val = map.get(key);



        if (val == null || "null".equals(val.toString())) return null;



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



        String prompt = buildChatExtractionPrompt(content, message.getSender().getFullName(), message.getProject().getName(), attachmentNames);



        String rawResponse = geminiAiClient.generate(prompt);



        if (rawResponse == null) {



            return null; // Gemini không khả dụng -> Caller fallback



        }



        List<AiSuggestion> signals = parseGeminiChatSignals(rawResponse, message);



        log.info("[AI] Gemini đã trích xuất {} action item(s) từ tin nhắn của '{}'", signals.size(), message.getSender().getFullName());



        return signals;



    }



    private String buildChatExtractionPrompt(String content, String senderName, String projectName, List<String> attachments) {



        StringBuilder sb = new StringBuilder();



        sb.append("Bạn là trợ lý AI quản lý dự án chuyên nghiệp trong hệ thống TnTask.\n");



        sb.append("Hãy đọc tin nhắn trao đổi dưới đây và trích xuất các công việc cần làm (Action Items) nếu có.\n\n");



        sb.append("Dự án: \"").append(projectName).append("\"\n");



        sb.append("Người gửi: ").append(senderName).append("\n");



        if (!attachments.isEmpty()) {



            sb.append("Tệp đính kèm: ").append(String.join(", ", attachments)).append("\n");



        }



        sb.append("Nội dung tin nhắn:\n\"").append(content).append("\"\n\n");



        sb.append("LỚP BẢO VỆ CHẶN TÁC VỤ RÁC (STRICT WORK-RELEVANCE GUARDRAIL):\n");



        sb.append("- CHỈ trích xuất khi nội dung là công việc/nhiệm vụ chuyên môn trong dự án (lập trình, sửa lỗi bug, thiết kế UI, viết tài liệu, cấu hình server, kiểm thử, phân tích yêu cầu, deploy, database...).\n");



        sb.append("- TUYỆT ĐỐI BỎ QUA VÀ BẮT BUỘC TRẢ VỀ [] đối với:\n");



        sb.append("  + Rủ rê ăn uống, hẹn hò, giải trí cá nhân (ví dụ: 'đi ăn tối với tôi không', 'uống trà sữa nhé', 'đi nhậu không', 'đi cafe', 'xem phim').\n");



        sb.append("  + Đời sống cá nhân, than phiền, tâm trạng (ví dụ: 'buồn ngủ quá', 'mệt thật sự', 'ốm rồi', 'hôm nay mưa to', 'kẹt xe quá').\n");



        sb.append("  + Giao tiếp xã giao, cảm ơn, tán gẫu, trêu đùa (ví dụ: 'chào buổi sáng', 'cảm ơn bạn nhé', 'haha vui thế', 'ok bạn').\n\n");



        sb.append("QUY TẮC ĐỊNH DẠNG:\n");



        sb.append("1. Nếu có công việc dự án hợp lệ, hãy trả về JSON array:\n");



        sb.append("[\n");



        sb.append("  {\n");



        sb.append("    \"title\": \"tiêu đề công việc ngắn gọn (tối đa 120 ký tự)\",\n");



        sb.append("    \"description\": \"mô tả chi tiết nội dung công việc\",\n");



        sb.append("    \"suggestedAssignee\": \"tên người được giao việc nếu có, nếu không có để null\",\n");



        sb.append("    \"suggestedPriority\": \"URGENT | HIGH | MEDIUM | LOW\",\n");



        sb.append("    \"suggestedDeadline\": \"YYYY-MM-DD hoặc null\"\n");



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



                if (title == null || title.isBlank()) continue;



                String deadlineStr = getString(item, "suggestedDeadline");



                LocalDate deadline = null;



                if (deadlineStr != null && !deadlineStr.isBlank() && !"null".equalsIgnoreCase(deadlineStr)) {



                    try { deadline = LocalDate.parse(deadlineStr); } catch (Exception ignored) {}



                }



                if (deadline == null) {



                    deadline = LocalDate.now().plusDays(3);



                }



                String priority = getString(item, "suggestedPriority");



                if (priority == null || !List.of("URGENT", "HIGH", "MEDIUM", "LOW").contains(priority.toUpperCase())) {



                    priority = detectPriority(title + " " + getString(item, "description"));



                }



                String sourceRef = message.getContent() != null && !message.getContent().isBlank()



                        ? message.getContent().substring(0, Math.min(message.getContent().length(), 400))



                        : title;



                result.add(AiSuggestion.builder()



                        .chatMessageId(message.getId())



                        .type("ACTION_ITEM")



                        .title(title.length() > 120 ? title.substring(0, 117) + "..." : title)



                        .description(getString(item, "description"))



                        .source("CHAT")



                        .sourceReference(sourceRef)



                        .suggestedAssignee(getString(item, "suggestedAssignee"))



                        .status("PENDING")



                        .suggestedPriority(priority.toUpperCase())



                        .suggestedDeadline(deadline)



                        .build());



            }



        } catch (Exception e) {



            log.error("[AI] Không thể parse Gemini Chat response: {}", e.getMessage());



        }



        return result;



    }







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







        // Danh sách mẫu câu & từ khóa đời sống cá nhân / ăn uống / giải trí / tán gẫu



        Pattern nonWorkPattern = Pattern.compile(



                "(?i).*("



                + "ăn tối|ăn trưa|ăn sáng|đi ăn|ăn uống|uống trà|trà sữa|cà phê|cafe|đi nhậu|nhậu nhẹt|uống bia|bia bọt|quán ăn|"



                + "đi chơi|xem phim|hẹn hò|rủ rê|dạo phố|bida|karaoke|quán net|chơi game|đá banh|đá bóng|"



                + "buồn ngủ|đi ngủ|thức khuya|ngủ ngon|mệt mỏi|mệt quá|đau đầu|ốm đau|kẹt xe|tắc đường|thời tiết|mưa to|nắng gắt|"



                + "người yêu|bồ bịch|tán gái|xinh đẹp|đẹp trai|tiền nong|lương lậu|hết tiền|vay tiền|"



                + "với tôi không|với mình không|rảnh không|bận không|đi không ara|nhé ara|nhé bạn|đi thôi|đi nào"



                + ").*"



        );







        if (nonWorkPattern.matcher(combined).matches()) {



            // Kiểm tra ngoại lệ: nếu có chứa rõ ràng các thuật ngữ kỹ thuật/dự án cụ thể



            boolean hasTechKeywords = combined.matches(".*(bug|fix|code|api|deploy|database|git|test|review|task|sprint|release|tài liệu|document|server|docker|frontend|backend).*");



            if (!hasTechKeywords) {



                log.info("[AI Guardrail] Đã chặn đề xuất không liên quan đến công việc dự án: '{}'", title);



                return false;



            }



        }







        return title.trim().length() >= 5;



    }







}



