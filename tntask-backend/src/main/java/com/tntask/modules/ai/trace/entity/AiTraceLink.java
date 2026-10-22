package com.tntask.modules.ai.trace.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_trace_link")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiTraceLink {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "ai_suggestion_id", nullable = false)
    private UUID aiSuggestionId;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Column(name = "source_type", nullable = false, length = 30)
    private String sourceType; // CHAT, MEETING

    @Column(name = "source_reference", nullable = false, length = 500)
    private String sourceReference;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
