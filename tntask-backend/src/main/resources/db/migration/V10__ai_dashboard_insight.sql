-- V10__ai_dashboard_insight.sql
-- Lưu bản phân tích tiến độ bằng AI gần nhất theo từng phạm vi (toàn dự án hoặc theo sprint)

CREATE TABLE ai_dashboard_insight (
    id                   UUID         PRIMARY KEY,
    project_id           UUID         NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    sprint_id            UUID         NULL REFERENCES sprint(id) ON DELETE CASCADE,
    summary              TEXT         NOT NULL,
    evaluation_tone      VARCHAR(30)  NOT NULL,
    strengths_json       TEXT         NOT NULL DEFAULT '[]',
    risks_json           TEXT         NOT NULL DEFAULT '[]',
    recommendations_json TEXT         NOT NULL DEFAULT '[]',
    generated_by         UUID         NULL REFERENCES "user"(id) ON DELETE SET NULL,
    generated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_ai_dashboard_insight_project
    ON ai_dashboard_insight (project_id)
    WHERE sprint_id IS NULL;

CREATE UNIQUE INDEX uq_ai_dashboard_insight_sprint
    ON ai_dashboard_insight (project_id, sprint_id)
    WHERE sprint_id IS NOT NULL;
