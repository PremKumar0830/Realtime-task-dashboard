CREATE TABLE IF NOT EXISTS tasks (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    task_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    priority_weight INTEGER NOT NULL,
    payload TEXT,
    retry_count INTEGER NOT NULL DEFAULT 0,
    max_retries INTEGER NOT NULL DEFAULT 3,
    worker_id VARCHAR(100),
    error_code VARCHAR(80),
    error_message TEXT,
    scheduled_at TIMESTAMP WITH TIME ZONE NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Composite index optimized for worker polling query:
-- WHERE status IN ('PENDING', 'RETRY_SCHEDULED') AND scheduled_at <= :now
-- ORDER BY priority_weight DESC, scheduled_at ASC
CREATE INDEX IF NOT EXISTS idx_tasks_status_priority_scheduled
    ON tasks (status, priority_weight DESC, scheduled_at ASC);

-- Composite index for dashboard filtering & stale worker recovery
CREATE INDEX IF NOT EXISTS idx_tasks_status_updated
    ON tasks (status, updated_at DESC);

CREATE TABLE IF NOT EXISTS task_execution_logs (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    attempt_number INTEGER NOT NULL,
    worker_id VARCHAR(100) NOT NULL,
    outcome VARCHAR(30) NOT NULL,
    message TEXT,
    duration_ms BIGINT,
    executed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_execution_logs_task_id
    ON task_execution_logs (task_id, executed_at DESC);
