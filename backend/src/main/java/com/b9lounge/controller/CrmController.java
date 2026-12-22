package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.PageResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.AuthUser;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.service.AutomationService;
import com.b9lounge.service.CampaignService;
import com.b9lounge.service.CrmService;
import com.b9lounge.service.NotificationService;
import com.b9lounge.service.SequenceService;
import com.b9lounge.service.SettingsService;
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
public class CrmController {

    private final CustomerRepository customerRepository;
    private final CustomerVisitRepository visitRepository;
    private final CustomerNoteRepository noteRepository;
    private final LoyaltyAccountRepository loyaltyAccountRepository;
    private final LoyaltyTransactionRepository loyaltyTransactionRepository;
    private final CustomerFeedbackRepository feedbackRepository;
    private final OrderRepository orderRepository;
    private final SequenceService sequenceService;
    private final SettingsService settings;
    private final NotificationService notificationService;
    private final CrmService crmService;
    private final CampaignService campaignService;
    private final AutomationService automationService;
    private final RestaurantTableRepository tableRepository;

    public CrmController(CustomerRepository customerRepository, CustomerVisitRepository visitRepository,
                         CustomerNoteRepository noteRepository,
                         LoyaltyAccountRepository loyaltyAccountRepository, LoyaltyTransactionRepository loyaltyTransactionRepository,
                         CustomerFeedbackRepository feedbackRepository, OrderRepository orderRepository,
                         SequenceService sequenceService, SettingsService settings, NotificationService notificationService,
                         CrmService crmService, CampaignService campaignService, AutomationService automationService,
                         RestaurantTableRepository tableRepository) {
        this.customerRepository = customerRepository;
        this.visitRepository = visitRepository;
        this.noteRepository = noteRepository;
        this.loyaltyAccountRepository = loyaltyAccountRepository;
        this.loyaltyTransactionRepository = loyaltyTransactionRepository;
        this.feedbackRepository = feedbackRepository;
        this.orderRepository = orderRepository;
        this.sequenceService = sequenceService;
        this.settings = settings;
        this.notificationService = notificationService;
        this.crmService = crmService;
        this.campaignService = campaignService;
        this.automationService = automationService;
        this.tableRepository = tableRepository;
    }

    // =====================================================================
    // CUSTOMERS
    // =====================================================================
    @GetMapping("/customers")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<PageResponse<Customer>> listCustomers(@RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size,
                                                             @RequestParam(required = false) String q,
                                                             @RequestParam(required = false) String segment) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Specification<Customer> spec = (root, query, cb) -> cb.conjunction();
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("fullName")), like),
                    cb.like(root.get("mobile"), like),
                    cb.like(cb.lower(cb.coalesce(root.get("email"), "")), like),
                    cb.like(cb.lower(root.get("customerCode")), like)));
        }
        if (segment != null && !segment.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("segment"), segment.toUpperCase()));
        }
        return ApiResponse.ok(PageResponse.from(customerRepository.findAll(spec, pageable), c -> c));
    }

    @GetMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<Map<String, Object>> getCustomer(@PathVariable Long id) {
        Customer c = customerRepository.findById(id).orElseThrow(() -> ApiException.notFound("CUSTOMER_NOT_FOUND", "Customer not found"));
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("customer", c);
        resp.put("loyalty", loyaltyAccountRepository.findByCustomerId(id).orElse(null));
        resp.put("visits", visitRepository.findByCustomerIdOrderByVisitDateDesc(id));
        resp.put("notes", noteRepository.findByCustomerIdOrderByCreatedAtDesc(id));
        resp.put("loyaltyTransactions", loyaltyAccountRepository.findByCustomerId(id)
                .map(a -> loyaltyTransactionRepository.findByLoyaltyAccountIdOrderByCreatedAtDesc(a.getId()))
                .orElse(List.of()));
        resp.put("recentOrders", orderRepository.findTop20ByCustomerIdOrderByPlacedAtDesc(id).stream().map(o -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", o.getId());
            m.put("orderNumber", o.getOrderNumber() == null ? "" : o.getOrderNumber());
            m.put("status", o.getStatus() == null ? "" : o.getStatus());
            m.put("totalAmount", o.getTotalAmount() == null ? BigDecimal.ZERO : o.getTotalAmount());
            m.put("placedAt", o.getPlacedAt() != null ? o.getPlacedAt().toString() : "");
            return m;
        }).toList());
        resp.put("timeline", crmService.timeline(id));
        return ApiResponse.ok(resp);
    }

    public record CustomerBody(@NotBlank @Size(max = 150) String fullName, @NotBlank @Pattern(regexp = "\\d{10,15}", message = "Enter a valid mobile number") String mobile,
                               @Email String email, String gender, String dateOfBirth, String anniversaryDate,
                               Boolean marketingConsent, Boolean consentWhatsapp, Boolean consentEmail, Boolean consentSms,
                               String notes, String segment, Boolean isVip) {
    }

    private static final Set<String> CUSTOMER_SEGMENTS = Set.of("NEW", "REGULAR", "FREQUENT", "VIP", "DORMANT");

    private void validateCustomerBody(CustomerBody body) {
        if (body.fullName() == null || body.fullName().isBlank()) {
            throw ApiException.badRequest("NAME_REQUIRED", "Customer name is required");
        }
        if (body.mobile() == null || !body.mobile().trim().matches("\\d{10,15}")) {
            throw ApiException.badRequest("INVALID_MOBILE", "Enter a valid mobile number (10-15 digits)");
        }
        if (body.email() != null && !body.email().isBlank() && !body.email().trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")) {
            throw ApiException.badRequest("INVALID_EMAIL", "Enter a valid email address");
        }
        if (body.segment() != null && !body.segment().isBlank()
                && !CUSTOMER_SEGMENTS.contains(body.segment().trim().toUpperCase())) {
            throw ApiException.badRequest("INVALID_SEGMENT", "Segment must be NEW, REGULAR, FREQUENT, VIP or DORMANT");
        }
        // Date of birth must be in the past and not absurdly old; anniversary can be past or upcoming.
        if (body.dateOfBirth() != null && !body.dateOfBirth().isBlank()) {
            LocalDate dob = parseDateOrThrow(body.dateOfBirth(), "Date of birth");
            if (dob.isAfter(LocalDate.now())) {
                throw ApiException.badRequest("INVALID_DOB", "Date of birth cannot be in the future");
            }
            if (dob.isBefore(LocalDate.now().minusYears(120))) {
                throw ApiException.badRequest("INVALID_DOB", "Date of birth looks too far in the past");
            }
        }
        if (body.anniversaryDate() != null && !body.anniversaryDate().isBlank()) {
            LocalDate anniv = parseDateOrThrow(body.anniversaryDate(), "Anniversary date");
            if (anniv.isBefore(LocalDate.now().minusYears(120))) {
                throw ApiException.badRequest("INVALID_ANNIVERSARY", "Anniversary date looks too far in the past");
            }
        }
    }

    @PostMapping("/customers")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_MANAGE')")
    public ApiResponse<Customer> createCustomer(@Valid @RequestBody CustomerBody body) {
        validateCustomerBody(body);
        if (customerRepository.existsByMobile(body.mobile().trim())) {
            throw ApiException.conflict("MOBILE_EXISTS", "A customer with this mobile number already exists");
        }
        Customer c = new Customer();
        c.setCustomerCode(sequenceService.customerCode());
        c.setIsVip(false);
        c.setMarketingConsent(false);
        c.setConsentWhatsapp(false);
        c.setConsentEmail(false);
        c.setConsentSms(false);
        applyCustomer(c, body);
        c.setTotalVisits(0);
        c.setTotalSpend(BigDecimal.ZERO);
        c.setSegment(body.segment() != null && !body.segment().isBlank() ? body.segment().trim().toUpperCase() : "NEW");
        if (body.isVip() != null) c.setIsVip(body.isVip());
        if (Boolean.TRUE.equals(c.getIsVip())) c.setSegment("VIP");
        c = customerRepository.save(c);
        LoyaltyAccount account = new LoyaltyAccount();
        account.setCustomerId(c.getId());
        account.setPointsBalance(0);
        account.setLifetimePoints(0);
        account.setTier("BRONZE");
        account.setMembershipPlan("B9 REWARDS");
        account.setIsActive(true);
        loyaltyAccountRepository.save(account);
        return ApiResponse.ok("Customer created", c);
    }

    @PutMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_MANAGE')")
    public ApiResponse<Customer> updateCustomer(@PathVariable Long id, @RequestBody CustomerBody body) {
        Customer c = customerRepository.findById(id).orElseThrow(() -> ApiException.notFound("CUSTOMER_NOT_FOUND", "Customer not found"));
        validateCustomerBody(body);
        if (body.mobile() != null && !body.mobile().trim().equals(c.getMobile())) {
            if (customerRepository.existsByMobile(body.mobile().trim())) {
                throw ApiException.conflict("MOBILE_EXISTS", "Another customer already uses this mobile number");
            }
        }
        applyCustomer(c, body);
        if (body.segment() != null && !body.segment().isBlank()) c.setSegment(body.segment().trim().toUpperCase());
        if (body.isVip() != null) c.setIsVip(body.isVip());
        // Keep segment consistent with the VIP flag so lists and campaigns never disagree.
        if (Boolean.TRUE.equals(c.getIsVip())) c.setSegment("VIP");
        else if ("VIP".equals(c.getSegment())) c.setSegment("REGULAR");
        return ApiResponse.ok("Customer updated", customerRepository.save(c));
    }

    private LocalDate parseDateOrThrow(String raw, String field) {
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            throw ApiException.badRequest("INVALID_DATE", field + " must be a valid date (YYYY-MM-DD)");
        }
    }

    private void applyCustomer(Customer c, CustomerBody b) {
        if (b.fullName() != null && !b.fullName().isBlank()) c.setFullName(b.fullName().trim());
        if (b.mobile() != null && !b.mobile().isBlank()) {
            String mobile = b.mobile().trim();
            if (!mobile.matches("\\d{10,15}")) {
                throw ApiException.badRequest("INVALID_MOBILE", "Enter a valid mobile number (10-15 digits)");
            }
            c.setMobile(mobile);
        }
        if (b.email() != null) c.setEmail(b.email().isBlank() ? null : b.email().trim());
        if (b.gender() != null) c.setGender(b.gender());
        if (b.dateOfBirth() != null && !b.dateOfBirth().isBlank()) c.setDateOfBirth(parseDateOrThrow(b.dateOfBirth(), "Date of birth"));
        if (b.anniversaryDate() != null && !b.anniversaryDate().isBlank()) c.setAnniversaryDate(parseDateOrThrow(b.anniversaryDate(), "Anniversary date"));
        if (b.marketingConsent() != null) c.setMarketingConsent(b.marketingConsent());
        if (b.consentWhatsapp() != null) c.setConsentWhatsapp(b.consentWhatsapp());
        if (b.consentEmail() != null) c.setConsentEmail(b.consentEmail());
        if (b.consentSms() != null) c.setConsentSms(b.consentSms());
        if (b.notes() != null) c.setNotes(b.notes());
    }

    public record ConsentBody(Boolean marketingConsent, Boolean consentWhatsapp, Boolean consentEmail, Boolean consentSms) {
    }

    @PatchMapping("/customers/{id}/consent")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_MANAGE')")
    public ApiResponse<Customer> updateConsent(@PathVariable Long id, @RequestBody ConsentBody body) {
        Customer c = customerRepository.findById(id).orElseThrow(() -> ApiException.notFound("CUSTOMER_NOT_FOUND", "Customer not found"));
        if (body.marketingConsent() != null) c.setMarketingConsent(body.marketingConsent());
        if (body.consentWhatsapp() != null) c.setConsentWhatsapp(body.consentWhatsapp());
        if (body.consentEmail() != null) c.setConsentEmail(body.consentEmail());
        if (body.consentSms() != null) c.setConsentSms(body.consentSms());
        return ApiResponse.ok("Consent preferences updated", customerRepository.save(c));
    }

    // =====================================================================
    // CRM: TIMELINE, NOTES, ANALYTICS, MERGE
    // =====================================================================
    @GetMapping("/crm/customers/{id}/timeline")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<Map<String, Object>>> customerTimeline(@PathVariable Long id) {
        return ApiResponse.ok(crmService.timeline(id));
    }

    @GetMapping("/crm/customers/{id}/notes")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<CustomerNote>> customerNotes(@PathVariable Long id) {
        return ApiResponse.ok(noteRepository.findByCustomerIdOrderByCreatedAtDesc(id));
    }

    public record NoteBody(@Size(max = 30) String noteType, @NotBlank @Size(max = 2000) String content) {
    }

    @PostMapping("/crm/customers/{id}/notes")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_MANAGE')")
    public ApiResponse<CustomerNote> addNote(@PathVariable Long id, @Valid @RequestBody NoteBody body) {
        return ApiResponse.ok("Note added", crmService.addNote(id, body.noteType(), body.content(), CurrentUser.get()));
    }

    @DeleteMapping("/crm/notes/{noteId}")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_MANAGE')")
    public ApiResponse<Void> deleteNote(@PathVariable Long noteId) {
        CustomerNote note = noteRepository.findById(noteId)
                .orElseThrow(() -> ApiException.notFound("NOTE_NOT_FOUND", "Note not found"));
        noteRepository.delete(note);
        return ApiResponse.ok("Note deleted", null);
    }

    @GetMapping("/crm/analytics")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<Map<String, Object>> analytics() {
        return ApiResponse.ok(crmService.analytics());
    }

    @PostMapping("/crm/recalculate-segments")
    @PreAuthorize("hasAuthority('PERM_CRM_DATA_MANAGE')")
    public ApiResponse<Map<String, Object>> recalculateSegments() {
        int changed = crmService.recalcAllSegments();
        return ApiResponse.ok("Segments recalculated", Map.of("changed", changed));
    }

    @GetMapping("/crm/duplicates")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<Map<String, Object>>> duplicates() {
        return ApiResponse.ok(crmService.duplicateCandidates());
    }

    public record MergeBody(@NotNull Long primaryId, @NotNull Long secondaryId) {
    }

    @PostMapping("/crm/merge")
    @PreAuthorize("hasAuthority('PERM_CRM_DATA_MANAGE')")
    public ApiResponse<Map<String, Object>> merge(@Valid @RequestBody MergeBody body) {
        Customer primary = crmService.merge(body.primaryId(), body.secondaryId(), CurrentUser.get());
        Map<String, Object> merged = new LinkedHashMap<>();
        merged.put("primaryId", primary.getId());
        merged.put("customerCode", primary.getCustomerCode() == null ? "" : primary.getCustomerCode());
        return ApiResponse.ok("Customers merged", merged);
    }

    // =====================================================================
    // LOYALTY
    // =====================================================================
    @GetMapping("/loyalty/accounts")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<Map<String, Object>>> loyaltyAccounts() {
        List<LoyaltyAccount> accounts = loyaltyAccountRepository.findAll();
        List<Map<String, Object>> list = new ArrayList<>();
        for (LoyaltyAccount a : accounts) {
            Customer owner = a.getCustomerId() == null ? null : customerRepository.findById(a.getCustomerId()).orElse(null);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("customerId", a.getCustomerId());
            m.put("customerName", owner != null ? owner.getFullName() : "—");
            m.put("mobile", owner != null ? owner.getMobile() : "");
            m.put("pointsBalance", a.getPointsBalance() == null ? 0 : a.getPointsBalance());
            m.put("lifetimePoints", a.getLifetimePoints() == null ? 0 : a.getLifetimePoints());
            m.put("tier", a.getTier());
            m.put("membershipPlan", a.getMembershipPlan());
            m.put("isActive", a.getIsActive());
            list.add(m);
        }
        list.sort((a, b) -> Integer.compare((Integer) b.get("lifetimePoints"), (Integer) a.get("lifetimePoints")));
        return ApiResponse.ok(list);
    }

    @GetMapping("/loyalty/customers/{customerId}/transactions")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<LoyaltyTransaction>> loyaltyTransactions(@PathVariable Long customerId) {
        LoyaltyAccount account = loyaltyAccountRepository.findByCustomerId(customerId)
                .orElseThrow(() -> ApiException.notFound("LOYALTY_ACCOUNT_NOT_FOUND", "Loyalty account not found"));
        return ApiResponse.ok(loyaltyTransactionRepository.findByLoyaltyAccountIdOrderByCreatedAtDesc(account.getId()));
    }

    public record LoyaltyRedeemBody(@Min(1) Integer points, @NotBlank String reason) {
    }

    @PostMapping("/loyalty/customers/{customerId}/redeem")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_MANAGE')")
    public ApiResponse<LoyaltyAccount> redeemPoints(@PathVariable Long customerId, @Valid @RequestBody LoyaltyRedeemBody body) {
        if (!settings.loyaltyEnabled()) {
            throw ApiException.badRequest("LOYALTY_DISABLED", "Loyalty programme is disabled.");
        }
        customerRepository.findById(customerId).orElseThrow(() ->
                ApiException.notFound("CUSTOMER_NOT_FOUND", "Customer not found"));
        LoyaltyAccount account = loyaltyAccountRepository.findByCustomerId(customerId)
                .orElseThrow(() -> ApiException.notFound("LOYALTY_ACCOUNT_NOT_FOUND", "Loyalty account not found"));
        applyLoyaltyPoints(account, body.points(), body.reason(), customerId);
        return ApiResponse.ok("Points redeemed", account);
    }

    /** Shared by redeem and bonus-award paths. */
    private LoyaltyAccount applyLoyaltyPoints(LoyaltyAccount account, int points, String reason, Long customerId) {
        boolean redeem = points > 0;
        if (redeem) {
            if (points < settings.minRedeemPoints()) {
                throw ApiException.badRequest("MIN_POINTS", "Minimum redeemable points is " + settings.minRedeemPoints() + ".");
            }
            if (points > (account.getPointsBalance() == null ? 0 : account.getPointsBalance())) {
                throw ApiException.badRequest("INSUFFICIENT_POINTS", "Customer does not have enough loyalty points.");
            }
            account.setPointsBalance(account.getPointsBalance() - points);
        } else {
            account.setPointsBalance((account.getPointsBalance() == null ? 0 : account.getPointsBalance()) + Math.abs(points));
            account.setLifetimePoints((account.getLifetimePoints() == null ? 0 : account.getLifetimePoints()) + Math.abs(points));
        }
        loyaltyAccountRepository.save(account);
        LoyaltyTransaction tx = new LoyaltyTransaction();
        tx.setLoyaltyAccountId(account.getId());
        tx.setTransactionType(redeem ? "REDEEM" : "BONUS");
        tx.setPoints(Math.abs(points));
        tx.setBalanceAfter(account.getPointsBalance());
        tx.setReferenceType(redeem ? "MANUAL" : "MANUAL_BONUS");
        tx.setDescription(reason);
        tx.setCreatedBy(CurrentUser.getOrNull() != null ? CurrentUser.id() : null);
        tx.setCreatedAt(LocalDateTime.now());
        loyaltyTransactionRepository.save(tx);
        return account;
    }

    // =====================================================================
    // FEEDBACK
    // =====================================================================
    public record FeedbackBody(String customerName, Long customerId, Long tableId, Long orderId,
                               @Min(1) @Max(5) Integer overallRating, @Min(1) @Max(5) Integer foodRating,
                               @Min(1) @Max(5) Integer serviceRating, @Min(1) @Max(5) Integer ambienceRating,
                               @Size(max = 2000) String feedbackMessage, Boolean isComplaint) {
    }

    @PostMapping("/public/feedback")
    @PreAuthorize("permitAll()")
    public ApiResponse<Map<String, Object>> submitPublicFeedback(@Valid @RequestBody FeedbackBody body) {
        if (!settings.feedbackEnabled()) {
            throw ApiException.badRequest("FEEDBACK_DISABLED", "Feedback collection is currently disabled.");
        }
        CustomerFeedback fb = buildFeedback(body, null);
        if (body.orderId() != null) {
            orderRepository.findById(body.orderId()).ifPresent(o -> {
                fb.setOrderNumber(o.getOrderNumber());
                if (o.getTableId() != null) fb.setTableId(o.getTableId());
                if (fb.getCustomerId() == null && o.getCustomerId() != null) {
                    fb.setCustomerId(o.getCustomerId());
                    customerRepository.findById(o.getCustomerId()).ifPresent(cu -> {
                        if (fb.getCustomerName() == null || fb.getCustomerName().isBlank()) fb.setCustomerName(cu.getFullName());
                    });
                }
            });
        }
        // Resolve the human-readable table number so the Feedback screen shows "Table T04"
        // instead of a bare id (the column existed but was never populated on submit).
        if (fb.getTableId() != null) {
            tableRepository.findById(fb.getTableId())
                    .ifPresent(t -> fb.setTableNumber(t.getTableNumber()));
        }
        final CustomerFeedback saved = feedbackRepository.save(fb);
        if (Boolean.TRUE.equals(saved.getIsComplaint())) {
            String msg = "A customer complaint was submitted (rating " + saved.getOverallRating() + "/5).";
            notificationService.notify("COMPLAINT", "New customer complaint", msg,
                    "WARNING", "GENERAL_MANAGER", null, "FEEDBACK", saved.getId());
            notificationService.notify("COMPLAINT", "New customer complaint", msg,
                    "WARNING", "OWNER", null, "FEEDBACK", saved.getId());
        }
        return ApiResponse.ok("Thank you for your feedback", Map.of("id", saved.getId()));
    }

    @GetMapping("/feedback")
    @PreAuthorize("hasAuthority('PERM_FEEDBACK_VIEW')")
    public ApiResponse<PageResponse<CustomerFeedback>> listFeedback(@RequestParam(defaultValue = "0") int page,
                                                                    @RequestParam(defaultValue = "20") int size,
                                                                    @RequestParam(required = false) String status,
                                                                    @RequestParam(required = false) Boolean complaintsOnly) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Specification<CustomerFeedback> spec = (root, query, cb) -> cb.conjunction();
        if (status != null && !status.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status.toUpperCase()));
        }
        if (Boolean.TRUE.equals(complaintsOnly)) {
            spec = spec.and((root, query, cb) -> cb.isTrue(root.get("isComplaint")));
        }
        Page<CustomerFeedback> result = feedbackRepository.findAll(spec, pageable);
        return ApiResponse.ok(PageResponse.from(result, f -> f));
    }

    @PostMapping("/feedback/{id}/respond")
    @PreAuthorize("hasAuthority('PERM_FEEDBACK_MANAGE')")
    public ApiResponse<CustomerFeedback> respondFeedback(@PathVariable Long id, @RequestBody Map<String, String> body) {
        CustomerFeedback fb = feedbackRepository.findById(id).orElseThrow(() -> ApiException.notFound("FEEDBACK_NOT_FOUND", "Feedback not found"));
        String status = body.get("status") != null ? body.get("status").toUpperCase() : "RESOLVED";
        if (!Set.of("OPEN", "IN_REVIEW", "RESOLVED", "DISMISSED").contains(status)) {
            throw ApiException.badRequest("INVALID_STATUS", "Unsupported feedback status");
        }
        fb.setStatus(status);
        if (body.get("internalNotes") != null) {
            String notes = body.get("internalNotes");
            if (notes.length() > 2000) {
                throw ApiException.badRequest("NOTES_TOO_LONG", "Internal notes must be 2000 characters or fewer");
            }
            fb.setInternalNotes(notes);
        }
        if (Set.of("RESOLVED", "DISMISSED").contains(status)) {
            fb.setResolvedBy(CurrentUser.id());
            fb.setResolvedAt(LocalDateTime.now());
        } else {
            fb.setResolvedBy(null);
            fb.setResolvedAt(null);
        }
        return ApiResponse.ok("Feedback updated", feedbackRepository.save(fb));
    }

    private CustomerFeedback buildFeedback(FeedbackBody b, String customerName) {
        CustomerFeedback fb = new CustomerFeedback();
        fb.setCustomerId(b.customerId());
        String resolvedName = b.customerName() != null && !b.customerName().isBlank() ? b.customerName().trim() : customerName;
        if ((resolvedName == null || resolvedName.isBlank()) && b.customerId() != null) {
            resolvedName = customerRepository.findById(b.customerId()).map(Customer::getFullName).orElse(null);
        }
        fb.setCustomerName(resolvedName);
        fb.setTableId(b.tableId());
        fb.setOrderId(b.orderId());
        fb.setOverallRating(b.overallRating() == null ? 5 : b.overallRating());
        fb.setFoodRating(b.foodRating());
        fb.setServiceRating(b.serviceRating());
        fb.setAmbienceRating(b.ambienceRating());
        fb.setFeedbackMessage(b.feedbackMessage());
        // A 1-2 star rating without an explicit complaint flag is still a complaint.
        fb.setIsComplaint(Boolean.TRUE.equals(b.isComplaint()) || fb.getOverallRating() <= 2);
        fb.setStatus("OPEN");
        return fb;
    }

    // =====================================================================
    // CAMPAIGNS
    // =====================================================================
    @GetMapping("/crm/campaigns")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<Map<String, Object>> listCampaigns() {
        return ApiResponse.ok(campaignService.overview());
    }

    @GetMapping("/crm/campaigns/audience")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<Map<String, Object>> previewAudience(@RequestParam(required = false) String segment,
                                                            @RequestParam(required = false) BigDecimal minSpend,
                                                            @RequestParam(required = false) Integer minVisits,
                                                            @RequestParam(required = false) Integer dormantDays,
                                                            @RequestParam(required = false) Boolean vipOnly,
                                                            @RequestParam(defaultValue = "WHATSAPP") String channel) {
        List<Customer> audience = campaignService.audience(
                new CampaignService.AudienceFilter(segment, minSpend, minVisits, dormantDays, vipOnly, channel));
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("count", audience.size());
        resp.put("sample", audience.stream().limit(25).map(C -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", C.getId());
            m.put("fullName", C.getFullName());
            m.put("mobile", C.getMobile());
            m.put("email", C.getEmail());
            m.put("segment", C.getSegment());
            return m;
        }).toList());
        return ApiResponse.ok(resp);
    }

    @GetMapping("/crm/campaigns/{id}")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<Map<String, Object>> campaignDetail(@PathVariable Long id) {
        return ApiResponse.ok(campaignService.detail(id));
    }

    @PostMapping("/crm/campaigns")
    @PreAuthorize("hasAuthority('PERM_CRM_CAMPAIGN_MANAGE')")
    public ApiResponse<Campaign> createCampaign(@RequestBody CampaignService.CampaignBody body) {
        Campaign c = campaignService.create(body, CurrentUser.get());
        return ApiResponse.ok("Campaign created", c);
    }

    @PutMapping("/crm/campaigns/{id}")
    @PreAuthorize("hasAuthority('PERM_CRM_CAMPAIGN_MANAGE')")
    public ApiResponse<Campaign> updateCampaign(@PathVariable Long id, @RequestBody CampaignService.CampaignBody body) {
        return ApiResponse.ok("Campaign updated", campaignService.update(id, body, CurrentUser.get()));
    }

    @PostMapping("/crm/campaigns/{id}/send")
    @PreAuthorize("hasAuthority('PERM_CRM_CAMPAIGN_MANAGE')")
    public ApiResponse<Map<String, Object>> sendCampaign(@PathVariable Long id) {
        return ApiResponse.ok("Campaign sent", campaignService.send(id, CurrentUser.get()));
    }

    @PostMapping("/crm/campaigns/{id}/schedule")
    @PreAuthorize("hasAuthority('PERM_CRM_CAMPAIGN_MANAGE')")
    public ApiResponse<Campaign> scheduleCampaign(@PathVariable Long id, @RequestParam String scheduledAt) {
        return ApiResponse.ok("Campaign scheduled", campaignService.schedule(id, scheduledAt));
    }

    @PostMapping("/crm/campaigns/{id}/cancel")
    @PreAuthorize("hasAuthority('PERM_CRM_CAMPAIGN_MANAGE')")
    public ApiResponse<Campaign> cancelCampaign(@PathVariable Long id) {
        return ApiResponse.ok("Campaign cancelled", campaignService.cancel(id));
    }

    @DeleteMapping("/crm/campaigns/{id}")
    @PreAuthorize("hasAuthority('PERM_CRM_CAMPAIGN_MANAGE')")
    public ApiResponse<Void> deleteCampaign(@PathVariable Long id) {
        campaignService.delete(id);
        return ApiResponse.ok("Campaign deleted", null);
    }

    // =====================================================================
    // AUTOMATIONS
    // =====================================================================
    @GetMapping("/crm/automations")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<CrmAutomation>> listAutomations() {
        return ApiResponse.ok(automationService.all());
    }

    @PostMapping("/crm/automations")
    @PreAuthorize("hasAuthority('PERM_CRM_AUTOMATION_MANAGE')")
    public ApiResponse<CrmAutomation> createAutomation(@RequestBody AutomationService.AutomationBody body) {
        return ApiResponse.ok("Automation created", automationService.create(body, CurrentUser.get()));
    }

    @PutMapping("/crm/automations/{id}")
    @PreAuthorize("hasAuthority('PERM_CRM_AUTOMATION_MANAGE')")
    public ApiResponse<CrmAutomation> updateAutomation(@PathVariable Long id, @RequestBody AutomationService.AutomationBody body) {
        return ApiResponse.ok("Automation updated", automationService.update(id, body, CurrentUser.get()));
    }

    @PostMapping("/crm/automations/{id}/status")
    @PreAuthorize("hasAuthority('PERM_CRM_AUTOMATION_MANAGE')")
    public ApiResponse<CrmAutomation> toggleAutomation(@PathVariable Long id, @RequestParam String status) {
        return ApiResponse.ok("Automation updated", automationService.setStatus(id, status));
    }

    @DeleteMapping("/crm/automations/{id}")
    @PreAuthorize("hasAuthority('PERM_CRM_AUTOMATION_MANAGE')")
    public ApiResponse<Void> deleteAutomation(@PathVariable Long id) {
        automationService.delete(id);
        return ApiResponse.ok("Automation deleted", null);
    }

    @PostMapping("/crm/automations/{id}/run")
    @PreAuthorize("hasAuthority('PERM_CRM_AUTOMATION_MANAGE')")
    public ApiResponse<Map<String, Object>> runAutomation(@PathVariable Long id) {
        CrmAutomation automation = automationService.get(id);
        return ApiResponse.ok("Automation executed", automationService.runOne(automation));
    }

    @PostMapping("/crm/automations/run-all")
    @PreAuthorize("hasAuthority('PERM_CRM_AUTOMATION_MANAGE')")
    public ApiResponse<Map<String, Object>> runAllAutomations() {
        return ApiResponse.ok("Automations executed", automationService.runAll());
    }

    @GetMapping("/crm/automations/{id}/runs")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<CrmAutomationRun>> automationRuns(@PathVariable Long id) {
        return ApiResponse.ok(automationService.runs(id));
    }

    @GetMapping("/crm/automation-runs")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<CrmAutomationRun>> allAutomationRuns() {
        return ApiResponse.ok(automationService.runs(null));
    }
}
