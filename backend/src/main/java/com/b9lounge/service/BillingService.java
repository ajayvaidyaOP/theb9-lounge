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
import java.util.*;

/**
 * POS billing engine: invoice generation from server-side order totals, split bills,
 * discounts, payments (cash/card/UPI verified at POS; online gateway payments stay PENDING
 * until the provider confirms via webhook), refunds and cash register ledger.
 *
 * Finalized invoices and payment records are NEVER deleted — only reversed through
 * refunds/credit notes with audit trail.
 */
@Service
public class BillingService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final DiscountRepository discountRepository;
    private final CashRegisterRepository cashRegisterRepository;
    private final CashTransactionRepository cashTransactionRepository;
    private final ExpenseRepository expenseRepository;
    private final CustomerRepository customerRepository;
    private final LoyaltyAccountRepository loyaltyAccountRepository;
    private final LoyaltyTransactionRepository loyaltyTransactionRepository;
    private final SequenceService sequenceService;
    private final PricingService pricingService;
    private final OrderService orderService;
    private final SettingsService settings;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final TableSessionRepository tableSessionRepository;
    private final CrmService crmService;

    public BillingService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                          InvoiceRepository invoiceRepository, InvoiceItemRepository invoiceItemRepository,
                          PaymentRepository paymentRepository, RefundRepository refundRepository,
                          DiscountRepository discountRepository, CashRegisterRepository cashRegisterRepository,
                          CashTransactionRepository cashTransactionRepository, ExpenseRepository expenseRepository,
                          CustomerRepository customerRepository, LoyaltyAccountRepository loyaltyAccountRepository,
                          LoyaltyTransactionRepository loyaltyTransactionRepository, SequenceService sequenceService,
                          PricingService pricingService, OrderService orderService, SettingsService settings,
                          NotificationService notificationService, AuditService auditService,
                          TableSessionRepository tableSessionRepository, CrmService crmService) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceItemRepository = invoiceItemRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.discountRepository = discountRepository;
        this.cashRegisterRepository = cashRegisterRepository;
        this.cashTransactionRepository = cashTransactionRepository;
        this.expenseRepository = expenseRepository;
        this.customerRepository = customerRepository;
        this.loyaltyAccountRepository = loyaltyAccountRepository;
        this.loyaltyTransactionRepository = loyaltyTransactionRepository;
        this.sequenceService = sequenceService;
        this.pricingService = pricingService;
        this.orderService = orderService;
        this.settings = settings;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.tableSessionRepository = tableSessionRepository;
        this.crmService = crmService;
    }

    private static final List<String> SPLITTABLE_INVOICE_STATUSES = List.of("DRAFT", "FINALIZED", "PARTIALLY_PAID");

    // =====================================================================
    // Invoice generation
    // =====================================================================
    @Transactional
    public Invoice generateInvoice(Long orderId, Long customerId, String customerName, String customerGstin,
                                   String notes, AuthUser actor) {
        Order order = orderService.requireOrder(orderId);
        if ("CANCELLED".equals(order.getStatus()) || "MERGED".equals(order.getStatus())) {
            throw ApiException.badRequest("ORDER_NOT_BILLABLE", "Cancelled or merged orders cannot be billed.");
        }
        // Reject if an open full invoice already exists for this order.
        List<Invoice> existing = invoiceRepository.findByOrderId(orderId);
        for (Invoice inv : existing) {
            if (SPLITTABLE_INVOICE_STATUSES.contains(inv.getStatus()) && "NONE".equals(inv.getSplitType())) {
                return inv; // idempotent — return existing open invoice
            }
        }
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId).stream()
                .filter(i -> !"CANCELLED".equals(i.getStatus())).toList();
        if (items.isEmpty()) {
            throw ApiException.badRequest("NO_BILLABLE_ITEMS", "There are no active items to bill on this order.");
        }
        // Recompute server-side totals from authoritative pricing before billing.
        pricingService.recalculateOrder(order, orderItemRepository.findByOrderIdOrderByIdAsc(orderId));
        orderRepository.save(order);

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(sequenceService.invoiceNumber());
        invoice.setOrderId(orderId);
        invoice.setInvoiceType("TAX_INVOICE");
        invoice.setSplitType("NONE");
        invoice.setCustomerId(customerId != null ? customerId : order.getCustomerId());
        invoice.setCustomerName(customerName);
        invoice.setCustomerGstin(customerGstin);
        invoice.setSubtotal(Money.scale(order.getSubtotal()));
        invoice.setDiscountTotal(Money.scale(order.getDiscountTotal()));
        invoice.setTaxableAmount(Money.scale(order.getTaxableAmount()));
        invoice.setCgstTotal(Money.scale(order.getCgstTotal()));
        invoice.setSgstTotal(Money.scale(order.getSgstTotal()));
        invoice.setServiceCharge(Money.scale(order.getServiceCharge()));
        invoice.setRoundOff(Money.scale(order.getRoundOff()));
        invoice.setTotalAmount(Money.scale(order.getTotalAmount()));
        invoice.setPaidAmount(Money.zero());
        invoice.setBalanceDue(Money.scale(order.getTotalAmount()));
        invoice.setStatus("FINALIZED");
        invoice.setNotes(notes);
        invoice.setGeneratedBy(actor != null ? actor.getId() : null);
        invoice.setFinalizedAt(LocalDateTime.now());
        invoice = invoiceRepository.save(invoice);

        for (OrderItem oi : items) {
            InvoiceItem ii = new InvoiceItem();
            ii.setInvoiceId(invoice.getId());
            ii.setOrderItemId(oi.getId());
            ii.setItemName(oi.getItemName());
            ii.setVariantName(oi.getVariantName());
            ii.setQuantity(oi.getQuantity());
            ii.setUnitPrice(Money.scale(oi.getUnitPrice()));
            ii.setLineSubtotal(Money.scale(oi.getLineSubtotal()));
            ii.setDiscountAmount(Money.scale(oi.getDiscountAmount()));
            ii.setTaxCategoryCode(oi.getTaxCategoryCode());
            ii.setTaxRatePercent(Money.scale(oi.getTaxRatePercent()));
            ii.setTaxAmount(Money.scale(oi.getTaxAmount()));
            ii.setLineTotal(Money.scale(oi.getLineTotal()));
            invoiceItemRepository.save(ii);
        }
        if ("SERVED".equals(order.getStatus()) || "READY".equals(order.getStatus()) || "NEW".equals(order.getStatus())
                || "ACCEPTED".equals(order.getStatus()) || "PREPARING".equals(order.getStatus())) {
            order.setStatus("BILLING_REQUESTED");
            orderRepository.save(order);
        }
        auditService.logNow("INVOICE_GENERATED", "INVOICE", String.valueOf(invoice.getId()),
                "Invoice " + invoice.getInvoiceNumber() + " for order " + order.getOrderNumber() + " total " + invoice.getTotalAmount());
        return invoice;
    }

    // =====================================================================
    // Split bill
    // =====================================================================
    @Transactional
    public List<Invoice> splitInvoice(Long invoiceId, String splitType, List<Long> invoiceItemIds,
                                      Integer guestCount, List<BigDecimal> amounts, AuthUser actor) {
        Invoice original = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> ApiException.notFound("INVOICE_NOT_FOUND", "Invoice not found"));
        if (!SPLITTABLE_INVOICE_STATUSES.contains(original.getStatus())) {
            throw ApiException.badRequest("INVOICE_NOT_SPLITTABLE", "Paid or cancelled invoices cannot be split.");
        }
        if (!"NONE".equals(original.getSplitType())) {
            throw ApiException.badRequest("ALREADY_SPLIT", "This invoice has already been split.");
        }
        List<InvoiceItem> items = invoiceItemRepository.findByInvoiceId(invoiceId);
        if (items.isEmpty()) {
            throw ApiException.badRequest("NO_ITEMS", "Invoice has no items to split.");
        }
        String type = splitType == null ? "" : splitType.trim().toUpperCase();
        List<Invoice> result = new ArrayList<>();

        if ("ITEM".equals(type)) {
            if (invoiceItemIds == null || invoiceItemIds.isEmpty()) {
                throw ApiException.badRequest("NO_ITEMS_SELECTED", "Select at least one item to split into a separate bill.");
            }
            Set<Long> moveIds = new HashSet<>(invoiceItemIds);
            List<InvoiceItem> moving = items.stream().filter(i -> moveIds.contains(i.getId())).toList();
            List<InvoiceItem> staying = items.stream().filter(i -> !moveIds.contains(i.getId())).toList();
            if (moving.isEmpty()) throw ApiException.badRequest("NO_ITEMS_SELECTED", "Selected items were not found on this invoice.");
            if (staying.isEmpty()) throw ApiException.badRequest("SPLIT_ALL", "Cannot move every item — keep at least one on the original bill.");
            applyItemSplit(original, staying, "Split 1", actor);
            Invoice second = createSplitInvoice(original, moving, "ITEM", "Split 2", actor);
            result.add(original);
            result.add(second);
        } else if ("GUEST".equals(type)) {
            int guests = guestCount == null || guestCount < 2 ? 2 : Math.min(guestCount, 20);
            BigDecimal total = Money.scale(original.getTotalAmount());
            BigDecimal each = total.divide(BigDecimal.valueOf(guests), 2, java.math.RoundingMode.HALF_UP);
            BigDecimal allocated = each.multiply(BigDecimal.valueOf(guests - 1));
            BigDecimal last = Money.scale(total.subtract(allocated));
            // Convert original into first guest share; create remaining guest bills.
            int n = 1;
            for (int g = 1; g <= guests; g++) {
                BigDecimal share = g == guests ? last : each;
                String label = "Guest " + g + " of " + guests;
                if (g == 1) {
                    resizeInvoice(original, share, label);
                    result.add(original);
                } else {
                    Invoice guestInvoice = copyStructural(original, "GUEST", label, actor, share);
                    result.add(guestInvoice);
                }
                n++;
            }
        } else if ("AMOUNT".equals(type)) {
            if (amounts == null || amounts.isEmpty()) {
                throw ApiException.badRequest("AMOUNTS_REQUIRED", "Provide the split amounts.");
            }
            BigDecimal sum = amounts.stream().map(Money::nz).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (sum.compareTo(Money.scale(original.getTotalAmount())) != 0) {
                throw ApiException.badRequest("AMOUNTS_MISMATCH", "Split amounts must add up to the invoice total of ₹" + original.getTotalAmount());
            }
            boolean first = true;
            int idx = 1;
            for (BigDecimal amt : amounts) {
                if (Money.nz(amt).signum() <= 0) throw ApiException.badRequest("INVALID_AMOUNT", "Split amounts must be positive.");
                String label = "Split " + idx + " of " + amounts.size();
                if (first) {
                    resizeInvoice(original, Money.scale(amt), label);
                    result.add(original);
                    first = false;
                } else {
                    result.add(copyStructural(original, "AMOUNT", label, actor, Money.scale(amt)));
                }
                idx++;
            }
        } else {
            throw ApiException.badRequest("INVALID_SPLIT_TYPE", "Split type must be ITEM, GUEST or AMOUNT.");
        }
        auditService.logNow("INVOICE_SPLIT", "INVOICE", String.valueOf(invoiceId), "Split type " + type + " into " + result.size() + " bills");
        return result;
    }

    private void applyItemSplit(Invoice original, List<InvoiceItem> staying, String label, AuthUser actor) {
        // Remove moved items from original and recalc.
        List<InvoiceItem> all = invoiceItemRepository.findByInvoiceId(original.getId());
        Set<Long> keepIds = new HashSet<>(staying.stream().map(InvoiceItem::getId).toList());
        for (InvoiceItem i : all) {
            if (!keepIds.contains(i.getId())) {
                invoiceItemRepository.delete(i);
            }
        }
        recalcInvoiceFromItems(original, staying, "ITEM", label);
        original.setSplitType("ITEM");
        original.setSplitLabel(label);
        invoiceRepository.save(original);
    }

    private Invoice createSplitInvoice(Invoice original, List<InvoiceItem> items, String splitType, String label, AuthUser actor) {
        Invoice inv = new Invoice();
        inv.setInvoiceNumber(sequenceService.invoiceNumber());
        inv.setOrderId(original.getOrderId());
        inv.setInvoiceType(original.getInvoiceType());
        inv.setSplitType(splitType);
        inv.setSplitLabel(label);
        inv.setCustomerId(original.getCustomerId());
        inv.setNotes("Split from " + original.getInvoiceNumber());
        inv.setGeneratedBy(actor != null ? actor.getId() : null);
        inv.setStatus("FINALIZED");
        inv.setFinalizedAt(LocalDateTime.now());
        inv.setSubtotal(Money.zero());
        inv.setDiscountTotal(Money.zero());
        inv.setTaxableAmount(Money.zero());
        inv.setCgstTotal(Money.zero());
        inv.setSgstTotal(Money.zero());
        inv.setServiceCharge(Money.zero());
        inv.setRoundOff(Money.zero());
        inv.setTotalAmount(Money.zero());
        inv.setPaidAmount(Money.zero());
        inv.setBalanceDue(Money.zero());
        inv = invoiceRepository.save(inv);
        for (InvoiceItem src : items) {
            InvoiceItem copy = new InvoiceItem();
            copy.setInvoiceId(inv.getId());
            copy.setOrderItemId(src.getOrderItemId());
            copy.setItemName(src.getItemName());
            copy.setVariantName(src.getVariantName());
            copy.setQuantity(src.getQuantity());
            copy.setUnitPrice(src.getUnitPrice());
            copy.setLineSubtotal(src.getLineSubtotal());
            copy.setDiscountAmount(src.getDiscountAmount());
            copy.setTaxCategoryCode(src.getTaxCategoryCode());
            copy.setTaxRatePercent(src.getTaxRatePercent());
            copy.setTaxAmount(src.getTaxAmount());
            copy.setLineTotal(src.getLineTotal());
            invoiceItemRepository.save(copy);
        }
        recalcInvoiceFromItems(inv, items, splitType, label);
        return invoiceRepository.save(inv);
    }

    private void recalcInvoiceFromItems(Invoice invoice, List<InvoiceItem> items, String splitType, String label) {
        BigDecimal subtotal = BigDecimal.ZERO, discount = BigDecimal.ZERO, tax = BigDecimal.ZERO;
        for (InvoiceItem i : items) {
            subtotal = subtotal.add(Money.nz(i.getLineSubtotal()));
            discount = discount.add(Money.nz(i.getDiscountAmount()));
            tax = tax.add(Money.nz(i.getTaxAmount()));
        }
        subtotal = Money.scale(subtotal);
        discount = Money.scale(discount);
        BigDecimal taxable = Money.scale(subtotal.subtract(discount));
        BigDecimal cgst = Money.scale(tax.divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP));
        BigDecimal sgst = Money.scale(tax.subtract(cgst));
        BigDecimal serviceCharge = Money.percentOf(taxable, settings.serviceChargePercent());
        BigDecimal gross = Money.scale(taxable.add(tax).add(serviceCharge));
        BigDecimal roundOff = BigDecimal.ZERO;
        BigDecimal total = gross;
        if (settings.roundOffEnabled()) {
            total = gross.setScale(0, java.math.RoundingMode.HALF_UP).setScale(2, java.math.RoundingMode.HALF_UP);
            roundOff = Money.scale(total.subtract(gross));
        }
        invoice.setSubtotal(subtotal);
        invoice.setDiscountTotal(discount);
        invoice.setTaxableAmount(taxable);
        invoice.setCgstTotal(cgst);
        invoice.setSgstTotal(sgst);
        invoice.setServiceCharge(serviceCharge);
        invoice.setRoundOff(roundOff);
        invoice.setTotalAmount(Money.scale(total));
        invoice.setBalanceDue(Money.scale(total.subtract(Money.nz(invoice.getPaidAmount()))));
        invoice.setSplitType(splitType);
        invoice.setSplitLabel(label);
        invoice.setStatus(invoice.getPaidAmount() != null && invoice.getPaidAmount().signum() > 0
                ? (invoice.getBalanceDue().signum() > 0 ? "PARTIALLY_PAID" : "PAID") : "FINALIZED");
        invoiceRepository.save(invoice);
    }

    private Invoice copyStructural(Invoice original, String splitType, String label, AuthUser actor, BigDecimal amount) {
        Invoice inv = new Invoice();
        inv.setInvoiceNumber(sequenceService.invoiceNumber());
        inv.setOrderId(original.getOrderId());
        inv.setInvoiceType(original.getInvoiceType());
        inv.setSplitType(splitType);
        inv.setSplitLabel(label);
        inv.setCustomerId(original.getCustomerId());
        inv.setNotes("Split from " + original.getInvoiceNumber());
        inv.setGeneratedBy(actor != null ? actor.getId() : null);
        inv.setStatus("FINALIZED");
        inv.setFinalizedAt(LocalDateTime.now());
        BigDecimal total = Money.scale(amount);
        inv.setSubtotal(total);
        inv.setDiscountTotal(Money.zero());
        inv.setTaxableAmount(total);
        inv.setCgstTotal(Money.zero());
        inv.setSgstTotal(Money.zero());
        inv.setServiceCharge(Money.zero());
        inv.setRoundOff(Money.zero());
        inv.setTotalAmount(total);
        inv.setPaidAmount(Money.zero());
        inv.setBalanceDue(total);
        return invoiceRepository.save(inv);
    }

    private void resizeInvoice(Invoice invoice, BigDecimal newTotal, String label) {
        invoice.setSubtotal(Money.scale(newTotal));
        invoice.setDiscountTotal(Money.zero());
        invoice.setTaxableAmount(Money.scale(newTotal));
        invoice.setCgstTotal(Money.zero());
        invoice.setSgstTotal(Money.zero());
        invoice.setServiceCharge(Money.zero());
        invoice.setRoundOff(Money.zero());
        invoice.setTotalAmount(Money.scale(newTotal));
        invoice.setBalanceDue(Money.scale(newTotal.subtract(Money.nz(invoice.getPaidAmount()))));
        invoice.setSplitType(invoice.getSplitType() == null || "NONE".equals(invoice.getSplitType()) ? "GUEST" : invoice.getSplitType());
        invoice.setSplitLabel(label);
        invoiceRepository.save(invoice);
    }

    // =====================================================================
    // Discounts
    // =====================================================================
    @Transactional
    public Order applyDiscountToOrder(Long orderId, String code, AuthUser actor) {
        if (code == null || code.isBlank()) {
            throw ApiException.badRequest("CODE_REQUIRED", "Discount code is required");
        }
        Discount discount = discountRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> ApiException.badRequest("DISCOUNT_NOT_FOUND", "Discount code not found"));
        if (!Boolean.TRUE.equals(discount.getIsActive())) {
            throw ApiException.badRequest("DISCOUNT_INACTIVE", "This discount code is not active.");
        }
        LocalDateTime now = LocalDateTime.now();
        if (discount.getValidFrom() != null && now.isBefore(discount.getValidFrom())) {
            throw ApiException.badRequest("DISCOUNT_NOT_STARTED", "This discount code is not yet valid.");
        }
        if (discount.getValidUntil() != null && now.isAfter(discount.getValidUntil())) {
            throw ApiException.badRequest("DISCOUNT_EXPIRED", "This discount code has expired.");
        }
        if (discount.getUsageLimit() != null && discount.getUsageCount() != null && discount.getUsageCount() >= discount.getUsageLimit()) {
            throw ApiException.badRequest("DISCOUNT_EXHAUSTED", "This discount code has reached its usage limit.");
        }
        Order order = orderService.requireOrder(orderId);
        if (discount.getMinOrderAmount() != null && Money.nz(order.getSubtotal()).compareTo(discount.getMinOrderAmount()) < 0) {
            throw ApiException.badRequest("MIN_ORDER_NOT_MET", "Minimum order amount of ₹" + discount.getMinOrderAmount() + " required for this discount.");
        }
        BigDecimal base = Money.nz(order.getSubtotal());
        BigDecimal amount;
        if ("PERCENTAGE".equalsIgnoreCase(discount.getDiscountType())) {
            amount = Money.percentOf(base, Money.nz(discount.getValue()));
        } else {
            amount = Money.scale(Money.nz(discount.getValue()));
        }
        if (discount.getMaxDiscount() != null && amount.compareTo(discount.getMaxDiscount()) > 0) {
            amount = Money.scale(discount.getMaxDiscount());
        }
        if (amount.compareTo(base) > 0) amount = base;

        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        pricingService.applyOrderDiscount(order, items, amount);
        orderItemRepository.saveAll(items);
        orderRepository.save(order);
        discount.setUsageCount((discount.getUsageCount() == null ? 0 : discount.getUsageCount()) + 1);
        discountRepository.save(discount);
        auditService.logNow("DISCOUNT_APPLIED", "ORDER", String.valueOf(orderId), "Code " + discount.getCode() + " amount " + amount);
        return order;
    }

    @Transactional
    public Order applyManualDiscount(Long orderId, BigDecimal amount, String reason, AuthUser actor) {
        if (amount == null || amount.signum() < 0) {
            throw ApiException.badRequest("INVALID_AMOUNT", "Discount amount must be zero or positive.");
        }
        if (amount.signum() > 0 && (reason == null || reason.isBlank())) {
            throw ApiException.badRequest("REASON_REQUIRED", "A reason is required for a manual discount.");
        }
        Order order = orderService.requireOrder(orderId);
        if (amount.compareTo(Money.nz(order.getSubtotal())) > 0) {
            throw ApiException.badRequest("DISCOUNT_TOO_LARGE", "Discount cannot exceed the order subtotal.");
        }
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        pricingService.applyOrderDiscount(order, items, amount);
        orderItemRepository.saveAll(items);
        orderRepository.save(order);
        auditService.logNow("MANUAL_DISCOUNT", "ORDER", String.valueOf(orderId), "Amount " + amount + " reason " + reason);
        return order;
    }

    // =====================================================================
    // Payments
    // =====================================================================
    public record PaymentResult(Payment payment, Invoice invoice, String message, boolean verified) {
    }

    @Transactional
    public PaymentResult recordPayment(Long invoiceId, BigDecimal amount, String paymentMode, String referenceNotes,
                                       String provider, String gatewayPaymentId, String gatewaySignature,
                                       Boolean isOnlineFlow, AuthUser actor) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> ApiException.notFound("INVOICE_NOT_FOUND", "Invoice not found"));
        if ("CANCELLED".equals(invoice.getStatus())) {
            throw ApiException.badRequest("INVOICE_CANCELLED", "Cannot accept payment for a cancelled invoice.");
        }
        if ("PAID".equals(invoice.getStatus())) {
            throw ApiException.badRequest("INVOICE_ALREADY_PAID", "This invoice is already fully paid.");
        }
        BigDecimal amt = Money.scale(amount);
        if (amt.signum() <= 0) {
            throw ApiException.badRequest("INVALID_AMOUNT", "Payment amount must be greater than zero.");
        }
        BigDecimal balance = Money.scale(Money.nz(invoice.getTotalAmount()).subtract(Money.nz(invoice.getPaidAmount())));
        if (amt.compareTo(balance) > 0) {
            throw ApiException.badRequest("AMOUNT_EXCEEDS_BALANCE", "Payment amount exceeds the outstanding balance of ₹" + balance);
        }
        String mode = paymentMode == null ? "CASH" : paymentMode.trim().toUpperCase();
        if (!Set.of("CASH", "CARD", "UPI", "NET_BANKING", "WALLET", "ONLINE", "COMPLIMENTARY").contains(mode)) {
            throw ApiException.badRequest("INVALID_PAYMENT_MODE", "Unsupported payment mode");
        }

        boolean online = Boolean.TRUE.equals(isOnlineFlow) || "ONLINE".equals(mode) || "WALLET".equals(mode);
        Payment payment = new Payment();
        payment.setPaymentReference(sequenceService.paymentReference());
        payment.setInvoiceId(invoiceId);
        payment.setOrderId(invoice.getOrderId());
        payment.setAmount(amt);
        payment.setPaymentMode(mode);
        payment.setProvider(provider);
        payment.setGatewayPaymentId(gatewayPaymentId);
        payment.setGatewaySignature(gatewaySignature);
        payment.setReferenceNotes(referenceNotes);
        payment.setReceivedBy(actor != null ? actor.getId() : null);
        payment.setPaidAt(LocalDateTime.now());

        if (online) {
            // NEVER trust the frontend: an online payment stays PENDING until verified with the provider/webhook.
            payment.setStatus("PENDING");
            payment.setIsVerified(false);
            payment = paymentRepository.save(payment);
            auditService.logNow("PAYMENT_INITIATED", "PAYMENT", String.valueOf(payment.getId()),
                    "Online payment pending verification for invoice " + invoice.getInvoiceNumber());
            return new PaymentResult(payment, invoice,
                    "Online payment recorded as PENDING. It will be marked successful only after the payment provider confirms it.", false);
        }

        // Staff-verified at POS (cash/card/UPI collected directly at counter) — recorded as SUCCESS + verified.
        payment.setStatus("SUCCESS");
        payment.setIsVerified(true);
        payment.setVerifiedAt(LocalDateTime.now());
        final Payment savedPayment = paymentRepository.save(payment);
        invoice = applySuccessfulPayment(invoice, savedPayment, actor);
        auditService.logNow("PAYMENT_RECORDED", "PAYMENT", String.valueOf(savedPayment.getId()),
                "Payment " + savedPayment.getPaymentReference() + " " + amt + " via " + mode + " for invoice " + invoice.getInvoiceNumber());
        // Cash register ledger for cash payments
        if ("CASH".equals(mode)) {
            cashRegisterRepository.findFirstByStatusOrderByOpenedAtDesc("OPEN").ifPresent(reg -> {
                reg.setCashSales(Money.nz(reg.getCashSales()).add(amt));
                cashRegisterRepository.save(reg);
                CashTransaction tx = new CashTransaction();
                tx.setCashRegisterId(reg.getId());
                tx.setTransactionType("CASH_SALE");
                tx.setAmount(amt);
                tx.setPaymentId(savedPayment.getId());
                tx.setReason("Cash payment " + savedPayment.getPaymentReference());
                tx.setCreatedBy(actor != null ? actor.getId() : null);
                cashTransactionRepository.save(tx);
            });
        }
        return new PaymentResult(savedPayment, invoice, "Payment recorded successfully", true);
    }

    /** Confirms an online payment after provider verification (webhook / gateway reconcile). */
    @Transactional
    public PaymentResult confirmOnlinePayment(String gatewayPaymentId, boolean success) {
        Payment payment = paymentRepository.findByGatewayPaymentId(gatewayPaymentId)
                .orElseThrow(() -> ApiException.notFound("PAYMENT_NOT_FOUND", "Payment not found for gateway reference"));
        if ("SUCCESS".equals(payment.getStatus()) || "FAILED".equals(payment.getStatus())) {
            return new PaymentResult(payment, payment.getInvoiceId() != null ? invoiceRepository.findById(payment.getInvoiceId()).orElse(null) : null,
                    "Payment already finalised", true);
        }
        if (!success) {
            payment.setStatus("FAILED");
            paymentRepository.save(payment);
            return new PaymentResult(payment, null, "Payment failed at provider", false);
        }
        payment.setStatus("SUCCESS");
        payment.setIsVerified(true);
        payment.setVerifiedAt(LocalDateTime.now());
        payment.setPaidAt(LocalDateTime.now());
        paymentRepository.save(payment);
        Invoice invoice = payment.getInvoiceId() != null ? invoiceRepository.findById(payment.getInvoiceId()).orElse(null) : null;
        if (invoice != null) {
            invoice = applySuccessfulPayment(invoice, payment, null);
        }
        return new PaymentResult(payment, invoice, "Payment confirmed", true);
    }

    private Invoice applySuccessfulPayment(Invoice invoice, Payment payment, AuthUser actor) {
        invoice.setPaidAmount(Money.scale(Money.nz(invoice.getPaidAmount()).add(payment.getAmount())));
        invoice.setBalanceDue(Money.scale(Money.nz(invoice.getTotalAmount()).subtract(invoice.getPaidAmount())));
        if (invoice.getBalanceDue().signum() <= 0) {
            invoice.setBalanceDue(Money.zero());
            invoice.setStatus("PAID");
            // Settle order
            Order order = orderRepository.findById(invoice.getOrderId()).orElse(null);
            if (order != null && !"CANCELLED".equals(order.getStatus())) {
                order.setPaymentStatus("PAID");
                order.setStatus("COMPLETED");
                order.setCompletedAt(LocalDateTime.now());
                orderRepository.save(order);
                onOrderSettled(order, actor);
            }
        } else {
            invoice.setStatus("PARTIALLY_PAID");
            orderRepository.findById(invoice.getOrderId()).ifPresent(o -> {
                o.setPaymentStatus("PARTIAL");
                orderRepository.save(o);
            });
        }
        return invoiceRepository.save(invoice);
    }

    private void onOrderSettled(Order order, AuthUser actor) {
        // Loyalty accrual + customer visit stats + close table session if no other open orders.
        if (order.getCustomerId() != null) {
            customerRepository.findById(order.getCustomerId()).ifPresent(customer -> {
                customer.setTotalVisits((customer.getTotalVisits() == null ? 0 : customer.getTotalVisits()) + 1);
                customer.setTotalSpend(Money.nz(customer.getTotalSpend()).add(Money.nz(order.getTotalAmount())));
                customer.setLastVisitAt(LocalDateTime.now());
                customerRepository.save(customer);
                // CRM: log the visit row and recompute the guest's segment.
                crmService.onOrderSettled(order, actor);
                if (settings.loyaltyEnabled()) {
                    int points = (int) Math.floor(Money.nz(order.getTotalAmount()).doubleValue() / 100.0 * settings.pointsPerHundred());
                    if (points > 0) {
                        LoyaltyAccount account = loyaltyAccountRepository.findByCustomerId(customer.getId()).orElseGet(() -> {
                            LoyaltyAccount a = new LoyaltyAccount();
                            a.setCustomerId(customer.getId());
                            a.setPointsBalance(0);
                            a.setLifetimePoints(0);
                            a.setTier("BRONZE");
                            a.setIsActive(true);
                            return loyaltyAccountRepository.save(a);
                        });
                        account.setPointsBalance((account.getPointsBalance() == null ? 0 : account.getPointsBalance()) + points);
                        account.setLifetimePoints((account.getLifetimePoints() == null ? 0 : account.getLifetimePoints()) + points);
                        account.setTier(tierFor(account.getLifetimePoints()));
                        loyaltyAccountRepository.save(account);
                        LoyaltyTransaction lt = new LoyaltyTransaction();
                        lt.setLoyaltyAccountId(account.getId());
                        lt.setTransactionType("EARN");
                        lt.setPoints(points);
                        lt.setBalanceAfter(account.getPointsBalance());
                        lt.setReferenceType("ORDER");
                        lt.setReferenceId(order.getId());
                        lt.setDescription("Points for order " + order.getOrderNumber());
                        lt.setCreatedBy(actor != null ? actor.getId() : null);
                        loyaltyTransactionRepository.save(lt);
                    }
                }
            });
        }
        notificationService.notify("ORDER_PAID", "Order settled",
                "Order " + order.getOrderNumber() + " settled — ₹" + order.getTotalAmount(),
                "SUCCESS", "CASHIER", null, "ORDER", order.getId());
    }

    private String tierFor(int lifetimePoints) {
        if (lifetimePoints >= 5000) return "PLATINUM";
        if (lifetimePoints >= 2000) return "GOLD";
        if (lifetimePoints >= 500) return "SILVER";
        return "BRONZE";
    }

    // =====================================================================
    // Refunds
    // =====================================================================
    @Transactional
    public Refund createRefund(Long paymentId, BigDecimal amount, String reason, AuthUser actor) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> ApiException.notFound("PAYMENT_NOT_FOUND", "Payment not found"));
        if (!"SUCCESS".equals(payment.getStatus())) {
            throw ApiException.badRequest("PAYMENT_NOT_SUCCESSFUL", "Only successful payments can be refunded.");
        }
        BigDecimal alreadyRefunded = refundRepository.findByPaymentId(paymentId).stream()
                .filter(r -> !"REJECTED".equals(r.getStatus()) && !"CANCELLED".equals(r.getStatus()))
                .map(r -> Money.nz(r.getAmount())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal refundable = Money.scale(Money.nz(payment.getAmount()).subtract(alreadyRefunded));
        BigDecimal amt = Money.scale(amount);
        if (amt.signum() <= 0) throw ApiException.badRequest("INVALID_AMOUNT", "Refund amount must be positive.");
        if (amt.compareTo(refundable) > 0) {
            throw ApiException.badRequest("REFUND_EXCEEDS", "Refund exceeds the refundable amount of ₹" + refundable);
        }
        if (reason == null || reason.isBlank()) {
            throw ApiException.badRequest("REASON_REQUIRED", "A reason is required for a refund.");
        }
        Refund refund = new Refund();
        refund.setRefundReference(sequenceService.refundReference());
        refund.setPaymentId(paymentId);
        refund.setInvoiceId(payment.getInvoiceId());
        refund.setAmount(amt);
        refund.setReason(reason);
        refund.setStatus("PENDING");
        refund.setCreatedBy(actor != null ? actor.getId() : null);
        refund = refundRepository.save(refund);
        auditService.logNow("REFUND_REQUESTED", "REFUND", String.valueOf(refund.getId()),
                "Refund " + amt + " for payment " + payment.getPaymentReference() + " reason: " + reason);
        notificationService.notify("REFUND_REQUESTED", "Refund pending approval",
                "Refund of ₹" + amt + " requested for " + payment.getPaymentReference(),
                "WARNING", "GENERAL_MANAGER", null, "REFUND", refund.getId());
        return refund;
    }

    @Transactional
    public Refund processRefund(Long refundId, String decision, AuthUser actor) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> ApiException.notFound("REFUND_NOT_FOUND", "Refund not found"));
        if (!"PENDING".equals(refund.getStatus())) {
            throw ApiException.badRequest("REFUND_NOT_PENDING", "Only pending refunds can be processed.");
        }
        if ("APPROVE".equalsIgnoreCase(decision)) {
            refund.setStatus("PROCESSED");
            refund.setApprovedBy(actor != null ? actor.getId() : null);
            refund.setApprovedAt(LocalDateTime.now());
            refund.setProcessedBy(actor != null ? actor.getId() : null);
            refund.setProcessedAt(LocalDateTime.now());
            refundRepository.save(refund);
            if (refund.getInvoiceId() != null) {
                invoiceRepository.findById(refund.getInvoiceId()).ifPresent(invoice -> {
                    invoice.setPaidAmount(Money.scale(Money.nz(invoice.getPaidAmount()).subtract(refund.getAmount())));
                    invoice.setBalanceDue(Money.scale(Money.nz(invoice.getTotalAmount()).subtract(invoice.getPaidAmount())));
                    invoice.setStatus(invoice.getPaidAmount().signum() <= 0 ? "REFUNDED" : "PARTIALLY_PAID");
                    invoiceRepository.save(invoice);
                    orderRepository.findById(invoice.getOrderId()).ifPresent(o -> {
                        o.setPaymentStatus(invoice.getPaidAmount().signum() <= 0 ? "REFUNDED" : "PARTIAL");
                        orderRepository.save(o);
                    });
                });
            }
            Payment payment = paymentRepository.findById(refund.getPaymentId()).orElse(null);
            if (payment != null && "CASH".equals(payment.getPaymentMode())) {
                cashRegisterRepository.findFirstByStatusOrderByOpenedAtDesc("OPEN").ifPresent(reg -> {
                    reg.setCashRefunds(Money.nz(reg.getCashRefunds()).add(refund.getAmount()));
                    cashRegisterRepository.save(reg);
                    CashTransaction tx = new CashTransaction();
                    tx.setCashRegisterId(reg.getId());
                    tx.setTransactionType("CASH_REFUND");
                    tx.setAmount(refund.getAmount());
                    tx.setPaymentId(payment.getId());
                    tx.setReason("Refund " + refund.getRefundReference());
                    tx.setCreatedBy(actor != null ? actor.getId() : null);
                    cashTransactionRepository.save(tx);
                });
            }
            auditService.logNow("REFUND_PROCESSED", "REFUND", String.valueOf(refundId), "Refund " + refund.getAmount() + " processed");
        } else if ("REJECT".equalsIgnoreCase(decision)) {
            refund.setStatus("REJECTED");
            refund.setApprovedBy(actor != null ? actor.getId() : null);
            refund.setApprovedAt(LocalDateTime.now());
            refundRepository.save(refund);
            auditService.logNow("REFUND_REJECTED", "REFUND", String.valueOf(refundId), "Refund rejected");
        } else {
            throw ApiException.badRequest("INVALID_DECISION", "Decision must be APPROVE or REJECT");
        }
        return refund;
    }

    // =====================================================================
    // Cash register & day closing
    // =====================================================================
    @Transactional
    public CashRegister openRegister(BigDecimal openingBalance, String notes, AuthUser actor) {
        Optional<CashRegister> existing = cashRegisterRepository.findFirstByStatusOrderByOpenedAtDesc("OPEN");
        if (existing.isPresent()) {
            throw ApiException.conflict("REGISTER_ALREADY_OPEN", "A cash register is already open (" + existing.get().getRegisterCode() + "). Close it before opening a new one.");
        }
        CashRegister reg = new CashRegister();
        reg.setRegisterCode(sequenceService.cashRegisterCode());
        reg.setRegisterDate(LocalDate.now());
        reg.setOpenedBy(actor != null ? actor.getId() : null);
        reg.setOpeningBalance(Money.scale(openingBalance));
        reg.setCashSales(Money.zero());
        reg.setCashRefunds(Money.zero());
        reg.setCashAdditions(Money.zero());
        reg.setCashWithdrawals(Money.zero());
        reg.setCashExpenses(Money.zero());
        reg.setExpectedClosing(Money.scale(openingBalance));
        reg.setStatus("OPEN");
        reg.setApprovalStatus("PENDING");
        reg.setNotes(notes);
        reg.setOpenedAt(LocalDateTime.now());
        reg = cashRegisterRepository.save(reg);
        auditService.logNow("REGISTER_OPENED", "CASH_REGISTER", String.valueOf(reg.getId()),
                "Register " + reg.getRegisterCode() + " opened with " + openingBalance);
        return reg;
    }

    @Transactional
    public CashRegister cashInOut(Long registerId, String type, BigDecimal amount, String reason, AuthUser actor) {
        CashRegister reg = cashRegisterRepository.findById(registerId)
                .orElseThrow(() -> ApiException.notFound("REGISTER_NOT_FOUND", "Cash register not found"));
        if (!"OPEN".equals(reg.getStatus())) {
            throw ApiException.badRequest("REGISTER_CLOSED", "Cash register is not open.");
        }
        BigDecimal amt = Money.scale(amount);
        if (amt.signum() <= 0) throw ApiException.badRequest("INVALID_AMOUNT", "Amount must be positive.");
        if (reason == null || reason.isBlank()) throw ApiException.badRequest("REASON_REQUIRED", "A reason is required.");
        if ("IN".equalsIgnoreCase(type)) {
            reg.setCashAdditions(Money.nz(reg.getCashAdditions()).add(amt));
        } else if ("OUT".equalsIgnoreCase(type)) {
            reg.setCashWithdrawals(Money.nz(reg.getCashWithdrawals()).add(amt));
        } else {
            throw ApiException.badRequest("INVALID_TYPE", "Type must be IN or OUT");
        }
        reg.setExpectedClosing(expectedClosing(reg));
        cashRegisterRepository.save(reg);
        CashTransaction tx = new CashTransaction();
        tx.setCashRegisterId(reg.getId());
        tx.setTransactionType("IN".equalsIgnoreCase(type) ? "CASH_IN" : "CASH_OUT");
        tx.setAmount(amt);
        tx.setReason(reason);
        tx.setCreatedBy(actor != null ? actor.getId() : null);
        cashTransactionRepository.save(tx);
        return reg;
    }

    private BigDecimal expectedClosing(CashRegister reg) {
        return Money.scale(Money.nz(reg.getOpeningBalance())
                .add(Money.nz(reg.getCashSales()))
                .subtract(Money.nz(reg.getCashRefunds()))
                .add(Money.nz(reg.getCashAdditions()))
                .subtract(Money.nz(reg.getCashWithdrawals()))
                .subtract(Money.nz(reg.getCashExpenses())));
    }

    @Transactional
    public CashRegister closeRegister(Long registerId, BigDecimal actualClosing, String notes, AuthUser actor) {
        CashRegister reg = cashRegisterRepository.findById(registerId)
                .orElseThrow(() -> ApiException.notFound("REGISTER_NOT_FOUND", "Cash register not found"));
        if (!"OPEN".equals(reg.getStatus())) {
            throw ApiException.badRequest("REGISTER_CLOSED", "Cash register is already closed.");
        }
        BigDecimal expected = expectedClosing(reg);
        reg.setExpectedClosing(expected);
        reg.setActualClosing(Money.scale(actualClosing));
        reg.setDifference(Money.scale(actualClosing.subtract(expected)));
        reg.setStatus("CLOSED");
        reg.setClosedBy(actor != null ? actor.getId() : null);
        reg.setClosedAt(LocalDateTime.now());
        reg.setNotes(notes);
        reg.setApprovalStatus("PENDING");
        reg = cashRegisterRepository.save(reg);
        auditService.logNow("REGISTER_CLOSED", "CASH_REGISTER", String.valueOf(reg.getId()),
                "Register " + reg.getRegisterCode() + " closed. Expected " + reg.getExpectedClosing() + " actual " + reg.getActualClosing() + " diff " + reg.getDifference());
        return reg;
    }

    @Transactional
    public CashRegister approveRegister(Long registerId, AuthUser actor) {
        CashRegister reg = cashRegisterRepository.findById(registerId)
                .orElseThrow(() -> ApiException.notFound("REGISTER_NOT_FOUND", "Cash register not found"));
        if (!"CLOSED".equals(reg.getStatus())) {
            throw ApiException.badRequest("REGISTER_OPEN", "Only closed registers can be approved.");
        }
        reg.setApprovalStatus("APPROVED");
        reg.setApprovedBy(actor != null ? actor.getId() : null);
        reg.setApprovedAt(LocalDateTime.now());
        return cashRegisterRepository.save(reg);
    }

    @Transactional
    public Expense recordExpense(String category, String description, BigDecimal amount, String paymentMode,
                                 LocalDate expenseDate, Long registerId, AuthUser actor) {
        if (description == null || description.isBlank()) throw ApiException.badRequest("DESCRIPTION_REQUIRED", "Description is required.");
        BigDecimal amt = Money.scale(amount);
        if (amt.signum() <= 0) throw ApiException.badRequest("INVALID_AMOUNT", "Amount must be positive.");
        Expense e = new Expense();
        e.setExpenseNumber(sequenceService.expenseNumber());
        e.setCategory(category == null ? "GENERAL" : category);
        e.setDescription(description);
        e.setAmount(amt);
        e.setPaymentMode(paymentMode == null ? "CASH" : paymentMode.toUpperCase());
        e.setExpenseDate(expenseDate != null ? expenseDate : LocalDate.now());
        e.setCashRegisterId(registerId);
        e.setCreatedBy(actor != null ? actor.getId() : null);
        final Expense savedExpense = expenseRepository.save(e);
        if ("CASH".equals(savedExpense.getPaymentMode())) {
            Optional<CashRegister> regOpt = registerId != null ? cashRegisterRepository.findById(registerId) : cashRegisterRepository.findFirstByStatusOrderByOpenedAtDesc("OPEN");
            regOpt.ifPresent(reg -> {
                if ("OPEN".equals(reg.getStatus())) {
                    reg.setCashExpenses(Money.nz(reg.getCashExpenses()).add(amt));
                    reg.setExpectedClosing(expectedClosing(reg));
                    cashRegisterRepository.save(reg);
                    CashTransaction tx = new CashTransaction();
                    tx.setCashRegisterId(reg.getId());
                    tx.setTransactionType("EXPENSE");
                    tx.setAmount(amt);
                    tx.setExpenseId(savedExpense.getId());
                    tx.setReason(savedExpense.getDescription());
                    tx.setCreatedBy(actor != null ? actor.getId() : null);
                    cashTransactionRepository.save(tx);
                }
            });
        }
        return savedExpense;
    }
}
