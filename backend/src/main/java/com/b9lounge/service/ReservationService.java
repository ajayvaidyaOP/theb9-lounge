package com.b9lounge.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * Reservation engine with strict double-booking prevention.
 *
 * Two reservations for the same table conflict when:
 *   existing.startTime < new.endTime  AND  existing.endTime > new.startTime
 *   AND existing.status IN (PENDING, CONFIRMED, SEATED)
 * Overlap checks run inside a transaction; the table row could be additionally locked with
 * SELECT ... FOR UPDATE for high concurrency (see lockTableForUpdate).
 */
@Service
public class ReservationService {

    public static final List<String> BLOCKING_STATUSES = List.of("PENDING", "CONFIRMED", "SEATED");

    private final ReservationRepository reservationRepository;
    private final ReservationDepositRepository depositRepository;
    private final RestaurantTableRepository tableRepository;
    private final CustomerRepository customerRepository;
    private final SectionRepository sectionRepository;
    private final SequenceService sequenceService;
    private final SettingsService settings;
    private final NotificationService notificationService;
    private final WaitlistRepository waitlistRepository;

    public ReservationService(ReservationRepository reservationRepository, ReservationDepositRepository depositRepository,
                              RestaurantTableRepository tableRepository, CustomerRepository customerRepository,
                              SectionRepository sectionRepository, SequenceService sequenceService,
                              SettingsService settings, NotificationService notificationService,
                              WaitlistRepository waitlistRepository) {
        this.reservationRepository = reservationRepository;
        this.depositRepository = depositRepository;
        this.tableRepository = tableRepository;
        this.customerRepository = customerRepository;
        this.sectionRepository = sectionRepository;
        this.sequenceService = sequenceService;
        this.settings = settings;
        this.notificationService = notificationService;
        this.waitlistRepository = waitlistRepository;
    }

    public record CreateReservationRequest(
            Long customerId, String customerName, String mobile, String email,
            LocalDate reservationDate, LocalDateTime startTime, Integer guestCount,
            Long sectionId, Long tableId, String occasion, String specialRequests,
            String bookingNotes, String source) {
    }

    @Transactional
    public Reservation create(CreateReservationRequest req, AuthUser actor) {
        if (req.customerName() == null || req.customerName().isBlank()) {
            throw ApiException.badRequest("NAME_REQUIRED", "Customer name is required.");
        }
        if (req.mobile() == null || req.mobile().trim().length() < 10) {
            throw ApiException.badRequest("MOBILE_REQUIRED", "A valid 10-digit mobile number is required.");
        }
        LocalDate date = req.reservationDate() != null ? req.reservationDate() : LocalDate.now();
        if (date.isBefore(LocalDate.now())) {
            throw ApiException.badRequest("DATE_IN_PAST", "Reservation date cannot be in the past.");
        }
        if (date.isAfter(LocalDate.now().plusDays(settings.maxAdvanceDays()))) {
            throw ApiException.badRequest("DATE_TOO_FAR", "Reservations can only be made up to " + settings.maxAdvanceDays() + " days in advance.");
        }
        LocalDateTime start = req.startTime();
        if (start == null) {
            throw ApiException.badRequest("START_REQUIRED", "Reservation start time is required.");
        }
        int slotMinutes = settings.slotDurationMinutes();
        int turnaround = settings.tableTurnaroundMinutes();
        LocalDateTime end = start.plusMinutes(slotMinutes + turnaround);
        int guests = req.guestCount() == null || req.guestCount() < 1 ? 2 : req.guestCount();

        RestaurantTable table = null;
        if (req.tableId() != null) {
            table = tableRepository.findById(req.tableId())
                    .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Selected table not found"));
            if (!Boolean.TRUE.equals(table.getIsActive())) {
                throw ApiException.badRequest("TABLE_INACTIVE", "Selected table is not active.");
            }
            if (table.getCapacity() != null && guests > table.getCapacity()) {
                throw ApiException.badRequest("CAPACITY_EXCEEDED", "Table " + table.getTableNumber() + " seats only " + table.getCapacity() + " guests.");
            }
            ensureNoConflict(table.getId(), start, end, null);
        } else if (req.sectionId() != null) {
            // Auto-assign the most suitable free table in the section.
            table = findFreeTable(req.sectionId(), guests, start, end);
        }

        Reservation r = new Reservation();
        r.setReferenceNumber(sequenceService.reservationReference());
        r.setCustomerName(req.customerName().trim());
        r.setMobile(req.mobile().trim());
        r.setEmail(req.email());
        r.setReservationDate(date);
        r.setStartTime(start);
        r.setEndTime(end);
        r.setSlotLabel(start.toLocalTime().toString());
        r.setGuestCount(guests);
        r.setSectionId(req.sectionId() != null ? req.sectionId() : (table != null ? table.getSectionId() : null));
        r.setTableId(table != null ? table.getId() : null);
        r.setOccasion(req.occasion());
        r.setSpecialRequests(req.specialRequests());
        r.setBookingNotes(req.bookingNotes());
        r.setStatus(table != null ? "CONFIRMED" : "PENDING");
        r.setSource(req.source() != null ? req.source().toUpperCase() : "STAFF");
        r.setCreatedBy(actor != null ? actor.getId() : null);
        if (table != null) r.setConfirmedBy(actor != null ? actor.getId() : null);

        // Deposits
        if (settings.depositEnabled() && req.source() != null && req.source().equalsIgnoreCase("ONLINE")) {
            r.setDepositRequired(true);
            r.setDepositAmount(settings.depositAmount());
            r.setDepositStatus("PENDING");
        } else {
            r.setDepositRequired(false);
            r.setDepositStatus("NOT_REQUIRED");
            r.setDepositAmount(BigDecimal.ZERO);
        }
        r.setDepositPaid(BigDecimal.ZERO);
        r = reservationRepository.save(r);

        // Link/create customer record by mobile
        Customer customer = req.customerId() != null ? customerRepository.findById(req.customerId()).orElse(null)
                : customerRepository.findByMobile(r.getMobile()).orElse(null);
        if (customer == null) {
            customer = new Customer();
            customer.setCustomerCode(sequenceService.customerCode());
            customer.setFullName(r.getCustomerName());
            customer.setMobile(r.getMobile());
            customer.setEmail(r.getEmail());
            customer.setSegment("NEW");
            customer.setIsVip(false);
            customer.setMarketingConsent(false);
            customer.setConsentWhatsapp(false);
            customer.setConsentEmail(false);
            customer.setConsentSms(false);
            customer.setTotalVisits(0);
            customer.setTotalSpend(BigDecimal.ZERO);
            customer = customerRepository.save(customer);
        }
        r.setCustomerId(customer.getId());
        reservationRepository.save(r);

        notificationService.notify("RESERVATION_CREATED", "New reservation",
                r.getCustomerName() + " · " + guests + " guests · " + start.toLocalDate() + " " + start.toLocalTime().toString().substring(0, 5),
                "INFO", "RECEPTIONIST", null, "RESERVATION", r.getId());
        return r;
    }

    public void ensureNoConflict(Long tableId, LocalDateTime start, LocalDateTime end, Long excludeReservationId) {
        List<Reservation> conflicts = reservationRepository
                .findByTableIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatusIn(tableId, end, start, BLOCKING_STATUSES);
        for (Reservation c : conflicts) {
            if (excludeReservationId != null && c.getId().equals(excludeReservationId)) continue;
            throw ApiException.conflict("RESERVATION_CONFLICT",
                    "This table is already reserved from " + c.getStartTime().toLocalTime() + " to " + c.getEndTime().toLocalTime()
                            + " (" + c.getReferenceNumber() + "). Please choose another time or table.");
        }
    }

    private RestaurantTable findFreeTable(Long sectionId, int guests, LocalDateTime start, LocalDateTime end) {
        List<RestaurantTable> candidates = tableRepository.findBySectionIdAndIsActiveTrueOrderByTableNumberAsc(sectionId).stream()
                .filter(t -> t.getMergedIntoTableId() == null && (t.getCapacity() == null || t.getCapacity() >= guests))
                .sorted(Comparator.comparingInt(t -> t.getCapacity() == null ? 99 : t.getCapacity()))
                .toList();
        for (RestaurantTable t : candidates) {
            boolean conflict = !reservationRepository
                    .findByTableIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatusIn(t.getId(), end, start, BLOCKING_STATUSES).isEmpty();
            if (!conflict) return t;
        }
        return null; // leave unassigned → PENDING for manual assignment
    }

    @Transactional
    public Reservation assignTable(Long reservationId, Long tableId, AuthUser actor) {
        Reservation r = require(reservationId);
        if (!BLOCKING_STATUSES.contains(r.getStatus())) {
            throw ApiException.badRequest("RESERVATION_NOT_ACTIVE", "Only active reservations can be assigned a table.");
        }
        RestaurantTable t = tableRepository.findById(tableId)
                .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Table not found"));
        if (t.getCapacity() != null && r.getGuestCount() > t.getCapacity()) {
            throw ApiException.badRequest("CAPACITY_EXCEEDED", "Table seats only " + t.getCapacity() + " guests.");
        }
        ensureNoConflict(tableId, r.getStartTime(), r.getEndTime(), reservationId);
        r.setTableId(tableId);
        r.setSectionId(t.getSectionId());
        r.setStatus("CONFIRMED");
        r.setConfirmedBy(actor != null ? actor.getId() : null);
        return reservationRepository.save(r);
    }

    @Transactional
    public Reservation changeStatus(Long reservationId, String status, String reason, AuthUser actor) {
        Reservation r = require(reservationId);
        String s = status == null ? "" : status.trim().toUpperCase();
        switch (s) {
            case "CONFIRMED" -> { r.setStatus("CONFIRMED"); r.setConfirmedBy(actor != null ? actor.getId() : null); }
            case "CHECKED_IN" -> { r.setStatus("CHECKED_IN"); r.setCheckedInAt(LocalDateTime.now()); }
            case "SEATED" -> { r.setStatus("SEATED"); r.setSeatedAt(LocalDateTime.now()); if (r.getCheckedInAt() == null) r.setCheckedInAt(LocalDateTime.now()); }
            case "COMPLETED" -> { r.setStatus("COMPLETED"); r.setCompletedAt(LocalDateTime.now()); }
            case "NO_SHOW" -> { r.setStatus("NO_SHOW"); r.setNoShowMarkedAt(LocalDateTime.now()); }
            case "CANCELLED" -> {
                if (reason == null || reason.isBlank()) throw ApiException.badRequest("REASON_REQUIRED", "A cancellation reason is required.");
                r.setStatus("CANCELLED"); r.setCancelledAt(LocalDateTime.now()); r.setCancellationReason(reason);
                r.setCancelledBy(actor != null ? actor.getId() : null);
            }
            default -> throw ApiException.badRequest("INVALID_STATUS", "Unsupported reservation status: " + status);
        }
        return reservationRepository.save(r);
    }

    @Transactional
    public Reservation updateDetails(Long reservationId, CreateReservationRequest req) {
        Reservation r = require(reservationId);
        if (req.startTime() != null) {
            LocalDateTime end = req.startTime().plusMinutes(settings.slotDurationMinutes() + settings.tableTurnaroundMinutes());
            if (r.getTableId() != null) ensureNoConflict(r.getTableId(), req.startTime(), end, reservationId);
            r.setStartTime(req.startTime());
            r.setEndTime(end);
            r.setReservationDate(req.reservationDate() != null ? req.reservationDate() : req.startTime().toLocalDate());
        }
        if (req.guestCount() != null) r.setGuestCount(req.guestCount());
        if (req.occasion() != null) r.setOccasion(req.occasion());
        if (req.specialRequests() != null) r.setSpecialRequests(req.specialRequests());
        if (req.email() != null) r.setEmail(req.email());
        return reservationRepository.save(r);
    }

    @Transactional
    public ReservationDeposit recordDeposit(Long reservationId, BigDecimal amount, String paymentMode, AuthUser actor) {
        Reservation r = require(reservationId);
        if (!Boolean.TRUE.equals(r.getDepositRequired())) {
            throw ApiException.badRequest("DEPOSIT_NOT_REQUIRED", "This reservation does not require a deposit.");
        }
        BigDecimal amt = Money.scale(amount);
        if (amt.signum() <= 0) throw ApiException.badRequest("INVALID_AMOUNT", "Deposit amount must be positive.");
        BigDecimal remaining = Money.scale(Money.nz(r.getDepositAmount()).subtract(Money.nz(r.getDepositPaid())));
        if (amt.compareTo(remaining) > 0) {
            throw ApiException.badRequest("DEPOSIT_EXCEEDS", "Deposit amount exceeds the pending deposit of ₹" + remaining);
        }
        ReservationDeposit dep = new ReservationDeposit();
        dep.setReservationId(reservationId);
        dep.setAmount(amt);
        dep.setPaymentMode(paymentMode == null ? "CASH" : paymentMode.toUpperCase());
        dep.setReferenceNumber("B9/DEP/" + System.currentTimeMillis());
        dep.setStatus("PAID");
        dep.setCollectedBy(actor != null ? actor.getId() : null);
        dep = depositRepository.save(dep);
        r.setDepositPaid(Money.scale(Money.nz(r.getDepositPaid()).add(amt)));
        r.setDepositStatus(r.getDepositPaid().compareTo(Money.nz(r.getDepositAmount())) >= 0 ? "PAID" : "PARTIAL");
        reservationRepository.save(r);
        return dep;
    }

    public Reservation require(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("RESERVATION_NOT_FOUND", "Reservation not found"));
    }

    // ---- Waitlist ----
    @Transactional
    public Waitlist addToWaitlist(String name, String mobile, int partySize, Long preferredSectionId, String notes) {
        if (name == null || name.isBlank()) throw ApiException.badRequest("NAME_REQUIRED", "Customer name is required.");
        if (mobile == null || mobile.trim().length() < 10) throw ApiException.badRequest("MOBILE_REQUIRED", "A valid mobile number is required.");
        long waiting = waitlistRepository.findByStatusOrderByQueuedAtAsc("WAITING").size();
        Waitlist w = new Waitlist();
        w.setCustomerName(name.trim());
        w.setMobile(mobile.trim());
        w.setPartySize(Math.max(1, partySize));
        w.setQueuedAt(LocalDateTime.now());
        w.setEstimatedWaitMinutes((int) (15 + waiting * 8));
        w.setStatus("WAITING");
        w.setPreferredSectionId(preferredSectionId);
        w.setNotes(notes);
        return waitlistRepository.save(w);
    }

    @Transactional
    public Waitlist seatWaitlist(Long waitlistId, Long tableId, AuthUser actor) {
        Waitlist w = waitlistRepository.findById(waitlistId)
                .orElseThrow(() -> ApiException.notFound("WAITLIST_NOT_FOUND", "Waitlist entry not found"));
        if (!"WAITING".equals(w.getStatus())) {
            throw ApiException.badRequest("ALREADY_PROCESSED", "This waitlist entry has already been processed.");
        }
        if (tableId != null) {
            RestaurantTable t = tableRepository.findById(tableId)
                    .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Table not found"));
            if (t.getCapacity() != null && w.getPartySize() > t.getCapacity()) {
                throw ApiException.badRequest("CAPACITY_EXCEEDED", "Table seats only " + t.getCapacity() + " guests.");
            }
            w.setSeatedTableId(tableId);
        }
        w.setStatus("SEATED");
        return waitlistRepository.save(w);
    }

    @Transactional
    public Waitlist updateWaitlistStatus(Long id, String status) {
        Waitlist w = waitlistRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("WAITLIST_NOT_FOUND", "Waitlist entry not found"));
        String s = status == null ? "" : status.trim().toUpperCase();
        if (!Set.of("WAITING", "SEATED", "CANCELLED", "NO_SHOW").contains(s)) {
            throw ApiException.badRequest("INVALID_STATUS", "Unsupported waitlist status");
        }
        w.setStatus(s);
        return waitlistRepository.save(w);
    }
}
