package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.service.Money;
import com.b9lounge.service.ReservationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class ReservationController {

    private final ReservationService reservationService;
    private final ReservationRepository reservationRepository;
    private final ReservationDepositRepository depositRepository;
    private final WaitlistRepository waitlistRepository;
    private final RestaurantTableRepository tableRepository;

    public ReservationController(ReservationService reservationService, ReservationRepository reservationRepository,
                                 ReservationDepositRepository depositRepository, WaitlistRepository waitlistRepository,
                                 RestaurantTableRepository tableRepository) {
        this.reservationService = reservationService;
        this.reservationRepository = reservationRepository;
        this.depositRepository = depositRepository;
        this.waitlistRepository = waitlistRepository;
        this.tableRepository = tableRepository;
    }

    public record ReservationBody(Long customerId, @NotBlank String customerName, @NotBlank String mobile,
                                  String email, @NotNull LocalDate reservationDate, @NotNull LocalDateTime startTime,
                                  @Min(1) @Max(100) Integer guestCount, Long sectionId, Long tableId,
                                  String occasion, String specialRequests, String bookingNotes, String source) {
    }

    @PostMapping("/reservations")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_CREATE')")
    public ApiResponse<Map<String, Object>> createReservation(@Valid @RequestBody ReservationBody body) {
        ReservationService.CreateReservationRequest req = new ReservationService.CreateReservationRequest(
                body.customerId(), body.customerName(), body.mobile(), body.email(), body.reservationDate(),
                body.startTime(), body.guestCount(), body.sectionId(), body.tableId(), body.occasion(),
                body.specialRequests(), body.bookingNotes(), body.source() != null ? body.source() : "STAFF");
        Reservation r = reservationService.create(req, CurrentUser.get());
        return ApiResponse.ok("Reservation created", reservationView(r));
    }

    @GetMapping("/reservations")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_VIEW')")
    public ApiResponse<Map<String, Object>> listReservations(@RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size,
                                                             @RequestParam(required = false) String status,
                                                             @RequestParam(required = false) String date,
                                                             @RequestParam(required = false) String from,
                                                             @RequestParam(required = false) String to,
                                                             @RequestParam(required = false) String q) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.ASC, "startTime"));
        Specification<Reservation> spec = (root, query, cb) -> cb.conjunction();
        if (status != null && !status.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status.toUpperCase()));
        }
        if (date != null && !date.isBlank()) {
            LocalDate d = LocalDate.parse(date);
            spec = spec.and((root, query, cb) -> cb.equal(root.get("reservationDate"), d));
        }
        if (from != null && !from.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("reservationDate"), LocalDate.parse(from)));
        }
        if (to != null && !to.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("reservationDate"), LocalDate.parse(to)));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("customerName")), like),
                    cb.like(root.get("mobile"), like),
                    cb.like(cb.lower(root.get("referenceNumber")), like)));
        }
        Page<Reservation> result = reservationRepository.findAll(spec, pageable);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("content", result.getContent().stream().map(this::reservationView).toList());
        resp.put("page", result.getNumber());
        resp.put("size", result.getSize());
        resp.put("totalElements", result.getTotalElements());
        resp.put("totalPages", result.getTotalPages());
        return ApiResponse.ok(resp);
    }

    @GetMapping("/reservations/{id}")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_VIEW')")
    public ApiResponse<Map<String, Object>> getReservation(@PathVariable Long id) {
        Reservation r = reservationService.require(id);
        Map<String, Object> view = reservationView(r);
        view.put("deposits", depositRepository.findByReservationId(id));
        return ApiResponse.ok(view);
    }

    @PutMapping("/reservations/{id}")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_MANAGE')")
    public ApiResponse<Map<String, Object>> updateReservation(@PathVariable Long id, @RequestBody ReservationBody body) {
        ReservationService.CreateReservationRequest req = new ReservationService.CreateReservationRequest(
                body.customerId(), body.customerName(), body.mobile(), body.email(), body.reservationDate(),
                body.startTime(), body.guestCount(), body.sectionId(), body.tableId(), body.occasion(),
                body.specialRequests(), body.bookingNotes(), body.source());
        return ApiResponse.ok("Reservation updated", reservationView(reservationService.updateDetails(id, req)));
    }

    @PostMapping("/reservations/{id}/assign-table")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_MANAGE')")
    public ApiResponse<Map<String, Object>> assignTable(@PathVariable Long id, @RequestParam Long tableId) {
        return ApiResponse.ok("Table assigned", reservationView(reservationService.assignTable(id, tableId, CurrentUser.get())));
    }

    @PostMapping("/reservations/{id}/status")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_MANAGE')")
    public ApiResponse<Map<String, Object>> changeStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ApiResponse.ok("Reservation status updated",
                reservationView(reservationService.changeStatus(id, body.get("status"), body.get("reason"), CurrentUser.get())));
    }

    public record DepositBody(@NotNull @DecimalMin("0.01") BigDecimal amount, String paymentMode) {
    }

    @PostMapping("/reservations/{id}/deposit")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_MANAGE')")
    public ApiResponse<ReservationDeposit> recordDeposit(@PathVariable Long id, @Valid @RequestBody DepositBody body) {
        return ApiResponse.ok("Deposit recorded",
                reservationService.recordDeposit(id, body.amount(), body.paymentMode(), CurrentUser.get()));
    }

    /** Calendar month view: reservations grouped by date + available tables for slot queries. */
    @GetMapping("/reservations/calendar")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_VIEW')")
    public ApiResponse<Map<String, Object>> calendar(@RequestParam String month) {
        java.time.YearMonth ym = java.time.YearMonth.parse(month); // yyyy-MM
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();
        List<Reservation> list = reservationRepository.findByReservationDateBetweenOrderByStartTimeAsc(from, to);
        Map<String, List<Map<String, Object>>> byDate = new TreeMap<>();
        for (Reservation r : list) {
            byDate.computeIfAbsent(r.getReservationDate().toString(), k -> new ArrayList<>()).add(reservationView(r));
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("month", month);
        resp.put("days", byDate);
        resp.put("total", list.size());
        return ApiResponse.ok(resp);
    }

    @GetMapping("/reservations/availability")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_VIEW') or hasAuthority('PERM_RESERVATION_CREATE')")
    public ApiResponse<List<Map<String, Object>>> availability(@RequestParam String start, @RequestParam(required = false) Integer guests) {
        LocalDateTime startTime = LocalDateTime.parse(start);
        int slot = 90;
        LocalDateTime end = startTime.plusMinutes(slot + 15);
        int party = guests == null ? 1 : guests;
        List<RestaurantTable> tables = tableRepository.findPrimaryActiveTables();
        List<Map<String, Object>> out = new ArrayList<>();
        for (RestaurantTable t : tables) {
            if (t.getCapacity() != null && t.getCapacity() < party) continue;
            boolean conflict = !reservationRepository
                    .findByTableIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatusIn(t.getId(), end, startTime, ReservationService.BLOCKING_STATUSES)
                    .isEmpty();
            if (!conflict) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("tableId", t.getId());
                m.put("tableNumber", t.getTableNumber());
                m.put("name", t.getName());
                m.put("capacity", t.getCapacity());
                m.put("sectionId", t.getSectionId());
                m.put("floorId", t.getFloorId());
                out.add(m);
            }
        }
        return ApiResponse.ok(out);
    }

    // ---- Waitlist ----
    public record WaitlistBody(@NotBlank String customerName, @NotBlank String mobile, @Min(1) @Max(50) Integer partySize,
                               Long preferredSectionId, String notes) {
    }

    @PostMapping("/waitlist")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_CREATE')")
    public ApiResponse<Waitlist> addWaitlist(@Valid @RequestBody WaitlistBody body) {
        return ApiResponse.ok("Added to waitlist", reservationService.addToWaitlist(body.customerName(), body.mobile(),
                body.partySize() != null ? body.partySize() : 2, body.preferredSectionId(), body.notes()));
    }

    @GetMapping("/waitlist")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_VIEW')")
    public ApiResponse<List<Waitlist>> listWaitlist(@RequestParam(defaultValue = "WAITING") String status) {
        return ApiResponse.ok(waitlistRepository.findByStatusOrderByQueuedAtAsc(status.toUpperCase()));
    }

    @PostMapping("/waitlist/{id}/seat")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_MANAGE')")
    public ApiResponse<Waitlist> seatWaitlist(@PathVariable Long id, @RequestParam(required = false) Long tableId) {
        return ApiResponse.ok("Guest seated", reservationService.seatWaitlist(id, tableId, CurrentUser.get()));
    }

    @PostMapping("/waitlist/{id}/status")
    @PreAuthorize("hasAuthority('PERM_RESERVATION_MANAGE')")
    public ApiResponse<Waitlist> updateWaitlist(@PathVariable Long id, @RequestParam String status) {
        return ApiResponse.ok("Waitlist updated", reservationService.updateWaitlistStatus(id, status));
    }

    private Map<String, Object> reservationView(Reservation r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("referenceNumber", r.getReferenceNumber());
        m.put("customerId", r.getCustomerId());
        m.put("customerName", r.getCustomerName());
        m.put("mobile", r.getMobile());
        m.put("email", r.getEmail());
        m.put("reservationDate", r.getReservationDate().toString());
        m.put("startTime", r.getStartTime().toString());
        m.put("endTime", r.getEndTime().toString());
        m.put("guestCount", r.getGuestCount());
        m.put("sectionId", r.getSectionId());
        m.put("tableId", r.getTableId());
        m.put("tableNumber", r.getTableId() != null ? tableRepository.findById(r.getTableId()).map(RestaurantTable::getTableNumber).orElse(null) : null);
        m.put("occasion", r.getOccasion());
        m.put("specialRequests", r.getSpecialRequests());
        m.put("bookingNotes", r.getBookingNotes());
        m.put("status", r.getStatus());
        m.put("source", r.getSource());
        m.put("depositRequired", r.getDepositRequired());
        m.put("depositAmount", r.getDepositAmount());
        m.put("depositPaid", r.getDepositPaid());
        m.put("depositStatus", r.getDepositStatus());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
        return m;
    }
}
