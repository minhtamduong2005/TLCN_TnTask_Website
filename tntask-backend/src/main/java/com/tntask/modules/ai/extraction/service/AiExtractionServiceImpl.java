package com.tntask.modules.ai.extraction.service;

import com.tntask.common.exception.AppException;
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

        String content = message.getContent();
        List<AiSuggestion> extractedSuggestions = parseActionItemsFromText(content, message);

        if (extractedSuggestions.isEmpty()) {
            // Nếu không tìm thấy cấu trúc câu mệnh lệnh cụ thể, tạo 1 gợi ý tổng quát từ tin nhắn
            AiSuggestion generalSuggestion = AiSuggestion.builder()
                    .chatMessageId(messageId)
                    .type("ACTION_ITEM")
                    .title(generateTitle(content))
                    .description("Công việc được trích xuất từ tin nhắn của " + message.getSender().getFullName() + ":\n\"" + content + "\"")
                    .source("CHAT")
                    .sourceReference(content.substring(0, Math.min(content.length(), 400)))
                    .status("PENDING")
                    .suggestedPriority(detectPriority(content))
                    .suggestedDeadline(LocalDate.now().plusDays(3))
                    .build();
            extractedSuggestions.add(generalSuggestion);
        }

        List<AiSuggestion> saved = aiSuggestionRepository.saveAll(extractedSuggestions);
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

        projectSecurityService.requireProjectMember(project, currentUserId);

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

        // Kiểm tra xem đã có gợi ý nào được tạo từ Transcript này chưa
        List<AiSuggestion> existing = aiSuggestionRepository.findByMeetingTranscriptIdOrderByCreatedAtDesc(transcript.getId());
        if (!existing.isEmpty()) {
            return existing.stream().map(this::mapToResponse).toList();
        }

        List<AiSuggestion> extractedSignals = parseSignalsFromMeetingTranscript(content, transcript);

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

        // Đánh dấu biên bản đã hoàn thành phân tích
        transcript.setProcessingStatus(TranscriptStatus.COMPLETED);
        meetingTranscriptRepository.save(transcript);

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
}
