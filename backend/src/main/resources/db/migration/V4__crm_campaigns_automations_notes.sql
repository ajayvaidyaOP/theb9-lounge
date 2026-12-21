-- =====================================================================
-- THE B9 LOUNGE – CRM expansion
--
-- Adds the pieces a real CRM needs on top of the existing customer /
-- loyalty / feedback tables:
--   * customer_notes           staff notes + logged interactions
--   * campaigns / campaign_recipients   segmented marketing sends
--   * crm_automations / crm_automation_runs   birthday, anniversary,
--                              win-back and custom automated journeys
--   * customer_visits.order_id index + repeat-visit helper columns
--   * CRM_* permissions
-- =====================================================================

-- ---------------------------------------------------------------------
-- Customer notes / interaction log
-- ---------------------------------------------------------------------
CREATE TABLE customer_notes (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id   BIGINT       NOT NULL,
    note_type     VARCHAR(30)  NOT NULL DEFAULT 'NOTE',
    content       VARCHAR(2000) NOT NULL,
    created_by    BIGINT,
    created_by_name VARCHAR(150),
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_cnote_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE,
    CONSTRAINT fk_cnote_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_cnote_customer ON customer_notes (customer_id, created_at);

-- ---------------------------------------------------------------------
-- Campaigns
-- ---------------------------------------------------------------------
CREATE TABLE campaigns (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    name              VARCHAR(150) NOT NULL,
    channel           VARCHAR(20)  NOT NULL DEFAULT 'WHATSAPP',
    status            VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    segment           VARCHAR(30),
    min_spend         DECIMAL(12,2),
    min_visits        INT,
    dormant_days      INT,
    vip_only          BOOLEAN      NOT NULL DEFAULT 0,
    consent_required  BOOLEAN      NOT NULL DEFAULT 1,
    subject           VARCHAR(200),
    message           VARCHAR(2000) NOT NULL,
    scheduled_at      DATETIME(6),
    sent_at           DATETIME(6),
    total_recipients  INT          NOT NULL DEFAULT 0,
    sent_count        INT          NOT NULL DEFAULT 0,
    failed_count      INT          NOT NULL DEFAULT 0,
    created_by        BIGINT,
    created_by_name   VARCHAR(150),
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_campaign_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_campaign_status ON campaigns (status, created_at);

CREATE TABLE campaign_recipients (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    campaign_id   BIGINT       NOT NULL,
    customer_id   BIGINT       NOT NULL,
    customer_name VARCHAR(150),
    mobile        VARCHAR(20),
    email         VARCHAR(150),
    status        VARCHAR(20)  NOT NULL DEFAULT 'QUEUED',
    rendered      VARCHAR(2000),
    error         VARCHAR(300),
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_crecipient_campaign FOREIGN KEY (campaign_id) REFERENCES campaigns(id) ON DELETE CASCADE,
    CONSTRAINT fk_crecipient_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE
);
CREATE INDEX idx_crecipient_campaign ON campaign_recipients (campaign_id, status);
CREATE INDEX idx_crecipient_customer ON campaign_recipients (customer_id);

-- ---------------------------------------------------------------------
-- Automations (birthday, anniversary, win-back, etc.)
-- ---------------------------------------------------------------------
CREATE TABLE crm_automations (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    name              VARCHAR(150) NOT NULL,
    trigger_type      VARCHAR(30)  NOT NULL,
    channel           VARCHAR(20)  NOT NULL DEFAULT 'WHATSAPP',
    template          VARCHAR(2000) NOT NULL,
    bonus_points      INT          NOT NULL DEFAULT 0,
    days_before       INT          NOT NULL DEFAULT 0,
    dormant_days      INT,
    status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    consent_required  BOOLEAN      NOT NULL DEFAULT 1,
    last_run_at       DATETIME(6),
    created_by        BIGINT,
    created_by_name   VARCHAR(150),
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_automation_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_automation_trigger ON crm_automations (trigger_type, status);

CREATE TABLE crm_automation_runs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    automation_id   BIGINT       NOT NULL,
    customer_id     BIGINT       NOT NULL,
    customer_name   VARCHAR(150),
    channel         VARCHAR(20),
    status          VARCHAR(20)  NOT NULL DEFAULT 'SENT',
    message         VARCHAR(2000),
    points_awarded  INT          NOT NULL DEFAULT 0,
    run_key         VARCHAR(120) NOT NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_automation_run_automation FOREIGN KEY (automation_id) REFERENCES crm_automations(id) ON DELETE CASCADE,
    CONSTRAINT fk_automation_run_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE,
    CONSTRAINT uk_automation_run_key UNIQUE (run_key)
);
CREATE INDEX idx_automation_run_automation ON crm_automation_runs (automation_id, created_at);
CREATE INDEX idx_automation_run_customer ON crm_automation_runs (customer_id, created_at);

-- ---------------------------------------------------------------------
-- CRM permissions
-- ---------------------------------------------------------------------
INSERT INTO permissions (code, name, module, description) VALUES
('CRM_AUTOMATION_MANAGE', 'Manage CRM automations', 'CRM', 'Create, edit, pause and run birthday / anniversary / win-back automations'),
('CRM_CAMPAIGN_MANAGE', 'Manage CRM campaigns', 'CRM', 'Create, send and track segmented marketing campaigns'),
('CRM_DATA_MANAGE', 'Manage CRM data', 'CRM', 'Merge duplicate customers and recalculate segments');

-- Owner & super admin get the new permissions automatically (existing wildcard grants
-- were applied at seed time, so grant explicitly for those two roles).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code IN ('OWNER', 'SUPER_ADMIN')
  AND p.code IN ('CRM_AUTOMATION_MANAGE', 'CRM_CAMPAIGN_MANAGE', 'CRM_DATA_MANAGE');

-- General manager: full CRM campaign + automation control.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code IN ('GENERAL_MANAGER', 'RESTAURANT_MANAGER')
  AND p.code IN ('CRM_AUTOMATION_MANAGE', 'CRM_CAMPAIGN_MANAGE', 'CRM_DATA_MANAGE');

-- ---------------------------------------------------------------------
-- CRM automation / campaign settings
-- ---------------------------------------------------------------------
INSERT INTO restaurant_settings (setting_key, setting_value, value_type, category, description, is_public) VALUES
('crm.automation_enabled', 'true', 'BOOLEAN', 'CRM', 'Run scheduled CRM automations (birthdays, anniversaries, win-back)', 0),
('crm.birthday_bonus_points', '100', 'INTEGER', 'CRM', 'Loyalty bonus points on a guest birthday', 0),
('crm.anniversary_bonus_points', '200', 'INTEGER', 'CRM', 'Loyalty bonus points on a guest anniversary', 0),
('crm.winback_dormant_days', '60', 'INTEGER', 'CRM', 'Days after last visit before a guest counts as dormant', 0),
('crm.campaign_batch_size', '50', 'INTEGER', 'CRM', 'Maximum recipients processed per campaign send', 0);

INSERT INTO demo_seed_markers (seed_key, description, record_count) VALUES
('V4_CRM_EXPANSION', 'CRM notes, campaigns, recipients, automations and runs.', 7);
