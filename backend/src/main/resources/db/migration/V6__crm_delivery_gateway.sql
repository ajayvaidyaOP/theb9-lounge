-- =====================================================================
-- THE B9 LOUNGE – CRM delivery gateway
--
-- Tracks which provider delivered each CRM message (SMTP / SMS gateway /
-- WhatsApp Cloud API) or 'SIMULATED' when no provider is configured, and
-- seeds the runtime settings that switch real delivery on.
-- =====================================================================

ALTER TABLE campaign_recipients ADD COLUMN provider VARCHAR(30);
ALTER TABLE crm_automation_runs ADD COLUMN provider VARCHAR(30);
ALTER TABLE crm_automation_runs ADD COLUMN error VARCHAR(300);

-- Existing rows were written before any provider existed: mark them simulated.
UPDATE campaign_recipients SET provider = 'SIMULATED' WHERE provider IS NULL;
UPDATE crm_automation_runs SET provider = 'SIMULATED' WHERE provider IS NULL;

INSERT INTO restaurant_settings (setting_key, setting_value, value_type, category, description, is_public) VALUES
('messaging.email_enabled', 'false', 'BOOLEAN', 'MESSAGING', 'Send CRM emails through the configured SMTP server (spring.mail.*). When false, email delivery is simulated.', 0),
('messaging.sms_enabled', 'true', 'BOOLEAN', 'MESSAGING', 'Use the SMS gateway below when sms_url is set. When false or blank, SMS delivery is simulated.', 0),
('messaging.sms_url', '', 'STRING', 'MESSAGING', 'HTTP endpoint of the SMS gateway (receives JSON {to, message, sender}).', 0),
('messaging.sms_api_key', '', 'STRING', 'MESSAGING', 'Bearer token / API key for the SMS gateway.', 0),
('messaging.sms_sender', '', 'STRING', 'MESSAGING', 'Sender ID (header) for SMS messages.', 0),
('messaging.whatsapp_enabled', 'true', 'BOOLEAN', 'MESSAGING', 'Use the WhatsApp gateway below when whatsapp_url is set. When false or blank, WhatsApp delivery is simulated.', 0),
('messaging.whatsapp_url', '', 'STRING', 'MESSAGING', 'WhatsApp Cloud API endpoint (may contain {phone_id}), e.g. https://graph.facebook.com/v19.0/{phone_id}/messages', 0),
('messaging.whatsapp_token', '', 'STRING', 'MESSAGING', 'WhatsApp Cloud API bearer token.', 0),
('messaging.whatsapp_phone_id', '', 'STRING', 'MESSAGING', 'WhatsApp Cloud API phone number id ({phone_id} placeholder).', 0);

INSERT INTO demo_seed_markers (seed_key, description, record_count) VALUES
('V6_CRM_DELIVERY_GATEWAY', 'Provider columns on CRM delivery history + messaging gateway settings.', 9);
