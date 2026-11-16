-- V9__admin_audit_log.sql
-- #46: nhật ký thao tác của Quản trị viên hệ thống (khóa/mở khóa, đổi vai trò, xóa user, tạm khóa workspace/project).
-- admin_id SET NULL khi admin bị xóa, admin_email giữ ảnh chụp; target_id không có FK vì đối tượng (user) có thể đã bị xóa.

CREATE TABLE admin_audit_log (
    id          UUID PRIMARY KEY,
    admin_id    UUID NULL REFERENCES "user"(id) ON DELETE SET NULL,
    admin_email VARCHAR(255) NOT NULL,
    action      VARCHAR(50)  NOT NULL,
    target_type VARCHAR(30)  NOT NULL,
    target_id   UUID         NOT NULL,
    target_name VARCHAR(255),
    detail      TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_admin_audit_log_created_at ON admin_audit_log (created_at DESC);
CREATE INDEX idx_admin_audit_log_action ON admin_audit_log (action, created_at DESC);
