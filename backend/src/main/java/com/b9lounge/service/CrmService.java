package com.b9lounge.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * CRM core: visit logging, segment recalculation, customer timeline, RFM/CLV analytics,
 * duplicate merging and notes. Keeps the existing customer / loyalty / feedback tables
 * consistent while providing the data a real CRM needs.
 */
@Service
public class CrmService {

    /** Days of inactivity after which an otherwise-active guest is considered DORMANT. */
    private static final int DORMANT_DAYS = 90;

    private final CustomerRepository customerRepository;
    private final CustomerVisitRepository visitRepository;
    private final CustomerNoteRepository noteRepository;
    private final LoyaltyAccountRepository loyaltyAccountRepository;
    private final LoyaltyTransactionRepository loyaltyTransactionRepository;
    private final CustomerFeedbackRepository feedbackRepository;
    private final OrderRepository orderRepository;
    private final ReservationRepository reservationRepository;
    private final CampaignRecipientRepository recipientRepository;
    private final CrmAutomationRunRepository automationRunRepository;
    private final SettingsService settings;
    private final AuditService auditService;

    public CrmService(CustomerRepository customerRepository, CustomerVisitRepository visitRepository,
                      CustomerNoteRepository noteRepository, LoyaltyAccountRepository loyaltyAccountRepository,
                      LoyaltyTransactionRepository loyaltyTransactionRepository,
                      CustomerFeedbackRepository feedbackRepository, OrderRepository orderRepository,
                      ReservationRepository reservationRepository, CampaignRecipientRepository recipientRepository,
                      CrmAutomationRunRepository automationRunRepository, SettingsService settings,
                      AuditService auditService) {
        this.customerRepository = customerRepository;
        this.visitRepository = visitRepository;
        this.noteRepository = noteRepository;
        this.loyaltyAccountRepository = loyaltyAccountRepository;
        this.loyaltyTransactionRepository = loyaltyTransactionRepository;
        this.feedbackRepository = feedbackRepository;
        this.orderRepository = orderRepository;
        this.reservationRepository = reservationRepository;
        this.recipientRepository = recipientRepository;
        this.automationRunRepository = automationRunRepository;
        this.settings = settings;
        this.auditService = auditService;
    }

    // =====================================================================
    // VISITS + SEGMENT RECALCULATION
    // =====================================================================

    /**
     * Logs a visit row for a settled order (idempotent per order) and recalculates the
     * customer's segment. Called from BillingService.onOrderSettled.
     */
    @Transactional
    public void onOrderSettled(Order order, AuthUser actor) {
        if (order.getCustomerId() == null) return;
        if (order.getId() != null && visitRepository.existsByOrderId(order.getId())) return;

        CustomerVisit visit = new CustomerVisit();
        visit.setCustomerId(order.getCustomerId());
        visit.setOrderId(order.getId());
        visit.setVisitDate(order.getPlacedAt() != null ? order.getPlacedAt().toLocalDate() : LocalDate.now());
        visit.setPartySize(order.getGuestCount() == null ? 1 : order.getGuestCount());
        visit.setSpendAmount(Money.scale(Money.nz(order.getTotalAmount())));
        visit.setNotes("Order " + order.getOrderNumber());
        visitRepository.save(visit);

        customerRepository.findById(order.getCustomerId()).ifPresent(customer -> {
            customer.setLastVisitAt(order.getCompletedAt() != null ? order.getCompletedAt() : LocalDateTime.now());
            recalcSegment(customer);
            customerRepository.save(customer);
        });
    }

    /**
     * Derives the customer segment from visit count, spend and recency:
     *   NEW (0-1 visits) → REGULAR (2-4) → FREQUENT (5+ visits or high spend) → DORMANT (90+ days idle).
     * VIP is managed separately (explicit flag) and is never overwritten here.
     */
    public String deriveSegment(Customer c) {
        int visits = c.getTotalVisits() == null ? 0 : c.getTotalVisits();
        BigDecimal spend = Money.nz(c.getTotalSpend());
        LocalDateTime last = c.getLastVisitAt();
        boolean dormant = last != null && last.isBefore(LocalDateTime.now().minusDays(DORMANT_DAYS))
                && !Boolean.TRUE.equals(c.getIsVip());
        if (Boolean.TRUE.equals(c.getIsVip())) return "VIP";
        if (dormant) return "DORMANT";
        if (visits == 0) return "NEW";
        if (visits == 1) return "NEW";
        if (visits >= 5 || spend.compareTo(new BigDecimal("20000")) >= 0) return "FREQUENT";
        return "REGULAR";
    }

    public String recalcSegment(Customer c) {
        String segment = deriveSegment(c);
        c.setSegment(segment);
        return segment;
    }

    /** Recalculate segments for every customer; returns how many changed. */
    @Transactional
    public int recalcAllSegments() {
        int changed = 0;
        for (Customer c : customerRepository.findAll()) {
            String before = c.getSegment();
            String after = recalcSegment(c);
            if (!Objects.equals(before, after)) {
                customerRepository.save(c);
                changed++;
            }
        }
        return changed;
    }

    // =====================================================================
    // TIMELINE
    // =====================================================================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> timeline(Long customerId) {
        customerRepository.findById(customerId).orElseThrow(() ->
                ApiException.notFound("CUSTOMER_NOT_FOUND", "Customer not found"));
        List<Map<String, Object>> events = new ArrayList<>();

        for (Order o : orderRepository.findByCustomerIdOrderByPlacedAtDesc(customerId)) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("type", "ORDER");
            e.put("at", o.getPlacedAt() != null ? o.getPlacedAt().toString() : "");
            e.put("title", "Order " + o.getOrderNumber());
            e.put("detail", o.getStatus() + " · " + (o.getTotalAmount() == null ? "₹0" : "₹" + o.getTotalAmount()));
            e.put("amount", o.getTotalAmount());
            e.put("status", o.getStatus());
            e.put("referenceId", o.getId());
            events.add(e);
        }
        for (Reservation r : reservationRepository.findByCustomerIdOrderByStartTimeDesc(customerId)) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("type", "RESERVATION");
            e.put("at", r.getStartTime() != null ? r.getStartTime().toString() : "");
            e.put("title", "Reservation " + r.getReferenceNumber());
            e.put("detail", r.getReservationDate() + " · " + (r.getGuestCount() == null ? "" : r.getGuestCount() + " guests"));
            e.put("status", r.getStatus());
            e.put("referenceId", r.getId());
            events.add(e);
        }
        for (CustomerVisit v : visitRepository.findByCustomerIdOrderByVisitDateDesc(customerId)) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("type", "VISIT");
            e.put("at", v.getVisitDate() != null ? v.getVisitDate().toString() : "");
            e.put("title", "Visit logged");
            e.put("detail", (v.getPartySize() == null ? "1" : v.getPartySize()) + " guests · ₹"
                    + (v.getSpendAmount() == null ? "0" : v.getSpendAmount()));
            e.put("referenceId", v.getId());
            events.add(e);
        }
        for (CustomerFeedback f : feedbackRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("type", "FEEDBACK");
            e.put("at", f.getCreatedAt() != null ? f.getCreatedAt().toString() : "");
            e.put("title", (Boolean.TRUE.equals(f.getIsComplaint()) ? "Complaint" : "Feedback") + " · " + f.getOverallRating() + "/5");
            e.put("detail", f.getFeedbackMessage());
            e.put("status", f.getStatus());
            e.put("referenceId", f.getId());
            events.add(e);
        }
        for (CustomerNote n : noteRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("type", "NOTE");
            e.put("at", n.getCreatedAt() != null ? n.getCreatedAt().toString() : "");
            e.put("title", "Note · " + n.getNoteType());
            e.put("detail", n.getContent());
            e.put("by", n.getCreatedByName());
            e.put("referenceId", n.getId());
            events.add(e);
        }
        for (CrmAutomationRun run : automationRunRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("type", "AUTOMATION");
            e.put("at", run.getCreatedAt() != null ? run.getCreatedAt().toString() : "");
            e.put("title", "Automation · " + run.getChannel());
            e.put("detail", run.getMessage());
            e.put("status", run.getStatus());
            e.put("referenceId", run.getId());
            events.add(e);
        }
        for (CampaignRecipient rec : recipientRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("type", "CAMPAIGN");
            e.put("at", rec.getCreatedAt() != null ? rec.getCreatedAt().toString() : "");
            e.put("title", "Campaign message · " + rec.getStatus());
            e.put("detail", rec.getRendered());
            e.put("status", rec.getStatus());
            e.put("referenceId", rec.getCampaignId());
            events.add(e);
        }
        events.sort((a, b) -> String.valueOf(b.get("at")).compareTo(String.valueOf(a.get("at"))));
        return events;
    }

    // =====================================================================
    // NOTES
    // =====================================================================

    @Transactional
    public CustomerNote addNote(Long customerId, String noteType, String content, AuthUser actor) {
        customerRepository.findById(customerId).orElseThrow(() ->
                ApiException.notFound("CUSTOMER_NOT_FOUND", "Customer not found"));
        if (content == null || content.isBlank()) {
            throw ApiException.badRequest("EMPTY_NOTE", "Note content is required");
        }
        CustomerNote note = new CustomerNote();
        note.setCustomerId(customerId);
        note.setNoteType(noteType == null || noteType.isBlank() ? "NOTE" : noteType.toUpperCase());
        note.setContent(content.trim());
        note.setCreatedBy(actor != null ? actor.getId() : null);
        note.setCreatedByName(actor != null ? actor.getFullName() : null);
        note.setCreatedAt(LocalDateTime.now());
        return noteRepository.save(note);
    }

    // =====================================================================
    // RFM / CLV ANALYTICS
    // =====================================================================

    @Transactional(readOnly = true)
    public Map<String, Object> analytics() {
        List<Customer> customers = customerRepository.findAll();
        long now = System.currentTimeMillis();
        int total = customers.size();

        long vip = 0, repeat = 0, dormant = 0, atRisk = 0, newGuests = 0;
        BigDecimal totalSpend = BigDecimal.ZERO;
        double rSum = 0, fSum = 0, mSum = 0;
        List<Map<String, Object>> topClv = new ArrayList<>();
        Map<String, Long> segmentCounts = new LinkedHashMap<>();
        for (String s : List.of("NEW", "REGULAR", "FREQUENT", "VIP", "DORMANT")) segmentCounts.put(s, 0L);

        int[] visitBuckets = new int[6]; // 0, 1, 2-3, 4-6, 7-10, 10+
        for (Customer c : customers) {
            String seg = c.getSegment() == null ? "NEW" : c.getSegment().toUpperCase();
            segmentCounts.merge(seg, 1L, Long::sum);
            if (Boolean.TRUE.equals(c.getIsVip())) vip++;
            if ((c.getTotalVisits() == null ? 0 : c.getTotalVisits()) >= 2) repeat++;
            if ("DORMANT".equals(seg)) dormant++;
            if ((c.getTotalVisits() == null ? 0 : c.getTotalVisits()) <= 1
                    && c.getCreatedAt() != null && c.getCreatedAt().isAfter(LocalDateTime.now().minusDays(30))) newGuests++;
            if (c.getLastVisitAt() != null
                    && c.getLastVisitAt().isBefore(LocalDateTime.now().minusDays(60))
                    && c.getLastVisitAt().isAfter(LocalDateTime.now().minusDays(DORMANT_DAYS))) atRisk++;

            BigDecimal spend = Money.nz(c.getTotalSpend());
            totalSpend = totalSpend.add(spend);

            int visits = c.getTotalVisits() == null ? 0 : c.getTotalVisits();
            if (visits == 0) visitBuckets[0]++;
            else if (visits == 1) visitBuckets[1]++;
            else if (visits <= 3) visitBuckets[2]++;
            else if (visits <= 6) visitBuckets[3]++;
            else if (visits <= 10) visitBuckets[4]++;
            else visitBuckets[5]++;

            // Recency (0-1, higher = more recent), frequency (visits), monetary (spend).
            long daysSince = c.getLastVisitAt() == null
                    ? 365
                    : ChronoUnit.DAYS.between(c.getLastVisitAt(), LocalDateTime.now());
            double recency = Math.max(0, 1 - Math.min(daysSince, 365) / 365.0);
            rSum += recency;
            fSum += visits;
            mSum += spend.doubleValue();

            double clv = spend.doubleValue() * (1 + Math.min(visits, 20) * 0.05);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", c.getId());
            row.put("customerCode", c.getCustomerCode());
            row.put("fullName", c.getFullName());
            row.put("segment", seg);
            row.put("totalVisits", visits);
            row.put("totalSpend", Money.scale(spend));
            row.put("clv", BigDecimal.valueOf(clv).setScale(2, RoundingMode.HALF_UP));
            row.put("lastVisitAt", c.getLastVisitAt() != null ? c.getLastVisitAt().toString() : null);
            row.put("daysSinceVisit", c.getLastVisitAt() == null ? null : (int) daysSince);
            row.put("churnRisk", churnRisk(daysSince, visits));
            topClv.add(row);
        }
        topClv.sort((a, b) -> ((BigDecimal) b.get("clv")).compareTo((BigDecimal) a.get("clv")));

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("totalCustomers", total);
        resp.put("vip", vip);
        resp.put("repeat", repeat);
        resp.put("dormant", dormant);
        resp.put("atRisk", atRisk);
        resp.put("newGuests30d", newGuests);
        resp.put("totalSpend", Money.scale(totalSpend));
        resp.put("avgSpend", total == 0 ? BigDecimal.ZERO : Money.scale(totalSpend.divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)));
        resp.put("avgVisits", total == 0 ? 0 : Math.round((fSum / total) * 10.0) / 10.0);
        resp.put("avgRecency", total == 0 ? 0 : Math.round((rSum / total) * 100.0) / 100.0);
        resp.put("avgClv", total == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(mSum * (1 + Math.min(fSum / total, 20) * 0.05) / total).setScale(2, RoundingMode.HALF_UP));
        resp.put("segmentDistribution", segmentCounts);
        resp.put("visitDistribution", List.of(
                Map.of("label", "0", "count", visitBuckets[0]),
                Map.of("label", "1", "count", visitBuckets[1]),
                Map.of("label", "2-3", "count", visitBuckets[2]),
                Map.of("label", "4-6", "count", visitBuckets[3]),
                Map.of("label", "7-10", "count", visitBuckets[4]),
                Map.of("label", "10+", "count", visitBuckets[5])));
        resp.put("topCustomers", topClv.stream().limit(10).toList());
        return resp;
    }

    private String churnRisk(long daysSince, int visits) {
        if (visits == 0) return "NEW";
        if (daysSince >= DORMANT_DAYS) return "HIGH";
        if (daysSince >= 60) return "MEDIUM";
        return "LOW";
    }

    // =====================================================================
    // DUPLICATE DETECTION + MERGE
    // =====================================================================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> duplicateCandidates() {
        List<Customer> all = customerRepository.findAll();
        Map<String, List<Customer>> byMobileTail = new LinkedHashMap<>();
        Map<String, List<Customer>> byName = new LinkedHashMap<>();
        for (Customer c : all) {
            String mobile = c.getMobile() == null ? "" : c.getMobile().trim();
            if (mobile.length() >= 4) byMobileTail.computeIfAbsent(mobile.substring(mobile.length() - 4), k -> new ArrayList<>()).add(c);
            String name = c.getFullName() == null ? "" : c.getFullName().trim().toLowerCase();
            if (!name.isEmpty()) byName.computeIfAbsent(name, k -> new ArrayList<>()).add(c);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        Set<Long> seenPairs = new HashSet<>();
        for (List<Customer> group : byMobileTail.values()) if (group.size() > 1) addPairs(group, out, seenPairs, "SAME_MOBILE_TAIL");
        for (List<Customer> group : byName.values()) if (group.size() > 1) addPairs(group, out, seenPairs, "SAME_NAME");
        return out;
    }

    private void addPairs(List<Customer> group, List<Map<String, Object>> out, Set<Long> seen, String reason) {
        for (int i = 0; i < group.size(); i++) {
            for (int j = i + 1; j < group.size(); j++) {
                Customer a = group.get(i), b = group.get(j);
                long key = Math.min(a.getId(), b.getId()) * 1_000_000L + Math.max(a.getId(), b.getId());
                if (!seen.add(key)) continue;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("reason", reason);
                m.put("primary", brief(a));
                m.put("secondary", brief(b));
                out.add(m);
            }
        }
    }

    private Map<String, Object> brief(Customer c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("customerCode", c.getCustomerCode());
        m.put("fullName", c.getFullName());
        m.put("mobile", c.getMobile());
        m.put("email", c.getEmail());
        m.put("totalVisits", c.getTotalVisits());
        m.put("totalSpend", Money.nz(c.getTotalSpend()));
        return m;
    }

    /**
     * Merges {@code secondaryId} into {@code primaryId}: re-points orders, visits, feedback,
     * reservations, notes, loyalty points and campaign history, then removes the duplicate.
     */
    @Transactional
    public Customer merge(Long primaryId, Long secondaryId, AuthUser actor) {
        if (Objects.equals(primaryId, secondaryId)) {
            throw ApiException.badRequest("SAME_CUSTOMER", "Cannot merge a customer into itself");
        }
        Customer primary = customerRepository.findById(primaryId).orElseThrow(() ->
                ApiException.notFound("CUSTOMER_NOT_FOUND", "Primary customer not found"));
        Customer secondary = customerRepository.findById(secondaryId).orElseThrow(() ->
                ApiException.notFound("CUSTOMER_NOT_FOUND", "Duplicate customer not found"));

        // Sum the activity counters.
        int visits = (primary.getTotalVisits() == null ? 0 : primary.getTotalVisits())
                + (secondary.getTotalVisits() == null ? 0 : secondary.getTotalVisits());
        BigDecimal spend = Money.nz(primary.getTotalSpend()).add(Money.nz(secondary.getTotalSpend()));
        primary.setTotalVisits(visits);
        primary.setTotalSpend(Money.scale(spend));
        if (secondary.getLastVisitAt() != null
                && (primary.getLastVisitAt() == null || secondary.getLastVisitAt().isAfter(primary.getLastVisitAt()))) {
            primary.setLastVisitAt(secondary.getLastVisitAt());
        }
        if (primary.getDateOfBirth() == null) primary.setDateOfBirth(secondary.getDateOfBirth());
        if (primary.getAnniversaryDate() == null) primary.setAnniversaryDate(secondary.getAnniversaryDate());
        if (primary.getEmail() == null || primary.getEmail().isBlank()) primary.setEmail(secondary.getEmail());
        if (secondary.getNotes() != null && !secondary.getNotes().isBlank()) {
            String merged = (primary.getNotes() == null ? "" : primary.getNotes() + "\n") + secondary.getNotes();
            primary.setNotes(merged);
        }
        // Merge consent: any positive consent is kept.
        primary.setMarketingConsent(Boolean.TRUE.equals(primary.getMarketingConsent()) || Boolean.TRUE.equals(secondary.getMarketingConsent()));
        primary.setConsentWhatsapp(Boolean.TRUE.equals(primary.getConsentWhatsapp()) || Boolean.TRUE.equals(secondary.getConsentWhatsapp()));
        primary.setConsentEmail(Boolean.TRUE.equals(primary.getConsentEmail()) || Boolean.TRUE.equals(secondary.getConsentEmail()));
        primary.setConsentSms(Boolean.TRUE.equals(primary.getConsentSms()) || Boolean.TRUE.equals(secondary.getConsentSms()));
        primary.setIsVip(Boolean.TRUE.equals(primary.getIsVip()) || Boolean.TRUE.equals(secondary.getIsVip()));
        recalcSegment(primary);
        primary = customerRepository.save(primary);

        // Re-point child rows.
        for (Order o : orderRepository.findByCustomerIdOrderByPlacedAtDesc(secondaryId)) {
            o.setCustomerId(primaryId);
            orderRepository.save(o);
        }
        for (Reservation r : reservationRepository.findByCustomerIdOrderByStartTimeDesc(secondaryId)) {
            r.setCustomerId(primaryId);
            reservationRepository.save(r);
        }
        for (CustomerFeedback f : feedbackRepository.findByCustomerIdOrderByCreatedAtDesc(secondaryId)) {
            f.setCustomerId(primaryId);
            feedbackRepository.save(f);
        }
        for (CustomerNote n : noteRepository.findByCustomerIdOrderByCreatedAtDesc(secondaryId)) {
            n.setCustomerId(primaryId);
            noteRepository.save(n);
        }
        for (CustomerVisit v : visitRepository.findByCustomerIdOrderByVisitDateDesc(secondaryId)) {
            v.setCustomerId(primaryId);
            visitRepository.save(v);
        }
        // Loyalty: move points into the primary account, ledger entry for the transfer.
        loyaltyAccountRepository.findByCustomerId(secondaryId).ifPresent(sec -> {
            LoyaltyAccount pri = loyaltyAccountRepository.findByCustomerId(primaryId).orElseGet(() -> {
                LoyaltyAccount a = new LoyaltyAccount();
                a.setCustomerId(primaryId);
                a.setPointsBalance(0);
                a.setLifetimePoints(0);
                a.setTier("BRONZE");
                a.setMembershipPlan("B9 REWARDS");
                a.setIsActive(true);
                return loyaltyAccountRepository.save(a);
            });
            int transfer = sec.getPointsBalance() == null ? 0 : sec.getPointsBalance();
            int life = (sec.getLifetimePoints() == null ? 0 : sec.getLifetimePoints())
                    + (pri.getLifetimePoints() == null ? 0 : pri.getLifetimePoints());
            pri.setPointsBalance((pri.getPointsBalance() == null ? 0 : pri.getPointsBalance()) + transfer);
            pri.setLifetimePoints(life);
            pri.setTier(tierFor(life));
            loyaltyAccountRepository.save(pri);
            LoyaltyTransaction tx = new LoyaltyTransaction();
            tx.setLoyaltyAccountId(pri.getId());
            tx.setTransactionType("TRANSFER");
            tx.setPoints(transfer);
            tx.setBalanceAfter(pri.getPointsBalance());
            tx.setReferenceType("MERGE");
            tx.setReferenceId(secondaryId);
            tx.setDescription("Points transferred from merged customer " + secondary.getCustomerCode());
            tx.setCreatedBy(actor != null ? actor.getId() : null);
            loyaltyTransactionRepository.save(tx);
            loyaltyAccountRepository.delete(sec);
        });
        auditService.log("CUSTOMER_MERGE", "CUSTOMER", String.valueOf(primaryId),
                secondary.getCustomerCode() + " (" + secondary.getFullName() + ")",
                "Merged into " + primary.getCustomerCode());
        customerRepository.delete(secondary);
        return primary;
    }

    private String tierFor(int lifetimePoints) {
        if (lifetimePoints >= 5000) return "PLATINUM";
        if (lifetimePoints >= 2000) return "GOLD";
        if (lifetimePoints >= 500) return "SILVER";
        return "BRONZE";
    }

    // Used by CampaignService to check suppressions.
    public boolean isSuppressed(Long customerId) {
        Customer c = customerRepository.findById(customerId).orElse(null);
        return c == null;
    }

    public boolean crmAutomationEnabled() {
        return settings.getBool("crm.automation_enabled", true);
    }

    public int dormantDays() {
        return settings.getInt("crm.winback_dormant_days", 60);
    }
}
