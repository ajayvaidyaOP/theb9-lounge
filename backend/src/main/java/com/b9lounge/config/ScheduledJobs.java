package com.b9lounge.config;

import com.b9lounge.entity.KitchenTicket;
import com.b9lounge.entity.BarTicket;
import com.b9lounge.repository.BarTicketRepository;
import com.b9lounge.repository.KitchenTicketRepository;
import com.b9lounge.repository.RefreshTokenRepository;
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

    public ScheduledJobs(QrVerificationService qrVerificationService, KitchenTicketRepository kitchenTicketRepository,
                         BarTicketRepository barTicketRepository, NotificationService notificationService,
                         SettingsService settings, InventoryService inventoryService,
                         RefreshTokenRepository refreshTokenRepository) {
        this.qrVerificationService = qrVerificationService;
        this.kitchenTicketRepository = kitchenTicketRepository;
        this.barTicketRepository = barTicketRepository;
        this.notificationService = notificationService;
        this.settings = settings;
        this.inventoryService = inventoryService;
        this.refreshTokenRepository = refreshTokenRepository;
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
}
