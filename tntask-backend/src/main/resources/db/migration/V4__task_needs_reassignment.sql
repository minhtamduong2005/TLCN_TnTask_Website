-- ============================================================================
-- TnTask — Migration V4: Thêm cột needs_reassignment vào bảng task
-- Hỗ trợ Business Rule BR-WS-03 (SRS Mục 7):
--   Khi thành viên bị loại khỏi Workspace, các Task đang được gán cho người đó
--   vẫn giữ nguyên lịch sử nhưng phải được đánh dấu "cần phân công lại".
-- ============================================================================

ALTER TABLE task
    ADD COLUMN IF NOT EXISTS needs_reassignment BOOLEAN NOT NULL DEFAULT FALSE;

-- Index để hỗ trợ truy vấn lọc task cần phân công lại
CREATE INDEX IF NOT EXISTS idx_task_needs_reassignment
    ON task(needs_reassignment)
    WHERE needs_reassignment = TRUE;

COMMENT ON COLUMN task.needs_reassignment IS
    'TRUE khi Task cần được phân công lại — thường xảy ra khi Assignee bị loại khỏi Workspace (BR-WS-03)';
