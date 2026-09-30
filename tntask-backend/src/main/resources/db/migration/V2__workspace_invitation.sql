-- ============================================================================
-- TnTask — Migration V2: Workspace Invitation
-- Hỗ trợ FR-WS-06 (Mời thành viên vào Workspace qua email) và FR-WS-07 (Chấp nhận / Từ chối lời mời)
-- ============================================================================

CREATE TABLE workspace_invitation (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id    UUID NOT NULL REFERENCES workspace(id) ON DELETE CASCADE,
    email           VARCHAR(255) NOT NULL,
    role            VARCHAR(30) NOT NULL
                        CHECK (role IN ('PROJECT_MANAGER', 'PROJECT_MEMBER')),
    status          VARCHAR(30) NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'EXPIRED')),
    token           VARCHAR(255) UNIQUE NOT NULL,
    invited_by      UUID NOT NULL REFERENCES "user"(id) ON DELETE CASCADE,
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_workspace_invitation_email ON workspace_invitation(email);
CREATE INDEX idx_workspace_invitation_token ON workspace_invitation(token);
CREATE INDEX idx_workspace_invitation_workspace ON workspace_invitation(workspace_id);
