-- =====================================================================
-- THE B9 LOUNGE – Seed data
-- Contains system roles/permissions/config plus clearly-marked DEMO records.
-- Demo login users (passwords are BCrypt-hashed at strength 10; CHANGE THEM in production):
--   owner      / B9@Owner2025   (Owner – full business visibility)
--   superadmin / B9@Admin2025   (Super Admin – platform administration)
--   manager    / B9@Staff2025   (General Manager)
--   rmanager   / B9@Staff2025   (Restaurant Manager)
--   reception  / B9@Staff2025   (Receptionist)
--   cashier    / B9@Staff2025   (Cashier)
--   waiter1    / B9@Staff2025   (Waiter / Captain)
--   waiter2    / B9@Staff2025   (Waiter / Captain)
--   kitchen1   / B9@Staff2025   (Kitchen Staff)
--   bar1       / B9@Staff2025   (Bar Staff)
--   inventory  / B9@Staff2025   (Inventory Manager)
--   accountant / B9@Staff2025   (Accountant)
-- =====================================================================

-- ---------------------------------------------------------------------
-- Roles
-- ---------------------------------------------------------------------
INSERT INTO roles (code, name, description, is_system) VALUES
('SUPER_ADMIN', 'Super Admin', 'Full platform access including user and role management', 1),
('OWNER', 'Owner', 'Complete business visibility and control', 1),
('GENERAL_MANAGER', 'General Manager', 'Day-to-day operations across all departments', 1),
('RESTAURANT_MANAGER', 'Restaurant Manager', 'Floor, reservations, orders and service operations', 1),
('RECEPTIONIST', 'Receptionist', 'Reservations, check-in, waitlist and table assignment', 1),
('CASHIER', 'Cashier', 'POS billing, payments, refunds and cash register', 1),
('WAITER', 'Waiter / Captain', 'Assigned tables, order taking and service', 1),
('KITCHEN_STAFF', 'Kitchen Staff', 'Kitchen display and food preparation', 1),
('BAR_STAFF', 'Bar Staff', 'Bar display, beverage preparation and age verification', 1),
('INVENTORY_MANAGER', 'Inventory Manager', 'Stock, suppliers, purchasing and recipes', 1),
('ACCOUNTANT', 'Accountant', 'Reports, expenses, cash reconciliation and day closing', 1);

-- ---------------------------------------------------------------------
-- Permissions
-- ---------------------------------------------------------------------
INSERT INTO permissions (code, name, module, description) VALUES
('DASHBOARD_VIEW', 'View dashboard', 'DASHBOARD', 'View role-specific dashboards'),
('FLOOR_VIEW', 'View floor plan', 'FLOOR', 'View floors, sections and tables'),
('FLOOR_MANAGE', 'Manage floors & layout', 'FLOOR', 'Create floors/sections, move tables on the floor plan'),
('TABLE_MANAGE', 'Manage tables', 'FLOOR', 'Add, edit, deactivate, merge, split and assign tables'),
('TABLE_SESSION_MANAGE', 'Manage table sessions', 'FLOOR', 'Open, verify and close dine-in table sessions'),
('QR_MANAGE', 'Manage QR codes', 'FLOOR', 'Generate, revoke and toggle QR ordering'),
('RESERVATION_VIEW', 'View reservations', 'RESERVATION', 'View reservation list and calendar'),
('RESERVATION_CREATE', 'Create reservations', 'RESERVATION', 'Create reservations and waitlist entries'),
('RESERVATION_MANAGE', 'Manage reservations', 'RESERVATION', 'Confirm, check-in, seat, cancel and complete reservations'),
('CUSTOMER_VIEW', 'View customers', 'CRM', 'View customer profiles and history'),
('CUSTOMER_MANAGE', 'Manage customers', 'CRM', 'Create and edit customers, loyalty and consent'),
('MENU_VIEW', 'View menu', 'MENU', 'View menu categories, items and recipes'),
('MENU_MANAGE', 'Manage menu', 'MENU', 'Create and edit categories, items, variants, add-ons and recipes'),
('ORDER_VIEW', 'View orders', 'ORDER', 'View orders and order details'),
('ORDER_CREATE', 'Create orders', 'ORDER', 'Take waiter-assisted and POS orders'),
('ORDER_MANAGE', 'Manage orders', 'ORDER', 'Accept, modify, transfer, merge and split orders'),
('ORDER_CANCEL', 'Cancel order items', 'ORDER', 'Cancel order items with a mandatory reason'),
('ORDER_COMP_APPROVE', 'Approve complimentary items', 'ORDER', 'Approve complimentary items'),
('KITCHEN_VIEW', 'View kitchen display', 'KITCHEN', 'Access kitchen display screen'),
('KITCHEN_MANAGE', 'Process kitchen tickets', 'KITCHEN', 'Accept, prepare and mark kitchen items ready'),
('BAR_VIEW', 'View bar display', 'BAR', 'Access bar display screen'),
('BAR_MANAGE', 'Process bar tickets', 'BAR', 'Accept, prepare and mark bar items ready'),
('BAR_AGE_VERIFY', 'Verify alcohol age', 'BAR', 'Staff-controlled age verification for alcohol service'),
('POS_ACCESS', 'Access POS', 'BILLING', 'Open the point-of-sale interface'),
('BILLING_MANAGE', 'Generate & manage bills', 'BILLING', 'Generate invoices, split, merge and transfer bills'),
('PAYMENT_MANAGE', 'Manage payments', 'BILLING', 'Record, reconcile and verify payments'),
('REFUND_MANAGE', 'Manage refunds', 'BILLING', 'Create and approve refunds'),
('DISCOUNT_APPLY', 'Apply discounts', 'BILLING', 'Apply discounts and coupons'),
('INVENTORY_VIEW', 'View inventory', 'INVENTORY', 'View stock, batches and movements'),
('INVENTORY_MANAGE', 'Manage inventory', 'INVENTORY', 'Add stock, adjust, wastage and transfers'),
('SUPPLIER_VIEW', 'View suppliers', 'PURCHASE', 'View suppliers and purchase history'),
('SUPPLIER_MANAGE', 'Manage suppliers', 'PURCHASE', 'Create and edit suppliers'),
('PURCHASE_MANAGE', 'Manage purchases', 'PURCHASE', 'Create purchase orders, receipts, returns and supplier payments'),
('STAFF_VIEW', 'View staff', 'STAFF', 'View staff profiles and performance'),
('STAFF_MANAGE', 'Manage staff', 'STAFF', 'Create and manage staff profiles'),
('SHIFT_MANAGE', 'Manage shifts', 'STAFF', 'Schedule shifts, assign staff and attendance'),
('CASH_REGISTER_MANAGE', 'Manage cash register', 'FINANCE', 'Open/close register, cash in/out and day closing'),
('EXPENSE_MANAGE', 'Manage expenses', 'FINANCE', 'Record and approve expenses'),
('REPORT_VIEW', 'View reports', 'REPORTS', 'Access sales, operations and finance reports'),
('ANALYTICS_VIEW', 'View analytics', 'REPORTS', 'Access business analytics and charts'),
('FEEDBACK_VIEW', 'View feedback', 'FEEDBACK', 'View customer feedback and complaints'),
('FEEDBACK_MANAGE', 'Manage feedback', 'FEEDBACK', 'Resolve complaints and add internal notes'),
('NOTIFICATION_VIEW', 'View notifications', 'NOTIFICATION', 'View in-app notifications'),
('SETTINGS_VIEW', 'View settings', 'SETTINGS', 'View restaurant settings'),
('SETTINGS_MANAGE', 'Manage settings', 'SETTINGS', 'Update restaurant settings, taxes and configuration'),
('USER_VIEW', 'View users', 'ADMIN', 'View user accounts'),
('USER_MANAGE', 'Manage users', 'ADMIN', 'Create, activate, deactivate users and reset passwords'),
('ROLE_MANAGE', 'Manage roles & permissions', 'ADMIN', 'Configure role permissions'),
('AUDIT_VIEW', 'View audit logs', 'ADMIN', 'View audit, login history and activity logs');

-- ---------------------------------------------------------------------
-- Role → permission mapping
-- ---------------------------------------------------------------------
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p WHERE r.code = 'SUPER_ADMIN';

-- Owner has every permission (full business visibility).
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p WHERE r.code = 'OWNER';

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'GENERAL_MANAGER'
  AND p.code NOT IN ('ROLE_MANAGE');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'RESTAURANT_MANAGER'
  AND p.code IN ('DASHBOARD_VIEW','FLOOR_VIEW','FLOOR_MANAGE','TABLE_MANAGE','TABLE_SESSION_MANAGE','QR_MANAGE',
                 'RESERVATION_VIEW','RESERVATION_CREATE','RESERVATION_MANAGE','CUSTOMER_VIEW','CUSTOMER_MANAGE',
                 'MENU_VIEW','ORDER_VIEW','ORDER_CREATE','ORDER_MANAGE','ORDER_CANCEL','ORDER_COMP_APPROVE',
                 'KITCHEN_VIEW','BAR_VIEW','BAR_AGE_VERIFY','POS_ACCESS','BILLING_MANAGE','PAYMENT_MANAGE',
                 'DISCOUNT_APPLY','INVENTORY_VIEW','STAFF_VIEW','REPORT_VIEW','ANALYTICS_VIEW',
                 'FEEDBACK_VIEW','FEEDBACK_MANAGE','NOTIFICATION_VIEW','SETTINGS_VIEW','AUDIT_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'RECEPTIONIST'
  AND p.code IN ('DASHBOARD_VIEW','FLOOR_VIEW','TABLE_SESSION_MANAGE','QR_MANAGE',
                 'RESERVATION_VIEW','RESERVATION_CREATE','RESERVATION_MANAGE',
                 'CUSTOMER_VIEW','CUSTOMER_MANAGE','MENU_VIEW','ORDER_VIEW','FEEDBACK_VIEW','NOTIFICATION_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'CASHIER'
  AND p.code IN ('DASHBOARD_VIEW','FLOOR_VIEW','TABLE_SESSION_MANAGE','ORDER_VIEW','POS_ACCESS',
                 'BILLING_MANAGE','PAYMENT_MANAGE','REFUND_MANAGE','DISCOUNT_APPLY','CUSTOMER_VIEW',
                 'INVENTORY_VIEW','CASH_REGISTER_MANAGE','REPORT_VIEW','FEEDBACK_VIEW','NOTIFICATION_VIEW','MENU_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'WAITER'
  AND p.code IN ('DASHBOARD_VIEW','FLOOR_VIEW','TABLE_SESSION_MANAGE','ORDER_VIEW','ORDER_CREATE','ORDER_MANAGE',
                 'ORDER_CANCEL','MENU_VIEW','CUSTOMER_VIEW','NOTIFICATION_VIEW','KITCHEN_VIEW','BAR_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'KITCHEN_STAFF'
  AND p.code IN ('DASHBOARD_VIEW','KITCHEN_VIEW','KITCHEN_MANAGE','ORDER_VIEW','NOTIFICATION_VIEW','INVENTORY_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'BAR_STAFF'
  AND p.code IN ('DASHBOARD_VIEW','BAR_VIEW','BAR_MANAGE','BAR_AGE_VERIFY','ORDER_VIEW','NOTIFICATION_VIEW','INVENTORY_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'INVENTORY_MANAGER'
  AND p.code IN ('DASHBOARD_VIEW','INVENTORY_VIEW','INVENTORY_MANAGE','SUPPLIER_VIEW','SUPPLIER_MANAGE',
                 'PURCHASE_MANAGE','MENU_VIEW','REPORT_VIEW','NOTIFICATION_VIEW','AUDIT_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'ACCOUNTANT'
  AND p.code IN ('DASHBOARD_VIEW','REPORT_VIEW','ANALYTICS_VIEW','CASH_REGISTER_MANAGE','EXPENSE_MANAGE',
                 'PAYMENT_MANAGE','REFUND_MANAGE','INVENTORY_VIEW','SUPPLIER_VIEW','PURCHASE_MANAGE',
                 'AUDIT_VIEW','NOTIFICATION_VIEW','ORDER_VIEW','SETTINGS_VIEW');

-- ---------------------------------------------------------------------
-- Users (DEMO) – passwords hashed with BCrypt (strength 10)
-- ---------------------------------------------------------------------
INSERT INTO users (username, email, password_hash, full_name, phone, role_id, is_active) VALUES
('superadmin', 'superadmin@theb9lounge.in', '$2a$10$wwy0OHYHnGJkQU9ytYDGMOrSEaU5sBD8dZH1Opt0f6SB4CdyBnJXG', 'B9 Platform Admin', '9800000001', (SELECT id FROM roles WHERE code='SUPER_ADMIN'), 1),
('owner', 'owner@theb9lounge.in', '$2a$10$6sFLjW/2T3VEJ7sdd5Qi6uKegeTel/sjN0ZD2x5rDoJU/Oe04KC1u', 'Aarav Deshmukh', '9800000002', (SELECT id FROM roles WHERE code='OWNER'), 1),
('manager', 'gm@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Rohan Kulkarni', '9800000003', (SELECT id FROM roles WHERE code='GENERAL_MANAGER'), 1),
('rmanager', 'rm@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Priya Nair', '9800000004', (SELECT id FROM roles WHERE code='RESTAURANT_MANAGER'), 1),
('reception', 'reception@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Sneha Patil', '9800000005', (SELECT id FROM roles WHERE code='RECEPTIONIST'), 1),
('cashier', 'cashier@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Vikram Joshi', '9800000006', (SELECT id FROM roles WHERE code='CASHIER'), 1),
('waiter1', 'waiter1@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Imran Shaikh', '9800000007', (SELECT id FROM roles WHERE code='WAITER'), 1),
('waiter2', 'waiter2@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Karan Mehta', '9800000008', (SELECT id FROM roles WHERE code='WAITER'), 1),
('kitchen1', 'kitchen@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Chef Sandeep Rao', '9800000009', (SELECT id FROM roles WHERE code='KITCHEN_STAFF'), 1),
('bar1', 'bar@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Mixologist Neel Verma', '9800000010', (SELECT id FROM roles WHERE code='BAR_STAFF'), 1),
('inventory', 'inventory@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Meera Iyer', '9800000011', (SELECT id FROM roles WHERE code='INVENTORY_MANAGER'), 1),
('accountant', 'accounts@theb9lounge.in', '$2a$10$HbSQDulq.DAoH2okeSHpxe1xGgBXPLapIF21yBnUoxr6f9MMdIqJa', 'Deepak Agarwal', '9800000012', (SELECT id FROM roles WHERE code='ACCOUNTANT'), 1);

INSERT INTO staff_profiles (user_id, employee_code, designation, department, date_of_joining, monthly_salary, is_on_duty)
SELECT u.id, CONCAT('B9-', LPAD(u.id, 4, '0')),
       CASE u.username
         WHEN 'owner' THEN 'Owner' WHEN 'superadmin' THEN 'Platform Administrator'
         WHEN 'manager' THEN 'General Manager' WHEN 'rmanager' THEN 'Restaurant Manager'
         WHEN 'reception' THEN 'Front Desk Executive' WHEN 'cashier' THEN 'Cashier'
         WHEN 'waiter1' THEN 'Captain' WHEN 'waiter2' THEN 'Captain'
         WHEN 'kitchen1' THEN 'Head Chef' WHEN 'bar1' THEN 'Head Bartender'
         WHEN 'inventory' THEN 'Inventory Manager' WHEN 'accountant' THEN 'Accountant'
       END,
       CASE WHEN u.username IN ('kitchen1') THEN 'KITCHEN'
            WHEN u.username IN ('bar1') THEN 'BAR'
            WHEN u.username IN ('inventory') THEN 'STORES'
            WHEN u.username IN ('accountant','cashier') THEN 'FINANCE'
            ELSE 'SERVICE' END,
       '2023-01-15', 45000.00, CASE WHEN u.username IN ('owner','superadmin') THEN 0 ELSE 1 END
FROM users u WHERE u.username IN ('owner','superadmin','manager','rmanager','reception','cashier','waiter1','waiter2','kitchen1','bar1','inventory','accountant');

-- ---------------------------------------------------------------------
-- Restaurant settings & tax categories
-- ---------------------------------------------------------------------
INSERT INTO restaurant_settings (setting_key, setting_value, value_type, category, description, is_public) VALUES
('restaurant.name', 'THE B9 LOUNGE', 'STRING', 'PROFILE', 'Restaurant display name', 1),
('restaurant.tagline', 'Premium Hospitality Management System', 'STRING', 'PROFILE', 'Brand tagline', 1),
('restaurant.logo_url', '', 'STRING', 'PROFILE', 'Logo image URL', 1),
('restaurant.address_line1', 'B9 Signature Towers, Koregaon Park', 'STRING', 'PROFILE', 'Address line 1', 1),
('restaurant.address_line2', 'North Main Road, Pune, Maharashtra 411001', 'STRING', 'PROFILE', 'Address line 2', 1),
('restaurant.phone', '+91 20 4000 9009', 'STRING', 'PROFILE', 'Contact phone', 1),
('restaurant.email', 'hello@theb9lounge.in', 'STRING', 'PROFILE', 'Contact email', 1),
('restaurant.gstin', '27AABCB9L1Z5K1', 'STRING', 'PROFILE', 'Restaurant GSTIN', 1),
('restaurant.fssai', '11522998000912', 'STRING', 'PROFILE', 'FSSAI licence number', 1),
('restaurant.currency', 'INR', 'STRING', 'PROFILE', 'Currency code', 1),
('restaurant.currency_symbol', '₹', 'STRING', 'PROFILE', 'Currency symbol', 1),
('restaurant.timezone', 'Asia/Kolkata', 'STRING', 'PROFILE', 'Restaurant timezone', 1),
('restaurant.opening_hours', '{"mon":"12:00-01:00","tue":"12:00-01:00","wed":"12:00-01:00","thu":"12:00-01:00","fri":"12:00-01:30","sat":"12:00-01:30","sun":"12:00-01:00"}', 'JSON', 'PROFILE', 'Weekly opening hours', 1),
('restaurant.business_days', '["MON","TUE","WED","THU","FRI","SAT","SUN"]', 'JSON', 'PROFILE', 'Business days', 1),
('business.gst_enabled', 'true', 'BOOLEAN', 'TAX', 'GST enabled on bills', 0),
('business.service_charge_percent', '0.00', 'DECIMAL', 'BILLING', 'Service charge percentage', 0),
('business.round_off_enabled', 'true', 'BOOLEAN', 'BILLING', 'Round off invoice totals', 0),
('business.invoice_prefix', 'B9/INV/', 'STRING', 'BILLING', 'Invoice number prefix', 0),
('business.invoice_next_number', '1', 'INTEGER', 'BILLING', 'Next invoice sequence number', 0),
('business.kot_prefix', 'B9/KOT/', 'STRING', 'BILLING', 'KOT prefix', 0),
('business.order_prefix', 'B9/ORD/', 'STRING', 'BILLING', 'Order prefix', 0),
('business.reservation_prefix', 'B9/RES/', 'STRING', 'BILLING', 'Reservation prefix', 0),
('business.slot_duration_minutes', '90', 'INTEGER', 'RESERVATION', 'Default booking slot duration (minutes)', 0),
('business.table_turnaround_minutes', '15', 'INTEGER', 'RESERVATION', 'Table turnaround/cleaning time (minutes)', 0),
('business.max_advance_days', '30', 'INTEGER', 'RESERVATION', 'Max days ahead for reservations', 0),
('business.deposit_enabled', 'false', 'BOOLEAN', 'RESERVATION', 'Require deposit for reservations', 0),
('business.deposit_amount', '1000.00', 'DECIMAL', 'RESERVATION', 'Default reservation deposit', 0),
('qr.ordering_enabled', 'true', 'BOOLEAN', 'QR_SECURITY', 'Global QR ordering switch', 0),
('qr.geofence_enabled', 'true', 'BOOLEAN', 'QR_SECURITY', 'Require GPS geofence verification', 0),
('qr.latitude', '18.5362000', 'DECIMAL', 'QR_SECURITY', 'Restaurant latitude', 0),
('qr.longitude', '73.8939000', 'DECIMAL', 'QR_SECURITY', 'Restaurant longitude', 0),
('qr.radius_meters', '120', 'INTEGER', 'QR_SECURITY', 'Geofence radius in metres', 0),
('qr.require_wifi', 'false', 'BOOLEAN', 'QR_SECURITY', 'Require restaurant Wi-Fi verification', 0),
('qr.allowed_ssids', '["B9-Lounge-Guest","B9-Lounge-Staff"]', 'JSON', 'QR_SECURITY', 'Trusted Wi-Fi SSIDs', 0),
('qr.require_staff_pin', 'false', 'BOOLEAN', 'QR_SECURITY', 'Require staff-issued table PIN as fallback', 0),
('qr.session_duration_minutes', '120', 'INTEGER', 'QR_SECURITY', 'Table session validity (minutes)', 0),
('qr.max_orders_per_session', '20', 'INTEGER', 'QR_SECURITY', 'Max orders per table session', 0),
('qr.token_expiry_minutes', '30', 'INTEGER', 'QR_SECURITY', 'QR token validity window', 0),
('qr.verify_interval_seconds', '600', 'INTEGER', 'QR_SECURITY', 'Re-verification interval for active sessions', 0),
('qr.allow_table_pin_fallback', 'true', 'BOOLEAN', 'QR_SECURITY', 'Allow staff PIN verification fallback', 0),
('qr.rate_limit_per_minute', '30', 'INTEGER', 'QR_SECURITY', 'QR verification rate limit per device', 0),
('loyalty.enabled', 'true', 'BOOLEAN', 'LOYALTY', 'Loyalty programme enabled', 0),
('loyalty.points_per_100', '5', 'INTEGER', 'LOYALTY', 'Points earned per ₹100 spent', 0),
('loyalty.redeem_value', '1', 'DECIMAL', 'LOYALTY', 'Value of 1 point in ₹', 0),
('loyalty.min_redeem_points', '100', 'INTEGER', 'LOYALTY', 'Minimum points to redeem', 0),
('notification.sound_enabled', 'true', 'BOOLEAN', 'NOTIFICATION', 'Sound alerts enabled', 0),
('notification.kitchen_delay_minutes', '20', 'INTEGER', 'NOTIFICATION', 'Kitchen delay alert threshold', 0),
('notification.bar_delay_minutes', '10', 'INTEGER', 'NOTIFICATION', 'Bar delay alert threshold', 0),
('notification.low_stock_alerts', 'true', 'BOOLEAN', 'NOTIFICATION', 'Low stock alerts enabled', 0),
('printer.kitchen_name', 'B9-Kitchen-Thermal', 'STRING', 'PRINTER', 'Kitchen printer', 0),
('printer.bar_name', 'B9-Bar-Thermal', 'STRING', 'PRINTER', 'Bar printer', 0),
('printer.billing_name', 'B9-Billing-Thermal', 'STRING', 'PRINTER', 'Billing printer', 0),
('backup.retention_days', '30', 'INTEGER', 'BACKUP', 'Backup retention days', 0),
('alcohol.legal_drinking_age', '21', 'INTEGER', 'COMPLIANCE', 'Legal drinking age (Maharashtra)', 0),
('alcohol.service_enabled', 'true', 'BOOLEAN', 'COMPLIANCE', 'Alcohol service enabled', 0),
('alcohol.require_age_verification', 'true', 'BOOLEAN', 'COMPLIANCE', 'Require staff age verification before serving alcohol', 0),
('feedback.enabled', 'true', 'BOOLEAN', 'FEEDBACK', 'Customer feedback enabled', 0);

INSERT INTO tax_categories (code, name, rate_percent, applies_to, is_inclusive, is_active) VALUES
('GST_FOOD_5', 'GST – Food & Non-alcoholic Beverages (5%)', 5.00, 'FOOD', 0, 1),
('GST_ALCOHOL_5', 'GST – Alcoholic Beverages (5%)', 5.00, 'ALCOHOL', 0, 1),
('GST_LUXURY_18', 'GST – Luxury / Packaged Items (18%)', 18.00, 'FOOD', 0, 1),
('GST_SERVICE_18', 'GST – Services (18%)', 18.00, 'SERVICE', 0, 1),
('GST_EXEMPT_0', 'GST – Exempt (0%)', 0.00, 'FOOD', 0, 1);

-- ---------------------------------------------------------------------
-- DEMO floors, sections and tables
-- ---------------------------------------------------------------------
INSERT INTO floors (name, description, display_order, is_active) VALUES
('Ground Floor', 'Main dining, bar and lounge', 1, 1),
('Mezzanine', 'VIP and private dining', 2, 1);

INSERT INTO sections (floor_id, name, section_type, description, display_order) VALUES
((SELECT id FROM floors WHERE name='Ground Floor'), 'Indoor Dining', 'INDOOR', 'Main air-conditioned dining hall', 1),
((SELECT id FROM floors WHERE name='Ground Floor'), 'Outdoor Seating', 'OUTDOOR', 'Garden terrace seating', 2),
((SELECT id FROM floors WHERE name='Ground Floor'), 'Lounge', 'LOUNGE', 'Signature cocktail lounge', 3),
((SELECT id FROM floors WHERE name='Ground Floor'), 'Bar Counter', 'BAR_COUNTER', 'High-seat bar counter', 4),
((SELECT id FROM floors WHERE name='Mezzanine'), 'VIP Section', 'VIP', 'Exclusive VIP lounge', 1),
((SELECT id FROM floors WHERE name='Mezzanine'), 'Private Dining', 'PRIVATE_DINING', 'Private dining rooms', 2);

INSERT INTO restaurant_tables (table_number, name, capacity, min_capacity, floor_id, section_id, table_type, status, pos_x, pos_y, shape, assigned_waiter_id, qr_ordering_enabled, is_active) VALUES
('T01', 'Indoor 01', 2, 1, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Indoor Dining'), 'STANDARD', 'AVAILABLE', 40, 60, 'ROUND', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('T02', 'Indoor 02', 4, 2, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Indoor Dining'), 'STANDARD', 'AVAILABLE', 140, 60, 'SQUARE', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('T03', 'Indoor 03', 4, 2, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Indoor Dining'), 'STANDARD', 'AVAILABLE', 240, 60, 'SQUARE', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('T04', 'Indoor 04', 6, 4, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Indoor Dining'), 'FAMILY', 'AVAILABLE', 340, 60, 'RECTANGLE', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('T05', 'Terrace 01', 4, 2, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Outdoor Seating'), 'STANDARD', 'AVAILABLE', 40, 200, 'ROUND', (SELECT id FROM users WHERE username='waiter2'), 1, 1),
('T06', 'Terrace 02', 4, 2, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Outdoor Seating'), 'STANDARD', 'AVAILABLE', 140, 200, 'ROUND', (SELECT id FROM users WHERE username='waiter2'), 1, 1),
('T07', 'Terrace 03', 8, 4, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Outdoor Seating'), 'GROUP', 'AVAILABLE', 260, 200, 'RECTANGLE', (SELECT id FROM users WHERE username='waiter2'), 1, 1),
('L01', 'Lounge 01', 4, 2, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Lounge'), 'LOUNGE', 'AVAILABLE', 40, 360, 'ROUND', (SELECT id FROM users WHERE username='waiter2'), 1, 1),
('L02', 'Lounge 02', 4, 2, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Lounge'), 'LOUNGE', 'AVAILABLE', 150, 360, 'ROUND', (SELECT id FROM users WHERE username='waiter2'), 1, 1),
('L03', 'Lounge 03', 6, 3, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Lounge'), 'LOUNGE', 'AVAILABLE', 280, 360, 'RECTANGLE', (SELECT id FROM users WHERE username='waiter2'), 1, 1),
('B01', 'Bar Seat 01', 1, 1, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Bar Counter'), 'BAR_SEAT', 'AVAILABLE', 40, 500, 'ROUND', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('B02', 'Bar Seat 02', 1, 1, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Bar Counter'), 'BAR_SEAT', 'AVAILABLE', 110, 500, 'ROUND', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('B03', 'Bar Seat 03', 1, 1, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Bar Counter'), 'BAR_SEAT', 'AVAILABLE', 180, 500, 'ROUND', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('B04', 'Bar Seat 04', 1, 1, (SELECT id FROM floors WHERE name='Ground Floor'), (SELECT id FROM sections WHERE name='Bar Counter'), 'BAR_SEAT', 'AVAILABLE', 250, 500, 'ROUND', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('V01', 'VIP Booth 01', 6, 4, (SELECT id FROM floors WHERE name='Mezzanine'), (SELECT id FROM sections WHERE name='VIP Section'), 'VIP', 'AVAILABLE', 60, 80, 'RECTANGLE', (SELECT id FROM users WHERE username='waiter2'), 1, 1),
('V02', 'VIP Booth 02', 6, 4, (SELECT id FROM floors WHERE name='Mezzanine'), (SELECT id FROM sections WHERE name='VIP Section'), 'VIP', 'AVAILABLE', 240, 80, 'RECTANGLE', (SELECT id FROM users WHERE username='waiter2'), 1, 1),
('P01', 'Private Room 01', 10, 6, (SELECT id FROM floors WHERE name='Mezzanine'), (SELECT id FROM sections WHERE name='Private Dining'), 'PRIVATE', 'AVAILABLE', 60, 260, 'RECTANGLE', (SELECT id FROM users WHERE username='waiter1'), 1, 1),
('P02', 'Private Room 02', 12, 8, (SELECT id FROM floors WHERE name='Mezzanine'), (SELECT id FROM sections WHERE name='Private Dining'), 'PRIVATE', 'AVAILABLE', 300, 260, 'RECTANGLE', (SELECT id FROM users WHERE username='waiter1'), 1, 1);

-- Placeholder QR records (token secrets are generated securely by the application
-- when an admin regenerates/forwards the QR; these rows carry unique token ids).
INSERT INTO qr_codes (table_id, token_id, version, secret_salt, status, label, generated_by)
SELECT t.id, CONCAT('B9T-', t.table_number, '-V1'),
       (SELECT COALESCE(MAX(c.version), 0) + 1 FROM qr_codes c WHERE c.table_id = t.id),
       'pending-app-generation', 'ACTIVE', CONCAT('Table ', t.table_number), (SELECT id FROM users WHERE username='owner')
FROM restaurant_tables t;

-- ---------------------------------------------------------------------
-- DEMO menu: categories, items, variants, add-ons
-- ---------------------------------------------------------------------
INSERT INTO menu_categories (name, slug, description, category_type, display_order, is_active, is_alcoholic, station) VALUES
('Starters', 'starters', 'Small plates to begin the evening', 'FOOD', 1, 1, 0, 'KITCHEN'),
('Main Course', 'main-course', 'Signature mains from our kitchen', 'FOOD', 2, 1, 0, 'KITCHEN'),
('Indian Cuisine', 'indian-cuisine', 'Regional Indian classics', 'FOOD', 3, 1, 0, 'KITCHEN'),
('Continental', 'continental', 'European-inspired plates', 'FOOD', 4, 1, 0, 'KITCHEN'),
('Chinese', 'chinese', 'Wok-tossed favourites', 'FOOD', 5, 1, 0, 'KITCHEN'),
('Snacks', 'snacks', 'Bar bites and quick snacks', 'FOOD', 6, 1, 0, 'KITCHEN'),
('Desserts', 'desserts', 'Sweet finishes', 'FOOD', 7, 1, 0, 'KITCHEN'),
('Mocktails', 'mocktails', 'Zero-proof signature blends', 'BEVERAGE', 8, 1, 0, 'BAR'),
('Cocktails', 'cocktails', 'Crafted by our mixologists', 'BEVERAGE', 9, 1, 1, 'BAR'),
('Beer', 'beer', 'Chilled draught and bottled beers', 'BEVERAGE', 10, 1, 1, 'BAR'),
('Wine', 'wine', 'Curated reds, whites and sparkling', 'BEVERAGE', 11, 1, 1, 'BAR'),
('Spirits', 'spirits', 'Single malts, gins and fine spirits', 'BEVERAGE', 12, 1, 1, 'BAR'),
('Premium Beverages', 'premium-beverages', 'Imported and artisanal soft beverages', 'BEVERAGE', 13, 1, 0, 'BAR'),
('Combos', 'combos', 'Curated pairings and combo offers', 'FOOD', 14, 1, 0, 'KITCHEN'),
('Special Offers', 'special-offers', 'Limited-time chef specials', 'FOOD', 15, 1, 0, 'KITCHEN');

INSERT INTO menu_items (category_id, name, description, price, tax_category_id, food_type, prep_station, prep_time_minutes, is_available, is_alcoholic, alcohol_percent, min_age_required, allergens, is_recommended, is_bestseller, is_demo, sort_order) VALUES
((SELECT id FROM menu_categories WHERE slug='starters'), 'Truffle Mushroom Crostini', 'Sourdough crostini, wild mushrooms, truffle oil and parmesan', 460.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 12, 1, 0, NULL, 0, 'Gluten, Dairy', 1, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='starters'), 'Smoked Chicken Tikka Flatbread', 'Charred flatbread with smoked chicken tikka and mint drizzle', 520.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'NON_VEG', 'KITCHEN', 15, 1, 0, NULL, 0, 'Gluten, Dairy', 1, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='starters'), 'Beetroot & Feta Galette', 'Roasted beetroot, feta and balsamic glaze', 410.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 12, 1, 0, NULL, 0, 'Gluten, Dairy', 0, 0, 1, 3),
((SELECT id FROM menu_categories WHERE slug='main-course'), 'B9 Butter Chicken', 'Signature butter chicken with kasuri methi and cream', 690.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'NON_VEG', 'KITCHEN', 20, 1, 0, NULL, 0, 'Dairy', 1, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='main-course'), 'Paneer Lababdar', 'Cottage cheese in a rich tomato-cashew gravy', 560.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 18, 1, 0, NULL, 0, 'Dairy, Nuts', 1, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='main-course'), 'Grilled Norwegian Salmon', 'Salmon fillet, lemon butter sauce and seasonal greens', 1150.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'NON_VEG', 'KITCHEN', 22, 1, 0, NULL, 0, 'Fish, Dairy', 1, 0, 1, 3),
((SELECT id FROM menu_categories WHERE slug='indian-cuisine'), 'Dal B9', 'Slow-cooked black lentils with smoked butter', 420.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 15, 1, 0, NULL, 0, 'Dairy', 0, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='indian-cuisine'), 'Hyderabadi Dum Biryani', 'Aged basmati dum biryani with raita and salan', 620.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'NON_VEG', 'KITCHEN', 25, 1, 0, NULL, 0, 'Dairy, Nuts', 1, 1, 1, 2),
((SELECT id FROM menu_categories WHERE slug='indian-cuisine'), 'Masala Dosa', 'Crisp dosa with potato masala and chutneys', 340.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 15, 1, 0, NULL, 0, 'None', 0, 0, 1, 3),
((SELECT id FROM menu_categories WHERE slug='continental'), 'Wild Mushroom Risotto', 'Creamy arborio, wild mushrooms and truffle oil', 640.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 20, 1, 0, NULL, 0, 'Dairy', 1, 0, 1, 1),
((SELECT id FROM menu_categories WHERE slug='continental'), 'Herb-Crusted Chicken Steak', 'Pan-seared chicken, pepper jus and mash', 780.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'NON_VEG', 'KITCHEN', 22, 1, 0, NULL, 0, 'Dairy', 0, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='chinese'), 'Chilli Garlic Noodles', 'Wok-tossed noodles with chilli garlic sauce', 390.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 14, 1, 0, NULL, 0, 'Gluten, Soy', 0, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='chinese'), 'Kung Pao Chicken', 'Spicy wok-tossed chicken with roasted peanuts', 560.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'NON_VEG', 'KITCHEN', 16, 1, 0, NULL, 0, 'Nuts, Soy', 1, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='snacks'), 'Truffle Parmesan Fries', 'Hand-cut fries with truffle oil and parmesan', 320.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 10, 1, 0, NULL, 0, 'Dairy', 1, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='snacks'), 'Peri Peri Paneer Bites', 'Crisp paneer bites tossed in peri peri', 380.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'KITCHEN', 12, 1, 0, NULL, 0, 'Dairy, Gluten', 0, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='desserts'), 'Molten Chocolate Lava Cake', 'Warm dark chocolate cake with vanilla bean ice cream', 420.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'DESSERT', 14, 1, 0, NULL, 0, 'Gluten, Dairy, Egg', 1, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='desserts'), 'Rose Pistachio Kulfi', 'Traditional kulfi with rose and pistachio', 300.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'DESSERT', 8, 1, 0, NULL, 0, 'Dairy, Nuts', 0, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='mocktails'), 'Virgin Mojito', 'Lime, mint and soda', 280.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'BAR', 6, 1, 0, 0.00, 0, 'None', 0, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='mocktails'), 'Blue Lagoon', 'Blue curacao syrup, lemon and soda', 300.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'BAR', 6, 1, 0, 0.00, 0, 'None', 1, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='cocktails'), 'B9 Signature Old Fashioned', 'Bourbon, bitters, orange peel and smoked sugar', 850.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 7, 1, 1, 40.00, 21, 'Sulphites', 1, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='cocktails'), 'Koregaon Cooler', 'Gin, cucumber, elderflower and tonic', 780.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 6, 1, 1, 15.00, 21, 'None', 1, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='cocktails'), 'Spiced Guava Margarita', 'Tequila, guava nectar, chilli salt rim', 820.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 7, 1, 1, 20.00, 21, 'None', 0, 0, 1, 3),
((SELECT id FROM menu_categories WHERE slug='beer'), 'Craft Wheat Beer Pint', 'Unfiltered wheat beer, 500 ml', 380.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 3, 1, 1, 5.00, 21, 'Gluten', 0, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='beer'), 'Imported Lager Bottle', 'Crisp lager, 330 ml', 450.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 2, 1, 1, 5.00, 21, 'Gluten', 0, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='wine'), 'Sula Sauvignon Blanc', 'Crisp white wine, glass 150 ml', 650.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 2, 1, 1, 13.00, 21, 'Sulphites', 1, 0, 1, 1),
((SELECT id FROM menu_categories WHERE slug='wine'), 'Fratelli Sette', 'Full-bodied red wine, glass 150 ml', 950.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 2, 1, 1, 14.00, 21, 'Sulphites', 0, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='spirits'), 'Single Malt 60 ml', 'Amrut Fusion single malt, 60 ml pour', 1100.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 2, 1, 1, 50.00, 21, 'Gluten', 1, 1, 1, 1),
((SELECT id FROM menu_categories WHERE slug='spirits'), 'Premium Gin 60 ml', 'Small-batch Indian gin, 60 ml pour', 720.00, (SELECT id FROM tax_categories WHERE code='GST_ALCOHOL_5'), 'VEG', 'BAR', 2, 1, 1, 40.00, 21, 'None', 0, 0, 1, 2),
((SELECT id FROM menu_categories WHERE slug='premium-beverages'), 'Himalayan Sparkling Water', '750 ml mineral sparkling water', 220.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'BAR', 2, 1, 0, NULL, 0, 'None', 0, 0, 1, 1),
((SELECT id FROM menu_categories WHERE slug='premium-beverages'), 'Cold Brew Coffee', 'Slow-dripped cold brew, 300 ml', 260.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'VEG', 'BAR', 4, 1, 0, NULL, 0, 'None', 0, 1, 1, 2),
((SELECT id FROM menu_categories WHERE slug='combos'), 'Grills & Chills Combo', 'Chicken tikka flatbread + craft beer pint', 820.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'NON_VEG', 'KITCHEN', 18, 1, 0, NULL, 0, 'Gluten, Dairy', 1, 0, 1, 1),
((SELECT id FROM menu_categories WHERE slug='special-offers'), 'Chef''s Tasting Platter', 'Selection of five signature bites', 990.00, (SELECT id FROM tax_categories WHERE code='GST_FOOD_5'), 'NON_VEG', 'KITCHEN', 25, 1, 0, NULL, 0, 'Dairy, Gluten, Nuts', 1, 0, 1, 1);

-- Variants
INSERT INTO menu_variants (menu_item_id, name, price, is_default, is_active) VALUES
((SELECT id FROM menu_items WHERE name='B9 Butter Chicken'), 'Half', 690.00, 1, 1),
((SELECT id FROM menu_items WHERE name='B9 Butter Chicken'), 'Full', 1240.00, 0, 1),
((SELECT id FROM menu_items WHERE name='Hyderabadi Dum Biryani'), 'Single', 620.00, 1, 1),
((SELECT id FROM menu_items WHERE name='Hyderabadi Dum Biryani'), 'Family Pack', 1550.00, 0, 1),
((SELECT id FROM menu_items WHERE name='Single Malt 60 ml'), '60 ml', 1100.00, 1, 1),
((SELECT id FROM menu_items WHERE name='Single Malt 60 ml'), '90 ml', 1590.00, 0, 1),
((SELECT id FROM menu_items WHERE name='Craft Wheat Beer Pint'), '330 ml', 280.00, 1, 1),
((SELECT id FROM menu_items WHERE name='Craft Wheat Beer Pint'), '500 ml', 380.00, 0, 1),
((SELECT id FROM menu_items WHERE name='Sula Sauvignon Blanc'), 'Glass 150 ml', 650.00, 1, 1),
((SELECT id FROM menu_items WHERE name='Sula Sauvignon Blanc'), 'Bottle 750 ml', 2950.00, 0, 1);

-- Add-ons
INSERT INTO menu_addons (name, price, is_active) VALUES
('Extra Cheese', 60.00, 1),
('Extra Butter Sauce', 40.00, 1),
('Extra Spicy', 0.00, 1),
('Extra Ice', 0.00, 1),
('Fresh Lime', 20.00, 1),
('Tonic Water', 60.00, 1),
('Smoked Rim', 50.00, 1),
('Gluten-Free Base', 80.00, 1);

INSERT INTO menu_item_addons (menu_item_id, addon_id)
SELECT m.id, a.id FROM menu_items m, menu_addons a
WHERE (m.name IN ('B9 Butter Chicken','Paneer Lababdar','Wild Mushroom Risotto','Truffle Parmesan Fries') AND a.name IN ('Extra Cheese','Extra Butter Sauce'))
   OR (m.name IN ('B9 Signature Old Fashioned','Koregaon Cooler','Spiced Guava Margarita') AND a.name IN ('Extra Ice','Fresh Lime','Smoked Rim','Tonic Water'))
   OR (m.name IN ('Chilli Garlic Noodles','Kung Pao Chicken') AND a.name IN ('Extra Spicy'))
   OR (m.name IN ('Truffle Mushroom Crostini','Smoked Chicken Tikka Flatbread') AND a.name IN ('Gluten-Free Base'));

-- ---------------------------------------------------------------------
-- DEMO inventory, suppliers, recipes
-- ---------------------------------------------------------------------
INSERT INTO inventory_items (sku, name, category, storage_area, unit, current_stock, reorder_level, unit_cost) VALUES
('ING-CHK-001', 'Chicken Breast', 'MEAT', 'KITCHEN', 'GM', 18000.000, 5000.000, 0.38),
('ING-PAN-001', 'Paneer', 'DAIRY', 'KITCHEN', 'GM', 9000.000, 3000.000, 0.42),
('ING-MUS-001', 'Button Mushroom', 'VEGETABLES', 'KITCHEN', 'GM', 6000.000, 2000.000, 0.25),
('ING-TRU-001', 'Truffle Oil', 'FOOD_INGREDIENT', 'KITCHEN', 'ML', 4500.000, 1000.000, 4.20),
('ING-SAL-001', 'Norwegian Salmon Fillet', 'MEAT', 'KITCHEN', 'GM', 7000.000, 2000.000, 1.65),
('ING-RIC-001', 'Arborio Rice', 'FOOD_INGREDIENT', 'KITCHEN', 'GM', 12000.000, 3000.000, 0.22),
('ING-BAS-001', 'Aged Basmati Rice', 'FOOD_INGREDIENT', 'KITCHEN', 'GM', 20000.000, 5000.000, 0.16),
('ING-DAL-001', 'Black Lentils', 'FOOD_INGREDIENT', 'KITCHEN', 'GM', 8000.000, 2000.000, 0.14),
('ING-CRE-001', 'Fresh Cream', 'DAIRY', 'KITCHEN', 'ML', 14000.000, 4000.000, 0.19),
('ING-BUT-001', 'Butter', 'DAIRY', 'KITCHEN', 'GM', 6000.000, 1500.000, 0.55),
('ING-POT-001', 'Potato', 'VEGETABLES', 'KITCHEN', 'GM', 25000.000, 6000.000, 0.04),
('ING-FLO-001', 'Refined Flour', 'FOOD_INGREDIENT', 'KITCHEN', 'GM', 20000.000, 5000.000, 0.05),
('ING-CHO-001', 'Dark Chocolate Couverture', 'FOOD_INGREDIENT', 'KITCHEN', 'GM', 4000.000, 1000.000, 0.85),
('ING-EGG-001', 'Eggs', 'DAIRY', 'KITCHEN', 'PIECE', 360.000, 120.000, 0.12),
('BAR-WHK-001', 'Amrut Fusion Single Malt', 'LIQUOR', 'BAR', 'BOTTLE', 24.000, 6.000, 4200.00),
('BAR-GIN-001', 'Stranger & Sons Gin', 'LIQUOR', 'BAR', 'BOTTLE', 30.000, 8.000, 2400.00),
('BAR-BRB-001', 'Bourbon Whiskey', 'LIQUOR', 'BAR', 'BOTTLE', 18.000, 5.000, 3100.00),
('BAR-TEQ-001', 'Blanco Tequila', 'LIQUOR', 'BAR', 'BOTTLE', 20.000, 5.000, 3600.00),
('BAR-VOD-001', 'Premium Vodka', 'LIQUOR', 'BAR', 'BOTTLE', 22.000, 6.000, 1900.00),
('BAR-RUM-001', 'Aged Rum', 'LIQUOR', 'BAR', 'BOTTLE', 20.000, 5.000, 1700.00),
('BAR-WIN-RED-001', 'Fratelli Sette (Red)', 'WINE', 'BAR', 'BOTTLE', 36.000, 10.000, 1200.00),
('BAR-WIN-WHT-001', 'Sula Sauvignon Blanc (White)', 'WINE', 'BAR', 'BOTTLE', 42.000, 10.000, 900.00),
('BAR-BEER-001', 'Craft Wheat Beer Keg', 'BEER', 'BAR', 'LITRE', 150.000, 40.000, 180.00),
('BAR-BEER-002', 'Imported Lager', 'BEER', 'BAR', 'BOTTLE', 120.000, 36.000, 190.00),
('BAR-MIX-001', 'Tonic Water', 'SOFT_DRINKS', 'BAR', 'BOTTLE', 96.000, 24.000, 70.00),
('BAR-MIX-002', 'Soda Water', 'SOFT_DRINKS', 'BAR', 'BOTTLE', 144.000, 36.000, 25.00),
('BAR-MIX-003', 'Blue Curacao Syrup', 'SOFT_DRINKS', 'BAR', 'ML', 4000.000, 1000.000, 0.35),
('BAR-MIX-004', 'Guava Nectar', 'SOFT_DRINKS', 'BAR', 'ML', 6000.000, 1500.000, 0.12),
('BAR-MIX-005', 'Elderflower Cordial', 'SOFT_DRINKS', 'BAR', 'ML', 3000.000, 800.000, 0.60),
('BAR-MIX-006', 'Fresh Lime', 'VEGETABLES', 'BAR', 'PIECE', 200.000, 60.000, 3.50),
('BAR-MIX-007', 'Fresh Mint', 'VEGETABLES', 'BAR', 'GM', 1500.000, 400.000, 0.20),
('BAR-MIX-008', 'Angostura Bitters', 'LIQUOR', 'BAR', 'ML', 900.000, 200.000, 2.80),
('BAR-MIX-009', 'Orange Peel', 'VEGETABLES', 'BAR', 'GM', 800.000, 200.000, 0.15),
('PKG-GLS-001', 'Cocktail Glass', 'PACKAGING', 'BAR', 'PIECE', 120.000, 30.000, 85.00),
('CON-NAP-001', 'Paper Napkin', 'CONSUMABLES', 'KITCHEN', 'PIECE', 2000.000, 400.000, 1.20);

INSERT INTO suppliers (supplier_code, name, contact_person, phone, email, category, address, gstin, is_active) VALUES
('SUP-FRESH-01', 'Pune Fresh Produce Co.', 'Ramesh Pawar', '9822001001', 'orders@punefresh.in', 'VEGETABLES', 'Market Yard, Pune', '27AACFP1234A1Z5', 1),
('SUP-MEAT-01', 'Deccan Prime Meats', 'Sunil Kamble', '9822001002', 'sales@deccanprime.in', 'MEAT', 'Hadapsar, Pune', '27AADCD5678B1Z2', 1),
('SUP-DAIRY-01', 'Sahyadri Dairy Distributors', 'Anita Shinde', '9822001003', 'dist@sahyadridairy.in', 'DAIRY', 'Baner, Pune', '27AAECS9012C1Z9', 1),
('SUP-BEV-01', 'Elite Beverages & Spirits', 'Manoj Kapoor', '9822001004', 'elite.bev@partner.in', 'LIQUOR', 'Wakad, Pune', '27AABCE3456D1Z4', 1),
('SUP-PKG-01', 'Metro Packaging Supplies', 'Farid Khan', '9822001005', 'metro.pack@supply.in', 'PACKAGING', 'Chinchwad, Pune', '27AAECM7890E1Z7', 1);

INSERT INTO recipes (menu_item_id, name, yield_quantity, is_active) VALUES
((SELECT id FROM menu_items WHERE name='Wild Mushroom Risotto'), 'Wild Mushroom Risotto – standard', 1.000, 1),
((SELECT id FROM menu_items WHERE name='B9 Signature Old Fashioned'), 'B9 Signature Old Fashioned – standard', 1.000, 1),
((SELECT id FROM menu_items WHERE name='Koregaon Cooler'), 'Koregaon Cooler – standard', 1.000, 1),
((SELECT id FROM menu_items WHERE name='B9 Butter Chicken'), 'B9 Butter Chicken – half', 1.000, 1),
((SELECT id FROM menu_items WHERE name='Craft Wheat Beer Pint'), 'Craft Wheat Beer Pint – 500 ml', 1.000, 1);

-- Recipe ingredients (amounts stored in the ingredient's base unit: ML or GM)
INSERT INTO recipe_ingredients (recipe_id, inventory_item_id, quantity, unit, is_optional) VALUES
((SELECT id FROM recipes WHERE name='Wild Mushroom Risotto – standard'), (SELECT id FROM inventory_items WHERE sku='ING-RIC-001'), 120.000, 'GM', 0),
((SELECT id FROM recipes WHERE name='Wild Mushroom Risotto – standard'), (SELECT id FROM inventory_items WHERE sku='ING-MUS-001'), 150.000, 'GM', 0),
((SELECT id FROM recipes WHERE name='Wild Mushroom Risotto – standard'), (SELECT id FROM inventory_items WHERE sku='ING-CRE-001'), 70.000, 'ML', 0),
((SELECT id FROM recipes WHERE name='Wild Mushroom Risotto – standard'), (SELECT id FROM inventory_items WHERE sku='ING-BUT-001'), 20.000, 'GM', 0),
((SELECT id FROM recipes WHERE name='Wild Mushroom Risotto – standard'), (SELECT id FROM inventory_items WHERE sku='ING-TRU-001'), 5.000, 'ML', 1),
((SELECT id FROM recipes WHERE name='B9 Signature Old Fashioned – standard'), (SELECT id FROM inventory_items WHERE sku='BAR-BRB-001'), 60.000, 'ML', 0),
((SELECT id FROM recipes WHERE name='B9 Signature Old Fashioned – standard'), (SELECT id FROM inventory_items WHERE sku='BAR-MIX-008'), 4.000, 'ML', 0),
((SELECT id FROM recipes WHERE name='B9 Signature Old Fashioned – standard'), (SELECT id FROM inventory_items WHERE sku='BAR-MIX-009'), 5.000, 'GM', 0),
((SELECT id FROM recipes WHERE name='Koregaon Cooler – standard'), (SELECT id FROM inventory_items WHERE sku='BAR-GIN-001'), 60.000, 'ML', 0),
((SELECT id FROM recipes WHERE name='Koregaon Cooler – standard'), (SELECT id FROM inventory_items WHERE sku='BAR-MIX-005'), 20.000, 'ML', 0),
((SELECT id FROM recipes WHERE name='Koregaon Cooler – standard'), (SELECT id FROM inventory_items WHERE sku='BAR-MIX-001'), 100.000, 'ML', 0),
((SELECT id FROM recipes WHERE name='B9 Butter Chicken – half'), (SELECT id FROM inventory_items WHERE sku='ING-CHK-001'), 220.000, 'GM', 0),
((SELECT id FROM recipes WHERE name='B9 Butter Chicken – half'), (SELECT id FROM inventory_items WHERE sku='ING-CRE-001'), 80.000, 'ML', 0),
((SELECT id FROM recipes WHERE name='B9 Butter Chicken – half'), (SELECT id FROM inventory_items WHERE sku='ING-BUT-001'), 30.000, 'GM', 0),
((SELECT id FROM recipes WHERE name='Craft Wheat Beer Pint – 500 ml'), (SELECT id FROM inventory_items WHERE sku='BAR-BEER-001'), 500.000, 'ML', 0);

-- ---------------------------------------------------------------------
-- DEMO customers, loyalty, reservations, discount & feedback
-- ---------------------------------------------------------------------
INSERT INTO customers (customer_code, full_name, mobile, email, date_of_birth, anniversary_date, segment, is_vip, marketing_consent, consent_whatsapp, consent_email, consent_sms, total_visits, total_spend, is_demo) VALUES
('B9C-0001', 'Ananya Sharma', '9822011101', 'ananya.sharma@example.com', '1994-03-18', '2021-02-14', 'VIP', 1, 1, 1, 1, 0, 14, 48200.00, 1),
('B9C-0002', 'Rahul Deshpande', '9822011102', 'rahul.d@example.com', '1989-11-02', NULL, 'REGULAR', 0, 1, 1, 0, 1, 9, 21650.00, 1),
('B9C-0003', 'Sara Fernandes', '9822011103', 'sara.f@example.com', '1996-07-25', '2023-12-01', 'REGULAR', 1, 0, 0, 0, 0, 6, 15900.00, 1),
('B9C-0004', 'Kabir Malhotra', '9822011104', 'kabir.m@example.com', '1992-01-12', NULL, 'NEW', 0, 1, 1, 1, 1, 2, 5400.00, 1),
('B9C-0005', 'Meenakshi Rao', '9822011105', 'meenakshi.rao@example.com', '1985-09-09', '2010-05-20', 'INACTIVE', 0, 0, 0, 0, 0, 1, 2300.00, 1);

INSERT INTO loyalty_accounts (customer_id, membership_plan, points_balance, tier, lifetime_points, is_active)
SELECT c.id, CASE WHEN c.is_vip = 1 THEN 'PLATINUM' ELSE 'STANDARD' END,
       CASE c.customer_code WHEN 'B9C-0001' THEN 2410 WHEN 'B9C-0002' THEN 1080 WHEN 'B9C-0003' THEN 790 WHEN 'B9C-0004' THEN 270 ELSE 115 END,
       CASE WHEN c.customer_code='B9C-0001' THEN 'GOLD' WHEN c.customer_code='B9C-0002' THEN 'SILVER' ELSE 'BRONZE' END,
       CASE c.customer_code WHEN 'B9C-0001' THEN 2410 WHEN 'B9C-0002' THEN 1080 WHEN 'B9C-0003' THEN 790 WHEN 'B9C-0004' THEN 270 ELSE 115 END, 1
FROM customers c;

INSERT INTO loyalty_transactions (loyalty_account_id, transaction_type, points, balance_after, reference_type, description)
SELECT la.id, 'EARN', la.points_balance, la.points_balance, 'SEED', 'Opening demo loyalty balance'
FROM loyalty_accounts la;

INSERT INTO discounts (code, name, discount_type, value, max_discount, min_order_amount, applies_to, valid_from, valid_until, usage_limit, is_active) VALUES
('B9WELCOME10', 'Welcome 10% Off', 'PERCENTAGE', 10.00, 500.00, 1000.00, 'BILL', '2024-01-01 00:00:00', '2030-12-31 23:59:59', 500, 1),
('B9FLAT200', 'Flat ₹200 Off', 'FLAT', 200.00, NULL, 1500.00, 'BILL', '2024-01-01 00:00:00', '2030-12-31 23:59:59', 300, 1),
('B9LADIES15', 'Ladies Night 15% Off', 'PERCENTAGE', 15.00, 800.00, 1200.00, 'BILL', '2024-01-01 00:00:00', '2030-12-31 23:59:59', 200, 1),
('B9HAPPYHR', 'Happy Hours Beverage 20% Off', 'PERCENTAGE', 20.00, 600.00, 500.00, 'BEVERAGE', '2024-01-01 00:00:00', '2030-12-31 23:59:59', 400, 1);

-- ---------------------------------------------------------------------
-- DEMO cash register for today (so POS has an open drawer) & settings
-- ---------------------------------------------------------------------
INSERT INTO cash_registers (register_code, register_date, opened_by, opening_balance, expected_closing, status, approval_status)
VALUES (CONCAT('B9-REG-', REPLACE(CAST(CURRENT_DATE AS VARCHAR), '-', ''), '-01'), CURRENT_DATE,
        (SELECT id FROM users WHERE username='cashier'), 5000.00, 5000.00, 'OPEN', 'PENDING');

INSERT INTO demo_seed_markers (seed_key, description, record_count) VALUES
('V2_SYSTEM_AND_DEMO_SEED', 'System roles/permissions/config plus clearly-marked demo records (users, menu, inventory, customers).', 1);
