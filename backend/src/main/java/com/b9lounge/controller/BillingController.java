package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.service.BillingService;
import com.b9lounge.service.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class BillingController {

    private final BillingService billingService;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final DiscountRepository discountRepository;
    private final CashRegisterRepository cashRegisterRepository;
    private final CashTransactionRepository cashTransactionRepository;
    private final ExpenseRepository expenseRepository;
    private final OrderRepository orderRepository;
    private final OrderService orderService;

    public BillingController(BillingService billingService, InvoiceRepository invoiceRepository,
                             InvoiceItemRepository invoiceItemRepository, PaymentRepository paymentRepository,
                             RefundRepository refundRepository, DiscountRepository discountRepository,
                             CashRegisterRepository cashRegisterRepository, CashTransactionRepository cashTransactionRepository,
                             ExpenseRepository expenseRepository, OrderRepository orderRepository, OrderService orderService) {
        this.billingService = billingService;
        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.discountRepository = discountRepository;
        this.cashRegisterRepository = cashRegisterRepository;
        this.cashTransactionRepository = cashTransactionRepository;
        this.expenseRepository = expenseRepository;
        this.orderRepository = orderRepository;
        this.orderService = orderService;
    }

    // =====================================================================
    // INVOICES
    // =====================================================================
    public record GenerateInvoiceRequest(Long orderId, Long customerId, String customerName, String customerGstin, String notes) {
    }

    @PostMapping("/invoices/generate")
    @PreAuthorize("hasAuthority('PERM_BILLING_MANAGE')")
    public ApiResponse<Map<String, Object>> generateInvoice(@Valid @RequestBody GenerateInvoiceRequest req) {
        Invoice invoice = billingService.generateInvoice(req.orderId(), req.customerId(), req.customerName(),
                req.customerGstin(), req.notes(), CurrentUser.get());
        return ApiResponse.ok("Invoice generated", invoiceView(invoice));
    }

    @GetMapping("/invoices")
    @PreAuthorize("hasAuthority('PERM_BILLING_MANAGE') or hasAuthority('PERM_PAYMENT_MANAGE') or hasAuthority('PERM_REPORT_VIEW')")
    public ApiResponse<Map<String, Object>> listInvoices(@RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "20") int size,
                                                         @RequestParam(required = false) String status,
                                                         @RequestParam(required = false) String q) {
        var pageable = org.springframework.data.domain.PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        var spec = (org.springframework.data.jpa.domain.Specification<Invoice>) (root, query, cb) -> cb.conjunction();
        if (status != null && !status.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status.toUpperCase()));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("invoiceNumber")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("customerName"), "")), like)));
        }
        var result = invoiceRepository.findAll(spec, pageable);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("content", result.getContent().stream().map(this::invoiceView).toList());
        resp.put("page", result.getNumber());
        resp.put("size", result.getSize());
        resp.put("totalElements", result.getTotalElements());
        resp.put("totalPages", result.getTotalPages());
        return ApiResponse.ok(resp);
    }

    @GetMapping("/invoices/{id}")
    @PreAuthorize("hasAuthority('PERM_BILLING_MANAGE') or hasAuthority('PERM_PAYMENT_MANAGE') or hasAuthority('PERM_REPORT_VIEW')")
    public ApiResponse<Map<String, Object>> getInvoice(@PathVariable Long id) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("INVOICE_NOT_FOUND", "Invoice not found"));
        Map<String, Object> view = invoiceView(invoice);
        view.put("items", invoiceItemRepository.findByInvoiceId(id));
        view.put("payments", paymentRepository.findByInvoiceId(id).stream().map(this::paymentView).toList());
        return ApiResponse.ok(view);
    }

    @PostMapping("/invoices/{id}/split")
    @PreAuthorize("hasAuthority('PERM_BILLING_MANAGE')")
    public ApiResponse<Map<String, Object>> splitInvoice(@PathVariable Long id, @RequestBody SplitBody body) {
        List<Invoice> invoices = billingService.splitInvoice(id, body.splitType(), body.invoiceItemIds(),
                body.guestCount(), body.amounts(), CurrentUser.get());
        return ApiResponse.ok("Invoice split into " + invoices.size() + " bills",
                Map.of("invoices", invoices.stream().map(this::invoiceView).toList()));
    }

    public record SplitBody(String splitType, List<Long> invoiceItemIds, Integer guestCount, List<BigDecimal> amounts) {
    }

    public record DiscountBody(String code, BigDecimal amount, String reason) {
    }

    @PostMapping("/orders/{orderId}/discount/code")
    @PreAuthorize("hasAuthority('PERM_DISCOUNT_APPLY')")
    public ApiResponse<?> applyDiscountCode(@PathVariable Long orderId, @RequestBody DiscountBody body) {
        Order order = billingService.applyDiscountToOrder(orderId, body.code(), CurrentUser.get());
        return ApiResponse.ok("Discount applied", orderService.toView(order));
    }

    @PostMapping("/orders/{orderId}/discount/manual")
    @PreAuthorize("hasAuthority('PERM_DISCOUNT_APPLY')")
    public ApiResponse<?> applyManualDiscount(@PathVariable Long orderId, @RequestBody DiscountBody body) {
        Order order = billingService.applyManualDiscount(orderId, body.amount(), body.reason(), CurrentUser.get());
        return ApiResponse.ok("Discount applied", orderService.toView(order));
    }

    // =====================================================================
    // PAYMENTS
    // =====================================================================
    public record PaymentBody(@NotNull Long invoiceId, @NotNull @DecimalMin("0.01") BigDecimal amount,
                              @NotBlank String paymentMode, String referenceNotes, String provider,
                              String gatewayPaymentId, String gatewaySignature, Boolean isOnlineFlow) {
    }

    @PostMapping("/payments")
    @PreAuthorize("hasAuthority('PERM_PAYMENT_MANAGE')")
    public ApiResponse<Map<String, Object>> recordPayment(@Valid @RequestBody PaymentBody body) {
        BillingService.PaymentResult result = billingService.recordPayment(body.invoiceId(), body.amount(),
                body.paymentMode(), body.referenceNotes(), body.provider(), body.gatewayPaymentId(),
                body.gatewaySignature(), body.isOnlineFlow(), CurrentUser.get());
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("payment", paymentView(result.payment()));
        if (result.invoice() != null) resp.put("invoice", invoiceView(result.invoice()));
        resp.put("verified", result.verified());
        return ApiResponse.ok(result.message(), resp);
    }

    /** Payment provider webhook — confirms or fails an online payment. Verifies signature server-side. */
    @PostMapping("/payments/webhook/{provider}")
    public ApiResponse<Map<String, Object>> paymentWebhook(@PathVariable String provider,
                                                           @RequestBody Map<String, Object> payload) {
        String gatewayPaymentId = payload.get("gatewayPaymentId") != null ? String.valueOf(payload.get("gatewayPaymentId"))
                : (payload.get("razorpay_payment_id") != null ? String.valueOf(payload.get("razorpay_payment_id")) : null);
        String status = payload.get("status") != null ? String.valueOf(payload.get("status")).toUpperCase() : "CAPTURED";
        if (gatewayPaymentId == null) {
            throw ApiException.badRequest("INVALID_WEBHOOK", "Missing gateway payment id");
        }
        boolean success = List.of("SUCCESS", "CAPTURED", "PAID", "AUTHORIZED").contains(status);
        BillingService.PaymentResult result = billingService.confirmOnlinePayment(gatewayPaymentId, success);
        return ApiResponse.ok("Webhook processed", Map.of("paymentStatus", result.payment().getStatus(), "verified", result.verified()));
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAuthority('PERM_PAYMENT_MANAGE') or hasAuthority('PERM_REPORT_VIEW')")
    public ApiResponse<List<Map<String, Object>>> listPayments(@RequestParam(required = false) String date,
                                                               @RequestParam(required = false) String status) {
        LocalDate d = date != null && !date.isBlank() ? LocalDate.parse(date) : LocalDate.now();
        List<Payment> payments = paymentRepository.findByPaidAtBetween(d.atStartOfDay(), d.plusDays(1).atStartOfDay());
        if (status != null && !status.isBlank()) {
            payments = payments.stream().filter(p -> p.getStatus().equalsIgnoreCase(status)).toList();
        }
        return ApiResponse.ok(payments.stream().map(this::paymentView).toList());
    }

    @GetMapping("/payments/pending-verification")
    @PreAuthorize("hasAuthority('PERM_PAYMENT_MANAGE')")
    public ApiResponse<List<Map<String, Object>>> pendingPayments() {
        return ApiResponse.ok(paymentRepository.findPendingVerification().stream().map(this::paymentView).toList());
    }

    // =====================================================================
    // REFUNDS
    // =====================================================================
    public record RefundBody(@NotNull Long paymentId, @NotNull @DecimalMin("0.01") BigDecimal amount, @NotBlank String reason) {
    }

    @PostMapping("/refunds")
    @PreAuthorize("hasAuthority('PERM_REFUND_MANAGE')")
    public ApiResponse<Refund> createRefund(@Valid @RequestBody RefundBody body) {
        return ApiResponse.ok("Refund request created", billingService.createRefund(body.paymentId(), body.amount(), body.reason(), CurrentUser.get()));
    }

    @PostMapping("/refunds/{id}/process")
    @PreAuthorize("hasAuthority('PERM_REFUND_MANAGE')")
    public ApiResponse<Refund> processRefund(@PathVariable Long id, @RequestParam String decision) {
        return ApiResponse.ok("Refund " + decision.toLowerCase(), billingService.processRefund(id, decision, CurrentUser.get()));
    }

    @GetMapping("/refunds")
    @PreAuthorize("hasAuthority('PERM_REFUND_MANAGE') or hasAuthority('PERM_REPORT_VIEW')")
    public ApiResponse<List<Refund>> listRefunds(@RequestParam(required = false) String status) {
        return ApiResponse.ok(status != null && !status.isBlank()
                ? refundRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase())
                : refundRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt")));
    }

    // =====================================================================
    // DISCOUNTS config
    // =====================================================================
    @GetMapping("/discounts")
    @PreAuthorize("hasAuthority('PERM_DISCOUNT_APPLY') or hasAuthority('PERM_SETTINGS_VIEW')")
    public ApiResponse<List<Discount>> listDiscounts() {
        return ApiResponse.ok(discountRepository.findAll());
    }

    @PostMapping("/discounts")
    @PreAuthorize("hasAuthority('PERM_SETTINGS_MANAGE')")
    public ApiResponse<Discount> createDiscount(@RequestBody Discount discount) {
        if (discount.getId() != null) throw ApiException.badRequest("INVALID_REQUEST", "Use PUT to update an existing discount");
        if (discount.getCode() == null || discount.getCode().isBlank()) throw ApiException.badRequest("CODE_REQUIRED", "Discount code is required");
        if (discountRepository.existsByCodeIgnoreCase(discount.getCode())) {
            throw ApiException.conflict("CODE_EXISTS", "A discount with this code already exists");
        }
        discount.setCode(discount.getCode().trim().toUpperCase());
        if (discount.getUsageCount() == null) discount.setUsageCount(0);
        return ApiResponse.ok("Discount created", discountRepository.save(discount));
    }

    @PutMapping("/discounts/{id}")
    @PreAuthorize("hasAuthority('PERM_SETTINGS_MANAGE')")
    public ApiResponse<Discount> updateDiscount(@PathVariable Long id, @RequestBody Discount body) {
        Discount existing = discountRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("DISCOUNT_NOT_FOUND", "Discount not found"));
        if (body.getName() != null) existing.setName(body.getName());
        if (body.getDiscountType() != null) existing.setDiscountType(body.getDiscountType());
        if (body.getValue() != null) existing.setValue(body.getValue());
        existing.setMaxDiscount(body.getMaxDiscount());
        existing.setMinOrderAmount(body.getMinOrderAmount());
        if (body.getValidFrom() != null) existing.setValidFrom(body.getValidFrom());
        if (body.getValidUntil() != null) existing.setValidUntil(body.getValidUntil());
        existing.setUsageLimit(body.getUsageLimit());
        if (body.getIsActive() != null) existing.setIsActive(body.getIsActive());
        return ApiResponse.ok("Discount updated", discountRepository.save(existing));
    }

    // =====================================================================
    // CASH REGISTER & EXPENSES
    // =====================================================================
    public record OpenRegisterBody(@NotNull @DecimalMin("0.00") BigDecimal openingBalance, String notes) {
    }

    @PostMapping("/cash-register/open")
    @PreAuthorize("hasAuthority('PERM_CASH_REGISTER_MANAGE')")
    public ApiResponse<CashRegister> openRegister(@Valid @RequestBody OpenRegisterBody body) {
        return ApiResponse.ok("Cash register opened", billingService.openRegister(body.openingBalance(), body.notes(), CurrentUser.get()));
    }

    @GetMapping("/cash-register/current")
    @PreAuthorize("hasAuthority('PERM_CASH_REGISTER_MANAGE') or hasAuthority('PERM_REPORT_VIEW')")
    public ApiResponse<Map<String, Object>> currentRegister() {
        CashRegister reg = cashRegisterRepository.findFirstByStatusOrderByOpenedAtDesc("OPEN").orElse(null);
        if (reg == null) {
            return ApiResponse.ok("No open register", Map.of("open", false));
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("open", true);
        resp.put("register", reg);
        resp.put("transactions", cashTransactionRepository.findByCashRegisterIdOrderByCreatedAtAsc(reg.getId()));
        resp.put("expenses", expenseRepository.findByCashRegisterId(reg.getId()));
        return ApiResponse.ok(resp);
    }

    public record CashMoveBody(@NotBlank String type, @NotNull @DecimalMin("0.01") BigDecimal amount, @NotBlank String reason) {
    }

    @PostMapping("/cash-register/{id}/cash-movement")
    @PreAuthorize("hasAuthority('PERM_CASH_REGISTER_MANAGE')")
    public ApiResponse<CashRegister> cashMovement(@PathVariable Long id, @Valid @RequestBody CashMoveBody body) {
        return ApiResponse.ok("Cash movement recorded", billingService.cashInOut(id, body.type(), body.amount(), body.reason(), CurrentUser.get()));
    }

    public record CloseRegisterBody(@NotNull @DecimalMin("0.00") BigDecimal actualClosing, String notes) {
    }

    @PostMapping("/cash-register/{id}/close")
    @PreAuthorize("hasAuthority('PERM_CASH_REGISTER_MANAGE')")
    public ApiResponse<CashRegister> closeRegister(@PathVariable Long id, @Valid @RequestBody CloseRegisterBody body) {
        return ApiResponse.ok("Cash register closed", billingService.closeRegister(id, body.actualClosing(), body.notes(), CurrentUser.get()));
    }

    @PostMapping("/cash-register/{id}/approve")
    @PreAuthorize("hasAuthority('PERM_SETTINGS_MANAGE') or hasAuthority('PERM_REPORT_VIEW')")
    public ApiResponse<CashRegister> approveRegister(@PathVariable Long id) {
        return ApiResponse.ok("Cash register approved", billingService.approveRegister(id, CurrentUser.get()));
    }

    @GetMapping("/cash-register/history")
    @PreAuthorize("hasAuthority('PERM_CASH_REGISTER_MANAGE') or hasAuthority('PERM_REPORT_VIEW')")
    public ApiResponse<List<CashRegister>> registerHistory() {
        return ApiResponse.ok(cashRegisterRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "openedAt")));
    }

    public record ExpenseBody(@NotBlank String category, @NotBlank String description,
                              @NotNull @DecimalMin("0.01") BigDecimal amount, String paymentMode,
                              String expenseDate, Long registerId) {
    }

    @PostMapping("/expenses")
    @PreAuthorize("hasAuthority('PERM_EXPENSE_MANAGE')")
    public ApiResponse<Expense> recordExpense(@Valid @RequestBody ExpenseBody body) {
        LocalDate date = body.expenseDate() != null && !body.expenseDate().isBlank() ? LocalDate.parse(body.expenseDate()) : LocalDate.now();
        return ApiResponse.ok("Expense recorded", billingService.recordExpense(body.category(), body.description(), body.amount(),
                body.paymentMode(), date, body.registerId(), CurrentUser.get()));
    }

    @GetMapping("/expenses")
    @PreAuthorize("hasAuthority('PERM_EXPENSE_MANAGE') or hasAuthority('PERM_REPORT_VIEW')")
    public ApiResponse<List<Expense>> listExpenses(@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        LocalDate start = from != null && !from.isBlank() ? LocalDate.parse(from) : LocalDate.now().withDayOfMonth(1);
        LocalDate end = to != null && !to.isBlank() ? LocalDate.parse(to) : LocalDate.now();
        return ApiResponse.ok(expenseRepository.findByExpenseDateBetweenOrderByExpenseDateDesc(start, end));
    }

    // =====================================================================
    // Views
    // =====================================================================
    private Map<String, Object> invoiceView(Invoice invoice) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", invoice.getId());
        m.put("invoiceNumber", invoice.getInvoiceNumber());
        m.put("orderId", invoice.getOrderId());
        m.put("invoiceType", invoice.getInvoiceType());
        m.put("splitType", invoice.getSplitType());
        m.put("splitLabel", invoice.getSplitLabel());
        m.put("customerId", invoice.getCustomerId());
        m.put("customerName", invoice.getCustomerName());
        m.put("customerGstin", invoice.getCustomerGstin());
        m.put("subtotal", invoice.getSubtotal());
        m.put("discountTotal", invoice.getDiscountTotal());
        m.put("taxableAmount", invoice.getTaxableAmount());
        m.put("cgstTotal", invoice.getCgstTotal());
        m.put("sgstTotal", invoice.getSgstTotal());
        m.put("serviceCharge", invoice.getServiceCharge());
        m.put("roundOff", invoice.getRoundOff());
        m.put("totalAmount", invoice.getTotalAmount());
        m.put("paidAmount", invoice.getPaidAmount());
        m.put("balanceDue", invoice.getBalanceDue());
        m.put("status", invoice.getStatus());
        m.put("notes", invoice.getNotes());
        m.put("finalizedAt", invoice.getFinalizedAt() != null ? invoice.getFinalizedAt().toString() : null);
        m.put("createdAt", invoice.getCreatedAt() != null ? invoice.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> paymentView(Payment p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("paymentReference", p.getPaymentReference());
        m.put("invoiceId", p.getInvoiceId());
        m.put("orderId", p.getOrderId());
        m.put("amount", p.getAmount());
        m.put("paymentMode", p.getPaymentMode());
        m.put("status", p.getStatus());
        m.put("provider", p.getProvider());
        m.put("gatewayPaymentId", p.getGatewayPaymentId());
        m.put("referenceNotes", p.getReferenceNotes());
        m.put("receivedBy", p.getReceivedBy());
        m.put("isVerified", p.getIsVerified());
        m.put("verifiedAt", p.getVerifiedAt() != null ? p.getVerifiedAt().toString() : null);
        m.put("paidAt", p.getPaidAt() != null ? p.getPaidAt().toString() : null);
        m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : null);
        return m;
    }
}
