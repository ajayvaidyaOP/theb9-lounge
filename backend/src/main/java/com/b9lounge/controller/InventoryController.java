package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.PageResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.service.InventoryService;
import com.b9lounge.service.Money;
import com.b9lounge.service.SequenceService;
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
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class InventoryController {

    private final InventoryItemRepository itemRepository;
    private final StockBatchRepository batchRepository;
    private final StockMovementRepository movementRepository;
    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseOrderItemRepository purchaseOrderItemRepository;
    private final GoodsReceiptRepository goodsReceiptRepository;
    private final GoodsReceiptItemRepository goodsReceiptItemRepository;
    private final SupplierPaymentRepository supplierPaymentRepository;
    private final InventoryService inventoryService;
    private final SequenceService sequenceService;

    public InventoryController(InventoryItemRepository itemRepository, StockBatchRepository batchRepository,
                               StockMovementRepository movementRepository, SupplierRepository supplierRepository,
                               PurchaseOrderRepository purchaseOrderRepository, PurchaseOrderItemRepository purchaseOrderItemRepository,
                               GoodsReceiptRepository goodsReceiptRepository, GoodsReceiptItemRepository goodsReceiptItemRepository,
                               SupplierPaymentRepository supplierPaymentRepository, InventoryService inventoryService,
                               SequenceService sequenceService) {
        this.itemRepository = itemRepository;
        this.batchRepository = batchRepository;
        this.movementRepository = movementRepository;
        this.supplierRepository = supplierRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.purchaseOrderItemRepository = purchaseOrderItemRepository;
        this.goodsReceiptRepository = goodsReceiptRepository;
        this.goodsReceiptItemRepository = goodsReceiptItemRepository;
        this.supplierPaymentRepository = supplierPaymentRepository;
        this.inventoryService = inventoryService;
        this.sequenceService = sequenceService;
    }

    // =====================================================================
    // INVENTORY ITEMS
    // =====================================================================
    @GetMapping("/inventory/items")
    @PreAuthorize("hasAuthority('PERM_INVENTORY_VIEW')")
    public ApiResponse<Map<String, Object>> listItems(@RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "25") int size,
                                                      @RequestParam(required = false) String q,
                                                      @RequestParam(required = false) String category,
                                                      @RequestParam(required = false) String storageArea,
                                                      @RequestParam(required = false) Boolean lowStockOnly) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(Sort.Direction.ASC, "name"));
        Specification<InventoryItem> spec = (root, query, cb) -> cb.conjunction();
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(cb.like(cb.lower(root.get("name")), like), cb.like(cb.lower(root.get("sku")), like)));
        }
        if (category != null && !category.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("category"), category));
        }
        if (storageArea != null && !storageArea.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("storageArea"), storageArea.toUpperCase()));
        }
        if (Boolean.TRUE.equals(lowStockOnly)) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("currentStock"), root.get("reorderLevel")));
        }
        Page<InventoryItem> result = itemRepository.findAll(spec, pageable);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("content", result.getContent());
        resp.put("page", result.getNumber());
        resp.put("size", result.getSize());
        resp.put("totalElements", result.getTotalElements());
        resp.put("totalPages", result.getTotalPages());
        resp.put("totalStockValue", itemRepository.sumStockValuation());
        resp.put("kitchenValue", itemRepository.sumStockValuationByArea("KITCHEN"));
        resp.put("barValue", itemRepository.sumStockValuationByArea("BAR"));
        resp.put("lowStockCount", itemRepository.findLowStock().size());
        return ApiResponse.ok(resp);
    }

    @GetMapping("/inventory/items/{id}")
    @PreAuthorize("hasAuthority('PERM_INVENTORY_VIEW')")
    public ApiResponse<Map<String, Object>> getItem(@PathVariable Long id) {
        InventoryItem item = itemRepository.findById(id).orElseThrow(() -> ApiException.notFound("INVENTORY_ITEM_NOT_FOUND", "Inventory item not found"));
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("item", item);
        resp.put("batches", batchRepository.findByInventoryItemIdOrderByExpiryDateAsc(id));
        resp.put("recentMovements", movementRepository.findByInventoryItemIdOrderByCreatedAtDesc(id, PageRequest.of(0, 30)).getContent());
        return ApiResponse.ok(resp);
    }

    public record InventoryItemBody(@NotBlank String name, String category, @NotBlank String storageArea,
                                    @NotBlank String unit, @DecimalMin("0.00") BigDecimal reorderLevel,
                                    @DecimalMin("0.00") BigDecimal unitCost, Boolean isActive, String notes) {
    }

    @PostMapping("/inventory/items")
    @PreAuthorize("hasAuthority('PERM_INVENTORY_MANAGE')")
    public ApiResponse<InventoryItem> createItem(@Valid @RequestBody InventoryItemBody body) {
        String area = body.storageArea().toUpperCase();
        if (!Set.of("KITCHEN", "BAR", "GENERAL").contains(area)) {
            throw ApiException.badRequest("INVALID_STORAGE_AREA", "Storage area must be KITCHEN, BAR or GENERAL");
        }
        InventoryItem item = new InventoryItem();
        item.setSku(sequenceService.inventorySku(area.substring(0, 1)));
        item.setName(body.name().trim());
        item.setCategory(body.category() != null ? body.category() : "OTHER");
        item.setStorageArea(area);
        item.setUnit(body.unit());
        item.setCurrentStock(BigDecimal.ZERO);
        item.setReorderLevel(body.reorderLevel() != null ? body.reorderLevel() : BigDecimal.ZERO);
        item.setUnitCost(body.unitCost() != null ? body.unitCost() : BigDecimal.ZERO);
        item.setIsActive(body.isActive() == null || body.isActive());
        item.setNotes(body.notes());
        return ApiResponse.ok("Inventory item created", itemRepository.save(item));
    }

    @PutMapping("/inventory/items/{id}")
    @PreAuthorize("hasAuthority('PERM_INVENTORY_MANAGE')")
    public ApiResponse<InventoryItem> updateItem(@PathVariable Long id, @RequestBody InventoryItemBody body) {
        InventoryItem item = itemRepository.findById(id).orElseThrow(() -> ApiException.notFound("INVENTORY_ITEM_NOT_FOUND", "Inventory item not found"));
        if (body.name() != null && !body.name().isBlank()) item.setName(body.name().trim());
        if (body.category() != null) item.setCategory(body.category());
        if (body.storageArea() != null) item.setStorageArea(body.storageArea().toUpperCase());
        if (body.unit() != null) item.setUnit(body.unit());
        if (body.reorderLevel() != null) item.setReorderLevel(body.reorderLevel());
        if (body.unitCost() != null) item.setUnitCost(body.unitCost());
        if (body.isActive() != null) item.setIsActive(body.isActive());
        if (body.notes() != null) item.setNotes(body.notes());
        return ApiResponse.ok("Inventory item updated", itemRepository.save(item));
    }

    public record AdjustBody(@NotNull @DecimalMin(value = "0.0001") BigDecimal quantity, @NotBlank String type, @NotBlank String reason) {
    }

    @PostMapping("/inventory/items/{id}/adjust")
    @PreAuthorize("hasAuthority('PERM_INVENTORY_MANAGE')")
    public ApiResponse<StockMovement> adjustStock(@PathVariable Long id, @Valid @RequestBody AdjustBody body) {
        String type = body.type().toUpperCase();
        if ("WASTAGE".equals(type)) {
            inventoryService.recordWastage(id, body.quantity(), body.reason(), CurrentUser.id());
            return ApiResponse.ok("Wastage recorded", null);
        }
        BigDecimal delta = ("IN".equals(type) || "ADJUST_IN".equals(type)) ? body.quantity() : body.quantity().negate();
        if (!Set.of("IN", "OUT", "ADJUST_IN", "ADJUST_OUT").contains(type)) {
            throw ApiException.badRequest("INVALID_TYPE", "Type must be WASTAGE, IN or OUT");
        }
        StockMovement m = inventoryService.adjustStock(id, delta, "WASTAGE".equals(type) ? "WASTAGE" : "ADJUSTMENT", "MANUAL", null, body.reason());
        return ApiResponse.ok("Stock adjusted", m);
    }

    @GetMapping("/inventory/low-stock")
    @PreAuthorize("hasAuthority('PERM_INVENTORY_VIEW')")
    public ApiResponse<List<InventoryItem>> lowStock() {
        return ApiResponse.ok(itemRepository.findLowStock());
    }

    @GetMapping("/inventory/movements")
    @PreAuthorize("hasAuthority('PERM_INVENTORY_VIEW')")
    public ApiResponse<PageResponse<StockMovement>> movements(@RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "25") int size,
                                                              @RequestParam(required = false) Long itemId) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<StockMovement> result = itemId != null
                ? movementRepository.findByInventoryItemIdOrderByCreatedAtDesc(itemId, pageable)
                : movementRepository.findAllByOrderByCreatedAtDesc(pageable);
        return ApiResponse.ok(PageResponse.from(result, m -> m));
    }

    @GetMapping("/inventory/expiring")
    @PreAuthorize("hasAuthority('PERM_INVENTORY_VIEW')")
    public ApiResponse<List<StockBatch>> expiring(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.ok(batchRepository.findByExpiryDateBetween(LocalDate.now(), LocalDate.now().plusDays(Math.max(days, 1))));
    }

    // =====================================================================
    // SUPPLIERS
    // =====================================================================
    @GetMapping("/suppliers")
    @PreAuthorize("hasAuthority('PERM_SUPPLIER_VIEW') or hasAuthority('PERM_PURCHASE_MANAGE')")
    public ApiResponse<List<Map<String, Object>>> listSuppliers() {
        return ApiResponse.ok(supplierRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("supplierCode", s.getSupplierCode());
            m.put("name", s.getName());
            m.put("contactPerson", s.getContactPerson());
            m.put("phone", s.getPhone());
            m.put("email", s.getEmail());
            m.put("category", s.getCategory());
            m.put("address", s.getAddress());
            m.put("gstin", s.getGstin());
            m.put("openingBalance", s.getOpeningBalance());
            m.put("isActive", s.getIsActive());
            m.put("notes", s.getNotes());
            m.put("pendingPayable", purchaseOrderRepository.sumPendingForSupplier(s.getId()));
            return m;
        }).toList());
    }

    public record SupplierBody(@NotBlank String name, String contactPerson, String phone, String email,
                               String category, String address, String gstin, Boolean isActive, String notes) {
    }

    @PostMapping("/suppliers")
    @PreAuthorize("hasAuthority('PERM_SUPPLIER_MANAGE')")
    public ApiResponse<Supplier> createSupplier(@Valid @RequestBody SupplierBody body) {
        Supplier s = new Supplier();
        s.setSupplierCode(sequenceService.supplierCode());
        applySupplier(s, body);
        s.setOpeningBalance(BigDecimal.ZERO);
        s.setIsActive(body.isActive() == null || body.isActive());
        return ApiResponse.ok("Supplier created", supplierRepository.save(s));
    }

    @PutMapping("/suppliers/{id}")
    @PreAuthorize("hasAuthority('PERM_SUPPLIER_MANAGE')")
    public ApiResponse<Supplier> updateSupplier(@PathVariable Long id, @RequestBody SupplierBody body) {
        Supplier s = supplierRepository.findById(id).orElseThrow(() -> ApiException.notFound("SUPPLIER_NOT_FOUND", "Supplier not found"));
        applySupplier(s, body);
        if (body.isActive() != null) s.setIsActive(body.isActive());
        return ApiResponse.ok("Supplier updated", supplierRepository.save(s));
    }

    private void applySupplier(Supplier s, SupplierBody b) {
        if (b.name() != null && !b.name().isBlank()) s.setName(b.name().trim());
        if (b.contactPerson() != null) s.setContactPerson(b.contactPerson());
        if (b.phone() != null) s.setPhone(b.phone());
        if (b.email() != null) s.setEmail(b.email());
        if (b.category() != null) s.setCategory(b.category());
        if (b.address() != null) s.setAddress(b.address());
        if (b.gstin() != null) s.setGstin(b.gstin());
        if (b.notes() != null) s.setNotes(b.notes());
    }

    // =====================================================================
    // PURCHASE ORDERS
    // =====================================================================
    @GetMapping("/purchase-orders")
    @PreAuthorize("hasAuthority('PERM_PURCHASE_MANAGE') or hasAuthority('PERM_SUPPLIER_VIEW')")
    public ApiResponse<Map<String, Object>> listPurchaseOrders(@RequestParam(defaultValue = "0") int page,
                                                               @RequestParam(defaultValue = "20") int size,
                                                               @RequestParam(required = false) String status,
                                                               @RequestParam(required = false) Long supplierId) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
        Specification<PurchaseOrder> spec = (root, query, cb) -> cb.conjunction();
        if (status != null && !status.isBlank()) spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status.toUpperCase()));
        if (supplierId != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("supplierId"), supplierId));
        Page<PurchaseOrder> result = purchaseOrderRepository.findAll(spec, pageable);
        Map<Long, String> supplierNames = new HashMap<>();
        for (Supplier s : supplierRepository.findAll()) supplierNames.put(s.getId(), s.getName());
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("content", result.getContent().stream().map(po -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", po.getId());
            m.put("poNumber", po.getPoNumber());
            m.put("supplierId", po.getSupplierId());
            m.put("supplierName", supplierNames.get(po.getSupplierId()));
            m.put("status", po.getStatus());
            m.put("orderDate", po.getOrderDate() != null ? po.getOrderDate().toString() : null);
            m.put("expectedDate", po.getExpectedDate() != null ? po.getExpectedDate().toString() : null);
            m.put("subtotal", po.getSubtotal());
            m.put("taxAmount", po.getTaxAmount());
            m.put("totalAmount", po.getTotalAmount());
            m.put("paidAmount", po.getPaidAmount());
            m.put("notes", po.getNotes());
            m.put("items", purchaseOrderItemRepository.findByPurchaseOrderId(po.getId()));
            return m;
        }).toList());
        resp.put("page", result.getNumber());
        resp.put("size", result.getSize());
        resp.put("totalElements", result.getTotalElements());
        resp.put("totalPages", result.getTotalPages());
        return ApiResponse.ok(resp);
    }

    public record PoItemBody(@NotNull Long inventoryItemId, @NotNull @DecimalMin("0.0001") BigDecimal quantity,
                             @NotBlank String unit, @NotNull @DecimalMin("0.00") BigDecimal unitPrice,
                             @DecimalMin("0.00") BigDecimal taxPercent) {
    }

    public record PurchaseOrderBody(@NotNull Long supplierId, String expectedDate, String notes,
                                    @NotEmpty List<PoItemBody> items) {
    }

    @PostMapping("/purchase-orders")
    @PreAuthorize("hasAuthority('PERM_PURCHASE_MANAGE')")
    public ApiResponse<PurchaseOrder> createPurchaseOrder(@Valid @RequestBody PurchaseOrderBody body) {
        supplierRepository.findById(body.supplierId()).orElseThrow(() -> ApiException.notFound("SUPPLIER_NOT_FOUND", "Supplier not found"));
        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber(sequenceService.purchaseOrderNumber());
        po.setSupplierId(body.supplierId());
        po.setStatus("DRAFT");
        po.setOrderDate(LocalDate.now());
        if (body.expectedDate() != null && !body.expectedDate().isBlank()) po.setExpectedDate(LocalDate.parse(body.expectedDate()));
        po.setNotes(body.notes());
        po.setCreatedBy(CurrentUser.id());
        po.setPaidAmount(BigDecimal.ZERO);
        BigDecimal subtotal = BigDecimal.ZERO, tax = BigDecimal.ZERO;
        for (PoItemBody ib : body.items()) {
            InventoryItem item = itemRepository.findById(ib.inventoryItemId())
                    .orElseThrow(() -> ApiException.badRequest("INVENTORY_ITEM_NOT_FOUND", "Inventory item not found: " + ib.inventoryItemId()));
            BigDecimal lineBase = Money.scale(ib.quantity().multiply(ib.unitPrice()));
            BigDecimal lineTax = Money.percentOf(lineBase, ib.taxPercent() == null ? BigDecimal.ZERO : ib.taxPercent());
            subtotal = subtotal.add(lineBase);
            tax = tax.add(lineTax);
            if (item.getName() == null) continue;
        }
        po.setSubtotal(Money.scale(subtotal));
        po.setTaxAmount(Money.scale(tax));
        po.setTotalAmount(Money.scale(subtotal.add(tax)));
        po = purchaseOrderRepository.save(po);
        for (PoItemBody ib : body.items()) {
            InventoryItem item = itemRepository.findById(ib.inventoryItemId()).orElseThrow();
            PurchaseOrderItem pi = new PurchaseOrderItem();
            pi.setPurchaseOrderId(po.getId());
            pi.setInventoryItemId(item.getId());
            pi.setItemName(item.getName());
            pi.setQuantity(ib.quantity());
            pi.setUnit(ib.unit());
            pi.setUnitPrice(ib.unitPrice());
            pi.setTaxPercent(ib.taxPercent() != null ? ib.taxPercent() : BigDecimal.ZERO);
            BigDecimal lineBase = Money.scale(ib.quantity().multiply(ib.unitPrice()));
            pi.setLineTotal(Money.scale(lineBase.add(Money.percentOf(lineBase, pi.getTaxPercent()))));
            pi.setReceivedQuantity(BigDecimal.ZERO);
            purchaseOrderItemRepository.save(pi);
        }
        return ApiResponse.ok("Purchase order created", po);
    }

    @PostMapping("/purchase-orders/{id}/status")
    @PreAuthorize("hasAuthority('PERM_PURCHASE_MANAGE')")
    public ApiResponse<PurchaseOrder> updatePoStatus(@PathVariable Long id, @RequestParam String status) {
        PurchaseOrder po = purchaseOrderRepository.findById(id).orElseThrow(() -> ApiException.notFound("PO_NOT_FOUND", "Purchase order not found"));
        String s = status.toUpperCase();
        if (!Set.of("DRAFT", "APPROVED", "ORDERED", "PARTIALLY_RECEIVED", "RECEIVED", "CANCELLED").contains(s)) {
            throw ApiException.badRequest("INVALID_STATUS", "Unsupported purchase order status");
        }
        if ("APPROVED".equals(s)) po.setApprovedBy(CurrentUser.id());
        po.setStatus(s);
        return ApiResponse.ok("Purchase order updated", purchaseOrderRepository.save(po));
    }

    @GetMapping("/purchase-orders/{id}")
    @PreAuthorize("hasAuthority('PERM_PURCHASE_MANAGE') or hasAuthority('PERM_SUPPLIER_VIEW')")
    public ApiResponse<Map<String, Object>> getPurchaseOrder(@PathVariable Long id) {
        PurchaseOrder po = purchaseOrderRepository.findById(id).orElseThrow(() -> ApiException.notFound("PO_NOT_FOUND", "Purchase order not found"));
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("po", po);
        resp.put("items", purchaseOrderItemRepository.findByPurchaseOrderId(id));
        resp.put("receipts", goodsReceiptRepository.findByPurchaseOrderId(id));
        resp.put("supplier", supplierRepository.findById(po.getSupplierId()).orElse(null));
        return ApiResponse.ok(resp);
    }

    // =====================================================================
    // GOODS RECEIPTS (GRN)
    // =====================================================================
    public record GrnItemBody(@NotNull Long purchaseOrderItemId, @NotNull @DecimalMin("0.0001") BigDecimal quantityReceived,
                              @NotNull @DecimalMin("0.00") BigDecimal unitCost, String expiryDate, String batchNumber) {
    }

    public record GrnBody(Long purchaseOrderId, @NotNull Long supplierId, String invoiceNumber,
                          @NotEmpty List<GrnItemBody> items, String notes) {
    }

    @PostMapping("/goods-receipts")
    @PreAuthorize("hasAuthority('PERM_PURCHASE_MANAGE')")
    public ApiResponse<GoodsReceipt> createGoodsReceipt(@Valid @RequestBody GrnBody body) {
        supplierRepository.findById(body.supplierId()).orElseThrow(() -> ApiException.notFound("SUPPLIER_NOT_FOUND", "Supplier not found"));
        GoodsReceipt grn = new GoodsReceipt();
        grn.setReceiptNumber(sequenceService.goodsReceiptNumber());
        grn.setPurchaseOrderId(body.purchaseOrderId());
        grn.setSupplierId(body.supplierId());
        grn.setInvoiceNumber(body.invoiceNumber());
        grn.setReceivedDate(LocalDate.now());
        grn.setNotes(body.notes());
        grn.setReceivedBy(CurrentUser.id());
        grn.setTotalAmount(BigDecimal.ZERO);
        grn = goodsReceiptRepository.save(grn);
        BigDecimal total = BigDecimal.ZERO;
        for (GrnItemBody ib : body.items()) {
            PurchaseOrderItem poi = purchaseOrderItemRepository.findById(ib.purchaseOrderItemId())
                    .orElseThrow(() -> ApiException.badRequest("PO_ITEM_NOT_FOUND", "Purchase order item not found: " + ib.purchaseOrderItemId()));
            GoodsReceiptItem gi = new GoodsReceiptItem();
            gi.setGoodsReceiptId(grn.getId());
            gi.setPurchaseOrderItemId(poi.getId());
            gi.setInventoryItemId(poi.getInventoryItemId());
            gi.setQuantityReceived(ib.quantityReceived());
            gi.setUnitCost(ib.unitCost());
            if (ib.expiryDate() != null && !ib.expiryDate().isBlank()) gi.setExpiryDate(LocalDate.parse(ib.expiryDate()));
            gi.setBatchNumber(ib.batchNumber());
            gi = goodsReceiptItemRepository.save(gi);
            total = total.add(Money.scale(ib.quantityReceived().multiply(ib.unitCost())));
            poi.setReceivedQuantity(Money.nz(poi.getReceivedQuantity()).add(ib.quantityReceived()));
            purchaseOrderItemRepository.save(poi);
            inventoryService.recordPurchaseIntake(gi, body.supplierId(), gi.getExpiryDate(), gi.getBatchNumber());
        }
        grn.setTotalAmount(Money.scale(total));
        grn = goodsReceiptRepository.save(grn);
        if (body.purchaseOrderId() != null) {
            purchaseOrderRepository.findById(body.purchaseOrderId()).ifPresent(po -> {
                List<PurchaseOrderItem> items = purchaseOrderItemRepository.findByPurchaseOrderId(po.getId());
                boolean allReceived = items.stream().allMatch(i -> Money.nz(i.getReceivedQuantity()).compareTo(Money.nz(i.getQuantity())) >= 0);
                po.setStatus(allReceived ? "RECEIVED" : "PARTIALLY_RECEIVED");
                po.setPaidAmount(Money.nz(po.getPaidAmount()));
                purchaseOrderRepository.save(po);
            });
        }
        return ApiResponse.ok("Goods receipt recorded", grn);
    }

    @GetMapping("/goods-receipts")
    @PreAuthorize("hasAuthority('PERM_PURCHASE_MANAGE')")
    public ApiResponse<List<GoodsReceipt>> listGoodsReceipts() {
        return ApiResponse.ok(goodsReceiptRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    public record SupplierPaymentBody(@NotNull Long supplierId, Long purchaseOrderId,
                                      @NotNull @DecimalMin("0.01") BigDecimal amount, String paymentMode,
                                      String referenceNumber, String notes) {
    }

    @PostMapping("/supplier-payments")
    @PreAuthorize("hasAuthority('PERM_PURCHASE_MANAGE')")
    public ApiResponse<SupplierPayment> recordSupplierPayment(@Valid @RequestBody SupplierPaymentBody body) {
        supplierRepository.findById(body.supplierId()).orElseThrow(() -> ApiException.notFound("SUPPLIER_NOT_FOUND", "Supplier not found"));
        SupplierPayment sp = new SupplierPayment();
        sp.setSupplierId(body.supplierId());
        sp.setPurchaseOrderId(body.purchaseOrderId());
        sp.setAmount(Money.scale(body.amount()));
        sp.setPaymentMode(body.paymentMode() == null ? "CASH" : body.paymentMode().toUpperCase());
        sp.setReferenceNumber(body.referenceNumber());
        sp.setPaymentDate(LocalDate.now());
        sp.setNotes(body.notes());
        sp.setCreatedBy(CurrentUser.id());
        final SupplierPayment saved = supplierPaymentRepository.save(sp);
        if (body.purchaseOrderId() != null) {
            purchaseOrderRepository.findById(body.purchaseOrderId()).ifPresent(po -> {
                po.setPaidAmount(Money.scale(Money.nz(po.getPaidAmount()).add(saved.getAmount())));
                purchaseOrderRepository.save(po);
            });
        }
        return ApiResponse.ok("Supplier payment recorded", saved);
    }

    @GetMapping("/supplier-payments")
    @PreAuthorize("hasAuthority('PERM_PURCHASE_MANAGE')")
    public ApiResponse<List<SupplierPayment>> listSupplierPayments() {
        return ApiResponse.ok(supplierPaymentRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")));
    }
}
