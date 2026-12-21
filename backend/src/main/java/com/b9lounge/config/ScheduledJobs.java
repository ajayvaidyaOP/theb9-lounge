package com.b9lounge.config;

import com.b9lounge.entity.KitchenTicket;
import com.b9lounge.entity.BarTicket;
import com.b9lounge.repository.BarTicketRepository;
import com.b9lounge.repository.KitchenTicketRepository;
import com.b9lounge.repository.RefreshTokenRepository;
import com.b9lounge.service.AutomationService;
import com.b9lounge.service.CampaignService;
import com.b9lounge.service.CrmService;
import com.b9lounge.service.InventoryService;
import com.b9lounge.service.NotificationService;
import com.b9lounge.service.QrVerificationService;
import com.b9lounge.service.SettingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Background jobs: session expiry, delayed-ticket alerts, expiring stock, token cleanup.
 */
@Component
public class ScheduledJobs {

    private static final Logger log = LoggerFactory.getLogger(ScheduledJobs.class);

    private final QrVerificationService qrVerificationService;
    private final KitchenTicketRepository kitchenTicketRepository;
    private final BarTicketRepository barTicketRepository;
    private final NotificationService notificationService;
    private final SettingsService settings;
    private final InventoryService inventoryService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final CrmService crmService;
    private final CampaignService campaignService;
    private final AutomationService automationService;

    public ScheduledJobs(QrVerificationService qrVerificationService, KitchenTicketRepository kitchenTicketRepository,
                         BarTicketRepository barTicketRepository, NotificationService notificationService,
                         SettingsService settings, InventoryService inventoryService,
                         RefreshTokenRepository refreshTokenRepository, CrmService crmService,
                         CampaignService campaignService, AutomationService automationService) {
        this.qrVerificationService = qrVerificationService;
        this.kitchenTicketRepository = kitchenTicketRepository;
        this.barTicketRepository = barTicketRepository;
        this.notificationService = notificationService;
        this.settings = settings;
        this.inventoryService = inventoryService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.crmService = crmService;
        this.campaignService = campaignService;
        this.automationService = automationService;
    }

    @Scheduled(fixedDelay = 60_000)
    public void expireTableSessions() {
        int expired = qrVerificationService.expireStaleSessions();
        if (expired > 0) {
            log.info("Expired {} stale table session(s)", expired);
            notificationService.broadcast("/topic/tables", java.util.Map.of("event", "SESSIONS_EXPIRED", "count", expired));
        }
    }

    @Scheduled(fixedDelay = 60_000)
    public void alertDelayedTickets() {
        int kitchenThreshold = settings.kitchenDelayMinutes();
        int barThreshold = settings.barDelayMinutes();
        for (KitchenTicket t : kitchenTicketRepository.findByStatusInOrderByCreatedAtAsc(List.of("NEW", "PREPARING"))) {
            if (t.getCreatedAt() != null && Duration.between(t.getCreatedAt(), LocalDateTime.now()).toMinutes() >= kitchenThreshold
                    && !"HIGH".equals(t.getPriority())) {
                t.setPriority("HIGH");
                kitchenTicketRepository.save(t);
                notificationService.notify("KITCHEN_DELAY", "Kitchen ticket delayed",
                        "Ticket " + t.getTicketNumber() + " has been open for over " + kitchenThreshold + " minutes.",
                        "WARNING", "KITCHEN_STAFF", null, "KITCHEN_TICKET", t.getId());
                notificationService.broadcast("/topic/kitchen", java.util.Map.of("event", "KITCHEN_DELAY", "ticketId", t.getId()));
            }
        }
        for (BarTicket t : barTicketRepository.findByStatusInOrderByCreatedAtAsc(List.of("NEW", "PREPARING"))) {
            if (t.getCreatedAt() != null && Duration.between(t.getCreatedAt(), LocalDateTime.now()).toMinutes() >= barThreshold
                    && !"HIGH".equals(t.getPriority())) {
                t.setPriority("HIGH");
                barTicketRepository.save(t);
                notificationService.notify("BAR_DELAY", "Bar ticket delayed",
                        "Ticket " + t.getTicketNumber() + " has been open for over " + barThreshold + " minutes.",
                        "WARNING", "BAR_STAFF", null, "BAR_TICKET", t.getId());
                notificationService.broadcast("/topic/bar", java.util.Map.of("event", "BAR_DELAY", "ticketId", t.getId()));
            }
        }
    }

    @Scheduled(cron = "0 0 8 * * *")
    public void flagExpiringStock() {
        inventoryService.flagExpiringBatches();
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void cleanupExpiredTokens() {
        refreshTokenRepository.deleteByExpiresAtBefore(LocalDateTime.now().minusDays(1));
    }

    /** Fire due CRMs automations (birthday / anniversary / win-back) every morning. */
    @Scheduled(cron = "0 0 9 * * *")
    public void runCrmAutomations() {
        try {
            var result = automationService.runAll();
            log.info("CRM automations run: {} sent", result.get("totalSent"));
        } catch (Exception e) {
            log.warn("CRM automation run skipped: {}", e.getMessage());
        }
    }

    /** Dispatch scheduled CRM campaigns whose time has arrived. */
    @Scheduled(fixedDelay = 60_000)
    public void sendScheduledCampaigns() {
        try {
            var sent = campaignService.sendDueScheduled();
            if (!sent.isEmpty()) log.info("Scheduled CRM campaigns sent: {}", sent);
        } catch (Exception e) {
            log.warn("Scheduled CRM campaign dispatch failed: {}", e.getMessage());
        }
    }

    /** Refresh customer segments once a day so recency-driven changes (dormant, frequent) apply. */
    @Scheduled(cron = "0 15 4 * * *")
    public void recalculateCustomerSegments() {
        try {
            int changed = crmService.recalcAllSegments();
            if (changed > 0) log.info("Recalculated {} customer segments", changed);
        } catch (Exception e) {
            log.warn("Segment recalculation failed: {}", e.getMessage());
        }
    }
}
