-- V5__admin_workspace_suspension.sql
-- Bổ sung cơ chế đình chỉ (Suspension) cho Workspace và Project dành cho Quản trị viên hệ thống

ALTER TABLE workspace ADD COLUMN IF NOT EXISTS suspended_at TIMESTAMPTZ;
ALTER TABLE workspace ADD COLUMN IF NOT EXISTS suspension_reason VARCHAR(255);

ALTER TABLE project ADD COLUMN IF NOT EXISTS suspended_at TIMESTAMPTZ;
ALTER TABLE project ADD COLUMN IF NOT EXISTS suspension_reason VARCHAR(255);

CREATE INDEX IF NOT EXISTS idx_workspace_suspended ON workspace(suspended_at);
CREATE INDEX IF NOT EXISTS idx_project_suspended ON project(suspended_at);

