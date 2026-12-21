-- =====================================================================
-- THE B9 LOUNGE – Premium Hospitality Management System
-- Flyway V1: Initial relational schema (MySQL 8+, H2 MySQL-mode compatible)
-- =====================================================================

-- ---------------------------------------------------------------------
-- Identity & access
-- ---------------------------------------------------------------------
CREATE TABLE roles (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(50)  NOT NULL,
    name            VARCHAR(100) NOT NULL,
    description     VARCHAR(255),
    is_system       BOOLEAN       NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_roles_code UNIQUE (code)
);

CREATE TABLE permissions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(100) NOT NULL,
    name            VARCHAR(150) NOT NULL,
    module          VARCHAR(60)  NOT NULL,
    description     VARCHAR(255),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_permissions_code UNIQUE (code)
);

CREATE TABLE role_permissions (
    role_id         BIGINT NOT NULL,
    permission_id   BIGINT NOT NULL,
    PRIMARY KEY (role_id, permission_id),
    CONSTRAINT fk_rp_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE,
    CONSTRAINT fk_rp_permission FOREIGN KEY (permission_id) REFERENCES permissions(id) ON DELETE CASCADE
);

CREATE TABLE users (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    username              VARCHAR(80)  NOT NULL,
    email                 VARCHAR(150) NOT NULL,
    password_hash         VARCHAR(255) NOT NULL,
    full_name             VARCHAR(150) NOT NULL,
    phone                 VARCHAR(30),
    role_id               BIGINT       NOT NULL,
    is_active             BOOLEAN       NOT NULL DEFAULT 1,
    is_account_locked     BOOLEAN       NOT NULL DEFAULT 0,
    failed_login_attempts INT          NOT NULL DEFAULT 0,
    last_login_at         DATETIME(6),
    last_login_ip         VARCHAR(64),
    must_change_password  BOOLEAN       NOT NULL DEFAULT 0,
    created_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles(id)
);
CREATE INDEX idx_users_role ON users (role_id);
CREATE INDEX idx_users_active ON users (is_active);

CREATE TABLE refresh_tokens (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    token_hash      VARCHAR(128) NOT NULL,
    device_info     VARCHAR(255),
    ip_address      VARCHAR(64),
    expires_at      DATETIME(6)  NOT NULL,
    revoked_at      DATETIME(6),
    replaced_by     BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX idx_refresh_user ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_expires ON refresh_tokens (expires_at);

CREATE TABLE password_reset_tokens (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    token_hash      VARCHAR(128) NOT NULL,
    expires_at      DATETIME(6)  NOT NULL,
    used_at         DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_pwd_reset_hash UNIQUE (token_hash),
    CONSTRAINT fk_pwd_reset_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE login_history (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT,
    username        VARCHAR(80)  NOT NULL,
    success         BOOLEAN       NOT NULL,
    failure_reason  VARCHAR(150),
    ip_address      VARCHAR(64),
    user_agent      VARCHAR(255),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_login_history_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_login_history_user ON login_history (user_id, created_at);
CREATE INDEX idx_login_history_username ON login_history (username, created_at);

CREATE TABLE user_activity_logs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT,
    activity        VARCHAR(120) NOT NULL,
    entity_type     VARCHAR(80),
    entity_id       VARCHAR(80),
    details         VARCHAR(1000),
    ip_address      VARCHAR(64),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_user_activity_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_user_activity_user ON user_activity_logs (user_id, created_at);

CREATE TABLE staff_profiles (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    employee_code   VARCHAR(30)  NOT NULL,
    designation     VARCHAR(100),
    department      VARCHAR(80),
    date_of_joining DATE,
    monthly_salary  DECIMAL(12,2),
    address         VARCHAR(255),
    emergency_contact VARCHAR(120),
    bank_account    VARCHAR(60),
    is_on_duty      BOOLEAN       NOT NULL DEFAULT 0,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_staff_user UNIQUE (user_id),
    CONSTRAINT uk_staff_emp_code UNIQUE (employee_code),
    CONSTRAINT fk_staff_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- ---------------------------------------------------------------------
-- Restaurant configuration
-- ---------------------------------------------------------------------
CREATE TABLE restaurant_settings (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    setting_key     VARCHAR(100) NOT NULL,
    setting_value   TEXT,
    value_type      VARCHAR(20)  NOT NULL DEFAULT 'STRING',
    category        VARCHAR(60)  NOT NULL DEFAULT 'GENERAL',
    description     VARCHAR(255),
    is_public       BOOLEAN       NOT NULL DEFAULT 0,
    updated_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_settings_key UNIQUE (setting_key),
    CONSTRAINT fk_settings_user FOREIGN KEY (updated_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE tax_categories (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(50)  NOT NULL,
    name            VARCHAR(100) NOT NULL,
    rate_percent    DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    applies_to      VARCHAR(30)  NOT NULL DEFAULT 'FOOD',
    is_inclusive    BOOLEAN       NOT NULL DEFAULT 0,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_tax_category_code UNIQUE (code)
);

-- ---------------------------------------------------------------------
-- Floor plan, tables and QR
-- ---------------------------------------------------------------------
CREATE TABLE floors (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    description     VARCHAR(255),
    display_order   INT          NOT NULL DEFAULT 0,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_floors_name UNIQUE (name)
);

CREATE TABLE sections (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    floor_id        BIGINT       NOT NULL,
    name            VARCHAR(100) NOT NULL,
    section_type    VARCHAR(50)  NOT NULL DEFAULT 'INDOOR',
    description     VARCHAR(255),
    display_order   INT          NOT NULL DEFAULT 0,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_section_floor_name UNIQUE (floor_id, name),
    CONSTRAINT fk_sections_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE CASCADE
);

CREATE TABLE restaurant_tables (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    table_number    VARCHAR(30)  NOT NULL,
    name            VARCHAR(100),
    capacity        INT          NOT NULL DEFAULT 4,
    min_capacity    INT          NOT NULL DEFAULT 1,
    floor_id        BIGINT       NOT NULL,
    section_id      BIGINT,
    table_type      VARCHAR(40)  NOT NULL DEFAULT 'STANDARD',
    status          VARCHAR(40)  NOT NULL DEFAULT 'AVAILABLE',
    pos_x           INT          NOT NULL DEFAULT 0,
    pos_y           INT          NOT NULL DEFAULT 0,
    shape           VARCHAR(20)  NOT NULL DEFAULT 'SQUARE',
    assigned_waiter_id BIGINT,
    merged_into_table_id BIGINT,
    qr_ordering_enabled BOOLEAN NOT NULL DEFAULT 1,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_tables_number UNIQUE (table_number),
    CONSTRAINT fk_tables_floor FOREIGN KEY (floor_id) REFERENCES floors(id),
    CONSTRAINT fk_tables_section FOREIGN KEY (section_id) REFERENCES sections(id) ON DELETE SET NULL,
    CONSTRAINT fk_tables_waiter FOREIGN KEY (assigned_waiter_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_tables_merged FOREIGN KEY (merged_into_table_id) REFERENCES restaurant_tables(id) ON DELETE SET NULL
);
CREATE INDEX idx_tables_floor ON restaurant_tables (floor_id);
CREATE INDEX idx_tables_section ON restaurant_tables (section_id);
CREATE INDEX idx_tables_status ON restaurant_tables (status);

CREATE TABLE qr_codes (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    table_id        BIGINT       NOT NULL,
    token_id        VARCHAR(64)  NOT NULL,
    version         INT          NOT NULL DEFAULT 1,
    secret_salt     VARCHAR(128) NOT NULL,
    token_generation BIGINT      NOT NULL DEFAULT 1,
    status          VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    label           VARCHAR(100),
    generated_by    BIGINT,
    expires_at      DATETIME(6),
    revoked_at      DATETIME(6),
    revoked_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_qr_token_id UNIQUE (token_id),
    CONSTRAINT fk_qr_table FOREIGN KEY (table_id) REFERENCES restaurant_tables(id) ON DELETE CASCADE,
    CONSTRAINT fk_qr_generated_by FOREIGN KEY (generated_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_qr_revoked_by FOREIGN KEY (revoked_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_qr_table ON qr_codes (table_id, status);

CREATE TABLE table_sessions (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_ref       VARCHAR(64)  NOT NULL,
    session_token_hash VARCHAR(128) NOT NULL,
    table_id          BIGINT       NOT NULL,
    qr_code_id        BIGINT,
    reservation_id    BIGINT,
    status            VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    verification_method VARCHAR(40) NOT NULL DEFAULT 'GPS',
    device_fingerprint VARCHAR(128),
    staff_code_hash   VARCHAR(100),
    customer_lat      DECIMAL(10,7),
    customer_lng      DECIMAL(10,7),
    distance_meters   DECIMAL(10,2),
    ip_address        VARCHAR(64),
    user_agent        VARCHAR(255),
    guest_count       INT          NOT NULL DEFAULT 1,
    expires_at        DATETIME(6)  NOT NULL,
    last_activity_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    closed_at         DATETIME(6),
    closed_by         BIGINT,
    close_reason      VARCHAR(255),
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_table_session_ref UNIQUE (session_ref),
    CONSTRAINT uk_table_session_token UNIQUE (session_token_hash),
    CONSTRAINT fk_session_table FOREIGN KEY (table_id) REFERENCES restaurant_tables(id),
    CONSTRAINT fk_session_qr FOREIGN KEY (qr_code_id) REFERENCES qr_codes(id) ON DELETE SET NULL,
    CONSTRAINT fk_session_closed_by FOREIGN KEY (closed_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_session_table ON table_sessions (table_id, status);
CREATE INDEX idx_session_expires ON table_sessions (expires_at);

CREATE TABLE qr_verification_logs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    qr_code_id      BIGINT,
    table_id        BIGINT,
    token_id        VARCHAR(64),
    session_id      BIGINT,
    result          VARCHAR(30)  NOT NULL,
    method          VARCHAR(40),
    reason          VARCHAR(255),
    distance_meters DECIMAL(10,2),
    customer_lat    DECIMAL(10,7),
    customer_lng    DECIMAL(10,7),
    ip_address      VARCHAR(64),
    user_agent      VARCHAR(255),
    device_fingerprint VARCHAR(128),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_qrvlog_qr FOREIGN KEY (qr_code_id) REFERENCES qr_codes(id) ON DELETE SET NULL,
    CONSTRAINT fk_qrvlog_table FOREIGN KEY (table_id) REFERENCES restaurant_tables(id) ON DELETE SET NULL,
    CONSTRAINT fk_qrvlog_session FOREIGN KEY (session_id) REFERENCES table_sessions(id) ON DELETE SET NULL
);
CREATE INDEX idx_qrvlog_created ON qr_verification_logs (created_at);
CREATE INDEX idx_qrvlog_result ON qr_verification_logs (result, created_at);

-- ---------------------------------------------------------------------
-- Customers & CRM
-- ---------------------------------------------------------------------
CREATE TABLE customers (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_code   VARCHAR(30)  NOT NULL,
    full_name       VARCHAR(150) NOT NULL,
    mobile          VARCHAR(20)  NOT NULL,
    email           VARCHAR(150),
    date_of_birth   DATE,
    anniversary_date DATE,
    gender          VARCHAR(20),
    segment         VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    is_vip          BOOLEAN       NOT NULL DEFAULT 0,
    marketing_consent BOOLEAN NOT NULL DEFAULT 0,
    consent_whatsapp BOOLEAN      NOT NULL DEFAULT 0,
    consent_email   BOOLEAN       NOT NULL DEFAULT 0,
    consent_sms     BOOLEAN       NOT NULL DEFAULT 0,
    total_visits    INT          NOT NULL DEFAULT 0,
    total_spend     DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    last_visit_at   DATETIME(6),
    notes           VARCHAR(1000),
    is_demo         BOOLEAN       NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_customers_code UNIQUE (customer_code),
    CONSTRAINT uk_customers_mobile UNIQUE (mobile)
);
CREATE INDEX idx_customers_name ON customers (full_name);
CREATE INDEX idx_customers_segment ON customers (segment);

CREATE TABLE customer_addresses (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id     BIGINT       NOT NULL,
    address_line1   VARCHAR(255) NOT NULL,
    address_line2   VARCHAR(255),
    city            VARCHAR(100),
    state           VARCHAR(100),
    pincode         VARCHAR(20),
    country         VARCHAR(100) NOT NULL DEFAULT 'India',
    is_default      BOOLEAN       NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_cust_addr_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE
);

CREATE TABLE customer_visits (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id     BIGINT       NOT NULL,
    reservation_id  BIGINT,
    order_id        BIGINT,
    visit_date      DATE         NOT NULL,
    party_size      INT          NOT NULL DEFAULT 1,
    spend_amount    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_cust_visit_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE
);
CREATE INDEX idx_cust_visit_customer ON customer_visits (customer_id, visit_date);

CREATE TABLE loyalty_accounts (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id     BIGINT       NOT NULL,
    membership_plan VARCHAR(50)  NOT NULL DEFAULT 'STANDARD',
    points_balance  INT          NOT NULL DEFAULT 0,
    tier            VARCHAR(30)  NOT NULL DEFAULT 'BRONZE',
    lifetime_points INT          NOT NULL DEFAULT 0,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_loyalty_customer UNIQUE (customer_id),
    CONSTRAINT fk_loyalty_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE CASCADE
);

CREATE TABLE loyalty_transactions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    loyalty_account_id BIGINT     NOT NULL,
    transaction_type VARCHAR(30) NOT NULL,
    points          INT          NOT NULL,
    balance_after   INT          NOT NULL,
    reference_type  VARCHAR(40),
    reference_id    BIGINT,
    description     VARCHAR(255),
    created_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_loyalty_tx_account FOREIGN KEY (loyalty_account_id) REFERENCES loyalty_accounts(id) ON DELETE CASCADE
);
CREATE INDEX idx_loyalty_tx_account ON loyalty_transactions (loyalty_account_id, created_at);

CREATE TABLE customer_feedback (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id     BIGINT,
    customer_name   VARCHAR(150),
    table_id        BIGINT,
    table_number    VARCHAR(30),
    order_id        BIGINT,
    order_number    VARCHAR(40),
    overall_rating  INT          NOT NULL,
    food_rating     INT,
    service_rating  INT,
    ambience_rating INT,
    feedback_message VARCHAR(2000),
    is_complaint   BOOLEAN       NOT NULL DEFAULT 0,
    status          VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    internal_notes  VARCHAR(2000),
    resolved_by     BIGINT,
    resolved_at     DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_feedback_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE SET NULL,
    CONSTRAINT fk_feedback_table FOREIGN KEY (table_id) REFERENCES restaurant_tables(id) ON DELETE SET NULL,
    CONSTRAINT fk_feedback_resolved_by FOREIGN KEY (resolved_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_feedback_status ON customer_feedback (status, created_at);

-- ---------------------------------------------------------------------
-- Reservations
-- ---------------------------------------------------------------------
CREATE TABLE reservations (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    reference_number  VARCHAR(30)  NOT NULL,
    customer_id       BIGINT,
    customer_name     VARCHAR(150) NOT NULL,
    mobile            VARCHAR(20)  NOT NULL,
    email             VARCHAR(150),
    reservation_date  DATE         NOT NULL,
    start_time        DATETIME(6)  NOT NULL,
    end_time          DATETIME(6)  NOT NULL,
    slot_label        VARCHAR(40),
    guest_count       INT          NOT NULL DEFAULT 2,
    section_id        BIGINT,
    table_id          BIGINT,
    occasion          VARCHAR(80),
    special_requests  VARCHAR(1000),
    booking_notes     VARCHAR(1000),
    status            VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    source            VARCHAR(30)  NOT NULL DEFAULT 'STAFF',
    deposit_required  BOOLEAN       NOT NULL DEFAULT 0,
    deposit_amount    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    deposit_paid      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    deposit_status    VARCHAR(30)  NOT NULL DEFAULT 'NOT_REQUIRED',
    checked_in_at     DATETIME(6),
    seated_at         DATETIME(6),
    completed_at      DATETIME(6),
    cancelled_at      DATETIME(6),
    cancellation_reason VARCHAR(500),
    cancelled_by      BIGINT,
    no_show_marked_at DATETIME(6),
    confirmed_by      BIGINT,
    created_by        BIGINT,
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_reservation_ref UNIQUE (reference_number),
    CONSTRAINT fk_reservation_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE SET NULL,
    CONSTRAINT fk_reservation_section FOREIGN KEY (section_id) REFERENCES sections(id) ON DELETE SET NULL,
    CONSTRAINT fk_reservation_table FOREIGN KEY (table_id) REFERENCES restaurant_tables(id) ON DELETE SET NULL,
    CONSTRAINT fk_reservation_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_reservation_confirmed_by FOREIGN KEY (confirmed_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_reservation_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_reservation_date ON reservations (reservation_date, status);
CREATE INDEX idx_reservation_table ON reservations (table_id, start_time, end_time);
CREATE INDEX idx_reservation_mobile ON reservations (mobile);

CREATE TABLE reservation_deposits (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    reservation_id  BIGINT       NOT NULL,
    amount          DECIMAL(12,2) NOT NULL,
    payment_mode    VARCHAR(30)  NOT NULL DEFAULT 'CASH',
    reference_number VARCHAR(80),
    status          VARCHAR(30)  NOT NULL DEFAULT 'PAID',
    collected_by    BIGINT,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_deposit_reservation FOREIGN KEY (reservation_id) REFERENCES reservations(id) ON DELETE CASCADE,
    CONSTRAINT fk_deposit_collected_by FOREIGN KEY (collected_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_deposit_reservation ON reservation_deposits (reservation_id);

CREATE TABLE waitlists (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_name   VARCHAR(150) NOT NULL,
    mobile          VARCHAR(20)  NOT NULL,
    party_size      INT          NOT NULL DEFAULT 2,
    queued_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    estimated_wait_minutes INT   NOT NULL DEFAULT 15,
    status          VARCHAR(30)  NOT NULL DEFAULT 'WAITING',
    preferred_section_id BIGINT,
    notes           VARCHAR(500),
    seated_table_id BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_waitlist_section FOREIGN KEY (preferred_section_id) REFERENCES sections(id) ON DELETE SET NULL,
    CONSTRAINT fk_waitlist_table FOREIGN KEY (seated_table_id) REFERENCES restaurant_tables(id) ON DELETE SET NULL
);
CREATE INDEX idx_waitlist_status ON waitlists (status, queued_at);

-- ---------------------------------------------------------------------
-- Menu
-- ---------------------------------------------------------------------
CREATE TABLE menu_categories (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    slug            VARCHAR(100) NOT NULL,
    description     VARCHAR(500),
    category_type   VARCHAR(30)  NOT NULL DEFAULT 'FOOD',
    display_order   INT          NOT NULL DEFAULT 0,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    is_alcoholic    BOOLEAN       NOT NULL DEFAULT 0,
    station         VARCHAR(30)  NOT NULL DEFAULT 'KITCHEN',
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_menu_category_slug UNIQUE (slug)
);

CREATE TABLE menu_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    category_id     BIGINT       NOT NULL,
    name            VARCHAR(150) NOT NULL,
    description     VARCHAR(1000),
    image_url       VARCHAR(500),
    price           DECIMAL(12,2) NOT NULL,
    tax_category_id BIGINT,
    food_type       VARCHAR(20)  NOT NULL DEFAULT 'VEG',
    prep_station    VARCHAR(30)  NOT NULL DEFAULT 'KITCHEN',
    prep_time_minutes INT        NOT NULL DEFAULT 15,
    is_available    BOOLEAN       NOT NULL DEFAULT 1,
    is_alcoholic    BOOLEAN       NOT NULL DEFAULT 0,
    alcohol_percent DECIMAL(5,2),
    min_age_required INT         NOT NULL DEFAULT 0,
    allergens       VARCHAR(500),
    is_recommended  BOOLEAN       NOT NULL DEFAULT 0,
    is_bestseller   BOOLEAN       NOT NULL DEFAULT 0,
    is_demo         BOOLEAN       NOT NULL DEFAULT 0,
    sort_order      INT          NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_menu_item_category FOREIGN KEY (category_id) REFERENCES menu_categories(id),
    CONSTRAINT fk_menu_item_tax FOREIGN KEY (tax_category_id) REFERENCES tax_categories(id) ON DELETE SET NULL
);
CREATE INDEX idx_menu_item_category ON menu_items (category_id, is_available);
CREATE INDEX idx_menu_item_station ON menu_items (prep_station);

CREATE TABLE menu_variants (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    menu_item_id    BIGINT       NOT NULL,
    name            VARCHAR(100) NOT NULL,
    price           DECIMAL(12,2) NOT NULL,
    is_default      BOOLEAN       NOT NULL DEFAULT 0,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_variant_item FOREIGN KEY (menu_item_id) REFERENCES menu_items(id) ON DELETE CASCADE
);

CREATE TABLE menu_addons (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    price           DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE TABLE menu_item_addons (
    menu_item_id    BIGINT NOT NULL,
    addon_id        BIGINT NOT NULL,
    PRIMARY KEY (menu_item_id, addon_id),
    CONSTRAINT fk_mia_item FOREIGN KEY (menu_item_id) REFERENCES menu_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_mia_addon FOREIGN KEY (addon_id) REFERENCES menu_addons(id) ON DELETE CASCADE
);

-- ---------------------------------------------------------------------
-- Orders, kitchen & bar tickets
-- ---------------------------------------------------------------------
CREATE TABLE orders (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_number         VARCHAR(40)  NOT NULL,
    order_type           VARCHAR(30)  NOT NULL DEFAULT 'WAITER_ASSISTED',
    table_id             BIGINT,
    table_session_id     BIGINT,
    customer_id          BIGINT,
    guest_count          INT          NOT NULL DEFAULT 1,
    waiter_id            BIGINT,
    status               VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    subtotal             DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    discount_total       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    taxable_amount       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    cgst_total           DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    sgst_total           DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    service_charge       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    round_off            DECIMAL(6,2)  NOT NULL DEFAULT 0.00,
    total_amount         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    payment_status       VARCHAR(30)  NOT NULL DEFAULT 'UNPAID',
    special_instructions VARCHAR(1000),
    kitchen_status       VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    bar_status           VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    client_request_id    VARCHAR(64),
    is_complimentary     BOOLEAN       NOT NULL DEFAULT 0,
    cancellation_reason  VARCHAR(500),
    cancelled_by         BIGINT,
    placed_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    completed_at         DATETIME(6),
    created_by           BIGINT,
    created_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_orders_number UNIQUE (order_number),
    CONSTRAINT uk_orders_client_req UNIQUE (client_request_id),
    CONSTRAINT fk_orders_table FOREIGN KEY (table_id) REFERENCES restaurant_tables(id) ON DELETE SET NULL,
    CONSTRAINT fk_orders_session FOREIGN KEY (table_session_id) REFERENCES table_sessions(id) ON DELETE SET NULL,
    CONSTRAINT fk_orders_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE SET NULL,
    CONSTRAINT fk_orders_waiter FOREIGN KEY (waiter_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_orders_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_orders_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_orders_status ON orders (status, placed_at);
CREATE INDEX idx_orders_table ON orders (table_id, status);
CREATE INDEX idx_orders_placed ON orders (placed_at);
CREATE INDEX idx_orders_payment ON orders (payment_status);

CREATE TABLE order_items (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id             BIGINT       NOT NULL,
    menu_item_id         BIGINT       NOT NULL,
    variant_id           BIGINT,
    item_name            VARCHAR(150) NOT NULL,
    variant_name         VARCHAR(100),
    quantity             INT          NOT NULL DEFAULT 1,
    unit_price           DECIMAL(12,2) NOT NULL,
    addons_total         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    line_subtotal        DECIMAL(12,2) NOT NULL,
    discount_amount      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    tax_category_code    VARCHAR(50),
    tax_rate_percent     DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    tax_amount           DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    line_total           DECIMAL(12,2) NOT NULL,
    prep_station         VARCHAR(30)  NOT NULL DEFAULT 'KITCHEN',
    is_alcoholic         BOOLEAN       NOT NULL DEFAULT 0,
    special_instructions VARCHAR(500),
    status               VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    is_complimentary     BOOLEAN       NOT NULL DEFAULT 0,
    cancel_reason        VARCHAR(500),
    cancelled_by         BIGINT,
    round_number         INT          NOT NULL DEFAULT 1,
    prepared_at          DATETIME(6),
    served_at            DATETIME(6),
    created_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_order_items_menu FOREIGN KEY (menu_item_id) REFERENCES menu_items(id),
    CONSTRAINT fk_order_items_variant FOREIGN KEY (variant_id) REFERENCES menu_variants(id) ON DELETE SET NULL,
    CONSTRAINT fk_order_items_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_order_items_order ON order_items (order_id);
CREATE INDEX idx_order_items_station ON order_items (prep_station, status);

CREATE TABLE order_item_modifiers (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_item_id   BIGINT       NOT NULL,
    addon_id        BIGINT,
    modifier_name   VARCHAR(120) NOT NULL,
    price           DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_oim_order_item FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_oim_addon FOREIGN KEY (addon_id) REFERENCES menu_addons(id) ON DELETE SET NULL
);

CREATE TABLE order_status_history (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT       NOT NULL,
    order_item_id   BIGINT,
    from_status     VARCHAR(30),
    to_status       VARCHAR(30)  NOT NULL,
    changed_by      BIGINT,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_osh_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_osh_item FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_osh_user FOREIGN KEY (changed_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_osh_order ON order_status_history (order_id, created_at);

CREATE TABLE kitchen_tickets (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT       NOT NULL,
    ticket_number   VARCHAR(40)  NOT NULL,
    station         VARCHAR(40)  NOT NULL DEFAULT 'MAIN_KITCHEN',
    order_number    VARCHAR(40)  NOT NULL,
    table_number    VARCHAR(30),
    status          VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    priority        VARCHAR(20)  NOT NULL DEFAULT 'NORMAL',
    assigned_to     BIGINT,
    notes           VARCHAR(500),
    started_at      DATETIME(6),
    ready_at        DATETIME(6),
    completed_at    DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_kitchen_ticket_number UNIQUE (ticket_number),
    CONSTRAINT fk_kt_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_kt_assigned FOREIGN KEY (assigned_to) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_kt_status ON kitchen_tickets (station, status, created_at);

CREATE TABLE kitchen_ticket_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id       BIGINT       NOT NULL,
    order_item_id   BIGINT       NOT NULL,
    item_name       VARCHAR(150) NOT NULL,
    quantity        INT          NOT NULL DEFAULT 1,
    modifiers       VARCHAR(500),
    special_instructions VARCHAR(500),
    status          VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    completed_at    DATETIME(6),
    CONSTRAINT fk_kti_ticket FOREIGN KEY (ticket_id) REFERENCES kitchen_tickets(id) ON DELETE CASCADE,
    CONSTRAINT fk_kti_order_item FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE CASCADE
);
CREATE INDEX idx_kti_ticket ON kitchen_ticket_items (ticket_id);

CREATE TABLE bar_tickets (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT       NOT NULL,
    ticket_number   VARCHAR(40)  NOT NULL,
    order_number    VARCHAR(40)  NOT NULL,
    table_number    VARCHAR(30),
    status          VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    priority        VARCHAR(20)  NOT NULL DEFAULT 'NORMAL',
    bartender_id    BIGINT,
    age_verified_by BIGINT,
    age_verified_at DATETIME(6),
    notes           VARCHAR(500),
    started_at      DATETIME(6),
    ready_at        DATETIME(6),
    completed_at    DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_bar_ticket_number UNIQUE (ticket_number),
    CONSTRAINT fk_bt_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_bt_bartender FOREIGN KEY (bartender_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_bt_age_verified FOREIGN KEY (age_verified_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_bt_status ON bar_tickets (status, created_at);

CREATE TABLE bar_ticket_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id       BIGINT       NOT NULL,
    order_item_id   BIGINT       NOT NULL,
    item_name       VARCHAR(150) NOT NULL,
    quantity        INT          NOT NULL DEFAULT 1,
    modifiers       VARCHAR(500),
    ice_preference  VARCHAR(40),
    glass_preference VARCHAR(40),
    special_instructions VARCHAR(500),
    status          VARCHAR(30)  NOT NULL DEFAULT 'NEW',
    completed_at    DATETIME(6),
    CONSTRAINT fk_bti_ticket FOREIGN KEY (ticket_id) REFERENCES bar_tickets(id) ON DELETE CASCADE,
    CONSTRAINT fk_bti_order_item FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE CASCADE
);
CREATE INDEX idx_bti_ticket ON bar_ticket_items (ticket_id);

-- ---------------------------------------------------------------------
-- Billing & payments
-- ---------------------------------------------------------------------
CREATE TABLE invoices (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_number    VARCHAR(40)  NOT NULL,
    order_id          BIGINT       NOT NULL,
    invoice_type      VARCHAR(30)  NOT NULL DEFAULT 'TAX_INVOICE',
    split_type        VARCHAR(30)  NOT NULL DEFAULT 'NONE',
    split_label       VARCHAR(60),
    customer_id       BIGINT,
    customer_name     VARCHAR(150),
    customer_gstin    VARCHAR(30),
    subtotal          DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    discount_total    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    taxable_amount    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    cgst_total        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    sgst_total        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    service_charge    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    round_off         DECIMAL(6,2)  NOT NULL DEFAULT 0.00,
    total_amount      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    paid_amount       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    balance_due       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    status            VARCHAR(30)  NOT NULL DEFAULT 'DRAFT',
    notes             VARCHAR(500),
    generated_by      BIGINT,
    finalized_at      DATETIME(6),
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_invoice_number UNIQUE (invoice_number),
    CONSTRAINT fk_invoice_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT fk_invoice_customer FOREIGN KEY (customer_id) REFERENCES customers(id) ON DELETE SET NULL,
    CONSTRAINT fk_invoice_generated_by FOREIGN KEY (generated_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_invoice_order ON invoices (order_id);
CREATE INDEX idx_invoice_status ON invoices (status, created_at);

CREATE TABLE invoice_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id      BIGINT       NOT NULL,
    order_item_id   BIGINT,
    item_name       VARCHAR(150) NOT NULL,
    variant_name    VARCHAR(100),
    quantity        INT          NOT NULL DEFAULT 1,
    unit_price      DECIMAL(12,2) NOT NULL,
    line_subtotal   DECIMAL(12,2) NOT NULL,
    discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    tax_category_code VARCHAR(50),
    tax_rate_percent DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    tax_amount      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    line_total      DECIMAL(12,2) NOT NULL,
    CONSTRAINT fk_invoice_item_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id) ON DELETE CASCADE,
    CONSTRAINT fk_invoice_item_order_item FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE SET NULL
);
CREATE INDEX idx_invoice_items_invoice ON invoice_items (invoice_id);

CREATE TABLE payments (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_reference VARCHAR(60)  NOT NULL,
    invoice_id        BIGINT,
    order_id          BIGINT,
    reservation_id    BIGINT,
    amount            DECIMAL(12,2) NOT NULL,
    payment_mode      VARCHAR(30)  NOT NULL DEFAULT 'CASH',
    status            VARCHAR(30)  NOT NULL DEFAULT 'SUCCESS',
    gateway_order_id  VARCHAR(120),
    gateway_payment_id VARCHAR(120),
    gateway_signature VARCHAR(255),
    provider          VARCHAR(40),
    reference_notes   VARCHAR(255),
    received_by       BIGINT,
    is_verified       BOOLEAN       NOT NULL DEFAULT 1,
    verified_at       DATETIME(6),
    paid_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_payment_reference UNIQUE (payment_reference),
    CONSTRAINT fk_payment_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id) ON DELETE SET NULL,
    CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE SET NULL,
    CONSTRAINT fk_payment_received_by FOREIGN KEY (received_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_payment_invoice ON payments (invoice_id);
CREATE INDEX idx_payment_paid_at ON payments (paid_at);
CREATE INDEX idx_payment_mode ON payments (payment_mode, paid_at);

CREATE TABLE refunds (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    refund_reference VARCHAR(60) NOT NULL,
    payment_id      BIGINT       NOT NULL,
    invoice_id      BIGINT,
    amount          DECIMAL(12,2) NOT NULL,
    reason          VARCHAR(500) NOT NULL,
    status          VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    approved_by     BIGINT,
    approved_at     DATETIME(6),
    processed_by    BIGINT,
    processed_at    DATETIME(6),
    created_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_refund_reference UNIQUE (refund_reference),
    CONSTRAINT fk_refund_payment FOREIGN KEY (payment_id) REFERENCES payments(id),
    CONSTRAINT fk_refund_invoice FOREIGN KEY (invoice_id) REFERENCES invoices(id) ON DELETE SET NULL,
    CONSTRAINT fk_refund_approved_by FOREIGN KEY (approved_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_refund_processed_by FOREIGN KEY (processed_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_refund_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_refund_payment ON refunds (payment_id);

CREATE TABLE discounts (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(40)  NOT NULL,
    name            VARCHAR(120) NOT NULL,
    discount_type   VARCHAR(20)  NOT NULL DEFAULT 'PERCENTAGE',
    value           DECIMAL(12,2) NOT NULL,
    max_discount    DECIMAL(12,2),
    min_order_amount DECIMAL(12,2),
    applies_to      VARCHAR(30)  NOT NULL DEFAULT 'BILL',
    valid_from      DATETIME(6),
    valid_until     DATETIME(6),
    usage_limit     INT,
    usage_count     INT          NOT NULL DEFAULT 0,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_discount_code UNIQUE (code)
);

-- ---------------------------------------------------------------------
-- Inventory, recipes, suppliers & purchasing
-- ---------------------------------------------------------------------
CREATE TABLE inventory_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    sku             VARCHAR(40)  NOT NULL,
    name            VARCHAR(150) NOT NULL,
    category        VARCHAR(60)  NOT NULL DEFAULT 'FOOD_INGREDIENT',
    storage_area    VARCHAR(30)  NOT NULL DEFAULT 'KITCHEN',
    unit            VARCHAR(20)  NOT NULL DEFAULT 'PIECE',
    current_stock   DECIMAL(14,3) NOT NULL DEFAULT 0.000,
    reorder_level   DECIMAL(14,3) NOT NULL DEFAULT 0.000,
    unit_cost       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_inventory_sku UNIQUE (sku)
);
CREATE INDEX idx_inventory_category ON inventory_items (category, storage_area);

CREATE TABLE stock_batches (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    inventory_item_id BIGINT     NOT NULL,
    batch_number    VARCHAR(60),
    quantity_received DECIMAL(14,3) NOT NULL,
    quantity_remaining DECIMAL(14,3) NOT NULL,
    unit_cost       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    expiry_date     DATE,
    supplier_id     BIGINT,
    received_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_batch_item FOREIGN KEY (inventory_item_id) REFERENCES inventory_items(id) ON DELETE CASCADE
);
CREATE INDEX idx_batch_item ON stock_batches (inventory_item_id, expiry_date);

CREATE TABLE stock_movements (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    inventory_item_id BIGINT     NOT NULL,
    movement_type   VARCHAR(40)  NOT NULL,
    quantity        DECIMAL(14,3) NOT NULL,
    unit_cost       DECIMAL(12,2),
    balance_after   DECIMAL(14,3) NOT NULL,
    reference_type  VARCHAR(40),
    reference_id    BIGINT,
    batch_id        BIGINT,
    reason          VARCHAR(500),
    created_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_movement_item FOREIGN KEY (inventory_item_id) REFERENCES inventory_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_movement_batch FOREIGN KEY (batch_id) REFERENCES stock_batches(id) ON DELETE SET NULL,
    CONSTRAINT fk_movement_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_movement_item ON stock_movements (inventory_item_id, created_at);
CREATE INDEX idx_movement_type ON stock_movements (movement_type, created_at);

CREATE TABLE recipes (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    menu_item_id    BIGINT       NOT NULL,
    menu_variant_id BIGINT,
    name            VARCHAR(150) NOT NULL,
    yield_quantity  DECIMAL(10,3) NOT NULL DEFAULT 1.000,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_recipe_menu_item FOREIGN KEY (menu_item_id) REFERENCES menu_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_recipe_variant FOREIGN KEY (menu_variant_id) REFERENCES menu_variants(id) ON DELETE SET NULL
);

CREATE TABLE recipe_ingredients (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipe_id       BIGINT       NOT NULL,
    inventory_item_id BIGINT     NOT NULL,
    quantity        DECIMAL(14,3) NOT NULL,
    unit            VARCHAR(20)  NOT NULL DEFAULT 'ML',
    is_optional     BOOLEAN       NOT NULL DEFAULT 0,
    CONSTRAINT fk_recipe_ing_recipe FOREIGN KEY (recipe_id) REFERENCES recipes(id) ON DELETE CASCADE,
    CONSTRAINT fk_recipe_ing_item FOREIGN KEY (inventory_item_id) REFERENCES inventory_items(id)
);
CREATE INDEX idx_recipe_ing_recipe ON recipe_ingredients (recipe_id);

CREATE TABLE suppliers (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    supplier_code   VARCHAR(30)  NOT NULL,
    name            VARCHAR(150) NOT NULL,
    contact_person  VARCHAR(120),
    phone           VARCHAR(30),
    email           VARCHAR(150),
    category        VARCHAR(60),
    address         VARCHAR(500),
    gstin           VARCHAR(30),
    opening_balance DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    is_active       BOOLEAN       NOT NULL DEFAULT 1,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_supplier_code UNIQUE (supplier_code)
);

CREATE TABLE purchase_orders (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    po_number       VARCHAR(40)  NOT NULL,
    supplier_id     BIGINT       NOT NULL,
    status          VARCHAR(30)  NOT NULL DEFAULT 'DRAFT',
    order_date      DATE         NOT NULL,
    expected_date   DATE,
    subtotal        DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    tax_amount      DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    total_amount    DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    paid_amount     DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    notes           VARCHAR(500),
    created_by      BIGINT,
    approved_by     BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_po_number UNIQUE (po_number),
    CONSTRAINT fk_po_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
    CONSTRAINT fk_po_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_po_approved_by FOREIGN KEY (approved_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_po_status ON purchase_orders (status, order_date);

CREATE TABLE purchase_order_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    purchase_order_id BIGINT     NOT NULL,
    inventory_item_id BIGINT     NOT NULL,
    item_name       VARCHAR(150) NOT NULL,
    quantity        DECIMAL(14,3) NOT NULL,
    unit            VARCHAR(20)  NOT NULL DEFAULT 'PIECE',
    unit_price      DECIMAL(12,2) NOT NULL,
    tax_percent     DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    line_total      DECIMAL(14,2) NOT NULL,
    received_quantity DECIMAL(14,3) NOT NULL DEFAULT 0.000,
    CONSTRAINT fk_poi_po FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id) ON DELETE CASCADE,
    CONSTRAINT fk_poi_item FOREIGN KEY (inventory_item_id) REFERENCES inventory_items(id)
);
CREATE INDEX idx_poi_po ON purchase_order_items (purchase_order_id);

CREATE TABLE goods_receipts (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    receipt_number  VARCHAR(40)  NOT NULL,
    purchase_order_id BIGINT     NOT NULL,
    supplier_id     BIGINT       NOT NULL,
    invoice_number  VARCHAR(60),
    received_date   DATE         NOT NULL,
    total_amount    DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    notes           VARCHAR(500),
    received_by     BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_gr_number UNIQUE (receipt_number),
    CONSTRAINT fk_gr_po FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id),
    CONSTRAINT fk_gr_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
    CONSTRAINT fk_gr_received_by FOREIGN KEY (received_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE goods_receipt_items (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    goods_receipt_id BIGINT      NOT NULL,
    purchase_order_item_id BIGINT,
    inventory_item_id BIGINT     NOT NULL,
    quantity_received DECIMAL(14,3) NOT NULL,
    unit_cost       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    expiry_date     DATE,
    batch_number    VARCHAR(60),
    CONSTRAINT fk_gri_receipt FOREIGN KEY (goods_receipt_id) REFERENCES goods_receipts(id) ON DELETE CASCADE,
    CONSTRAINT fk_gri_poi FOREIGN KEY (purchase_order_item_id) REFERENCES purchase_order_items(id) ON DELETE SET NULL,
    CONSTRAINT fk_gri_item FOREIGN KEY (inventory_item_id) REFERENCES inventory_items(id)
);

CREATE TABLE supplier_payments (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    supplier_id     BIGINT       NOT NULL,
    purchase_order_id BIGINT,
    amount          DECIMAL(14,2) NOT NULL,
    payment_mode    VARCHAR(30)  NOT NULL DEFAULT 'BANK_TRANSFER',
    reference_number VARCHAR(80),
    payment_date    DATE         NOT NULL,
    notes           VARCHAR(500),
    created_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_sup_pay_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
    CONSTRAINT fk_sup_pay_po FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id) ON DELETE SET NULL,
    CONSTRAINT fk_sup_pay_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_sup_pay_supplier ON supplier_payments (supplier_id, payment_date);

-- ---------------------------------------------------------------------
-- Staff shifts, attendance, cash register & expenses
-- ---------------------------------------------------------------------
CREATE TABLE staff_shifts (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    shift_date      DATE         NOT NULL,
    shift_name      VARCHAR(60)  NOT NULL DEFAULT 'EVENING',
    start_time      DATETIME(6)  NOT NULL,
    end_time        DATETIME(6)  NOT NULL,
    status          VARCHAR(30)  NOT NULL DEFAULT 'SCHEDULED',
    notes           VARCHAR(500),
    created_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_shift_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_shift_date ON staff_shifts (shift_date);

CREATE TABLE staff_shift_assignments (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    shift_id        BIGINT       NOT NULL,
    user_id         BIGINT       NOT NULL,
    assigned_role   VARCHAR(60),
    section_id      BIGINT,
    is_checked_in   BOOLEAN       NOT NULL DEFAULT 0,
    checked_in_at   DATETIME(6),
    checked_out_at  DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_shift_user UNIQUE (shift_id, user_id),
    CONSTRAINT fk_ssa_shift FOREIGN KEY (shift_id) REFERENCES staff_shifts(id) ON DELETE CASCADE,
    CONSTRAINT fk_ssa_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_ssa_section FOREIGN KEY (section_id) REFERENCES sections(id) ON DELETE SET NULL
);

CREATE TABLE attendance (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    work_date       DATE         NOT NULL,
    check_in_at     DATETIME(6),
    check_out_at    DATETIME(6),
    status          VARCHAR(30)  NOT NULL DEFAULT 'PRESENT',
    worked_minutes  INT          NOT NULL DEFAULT 0,
    notes           VARCHAR(500),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_attendance_user_date UNIQUE (user_id, work_date),
    CONSTRAINT fk_attendance_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX idx_attendance_date ON attendance (work_date);

CREATE TABLE cash_registers (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    register_code   VARCHAR(40)  NOT NULL,
    register_date   DATE         NOT NULL,
    shift_id        BIGINT,
    opened_by       BIGINT       NOT NULL,
    closed_by       BIGINT,
    opening_balance DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    cash_sales      DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    cash_refunds    DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    cash_additions  DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    cash_withdrawals DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    cash_expenses   DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    expected_closing DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    actual_closing  DECIMAL(14,2),
    difference      DECIMAL(14,2),
    status          VARCHAR(30)  NOT NULL DEFAULT 'OPEN',
    approval_status VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    approved_by     BIGINT,
    approved_at     DATETIME(6),
    notes           VARCHAR(500),
    opened_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    closed_at       DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_register_code UNIQUE (register_code),
    CONSTRAINT fk_register_opened_by FOREIGN KEY (opened_by) REFERENCES users(id),
    CONSTRAINT fk_register_closed_by FOREIGN KEY (closed_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_register_approved_by FOREIGN KEY (approved_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_register_date ON cash_registers (register_date, status);

CREATE TABLE cash_transactions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    cash_register_id BIGINT      NOT NULL,
    transaction_type VARCHAR(30) NOT NULL,
    amount          DECIMAL(14,2) NOT NULL,
    payment_id      BIGINT,
    expense_id      BIGINT,
    reason          VARCHAR(500),
    created_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_cash_tx_register FOREIGN KEY (cash_register_id) REFERENCES cash_registers(id) ON DELETE CASCADE,
    CONSTRAINT fk_cash_tx_payment FOREIGN KEY (payment_id) REFERENCES payments(id) ON DELETE SET NULL,
    CONSTRAINT fk_cash_tx_user FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_cash_tx_register ON cash_transactions (cash_register_id, created_at);

CREATE TABLE expenses (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    expense_number  VARCHAR(40)  NOT NULL,
    category        VARCHAR(60)  NOT NULL,
    description     VARCHAR(500) NOT NULL,
    amount          DECIMAL(14,2) NOT NULL,
    payment_mode    VARCHAR(30)  NOT NULL DEFAULT 'CASH',
    expense_date    DATE         NOT NULL,
    cash_register_id BIGINT,
    reference_number VARCHAR(80),
    approved_by     BIGINT,
    created_by      BIGINT,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_expense_number UNIQUE (expense_number),
    CONSTRAINT fk_expense_register FOREIGN KEY (cash_register_id) REFERENCES cash_registers(id) ON DELETE SET NULL,
    CONSTRAINT fk_expense_approved_by FOREIGN KEY (approved_by) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_expense_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_expense_date ON expenses (expense_date);

-- ---------------------------------------------------------------------
-- Notifications & audit
-- ---------------------------------------------------------------------
CREATE TABLE notifications (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    notification_type VARCHAR(50) NOT NULL,
    title           VARCHAR(200) NOT NULL,
    message         VARCHAR(1000) NOT NULL,
    severity        VARCHAR(20)  NOT NULL DEFAULT 'INFO',
    target_role     VARCHAR(50),
    target_user_id  BIGINT,
    reference_type  VARCHAR(40),
    reference_id    BIGINT,
    is_read         BOOLEAN       NOT NULL DEFAULT 0,
    read_at         DATETIME(6),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_notification_user FOREIGN KEY (target_user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX idx_notification_target ON notifications (target_role, is_read, created_at);
CREATE INDEX idx_notification_user ON notifications (target_user_id, is_read, created_at);

CREATE TABLE audit_logs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT,
    username        VARCHAR(80),
    action          VARCHAR(100) NOT NULL,
    entity_type     VARCHAR(80),
    entity_id       VARCHAR(80),
    old_value       TEXT,
    new_value       TEXT,
    ip_address      VARCHAR(64),
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
);
CREATE INDEX idx_audit_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_created ON audit_logs (created_at);

-- ---------------------------------------------------------------------
-- Demo / seed marker (clearly distinguishes demo records from real data)
-- ---------------------------------------------------------------------
CREATE TABLE demo_seed_markers (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    seed_key        VARCHAR(100) NOT NULL,
    description     VARCHAR(255),
    record_count    INT          NOT NULL DEFAULT 0,
    applied_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_seed_key UNIQUE (seed_key)
);
