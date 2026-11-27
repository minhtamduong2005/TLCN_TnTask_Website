-- V11__meeting_recording.sql
-- Ghi âm cuộc họp → transcript tự động → AI chạy nền (FR-MEET-05, BR-MEET-02, FR-AI-06, FR-AI-07).
-- Chỉ THÊM bảng/cột/giá trị (tương thích ngược một phiên bản: image cũ vẫn chạy được trên schema này).

-- Mỗi lần một người vào phòng (có đồng ý ghi âm) = một file. Là dữ liệu tạm: xoá sau khi tạo xong biên bản.
-- user_id ON DELETE CASCADE: không được chặn xoá user như meeting_participant (#47).
CREATE TABLE meeting_audio (
    id                   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    meeting_id           UUID         NOT NULL REFERENCES meeting(id) ON DELETE CASCADE,
    user_id              UUID         NOT NULL REFERENCES "user"(id) ON DELETE CASCADE,
    file_path            VARCHAR(500) NOT NULL,   -- tương đối so với app.meeting-audio.dir, tên do server sinh
    mime_type            VARCHAR(50)  NOT NULL,
    size_bytes           BIGINT       NOT NULL CHECK (size_bytes > 0),
    recording_started_at TIMESTAMPTZ  NOT NULL,   -- giờ client lúc bắt đầu ghi
    duration_ms          BIGINT       NOT NULL CHECK (duration_ms >= 0),
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_meeting_audio_meeting ON meeting_audio (meeting_id);
CREATE INDEX idx_meeting_audio_user ON meeting_audio (user_id);

-- Nguồn biên bản và trạng thái bước AI.
ALTER TABLE meeting_transcript
    ADD COLUMN source VARCHAR(20) NOT NULL DEFAULT 'MANUAL'
        CHECK (source IN ('MANUAL', 'AUDIO')),
    ADD COLUMN ai_status VARCHAR(20) NOT NULL DEFAULT 'NONE'
        CHECK (ai_status IN ('NONE', 'RUNNING', 'DONE', 'FAILED')),
    ADD COLUMN error_message TEXT,
    -- Lúc job nền bắt đầu bước hiện tại (để phát hiện job treo sau khi server khởi động lại)
    ADD COLUMN processing_started_at TIMESTAMPTZ;

-- NO_DATA: không có ghi âm nào để tạo biên bản (FR-AI-07).
-- Xoá mọi CHECK cũ trên processing_status (tên do Postgres tự sinh ở V1, không giả định tên).
DO $$
DECLARE c RECORD;
BEGIN
    FOR c IN
        SELECT conname FROM pg_constraint
        WHERE conrelid = 'meeting_transcript'::regclass
          AND contype = 'c'
          AND pg_get_constraintdef(oid) LIKE '%processing_status%'
    LOOP
        EXECUTE format('ALTER TABLE meeting_transcript DROP CONSTRAINT %I', c.conname);
    END LOOP;
END $$;
ALTER TABLE meeting_transcript ADD CONSTRAINT meeting_transcript_processing_status_check
    CHECK (processing_status IN ('PROCESSING', 'COMPLETED', 'FAILED', 'NO_DATA'));
