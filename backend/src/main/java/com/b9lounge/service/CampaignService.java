package com.b9lounge.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.Campaign;
import com.b9lounge.entity.CampaignRecipient;
import com.b9lounge.entity.Customer;
import com.b9lounge.repository.CampaignRecipientRepository;
import com.b9lounge.repository.CampaignRepository;
import com.b9lounge.repository.CustomerRepository;
import com.b9lounge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * CRM campaigns: build a consent-aware audience from segment/spend/recency filters,
 * preview it, then dispatch a personalised message per recipient and record the outcome.
 *
 * <p>Delivery goes through {@link MessagingGateway}: real SMTP / SMS gateway / WhatsApp Cloud
 * API when configured in settings, otherwise simulated (provider = 'SIMULATED'). Every send
 * is persisted in campaign_recipients (status, provider, rendered message, error) so
 * delivery history, follow-ups and audit are real.</p>
 */
@Service
public class CampaignService {

    private static final Set<String> CHANNELS = Set.of("WHATSAPP", "EMAIL", "SMS");

    private final CampaignRepository campaignRepository;
    private final CampaignRecipientRepository recipientRepository;
    private final CustomerRepository customerRepository;
    private final SettingsService settings;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final MessagingGateway gateway;

    public CampaignService(CampaignRepository campaignRepository, CampaignRecipientRepository recipientRepository,
                           CustomerRepository customerRepository, SettingsService settings,
                           NotificationService notificationService, AuditService auditService,
                           MessagingGateway gateway) {
        this.campaignRepository = campaignRepository;
        this.recipientRepository = recipientRepository;
        this.customerRepository = customerRepository;
        this.settings = settings;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.gateway = gateway;
    }

    // ---------------------------------------------------------------------
    // Audience
    // ---------------------------------------------------------------------

    public record AudienceFilter(String segment, BigDecimal minSpend, Integer minVisits,
                                 Integer dormantDays, Boolean vipOnly, String channel) {
    }

    /** Returns the customers who match the filter AND are contactable on the channel. */
    @Transactional(readOnly = true)
    public List<Customer> audience(AudienceFilter f) {
        String channel = f.channel() == null ? "WHATSAPP" : f.channel().toUpperCase();
        List<Customer> out = new ArrayList<>();
        LocalDateTime dormantCutoff = f.dormantDays() != null && f.dormantDays() > 0
                ? LocalDateTime.now().minusDays(f.dormantDays()) : null;
        for (Customer c : customerRepository.findAll()) {
            if (f.segment() != null && !f.segment().isBlank()
                    && !f.segment().equalsIgnoreCase(String.valueOf(c.getSegment()))) continue;
            if (f.vipOnly() != null && f.vipOnly() && !Boolean.TRUE.equals(c.getIsVip())) continue;
            if (f.minSpend() != null && Money.nz(c.getTotalSpend()).compareTo(f.minSpend()) < 0) continue;
            if (f.minVisits() != null && (c.getTotalVisits() == null ? 0 : c.getTotalVisits()) < f.minVisits()) continue;
            if (dormantCutoff != null && (c.getLastVisitAt() == null || c.getLastVisitAt().isAfter(dormantCutoff))) continue;
            if (!isReachable(c, channel)) continue;
            out.add(c);
        }
        return out;
    }

    /** A customer is reachable if they consented to the channel and have a usable address. */
    public boolean isReachable(Customer c, String channel) {
        return switch (channel) {
            case "EMAIL" -> Boolean.TRUE.equals(c.getConsentEmail()) && c.getEmail() != null && !c.getEmail().isBlank();
            case "SMS" -> Boolean.TRUE.equals(c.getConsentSms()) && c.getMobile() != null && !c.getMobile().isBlank();
            default -> Boolean.TRUE.equals(c.getConsentWhatsapp()) && c.getMobile() != null && !c.getMobile().isBlank();
        };
    }

    public AudienceFilter filterOf(Campaign c) {
        return new AudienceFilter(c.getSegment(), c.getMinSpend(), c.getMinVisits(),
                c.getDormantDays(), c.getVipOnly(), c.getChannel());
    }

    // ---------------------------------------------------------------------
    // CRUD
    // ---------------------------------------------------------------------

    public record CampaignBody(String name, String channel, String segment, BigDecimal minSpend,
                               Integer minVisits, Integer dormantDays, Boolean vipOnly,
                               String subject, String message, String scheduledAt) {
    }

    @Transactional
    public Campaign create(CampaignBody body, AuthUser actor) {
        validate(body);
        Campaign c = new Campaign();
        c.setStatus("DRAFT");
        apply(c, body);
        c.setCreatedBy(actor != null ? actor.getId() : null);
        c.setCreatedByName(actor != null ? actor.getFullName() : null);
        c.setCreatedAt(LocalDateTime.now());
        c.setUpdatedAt(LocalDateTime.now());
        c.setTotalRecipients(audience(filterOf(c)).size());
        return campaignRepository.save(c);
    }

    @Transactional
    public Campaign update(Long id, CampaignBody body, AuthUser actor) {
        Campaign c = require(id);
        if (!Set.of("DRAFT", "SCHEDULED", "FAILED").contains(c.getStatus())) {
            throw ApiException.badRequest("CAMPAIGN_LOCKED", "Only draft, scheduled or failed campaigns can be edited");
        }
        validate(body);
        apply(c, body);
        c.setUpdatedAt(LocalDateTime.now());
        c.setTotalRecipients(audience(filterOf(c)).size());
        return campaignRepository.save(c);
    }

    private void validate(CampaignBody body) {
        if (body.name() == null || body.name().isBlank()) {
            throw ApiException.badRequest("NAME_REQUIRED", "Campaign name is required");
        }
        if (body.name().trim().length() > 150) {
            throw ApiException.badRequest("NAME_TOO_LONG", "Campaign name must be 150 characters or fewer");
        }
        if (body.message() == null || body.message().isBlank()) {
            throw ApiException.badRequest("MESSAGE_REQUIRED", "Campaign message is required");
        }
        if (body.message().length() > 2000) {
            throw ApiException.badRequest("MESSAGE_TOO_LONG", "Campaign message must be 2000 characters or fewer");
        }
        String channel = body.channel() == null ? "WHATSAPP" : body.channel().toUpperCase();
        if (!CHANNELS.contains(channel)) {
            throw ApiException.badRequest("INVALID_CHANNEL", "Channel must be WHATSAPP, EMAIL or SMS");
        }
        if ("EMAIL".equals(channel) && (body.subject() == null || body.subject().isBlank())) {
            throw ApiException.badRequest("SUBJECT_REQUIRED", "Email campaigns need a subject");
        }
        if (body.subject() != null && body.subject().length() > 200) {
            throw ApiException.badRequest("SUBJECT_TOO_LONG", "Email subject must be 200 characters or fewer");
        }
        if (body.segment() != null && !body.segment().isBlank() && !SEGMENTS.contains(body.segment().toUpperCase())) {
            throw ApiException.badRequest("INVALID_SEGMENT", "Unknown customer segment");
        }
        if (body.scheduledAt() != null && !body.scheduledAt().isBlank()) parseSchedule(body.scheduledAt());
    }

    private static final Set<String> SEGMENTS = Set.of("NEW", "REGULAR", "FREQUENT", "VIP", "DORMANT");

    /** Parses an ISO local date-time, turning bad input into a clean 400 instead of a 500. */
    private LocalDateTime parseSchedule(String raw) {
        try {
            return LocalDateTime.parse(raw.trim());
        } catch (Exception e) {
            throw ApiException.badRequest("INVALID_SCHEDULE", "Schedule time must look like 2026-12-31T18:30");
        }
    }

    private void apply(Campaign c, CampaignBody b) {
        c.setName(b.name().trim());
        c.setChannel(b.channel() == null ? "WHATSAPP" : b.channel().toUpperCase());
        c.setSegment(b.segment() == null || b.segment().isBlank() ? null : b.segment().toUpperCase());
        c.setMinSpend(b.minSpend());
        c.setMinVisits(b.minVisits());
        c.setDormantDays(b.dormantDays());
        c.setVipOnly(Boolean.TRUE.equals(b.vipOnly()));
        c.setSubject(b.subject());
        c.setMessage(b.message());
        c.setConsentRequired(true);
        if (b.scheduledAt() != null && !b.scheduledAt().isBlank()) {
            c.setScheduledAt(parseSchedule(b.scheduledAt()));
            c.setStatus("SCHEDULED");
        } else if ("SCHEDULED".equals(c.getStatus())) {
            c.setStatus("DRAFT");
            c.setScheduledAt(null);
        }
    }

    @Transactional
    public Campaign schedule(Long id, String scheduledAt) {
        Campaign c = require(id);
        if (!Set.of("DRAFT", "SCHEDULED", "FAILED").contains(c.getStatus())) {
            throw ApiException.badRequest("CAMPAIGN_LOCKED", "Campaign has already been sent");
        }
        if (scheduledAt == null || scheduledAt.isBlank()) {
            throw ApiException.badRequest("SCHEDULE_REQUIRED", "A schedule date-time is required");
        }
        c.setScheduledAt(parseSchedule(scheduledAt));
        c.setStatus("SCHEDULED");
        c.setUpdatedAt(LocalDateTime.now());
        return campaignRepository.save(c);
    }

    @Transactional
    public Campaign cancel(Long id) {
        Campaign c = require(id);
        if ("SENT".equals(c.getStatus())) {
            throw ApiException.badRequest("CAMPAIGN_LOCKED", "A sent campaign cannot be cancelled");
        }
        c.setStatus("CANCELLED");
        c.setUpdatedAt(LocalDateTime.now());
        return campaignRepository.save(c);
    }

    @Transactional
    public void delete(Long id) {
        Campaign c = require(id);
        if (!Set.of("DRAFT", "CANCELLED", "FAILED").contains(c.getStatus())) {
            throw ApiException.badRequest("CAMPAIGN_LOCKED", "Only draft, cancelled or failed campaigns can be deleted");
        }
        campaignRepository.delete(c);
    }

    // ---------------------------------------------------------------------
    // Send
    // ---------------------------------------------------------------------

    @Transactional
    public Map<String, Object> send(Long id, AuthUser actor) {
        Campaign c = require(id);
        if ("SENT".equals(c.getStatus())) {
            throw ApiException.badRequest("ALREADY_SENT", "This campaign has already been sent");
        }
        if ("CANCELLED".equals(c.getStatus())) {
            throw ApiException.badRequest("CAMPAIGN_CANCELLED", "A cancelled campaign cannot be sent");
        }
        // FAILED (every delivery failed) is deliberately retryable: send() skips recipients
        // already marked SENT in earlier attempts and re-attempts the rest.
        // A campaign left in SENDING after a crash / restart is recoverable once it is stale.
        if ("SENDING".equals(c.getStatus())) {
            LocalDateTime touched = c.getUpdatedAt() != null ? c.getUpdatedAt() : c.getCreatedAt();
            boolean stale = touched == null || touched.isBefore(LocalDateTime.now().minusMinutes(5));
            if (!stale) {
                throw ApiException.badRequest("ALREADY_SENDING", "This campaign is already being sent");
            }
        }
        List<Customer> targets = audience(filterOf(c));
        int batchSize = Math.max(1, settings.getInt("crm.campaign_batch_size", 50));
        c.setStatus("SENDING");
        c.setUpdatedAt(LocalDateTime.now());
        campaignRepository.save(c);

        // Skip anyone already delivered to in an earlier (partial) attempt for this campaign.
        Set<Long> alreadyHandled = new HashSet<>();
        for (CampaignRecipient existing : recipientRepository.findByCampaignIdOrderByIdAsc(c.getId())) {
            if ("SENT".equals(existing.getStatus())) alreadyHandled.add(existing.getCustomerId());
        }

        List<Customer> pending = targets.stream()
                .filter(cu -> !alreadyHandled.contains(cu.getId())).toList();
        for (Customer customer : pending) {
            CampaignRecipient r = new CampaignRecipient();
            r.setCampaignId(c.getId());
            r.setCustomerId(customer.getId());
            r.setCustomerName(customer.getFullName());
            r.setMobile(customer.getMobile());
            r.setEmail(customer.getEmail());
            r.setRendered(render(c.getMessage(), customer));
            try {
                String target = "EMAIL".equals(c.getChannel()) ? customer.getEmail() : customer.getMobile();
                MessagingGateway.Result outcome = dispatch(c.getChannel(), target, c.getSubject(), r.getRendered());
                r.setStatus(outcome.status());
                r.setProvider(outcome.provider());
                r.setError(outcome.error());
            } catch (Exception e) {
                r.setStatus("FAILED");
                r.setProvider("NONE");
                r.setError(e.getMessage() == null ? "Dispatch failed" : e.getMessage().substring(0, Math.min(300, e.getMessage().length())));
            }
            r.setCreatedAt(LocalDateTime.now());
            try {
                recipientRepository.save(r);
            } catch (Exception persistError) {
                // Never let one bad row abort a send that has already been claimed (status SENDING):
                // log and continue so the campaign can still be finalised.
                org.slf4j.LoggerFactory.getLogger(CampaignService.class)
                        .warn("Could not persist campaign recipient {} for campaign {}: {}",
                                customer.getId(), c.getId(), persistError.getMessage());
            }
        }
        int totalSent = (int) recipientRepository.countByCampaignIdAndStatus(c.getId(), "SENT");
        int totalFailed = (int) recipientRepository.countByCampaignIdAndStatus(c.getId(), "FAILED");
        c.setTotalRecipients(targets.size());
        c.setSentCount(totalSent);
        c.setFailedCount(totalFailed);
        c.setSentAt(LocalDateTime.now());
        // If every single delivery failed (e.g. the gateway is down), record FAILED so the
        // UI/audit shows what happened and the operator can retry; otherwise SENT.
        boolean allFailed = totalFailed > 0 && totalSent == 0 && totalFailed >= targets.size();
        c.setStatus(allFailed ? "FAILED" : "SENT");
        c.setUpdatedAt(LocalDateTime.now());
        campaignRepository.save(c);

        notificationService.notify("CRM_CAMPAIGN_SENT", allFailed ? "Campaign failed" : "Campaign sent",
                "Campaign \"" + c.getName() + "\" " + (allFailed ? "failed for all " : "sent to ")
                        + totalSent + (allFailed ? "" : " guest(s)") + (totalFailed > 0 ? " (" + totalFailed + " failed)" : "") + ".",
                allFailed ? "ERROR" : "INFO", "GENERAL_MANAGER", null, "CAMPAIGN", c.getId());
        auditService.log("CAMPAIGN_SENT", "CAMPAIGN", String.valueOf(c.getId()), null,
                c.getName() + " → " + totalSent + " sent, " + totalFailed + " failed");

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("campaignId", c.getId());
        resp.put("audience", targets.size());
        resp.put("sent", totalSent);
        resp.put("failed", totalFailed);
        resp.put("status", c.getStatus());
        // Honest delivery mode: SIMULATED unless a real provider is configured for the channel.
        resp.put("deliveryMode", gateway.isLive(c.getChannel()) ? "LIVE" : "SIMULATED");
        return resp;
    }

    /**
     * Delivers one message through the configured provider (SMTP / SMS gateway / WhatsApp
     * Cloud API). Falls back to a clearly-marked simulated send when no provider is set.
     */
    protected MessagingGateway.Result dispatch(String channel, String target, String subject, String message) {
        return gateway.send(channel, target, subject, message);
    }

    /** Substitutes {{name}}, {{first_name}}, {{spend}}, {{visits}}, {{tier_placeholder}} placeholders. */
    public static String render(String template, Customer c) {
        if (template == null) return "";
        String firstName = c.getFullName() == null ? "Guest" : c.getFullName().trim().split("\\s+")[0];
        return template
                .replace("{{name}}", c.getFullName() == null ? "Guest" : c.getFullName())
                .replace("{{first_name}}", firstName)
                .replace("{{spend}}", String.valueOf(Money.nz(c.getTotalSpend())))
                .replace("{{visits}}", String.valueOf(c.getTotalVisits() == null ? 0 : c.getTotalVisits()));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detail(Long id) {
        Campaign c = require(id);
        List<CampaignRecipient> recipients = recipientRepository.findByCampaignIdOrderByIdAsc(id);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("campaign", c);
        resp.put("recipients", recipients);
        resp.put("audiencePreview", audience(filterOf(c)).stream().limit(50).map(x -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", x.getId());
            m.put("fullName", x.getFullName() == null ? "" : x.getFullName());
            m.put("mobile", x.getMobile() == null ? "" : x.getMobile());
            m.put("email", x.getEmail() == null ? "" : x.getEmail());
            m.put("segment", x.getSegment() == null ? "" : x.getSegment());
            return m;
        }).toList());
        resp.put("stats", Map.of(
                "total", recipients.size(),
                "sent", recipientRepository.countByCampaignIdAndStatus(id, "SENT"),
                "failed", recipientRepository.countByCampaignIdAndStatus(id, "FAILED"),
                "queued", recipientRepository.countByCampaignIdAndStatus(id, "QUEUED")));
        return resp;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> overview() {
        List<Campaign> all = campaignRepository.findAllByOrderByCreatedAtDesc();
        long sent = all.stream().filter(c -> "SENT".equals(c.getStatus())).count();
        long draft = all.stream().filter(c -> "DRAFT".equals(c.getStatus())).count();
        long scheduled = all.stream().filter(c -> "SCHEDULED".equals(c.getStatus())).count();
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("campaigns", all);
        resp.put("stats", Map.of("total", all.size(), "sent", sent, "draft", draft, "scheduled", scheduled));
        Map<String, Object> modes = new LinkedHashMap<>();
        modes.put("email", gateway.isLive("EMAIL") ? "LIVE" : "SIMULATED");
        modes.put("sms", gateway.isLive("SMS") ? "LIVE" : "SIMULATED");
        modes.put("whatsapp", gateway.isLive("WHATSAPP") ? "LIVE" : "SIMULATED");
        resp.put("deliveryModes", modes);
        return resp;
    }

    private Campaign require(Long id) {
        return campaignRepository.findById(id).orElseThrow(() ->
                ApiException.notFound("CAMPAIGN_NOT_FOUND", "Campaign not found"));
    }

    /** Scheduled campaigns whose time has come. Called by the scheduler. */
    @Transactional
    public List<Long> sendDueScheduled() {
        List<Campaign> due = campaignRepository.findByStatusAndScheduledAtLessThanEqual("SCHEDULED", LocalDateTime.now());
        List<Long> sent = new ArrayList<>();
        for (Campaign c : due) {
            try {
                send(c.getId(), null);
                sent.add(c.getId());
            } catch (Exception ignored) {
                // Leave the campaign scheduled; it will be retried on the next tick.
            }
        }
        return sent;
    }
}
