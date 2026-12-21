-- =====================================================================
-- THE B9 LOUNGE – Demo operational data (dev / evaluation only).
--
-- V2 seeds the master data (users, menu, tables, customers, inventory)
-- but no transactional rows. Without orders / payments / invoices /
-- reservations / feedback every dashboard for every role renders all
-- zeros and every list page shows an empty state, which makes the app
-- look broken right after login.
--
-- All rows below are clearly disposable DEMO data and are dated relative
-- to CURRENT_DATE so that the "Today / 7 days / 30 days" dashboard
-- ranges always contain activity.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Orders: 3 completed + paid (today), 2 in-flight (today), 8 spread over
-- the last 20 days so the trend chart has a series.
-- ---------------------------------------------------------------------
INSERT INTO orders (order_number, order_type, table_id, customer_id, guest_count, waiter_id, status,
                    subtotal, discount_total, taxable_amount, cgst_total, sgst_total,
                    total_amount, payment_status, kitchen_status, bar_status,
                    placed_at, completed_at, created_by, created_at, updated_at)
VALUES
('DEMO-ORD-1001', 'WAITER_ASSISTED', (SELECT id FROM restaurant_tables WHERE table_number='T01'),
 (SELECT id FROM customers WHERE customer_code='B9C-0001'), 2, (SELECT id FROM users WHERE username='waiter1'), 'COMPLETED',
 1110.00, 0.00, 1110.00, 27.75, 27.75, 1165.50, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(HOUR, -5, CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR, -4, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter1'), TIMESTAMPADD(HOUR, -5, CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR, -4, CURRENT_TIMESTAMP)),

('DEMO-ORD-1002', 'DINE_IN_QR', (SELECT id FROM restaurant_tables WHERE table_number='T02'),
 (SELECT id FROM customers WHERE customer_code='B9C-0002'), 4, (SELECT id FROM users WHERE username='waiter1'), 'COMPLETED',
 1940.00, 194.00, 1746.00, 43.65, 43.65, 1833.30, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(HOUR, -3, CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter1'), TIMESTAMPADD(HOUR, -3, CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP)),

('DEMO-ORD-1003', 'BAR', (SELECT id FROM restaurant_tables WHERE table_number='T05'),
 (SELECT id FROM customers WHERE customer_code='B9C-0003'), 2, (SELECT id FROM users WHERE username='waiter2'), 'COMPLETED',
 2020.00, 0.00, 2020.00, 50.50, 50.50, 2121.00, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR, -1, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter2'), TIMESTAMPADD(HOUR, -2, CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR, -1, CURRENT_TIMESTAMP)),

('DEMO-ORD-1004', 'WAITER_ASSISTED', (SELECT id FROM restaurant_tables WHERE table_number='T03'),
 (SELECT id FROM customers WHERE customer_code='B9C-0004'), 3, (SELECT id FROM users WHERE username='waiter1'), 'PREPARING',
 1250.00, 0.00, 1250.00, 31.25, 31.25, 1312.50, 'UNPAID', 'PREPARING', 'READY',
 TIMESTAMPADD(MINUTE, -35, CURRENT_TIMESTAMP), NULL,
 (SELECT id FROM users WHERE username='waiter1'), TIMESTAMPADD(MINUTE, -35, CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE, -35, CURRENT_TIMESTAMP)),

('DEMO-ORD-1005', 'WALK_IN', (SELECT id FROM restaurant_tables WHERE table_number='T06'),
 NULL, 2, (SELECT id FROM users WHERE username='waiter2'), 'SERVED',
 640.00, 0.00, 640.00, 16.00, 16.00, 672.00, 'UNPAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(MINUTE, -70, CURRENT_TIMESTAMP), NULL,
 (SELECT id FROM users WHERE username='waiter2'), TIMESTAMPADD(MINUTE, -70, CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE, -70, CURRENT_TIMESTAMP)),

-- historical completed + paid orders for the 7 / 30 day trend
('DEMO-ORD-1006', 'WAITER_ASSISTED', (SELECT id FROM restaurant_tables WHERE table_number='T01'),
 (SELECT id FROM customers WHERE customer_code='B9C-0001'), 2, (SELECT id FROM users WHERE username='waiter1'), 'COMPLETED',
 1740.00, 0.00, 1740.00, 43.50, 43.50, 1827.00, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter1'), TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -1, CURRENT_TIMESTAMP)),

('DEMO-ORD-1007', 'DINE_IN_QR', (SELECT id FROM restaurant_tables WHERE table_number='T04'),
 (SELECT id FROM customers WHERE customer_code='B9C-0002'), 6, (SELECT id FROM users WHERE username='waiter1'), 'COMPLETED',
 3260.00, 326.00, 2934.00, 73.35, 73.35, 3080.70, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter1'), TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -2, CURRENT_TIMESTAMP)),

('DEMO-ORD-1008', 'BAR', (SELECT id FROM restaurant_tables WHERE table_number='T05'),
 (SELECT id FROM customers WHERE customer_code='B9C-0003'), 4, (SELECT id FROM users WHERE username='waiter2'), 'COMPLETED',
 2640.00, 0.00, 2640.00, 66.00, 66.00, 2772.00, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter2'), TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -4, CURRENT_TIMESTAMP)),

('DEMO-ORD-1009', 'WAITER_ASSISTED', (SELECT id FROM restaurant_tables WHERE table_number='T02'),
 (SELECT id FROM customers WHERE customer_code='B9C-0004'), 3, (SELECT id FROM users WHERE username='waiter1'), 'COMPLETED',
 1480.00, 0.00, 1480.00, 37.00, 37.00, 1554.00, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(DAY, -6, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -6, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter1'), TIMESTAMPADD(DAY, -6, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -6, CURRENT_TIMESTAMP)),

('DEMO-ORD-1010', 'DINE_IN_QR', (SELECT id FROM restaurant_tables WHERE table_number='T07'),
 (SELECT id FROM customers WHERE customer_code='B9C-0001'), 5, (SELECT id FROM users WHERE username='waiter2'), 'COMPLETED',
 4050.00, 405.00, 3645.00, 91.13, 91.12, 3827.25, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter2'), TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -10, CURRENT_TIMESTAMP)),

('DEMO-ORD-1011', 'WAITER_ASSISTED', (SELECT id FROM restaurant_tables WHERE table_number='T03'),
 (SELECT id FROM customers WHERE customer_code='B9C-0002'), 2, (SELECT id FROM users WHERE username='waiter1'), 'COMPLETED',
 2190.00, 0.00, 2190.00, 54.75, 54.75, 2299.50, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(DAY, -15, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -15, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter1'), TIMESTAMPADD(DAY, -15, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -15, CURRENT_TIMESTAMP)),

('DEMO-ORD-1012', 'WALK_IN', (SELECT id FROM restaurant_tables WHERE table_number='T06'),
 NULL, 2, (SELECT id FROM users WHERE username='waiter2'), 'COMPLETED',
 980.00, 0.00, 980.00, 24.50, 24.50, 1029.00, 'PAID', 'COMPLETED', 'COMPLETED',
 TIMESTAMPADD(DAY, -21, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -21, CURRENT_TIMESTAMP),
 (SELECT id FROM users WHERE username='waiter2'), TIMESTAMPADD(DAY, -21, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -21, CURRENT_TIMESTAMP)),

('DEMO-ORD-1013', 'WAITER_ASSISTED', (SELECT id FROM restaurant_tables WHERE table_number='T01'),
 (SELECT id FROM customers WHERE customer_code='B9C-0003'), 2, (SELECT id FROM users WHERE username='waiter1'), 'CANCELLED',
 520.00, 0.00, 520.00, 13.00, 13.00, 546.00, 'UNPAID', 'NEW', 'NEW',
 TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), NULL,
 (SELECT id FROM users WHERE username='waiter1'), TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP), TIMESTAMPADD(DAY, -3, CURRENT_TIMESTAMP));

-- ---------------------------------------------------------------------
-- Order items (kitchen + bar so the station split and best sellers work)
-- ---------------------------------------------------------------------
INSERT INTO order_items (order_id, menu_item_id, item_name, quantity, unit_price, addons_total,
                         line_subtotal, discount_amount, tax_category_code, tax_rate_percent,
                         tax_amount, line_total, prep_station, is_alcoholic, status, round_number, created_at, updated_at)
VALUES
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1001'), (SELECT id FROM menu_items WHERE name='Truffle Mushroom Crostini'), 'Truffle Mushroom Crostini', 1, 460.00, 0.00, 460.00, 0.00, 'GST_FOOD_5', 5.00, 23.00, 483.00, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(HOUR,-5,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-5,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1001'), (SELECT id FROM menu_items WHERE name='B9 Butter Chicken'), 'B9 Butter Chicken', 1, 690.00, 0.00, 690.00, 0.00, 'GST_FOOD_5', 5.00, 34.50, 724.50, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(HOUR,-5,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-5,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1002'), (SELECT id FROM menu_items WHERE name='Wild Mushroom Risotto'), 'Wild Mushroom Risotto', 2, 640.00, 0.00, 1280.00, 128.00, 'GST_FOOD_5', 5.00, 57.60, 1209.60, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(HOUR,-3,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-3,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1002'), (SELECT id FROM menu_items WHERE name='Hyderabadi Dum Biryani'), 'Hyderabadi Dum Biryani', 1, 620.00, 0.00, 620.00, 62.00, 'GST_FOOD_5', 5.00, 27.90, 585.90, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(HOUR,-3,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-3,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1002'), (SELECT id FROM menu_items WHERE name='Craft Wheat Beer Pint'), 'Craft Wheat Beer Pint', 1, 380.00, 0.00, 380.00, 38.00, 'GST_ALCOHOL_5', 5.00, 17.10, 359.10, 'BAR', 1, 'SERVED', 1, TIMESTAMPADD(HOUR,-3,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-3,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1003'), (SELECT id FROM menu_items WHERE name='B9 Signature Old Fashioned'), 'B9 Signature Old Fashioned', 2, 850.00, 0.00, 1700.00, 0.00, 'GST_ALCOHOL_5', 5.00, 85.00, 1785.00, 'BAR', 1, 'SERVED', 1, TIMESTAMPADD(HOUR,-2,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-2,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1003'), (SELECT id FROM menu_items WHERE name='Truffle Parmesan Fries'), 'Truffle Parmesan Fries', 1, 320.00, 0.00, 320.00, 0.00, 'GST_FOOD_5', 5.00, 16.00, 336.00, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(HOUR,-2,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-2,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1004'), (SELECT id FROM menu_items WHERE name='B9 Butter Chicken'), 'B9 Butter Chicken', 1, 690.00, 0.00, 690.00, 0.00, 'GST_FOOD_5', 5.00, 34.50, 724.50, 'KITCHEN', 0, 'PREPARING', 1, TIMESTAMPADD(MINUTE,-35,CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE,-35,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1004'), (SELECT id FROM menu_items WHERE name='Paneer Lababdar'), 'Paneer Lababdar', 1, 560.00, 0.00, 560.00, 0.00, 'GST_FOOD_5', 5.00, 28.00, 588.00, 'KITCHEN', 0, 'PREPARING', 1, TIMESTAMPADD(MINUTE,-35,CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE,-35,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1005'), (SELECT id FROM menu_items WHERE name='Herb-Crusted Chicken Steak'), 'Herb-Crusted Chicken Steak', 1, 780.00, 0.00, 780.00, 0.00, 'GST_FOOD_5', 5.00, 39.00, 819.00, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(MINUTE,-70,CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE,-70,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1006'), (SELECT id FROM menu_items WHERE name='Grilled Norwegian Salmon'), 'Grilled Norwegian Salmon', 1, 1150.00, 0.00, 1150.00, 0.00, 'GST_FOOD_5', 5.00, 57.50, 1207.50, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-1,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-1,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1006'), (SELECT id FROM menu_items WHERE name='Dal B9'), 'Dal B9', 1, 420.00, 0.00, 420.00, 0.00, 'GST_FOOD_5', 5.00, 21.00, 441.00, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-1,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-1,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1007'), (SELECT id FROM menu_items WHERE name='B9 Butter Chicken'), 'B9 Butter Chicken', 2, 690.00, 0.00, 1380.00, 138.00, 'GST_FOOD_5', 5.00, 62.10, 1304.10, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-2,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-2,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1007'), (SELECT id FROM menu_items WHERE name='Single Malt 60 ml'), 'Single Malt 60 ml', 1, 1100.00, 0.00, 1100.00, 110.00, 'GST_ALCOHOL_5', 5.00, 49.50, 1039.50, 'BAR', 1, 'SERVED', 1, TIMESTAMPADD(DAY,-2,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-2,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1007'), (SELECT id FROM menu_items WHERE name='Herb-Crusted Chicken Steak'), 'Herb-Crusted Chicken Steak', 1, 780.00, 0.00, 780.00, 78.00, 'GST_FOOD_5', 5.00, 35.10, 737.10, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-2,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-2,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1008'), (SELECT id FROM menu_items WHERE name='Fratelli Sette'), 'Fratelli Sette', 2, 950.00, 0.00, 1900.00, 0.00, 'GST_ALCOHOL_5', 5.00, 95.00, 1995.00, 'BAR', 1, 'SERVED', 1, TIMESTAMPADD(DAY,-4,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-4,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1008'), (SELECT id FROM menu_items WHERE name='Koregaon Cooler'), 'Koregaon Cooler', 1, 780.00, 0.00, 780.00, 0.00, 'GST_ALCOHOL_5', 5.00, 39.00, 819.00, 'BAR', 1, 'SERVED', 1, TIMESTAMPADD(DAY,-4,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-4,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1009'), (SELECT id FROM menu_items WHERE name='Hyderabadi Dum Biryani'), 'Hyderabadi Dum Biryani', 1, 620.00, 0.00, 620.00, 0.00, 'GST_FOOD_5', 5.00, 31.00, 651.00, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-6,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-6,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1009'), (SELECT id FROM menu_items WHERE name='Kung Pao Chicken'), 'Kung Pao Chicken', 1, 560.00, 0.00, 560.00, 0.00, 'GST_FOOD_5', 5.00, 28.00, 588.00, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-6,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-6,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1009'), (SELECT id FROM menu_items WHERE name='Blue Lagoon'), 'Blue Lagoon', 1, 300.00, 0.00, 300.00, 0.00, 'GST_FOOD_5', 5.00, 15.00, 315.00, 'BAR', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-6,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-6,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1010'), (SELECT id FROM menu_items WHERE name='B9 Butter Chicken'), 'B9 Butter Chicken', 3, 690.00, 0.00, 2070.00, 207.00, 'GST_FOOD_5', 5.00, 93.15, 1956.15, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-10,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-10,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1010'), (SELECT id FROM menu_items WHERE name='Imported Lager Bottle'), 'Imported Lager Bottle', 2, 450.00, 0.00, 900.00, 90.00, 'GST_ALCOHOL_5', 5.00, 40.50, 850.50, 'BAR', 1, 'SERVED', 1, TIMESTAMPADD(DAY,-10,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-10,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1010'), (SELECT id FROM menu_items WHERE name='Grilled Norwegian Salmon'), 'Grilled Norwegian Salmon', 1, 1150.00, 0.00, 1150.00, 115.00, 'GST_FOOD_5', 5.00, 51.75, 1086.75, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-10,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-10,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1011'), (SELECT id FROM menu_items WHERE name='B9 Signature Old Fashioned'), 'B9 Signature Old Fashioned', 1, 850.00, 0.00, 850.00, 0.00, 'GST_ALCOHOL_5', 5.00, 42.50, 892.50, 'BAR', 1, 'SERVED', 1, TIMESTAMPADD(DAY,-15,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-15,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1011'), (SELECT id FROM menu_items WHERE name='Chilli Garlic Noodles'), 'Chilli Garlic Noodles', 1, 390.00, 0.00, 390.00, 0.00, 'GST_FOOD_5', 5.00, 19.50, 409.50, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-15,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-15,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1011'), (SELECT id FROM menu_items WHERE name='Premium Gin 60 ml'), 'Premium Gin 60 ml', 1, 720.00, 0.00, 720.00, 0.00, 'GST_ALCOHOL_5', 5.00, 36.00, 756.00, 'BAR', 1, 'SERVED', 1, TIMESTAMPADD(DAY,-15,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-15,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1012'), (SELECT id FROM menu_items WHERE name='Grills & Chills Combo'), 'Grills & Chills Combo', 1, 820.00, 0.00, 820.00, 0.00, 'GST_FOOD_5', 5.00, 41.00, 861.00, 'KITCHEN', 0, 'SERVED', 1, TIMESTAMPADD(DAY,-21,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-21,CURRENT_TIMESTAMP)),

((SELECT id FROM orders WHERE order_number='DEMO-ORD-1013'), (SELECT id FROM menu_items WHERE name='Smoked Chicken Tikka Flatbread'), 'Smoked Chicken Tikka Flatbread', 1, 520.00, 0.00, 520.00, 0.00, 'GST_FOOD_5', 5.00, 13.00, 533.00, 'KITCHEN', 0, 'CANCELLED', 1, TIMESTAMPADD(DAY,-3,CURRENT_TIMESTAMP), TIMESTAMPADD(DAY,-3,CURRENT_TIMESTAMP));

-- ---------------------------------------------------------------------
-- Invoices + payments for the paid orders (drives billing, payment mix,
-- collected / outstanding figures).
-- ---------------------------------------------------------------------
INSERT INTO invoices (invoice_number, order_id, invoice_type, customer_id, customer_name,
                      subtotal, discount_total, taxable_amount, cgst_total, sgst_total,
                      total_amount, paid_amount, balance_due, status, generated_by, finalized_at, created_at, updated_at)
SELECT CONCAT('INV-DEMO-', SUBSTRING(o.order_number, 10)), o.id, 'TAX_INVOICE', o.customer_id,
       (SELECT c.full_name FROM customers c WHERE c.id = o.customer_id),
       o.subtotal, o.discount_total, o.taxable_amount, o.cgst_total, o.sgst_total,
       o.total_amount, o.total_amount, 0.00, 'PAID',
       (SELECT id FROM users WHERE username='cashier'), o.completed_at, o.completed_at, o.completed_at
FROM orders o
WHERE o.order_number LIKE 'DEMO-ORD-%' AND o.payment_status = 'PAID';

INSERT INTO payments (payment_reference, invoice_id, order_id, amount, payment_mode, status,
                      received_by, is_verified, verified_at, paid_at, created_at)
SELECT CONCAT('PAY-DEMO-', SUBSTRING(o.order_number, 10)),
       (SELECT i.id FROM invoices i WHERE i.order_id = o.id),
       o.id, o.total_amount,
       CASE SUBSTRING(o.order_number, -1)
            WHEN '1' THEN 'CASH' WHEN '2' THEN 'UPI' WHEN '3' THEN 'CARD'
            WHEN '6' THEN 'UPI' WHEN '7' THEN 'CARD' WHEN '8' THEN 'UPI'
            WHEN '9' THEN 'CASH' WHEN '0' THEN 'CARD' ELSE 'CASH' END,
       'SUCCESS', (SELECT id FROM users WHERE username='cashier'), 1, o.completed_at, o.completed_at, o.completed_at
FROM orders o
WHERE o.order_number LIKE 'DEMO-ORD-%' AND o.payment_status = 'PAID';

-- ---------------------------------------------------------------------
-- Kitchen / bar tickets for the two live orders.
-- ---------------------------------------------------------------------
INSERT INTO kitchen_tickets (order_id, ticket_number, station, order_number, table_number, status, priority, created_at, started_at, updated_at)
VALUES
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1004'), 'KT-DEMO-1004', 'MAIN_KITCHEN', 'DEMO-ORD-1004', 'T03', 'PREPARING', 'NORMAL',
 TIMESTAMPADD(MINUTE,-35,CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE,-30,CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE,-30,CURRENT_TIMESTAMP)),
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1005'), 'KT-DEMO-1005', 'MAIN_KITCHEN', 'DEMO-ORD-1005', 'T06', 'COMPLETED', 'NORMAL',
 TIMESTAMPADD(MINUTE,-70,CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE,-65,CURRENT_TIMESTAMP), TIMESTAMPADD(MINUTE,-55,CURRENT_TIMESTAMP));

INSERT INTO kitchen_ticket_items (ticket_id, order_item_id, item_name, quantity, status)
SELECT kt.id, oi.id, oi.item_name, oi.quantity, CASE WHEN kt.status = 'PREPARING' THEN 'PREPARING' ELSE 'COMPLETED' END
FROM kitchen_tickets kt
JOIN order_items oi ON oi.order_id = kt.order_id
WHERE kt.ticket_number LIKE 'KT-DEMO-%';

INSERT INTO bar_tickets (order_id, ticket_number, order_number, table_number, status, priority, created_at, ready_at, updated_at)
VALUES
((SELECT id FROM orders WHERE order_number='DEMO-ORD-1003'), 'BT-DEMO-1003', 'DEMO-ORD-1003', 'T05', 'COMPLETED', 'NORMAL',
 TIMESTAMPADD(HOUR,-2,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-1,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-1,CURRENT_TIMESTAMP));

INSERT INTO bar_ticket_items (ticket_id, order_item_id, item_name, quantity, status)
SELECT bt.id, oi.id, oi.item_name, oi.quantity, 'COMPLETED'
FROM bar_tickets bt
JOIN order_items oi ON oi.order_id = bt.order_id
WHERE bt.ticket_number LIKE 'BT-DEMO-%';

-- ---------------------------------------------------------------------
-- Reservations: today + upcoming week (drives the reservations KPI)
-- ---------------------------------------------------------------------
INSERT INTO reservations (reference_number, customer_id, customer_name, mobile, email, reservation_date,
                          start_time, end_time, slot_label, guest_count, table_id, occasion, status, source,
                          created_by, created_at, updated_at)
VALUES
('DEMO-RSV-001', (SELECT id FROM customers WHERE customer_code='B9C-0001'), 'Ananya Sharma', '9822011101', 'ananya.sharma@example.com',
 CURRENT_DATE, TIMESTAMPADD(HOUR, 19, CAST(CURRENT_DATE AS TIMESTAMP)), TIMESTAMPADD(HOUR, 21, CAST(CURRENT_DATE AS TIMESTAMP)),
 'Dinner', 4, (SELECT id FROM restaurant_tables WHERE table_number='T04'), 'Anniversary', 'CONFIRMED', 'STAFF',
 (SELECT id FROM users WHERE username='reception'), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

('DEMO-RSV-002', (SELECT id FROM customers WHERE customer_code='B9C-0002'), 'Rahul Deshpande', '9822011102', 'rahul.d@example.com',
 CURRENT_DATE, TIMESTAMPADD(HOUR, 20, CAST(CURRENT_DATE AS TIMESTAMP)), TIMESTAMPADD(HOUR, 22, CAST(CURRENT_DATE AS TIMESTAMP)),
 'Dinner', 2, (SELECT id FROM restaurant_tables WHERE table_number='T02'), 'Birthday', 'CONFIRMED', 'STAFF',
 (SELECT id FROM users WHERE username='reception'), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

('DEMO-RSV-003', (SELECT id FROM customers WHERE customer_code='B9C-0003'), 'Sara Fernandes', '9822011103', 'sara.f@example.com',
 DATEADD('DAY', 2, CURRENT_DATE), TIMESTAMPADD(HOUR, 13, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)),
 TIMESTAMPADD(HOUR, 15, CAST(DATEADD('DAY', 2, CURRENT_DATE) AS TIMESTAMP)),
 'Lunch', 3, (SELECT id FROM restaurant_tables WHERE table_number='T05'), NULL, 'CONFIRMED', 'PHONE',
 (SELECT id FROM users WHERE username='reception'), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),

('DEMO-RSV-004', (SELECT id FROM customers WHERE customer_code='B9C-0004'), 'Kabir Malhotra', '9822011104', 'kabir.m@example.com',
 DATEADD('DAY', 4, CURRENT_DATE), TIMESTAMPADD(HOUR, 19, CAST(DATEADD('DAY', 4, CURRENT_DATE) AS TIMESTAMP)),
 TIMESTAMPADD(HOUR, 21, CAST(DATEADD('DAY', 4, CURRENT_DATE) AS TIMESTAMP)),
 'Dinner', 6, NULL, 'Business dinner', 'PENDING', 'WEB',
 (SELECT id FROM users WHERE username='reception'), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- ---------------------------------------------------------------------
-- Guest feedback (drives the feedback KPI + feedback page)
-- ---------------------------------------------------------------------
INSERT INTO customer_feedback (customer_id, customer_name, table_id, table_number, order_id, order_number,
                               overall_rating, food_rating, service_rating, ambience_rating,
                               feedback_message, is_complaint, status, created_at, updated_at)
VALUES
((SELECT id FROM customers WHERE customer_code='B9C-0001'), 'Ananya Sharma', (SELECT id FROM restaurant_tables WHERE table_number='T01'), 'T01',
 (SELECT id FROM orders WHERE order_number='DEMO-ORD-1001'), 'DEMO-ORD-1001',
 5, 5, 5, 5, 'Butter chicken was outstanding and the service was attentive throughout.', 0, 'RESOLVED',
 TIMESTAMPADD(HOUR,-4,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-4,CURRENT_TIMESTAMP)),

((SELECT id FROM customers WHERE customer_code='B9C-0002'), 'Rahul Deshpande', (SELECT id FROM restaurant_tables WHERE table_number='T02'), 'T02',
 (SELECT id FROM orders WHERE order_number='DEMO-ORD-1002'), 'DEMO-ORD-1002',
 4, 5, 4, 4, 'Risotto was excellent. Drinks took a little longer than expected.', 0, 'IN_REVIEW',
 TIMESTAMPADD(HOUR,-2,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-2,CURRENT_TIMESTAMP)),

((SELECT id FROM customers WHERE customer_code='B9C-0003'), 'Sara Fernandes', (SELECT id FROM restaurant_tables WHERE table_number='T05'), 'T05',
 (SELECT id FROM orders WHERE order_number='DEMO-ORD-1003'), 'DEMO-ORD-1003',
 2, 3, 2, 4, 'Cocktail arrived warm and we had to ask twice for the bill.', 1, 'OPEN',
 TIMESTAMPADD(HOUR,-1,CURRENT_TIMESTAMP), TIMESTAMPADD(HOUR,-1,CURRENT_TIMESTAMP));

-- ---------------------------------------------------------------------
-- QR verification log entries (security KPI)
-- ---------------------------------------------------------------------
INSERT INTO qr_verification_logs (qr_code_id, table_id, token_id, result, method, reason, created_at)
VALUES
((SELECT id FROM qr_codes WHERE table_id=(SELECT id FROM restaurant_tables WHERE table_number='T01') LIMIT 1),
 (SELECT id FROM restaurant_tables WHERE table_number='T01'), 'B9T-T01-V1', 'SUCCESS', 'GPS', NULL, TIMESTAMPADD(HOUR,-5,CURRENT_TIMESTAMP)),
((SELECT id FROM qr_codes WHERE table_id=(SELECT id FROM restaurant_tables WHERE table_number='T02') LIMIT 1),
 (SELECT id FROM restaurant_tables WHERE table_number='T02'), 'B9T-T02-V1', 'SUCCESS', 'GPS', NULL, TIMESTAMPADD(HOUR,-3,CURRENT_TIMESTAMP)),
((SELECT id FROM qr_codes WHERE table_id=(SELECT id FROM restaurant_tables WHERE table_number='T07') LIMIT 1),
 (SELECT id FROM restaurant_tables WHERE table_number='T07'), 'B9T-T07-V1', 'DENIED', 'GPS', 'Outside geofence', TIMESTAMPADD(HOUR,-2,CURRENT_TIMESTAMP));

-- ---------------------------------------------------------------------
-- Mark the demo operational seed
-- ---------------------------------------------------------------------
INSERT INTO demo_seed_markers (seed_key, description, record_count) VALUES
('V3_DEMO_OPERATIONAL_SEED', 'Demo orders, invoices, payments, tickets, reservations and feedback for dashboard activity.', 13);
