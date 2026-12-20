-- V12__ai_dashboard_insight_language.sql
-- Mỗi phạm vi (Project hoặc Sprint) lưu một bản phân tích AI cho mỗi ngôn ngữ (vi | en).
-- Bản ghi cũ đều là tiếng Việt nên cột mới mặc định 'vi' (tương thích ngược một phiên bản).

ALTER TABLE ai_dashboard_insight
    ADD COLUMN language VARCHAR(5) NOT NULL DEFAULT 'vi';

DROP INDEX uq_ai_dashboard_insight_project;
DROP INDEX uq_ai_dashboard_insight_sprint;

CREATE UNIQUE INDEX uq_ai_dashboard_insight_project
    ON ai_dashboard_insight (project_id, language)
    WHERE sprint_id IS NULL;

CREATE UNIQUE INDEX uq_ai_dashboard_insight_sprint
    ON ai_dashboard_insight (project_id, sprint_id, language)
    WHERE sprint_id IS NOT NULL;
