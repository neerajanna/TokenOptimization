-- ============================================================
-- TOKEN UTILIZATION PLATFORM — COMPLETE DATABASE SCHEMA
-- Database: MySQL 8.0
-- ============================================================

CREATE DATABASE IF NOT EXISTS token_platform CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE token_platform;

-- ============================================================
-- AUTH SERVICE DOMAIN
-- ============================================================

CREATE TABLE users (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    email           VARCHAR(255)    NOT NULL UNIQUE,
    username        VARCHAR(100)    NOT NULL UNIQUE,
    password_hash   VARCHAR(255)    NOT NULL,
    full_name       VARCHAR(255),
    avatar_url      VARCHAR(500),
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    is_verified     BOOLEAN         NOT NULL DEFAULT FALSE,
    last_login_at   DATETIME,
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_users_email (email),
    INDEX idx_users_username (username)
) ENGINE=InnoDB;

CREATE TABLE roles (
    id          INT             NOT NULL AUTO_INCREMENT,
    name        VARCHAR(50)     NOT NULL UNIQUE,   -- ROLE_ADMIN, ROLE_USER, ROLE_VIEWER
    description VARCHAR(255),
    PRIMARY KEY (id)
) ENGINE=InnoDB;

CREATE TABLE user_roles (
    user_id     BIGINT  NOT NULL,
    role_id     INT     NOT NULL,
    PRIMARY KEY (user_id, role_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Stored in Redis primarily; this table for audit/recovery
CREATE TABLE refresh_tokens (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    user_id         BIGINT          NOT NULL,
    token_hash      VARCHAR(255)    NOT NULL UNIQUE,
    device_info     VARCHAR(500),
    ip_address      VARCHAR(45),
    expires_at      DATETIME        NOT NULL,
    revoked_at      DATETIME,
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_refresh_tokens_user (user_id),
    INDEX idx_refresh_tokens_hash (token_hash)
) ENGINE=InnoDB;

INSERT INTO roles (name, description) VALUES
    ('ROLE_ADMIN',  'Platform administrator'),
    ('ROLE_USER',   'Regular user with full feature access'),
    ('ROLE_VIEWER', 'Read-only access');

-- ============================================================
-- TEAM SERVICE DOMAIN
-- ============================================================

CREATE TABLE teams (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    name            VARCHAR(150)    NOT NULL,
    slug            VARCHAR(150)    NOT NULL UNIQUE,
    description     TEXT,
    owner_id        BIGINT          NOT NULL,
    monthly_budget  DECIMAL(10,4),              -- USD budget cap
    token_quota     BIGINT,                     -- monthly token quota
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (owner_id) REFERENCES users(id),
    INDEX idx_teams_slug (slug),
    INDEX idx_teams_owner (owner_id)
) ENGINE=InnoDB;

CREATE TABLE team_members (
    id          BIGINT          NOT NULL AUTO_INCREMENT,
    team_id     BIGINT          NOT NULL,
    user_id     BIGINT          NOT NULL,
    role        ENUM('OWNER', 'EDITOR', 'VIEWER') NOT NULL DEFAULT 'VIEWER',
    joined_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_team_member (team_id, user_id),
    FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_team_members_team (team_id),
    INDEX idx_team_members_user (user_id)
) ENGINE=InnoDB;

CREATE TABLE invitations (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    team_id         BIGINT          NOT NULL,
    invited_email   VARCHAR(255)    NOT NULL,
    invite_token    VARCHAR(255)    NOT NULL UNIQUE,
    role            ENUM('EDITOR','VIEWER') NOT NULL DEFAULT 'VIEWER',
    invited_by      BIGINT          NOT NULL,
    expires_at      DATETIME        NOT NULL,
    accepted_at     DATETIME,
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    FOREIGN KEY (invited_by) REFERENCES users(id),
    INDEX idx_invitations_token (invite_token),
    INDEX idx_invitations_email (invited_email)
) ENGINE=InnoDB;

-- ============================================================
-- PROMPT DOMAIN (shared base — owned by prompt-refinement-service)
-- ============================================================

CREATE TABLE prompts (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    user_id         BIGINT          NOT NULL,
    team_id         BIGINT,
    title           VARCHAR(300)    NOT NULL,
    content         LONGTEXT        NOT NULL,
    content_hash    VARCHAR(64)     NOT NULL,       -- SHA-256 for dedup
    is_template     BOOLEAN         NOT NULL DEFAULT FALSE,
    tags            JSON,                            -- ["production","v2"]
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL,
    INDEX idx_prompts_user (user_id),
    INDEX idx_prompts_team (team_id),
    INDEX idx_prompts_hash (content_hash)
) ENGINE=InnoDB;

-- ============================================================
-- TOKEN ANALYZER SERVICE DOMAIN
-- ============================================================

CREATE TABLE tokenizer_models (
    id              INT             NOT NULL AUTO_INCREMENT,
    model_key       VARCHAR(100)    NOT NULL UNIQUE,  -- "gpt-4o", "claude-3-5-sonnet"
    display_name    VARCHAR(200)    NOT NULL,
    provider        VARCHAR(100)    NOT NULL,          -- "OpenAI", "Anthropic", "Google"
    tokenizer_type  VARCHAR(100)    NOT NULL,          -- "cl100k_base", "anthropic", "sentencepiece"
    context_window  INT             NOT NULL,          -- max context tokens
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    INDEX idx_tokenizer_models_key (model_key)
) ENGINE=InnoDB;

CREATE TABLE token_analyses (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    user_id             BIGINT          NOT NULL,
    prompt_id           BIGINT,
    prompt_hash         VARCHAR(64)     NOT NULL,
    original_text       LONGTEXT        NOT NULL,
    prompt_tokens       INT             NOT NULL,
    duplicate_count     INT             NOT NULL DEFAULT 0,
    duplicate_tokens    INT             NOT NULL DEFAULT 0,
    analysis_metadata   JSON,                           -- per-model token counts
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (prompt_id) REFERENCES prompts(id) ON DELETE SET NULL,
    INDEX idx_token_analyses_user (user_id),
    INDEX idx_token_analyses_hash (prompt_hash),
    INDEX idx_token_analyses_created (created_at)
) ENGINE=InnoDB;

CREATE TABLE token_analysis_per_model (
    id              BIGINT  NOT NULL AUTO_INCREMENT,
    analysis_id     BIGINT  NOT NULL,
    model_key       VARCHAR(100) NOT NULL,
    token_count     INT     NOT NULL,
    context_used_pct DECIMAL(5,2),                  -- % of context window used
    PRIMARY KEY (id),
    FOREIGN KEY (analysis_id) REFERENCES token_analyses(id) ON DELETE CASCADE,
    INDEX idx_tapm_analysis (analysis_id)
) ENGINE=InnoDB;

INSERT INTO tokenizer_models (model_key, display_name, provider, tokenizer_type, context_window) VALUES
    ('gpt-4o',              'GPT-4o',               'OpenAI',    'cl100k_base',    128000),
    ('gpt-4o-mini',         'GPT-4o Mini',           'OpenAI',    'cl100k_base',    128000),
    ('gpt-3.5-turbo',       'GPT-3.5 Turbo',         'OpenAI',    'cl100k_base',    16385),
    ('claude-3-5-sonnet',   'Claude 3.5 Sonnet',     'Anthropic', 'anthropic',      200000),
    ('claude-3-haiku',      'Claude 3 Haiku',         'Anthropic', 'anthropic',      200000),
    ('gemini-1-5-pro',      'Gemini 1.5 Pro',         'Google',    'sentencepiece',  1000000),
    ('gemini-1-5-flash',    'Gemini 1.5 Flash',       'Google',    'sentencepiece',  1000000);

-- ============================================================
-- COST ESTIMATOR SERVICE DOMAIN
-- ============================================================

CREATE TABLE model_pricing (
    id                      BIGINT          NOT NULL AUTO_INCREMENT,
    model_key               VARCHAR(100)    NOT NULL UNIQUE,
    input_price_per_1m      DECIMAL(10,6)   NOT NULL,   -- USD per 1M input tokens
    output_price_per_1m     DECIMAL(10,6)   NOT NULL,   -- USD per 1M output tokens
    cached_input_price      DECIMAL(10,6),              -- some models have cached pricing
    currency                VARCHAR(3)      NOT NULL DEFAULT 'USD',
    effective_from          DATE            NOT NULL,
    effective_to            DATE,
    is_current              BOOLEAN         NOT NULL DEFAULT TRUE,
    updated_at              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_model_pricing_key (model_key),
    INDEX idx_model_pricing_current (is_current)
) ENGINE=InnoDB;

CREATE TABLE cost_estimations (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    user_id             BIGINT          NOT NULL,
    analysis_id         BIGINT,
    prompt_tokens       INT             NOT NULL,
    estimated_output    INT             NOT NULL DEFAULT 0,
    model_key           VARCHAR(100)    NOT NULL,
    input_cost          DECIMAL(10,6)   NOT NULL,
    output_cost         DECIMAL(10,6)   NOT NULL,
    total_cost          DECIMAL(10,6)   NOT NULL,
    currency            VARCHAR(3)      NOT NULL DEFAULT 'USD',
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (analysis_id) REFERENCES token_analyses(id) ON DELETE SET NULL,
    INDEX idx_cost_estimations_user (user_id),
    INDEX idx_cost_estimations_model (model_key),
    INDEX idx_cost_estimations_created (created_at)
) ENGINE=InnoDB;

CREATE TABLE budget_alerts (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    user_id         BIGINT,
    team_id         BIGINT,
    alert_type      ENUM('USER','TEAM') NOT NULL,
    threshold_usd   DECIMAL(10,4)   NOT NULL,
    period          ENUM('DAILY','MONTHLY') NOT NULL,
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    last_triggered  DATETIME,
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE
) ENGINE=InnoDB;

INSERT INTO model_pricing (model_key, input_price_per_1m, output_price_per_1m, effective_from) VALUES
    ('gpt-4o',            5.000000,  15.000000,  '2024-05-13'),
    ('gpt-4o-mini',       0.150000,   0.600000,  '2024-07-18'),
    ('gpt-3.5-turbo',     0.500000,   1.500000,  '2024-01-01'),
    ('claude-3-5-sonnet', 3.000000,  15.000000,  '2024-06-20'),
    ('claude-3-haiku',    0.250000,   1.250000,  '2024-03-13'),
    ('gemini-1-5-pro',    3.500000,  10.500000,  '2024-05-15'),
    ('gemini-1-5-flash',  0.350000,   1.050000,  '2024-05-15');

-- ============================================================
-- PROMPT REFINEMENT SERVICE DOMAIN
-- ============================================================

CREATE TABLE prompt_refinements (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    user_id             BIGINT          NOT NULL,
    prompt_id           BIGINT,
    original_text       LONGTEXT        NOT NULL,
    refined_text        LONGTEXT        NOT NULL,
    original_tokens     INT             NOT NULL,
    refined_tokens      INT             NOT NULL,
    tokens_saved        INT             NOT NULL,
    savings_percent     DECIMAL(5,2)    NOT NULL,
    efficiency_score    INT             NOT NULL,   -- 0-100
    refinement_options  JSON,                       -- {dedup, compress, removeFiller}
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (prompt_id) REFERENCES prompts(id) ON DELETE SET NULL,
    INDEX idx_refinements_user (user_id),
    INDEX idx_refinements_created (created_at)
) ENGINE=InnoDB;

CREATE TABLE refinement_suggestions (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    refinement_id   BIGINT          NOT NULL,
    suggestion_type ENUM('DUPLICATE','COMPRESSION','FILLER','RESTRUCTURE') NOT NULL,
    description     TEXT            NOT NULL,
    original_text   TEXT,
    suggested_text  TEXT,
    tokens_saved    INT             NOT NULL DEFAULT 0,
    applied         BOOLEAN         NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id),
    FOREIGN KEY (refinement_id) REFERENCES prompt_refinements(id) ON DELETE CASCADE,
    INDEX idx_suggestions_refinement (refinement_id)
) ENGINE=InnoDB;

-- ============================================================
-- HISTORY SERVICE DOMAIN
-- ============================================================

CREATE TABLE prompt_versions (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    prompt_id       BIGINT          NOT NULL,
    version_number  INT             NOT NULL,
    content         LONGTEXT        NOT NULL,
    content_hash    VARCHAR(64)     NOT NULL,
    token_count     INT,
    label           VARCHAR(100),                   -- "production", "v2-optimized"
    change_summary  VARCHAR(500),                   -- "Removed duplicates, compressed context"
    created_by      BIGINT          NOT NULL,
    source          ENUM('MANUAL','REFINEMENT','RESTORE') NOT NULL DEFAULT 'MANUAL',
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_prompt_version (prompt_id, version_number),
    FOREIGN KEY (prompt_id) REFERENCES prompts(id) ON DELETE CASCADE,
    FOREIGN KEY (created_by) REFERENCES users(id),
    INDEX idx_versions_prompt (prompt_id),
    INDEX idx_versions_created (created_at)
) ENGINE=InnoDB;

CREATE TABLE version_tags (
    id          BIGINT          NOT NULL AUTO_INCREMENT,
    version_id  BIGINT          NOT NULL,
    tag         VARCHAR(100)    NOT NULL,
    tagged_by   BIGINT          NOT NULL,
    tagged_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (version_id) REFERENCES prompt_versions(id) ON DELETE CASCADE,
    FOREIGN KEY (tagged_by) REFERENCES users(id)
) ENGINE=InnoDB;

-- ============================================================
-- ANALYTICS SERVICE DOMAIN
-- ============================================================

CREATE TABLE analytics_events (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    user_id         BIGINT          NOT NULL,
    team_id         BIGINT,
    event_type      VARCHAR(100)    NOT NULL,        -- TOKEN_ANALYZED, COST_ESTIMATED, PROMPT_REFINED
    model_key       VARCHAR(100),
    token_count     INT,
    cost_usd        DECIMAL(10,6),
    tokens_saved    INT,
    metadata        JSON,
    occurred_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_events_user (user_id),
    INDEX idx_events_team (team_id),
    INDEX idx_events_type (event_type),
    INDEX idx_events_occurred (occurred_at),
    INDEX idx_events_model (model_key)
) ENGINE=InnoDB;

CREATE TABLE usage_summaries (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    user_id             BIGINT,
    team_id             BIGINT,
    summary_type        ENUM('USER','TEAM') NOT NULL,
    period_date         DATE            NOT NULL,           -- day-level granularity
    total_analyses      INT             NOT NULL DEFAULT 0,
    total_tokens        BIGINT          NOT NULL DEFAULT 0,
    total_cost_usd      DECIMAL(12,6)   NOT NULL DEFAULT 0,
    total_refinements   INT             NOT NULL DEFAULT 0,
    total_tokens_saved  BIGINT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_usage_summary (user_id, team_id, summary_type, period_date),
    INDEX idx_usage_user_period (user_id, period_date),
    INDEX idx_usage_team_period (team_id, period_date)
) ENGINE=InnoDB;

CREATE TABLE report_snapshots (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    user_id         BIGINT          NOT NULL,
    report_type     VARCHAR(100)    NOT NULL,
    period_start    DATE            NOT NULL,
    period_end      DATE            NOT NULL,
    report_data     LONGTEXT        NOT NULL,    -- JSON snapshot
    format          ENUM('JSON','CSV') NOT NULL DEFAULT 'JSON',
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_reports_user (user_id),
    INDEX idx_reports_created (created_at)
) ENGINE=InnoDB;

-- ============================================================
-- VIEWS FOR ANALYTICS QUERIES
-- ============================================================

CREATE OR REPLACE VIEW vw_daily_usage AS
SELECT
    DATE(ae.occurred_at)        AS usage_date,
    ae.user_id,
    ae.team_id,
    ae.model_key,
    COUNT(*)                    AS event_count,
    SUM(ae.token_count)         AS total_tokens,
    SUM(ae.cost_usd)            AS total_cost,
    SUM(ae.tokens_saved)        AS total_saved
FROM analytics_events ae
GROUP BY DATE(ae.occurred_at), ae.user_id, ae.team_id, ae.model_key;

CREATE OR REPLACE VIEW vw_model_usage_stats AS
SELECT
    model_key,
    COUNT(*)                AS total_uses,
    SUM(token_count)        AS total_tokens,
    AVG(token_count)        AS avg_tokens,
    SUM(cost_usd)           AS total_cost,
    MAX(occurred_at)        AS last_used
FROM analytics_events
WHERE event_type = 'TOKEN_ANALYZED'
GROUP BY model_key;

CREATE OR REPLACE VIEW vw_team_cost_summary AS
SELECT
    t.id            AS team_id,
    t.name          AS team_name,
    t.monthly_budget,
    SUM(ce.total_cost) AS current_month_cost,
    COUNT(ce.id)       AS total_estimations,
    (SUM(ce.total_cost) / NULLIF(t.monthly_budget, 0)) * 100 AS budget_used_pct
FROM teams t
LEFT JOIN cost_estimations ce ON ce.user_id IN (
    SELECT user_id FROM team_members WHERE team_id = t.id
)
WHERE MONTH(ce.created_at) = MONTH(CURRENT_DATE)
  AND YEAR(ce.created_at)  = YEAR(CURRENT_DATE)
GROUP BY t.id, t.name, t.monthly_budget;

-- ============================================================
-- SAVED TEMPLATES DOMAIN
-- ============================================================
-- First-class reusable prompt templates with typed variables.
-- Distinct from prompts (which are user-authored one-offs);
-- templates are curated, parameterised, and shareable.

CREATE TABLE saved_templates (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    user_id         BIGINT          NOT NULL,               -- template author
    team_id         BIGINT,                                 -- NULL = personal template
    name            VARCHAR(300)    NOT NULL,
    description     TEXT,
    content         LONGTEXT        NOT NULL,               -- body with {{VAR}} placeholders
    content_hash    VARCHAR(64)     NOT NULL,               -- SHA-256 of content
    category        VARCHAR(100)    NOT NULL DEFAULT 'GENERAL',
                                                            -- CODE_REVIEW | SUMMARIZATION |
                                                            -- TRANSLATION | ANALYSIS | GENERAL
    visibility      ENUM('PRIVATE','TEAM','PUBLIC')
                                    NOT NULL DEFAULT 'PRIVATE',
    base_token_count INT            NOT NULL DEFAULT 0,     -- token count with vars as empty strings
    use_count       INT             NOT NULL DEFAULT 0,
    avg_token_count INT             NOT NULL DEFAULT 0,     -- rolling avg over actual renders
    is_archived     BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id)  REFERENCES users(id)  ON DELETE CASCADE,
    FOREIGN KEY (team_id)  REFERENCES teams(id)  ON DELETE SET NULL,
    INDEX idx_templates_user       (user_id),
    INDEX idx_templates_team       (team_id),
    INDEX idx_templates_category   (category),
    INDEX idx_templates_visibility (visibility),
    INDEX idx_templates_hash       (content_hash)
) ENGINE=InnoDB;

-- Variable definitions for a template's {{PLACEHOLDER}} tokens
CREATE TABLE template_variables (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    template_id     BIGINT          NOT NULL,
    variable_key    VARCHAR(100)    NOT NULL,               -- matches {{KEY}} in content
    display_name    VARCHAR(200)    NOT NULL,
    description     VARCHAR(500),
    default_value   TEXT,                                   -- pre-filled default; NULL = no default
    is_required     BOOLEAN         NOT NULL DEFAULT TRUE,
    sort_order      INT             NOT NULL DEFAULT 0,     -- UI render order
    PRIMARY KEY (id),
    UNIQUE KEY uq_template_variable (template_id, variable_key),
    FOREIGN KEY (template_id) REFERENCES saved_templates(id) ON DELETE CASCADE,
    INDEX idx_tv_template (template_id)
) ENGINE=InnoDB;

-- Immutable log of every time a template is rendered and used
CREATE TABLE template_usage_log (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    template_id         BIGINT          NOT NULL,
    user_id             BIGINT          NOT NULL,
    team_id             BIGINT,
    variables_supplied  JSON            NOT NULL,           -- {"KEY": "value", ...}
    rendered_token_count INT            NOT NULL,           -- token count of the rendered output
    model_key           VARCHAR(100),                       -- model it was sent to, if known
    used_at             DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (template_id) REFERENCES saved_templates(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id)     REFERENCES users(id)           ON DELETE CASCADE,
    INDEX idx_tul_template (template_id),
    INDEX idx_tul_user     (user_id),
    INDEX idx_tul_used_at  (used_at)
) ENGINE=InnoDB;

-- ============================================================
-- OPTIMIZATION HISTORY DOMAIN
-- ============================================================
-- Immutable audit trail of every optimisation action taken on
-- any prompt (analyse → refine → compress → restore).
-- Complements prompt_refinements (which stores full before/after
-- text); this table is the lightweight, queryable timeline.

CREATE TABLE optimization_history (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    user_id         BIGINT          NOT NULL,
    team_id         BIGINT,
    prompt_id       BIGINT,                                 -- NULL if prompt was ad-hoc (not saved)
    refinement_id   BIGINT,                                 -- FK to prompt_refinements when action=REFINE
    action_type     ENUM(
                        'ANALYZE',      -- token count run
                        'REFINE',       -- full refinement pass
                        'COMPRESS',     -- context compression only
                        'DEDUPLICATE',  -- dedup pass only
                        'FILLER_REMOVE',-- filler phrase removal only
                        'RESTORE'       -- version rolled back
                    )                   NOT NULL,
    before_tokens   INT             NOT NULL,
    after_tokens    INT             NOT NULL,
    tokens_delta    INT
        GENERATED ALWAYS AS (before_tokens - after_tokens) STORED NOT NULL,
                                                            -- positive = saved, negative = grew
    savings_percent DECIMAL(5,2)    NOT NULL DEFAULT 0.00,
    model_key       VARCHAR(100),                           -- model used for this optimisation
    notes           VARCHAR(500),
    occurred_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id)       REFERENCES users(id)             ON DELETE CASCADE,
    FOREIGN KEY (team_id)       REFERENCES teams(id)             ON DELETE SET NULL,
    FOREIGN KEY (prompt_id)     REFERENCES prompts(id)           ON DELETE SET NULL,
    FOREIGN KEY (refinement_id) REFERENCES prompt_refinements(id) ON DELETE SET NULL,
    INDEX idx_opt_history_user      (user_id),
    INDEX idx_opt_history_team      (team_id),
    INDEX idx_opt_history_prompt    (prompt_id),
    INDEX idx_opt_history_action    (action_type),
    INDEX idx_opt_history_occurred  (occurred_at)
) ENGINE=InnoDB;

-- ============================================================
-- SUPPLEMENTARY ANALYTICAL VIEWS
-- ============================================================

-- Top templates by usage within the last 30 days
CREATE OR REPLACE VIEW vw_top_templates AS
SELECT
    st.id,
    st.name,
    st.category,
    st.visibility,
    u.username          AS author,
    t.name              AS team_name,
    COUNT(tul.id)       AS uses_last_30d,
    AVG(tul.rendered_token_count) AS avg_rendered_tokens,
    st.use_count        AS lifetime_uses
FROM saved_templates st
JOIN users u            ON u.id  = st.user_id
LEFT JOIN teams t       ON t.id  = st.team_id
LEFT JOIN template_usage_log tul
    ON tul.template_id  = st.id
   AND tul.used_at      >= DATE_SUB(NOW(), INTERVAL 30 DAY)
WHERE st.is_archived = FALSE
GROUP BY st.id, st.name, st.category, st.visibility,
         u.username, t.name, st.use_count
ORDER BY uses_last_30d DESC;

-- Per-prompt cumulative optimisation savings
CREATE OR REPLACE VIEW vw_prompt_savings_summary AS
SELECT
    p.id                            AS prompt_id,
    p.title,
    p.user_id,
    COUNT(oh.id)                    AS total_optimizations,
    SUM(oh.tokens_delta)            AS total_tokens_saved,
    MAX(oh.before_tokens)           AS peak_token_count,
    MIN(oh.after_tokens)            AS best_token_count,
    MAX(oh.occurred_at)             AS last_optimized_at
FROM prompts p
LEFT JOIN optimization_history oh ON oh.prompt_id = p.id
GROUP BY p.id, p.title, p.user_id;

-- 30-day optimisation activity per user
CREATE OR REPLACE VIEW vw_user_optimization_activity AS
SELECT
    oh.user_id,
    u.username,
    oh.action_type,
    COUNT(*)                        AS action_count,
    SUM(oh.tokens_delta)            AS total_tokens_saved,
    AVG(oh.savings_percent)         AS avg_savings_pct
FROM optimization_history oh
JOIN users u ON u.id = oh.user_id
WHERE oh.occurred_at >= DATE_SUB(NOW(), INTERVAL 30 DAY)
GROUP BY oh.user_id, u.username, oh.action_type
ORDER BY oh.user_id, action_count DESC;
