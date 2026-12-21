-- =====================================================================
-- THE B9 LOUNGE – CRM data quality backfill
--
-- Fixes gaps discovered while auditing the V4 CRM build:
--   * customer_visits.order_id had no index (looked up on every settlement)
--   * demo guests had NULL last_visit_at even though they had completed
--     orders, which misclassified every guest as DORMANT / HIGH churn risk
--   * demo guests had no visit rows to match their order history
--   * 'INACTIVE' (and stale NEW/FREQUENT) segment values disagreed with the
--     segment rules now used by CrmService.deriveSegment
--   * a small set of demo campaigns / automations so the CRM screens have
--     realistic content out of the box
-- =====================================================================

CREATE INDEX idx_cust_visit_order ON customer_visits (order_id);

-- 1. Backfill last_visit_at from the most recent completed order.
UPDATE customers
SET last_visit_at = (
    SELECT MAX(o.completed_at) FROM orders o
    WHERE o.customer_id = customers.id AND o.completed_at IS NOT NULL
)
WHERE last_visit_at IS NULL
  AND EXISTS (
    SELECT 1 FROM orders o
    WHERE o.customer_id = customers.id AND o.completed_at IS NOT NULL
  );

-- 2. Backfill visit rows for historical completed demo orders (one row per order).
INSERT INTO customer_visits (customer_id, order_id, visit_date, party_size, spend_amount, notes, created_at)
SELECT o.customer_id,
       o.id,
       CAST(o.placed_at AS DATE),
       COALESCE(o.guest_count, 1),
       o.total_amount,
       CONCAT('Order ', o.order_number),
       COALESCE(o.completed_at, o.placed_at, CURRENT_TIMESTAMP)
FROM orders o
WHERE o.customer_id IS NOT NULL
  AND o.status = 'COMPLETED'
  AND o.payment_status = 'PAID'
  AND NOT EXISTS (SELECT 1 FROM customer_visits v WHERE v.order_id = o.id);

-- 3. Normalise segments to match CrmService.deriveSegment.
UPDATE customers
SET segment = CASE
    WHEN is_vip = 1 THEN 'VIP'
    WHEN last_visit_at IS NOT NULL
         AND last_visit_at < TIMESTAMPADD(DAY, -90, CURRENT_TIMESTAMP) THEN 'DORMANT'
    WHEN total_visits <= 1 THEN 'NEW'
    WHEN total_visits >= 5 OR total_spend >= 20000 THEN 'FREQUENT'
    ELSE 'REGULAR'
END;

-- 4. Demo CRM automations (birthday / anniversary / win-back journeys).
INSERT INTO crm_automations (name, trigger_type, channel, template, bonus_points, days_before, dormant_days, status, consent_required)
VALUES
('Birthday reward', 'BIRTHDAY', 'WHATSAPP',
 'Happy birthday, {{first_name}}! 🎉 Enjoy 100 bonus loyalty points on your next visit to THE B9 LOUNGE.',
 100, 0, NULL, 'ACTIVE', 1),
('Anniversary treat', 'ANNIVERSARY', 'WHATSAPP',
 'Happy anniversary, {{first_name}}! Here are 200 bonus points — we would love to celebrate with you again.',
 200, 0, NULL, 'ACTIVE', 1),
('Win-back the regulars', 'WINBACK', 'WHATSAPP',
 'We miss you, {{first_name}}! It has been a while since your last visit — come back this week for a complimentary dessert.',
 0, 0, 60, 'ACTIVE', 1);

-- 5. Demo campaign drafts.
INSERT INTO campaigns (name, channel, status, segment, vip_only, consent_required, message, created_by_name, total_recipients)
VALUES
('Weekend VIP brunch', 'WHATSAPP', 'DRAFT', 'VIP', 1, 1,
 'Hi {{first_name}}, our weekend brunch is on! As one of our VIP guests, your table is on priority reservation.',
 'Demo seed', 0),
('Win-back offer', 'EMAIL', 'DRAFT', NULL, 0, 1,
 'Hi {{first_name}}, we saved your favourite table. Book this week and enjoy a flat 15% off your bill.',
 'Demo seed', 0);
UPDATE campaigns
SET subject = 'We saved your table at THE B9 LOUNGE'
WHERE name = 'Win-back offer';

INSERT INTO demo_seed_markers (seed_key, description, record_count) VALUES
('V5_CRM_DATA_QUALITY', 'CRM data backfill + demo automations and campaigns.', 5);
