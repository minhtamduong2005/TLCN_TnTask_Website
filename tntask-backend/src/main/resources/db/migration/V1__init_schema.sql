-- ============================================================================
-- TnTask — Database Schema (PostgreSQL)
-- Dựa trên Database Diagram đã thống nhất, có áp dụng các điều chỉnh:
--   1. Bổ sung created_at/updated_at cho các bảng nghiệp vụ chính (SRS 6.3)
--   2. Bổ sung status cho PROJECT_MEMBER (đồng nhất với WORKSPACE_MEMBER)
--   3. Bổ sung UNIQUE chống trùng thành viên (workspace/project + user)
--   4. Bổ sung CHECK cho FILE_ATTACHMENT (đúng 1 trong 2: chat_message/task)
--   5. Bổ sung deleted_at (soft delete) cho WORKSPACE/PROJECT/TASK (SRS 6.4)
--   6. Bổ sung CHECK chống tự phụ thuộc trong TASK_DEPENDENCY
--   7. Bổ sung CHECK cho một số cột trạng thái có tập giá trị đã xác định trong SRS
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto; -- cho gen_random_uuid()

-- ============================================================================
-- 3.1 AUTHENTICATION & USER MANAGEMENT
-- ============================================================================

CREATE TABLE "user" (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email           VARCHAR(255) UNIQUE NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    full_name       VARCHAR(255) NOT NULL,
    avatar_url      VARCHAR(500),
    status          VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('ACTIVE', 'LOCKED')),
    system_role     VARCHAR(30)  NOT NULL DEFAULT 'USER'
                        CHECK (system_role IN ('SYSTEM_ADMIN', 'USER')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ============================================================================
-- 3.2 WORKSPACE MANAGEMENT
-- ============================================================================

CREATE TABLE workspace (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    avatar_url      VARCHAR(500),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    deleted_at      TIMESTAMPTZ                     -- soft delete (SRS 6.4)
);

CREATE TABLE workspace_member (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id    UUID NOT NULL REFERENCES workspace(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES "user"(id) ON DELETE RESTRICT,
    role            VARCHAR(30) NOT NULL
                        CHECK (role IN ('OWNER', 'PROJECT_MANAGER', 'PROJECT_MEMBER')),
    status          VARCHAR(30) NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('ACTIVE', 'REMOVED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_workspace_member UNIQUE (workspace_id, user_id)   -- fix #3
);

-- ============================================================================
-- 3.3 PROJECT MANAGEMENT
-- ============================================================================

CREATE TABLE project (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id    UUID NOT NULL REFERENCES workspace(id) ON DELETE CASCADE,
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    start_date      DATE NOT NULL,
    end_date        DATE,
    status          VARCHAR(30) NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at      TIMESTAMPTZ                     -- soft delete (SRS 6.4)
);

CREATE TABLE project_member (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES "user"(id) ON DELETE RESTRICT,
    role            VARCHAR(30) NOT NULL
                        CHECK (role IN ('PROJECT_MANAGER', 'PROJECT_MEMBER')),
    status          VARCHAR(30) NOT NULL DEFAULT 'ACTIVE'  -- fix #2
                        CHECK (status IN ('ACTIVE', 'REMOVED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_project_member UNIQUE (project_id, user_id)      -- fix #3
);

-- ============================================================================
-- 3.4 SPRINT MANAGEMENT
-- ============================================================================

CREATE TABLE sprint (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    name            VARCHAR(255) NOT NULL,
    goal            TEXT,
    start_date      DATE NOT NULL,
    end_date        DATE NOT NULL,
    status          VARCHAR(30) NOT NULL DEFAULT 'PLANNED'
                        CHECK (status IN ('PLANNED', 'ACTIVE', 'COMPLETED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_sprint_dates CHECK (end_date > start_date)
);

-- ============================================================================
-- 3.5 TASK & SUBTASK MANAGEMENT
-- ============================================================================

CREATE TABLE task (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    sprint_id       UUID REFERENCES sprint(id) ON DELETE SET NULL, -- NULL = Backlog
    title           VARCHAR(255) NOT NULL,
    description     TEXT,
    priority        VARCHAR(20) NOT NULL DEFAULT 'MEDIUM'
                        CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
    deadline        DATE,
    status          VARCHAR(30) NOT NULL DEFAULT 'TODO'
                        CHECK (status IN ('TODO', 'IN_PROGRESS', 'REVIEW', 'DONE', 'BLOCKED')),
    label           VARCHAR(100),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at      TIMESTAMPTZ                     -- soft delete (SRS 6.4)
);

CREATE TABLE task_assignee (
    task_id         UUID NOT NULL REFERENCES task(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES "user"(id) ON DELETE RESTRICT,
    assigned_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (task_id, user_id)
);

CREATE TABLE subtask (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id         UUID NOT NULL REFERENCES task(id) ON DELETE CASCADE,
    assignee_id     UUID REFERENCES "user"(id) ON DELETE SET NULL,
    title           VARCHAR(255) NOT NULL,
    deadline        DATE,
    status          VARCHAR(30) NOT NULL DEFAULT 'TODO'
                        CHECK (status IN ('TODO', 'DONE')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE task_dependency (
    task_id             UUID NOT NULL REFERENCES task(id) ON DELETE CASCADE,
    depends_on_task_id  UUID NOT NULL REFERENCES task(id) ON DELETE CASCADE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (task_id, depends_on_task_id),
    CONSTRAINT chk_no_self_dependency CHECK (task_id <> depends_on_task_id) -- fix #6
);

-- ============================================================================
-- 3.7 CHAT AND COLLABORATION
-- ============================================================================

CREATE TABLE chat_message (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id          UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    task_id             UUID REFERENCES task(id) ON DELETE CASCADE, -- NULL = kênh chung Project
    sender_id           UUID NOT NULL REFERENCES "user"(id) ON DELETE RESTRICT,
    parent_message_id   UUID REFERENCES chat_message(id) ON DELETE SET NULL, -- reply/thread
    content             TEXT NOT NULL,
    sent_at             TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE chat_mention (
    chat_message_id UUID NOT NULL REFERENCES chat_message(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES "user"(id) ON DELETE CASCADE,
    PRIMARY KEY (chat_message_id, user_id)
);

CREATE TABLE file_attachment (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    chat_message_id     UUID REFERENCES chat_message(id) ON DELETE CASCADE,
    task_id             UUID REFERENCES task(id) ON DELETE CASCADE,
    file_name           VARCHAR(255) NOT NULL,
    file_url            VARCHAR(500) NOT NULL,
    file_type           VARCHAR(100),
    file_size           BIGINT,
    uploaded_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_file_attachment_owner CHECK (                     -- fix #4
        (chat_message_id IS NOT NULL AND task_id IS NULL) OR
        (chat_message_id IS NULL AND task_id IS NOT NULL)
    )
);

-- ============================================================================
-- 3.8 MEETING MANAGEMENT
-- ============================================================================

CREATE TABLE meeting (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id      UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    organizer_id    UUID NOT NULL REFERENCES "user"(id) ON DELETE RESTRICT,
    title           VARCHAR(255) NOT NULL,
    scheduled_time  TIMESTAMPTZ NOT NULL,
    started_at      TIMESTAMPTZ,
    ended_at        TIMESTAMPTZ,
    status          VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED'
                        CHECK (status IN ('SCHEDULED', 'ONGOING', 'ENDED', 'CANCELLED')),
    room_url        VARCHAR(1000) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE meeting_participant (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    meeting_id      UUID NOT NULL REFERENCES meeting(id) ON DELETE CASCADE,
    user_id         UUID NOT NULL REFERENCES "user"(id) ON DELETE RESTRICT,
    status          VARCHAR(30) NOT NULL DEFAULT 'INVITED'
                        CHECK (status IN ('INVITED', 'JOINED', 'DECLINED')),
    joined_at       TIMESTAMPTZ,
    left_at         TIMESTAMPTZ,
    CONSTRAINT uq_meeting_participant UNIQUE (meeting_id, user_id)   -- fix #3 (tương tự)
);

CREATE TABLE meeting_transcript (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    meeting_id          UUID NOT NULL UNIQUE REFERENCES meeting(id) ON DELETE CASCADE,
    content             TEXT NOT NULL,
    processing_status   VARCHAR(30) NOT NULL DEFAULT 'PROCESSING'
                            CHECK (processing_status IN ('PROCESSING', 'COMPLETED', 'FAILED')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ============================================================================
-- 3.9 AI ASSISTANT
-- ============================================================================

CREATE TABLE ai_suggestion (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    related_task_id         UUID REFERENCES task(id) ON DELETE SET NULL,
    chat_message_id         UUID REFERENCES chat_message(id) ON DELETE SET NULL,
    meeting_transcript_id   UUID REFERENCES meeting_transcript(id) ON DELETE SET NULL,
    type                    VARCHAR(50) NOT NULL
                                CHECK (type IN ('REQUIREMENT', 'DECISION', 'ACTION_ITEM',
                                                 'BLOCKER', 'DEPENDENCY', 'RISK')),
    title                   VARCHAR(255) NOT NULL,
    description             TEXT NOT NULL,
    source                  VARCHAR(30) NOT NULL
                                CHECK (source IN ('CHAT', 'MEETING')),
    source_reference        VARCHAR(500) NOT NULL,
    status                  VARCHAR(30) NOT NULL DEFAULT 'PENDING'
                                CHECK (status IN ('PENDING', 'ACCEPTED', 'EDITED', 'REJECTED')),
    suggested_assignee      VARCHAR(255),
    suggested_priority      VARCHAR(20),
    suggested_deadline      DATE,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_ai_suggestion_source CHECK (                     -- đúng 1 nguồn (Chat hoặc Meeting)
        (source = 'CHAT' AND chat_message_id IS NOT NULL AND meeting_transcript_id IS NULL) OR
        (source = 'MEETING' AND meeting_transcript_id IS NOT NULL AND chat_message_id IS NULL)
    )
);

CREATE TABLE ai_trace_link (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ai_suggestion_id    UUID NOT NULL REFERENCES ai_suggestion(id) ON DELETE CASCADE,
    task_id             UUID NOT NULL REFERENCES task(id) ON DELETE CASCADE,
    source_type         VARCHAR(30) NOT NULL
                            CHECK (source_type IN ('CHAT', 'MEETING')),
    source_reference    VARCHAR(500) NOT NULL,   -- snapshot bất biến (BR-AI-06), không đổi theo AI_SUGGESTION
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ============================================================================
-- 3.10 NOTIFICATION
-- ============================================================================

CREATE TABLE notification (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES "user"(id) ON DELETE CASCADE,
    type            VARCHAR(50) NOT NULL,
    title           VARCHAR(255) NOT NULL,
    content         TEXT NOT NULL,
    is_read         BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    resource_type   VARCHAR(50),   -- tham chiếu đa hình, không FK cứng
    resource_id     UUID
);

-- ============================================================================
-- 3.13 ACTIVITY LOG
-- ============================================================================

CREATE TABLE activity_log (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES "user"(id) ON DELETE RESTRICT,
    project_id      UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    action          VARCHAR(100) NOT NULL,
    "timestamp"     TIMESTAMPTZ NOT NULL DEFAULT now(),
    resource_type   VARCHAR(50) NOT NULL,  -- tham chiếu đa hình, không FK cứng
    resource_id     UUID NOT NULL
);

-- ============================================================================
-- INDEXES phục vụ các truy vấn thường xuyên (Kanban, Search, Dashboard, AI)
-- ============================================================================

CREATE INDEX idx_project_workspace          ON project(workspace_id);
CREATE INDEX idx_sprint_project              ON sprint(project_id);
CREATE INDEX idx_task_project                ON task(project_id);
CREATE INDEX idx_task_sprint                 ON task(sprint_id);
CREATE INDEX idx_task_status                 ON task(status);
CREATE INDEX idx_subtask_task                ON subtask(task_id);
CREATE INDEX idx_chat_message_project        ON chat_message(project_id);
CREATE INDEX idx_chat_message_task           ON chat_message(task_id);
CREATE INDEX idx_meeting_project             ON meeting(project_id);
CREATE INDEX idx_ai_suggestion_related_task  ON ai_suggestion(related_task_id);
CREATE INDEX idx_ai_suggestion_status        ON ai_suggestion(status);
CREATE INDEX idx_ai_trace_link_task          ON ai_trace_link(task_id);
CREATE INDEX idx_notification_user_unread    ON notification(user_id, is_read);
CREATE INDEX idx_activity_log_project        ON activity_log(project_id);

-- ============================================================================
-- HẾT FILE
-- ============================================================================
