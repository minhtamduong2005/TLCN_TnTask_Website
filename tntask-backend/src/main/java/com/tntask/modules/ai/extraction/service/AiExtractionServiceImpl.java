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

        ChatMessage message = null;
        if (suggestion.getChatMessageId() != null) {
            message = chatMessageRepository.findById(suggestion.getChatMessageId()).orElse(null);
        }

        if (message == null) {
            throw new AppException("Không tìm thấy tin nhắn gốc của gợi ý", HttpStatus.NOT_FOUND);
        }

        Project project = message.getProject();
        projectSecurityService.requireProjectMember(project, currentUserId);

        // Tạo công việc mới trong Project
        CreateTaskRequest createRequest = CreateTaskRequest.builder()
                .title(suggestion.getTitle())
                .description(suggestion.getDescription() + "\n\n*(Nguồn: Trích xuất tự động bởi AI từ kênh trao đổi)*")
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
                .sourceType("CHAT")
                .sourceReference(suggestion.getSourceReference())
                .build();
        aiTraceLinkRepository.save(traceLink);

        log.info("Đã chuyển đổi thành công AiSuggestion {} thành Task {} cho project {}", suggestion.getId(), createdTask.getId(), project.getId());

        return createdTask;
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
