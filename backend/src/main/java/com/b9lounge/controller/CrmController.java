package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.PageResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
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
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class CrmController {

    private final CustomerRepository customerRepository;
    private final CustomerVisitRepository visitRepository;
    private final LoyaltyAccountRepository loyaltyAccountRepository;
    private final LoyaltyTransactionRepository loyaltyTransactionRepository;
    private final CustomerFeedbackRepository feedbackRepository;
    private final OrderRepository orderRepository;
    private final SequenceService sequenceService;
    private final SettingsService settings;
    private final NotificationService notificationService;

    public CrmController(CustomerRepository customerRepository, CustomerVisitRepository visitRepository,
                         LoyaltyAccountRepository loyaltyAccountRepository, LoyaltyTransactionRepository loyaltyTransactionRepository,
                         CustomerFeedbackRepository feedbackRepository, OrderRepository orderRepository,
                         SequenceService sequenceService, SettingsService settings, NotificationService notificationService) {
        this.customerRepository = customerRepository;
        this.visitRepository = visitRepository;
        this.loyaltyAccountRepository = loyaltyAccountRepository;
        this.loyaltyTransactionRepository = loyaltyTransactionRepository;
        this.feedbackRepository = feedbackRepository;
        this.orderRepository = orderRepository;
        this.sequenceService = sequenceService;
        this.settings = settings;
        this.notificationService = notificationService;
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
        List<Order> orders = orderRepository.findAll().stream().filter(o -> id.equals(o.getCustomerId()))
                .sorted(Comparator.comparing((Order o) -> o.getPlacedAt() == null ? LocalDateTime.MIN : o.getPlacedAt()).reversed()).limit(20).toList();
        resp.put("recentOrders", orders.stream().map(o -> Map.of(
                "id", o.getId(), "orderNumber", o.getOrderNumber(), "status", o.getStatus(),
                "totalAmount", o.getTotalAmount(), "placedAt", o.getPlacedAt() != null ? o.getPlacedAt().toString() : "")).toList());
        return ApiResponse.ok(resp);
    }

    public record CustomerBody(@NotBlank @Size(max = 150) String fullName, @NotBlank @Pattern(regexp = "\\d{10,15}", message = "Enter a valid mobile number") String mobile,
                               @Email String email, String gender, String dateOfBirth, String anniversaryDate,
                               Boolean marketingConsent, Boolean consentWhatsapp, Boolean consentEmail, Boolean consentSms,
                               String notes, String segment, Boolean isVip) {
    }

    @PostMapping("/customers")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_MANAGE')")
    public ApiResponse<Customer> createCustomer(@Valid @RequestBody CustomerBody body) {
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
        c.setSegment(body.segment() != null ? body.segment().toUpperCase() : "NEW");
        if (body.isVip() != null) c.setIsVip(body.isVip());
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
        if (body.mobile() != null && !body.mobile().trim().equals(c.getMobile())) {
            if (customerRepository.existsByMobile(body.mobile().trim())) {
                throw ApiException.conflict("MOBILE_EXISTS", "Another customer already uses this mobile number");
            }
        }
        applyCustomer(c, body);
        if (body.segment() != null) c.setSegment(body.segment().toUpperCase());
        if (body.isVip() != null) c.setIsVip(body.isVip());
        return ApiResponse.ok("Customer updated", customerRepository.save(c));
    }

    private void applyCustomer(Customer c, CustomerBody b) {
        if (b.fullName() != null && !b.fullName().isBlank()) c.setFullName(b.fullName().trim());
        if (b.mobile() != null && !b.mobile().isBlank()) c.setMobile(b.mobile().trim());
        if (b.email() != null) c.setEmail(b.email());
        if (b.gender() != null) c.setGender(b.gender());
        if (b.dateOfBirth() != null && !b.dateOfBirth().isBlank()) c.setDateOfBirth(java.time.LocalDate.parse(b.dateOfBirth()));
        if (b.anniversaryDate() != null && !b.anniversaryDate().isBlank()) c.setAnniversaryDate(java.time.LocalDate.parse(b.anniversaryDate()));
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
    // LOYALTY
    // =====================================================================
    @GetMapping("/loyalty/accounts")
    @PreAuthorize("hasAuthority('PERM_CUSTOMER_VIEW')")
    public ApiResponse<List<Map<String, Object>>> loyaltyAccounts() {
        List<LoyaltyAccount> accounts = loyaltyAccountRepository.findAll();
        List<Map<String, Object>> list = new ArrayList<>();
        for (LoyaltyAccount a : accounts) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("customerId", a.getCustomerId());
            m.put("customerName", customerRepository.findById(a.getCustomerId()).map(Customer::getFullName).orElse("—"));
            m.put("mobile", customerRepository.findById(a.getCustomerId()).map(Customer::getMobile).orElse(""));
            m.put("pointsBalance", a.getPointsBalance());
            m.put("lifetimePoints", a.getLifetimePoints());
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
        LoyaltyAccount account = loyaltyAccountRepository.findByCustomerId(customerId)
                .orElseThrow(() -> ApiException.notFound("LOYALTY_ACCOUNT_NOT_FOUND", "Loyalty account not found"));
        if (body.points() < settings.minRedeemPoints()) {
            throw ApiException.badRequest("MIN_POINTS", "Minimum redeemable points is " + settings.minRedeemPoints() + ".");
        }
        if (body.points() > (account.getPointsBalance() == null ? 0 : account.getPointsBalance())) {
            throw ApiException.badRequest("INSUFFICIENT_POINTS", "Customer does not have enough loyalty points.");
        }
        account.setPointsBalance(account.getPointsBalance() - body.points());
        loyaltyAccountRepository.save(account);
        LoyaltyTransaction tx = new LoyaltyTransaction();
        tx.setLoyaltyAccountId(account.getId());
        tx.setTransactionType("REDEEM");
        tx.setPoints(body.points());
        tx.setBalanceAfter(account.getPointsBalance());
        tx.setReferenceType("MANUAL");
        tx.setDescription(body.reason());
        tx.setCreatedBy(CurrentUser.id());
        loyaltyTransactionRepository.save(tx);
        return ApiResponse.ok("Points redeemed", account);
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
                fb.setTableId(o.getTableId());
            });
        }
        final CustomerFeedback saved = feedbackRepository.save(fb);
        if (Boolean.TRUE.equals(saved.getIsComplaint())) {
            notificationService.notify("COMPLAINT", "New customer complaint",
                    "A customer complaint was submitted (rating " + saved.getOverallRating() + "/5).",
                    "WARNING", "GENERAL_MANAGER", null, "FEEDBACK", saved.getId());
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
        if (body.get("internalNotes") != null) fb.setInternalNotes(body.get("internalNotes"));
        if (Set.of("RESOLVED", "DISMISSED").contains(status)) {
            fb.setResolvedBy(CurrentUser.id());
            fb.setResolvedAt(LocalDateTime.now());
        }
        return ApiResponse.ok("Feedback updated", feedbackRepository.save(fb));
    }

    private CustomerFeedback buildFeedback(FeedbackBody b, String customerName) {
        CustomerFeedback fb = new CustomerFeedback();
        fb.setCustomerId(b.customerId());
        fb.setCustomerName(b.customerName() != null && !b.customerName().isBlank() ? b.customerName() : customerName);
        fb.setTableId(b.tableId());
        fb.setOrderId(b.orderId());
        fb.setOverallRating(b.overallRating() == null ? 5 : b.overallRating());
        fb.setFoodRating(b.foodRating());
        fb.setServiceRating(b.serviceRating());
        fb.setAmbienceRating(b.ambienceRating());
        fb.setFeedbackMessage(b.feedbackMessage());
        fb.setIsComplaint(Boolean.TRUE.equals(b.isComplaint()));
        fb.setStatus("OPEN");
        return fb;
    }
}
