package com.tntask.modules.meeting.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * MeetingTranscript Entity — Biên bản ghi âm / hội thoại thoại của cuộc họp (SRS Mục 3.8.2, FR-MEET-05).
 * Dùng làm đầu vào trực tiếp cho Meeting Intelligence (Mục 3.9.3, FR-AI-06).
 */
@Entity
@Table(name = "meeting_transcript")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MeetingTranscript {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_id", nullable = false, unique = true)
    private Meeting meeting;

    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 30)
    @Builder.Default
    private TranscriptStatus processingStatus = TranscriptStatus.PROCESSING;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20)
    @Builder.Default
    private TranscriptSource source = TranscriptSource.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_status", nullable = false, length = 20)
    @Builder.Default
    private TranscriptAiStatus aiStatus = TranscriptAiStatus.NONE;

    /** Lý do lỗi của bước tạo biên bản hoặc bước AI (khi FAILED). */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /** Lúc job nền bắt đầu bước hiện tại; dùng phát hiện job treo khi server khởi động lại. */
    @Column(name = "processing_started_at")
    private Instant processingStartedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
