package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.security.service.AuthService;
import com.b9lounge.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Customer-facing QR flow (public endpoints) + staff QR management.
 * Public menu is viewable without a session; ordering requires a verified active session.
 */
@RestController
@RequestMapping("/api/v1")
public class QrController {

    private final QrTokenService qrTokenService;
    private final QrVerificationService qrVerificationService;
    private final QrCodeRepository qrCodeRepository;
    private final RestaurantTableRepository tableRepository;
    private final MenuCategoryRepository menuCategoryRepository;
    private final MenuItemRepository menuItemRepository;
    private final MenuVariantRepository variantRepository;
    private final MenuAddonRepository addonRepository;
    private final MenuItemAddonRepository itemAddonRepository;
    private final TableSessionRepository tableSessionRepository;
    private final OrderService orderService;
    private final SettingsService settings;
    private final OrderRepository orderRepository;
    private final QrVerificationLogRepository qrVerificationLogRepository;

    public QrController(QrTokenService qrTokenService, QrVerificationService qrVerificationService,
                        QrCodeRepository qrCodeRepository, RestaurantTableRepository tableRepository,
                        MenuCategoryRepository menuCategoryRepository, MenuItemRepository menuItemRepository,
                        MenuVariantRepository variantRepository, MenuAddonRepository addonRepository,
                        MenuItemAddonRepository itemAddonRepository, TableSessionRepository tableSessionRepository,
                        OrderService orderService, SettingsService settings, OrderRepository orderRepository,
                        QrVerificationLogRepository qrVerificationLogRepository) {
        this.qrTokenService = qrTokenService;
        this.qrVerificationService = qrVerificationService;
        this.qrCodeRepository = qrCodeRepository;
        this.tableRepository = tableRepository;
        this.menuCategoryRepository = menuCategoryRepository;
        this.menuItemRepository = menuItemRepository;
        this.variantRepository = variantRepository;
        this.addonRepository = addonRepository;
        this.itemAddonRepository = itemAddonRepository;
        this.tableSessionRepository = tableSessionRepository;
        this.orderService = orderService;
        this.settings = settings;
        this.orderRepository = orderRepository;
        this.qrVerificationLogRepository = qrVerificationLogRepository;
    }

    // =====================================================================
    // PUBLIC: scan resolution → proof bundle (NO internal IDs exposed)
    // =====================================================================
    @GetMapping("/qr/scan/{tokenId}")
    public ApiResponse<Map<String, Object>> resolveScan(@PathVariable String tokenId) {
        QrCode qr = qrTokenService.requireActiveQr(tokenId);
        if (qr.getExpiresAt() != null && qr.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw ApiException.badRequest("QR_EXPIRED", "This QR code has expired. Please ask our staff.");
        }
        RestaurantTable table = qrTokenService.requireOrderableTable(qr);
        QrTokenService.ProofBundle proof = qrTokenService.issueProof(qr);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("tokenId", proof.tokenId());
        resp.put("window", proof.window());
        resp.put("proof", proof.proof());
        resp.put("expiresAtEpochSeconds", proof.expiresAtEpochSeconds());
        resp.put("orderingEnabled", settings.qrOrderingEnabled() && Boolean.TRUE.equals(table.getQrOrderingEnabled()));
        resp.put("restaurantName", settings.restaurantName());
        resp.put("tableLabel", table.getTableNumber());
        resp.put("requiresLocation", settings.qrGeofenceEnabled());
        resp.put("requiresWifi", settings.qrRequireWifi());
        resp.put("allowStaffCode", settings.qrAllowPinFallback());
        resp.put("sessionMinutes", settings.qrSessionDurationMinutes());
        return ApiResponse.ok(resp);
    }

    public record VerifyBody(@NotBlank String tokenId, @NotBlank String window, @NotBlank String proof,
                             BigDecimal latitude, BigDecimal longitude, String wifiSsid,
                             String deviceFingerprint, String staffCode) {
    }

    @PostMapping("/qr/verify")
    public ApiResponse<Map<String, Object>> verify(@Valid @RequestBody VerifyBody body, HttpServletRequest http) {
        QrVerificationService.VerifyRequest req = new QrVerificationService.VerifyRequest(
                body.tokenId(), body.window(), body.proof(), body.latitude(), body.longitude(),
                body.wifiSsid(), body.deviceFingerprint(), body.staffCode());
        return ApiResponse.ok(qrVerificationService.verify(req, http));
    }

    // =====================================================================
    // PUBLIC: menu (viewable without session; ordering needs a session)
    // =====================================================================
    @GetMapping("/qr/menu")
    public ApiResponse<Map<String, Object>> publicMenu() {
        List<MenuCategory> categories = menuCategoryRepository.findByIsActiveTrueOrderByDisplayOrderAsc();
        List<MenuItem> items = menuItemRepository.findByIsAvailableTrueOrderByCategoryIdAscSortOrderAsc();
        List<MenuAddon> addons = addonRepository.findByIsActiveTrue();
        List<MenuVariant> variants = variantRepository.findAll();
        List<MenuItemAddon> links = itemAddonRepository.findAll();

        Map<Long, List<MenuVariant>> variantsByItem = new HashMap<>();
        for (MenuVariant v : variants) {
            if (Boolean.TRUE.equals(v.getIsActive())) {
                variantsByItem.computeIfAbsent(v.getMenuItemId(), k -> new ArrayList<>()).add(v);
            }
        }
        Map<Long, List<Long>> addonsByItem = new HashMap<>();
        for (MenuItemAddon l : links) {
            addonsByItem.computeIfAbsent(l.getMenuItemId(), k -> new ArrayList<>()).add(l.getAddonId());
        }
        Map<Long, MenuAddon> addonById = new HashMap<>();
        for (MenuAddon a : addons) addonById.put(a.getId(), a);

        List<Map<String, Object>> catList = categories.stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("name", c.getName());
            m.put("slug", c.getSlug());
            m.put("description", c.getDescription());
            m.put("categoryType", c.getCategoryType());
            m.put("isAlcoholic", c.getIsAlcoholic());
            return m;
        }).toList();

        List<Map<String, Object>> itemList = items.stream().map(i -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", i.getId());
            m.put("categoryId", i.getCategoryId());
            m.put("name", i.getName());
            m.put("description", i.getDescription());
            m.put("price", i.getPrice());
            m.put("foodType", i.getFoodType());
            m.put("prepStation", i.getPrepStation());
            m.put("prepTimeMinutes", i.getPrepTimeMinutes());
            m.put("isAlcoholic", i.getIsAlcoholic());
            m.put("alcoholPercent", i.getAlcoholPercent());
            m.put("minAgeRequired", i.getMinAgeRequired());
            m.put("allergens", i.getAllergens());
            m.put("isRecommended", i.getIsRecommended());
            m.put("isBestseller", i.getIsBestseller());
            m.put("variants", variantsByItem.getOrDefault(i.getId(), List.of()).stream().map(v -> Map.of(
                    "id", v.getId(), "name", v.getName(), "price", v.getPrice(), "isDefault", Boolean.TRUE.equals(v.getIsDefault()))).toList());
            m.put("addons", addonsByItem.getOrDefault(i.getId(), List.of()).stream()
                    .map(addonById::get).filter(Objects::nonNull)
                    .map(a -> Map.of("id", a.getId(), "name", a.getName(), "price", a.getPrice())).toList());
            return m;
        }).toList();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("categories", catList);
        resp.put("items", itemList);
        resp.put("legalDrinkingAge", settings.legalDrinkingAge());
        resp.put("alcoholServiceEnabled", settings.alcoholServiceEnabled());
        resp.put("restaurant", settings.publicMap());
        return ApiResponse.ok(resp);
    }

    // =====================================================================
    // CUSTOMER: session validation + order tracking (by opaque session token)
    // =====================================================================
    @GetMapping("/qr/session/validate")
    public ApiResponse<Map<String, Object>> validateSession(@RequestParam String sessionToken) {
        TableSession session = tableSessionRepository.findBySessionTokenHash(AuthService.sha256(sessionToken)).orElse(null);
        if (session == null || !QrVerificationService.sessionValid(session)) {
            throw ApiException.forbidden("SESSION_INVALID", "Your table session has expired or is invalid. Please scan the QR code at your table again.");
        }
        RestaurantTable table = tableRepository.findById(session.getTableId()).orElse(null);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("valid", true);
        resp.put("tableNumber", table != null ? table.getTableNumber() : null);
        resp.put("tableName", table != null ? table.getName() : null);
        resp.put("expiresAt", session.getExpiresAt().toString());
        resp.put("orders", orderRepository.findByTableSessionIdAndStatusIn(session.getId(),
                        List.of("NEW", "ACCEPTED", "PREPARING", "PARTIALLY_READY", "READY", "SERVED", "BILLING_REQUESTED"))
                .stream().map(orderService::toView).toList());
        return ApiResponse.ok(resp);
    }

    @GetMapping("/qr/session/{sessionToken}/orders")
    public ApiResponse<List<?>> sessionOrders(@PathVariable String sessionToken) {
        TableSession session = tableSessionRepository.findBySessionTokenHash(AuthService.sha256(sessionToken))
                .orElseThrow(() -> ApiException.forbidden("SESSION_INVALID", "Invalid session"));
        List<Long> ids = orderRepository.findByTableSessionIdAndStatusIn(session.getId(),
                        List.of("NEW", "ACCEPTED", "PREPARING", "PARTIALLY_READY", "READY", "SERVED", "BILLING_REQUESTED", "COMPLETED"))
                .stream().map(Order::getId).toList();
        return ApiResponse.ok(orderRepository.findAllById(ids).stream().map(orderService::toView).toList());
    }

    // =====================================================================
    // STAFF: QR management
    // =====================================================================
    @PreAuthorize("hasAuthority('PERM_QR_MANAGE')")
    @GetMapping("/admin/qr-codes")
    public ApiResponse<List<Map<String, Object>>> listQrCodes() {
        List<QrCode> codes = qrCodeRepository.findAll();
        Map<Long, RestaurantTable> tables = new HashMap<>();
        for (RestaurantTable t : tableRepository.findAll()) tables.put(t.getId(), t);
        return ApiResponse.ok(codes.stream().sorted((a, b) -> {
            RestaurantTable ta = tables.get(a.getTableId());
            RestaurantTable tb = tables.get(b.getTableId());
            String sa = ta != null ? ta.getTableNumber() : "";
            String sb = tb != null ? tb.getTableNumber() : "";
            return sa.compareToIgnoreCase(sb);
        }).map(qr -> {
            Map<String, Object> m = new LinkedHashMap<>();
            RestaurantTable t = tables.get(qr.getTableId());
            m.put("id", qr.getId());
            m.put("tableId", qr.getTableId());
            m.put("tableNumber", t != null ? t.getTableNumber() : null);
            m.put("sectionId", t != null ? t.getSectionId() : null);
            m.put("tokenId", qr.getTokenId());
            m.put("version", qr.getVersion());
            m.put("tokenGeneration", qr.getTokenGeneration());
            m.put("status", qr.getStatus());
            m.put("label", qr.getLabel());
            m.put("expiresAt", qr.getExpiresAt() != null ? qr.getExpiresAt().toString() : null);
            m.put("revokedAt", qr.getRevokedAt() != null ? qr.getRevokedAt().toString() : null);
            m.put("qrOrderingEnabled", t != null ? t.getQrOrderingEnabled() : null);
            m.put("createdAt", qr.getCreatedAt() != null ? qr.getCreatedAt().toString() : null);
            return m;
        }).toList());
    }

    @PreAuthorize("hasAuthority('PERM_QR_MANAGE')")
    @PostMapping("/admin/qr-codes/table/{tableId}/generate")
    public ApiResponse<Map<String, Object>> generateQr(@PathVariable Long tableId) {
        RestaurantTable table = tableRepository.findById(tableId)
                .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Table not found"));
        List<QrCode> existing = qrCodeRepository.findByTableIdAndStatus(tableId, "ACTIVE");
        Long userId = CurrentUser.id();
        for (QrCode old : existing) {
            old.setStatus("REVOKED");
            old.setRevokedAt(LocalDateTime.now());
            old.setRevokedBy(userId);
            qrCodeRepository.save(old);
        }
        int nextVersion = qrCodeRepository.findByTableIdOrderByVersionDesc(tableId).stream()
                .mapToInt(q -> q.getVersion() == null ? 0 : q.getVersion()).max().orElse(0) + 1;
        QrCode qr = new QrCode();
        qr.setTableId(tableId);
        qr.setTokenId(qrTokenService.newTokenId());
        qr.setVersion(nextVersion);
        qr.setSecretSalt(qrTokenService.newSecret());
        qr.setTokenGeneration(1L);
        qr.setStatus("ACTIVE");
        qr.setLabel("Table " + table.getTableNumber());
        qr.setGeneratedBy(userId);
        qr = qrCodeRepository.save(qr);
        return ApiResponse.ok("QR code generated", Map.of("id", qr.getId(), "tokenId", qr.getTokenId(),
                "version", qr.getVersion(), "tableId", tableId, "tableNumber", table.getTableNumber()));
    }

    @PreAuthorize("hasAuthority('PERM_QR_MANAGE')")
    @PostMapping("/admin/qr-codes/{id}/revoke")
    public ApiResponse<Void> revokeQr(@PathVariable Long id) {
        QrCode qr = qrCodeRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("QR_NOT_FOUND", "QR code not found"));
        qr.setStatus("REVOKED");
        qr.setRevokedAt(LocalDateTime.now());
        qr.setRevokedBy(CurrentUser.id());
        qrCodeRepository.save(qr);
        return ApiResponse.ok("QR code revoked", null);
    }

    @PreAuthorize("hasAuthority('PERM_QR_MANAGE')")
    @PostMapping("/admin/qr-codes/{id}/rotate")
    public ApiResponse<Map<String, Object>> rotateQr(@PathVariable Long id) {
        QrCode qr = qrCodeRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("QR_NOT_FOUND", "QR code not found"));
        qr = qrTokenService.rotateSecret(qr);
        return ApiResponse.ok("QR secret rotated", Map.of("id", qr.getId(),
                "tokenGeneration", qr.getTokenGeneration(), "tokenId", qr.getTokenId()));
    }

    @PreAuthorize("hasAuthority('PERM_QR_MANAGE')")
    @PostMapping("/admin/qr-codes/{id}/status")
    public ApiResponse<Map<String, Object>> toggleQrStatus(@PathVariable Long id, @RequestParam String status) {
        QrCode qr = qrCodeRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("QR_NOT_FOUND", "QR code not found"));
        if (!List.of("ACTIVE", "DISABLED").contains(status.toUpperCase())) {
            throw ApiException.badRequest("INVALID_STATUS", "Status must be ACTIVE or DISABLED");
        }
        qr.setStatus(status.toUpperCase());
        qrCodeRepository.save(qr);
        return ApiResponse.ok("QR status updated", Map.of("id", qr.getId(), "status", qr.getStatus()));
    }

    @PreAuthorize("hasAuthority('PERM_QR_MANAGE')")
    @PostMapping("/admin/tables/{tableId}/staff-code")
    public ApiResponse<Map<String, Object>> issueStaffCode(@PathVariable Long tableId) {
        return ApiResponse.ok(qrVerificationService.issueStaffCode(tableId, CurrentUser.id()));
    }

    @PreAuthorize("hasAuthority('PERM_QR_MANAGE')")
    @GetMapping("/admin/qr-verification-logs")
    public ApiResponse<List<QrVerificationLog>> verificationLogs(@RequestParam(defaultValue = "0") int page,
                                                                 @RequestParam(defaultValue = "50") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(qrVerificationLogRepository.findAll(pageable).getContent());
    }

    @PreAuthorize("hasAuthority('PERM_QR_MANAGE')")
    @GetMapping("/admin/table-sessions")
    public ApiResponse<List<TableSession>> activeSessions() {
        return ApiResponse.ok(tableSessionRepository.findByStatus("ACTIVE"));
    }

    @PreAuthorize("hasAuthority('PERM_TABLE_SESSION_MANAGE')")
    @PostMapping("/admin/table-sessions/{id}/close")
    public ApiResponse<Void> closeSession(@PathVariable Long id, @RequestParam(required = false) String reason) {
        TableSession session = tableSessionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("SESSION_NOT_FOUND", "Session not found"));
        session.setStatus("CLOSED");
        session.setClosedAt(LocalDateTime.now());
        session.setClosedBy(CurrentUser.id());
        session.setCloseReason(reason != null ? reason : "Closed by staff");
        tableSessionRepository.save(session);
        return ApiResponse.ok("Table session closed", null);
    }
}
