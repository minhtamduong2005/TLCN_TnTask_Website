package com.tntask.modules.ai.suggestion.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiSuggestionResponse {
    private UUID id;
    private UUID relatedTaskId;
    private UUID chatMessageId;
    private UUID meetingTranscriptId;
    private String type;
    private String title;
    private String description;
    private String source;
    private String sourceReference;
    private String status;
    private String suggestedAssignee;
    private String suggestedPriority;
    private LocalDate suggestedDeadline;
    private Instant createdAt;
    /** Người dùng hiện tại có được chuyển đổi/từ chối gợi ý này không (BR-AI-02: chỉ PM). */
    private boolean canReview;
}
