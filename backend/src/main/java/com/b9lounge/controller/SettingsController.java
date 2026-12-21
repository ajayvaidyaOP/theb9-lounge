package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.PageResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.service.AuditService;
import com.b9lounge.service.SettingsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class SettingsController {

    private final SettingsService settingsService;
    private final RestaurantSettingRepository settingRepository;
    private final TaxCategoryRepository taxCategoryRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final AuditService auditService;

    public SettingsController(SettingsService settingsService, RestaurantSettingRepository settingRepository,
                              TaxCategoryRepository taxCategoryRepository, NotificationRepository notificationRepository,
                              AuditLogRepository auditLogRepository, LoginHistoryRepository loginHistoryRepository,
                              AuditService auditService) {
        this.settingsService = settingsService;
        this.settingRepository = settingRepository;
        this.taxCategoryRepository = taxCategoryRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.loginHistoryRepository = loginHistoryRepository;
        this.auditService = auditService;
    }

    // =====================================================================
    // PUBLIC CONFIG (branding / restaurant info for login & customer pages)
    // =====================================================================
    @GetMapping("/public/config")
    @PreAuthorize("permitAll()")
    public ApiResponse<Map<String, String>> publicConfig() {
        return ApiResponse.ok(settingsService.publicMap());
    }

    // =====================================================================
    // SETTINGS
    // =====================================================================
    @GetMapping("/settings")
    @PreAuthorize("hasAuthority('PERM_SETTINGS_VIEW')")
    public ApiResponse<List<RestaurantSetting>> listSettings(@RequestParam(required = false) String category) {
        return ApiResponse.ok(category != null && !category.isBlank()
                ? settingRepository.findByCategoryOrderBySettingKeyAsc(category.toUpperCase())
                : settingsService.listAll());
    }

    public record SettingUpdate(@NotBlank String settingKey, String settingValue) {
    }

    @PutMapping("/settings")
    @PreAuthorize("hasAuthority('PERM_SETTINGS_MANAGE')")
    public ApiResponse<Map<String, Object>> updateSettings(@Valid @RequestBody List<SettingUpdate> updates) {
        if (updates == null || updates.isEmpty()) {
            throw ApiException.badRequest("NO_CHANGES", "No settings supplied to update");
        }
        int updated = 0;
        Set<String> touched = new HashSet<>();
        for (SettingUpdate u : updates) {
            settingsService.set(u.settingKey(), u.settingValue(), CurrentUser.id());
            touched.add(u.settingKey());
            updated++;
        }
        auditService.logNow("SETTINGS_UPDATED", "SETTINGS", null, "Updated: " + String.join(", ", touched));
        return ApiResponse.ok("Settings saved", Map.of("updated", updated));
    }

    // =====================================================================
    // TAX CATEGORIES
    // =====================================================================
    @GetMapping("/tax-categories")
    @PreAuthorize("hasAuthority('PERM_SETTINGS_VIEW') or hasAuthority('PERM_MENU_VIEW')")
    public ApiResponse<List<TaxCategory>> listTaxCategories() {
        return ApiResponse.ok(taxCategoryRepository.findAll());
    }

    public record TaxCategoryBody(@NotBlank String code, @NotBlank String name,
                                  @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal ratePercent,
                                  String appliesTo, Boolean isInclusive, Boolean isActive) {
    }

    @PostMapping("/tax-categories")
    @PreAuthorize("hasAuthority('PERM_SETTINGS_MANAGE')")
    public ApiResponse<TaxCategory> createTaxCategory(@Valid @RequestBody TaxCategoryBody body) {
        if (taxCategoryRepository.findByCode(body.code().trim().toUpperCase()).isPresent()) {
            throw ApiException.conflict("TAX_CODE_EXISTS", "A tax category with this code already exists");
        }
        TaxCategory tc = new TaxCategory();
        tc.setCode(body.code().trim().toUpperCase());
        tc.setName(body.name().trim());
        tc.setRatePercent(body.ratePercent());
        tc.setAppliesTo(body.appliesTo() != null ? body.appliesTo().toUpperCase() : "FOOD");
        tc.setIsInclusive(Boolean.TRUE.equals(body.isInclusive()));
        tc.setIsActive(body.isActive() == null || body.isActive());
        return ApiResponse.ok("Tax category created", taxCategoryRepository.save(tc));
    }

    @PutMapping("/tax-categories/{id}")
    @PreAuthorize("hasAuthority('PERM_SETTINGS_MANAGE')")
    public ApiResponse<TaxCategory> updateTaxCategory(@PathVariable Long id, @RequestBody TaxCategoryBody body) {
        TaxCategory tc = taxCategoryRepository.findById(id).orElseThrow(() -> ApiException.notFound("TAX_NOT_FOUND", "Tax category not found"));
        if (body.name() != null && !body.name().isBlank()) tc.setName(body.name().trim());
        if (body.ratePercent() != null) tc.setRatePercent(body.ratePercent());
        if (body.appliesTo() != null) tc.setAppliesTo(body.appliesTo().toUpperCase());
        if (body.isInclusive() != null) tc.setIsInclusive(body.isInclusive());
        if (body.isActive() != null) tc.setIsActive(body.isActive());
        return ApiResponse.ok("Tax category updated", taxCategoryRepository.save(tc));
    }

    // =====================================================================
    // NOTIFICATIONS
    // =====================================================================
    @GetMapping("/notifications")
    @PreAuthorize("hasAuthority('PERM_NOTIFICATION_VIEW')")
    public ApiResponse<Map<String, Object>> notifications(@RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "25") int size) {
        var user = CurrentUser.get();
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        var list = notificationRepository.findForUser(user.getRoleCode(), user.getId(), pageable);
        long unread = notificationRepository.countUnreadForUser(user.getRoleCode(), user.getId());
        return ApiResponse.ok(Map.of("content", list, "unread", unread));
    }

    @PostMapping("/notifications/{id}/read")
    @PreAuthorize("hasAuthority('PERM_NOTIFICATION_VIEW')")
    public ApiResponse<Void> markNotificationRead(@PathVariable Long id) {
        Notification n = notificationRepository.findById(id).orElseThrow(() -> ApiException.notFound("NOTIFICATION_NOT_FOUND", "Notification not found"));
        n.setIsRead(true);
        n.setReadAt(java.time.LocalDateTime.now());
        notificationRepository.save(n);
        return ApiResponse.ok("Marked as read", null);
    }

    @PostMapping("/notifications/read-all")
    @PreAuthorize("hasAuthority('PERM_NOTIFICATION_VIEW')")
    public ApiResponse<Void> markAllRead() {
        var user = CurrentUser.get();
        for (Notification n : notificationRepository.findForUser(user.getRoleCode(), user.getId(), PageRequest.of(0, 500))) {
            if (!Boolean.TRUE.equals(n.getIsRead())) {
                n.setIsRead(true);
                n.setReadAt(java.time.LocalDateTime.now());
                notificationRepository.save(n);
            }
        }
        return ApiResponse.ok("All notifications marked read", null);
    }

    // =====================================================================
    // AUDIT LOGS & LOGIN HISTORY
    // =====================================================================
    @GetMapping("/audit-logs")
    @PreAuthorize("hasAuthority('PERM_AUDIT_VIEW')")
    public ApiResponse<PageResponse<AuditLog>> auditLogs(@RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "25") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(PageResponse.from(auditLogRepository.findAll(pageable), l -> l));
    }

    @GetMapping("/login-history")
    @PreAuthorize("hasAuthority('PERM_AUDIT_VIEW')")
    public ApiResponse<PageResponse<LoginHistory>> loginHistory(@RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "25") int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200));
        return ApiResponse.ok(PageResponse.from(loginHistoryRepository.findAllByOrderByCreatedAtDesc(pageable), l -> l));
    }
}
