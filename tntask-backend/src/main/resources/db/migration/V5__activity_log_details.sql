-- V5__activity_log_details.sql
-- Thêm thông tin chi tiết và index tối ưu hóa cho Activity Log (Mục 3.13)

ALTER TABLE activity_log ADD COLUMN IF NOT EXISTS resource_name VARCHAR(255);
ALTER TABLE activity_log ADD COLUMN IF NOT EXISTS description TEXT;

CREATE INDEX IF NOT EXISTS idx_activity_log_project_timestamp ON activity_log(project_id, "timestamp" DESC);
CREATE INDEX IF NOT EXISTS idx_activity_log_resource ON activity_log(resource_type, resource_id, "timestamp" DESC);

