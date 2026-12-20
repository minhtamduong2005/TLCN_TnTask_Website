package com.tntask.modules.dashboard.entity;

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
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * Lưu bản phân tích tiến độ AI gần nhất theo từng phạm vi (toàn Project hoặc Sprint cụ thể).
 */
@Entity
@Table(name = "ai_dashboard_insight")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiDashboardInsight {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "sprint_id")
    private UUID sprintId;

    /** Ngôn ngữ của bản phân tích ("vi" hoặc "en"); mỗi phạm vi có một bản cho mỗi ngôn ngữ. */
    @Column(name = "language", nullable = false, length = 5)
    @Builder.Default
    private String language = "vi";

    @Column(name = "summary", nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "evaluation_tone", nullable = false, length = 30)
    private String evaluationTone;

    @Column(name = "strengths_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String strengthsJson = "[]";

    @Column(name = "risks_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String risksJson = "[]";

    @Column(name = "recommendations_json", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String recommendationsJson = "[]";

    @Column(name = "generated_by")
    private UUID generatedBy;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
