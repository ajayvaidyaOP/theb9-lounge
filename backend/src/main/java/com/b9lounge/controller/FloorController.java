package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.service.NotificationService;
import com.b9lounge.service.QrTokenService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class FloorController {

    private final FloorRepository floorRepository;
    private final SectionRepository sectionRepository;
    private final RestaurantTableRepository tableRepository;
    private final OrderRepository orderRepository;
    private final TableSessionRepository sessionRepository;
    private final ReservationRepository reservationRepository;
    private final QrCodeRepository qrCodeRepository;
    private final QrTokenService qrTokenService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public FloorController(FloorRepository floorRepository, SectionRepository sectionRepository,
                           RestaurantTableRepository tableRepository, OrderRepository orderRepository,
                           TableSessionRepository sessionRepository, ReservationRepository reservationRepository,
                           QrCodeRepository qrCodeRepository, QrTokenService qrTokenService,
                           NotificationService notificationService, UserRepository userRepository) {
        this.floorRepository = floorRepository;
        this.sectionRepository = sectionRepository;
        this.tableRepository = tableRepository;
        this.orderRepository = orderRepository;
        this.sessionRepository = sessionRepository;
        this.reservationRepository = reservationRepository;
        this.qrCodeRepository = qrCodeRepository;
        this.qrTokenService = qrTokenService;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    // =====================================================================
    // FLOOR PLAN (live)
    // =====================================================================
    @GetMapping("/floors")
    @PreAuthorize("hasAuthority('PERM_FLOOR_VIEW') or hasAuthority('PERM_RESERVATION_VIEW')")
    public ApiResponse<List<Floor>> listFloors() {
        return ApiResponse.ok(floorRepository.findAllByOrderByDisplayOrderAsc());
    }

    public record FloorBody(@NotBlank String name, String description, Integer displayOrder, Boolean isActive) {
    }

    @PostMapping("/floors")
    @PreAuthorize("hasAuthority('PERM_FLOOR_MANAGE')")
    public ApiResponse<Floor> createFloor(@Valid @RequestBody FloorBody body) {
        if (floorRepository.existsByNameIgnoreCase(body.name().trim())) {
            throw ApiException.conflict("FLOOR_EXISTS", "A floor with this name already exists");
        }
        Floor f = new Floor();
        f.setName(body.name().trim());
        f.setDescription(body.description());
        f.setDisplayOrder(body.displayOrder() != null ? body.displayOrder() : 0);
        f.setIsActive(body.isActive() == null || body.isActive());
        return ApiResponse.ok("Floor created", floorRepository.save(f));
    }

    @PutMapping("/floors/{id}")
    @PreAuthorize("hasAuthority('PERM_FLOOR_MANAGE')")
    public ApiResponse<Floor> updateFloor(@PathVariable Long id, @RequestBody FloorBody body) {
        Floor f = floorRepository.findById(id).orElseThrow(() -> ApiException.notFound("FLOOR_NOT_FOUND", "Floor not found"));
        if (body.name() != null && !body.name().isBlank()) {
            String newName = body.name().trim();
            if (!newName.equalsIgnoreCase(f.getName()) && floorRepository.existsByNameIgnoreCase(newName)) {
                throw ApiException.conflict("FLOOR_EXISTS", "A floor with this name already exists");
            }
            f.setName(newName);
        }
        if (body.description() != null) f.setDescription(body.description());
        if (body.displayOrder() != null) f.setDisplayOrder(body.displayOrder());
        if (body.isActive() != null) f.setIsActive(body.isActive());
        return ApiResponse.ok("Floor updated", floorRepository.save(f));
    }

    @DeleteMapping("/floors/{id}")
    @PreAuthorize("hasAuthority('PERM_FLOOR_MANAGE')")
    public ApiResponse<Void> deleteFloor(@PathVariable Long id) {
        Floor f = floorRepository.findById(id).orElseThrow(() -> ApiException.notFound("FLOOR_NOT_FOUND", "Floor not found"));
        if (!tableRepository.findByFloorIdAndIsActiveTrueOrderByTableNumberAsc(id).isEmpty()) {
            throw ApiException.badRequest("FLOOR_HAS_TABLES", "Deactivate or move all tables before deactivating this floor.");
        }
        f.setIsActive(false);
        floorRepository.save(f);
        return ApiResponse.ok("Floor deactivated", null);
    }

    public record SectionBody(@NotNull Long floorId, @NotBlank String name, String sectionType, String description,
                              Integer displayOrder, Boolean isActive) {
    }

    @PostMapping("/sections")
    @PreAuthorize("hasAuthority('PERM_FLOOR_MANAGE')")
    public ApiResponse<Section> createSection(@Valid @RequestBody SectionBody body) {
        floorRepository.findById(body.floorId()).orElseThrow(() -> ApiException.notFound("FLOOR_NOT_FOUND", "Floor not found"));
        if (sectionRepository.existsByFloorIdAndNameIgnoreCase(body.floorId(), body.name().trim())) {
            throw ApiException.conflict("SECTION_EXISTS", "A section with this name already exists on this floor");
        }
        Section s = new Section();
        s.setFloorId(body.floorId());
        s.setName(body.name().trim());
        s.setSectionType(body.sectionType() != null ? body.sectionType().toUpperCase() : "INDOOR");
        s.setDescription(body.description());
        s.setDisplayOrder(body.displayOrder() != null ? body.displayOrder() : 0);
        s.setIsActive(body.isActive() == null || body.isActive());
        return ApiResponse.ok("Section created", sectionRepository.save(s));
    }

    @PutMapping("/sections/{id}")
    @PreAuthorize("hasAuthority('PERM_FLOOR_MANAGE')")
    public ApiResponse<Section> updateSection(@PathVariable Long id, @RequestBody SectionBody body) {
        Section s = sectionRepository.findById(id).orElseThrow(() -> ApiException.notFound("SECTION_NOT_FOUND", "Section not found"));
        if (body.name() != null && !body.name().isBlank()) s.setName(body.name().trim());
        if (body.sectionType() != null) s.setSectionType(body.sectionType().toUpperCase());
        if (body.description() != null) s.setDescription(body.description());
        if (body.displayOrder() != null) s.setDisplayOrder(body.displayOrder());
        if (body.isActive() != null) s.setIsActive(body.isActive());
        if (body.floorId() != null) s.setFloorId(body.floorId());
        return ApiResponse.ok("Section updated", sectionRepository.save(s));
    }

    @GetMapping("/floors/{floorId}/sections")
    @PreAuthorize("hasAuthority('PERM_FLOOR_VIEW') or hasAuthority('PERM_RESERVATION_VIEW')")
    public ApiResponse<List<Section>> sectionsByFloor(@PathVariable Long floorId) {
        return ApiResponse.ok(sectionRepository.findByFloorIdOrderByDisplayOrderAsc(floorId));
    }

    // ---- Floor plan payload: floors + sections + tables with live status ----
    @GetMapping("/floor-plan")
    @PreAuthorize("hasAuthority('PERM_FLOOR_VIEW')")
    public ApiResponse<Map<String, Object>> floorPlan() {
        List<Floor> floors = floorRepository.findAllByOrderByDisplayOrderAsc();
        List<Section> sections = sectionRepository.findAll(org.springframework.data.domain.Sort.by("displayOrder"));
        List<RestaurantTable> tables = tableRepository.findByIsActiveTrueOrderByTableNumberAsc();

        Map<Long, String> tableNumbers = new HashMap<>();
        for (RestaurantTable t : tables) tableNumbers.put(t.getId(), t.getTableNumber());

        // Live occupancy from active orders.
        Map<Long, List<Order>> openOrdersByTable = new HashMap<>();
        for (Order o : orderRepository.findAll()) {
            if (o.getTableId() != null && Set.of("NEW", "ACCEPTED", "PREPARING", "PARTIALLY_READY", "READY", "SERVED", "BILLING_REQUESTED").contains(o.getStatus())) {
                openOrdersByTable.computeIfAbsent(o.getTableId(), k -> new ArrayList<>()).add(o);
            }
        }
        Map<Long, TableSession> activeSessions = new HashMap<>();
        for (TableSession s : sessionRepository.findByStatus("ACTIVE")) {
            if (s.getExpiresAt() != null && s.getExpiresAt().isAfter(LocalDateTime.now())) {
                activeSessions.put(s.getTableId(), s);
            }
        }
        Map<Long, List<Reservation>> todayRes = new HashMap<>();
        for (Reservation r : reservationRepository.findByReservationDateOrderByStartTimeAsc(java.time.LocalDate.now())) {
            if (r.getTableId() != null && Set.of("PENDING", "CONFIRMED", "SEATED").contains(r.getStatus())) {
                todayRes.computeIfAbsent(r.getTableId(), k -> new ArrayList<>()).add(r);
            }
        }
        List<Map<String, Object>> tableViews = tables.stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("tableNumber", t.getTableNumber());
            m.put("name", t.getName());
            m.put("capacity", t.getCapacity());
            m.put("minCapacity", t.getMinCapacity());
            m.put("floorId", t.getFloorId());
            m.put("sectionId", t.getSectionId());
            m.put("tableType", t.getTableType());
            m.put("shape", t.getShape());
            m.put("posX", t.getPosX());
            m.put("posY", t.getPosY());
            m.put("assignedWaiterId", t.getAssignedWaiterId());
            m.put("assignedWaiterName", t.getAssignedWaiterId() != null ? userRepository.findById(t.getAssignedWaiterId()).map(User::getFullName).orElse(null) : null);
            m.put("mergedIntoTableId", t.getMergedIntoTableId());
            m.put("qrOrderingEnabled", t.getQrOrderingEnabled());
            m.put("notes", t.getNotes());
            List<Order> open = openOrdersByTable.getOrDefault(t.getId(), List.of());
            TableSession sess = activeSessions.get(t.getId());
            boolean occupied = !open.isEmpty() || sess != null;
            m.put("occupied", occupied);
            m.put("status", occupied ? (open.stream().anyMatch(o -> o.getStatus().equals("BILLING_REQUESTED")) ? "BILLING" : "OCCUPIED") : "AVAILABLE");
            m.put("openOrders", open.stream().map(o -> Map.of("id", o.getId(), "orderNumber", o.getOrderNumber(),
                    "status", o.getStatus(), "totalAmount", o.getTotalAmount(), "paymentStatus", o.getPaymentStatus())).toList());
            m.put("activeSession", sess != null ? Map.of("id", sess.getId(), "sessionRef", sess.getSessionRef(),
                    "expiresAt", sess.getExpiresAt().toString(), "guests", sess.getGuestCount() == null ? 1 : sess.getGuestCount(),
                    "verificationMethod", sess.getVerificationMethod() == null ? "NONE" : sess.getVerificationMethod()) : null);
            m.put("todayReservations", todayRes.getOrDefault(t.getId(), List.of()).stream().map(r -> Map.of(
                    "id", r.getId(), "referenceNumber", r.getReferenceNumber(), "customerName", r.getCustomerName(),
                    "startTime", r.getStartTime().toString(), "endTime", r.getEndTime().toString(), "status", r.getStatus(),
                    "guestCount", r.getGuestCount())).toList());
            return m;
        }).toList();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("floors", floors);
        resp.put("sections", sections);
        resp.put("tables", tableViews);
        resp.put("stats", Map.of(
                "total", tables.size(),
                "occupied", tableViews.stream().filter(t -> Boolean.TRUE.equals(t.get("occupied"))).count(),
                "available", tableViews.stream().filter(t -> Boolean.FALSE.equals(t.get("occupied"))).count(),
                "capacity", tableRepository.sumActiveCapacity()));
        return ApiResponse.ok(resp);
    }

    public record TableBody(@NotBlank String tableNumber, String name, @Min(1) @Max(50) Integer capacity,
                            @Min(1) Integer minCapacity, @NotNull Long floorId, Long sectionId, String tableType,
                            String shape, Integer posX, Integer posY, Long assignedWaiterId, Boolean qrOrderingEnabled,
                            String notes) {
        public TableBody(String tableNumber, String name, Integer capacity, Long floorId, Long sectionId, String tableType,
                         String shape, Long assignedWaiterId, Boolean qrOrderingEnabled, String notes) {
            this(tableNumber, name, capacity, null, floorId, sectionId, tableType, shape, null, null,
                    assignedWaiterId, qrOrderingEnabled, notes);
        }
    }

    @PostMapping("/tables")
    @PreAuthorize("hasAuthority('PERM_TABLE_MANAGE')")
    public ApiResponse<RestaurantTable> createTable(@Valid @RequestBody TableBody body) {
        if (tableRepository.existsByTableNumberIgnoreCase(body.tableNumber().trim())) {
            throw ApiException.conflict("TABLE_EXISTS", "A table with this number already exists");
        }
        floorRepository.findById(body.floorId()).orElseThrow(() -> ApiException.notFound("FLOOR_NOT_FOUND", "Floor not found"));
        if (body.sectionId() != null) {
            Section sec = sectionRepository.findById(body.sectionId()).orElseThrow(() -> ApiException.notFound("SECTION_NOT_FOUND", "Section not found"));
            if (!sec.getFloorId().equals(body.floorId())) {
                throw ApiException.badRequest("SECTION_FLOOR_MISMATCH", "Selected section does not belong to the chosen floor");
            }
        }
        RestaurantTable t = new RestaurantTable();
        t.setTableNumber(body.tableNumber().trim());
        t.setName(body.name() != null && !body.name().isBlank() ? body.name() : "Table " + body.tableNumber().trim());
        t.setCapacity(body.capacity() != null ? body.capacity() : 4);
        t.setMinCapacity(body.minCapacity() != null ? body.minCapacity() : 1);
        t.setFloorId(body.floorId());
        t.setSectionId(body.sectionId());
        t.setTableType(body.tableType() != null ? body.tableType().toUpperCase() : "STANDARD");
        t.setShape(body.shape() != null ? body.shape().toLowerCase() : "square");
        t.setPosX(body.posX() != null ? body.posX() : 40);
        t.setPosY(body.posY() != null ? body.posY() : 40);
        t.setAssignedWaiterId(body.assignedWaiterId());
        t.setQrOrderingEnabled(body.qrOrderingEnabled() == null || body.qrOrderingEnabled());
        t.setIsActive(true);
        t.setStatus("AVAILABLE");
        t.setNotes(body.notes());
        RestaurantTable saved = tableRepository.save(t);
        notificationService.broadcast("/topic/tables", Map.of("event", "TABLE_CREATED", "tableId", saved.getId()));
        return ApiResponse.ok("Table created", saved);
    }

    @PutMapping("/tables/{id}")
    @PreAuthorize("hasAuthority('PERM_TABLE_MANAGE')")
    public ApiResponse<RestaurantTable> updateTable(@PathVariable Long id, @RequestBody TableBody body) {
        RestaurantTable t = tableRepository.findById(id).orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Table not found"));
        if (body.tableNumber() != null && !body.tableNumber().isBlank()) {
            String newNum = body.tableNumber().trim();
            if (!newNum.equalsIgnoreCase(t.getTableNumber()) && tableRepository.existsByTableNumberIgnoreCase(newNum)) {
                throw ApiException.conflict("TABLE_EXISTS", "A table with this number already exists");
            }
            t.setTableNumber(newNum);
        }
        if (body.name() != null && !body.name().isBlank()) t.setName(body.name());
        if (body.capacity() != null) t.setCapacity(body.capacity());
        if (body.minCapacity() != null) t.setMinCapacity(body.minCapacity());
        if (body.floorId() != null) t.setFloorId(body.floorId());
        if (body.sectionId() != null) t.setSectionId(body.sectionId());
        if (body.tableType() != null) t.setTableType(body.tableType().toUpperCase());
        if (body.shape() != null) t.setShape(body.shape().toLowerCase());
        if (body.posX() != null) t.setPosX(body.posX());
        if (body.posY() != null) t.setPosY(body.posY());
        if (body.assignedWaiterId() != null) t.setAssignedWaiterId(body.assignedWaiterId() == 0 ? null : body.assignedWaiterId());
        if (body.qrOrderingEnabled() != null) t.setQrOrderingEnabled(body.qrOrderingEnabled());
        if (body.notes() != null) t.setNotes(body.notes());
        RestaurantTable saved = tableRepository.save(t);
        notificationService.broadcast("/topic/tables", Map.of("event", "TABLE_UPDATED", "tableId", saved.getId()));
        return ApiResponse.ok("Table updated", saved);
    }

    @DeleteMapping("/tables/{id}")
    @PreAuthorize("hasAuthority('PERM_TABLE_MANAGE')")
    public ApiResponse<Void> deactivateTable(@PathVariable Long id) {
        RestaurantTable t = tableRepository.findById(id).orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Table not found"));
        if (!orderRepository.findByTableIdAndStatusIn(id, List.of("NEW", "ACCEPTED", "PREPARING", "PARTIALLY_READY", "READY", "SERVED", "BILLING_REQUESTED")).isEmpty()) {
            throw ApiException.badRequest("TABLE_HAS_OPEN_ORDERS", "Close all open orders on this table before deactivating it.");
        }
        t.setIsActive(false);
        tableRepository.save(t);
        // Also disable QR ordering at the table level.
        t.setQrOrderingEnabled(false);
        tableRepository.save(t);
        return ApiResponse.ok("Table deactivated", null);
    }

    // ---- Drag & drop layout save (batch positions) ----
    public record LayoutItem(@NotNull Long tableId, @NotNull Integer posX, @NotNull Integer posY, Long sectionId) {
    }

    public record LayoutBody(@jakarta.validation.constraints.NotEmpty List<LayoutItem> tables) {
    }

    @PutMapping("/floor-plan/layout")
    @PreAuthorize("hasAuthority('PERM_FLOOR_MANAGE') or hasAuthority('PERM_TABLE_MANAGE')")
    public ApiResponse<Map<String, Object>> saveLayout(@Valid @RequestBody LayoutBody body) {
        int updated = 0;
        for (LayoutItem item : body.tables()) {
            RestaurantTable t = tableRepository.findById(item.tableId()).orElse(null);
            if (t == null) continue;
            t.setPosX(Math.max(0, Math.min(item.posX(), 2000)));
            t.setPosY(Math.max(0, Math.min(item.posY(), 2000)));
            if (item.sectionId() != null) t.setSectionId(item.sectionId());
            tableRepository.save(t);
            updated++;
        }
        notificationService.broadcast("/topic/tables", Map.of("event", "LAYOUT_UPDATED"));
        return ApiResponse.ok("Layout saved", Map.of("updated", updated));
    }

    // ---- Merge tables ----
    public record MergeTablesBody(@NotNull Long primaryTableId, @NotEmpty List<Long> secondaryTableIds) {
    }

    @PostMapping("/tables/merge")
    @PreAuthorize("hasAuthority('PERM_TABLE_MANAGE')")
    public ApiResponse<Map<String, Object>> mergeTables(@Valid @RequestBody MergeTablesBody body) {
        RestaurantTable primary = tableRepository.findById(body.primaryTableId())
                .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Primary table not found"));
        if (body.secondaryTableIds().contains(primary.getId())) {
            throw ApiException.badRequest("INVALID_MERGE", "Primary table cannot also be a secondary table");
        }
        int capacity = primary.getCapacity() == null ? 0 : primary.getCapacity();
        List<RestaurantTable> merged = new ArrayList<>();
        for (Long sid : body.secondaryTableIds()) {
            RestaurantTable sec = tableRepository.findById(sid).orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Table not found: " + sid));
            if (sec.getMergedIntoTableId() != null) {
                throw ApiException.badRequest("ALREADY_MERGED", "Table " + sec.getTableNumber() + " is already merged");
            }
            if (!orderRepository.findByTableIdAndStatusIn(sid, List.of("NEW", "ACCEPTED", "PREPARING", "PARTIALLY_READY", "READY", "SERVED", "BILLING_REQUESTED")).isEmpty()) {
                throw ApiException.badRequest("TABLE_HAS_OPEN_ORDERS", "Table " + sec.getTableNumber() + " has open orders and cannot be merged now");
            }
            sec.setMergedIntoTableId(primary.getId());
            sec.setStatus("MERGED");
            tableRepository.save(sec);
            capacity += sec.getCapacity() == null ? 0 : sec.getCapacity();
            merged.add(sec);
        }
        primary.setCapacity(capacity);
        tableRepository.save(primary);
        notificationService.broadcast("/topic/tables", Map.of("event", "TABLE_UPDATED", "tableId", primary.getId()));
        return ApiResponse.ok("Tables merged into " + primary.getTableNumber(),
                Map.of("primaryTableId", primary.getId(), "capacity", capacity,
                        "mergedTables", merged.stream().map(RestaurantTable::getTableNumber).toList()));
    }

    @PostMapping("/tables/{primaryTableId}/unmerge")
    @PreAuthorize("hasAuthority('PERM_TABLE_MANAGE')")
    public ApiResponse<Map<String, Object>> unmergeTables(@PathVariable Long primaryTableId) {
        RestaurantTable primary = tableRepository.findById(primaryTableId)
                .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Primary table not found"));
        List<RestaurantTable> children = tableRepository.findMergedChildren(primaryTableId);
        int capacity = 0;
        for (RestaurantTable child : children) {
            child.setMergedIntoTableId(null);
            child.setStatus("AVAILABLE");
            tableRepository.save(child);
            capacity += child.getCapacity() == null ? 0 : child.getCapacity();
        }
        if (primary.getCapacity() != null) {
            primary.setCapacity(Math.max(1, primary.getCapacity() - capacity));
            tableRepository.save(primary);
        }
        notificationService.broadcast("/topic/tables", Map.of("event", "TABLE_UPDATED", "tableId", primaryTableId));
        return ApiResponse.ok("Tables unmerged", Map.of("released", children.stream().map(RestaurantTable::getTableNumber).toList()));
    }
}
