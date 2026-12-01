package com.tntask.modules.ai.suggestion.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "ai_suggestion")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiSuggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "related_task_id")
    private UUID relatedTaskId;

    @Column(name = "chat_message_id")
    private UUID chatMessageId;

    @Column(name = "meeting_transcript_id")
    private UUID meetingTranscriptId;

    @Column(name = "type", nullable = false, length = 50)
    private String type; // ACTION_ITEM, REQUIREMENT, DECISION, BLOCKER, DEPENDENCY, RISK

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "source", nullable = false, length = 30)
    private String source; // CHAT, MEETING

    @Column(name = "source_reference", nullable = false, length = 500)
    private String sourceReference;

    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private String status = "PENDING"; // PENDING, ACCEPTED, EDITED, REJECTED

    @Column(name = "suggested_assignee")
    private String suggestedAssignee;

    @Column(name = "suggested_priority", length = 20)
    private String suggestedPriority;

    @Column(name = "suggested_deadline")
    private LocalDate suggestedDeadline;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
