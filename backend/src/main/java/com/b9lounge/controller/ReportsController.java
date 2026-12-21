package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.security.AuthUser;
import com.b9lounge.service.ReportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ReportsController {

    private final ReportService reportService;

    public ReportsController(ReportService reportService) {
        this.reportService = reportService;
    }

    // =====================================================================
    // DASHBOARD
    // =====================================================================
    @GetMapping("/dashboard")
    @PreAuthorize("hasAuthority('PERM_DASHBOARD_VIEW')")
    public ApiResponse<Map<String, Object>> dashboard(@RequestParam(required = false) String from,
                                                      @RequestParam(required = false) String to) {
        AuthUser user = CurrentUser.get();
        LocalDate fromDate = from != null && !from.isBlank() ? LocalDate.parse(from) : LocalDate.now();
        LocalDate toDate = to != null && !to.isBlank() ? LocalDate.parse(to) : fromDate;
        boolean includeFinancials = user.hasPermission("REPORT_VIEW") || user.hasPermission("ANALYTICS_VIEW");
        return ApiResponse.ok(reportService.dashboard(fromDate, toDate, user.getRoleCode(), includeFinancials));
    }

    // =====================================================================
    // REPORTS (JSON + export)
    // =====================================================================
    @GetMapping("/reports/{type}")
    @PreAuthorize("hasAuthority('PERM_REPORT_VIEW') or hasAuthority('PERM_ANALYTICS_VIEW')")
    public ApiResponse<ReportService.ReportTable> report(@PathVariable String type,
                                                         @RequestParam(required = false) String from,
                                                         @RequestParam(required = false) String to) {
        return ApiResponse.ok(buildReport(type, from, to));
    }

    @GetMapping("/reports/{type}/export")
    @PreAuthorize("hasAuthority('PERM_REPORT_VIEW') or hasAuthority('PERM_ANALYTICS_VIEW')")
    public ResponseEntity<byte[]> export(@PathVariable String type,
                                         @RequestParam(required = false) String from,
                                         @RequestParam(required = false) String to,
                                         @RequestParam(defaultValue = "csv") String format) {
        ReportService.ReportTable table = buildReport(type, from, to);
        String fmt = format.toLowerCase();
        byte[] body;
        String contentType;
        String ext;
        switch (fmt) {
            case "xlsx", "excel" -> { body = ReportService.toXlsx(table); contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; ext = "xlsx"; }
            case "pdf" -> { body = ReportService.toPdf(table); contentType = MediaType.APPLICATION_PDF_VALUE; ext = "pdf"; }
            case "csv" -> { body = ("\uFEFF" + ReportService.toCsv(table)).getBytes(java.nio.charset.StandardCharsets.UTF_8); contentType = "text/csv; charset=UTF-8"; ext = "csv"; }
            default -> throw ApiException.badRequest("INVALID_FORMAT", "Export format must be csv, xlsx or pdf");
        }
        String filename = type + "_" + LocalDate.now() + "." + ext;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .body(body);
    }

    private ReportService.ReportTable buildReport(String type, String from, String to) {
        LocalDate fromDate = from != null && !from.isBlank() ? LocalDate.parse(from) : LocalDate.now().withDayOfMonth(1);
        LocalDate toDate = to != null && !to.isBlank() ? LocalDate.parse(to) : LocalDate.now();
        return switch (type.toLowerCase()) {
            case "sales" -> reportService.salesReport(fromDate, toDate);
            case "items", "item-sales" -> reportService.itemSalesReport(fromDate, toDate);
            case "tax", "gst" -> reportService.taxReport(fromDate, toDate);
            case "payments", "reconciliation" -> reportService.paymentReport(fromDate, toDate);
            case "inventory", "stock" -> reportService.inventoryReport();
            case "expenses" -> reportService.expenseReport(fromDate, toDate);
            case "customers" -> reportService.customerReport();
            default -> throw ApiException.badRequest("UNKNOWN_REPORT", "Unknown report type: " + type);
        };
    }
}
