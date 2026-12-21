package com.b9lounge.service;

import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Reporting & analytics engine. Every figure is computed from live transactional tables —
 * no hard-coded KPIs. Supports CSV, Excel (XLSX via Apache POI) and PDF export payloads.
 */
@Service
public class ReportService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final ExpenseRepository expenseRepository;
    private final ReservationRepository reservationRepository;
    private final TableSessionRepository sessionRepository;
    private final RestaurantTableRepository tableRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final CustomerRepository customerRepository;
    private final CustomerFeedbackRepository feedbackRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierRepository supplierRepository;
    private final QrVerificationLogRepository qrVerificationLogRepository;
    private final MenuItemRepository menuItemRepository;
    private final CashRegisterRepository cashRegisterRepository;
    private final SettingsService settings;

    public ReportService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                         InvoiceRepository invoiceRepository, PaymentRepository paymentRepository,
                         RefundRepository refundRepository, ExpenseRepository expenseRepository,
                         ReservationRepository reservationRepository, TableSessionRepository sessionRepository,
                         RestaurantTableRepository tableRepository, InventoryItemRepository inventoryItemRepository,
                         CustomerRepository customerRepository, CustomerFeedbackRepository feedbackRepository,
                         PurchaseOrderRepository purchaseOrderRepository, SupplierRepository supplierRepository,
                         QrVerificationLogRepository qrVerificationLogRepository, MenuItemRepository menuItemRepository,
                         CashRegisterRepository cashRegisterRepository, SettingsService settings) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.expenseRepository = expenseRepository;
        this.reservationRepository = reservationRepository;
        this.sessionRepository = sessionRepository;
        this.tableRepository = tableRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.customerRepository = customerRepository;
        this.feedbackRepository = feedbackRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierRepository = supplierRepository;
        this.qrVerificationLogRepository = qrVerificationLogRepository;
        this.menuItemRepository = menuItemRepository;
        this.cashRegisterRepository = cashRegisterRepository;
        this.settings = settings;
    }

    // =====================================================================
    // DASHBOARD
    // =====================================================================
    @Transactional(readOnly = true)
    public Map<String, Object> dashboard(LocalDate from, LocalDate to, String role) {
        return dashboard(from, to, role, true);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard(LocalDate from, LocalDate to, String role, boolean includeFinancials) {
        LocalDate startDate = from != null ? from : LocalDate.now();
        LocalDate endDate = to != null ? to : startDate;
        if (endDate.isBefore(startDate)) {
            LocalDate tmp = startDate; startDate = endDate; endDate = tmp;
        }
        LocalDateTime fromDt = startDate.atStartOfDay();
        LocalDateTime toDt = endDate.plusDays(1).atStartOfDay();

        BigDecimal grossSales = Money.scale(nz(orderRepository.sumGrossSales(fromDt, toDt)));
        BigDecimal paidSales = Money.scale(nz(orderRepository.sumPaidSales(fromDt, toDt)));
        BigDecimal discounts = Money.scale(nz(orderRepository.sumDiscounts(fromDt, toDt)));
        BigDecimal taxes = Money.scale(nz(orderRepository.sumTaxes(fromDt, toDt)));
        long orderCount = orderRepository.countSalesOrders(fromDt, toDt);
        long cancelledCount = orderRepository.countByPlacedAtBetweenAndStatus(fromDt, toDt, "CANCELLED");
        BigDecimal avgTicket = orderCount > 0 ? grossSales.divide(BigDecimal.valueOf(orderCount), 2, RoundingMode.HALF_UP) : Money.zero();

        BigDecimal refunds = Money.scale(nz(refundRepository.sumProcessedBetween(fromDt, toDt)));
        BigDecimal expenses = Money.scale(nz(expenseRepository.sumBetween(startDate, endDate)));

        // Payments by mode
        List<Map<String, Object>> paymentMix = new ArrayList<>();
        for (Object[] row : paymentRepository.sumByModeBetween(fromDt, toDt)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("mode", row[0]);
            m.put("amount", Money.scale(nz((BigDecimal) row[1])));
            paymentMix.add(m);
        }

        // Daily trend
        List<Map<String, Object>> trend = new ArrayList<>();
        long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (days > 366) days = 366;
        for (int i = 0; i < days; i++) {
            LocalDate d = startDate.plusDays(i);
            LocalDateTime ds = d.atStartOfDay();
            LocalDateTime de = d.plusDays(1).atStartOfDay();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", d.toString());
            m.put("sales", Money.scale(nz(orderRepository.sumPaidSales(ds, de))));
            m.put("orders", orderRepository.countSalesOrders(ds, de));
            trend.add(m);
        }

        // Best sellers
        List<Map<String, Object>> bestSellers = new ArrayList<>();
        for (Object[] row : orderItemRepository.bestSellers(fromDt, toDt)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("menuItemId", row[0]);
            m.put("name", row[1]);
            m.put("quantity", row[2]);
            m.put("revenue", Money.scale(nz((BigDecimal) row[3])));
            bestSellers.add(m);
            if (bestSellers.size() >= 10) break;
        }

        // Revenue by station (kitchen vs bar)
        List<Map<String, Object>> stationSplit = new ArrayList<>();
        for (Object[] row : orderItemRepository.revenueByStation(fromDt, toDt)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("station", row[0]);
            m.put("revenue", Money.scale(nz((BigDecimal) row[1])));
            stationSplit.add(m);
        }

        // Floor stats
        long totalTables = tableRepository.countByIsActiveTrue();
        long occupiedTables = orderRepository.findOccupiedTableIds().size();
        long activeSessions = sessionRepository.findByStatus("ACTIVE").stream()
                .filter(s -> s.getExpiresAt() != null && s.getExpiresAt().isAfter(LocalDateTime.now())).count();

        // Reservations today
        long todayReservations = reservationRepository.countByReservationDate(LocalDate.now());
        long upcomingReservations = reservationRepository.countByStatusAndDateRange("CONFIRMED", LocalDate.now(), LocalDate.now().plusDays(7));

        // Inventory
        long lowStockCount = inventoryItemRepository.findLowStock().size();
        BigDecimal stockValue = Money.scale(nz(inventoryItemRepository.sumStockValuation()));

        // Customers
        long totalCustomers = customerRepository.count();
        long vipCustomers = customerRepository.findByIsVipTrue().size();

        // Feedback
        long feedbackTotal = feedbackRepository.count();
        long openComplaints = feedbackRepository.countByStatus("OPEN");

        // Orders live counts
        long liveKitchen = orderRepository.countByPlacedAtBetweenAndStatus(fromDt, toDt, "PREPARING");
        long openOrders = orderRepository.findWithPendingPayments().size();

        // QR verifications (security)
        long qrSuccess = qrVerificationLogRepository.countByResultAndCreatedAtAfter("SUCCESS", fromDt);
        long qrDenied = qrVerificationLogRepository.countByResultAndCreatedAtAfter("DENIED", fromDt);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("role", role);
        resp.put("range", Map.of("from", startDate.toString(), "to", endDate.toString()));
        Map<String, Object> kpis = new LinkedHashMap<>();
        if (includeFinancials) {
        kpis.put("grossSales", grossSales);
        kpis.put("paidSales", paidSales);
        kpis.put("netSales", Money.scale(grossSales.subtract(refunds)));
        kpis.put("orderCount", orderCount);
        kpis.put("cancelledOrders", cancelledCount);
        kpis.put("avgTicket", avgTicket);
        kpis.put("discounts", discounts);
        kpis.put("taxes", taxes);
        kpis.put("refunds", refunds);
        kpis.put("expenses", expenses);
        kpis.put("grossProfitEstimate", Money.scale(grossSales.subtract(expenses).subtract(refunds)));
        }
        resp.put("kpis", kpis);
        if (includeFinancials) {
            resp.put("paymentMix", paymentMix);
            resp.put("salesTrend", trend);
            resp.put("bestSellers", bestSellers);
            resp.put("stationSplit", stationSplit);
        } else {
            resp.put("paymentMix", List.of());
            resp.put("salesTrend", List.of());
            resp.put("bestSellers", List.of());
            resp.put("stationSplit", List.of());
        }
        Map<String, Object> ops = new LinkedHashMap<>();
        ops.put("totalTables", totalTables);
        ops.put("occupiedTables", occupiedTables);
        ops.put("availableTables", Math.max(0, totalTables - occupiedTables));
        ops.put("occupancyPercent", totalTables > 0 ? Math.round((double) occupiedTables / totalTables * 100) : 0);
        ops.put("activeSessions", activeSessions);
        ops.put("todayReservations", todayReservations);
        ops.put("upcomingReservations", upcomingReservations);
        ops.put("openOrders", openOrders);
        ops.put("liveKitchen", liveKitchen);
        resp.put("operations", ops);
        resp.put("inventory", Map.of("lowStockCount", lowStockCount, "stockValue", stockValue));
        resp.put("customers", Map.of("total", totalCustomers, "vip", vipCustomers));
        resp.put("feedback", Map.of("total", feedbackTotal, "openComplaints", openComplaints));
        resp.put("qrSecurity", Map.of("verificationsSuccess", qrSuccess, "verificationsDenied", qrDenied));
        resp.put("generatedAt", LocalDateTime.now().toString());
        return resp;
    }

    // =====================================================================
    // REPORT TABLES
    // =====================================================================
    public record ReportTable(String title, List<String> headers, List<List<String>> rows) {
    }

    @Transactional(readOnly = true)
    public ReportTable salesReport(LocalDate from, LocalDate to) {
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.plusDays(1).atStartOfDay();
        List<Order> orders = orderRepository.findByPlacedAtBetween(fromDt, toDt);
        List<String> headers = List.of("Order No", "Type", "Status", "Payment", "Subtotal", "Discount", "Tax", "Total", "Placed At");
        List<List<String>> rows = new ArrayList<>();
        for (Order o : orders) {
            if ("CANCELLED".equals(o.getStatus())) continue;
            rows.add(List.of(o.getOrderNumber(), String.valueOf(o.getOrderType()), String.valueOf(o.getStatus()),
                    String.valueOf(o.getPaymentStatus()), str(o.getSubtotal()), str(o.getDiscountTotal()),
                    str(Money.scale(nz(o.getCgstTotal()).add(nz(o.getSgstTotal())))), str(o.getTotalAmount()),
                    o.getPlacedAt() != null ? o.getPlacedAt().toString() : ""));
        }
        return new ReportTable("Sales Report " + from + " to " + to, headers, rows);
    }

    @Transactional(readOnly = true)
    public ReportTable itemSalesReport(LocalDate from, LocalDate to) {
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.plusDays(1).atStartOfDay();
        List<String> headers = List.of("Item", "Quantity Sold", "Revenue");
        List<List<String>> rows = new ArrayList<>();
        for (Object[] r : orderItemRepository.bestSellers(fromDt, toDt)) {
            rows.add(List.of(String.valueOf(r[1]), String.valueOf(r[2]), str((BigDecimal) r[3])));
        }
        return new ReportTable("Item Sales Report " + from + " to " + to, headers, rows);
    }

    @Transactional(readOnly = true)
    public ReportTable taxReport(LocalDate from, LocalDate to) {
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.plusDays(1).atStartOfDay();
        List<String> headers = List.of("Tax Category Code", "Item", "Quantity", "Tax Rate %", "Tax Amount");
        List<List<String>> rows = new ArrayList<>();
        for (Order o : orderRepository.findByPlacedAtBetween(fromDt, toDt)) {
            if ("CANCELLED".equals(o.getStatus())) continue;
            for (OrderItem i : orderItemRepository.findByOrderIdOrderByIdAsc(o.getId())) {
                if ("CANCELLED".equals(i.getStatus())) continue;
                rows.add(List.of(String.valueOf(i.getTaxCategoryCode()), String.valueOf(i.getItemName()),
                        String.valueOf(i.getQuantity()), str(i.getTaxRatePercent()), str(i.getTaxAmount())));
            }
        }
        return new ReportTable("GST / Tax Report " + from + " to " + to, headers, rows);
    }

    @Transactional(readOnly = true)
    public ReportTable paymentReport(LocalDate from, LocalDate to) {
        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDt = to.plusDays(1).atStartOfDay();
        List<String> headers = List.of("Payment Ref", "Mode", "Status", "Verified", "Amount", "Paid At");
        List<List<String>> rows = new ArrayList<>();
        for (Payment p : paymentRepository.findByPaidAtBetween(fromDt, toDt)) {
            rows.add(List.of(String.valueOf(p.getPaymentReference()), String.valueOf(p.getPaymentMode()),
                    String.valueOf(p.getStatus()), String.valueOf(p.getIsVerified()), str(p.getAmount()),
                    p.getPaidAt() != null ? p.getPaidAt().toString() : ""));
        }
        return new ReportTable("Payment Reconciliation " + from + " to " + to, headers, rows);
    }

    @Transactional(readOnly = true)
    public ReportTable inventoryReport() {
        List<String> headers = List.of("SKU", "Name", "Category", "Area", "Unit", "Current Stock", "Reorder Level", "Unit Cost", "Stock Value");
        List<List<String>> rows = new ArrayList<>();
        for (InventoryItem i : inventoryItemRepository.findByIsActiveTrueOrderByNameAsc()) {
            rows.add(List.of(String.valueOf(i.getSku()), String.valueOf(i.getName()), String.valueOf(i.getCategory()),
                    String.valueOf(i.getStorageArea()), String.valueOf(i.getUnit()), String.valueOf(i.getCurrentStock()),
                    String.valueOf(i.getReorderLevel()), str(i.getUnitCost()), str(Money.scale(nz(i.getCurrentStock()).multiply(nz(i.getUnitCost()))))));
        }
        return new ReportTable("Inventory Stock Report", headers, rows);
    }

    @Transactional(readOnly = true)
    public ReportTable expenseReport(LocalDate from, LocalDate to) {
        List<String> headers = List.of("Expense No", "Category", "Description", "Mode", "Amount", "Date");
        List<List<String>> rows = new ArrayList<>();
        for (Expense e : expenseRepository.findByExpenseDateBetweenOrderByExpenseDateDesc(from, to)) {
            rows.add(List.of(String.valueOf(e.getExpenseNumber()), String.valueOf(e.getCategory()),
                    String.valueOf(e.getDescription()), String.valueOf(e.getPaymentMode()), str(e.getAmount()),
                    e.getExpenseDate() != null ? e.getExpenseDate().toString() : ""));
        }
        return new ReportTable("Expense Report " + from + " to " + to, headers, rows);
    }

    @Transactional(readOnly = true)
    public ReportTable customerReport() {
        List<String> headers = List.of("Code", "Name", "Mobile", "Segment", "Visits", "Total Spend");
        List<List<String>> rows = new ArrayList<>();
        for (Customer c : customerRepository.findAll()) {
            rows.add(List.of(String.valueOf(c.getCustomerCode()), String.valueOf(c.getFullName()), String.valueOf(c.getMobile()),
                    String.valueOf(c.getSegment()), String.valueOf(c.getTotalVisits()), str(c.getTotalSpend())));
        }
        return new ReportTable("Customer Report", headers, rows);
    }

    // =====================================================================
    // EXPORT SERIALISATION
    // =====================================================================
    public static String toCsv(ReportTable table) {
        StringBuilder sb = new StringBuilder();
        sb.append(csvLine(table.headers())).append("\r\n");
        for (List<String> row : table.rows()) {
            sb.append(csvLine(row)).append("\r\n");
        }
        return sb.toString();
    }

    private static String csvLine(List<String> cells) {
        List<String> escaped = new ArrayList<>();
        for (String c : cells) {
            String v = c == null ? "" : c;
            if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
                v = "\"" + v.replace("\"", "\"\"") + "\"";
            }
            escaped.add(v);
        }
        return String.join(",", escaped);
    }

    public static byte[] toXlsx(ReportTable table) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Report");
            CellStyle headerStyle = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);
            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < table.headers().size(); c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(table.headers().get(c));
                cell.setCellStyle(headerStyle);
            }
            int r = 1;
            for (List<String> row : table.rows()) {
                Row sheetRow = sheet.createRow(r++);
                for (int c = 0; c < row.size(); c++) {
                    sheetRow.createCell(c).setCellValue(row.get(c) == null ? "" : row.get(c));
                }
            }
            for (int c = 0; c < table.headers().size(); c++) {
                sheet.autoSizeColumn(c);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to build Excel export", e);
        }
    }

    public static byte[] toPdf(ReportTable table) {
        List<String> lines = new ArrayList<>();
        lines.add(String.join(" | ", table.headers()));
        lines.add("-".repeat(80));
        for (List<String> row : table.rows()) {
            lines.add(String.join(" | ", row.stream().map(v -> v == null ? "" : v).toList()));
        }
        return PdfWriter.build("THE B9 LOUNGE — " + table.title(), lines);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static String str(BigDecimal v) {
        return v == null ? "0.00" : v.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
