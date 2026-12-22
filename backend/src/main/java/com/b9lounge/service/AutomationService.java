package com.b9lounge.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.CrmAutomation;
import com.b9lounge.entity.CrmAutomationRun;
import com.b9lounge.entity.Customer;
import com.b9lounge.entity.LoyaltyAccount;
import com.b9lounge.entity.LoyaltyTransaction;
import com.b9lounge.repository.CrmAutomationRepository;
import com.b9lounge.repository.CrmAutomationRunRepository;
import com.b9lounge.repository.CustomerRepository;
import com.b9lounge.repository.LoyaltyAccountRepository;
import com.b9lounge.repository.LoyaltyTransactionRepository;
import com.b9lounge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * CRM automations: birthday, anniversary, win-back and custom journeys.
 *
 * <p>Each automation carries a channel (WhatsApp/Email/SMS) and a message template with
 * {{name}} / {{first_name}} placeholders. Runs are de-duplicated per customer per period
 * via a unique {@code run_key} (e.g. {@code BIRTHDAY:7:2026}) so a customer is never
 * messaged twice for the same event. Optional bonus points are credited to the guest's
 * loyalty account.</p>
 */
@Service
public class AutomationService {

    private static final Set<String> TRIGGERS = Set.of("BIRTHDAY", "ANNIVERSARY", "WINBACK", "CUSTOM");

    private final CrmAutomationRepository automationRepository;
    private final CrmAutomationRunRepository runRepository;
    private final CustomerRepository customerRepository;
    private final LoyaltyAccountRepository loyaltyAccountRepository;
    private final LoyaltyTransactionRepository loyaltyTransactionRepository;
    private final SettingsService settings;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final MessagingGateway gateway;

    public AutomationService(CrmAutomationRepository automationRepository, CrmAutomationRunRepository runRepository,
                             CustomerRepository customerRepository, LoyaltyAccountRepository loyaltyAccountRepository,
                             LoyaltyTransactionRepository loyaltyTransactionRepository, SettingsService settings,
                             NotificationService notificationService, AuditService auditService,
                             MessagingGateway gateway) {
        this.automationRepository = automationRepository;
        this.runRepository = runRepository;
        this.customerRepository = customerRepository;
        this.loyaltyAccountRepository = loyaltyAccountRepository;
        this.loyaltyTransactionRepository = loyaltyTransactionRepository;
        this.settings = settings;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.gateway = gateway;
    }

    // ---------------------------------------------------------------------
    // CRUD
    // ---------------------------------------------------------------------

    public record AutomationBody(String name, String triggerType, String channel, String template,
                                 Integer bonusPoints, Integer daysBefore, Integer dormantDays,
                                 String status, Boolean consentRequired) {
    }

    @Transactional
    public CrmAutomation create(AutomationBody body, AuthUser actor) {
        validate(body);
        CrmAutomation a = new CrmAutomation();
        apply(a, body);
        a.setCreatedBy(actor != null ? actor.getId() : null);
        a.setCreatedByName(actor != null ? actor.getFullName() : null);
        a.setCreatedAt(LocalDateTime.now());
        a.setUpdatedAt(LocalDateTime.now());
        return automationRepository.save(a);
    }

    @Transactional
    public CrmAutomation update(Long id, AutomationBody body, AuthUser actor) {
        CrmAutomation a = require(id);
        validate(body);
        apply(a, body);
        a.setUpdatedAt(LocalDateTime.now());
        return automationRepository.save(a);
    }

    @Transactional
    public CrmAutomation setStatus(Long id, String status) {
        CrmAutomation a = require(id);
        String s = status == null ? "ACTIVE" : status.toUpperCase();
        if (!Set.of("ACTIVE", "PAUSED").contains(s)) {
            throw ApiException.badRequest("INVALID_STATUS", "Status must be ACTIVE or PAUSED");
        }
        a.setStatus(s);
        a.setUpdatedAt(LocalDateTime.now());
        return automationRepository.save(a);
    }

    @Transactional
    public void delete(Long id) {
        automationRepository.delete(require(id));
    }

    private void validate(AutomationBody body) {
        if (body.name() == null || body.name().isBlank()) {
            throw ApiException.badRequest("NAME_REQUIRED", "Automation name is required");
        }
        String trigger = body.triggerType() == null ? "" : body.triggerType().toUpperCase();
        if (!TRIGGERS.contains(trigger)) {
            throw ApiException.badRequest("INVALID_TRIGGER", "Trigger must be BIRTHDAY, ANNIVERSARY, WINBACK or CUSTOM");
        }
        if (body.template() == null || body.template().isBlank()) {
            throw ApiException.badRequest("TEMPLATE_REQUIRED", "Message template is required");
        }
        if (body.template().length() > 2000) {
            throw ApiException.badRequest("TEMPLATE_TOO_LONG", "Message template must be 2000 characters or fewer");
        }
        if (body.name().trim().length() > 150) {
            throw ApiException.badRequest("NAME_TOO_LONG", "Automation name must be 150 characters or fewer");
        }
        if (body.status() != null && !body.status().isBlank()
                && !Set.of("ACTIVE", "PAUSED").contains(body.status().toUpperCase())) {
            throw ApiException.badRequest("INVALID_STATUS", "Status must be ACTIVE or PAUSED");
        }
        if (body.bonusPoints() != null && (body.bonusPoints() < 0 || body.bonusPoints() > 100000)) {
            throw ApiException.badRequest("INVALID_BONUS", "Bonus points must be between 0 and 100000");
        }
        String channel = body.channel() == null ? "WHATSAPP" : body.channel().toUpperCase();
        if (!Set.of("WHATSAPP", "EMAIL", "SMS").contains(channel)) {
            throw ApiException.badRequest("INVALID_CHANNEL", "Channel must be WHATSAPP, EMAIL or SMS");
        }
    }

    private void apply(CrmAutomation a, AutomationBody b) {
        a.setName(b.name().trim());
        a.setTriggerType(b.triggerType().toUpperCase());
        a.setChannel(b.channel() == null ? "WHATSAPP" : b.channel().toUpperCase());
        a.setTemplate(b.template());
        a.setBonusPoints(b.bonusPoints() == null ? 0 : Math.max(0, b.bonusPoints()));
        a.setDaysBefore(b.daysBefore() == null ? 0 : Math.max(0, b.daysBefore()));
        a.setDormantDays(b.dormantDays());
        a.setStatus(b.status() == null || b.status().isBlank() ? "ACTIVE" : b.status().toUpperCase());
        a.setConsentRequired(b.consentRequired() == null || b.consentRequired());
    }

    public CrmAutomation get(Long id) {
        return require(id);
    }

    private CrmAutomation require(Long id) {
        return automationRepository.findById(id).orElseThrow(() ->
                ApiException.notFound("AUTOMATION_NOT_FOUND", "Automation not found"));
    }

    // ---------------------------------------------------------------------
    // Runner
    // ---------------------------------------------------------------------

    /** Runs every ACTIVE automation once. Returns a summary per automation. */
    @Transactional
    public Map<String, Object> runAll() {
        if (!settings.getBool("crm.automation_enabled", true)) {
            throw ApiException.badRequest("AUTOMATION_DISABLED", "CRM automations are disabled in settings");
        }
        List<Map<String, Object>> results = new ArrayList<>();
        int totalSent = 0;
        for (CrmAutomation a : automationRepository.findByStatus("ACTIVE")) {
            try {
                Map<String, Object> r = runOne(a);
                totalSent += (int) r.get("sent");
                results.add(r);
            } catch (Exception e) {
                // One broken automation must not block the rest of the batch.
                Map<String, Object> failed = new LinkedHashMap<>();
                failed.put("automationId", a.getId());
                failed.put("name", a.getName());
                failed.put("error", e.getMessage());
                results.add(failed);
            }
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("ran", results.size());
        resp.put("totalSent", totalSent);
        resp.put("results", results);
        return resp;
    }

    /** Runs a single automation and records every attempt in crm_automation_runs. */
    @Transactional
    public Map<String, Object> runOne(CrmAutomation a) {
        LocalDate today = LocalDate.now();
        List<Customer> targets = eligible(a, today);
        int sent = 0, skipped = 0, pointsAwarded = 0;
        for (Customer c : targets) {
            String runKey = runKey(a, c, today);
            if (runRepository.existsByRunKey(runKey)) {
                skipped++;
                continue;
            }
            String message = render(a.getTemplate(), c);
            CrmAutomationRun run = new CrmAutomationRun();
            run.setAutomationId(a.getId());
            run.setCustomerId(c.getId());
            run.setCustomerName(c.getFullName());
            run.setChannel(a.getChannel());
            run.setMessage(message);
            run.setRunKey(runKey);
            run.setCreatedAt(LocalDateTime.now());

            boolean reachable = a.getConsentRequired() != null && a.getConsentRequired()
                    ? reachableOnChannel(c, a.getChannel()) : true;
            if (!reachable) {
                run.setStatus("SKIPPED");
                try {
                    runRepository.save(run);
                } catch (org.springframework.dao.DataIntegrityViolationException dup) {
                    // run_key already recorded — nothing to do
                }
                skipped++;
                continue;
            }
            // Deliver through the configured provider (or simulated when nothing is configured).
            MessagingGateway.Result outcome = dispatch(a.getChannel(), c, message);
            run.setStatus(outcome.status());
            run.setProvider(outcome.provider());
            run.setError(outcome.error());
            int points = a.getBonusPoints() == null ? 0 : a.getBonusPoints();
            try {
                runRepository.save(run);
            } catch (org.springframework.dao.DataIntegrityViolationException dup) {
                // Another scheduler tick / manual run already claimed this run_key.
                skipped++;
                continue;
            }
            if (points > 0 && "SENT".equals(outcome.status())) {
                awardPoints(c, points, "Automation: " + a.getName(), a.getTriggerType());
                run.setPointsAwarded(points);
                runRepository.save(run);
                pointsAwarded += points;
            }
            if ("SENT".equals(outcome.status())) sent++; else skipped++;
        }
        a.setLastRunAt(LocalDateTime.now());
        a.setUpdatedAt(LocalDateTime.now());
        automationRepository.save(a);

        if (sent > 0) {
            notificationService.notify("CRM_AUTOMATION", "Automation executed",
                    "\"" + a.getName() + "\" contacted " + sent + " guest(s).",
                    "INFO", "GENERAL_MANAGER", null, "AUTOMATION", a.getId());
            auditService.log("AUTOMATION_RUN", "AUTOMATION", String.valueOf(a.getId()), null,
                    a.getName() + " → " + sent + " sent, " + skipped + " skipped");
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("automationId", a.getId());
        resp.put("name", a.getName());
        resp.put("triggerType", a.getTriggerType());
        resp.put("candidates", targets.size());
        resp.put("sent", sent);
        resp.put("skipped", skipped);
        resp.put("pointsAwarded", pointsAwarded);
        resp.put("deliveryMode", gateway.isLive(a.getChannel()) ? "LIVE" : "SIMULATED");
        return resp;
    }

    /** Who should this automation fire for today? */
    private List<Customer> eligible(CrmAutomation a, LocalDate today) {
        List<Customer> out = new ArrayList<>();
        for (Customer c : customerRepository.findAll()) {
            switch (a.getTriggerType()) {
                case "BIRTHDAY" -> {
                    if (c.getDateOfBirth() == null) continue;
                    // Handle 29 Feb birthdays gracefully in non-leap years (fall back to 28 Feb).
                    int day = c.getDateOfBirth().getDayOfMonth();
                    if (c.getDateOfBirth().getMonthValue() == 2 && day == 29 && !today.isLeapYear()) day = 28;
                    LocalDate target = LocalDate.of(today.getYear(), c.getDateOfBirth().getMonthValue(), day);
                    if (target.minusDays(a.getDaysBefore() == null ? 0 : a.getDaysBefore()).equals(today)) out.add(c);
                }
                case "ANNIVERSARY" -> {
                    if (c.getAnniversaryDate() == null) continue;
                    LocalDate target = LocalDate.of(today.getYear(), c.getAnniversaryDate().getMonthValue(), c.getAnniversaryDate().getDayOfMonth());
                    if (target.minusDays(a.getDaysBefore() == null ? 0 : a.getDaysBefore()).equals(today)) out.add(c);
                }
                case "WINBACK" -> {
                    int days = a.getDormantDays() != null && a.getDormantDays() > 0
                            ? a.getDormantDays() : settings.getInt("crm.winback_dormant_days", 60);
                    // Treat never-visited guests as dormant once their profile is older than the window.
                    LocalDateTime lastActivity = c.getLastVisitAt() != null ? c.getLastVisitAt() : c.getCreatedAt();
                    if (lastActivity != null && lastActivity.isBefore(LocalDateTime.now().minusDays(days))
                            && !Boolean.TRUE.equals(c.getIsVip())) out.add(c);
                }
                case "CUSTOM" -> out.add(c);
                default -> { }
            }
        }
        return out;
    }

    /** Delivers an automation message through the shared CRM gateway (real or simulated). */
    protected MessagingGateway.Result dispatch(String channel, Customer c, String message) {
        String target = "EMAIL".equalsIgnoreCase(channel) ? c.getEmail() : c.getMobile();
        return gateway.send(channel, target, null, message);
    }

    private boolean reachableOnChannel(Customer c, String channel) {
        return switch (channel == null ? "WHATSAPP" : channel.toUpperCase()) {
            case "EMAIL" -> Boolean.TRUE.equals(c.getConsentEmail()) && c.getEmail() != null && !c.getEmail().isBlank();
            case "SMS" -> Boolean.TRUE.equals(c.getConsentSms()) && c.getMobile() != null && !c.getMobile().isBlank();
            default -> Boolean.TRUE.equals(c.getConsentWhatsapp()) && c.getMobile() != null && !c.getMobile().isBlank();
        };
    }

    private String runKey(CrmAutomation a, Customer c, LocalDate today) {
        // BIRTHDAY / ANNIVERSARY are annual events → once per customer per year.
        // WINBACK should re-fire for a guest who is still dormant in later periods,
        // and CUSTOM triggers are manual → de-duplicate on the quarter (3-month windows).
        boolean annual = "BIRTHDAY".equals(a.getTriggerType()) || "ANNIVERSARY".equals(a.getTriggerType());
        String period = annual ? String.valueOf(today.getYear())
                : today.getYear() + "Q" + ((today.getMonthValue() - 1) / 3 + 1);
        return a.getTriggerType() + ":" + a.getId() + ":" + c.getId() + ":" + period;
    }

    private void awardPoints(Customer c, int points, String reason, String referenceType) {
        LoyaltyAccount account = loyaltyAccountRepository.findByCustomerId(c.getId()).orElseGet(() -> {
            LoyaltyAccount acc = new LoyaltyAccount();
            acc.setCustomerId(c.getId());
            acc.setPointsBalance(0);
            acc.setLifetimePoints(0);
            acc.setTier("BRONZE");
            acc.setMembershipPlan("B9 REWARDS");
            acc.setIsActive(true);
            return loyaltyAccountRepository.save(acc);
        });
        account.setPointsBalance((account.getPointsBalance() == null ? 0 : account.getPointsBalance()) + points);
        account.setLifetimePoints((account.getLifetimePoints() == null ? 0 : account.getLifetimePoints()) + points);
        account.setTier(tierFor(account.getLifetimePoints()));
        loyaltyAccountRepository.save(account);

        LoyaltyTransaction tx = new LoyaltyTransaction();
        tx.setLoyaltyAccountId(account.getId());
        tx.setTransactionType("BONUS");
        tx.setPoints(points);
        tx.setBalanceAfter(account.getPointsBalance());
        tx.setReferenceType(referenceType);
        tx.setDescription(reason);
        tx.setCreatedAt(LocalDateTime.now());
        loyaltyTransactionRepository.save(tx);
    }

    private String tierFor(int lifetimePoints) {
        if (lifetimePoints >= 5000) return "PLATINUM";
        if (lifetimePoints >= 2000) return "GOLD";
        if (lifetimePoints >= 500) return "SILVER";
        return "BRONZE";
    }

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
    public List<CrmAutomationRun> runs(Long automationId) {
        return automationId == null
                ? runRepository.findAllByOrderByCreatedAtDesc()
                : runRepository.findByAutomationIdOrderByCreatedAtDesc(automationId);
    }

    @Transactional(readOnly = true)
    public List<CrmAutomation> all() {
        return automationRepository.findAllByOrderByCreatedAtDesc();
    }
}
