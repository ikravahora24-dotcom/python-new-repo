CREATE TABLE IF NOT EXISTS media_files (
    id VARCHAR(64) PRIMARY KEY,
    original_name VARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NOT NULL,
    folder VARCHAR(32) NOT NULL,
    relative_path VARCHAR(512) NOT NULL,
    media_type VARCHAR(32) NOT NULL,
    extension VARCHAR(20) NOT NULL,
    mime_type VARCHAR(120),
    file_size BIGINT NOT NULL,
    sha256 VARCHAR(64),
    duration_seconds DOUBLE PRECISION,
    sample_rate INTEGER,
    channels INTEGER,
    width INTEGER,
    height INTEGER,
    codec_name VARCHAR(64),
    bitrate BIGINT,
    source_file_id VARCHAR(64),
    notes TEXT,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_media_files_folder ON media_files(folder);
CREATE INDEX IF NOT EXISTS idx_media_files_type ON media_files(media_type);
CREATE INDEX IF NOT EXISTS idx_media_files_sha256 ON media_files(sha256);
CREATE INDEX IF NOT EXISTS idx_media_files_created ON media_files(created_at);

CREATE TABLE IF NOT EXISTS processing_jobs (
    id VARCHAR(64) PRIMARY KEY,
    job_type VARCHAR(40) NOT NULL,
    status VARCHAR(24) NOT NULL,
    progress INTEGER NOT NULL DEFAULT 0,
    source_file_id VARCHAR(64),
    output_file_id VARCHAR(64),
    source_name VARCHAR(255),
    output_name VARCHAR(255),
    parameters_json TEXT,
    message TEXT,
    error_details TEXT,
    created_at TIMESTAMP NOT NULL,
    started_at TIMESTAMP,
    completed_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_processing_jobs_status ON processing_jobs(status);
CREATE INDEX IF NOT EXISTS idx_processing_jobs_created ON processing_jobs(created_at);

CREATE TABLE IF NOT EXISTS ai_task_results (
    id VARCHAR(64) PRIMARY KEY,
    task_type VARCHAR(40) NOT NULL,
    source_file_id VARCHAR(64),
    provider VARCHAR(64) NOT NULL,
    model_name VARCHAR(120),
    language VARCHAR(32),
    input_excerpt TEXT,
    result_text TEXT,
    srt_content TEXT,
    vtt_content TEXT,
    export_file_id VARCHAR(64),
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_ai_task_results_created ON ai_task_results(created_at);

CREATE TABLE IF NOT EXISTS app_settings (
    setting_key VARCHAR(120) PRIMARY KEY,
    setting_value TEXT NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
