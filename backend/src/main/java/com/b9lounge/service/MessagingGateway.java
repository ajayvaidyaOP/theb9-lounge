package com.b9lounge.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Single plug point for outbound CRM messages (campaigns + automations).
 *
 * <p>Delivery is driven entirely by runtime settings so the same build runs in a
 * sandbox (simulated) and in production (real provider) without code changes:</p>
 * <ul>
 *   <li><b>Email</b> — {@code spring.mail.*} (SMTP) via {@link JavaMailSender}. Configure
 *       {@code MAIL_HOST}/{@code MAIL_PORT}/{@code MAIL_USERNAME}/{@code MAIL_PASSWORD}
 *       (or MailHog on localhost:1025) and set {@code messaging.email_enabled=true}.</li>
 *   <li><b>SMS</b> — any HTTP gateway that accepts {@code to}, {@code message} and the
 *       API key, configured with {@code messaging.sms_url},
 *       {@code messaging.sms_api_key}, {@code messaging.sms_sender}.</li>
 *   <li><b>WhatsApp</b> — WhatsApp Cloud API (Graph) or any compatible gateway, configured
 *       with {@code messaging.whatsapp_url}, {@code messaging.whatsapp_token},
 *       {@code messaging.whatsapp_phone_id}.</li>
 * </ul>
 *
 * <p>When a channel is not configured the message is <b>simulated</b>: it is persisted in
 * the recipient / run history with status SENT and {@code provider = 'SIMULATED'} so the
 * UI and audit trail are complete and it is obvious that nothing left the server.</p>
 */
@Service
public class MessagingGateway {

    private static final Logger log = LoggerFactory.getLogger(MessagingGateway.class);

    /** Outcome of a single delivery attempt. */
    public record Result(String status, String provider, String error) {
        public static Result sent(String provider) {
            return new Result("SENT", provider, null);
        }

        public static Result failed(String provider, String error) {
            String clean = error == null ? "Delivery failed" : error;
            if (clean.length() > 280) clean = clean.substring(0, 280);
            return new Result("FAILED", provider, clean);
        }
    }

    private final SettingsService settings;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailUsername;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public MessagingGateway(SettingsService settings,
                            ObjectProvider<JavaMailSender> mailSenderProvider,
                            @Value("${spring.mail.username:}") String mailUsername) {
        this.settings = settings;
        this.mailSenderProvider = mailSenderProvider;
        this.mailUsername = mailUsername == null ? "" : mailUsername;
    }

    /** True when a real provider is configured for the channel (false = simulated send). */
    public boolean isLive(String channel) {
        String ch = channel == null ? "WHATSAPP" : channel.trim().toUpperCase();
        return switch (ch) {
            case "EMAIL" -> settings.getBool("messaging.email_enabled", false)
                    && mailSenderProvider.getIfAvailable() != null;
            case "SMS" -> settings.getBool("messaging.sms_enabled", true)
                    && !settings.getString("messaging.sms_url", "").isBlank();
            case "WHATSAPP" -> settings.getBool("messaging.whatsapp_enabled", true)
                    && !settings.getString("messaging.whatsapp_url", "").isBlank();
            default -> false;
        };
    }

    /**
     * Delivers one message on the given channel.
     *
     * @param channel WHATSAPP, SMS or EMAIL (anything else falls back to WhatsApp)
     * @param to      mobile number (WhatsApp/SMS) or email address (EMAIL)
     */
    public Result send(String channel, String to, String subject, String message) {
        String ch = channel == null ? "WHATSAPP" : channel.trim().toUpperCase();
        if (to == null || to.isBlank()) {
            return Result.failed("NONE", "No " + ("EMAIL".equals(ch) ? "email address" : "mobile number") + " on file");
        }
        try {
            return switch (ch) {
                case "EMAIL" -> sendEmail(to.trim(), subject, message);
                case "SMS" -> sendSms(to.trim(), message);
                case "WHATSAPP" -> sendWhatsApp(to.trim(), message);
                default -> Result.failed("NONE", "Unsupported channel: " + ch);
            };
        } catch (Exception e) {
            log.warn("Message delivery on {} to {} failed: {}", ch, mask(to), e.getMessage());
            return Result.failed(ch, e.getMessage());
        }
    }

    // ---------------------------------------------------------------------
    // EMAIL (SMTP)
    // ---------------------------------------------------------------------

    private Result sendEmail(String to, String subject, String message) {
        if (!settings.getBool("messaging.email_enabled", false)) {
            return Result.sent("SIMULATED");
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            return Result.failed("SMTP", "Mail sender is not configured");
        }
        SimpleMailMessage mail = new SimpleMailMessage();
        if (!mailUsername.isBlank()) mail.setFrom(mailUsername);
        mail.setTo(to);
        mail.setSubject(subject == null || subject.isBlank() ? settings.restaurantName() : subject);
        mail.setText(message == null ? "" : message);
        sender.send(mail);
        return Result.sent("SMTP");
    }

    // ---------------------------------------------------------------------
    // SMS (generic HTTP gateway)
    // ---------------------------------------------------------------------

    private Result sendSms(String to, String message) {
        String url = settings.getString("messaging.sms_url", "").trim();
        if (url.isEmpty() || !settings.getBool("messaging.sms_enabled", true)) {
            return Result.sent("SIMULATED");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", to);
        payload.put("message", message == null ? "" : message);
        String sender = settings.getString("messaging.sms_sender", "");
        if (!sender.isBlank()) payload.put("sender", sender);
        return postJson(url, settings.getString("messaging.sms_api_key", ""), payload, "SMS");
    }

    // ---------------------------------------------------------------------
    // WHATSAPP (WhatsApp Cloud API / compatible gateway)
    // ---------------------------------------------------------------------

    private Result sendWhatsApp(String to, String message) {
        String url = settings.getString("messaging.whatsapp_url", "").trim();
        if (url.isEmpty() || !settings.getBool("messaging.whatsapp_enabled", true)) {
            return Result.sent("SIMULATED");
        }
        String phoneId = settings.getString("messaging.whatsapp_phone_id", "").trim();
        String target = phoneId.isBlank() ? url : url.replace("{phone_id}", phoneId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("messaging_product", "whatsapp");
        payload.put("to", normaliseMsisdn(to));
        payload.put("type", "text");
        payload.put("text", Map.of("preview_url", false, "body", message == null ? "" : message));
        return postJson(target, settings.getString("messaging.whatsapp_token", ""), payload, "WHATSAPP");
    }

    private Result postJson(String url, String bearer, Map<String, Object> payload, String provider) {
        try {
            StringBuilder body = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, Object> e : payload.entrySet()) {
                if (!first) body.append(',');
                first = false;
                body.append('"').append(escape(e.getKey())).append("\":");
                Object v = e.getValue();
                if (v instanceof Map<?, ?> map) {
                    body.append('{');
                    boolean f2 = true;
                    for (Map.Entry<?, ?> me : map.entrySet()) {
                        if (!f2) body.append(',');
                        f2 = false;
                        body.append('"').append(escape(String.valueOf(me.getKey()))).append("\":");
                        appendValue(body, me.getValue());
                    }
                    body.append('}');
                } else {
                    appendValue(body, v);
                }
            }
            body.append('}');
            HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
            if (bearer != null && !bearer.isBlank()) {
                req.header("Authorization", bearer.startsWith("Bearer ") ? bearer : "Bearer " + bearer);
            }
            HttpResponse<String> resp = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return Result.sent(provider);
            }
            String detail = resp.body() == null ? "" : resp.body();
            return Result.failed(provider, "HTTP " + resp.statusCode() + (detail.isBlank() ? "" : ": " + detail));
        } catch (Exception e) {
            return Result.failed(provider, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private static void appendValue(StringBuilder sb, Object v) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof Boolean || v instanceof Number) {
            sb.append(v);
        } else {
            sb.append('"').append(escape(String.valueOf(v))).append('"');
        }
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")
                .replace("\t", "\\t");
    }

    /** Adds a country code (default India +91) when a local 10-digit mobile is supplied. */
    private String normaliseMsisdn(String mobile) {
        String digits = mobile.replaceAll("[^0-9]", "");
        if (digits.length() == 10) return "91" + digits;
        return digits;
    }

    private static String mask(String to) {
        if (to == null || to.length() <= 4) return "****";
        return "****" + to.substring(to.length() - 4);
    }

    /** URL-encodes arbitrary text (exposed for providers that need a query-string gateway). */
    public static String urlEncode(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }
}
