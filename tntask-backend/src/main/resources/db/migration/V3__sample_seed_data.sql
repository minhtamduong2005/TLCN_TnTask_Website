-- ============================================================================
-- TnTask — Migration V3: Sample Seed Data
-- Cung cấp dữ liệu mẫu phong phú: Workspaces, Members, Projects, Sprints, Tasks,
-- Subtasks, Invitations, Chat Messages, Notifications & Activity Logs.
-- ============================================================================

-- 1. TÀI KHOẢN NGƯỜI DÙNG MẪU (USERS)
-- Mật khẩu mặc định cho các tài khoản mới là: Password123!
-- Hash BCrypt: $2a$10$TsHphmon.MbsANfvzG127Ob4eZbxDY5J/AkGWl8dQewr1.0qk/c1i
INSERT INTO "user" (id, email, password_hash, full_name, avatar_url, status, system_role, created_at, updated_at)
VALUES
    ('3fca253f-1e6d-405e-9d39-5d8070587d46', 'admin@tntask.dev', '$2a$10$TsHphmon.MbsANfvzG127Ob4eZbxDY5J/AkGWl8dQewr1.0qk/c1i', 'Administrator', 'https://images.unsplash.com/photo-1472099645785-5658abf4ff4e?w=150', 'ACTIVE', 'SYSTEM_ADMIN', now(), now()),
    ('284509b6-90fd-432d-b457-d30d456347a8', 'duongminhtam199@gmail.com', '$2a$10$TsHphmon.MbsANfvzG127Ob4eZbxDY5J/AkGWl8dQewr1.0qk/c1i', 'Dương Minh Tâm', 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150', 'ACTIVE', 'USER', now(), now()),
    ('a1111111-1111-1111-1111-111111111111', 'elena.rostova@tntask.dev', '$2a$10$TsHphmon.MbsANfvzG127Ob4eZbxDY5J/AkGWl8dQewr1.0qk/c1i', 'Elena Rostova', 'https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150', 'ACTIVE', 'USER', now(), now()),
    ('a2222222-2222-2222-2222-222222222222', 'alex.chen@tntask.dev', '$2a$10$TsHphmon.MbsANfvzG127Ob4eZbxDY5J/AkGWl8dQewr1.0qk/c1i', 'Alex Chen', 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150', 'ACTIVE', 'USER', now(), now()),
    ('a3333333-3333-3333-3333-333333333333', 'sarah.jenkins@tntask.dev', '$2a$10$TsHphmon.MbsANfvzG127Ob4eZbxDY5J/AkGWl8dQewr1.0qk/c1i', 'Sarah Jenkins', 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150', 'ACTIVE', 'USER', now(), now())
ON CONFLICT (email) DO UPDATE SET password_hash = EXCLUDED.password_hash;

UPDATE "user" SET password_hash = '$2a$10$TsHphmon.MbsANfvzG127Ob4eZbxDY5J/AkGWl8dQewr1.0qk/c1i' WHERE email = 'admin@tntask.dev';


-- 2. KHÔNG GIAN LÀM VIỆC (WORKSPACES)
INSERT INTO workspace (id, name, description, avatar_url, created_at, updated_at)
VALUES
    ('b1111111-1111-1111-1111-111111111111', 'TnTask Engineering', 'Không gian làm việc phát triển hạ tầng và tính năng cốt lõi cho nền tảng quản lý dự án TnTask.', 'https://images.unsplash.com/photo-1522071820081-009f0129c71c?w=150', now(), now()),
    ('b2222222-2222-2222-2222-222222222222', 'Design Studio & Brand', 'Studio sáng tạo phụ trách Design System Warm Minimalist, Motion Guidelines và giao diện người dùng.', 'https://images.unsplash.com/photo-1600132806370-bf17e65e942f?w=150', now(), now()),
    ('b3333333-3333-3333-3333-333333333333', 'AI & Machine Learning Labs', 'Nghiên cứu tích hợp mô hình ngôn ngữ lớn (LLM), xử lý biên bản cuộc họp và trợ lý thông minh.', 'https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?w=150', now(), now())
ON CONFLICT (id) DO NOTHING;

-- 3. THÀNH VIÊN KHÔNG GIAN LÀM VIỆC (WORKSPACE MEMBERS)
-- Liên kết admin@tntask.dev (3fca253f-1e6d-405e-9d39-5d8070587d46) và duongminhtam199@gmail.com (284509b6-90fd-432d-b457-d30d456347a8)
INSERT INTO workspace_member (id, workspace_id, user_id, role, status, created_at, updated_at)
VALUES
    -- TnTask Engineering
    ('ba111111-1111-1111-1111-111111111111', 'b1111111-1111-1111-1111-111111111111', '3fca253f-1e6d-405e-9d39-5d8070587d46', 'OWNER', 'ACTIVE', now(), now()),
    ('ba111111-1111-1111-1111-111111111112', 'b1111111-1111-1111-1111-111111111111', '284509b6-90fd-432d-b457-d30d456347a8', 'PROJECT_MANAGER', 'ACTIVE', now(), now()),
    ('ba111111-1111-1111-1111-111111111113', 'b1111111-1111-1111-1111-111111111111', 'a2222222-2222-2222-2222-222222222222', 'PROJECT_MEMBER', 'ACTIVE', now(), now()),
    ('ba111111-1111-1111-1111-111111111114', 'b1111111-1111-1111-1111-111111111111', 'a1111111-1111-1111-1111-111111111111', 'PROJECT_MEMBER', 'ACTIVE', now(), now()),
    ('ba111111-1111-1111-1111-111111111115', 'b1111111-1111-1111-1111-111111111111', 'a3333333-3333-3333-3333-333333333333', 'PROJECT_MEMBER', 'ACTIVE', now(), now()),

    -- Design Studio & Brand
    ('ba222222-2222-2222-2222-222222222221', 'b2222222-2222-2222-2222-222222222222', '284509b6-90fd-432d-b457-d30d456347a8', 'OWNER', 'ACTIVE', now(), now()),
    ('ba222222-2222-2222-2222-222222222222', 'b2222222-2222-2222-2222-222222222222', '3fca253f-1e6d-405e-9d39-5d8070587d46', 'PROJECT_MANAGER', 'ACTIVE', now(), now()),
    ('ba222222-2222-2222-2222-222222222223', 'b2222222-2222-2222-2222-222222222222', 'a1111111-1111-1111-1111-111111111111', 'PROJECT_MEMBER', 'ACTIVE', now(), now()),

    -- AI & Machine Learning Labs
    ('ba333333-3333-3333-3333-333333333331', 'b3333333-3333-3333-3333-333333333333', '3fca253f-1e6d-405e-9d39-5d8070587d46', 'OWNER', 'ACTIVE', now(), now()),
    ('ba333333-3333-3333-3333-333333333332', 'b3333333-3333-3333-3333-333333333333', 'a2222222-2222-2222-2222-222222222222', 'PROJECT_MANAGER', 'ACTIVE', now(), now())
ON CONFLICT (workspace_id, user_id) DO NOTHING;

-- 4. LỜI MỜI THAM GIA WORKSPACE (INVITATIONS)
-- Lời mời gửi đến Dương Minh Tâm vào AI Labs để test tính năng Chấp nhận / Từ chối lời mời
INSERT INTO workspace_invitation (id, workspace_id, email, role, status, token, invited_by, expires_at, created_at, updated_at)
VALUES
    ('c1111111-1111-1111-1111-111111111111', 'b3333333-3333-3333-3333-333333333333', 'duongminhtam199@gmail.com', 'PROJECT_MANAGER', 'PENDING', 'inv_token_ai_labs_tam_2026', '3fca253f-1e6d-405e-9d39-5d8070587d46', now() + INTERVAL '7 days', now(), now()),
    ('c2222222-2222-2222-2222-222222222222', 'b2222222-2222-2222-2222-222222222222', 'sarah.jenkins@tntask.dev', 'PROJECT_MEMBER', 'PENDING', 'inv_token_design_studio_sarah', '284509b6-90fd-432d-b457-d30d456347a8', now() + INTERVAL '7 days', now(), now())
ON CONFLICT (token) DO NOTHING;

-- 5. DỰ ÁN (PROJECTS)
INSERT INTO project (id, workspace_id, name, description, start_date, end_date, status, created_at, updated_at)
VALUES
    ('d1111111-1111-1111-1111-111111111111', 'b1111111-1111-1111-1111-111111111111', 'Core Platform V2', 'Phát triển hạ tầng micro-services, tối ưu hóa cơ sở dữ liệu PostgreSQL và bảo mật JWT.', CURRENT_DATE - INTERVAL '30 days', CURRENT_DATE + INTERVAL '90 days', 'ACTIVE', now(), now()),
    ('d2222222-2222-2222-2222-222222222222', 'b1111111-1111-1111-1111-111111111111', 'Realtime Chat & Sync', 'Hệ thống thảo luận thời gian thực qua WebSocket STOMP và đính kèm tài liệu.', CURRENT_DATE - INTERVAL '15 days', CURRENT_DATE + INTERVAL '60 days', 'ACTIVE', now(), now()),
    ('d3333333-3333-3333-3333-333333333333', 'b2222222-2222-2222-2222-222222222222', 'Warm Minimalist UI Guidelines', 'Bộ design system, bảng màu đất nung Terracotta, micro-animations và motion curves.', CURRENT_DATE - INTERVAL '20 days', CURRENT_DATE + INTERVAL '45 days', 'ACTIVE', now(), now())
ON CONFLICT (id) DO NOTHING;

-- 6. THÀNH VIÊN DỰ ÁN (PROJECT MEMBERS)
INSERT INTO project_member (id, project_id, user_id, role, status, created_at, updated_at)
VALUES
    ('da111111-1111-1111-1111-111111111111', 'd1111111-1111-1111-1111-111111111111', '3fca253f-1e6d-405e-9d39-5d8070587d46', 'PROJECT_MANAGER', 'ACTIVE', now(), now()),
    ('da111111-1111-1111-1111-111111111112', 'd1111111-1111-1111-1111-111111111111', '284509b6-90fd-432d-b457-d30d456347a8', 'PROJECT_MANAGER', 'ACTIVE', now(), now()),
    ('da111111-1111-1111-1111-111111111113', 'd1111111-1111-1111-1111-111111111111', 'a2222222-2222-2222-2222-222222222222', 'PROJECT_MEMBER', 'ACTIVE', now(), now()),
    ('da111111-1111-1111-1111-111111111114', 'd1111111-1111-1111-1111-111111111111', 'a1111111-1111-1111-1111-111111111111', 'PROJECT_MEMBER', 'ACTIVE', now(), now()),
    ('da222222-2222-2222-2222-222222222221', 'd3333333-3333-3333-3333-333333333333', '284509b6-90fd-432d-b457-d30d456347a8', 'PROJECT_MANAGER', 'ACTIVE', now(), now()),
    ('da222222-2222-2222-2222-222222222222', 'd3333333-3333-3333-3333-333333333333', 'a1111111-1111-1111-1111-111111111111', 'PROJECT_MEMBER', 'ACTIVE', now(), now())
ON CONFLICT (project_id, user_id) DO NOTHING;

-- 7. SPRINTS
INSERT INTO sprint (id, project_id, name, goal, start_date, end_date, status, created_at, updated_at)
VALUES
    ('e1111111-1111-1111-1111-111111111111', 'd1111111-1111-1111-1111-111111111111', 'Sprint 24 — Quiet Architecture', 'Hoàn thiện phân hệ Workspace, đồng bộ hóa i18n toàn diện và chuẩn hóa API response.', CURRENT_DATE - INTERVAL '5 days', CURRENT_DATE + INTERVAL '9 days', 'ACTIVE', now(), now()),
    ('e2222222-2222-2222-2222-222222222222', 'd1111111-1111-1111-1111-111111111111', 'Sprint 25 — Realtime Synchronization', 'Triển khai WebSocket STOMP và ràng buộc liên kết tác vụ DAG.', CURRENT_DATE + INTERVAL '10 days', CURRENT_DATE + INTERVAL '24 days', 'PLANNED', now(), now())
ON CONFLICT (id) DO NOTHING;

-- 8. TÁC VỤ (TASKS)
INSERT INTO task (id, project_id, sprint_id, title, description, priority, deadline, status, label, created_at, updated_at)
VALUES
    ('f1111111-1111-1111-1111-111111111111', 'd1111111-1111-1111-1111-111111111111', 'e1111111-1111-1111-1111-111111111111', 'Thiết kế luồng xác thực bảo mật với JWT & HttpOnly Cookie', 'Cấu hình Spring Security 6 với JWT filter và kiểm tra refresh token xoay vòng trong Redis.', 'HIGH', CURRENT_DATE - INTERVAL '1 day', 'DONE', 'Security', now(), now()),
    ('f2222222-2222-2222-2222-222222222222', 'd1111111-1111-1111-1111-111111111111', 'e1111111-1111-1111-1111-111111111111', 'Đồng bộ hóa đa ngôn ngữ i18n cho toàn bộ Frontend', 'Chuyển toàn bộ chuỗi giao diện sang t(...) tiếng Việt & tiếng Anh, kiểm tra namespace parity.', 'HIGH', CURRENT_DATE, 'DONE', 'Frontend', now(), now()),
    ('f3333333-3333-3333-3333-333333333333', 'd1111111-1111-1111-1111-111111111111', 'e1111111-1111-1111-1111-111111111111', 'Tối ưu hóa chỉ mục PostgreSQL & Cấu hình Docker port 5433', 'Thêm index cho workspace_member, project_member, task status & deadline.', 'MEDIUM', CURRENT_DATE + INTERVAL '2 days', 'IN_PROGRESS', 'Database', now(), now()),
    ('f4444444-4444-4444-4444-444444444444', 'd1111111-1111-1111-1111-111111111111', 'e1111111-1111-1111-1111-111111111111', 'Áp dụng Motion Design Skills & Easing Curve vào Task List', 'Đảm bảo hiệu ứng check hoàn thành tác vụ mượt mà theo chuẩn wabi-sabi và signature bezier.', 'URGENT', CURRENT_DATE + INTERVAL '1 day', 'IN_PROGRESS', 'UI/UX', now(), now()),
    ('f5555555-5555-5555-5555-555555555555', 'd1111111-1111-1111-1111-111111111111', 'e1111111-1111-1111-1111-111111111111', 'Kiểm thử bảo mật phân quyền Workspace Member RBAC', 'Viết test case xác thực OWNER, PROJECT_MANAGER, PROJECT_MEMBER không thể vượt quyền xóa workspace.', 'HIGH', CURRENT_DATE + INTERVAL '3 days', 'REVIEW', 'QA', now(), now()),
    ('f6666666-6666-6666-6666-666666666666', 'd1111111-1111-1111-1111-111111111111', 'e2222222-2222-2222-2222-222222222222', 'Tích hợp Gemini 1.5 Flash trích xuất Action Items từ cuộc họp', 'Phân tích transcript cuộc họp và tự động trích xuất các Action Items, Tasks cần thực hiện.', 'MEDIUM', CURRENT_DATE + INTERVAL '14 days', 'TODO', 'AI', now(), now()),
    ('f7777777-7777-7777-7777-777777777777', 'd1111111-1111-1111-1111-111111111111', 'e1111111-1111-1111-1111-111111111111', 'Kiểm tra tỷ lệ tương phản chuẩn A11y trên Dark Mode', 'Đo lường độ tương phản WCAG AA cho văn bản và nút bấm trên nền tối màu nâu ấm.', 'LOW', CURRENT_DATE + INTERVAL '4 days', 'TODO', 'A11y', now(), now())
ON CONFLICT (id) DO NOTHING;

-- 9. PHÂN CÔNG TÁC VỤ (TASK ASSIGNEES)
INSERT INTO task_assignee (task_id, user_id, assigned_at)
VALUES
    ('f1111111-1111-1111-1111-111111111111', '3fca253f-1e6d-405e-9d39-5d8070587d46', now()),
    ('f1111111-1111-1111-1111-111111111111', 'a2222222-2222-2222-2222-222222222222', now()),
    ('f2222222-2222-2222-2222-222222222222', '284509b6-90fd-432d-b457-d30d456347a8', now()),
    ('f3333333-3333-3333-3333-333333333333', 'a2222222-2222-2222-2222-222222222222', now()),
    ('f4444444-4444-4444-4444-444444444444', 'a1111111-1111-1111-1111-111111111111', now()),
    ('f4444444-4444-4444-4444-444444444444', '284509b6-90fd-432d-b457-d30d456347a8', now()),
    ('f5555555-5555-5555-5555-555555555555', 'a3333333-3333-3333-3333-333333333333', now())
ON CONFLICT (task_id, user_id) DO NOTHING;

-- 10. TÁC VỤ PHỤ (SUBTASKS)
INSERT INTO subtask (id, task_id, assignee_id, title, deadline, status, created_at, updated_at)
VALUES
    ('ea111111-1111-1111-1111-111111111111', 'f3333333-3333-3333-3333-333333333333', 'a2222222-2222-2222-2222-222222222222', 'Đánh index cho bảng workspace_member (workspace_id, status)', CURRENT_DATE + INTERVAL '1 day', 'DONE', now(), now()),
    ('ea111111-1111-1111-1111-111111111112', 'f3333333-3333-3333-3333-333333333333', 'a2222222-2222-2222-2222-222222222222', 'Đánh index cho bảng task (project_id, status, deadline)', CURRENT_DATE + INTERVAL '1 day', 'DONE', now(), now()),
    ('ea111111-1111-1111-1111-111111111113', 'f3333333-3333-3333-3333-333333333333', 'a2222222-2222-2222-2222-222222222222', 'Kiểm tra query plan EXPLAIN ANALYZE trên 1000 records', CURRENT_DATE + INTERVAL '2 days', 'TODO', now(), now()),
    ('ea222222-2222-2222-2222-222222222221', 'f4444444-4444-4444-4444-444444444444', 'a1111111-1111-1111-1111-111111111111', 'Định nghĩa cubic-bezier signature trong index.css', CURRENT_DATE, 'DONE', now(), now()),
    ('ea222222-2222-2222-2222-222222222222', 'f4444444-4444-4444-4444-444444444444', '284509b6-90fd-432d-b457-d30d456347a8', 'Gắn stagger delay cho từng hàng task list và modal transition', CURRENT_DATE + INTERVAL '1 day', 'TODO', now(), now())
ON CONFLICT (id) DO NOTHING;

-- 11. TIN NHẮN THẢO LUẬN DỰ ÁN (CHAT MESSAGES)
INSERT INTO chat_message (id, project_id, task_id, sender_id, content, sent_at)
VALUES
    ('eb111111-1111-1111-1111-111111111111', 'd1111111-1111-1111-1111-111111111111', NULL, '3fca253f-1e6d-405e-9d39-5d8070587d46', 'Chào mừng cả team đến với Workspace TnTask Engineering! Chúng ta cùng tập trung tối đa cho Sprint 24 nhé.', now() - INTERVAL '3 hours'),
    ('eb111111-1111-1111-1111-111111111112', 'd1111111-1111-1111-1111-111111111111', NULL, 'a2222222-2222-2222-2222-222222222222', 'Database PostgreSQL 16 và Flyway migrations đã sẵn sàng trên container tại port 5433.', now() - INTERVAL '2 hours'),
    ('eb111111-1111-1111-1111-111111111113', 'd1111111-1111-1111-1111-111111111111', NULL, 'a1111111-1111-1111-1111-111111111111', 'Bảng màu Warm Minimalist và bộ icon Material Symbols đã được tích hợp đầy đủ vào Frontend.', now() - INTERVAL '1 hour'),
    ('eb111111-1111-1111-1111-111111111114', 'd1111111-1111-1111-1111-111111111111', 'f4444444-4444-4444-4444-444444444444', '284509b6-90fd-432d-b457-d30d456347a8', 'Đã tích hợp nhịp stagger và đường cong chuyển động cho checkbox, nhìn rất êm mắt.', now() - INTERVAL '30 minutes')
ON CONFLICT (id) DO NOTHING;

-- 12. THÔNG BÁO (NOTIFICATIONS)
INSERT INTO notification (id, user_id, type, title, content, is_read, created_at, resource_type, resource_id)
VALUES
    ('ec111111-1111-1111-1111-111111111111', '284509b6-90fd-432d-b457-d30d456347a8', 'WORKSPACE_INVITATION', 'Lời mời tham gia Không gian làm việc', 'Admin TnTask đã mời bạn tham gia Không gian làm việc "AI & Machine Learning Labs" với vai trò Quản lý dự án.', FALSE, now() - INTERVAL '1 hour', 'WORKSPACE_INVITATION', 'c1111111-1111-1111-1111-111111111111'),
    ('ec111111-1111-1111-1111-111111111112', '3fca253f-1e6d-405e-9d39-5d8070587d46', 'TASK_ASSIGNED', 'Tác vụ mới được phân công', 'Bạn đã được chỉ định vào tác vụ "Thiết kế luồng xác thực bảo mật với JWT & HttpOnly Cookie".', TRUE, now() - INTERVAL '4 hours', 'TASK', 'f1111111-1111-1111-1111-111111111111'),
    ('ec111111-1111-1111-1111-111111111113', '284509b6-90fd-432d-b457-d30d456347a8', 'TASK_COMPLETED', 'Tác vụ đã hoàn thành', 'Tác vụ "Đồng bộ hóa đa ngôn ngữ i18n cho toàn bộ Frontend" đã được chuyển sang trạng thái Hoàn thành.', FALSE, now() - INTERVAL '20 minutes', 'TASK', 'f2222222-2222-2222-2222-222222222222')
ON CONFLICT (id) DO NOTHING;

-- 13. NHẬT KÝ HOẠT ĐỘNG (ACTIVITY LOG)
INSERT INTO activity_log (id, user_id, project_id, action, "timestamp", resource_type, resource_id)
VALUES
    ('ed111111-1111-1111-1111-111111111111', '3fca253f-1e6d-405e-9d39-5d8070587d46', 'd1111111-1111-1111-1111-111111111111', 'CREATE_PROJECT', now() - INTERVAL '30 days', 'PROJECT', 'd1111111-1111-1111-1111-111111111111'),
    ('ed111111-1111-1111-1111-111111111112', '3fca253f-1e6d-405e-9d39-5d8070587d46', 'd1111111-1111-1111-1111-111111111111', 'CREATE_SPRINT', now() - INTERVAL '5 days', 'SPRINT', 'e1111111-1111-1111-1111-111111111111'),
    ('ed111111-1111-1111-1111-111111111113', '284509b6-90fd-432d-b457-d30d456347a8', 'd1111111-1111-1111-1111-111111111111', 'COMPLETE_TASK', now() - INTERVAL '20 minutes', 'TASK', 'f2222222-2222-2222-2222-222222222222')
ON CONFLICT (id) DO NOTHING;
