package com.b9lounge.service;

import com.b9lounge.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Generates human-readable business document numbers (orders, invoices, reservations, etc.).
 * Uses database-backed sequences so numbers are unique across restarts.
 */
@Service
public class SequenceService {

    private static final DateTimeFormatter DATE_KEY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final OrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;
    private final ReservationRepository reservationRepository;
    private final CustomerRepository customerRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final GoodsReceiptRepository goodsReceiptRepository;
    private final ExpenseRepository expenseRepository;
    private final KitchenTicketRepository kitchenTicketRepository;
    private final BarTicketRepository barTicketRepository;
    private final CashRegisterRepository cashRegisterRepository;
    private final SupplierRepository supplierRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final TableSessionRepository tableSessionRepository;

    public SequenceService(OrderRepository orderRepository, InvoiceRepository invoiceRepository,
                           ReservationRepository reservationRepository, CustomerRepository customerRepository,
                           PaymentRepository paymentRepository, RefundRepository refundRepository,
                           PurchaseOrderRepository purchaseOrderRepository, GoodsReceiptRepository goodsReceiptRepository,
                           ExpenseRepository expenseRepository, KitchenTicketRepository kitchenTicketRepository,
                           BarTicketRepository barTicketRepository, CashRegisterRepository cashRegisterRepository,
                           SupplierRepository supplierRepository, InventoryItemRepository inventoryItemRepository,
                           TableSessionRepository tableSessionRepository) {
        this.orderRepository = orderRepository;
        this.invoiceRepository = invoiceRepository;
        this.reservationRepository = reservationRepository;
        this.customerRepository = customerRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.goodsReceiptRepository = goodsReceiptRepository;
        this.expenseRepository = expenseRepository;
        this.kitchenTicketRepository = kitchenTicketRepository;
        this.barTicketRepository = barTicketRepository;
        this.cashRegisterRepository = cashRegisterRepository;
        this.supplierRepository = supplierRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.tableSessionRepository = tableSessionRepository;
    }

    public synchronized String orderNumber() {
        long n = orderRepository.count() + 1;
        String candidate = "B9/ORD/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        while (orderRepository.findByOrderNumber(candidate).isPresent()) {
            n++;
            candidate = "B9/ORD/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String invoiceNumber() {
        long n = invoiceRepository.count() + 1;
        String candidate = "B9/INV/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        while (invoiceRepository.findByInvoiceNumber(candidate).isPresent()) {
            n++;
            candidate = "B9/INV/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String reservationReference() {
        long n = reservationRepository.count() + 1;
        String candidate = "B9/RES/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        while (reservationRepository.findByReferenceNumber(candidate).isPresent()) {
            n++;
            candidate = "B9/RES/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String customerCode() {
        long n = customerRepository.count() + 1;
        String candidate = "B9C-" + String.format("%04d", n);
        while (customerRepository.findByCustomerCode(candidate).isPresent()) {
            n++;
            candidate = "B9C-" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String paymentReference() {
        long n = paymentRepository.count() + 1;
        String candidate = "B9/PAY/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%05d", n);
        while (paymentRepository.findByPaymentReference(candidate).isPresent()) {
            n++;
            candidate = "B9/PAY/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%05d", n);
        }
        return candidate;
    }

    public synchronized String refundReference() {
        long n = refundRepository.count() + 1;
        return "B9/RFD/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
    }

    public synchronized String purchaseOrderNumber() {
        long n = purchaseOrderRepository.count() + 1;
        String candidate = "B9/PO/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        while (purchaseOrderRepository.findByPoNumber(candidate).isPresent()) {
            n++;
            candidate = "B9/PO/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String goodsReceiptNumber() {
        long n = goodsReceiptRepository.count() + 1;
        String candidate = "B9/GRN/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        while (goodsReceiptRepository.findByReceiptNumber(candidate).isPresent()) {
            n++;
            candidate = "B9/GRN/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String expenseNumber() {
        long n = expenseRepository.count() + 1;
        return "B9/EXP/" + LocalDate.now().format(DATE_KEY) + "/" + String.format("%04d", n);
    }

    public synchronized String kitchenTicketNumber() {
        long n = kitchenTicketRepository.count() + 1;
        String candidate = "B9K-" + LocalDate.now().format(DATE_KEY) + "-" + String.format("%04d", n);
        while (kitchenTicketRepository.findByTicketNumber(candidate).isPresent()) {
            n++;
            candidate = "B9K-" + LocalDate.now().format(DATE_KEY) + "-" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String barTicketNumber() {
        long n = barTicketRepository.count() + 1;
        String candidate = "B9B-" + LocalDate.now().format(DATE_KEY) + "-" + String.format("%04d", n);
        while (barTicketRepository.findByTicketNumber(candidate).isPresent()) {
            n++;
            candidate = "B9B-" + LocalDate.now().format(DATE_KEY) + "-" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String cashRegisterCode() {
        long n = cashRegisterRepository.count() + 1;
        String candidate = "B9-REG-" + LocalDate.now().format(DATE_KEY) + "-" + String.format("%02d", n);
        while (cashRegisterRepository.findByRegisterCode(candidate).isPresent()) {
            n++;
            candidate = "B9-REG-" + LocalDate.now().format(DATE_KEY) + "-" + String.format("%02d", n);
        }
        return candidate;
    }

    public synchronized String supplierCode() {
        long n = supplierRepository.count() + 1;
        String candidate = "SUP-" + String.format("%04d", n);
        while (supplierRepository.findBySupplierCode(candidate).isPresent()) {
            n++;
            candidate = "SUP-" + String.format("%04d", n);
        }
        return candidate;
    }

    public synchronized String inventorySku(String prefix) {
        long n = inventoryItemRepository.count() + 1;
        return prefix.toUpperCase() + "-" + String.format("%05d", n);
    }

    public synchronized String tableSessionRef() {
        long n = tableSessionRepository.count() + 1;
        return "B9S-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + "-" + String.format("%04d", n);
    }
}
