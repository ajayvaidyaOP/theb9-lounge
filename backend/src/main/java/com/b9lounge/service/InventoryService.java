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
 * Inventory engine: recipe-based deduction on order placement, wastage, adjustments,
 * purchase intake (GRN), low-stock alerts and stock valuation.
 */
@Service
public class InventoryService {

    private final InventoryItemRepository itemRepository;
    private final StockBatchRepository batchRepository;
    private final StockMovementRepository movementRepository;
    private final RecipeRepository recipeRepository;
    private final RecipeIngredientRepository ingredientRepository;
    private final NotificationService notificationService;
    private final SettingsService settings;

    public InventoryService(InventoryItemRepository itemRepository, StockBatchRepository batchRepository,
                            StockMovementRepository movementRepository, RecipeRepository recipeRepository,
                            RecipeIngredientRepository ingredientRepository, NotificationService notificationService,
                            SettingsService settings) {
        this.itemRepository = itemRepository;
        this.batchRepository = batchRepository;
        this.movementRepository = movementRepository;
        this.recipeRepository = recipeRepository;
        this.ingredientRepository = ingredientRepository;
        this.notificationService = notificationService;
        this.settings = settings;
    }

    // ------------------------------------------------------------------
    // Recipe-based deduction
    // ------------------------------------------------------------------
    @Transactional
    public void deductForOrderItems(List<OrderItem> orderItems) {
        for (OrderItem item : orderItems) {
            if ("CANCELLED".equals(item.getStatus())) continue;
            List<Recipe> recipes = recipeRepository.findByMenuItemId(item.getMenuItemId());
            if (recipes.isEmpty()) continue;
            Recipe recipe = recipes.stream()
                    .filter(r -> Objects.equals(r.getMenuVariantId(), item.getVariantId()))
                    .findFirst()
                    .orElseGet(() -> recipes.stream().filter(r -> r.getMenuVariantId() == null).findFirst().orElse(recipes.get(0)));
            if (recipe == null || !Boolean.TRUE.equals(recipe.getIsActive())) continue;
            BigDecimal yield = recipe.getYieldQuantity() == null || recipe.getYieldQuantity().signum() <= 0
                    ? BigDecimal.ONE : recipe.getYieldQuantity();
            int qty = item.getQuantity() == null ? 1 : item.getQuantity();
            for (RecipeIngredient ing : ingredientRepository.findByRecipeId(recipe.getId())) {
                if (Boolean.TRUE.equals(ing.getIsOptional())) continue;
                BigDecimal needed = Money.nz(ing.getQuantity())
                        .multiply(BigDecimal.valueOf(qty))
                        .divide(yield, 4, java.math.RoundingMode.HALF_UP);
                if (needed.signum() <= 0) continue;
                deductStock(ing.getInventoryItemId(), needed, "SALE_CONSUMPTION", "ORDER_ITEM", item.getId(),
                        "Recipe consumption for " + item.getItemName() + " x" + qty);
            }
        }
    }

    @Transactional
    public void reverseDeductionForOrderItems(List<OrderItem> cancelledItems) {
        for (OrderItem item : cancelledItems) {
            if (!"CANCELLED".equals(item.getStatus())) continue;
            List<Recipe> recipes = recipeRepository.findByMenuItemId(item.getMenuItemId());
            if (recipes.isEmpty()) continue;
            Recipe recipe = recipes.get(0);
            BigDecimal yield = recipe.getYieldQuantity() == null || recipe.getYieldQuantity().signum() <= 0
                    ? BigDecimal.ONE : recipe.getYieldQuantity();
            int qty = item.getQuantity() == null ? 1 : item.getQuantity();
            for (RecipeIngredient ing : ingredientRepository.findByRecipeId(recipe.getId())) {
                BigDecimal qtyBack = Money.nz(ing.getQuantity()).multiply(BigDecimal.valueOf(qty))
                        .divide(yield, 4, java.math.RoundingMode.HALF_UP);
                adjustStock(ing.getInventoryItemId(), qtyBack, "ORDER_CANCELLATION", "ORDER_ITEM", item.getId(),
                        "Stock returned for cancelled " + item.getItemName());
            }
        }
    }

    @Transactional
    public StockMovement deductStock(Long inventoryItemId, BigDecimal quantity, String movementType,
                                     String referenceType, Long referenceId, String reason) {
        InventoryItem item = itemRepository.findById(inventoryItemId)
                .orElseThrow(() -> ApiException.notFound("INVENTORY_ITEM_NOT_FOUND", "Inventory item not found: " + inventoryItemId));
        BigDecimal before = Money.nz(item.getCurrentStock());
        BigDecimal after = before.subtract(quantity);
        if (after.signum() < 0) after = BigDecimal.ZERO;
        item.setCurrentStock(after);
        itemRepository.save(item);

        consumeBatchesFifo(inventoryItemId, quantity);

        StockMovement m = new StockMovement();
        m.setInventoryItemId(inventoryItemId);
        m.setMovementType(movementType);
        m.setQuantity(quantity.negate());
        m.setUnitCost(item.getUnitCost());
        m.setBalanceAfter(after);
        m.setReferenceType(referenceType);
        m.setReferenceId(referenceId);
        m.setReason(reason);
        // set createdBy if authenticated
        AuthUser user = com.b9lounge.security.CurrentUser.getOrNull();
        if (user != null) m.setCreatedBy(user.getId());
        m = movementRepository.save(m);

        checkLowStock(item);
        return m;
    }

    @Transactional
    public StockMovement adjustStock(Long inventoryItemId, BigDecimal quantityDelta, String movementType,
                                     String referenceType, Long referenceId, String reason) {
        InventoryItem item = itemRepository.findById(inventoryItemId)
                .orElseThrow(() -> ApiException.notFound("INVENTORY_ITEM_NOT_FOUND", "Inventory item not found: " + inventoryItemId));
        BigDecimal after = Money.nz(item.getCurrentStock()).add(quantityDelta);
        if (after.signum() < 0) {
            throw ApiException.badRequest("INSUFFICIENT_STOCK", "Insufficient stock for " + item.getName());
        }
        item.setCurrentStock(after);
        itemRepository.save(item);

        StockMovement m = new StockMovement();
        m.setInventoryItemId(inventoryItemId);
        m.setMovementType(movementType);
        m.setQuantity(quantityDelta);
        m.setUnitCost(item.getUnitCost());
        m.setBalanceAfter(after);
        m.setReferenceType(referenceType);
        m.setReferenceId(referenceId);
        m.setReason(reason);
        AuthUser user = com.b9lounge.security.CurrentUser.getOrNull();
        if (user != null) m.setCreatedBy(user.getId());
        m = movementRepository.save(m);
        checkLowStock(item);
        return m;
    }

    @Transactional
    public void recordWastage(Long inventoryItemId, BigDecimal quantity, String reason, Long userId) {
        if (reason == null || reason.isBlank()) {
            throw ApiException.badRequest("REASON_REQUIRED", "A reason is required for wastage");
        }
        adjustStock(inventoryItemId, quantity.negate(), "WASTAGE", "WASTAGE", null, reason);
    }

    @Transactional
    public void recordPurchaseIntake(GoodsReceiptItem receiptItem, Long supplierId, LocalDate expiryDate, String batchNumber) {
        InventoryItem item = itemRepository.findById(receiptItem.getInventoryItemId())
                .orElseThrow(() -> ApiException.notFound("INVENTORY_ITEM_NOT_FOUND", "Inventory item not found"));
        BigDecimal qty = Money.nz(receiptItem.getQuantityReceived());
        if (qty.signum() <= 0) {
            throw ApiException.badRequest("INVALID_QUANTITY", "Received quantity must be greater than zero");
        }
        BigDecimal unitCost = Money.nz(receiptItem.getUnitCost());
        // Weighted average cost
        BigDecimal oldStock = Money.nz(item.getCurrentStock());
        BigDecimal oldValue = oldStock.multiply(Money.nz(item.getUnitCost()));
        BigDecimal newValue = qty.multiply(unitCost);
        BigDecimal newStock = oldStock.add(qty);
        if (newStock.signum() > 0) {
            item.setUnitCost(newValue.add(oldValue).divide(newStock, 2, java.math.RoundingMode.HALF_UP));
        }
        item.setCurrentStock(newStock);
        itemRepository.save(item);

        StockBatch batch = new StockBatch();
        batch.setInventoryItemId(item.getId());
        batch.setBatchNumber(batchNumber != null && !batchNumber.isBlank() ? batchNumber
                : "B9-" + LocalDate.now().toString().replace("-", "") + "-" + (batchRepository.count() + 1));
        batch.setQuantityReceived(qty);
        batch.setQuantityRemaining(qty);
        batch.setUnitCost(unitCost);
        batch.setExpiryDate(expiryDate);
        batch.setSupplierId(supplierId);
        batch.setReceivedAt(LocalDateTime.now());
        batch = batchRepository.save(batch);

        StockMovement m = new StockMovement();
        m.setInventoryItemId(item.getId());
        m.setMovementType("PURCHASE");
        m.setQuantity(qty);
        m.setUnitCost(unitCost);
        m.setBalanceAfter(newStock);
        m.setReferenceType("GOODS_RECEIPT");
        m.setReferenceId(receiptItem.getGoodsReceiptId());
        m.setBatchId(batch.getId());
        m.setReason("Purchase intake");
        movementRepository.save(m);

        if (expiryDate != null && expiryDate.isBefore(LocalDate.now().plusDays(30))) {
            notificationService.notify("EXPIRY_WARNING", "Expiry approaching",
                    item.getName() + " batch " + batch.getBatchNumber() + " expires on " + expiryDate,
                    "WARNING", "INVENTORY_MANAGER", null, "INVENTORY", item.getId());
        }
    }

    private void consumeBatchesFifo(Long inventoryItemId, BigDecimal quantity) {
        BigDecimal remaining = quantity;
        List<StockBatch> batches = batchRepository
                .findByInventoryItemIdAndQuantityRemainingGreaterThanOrderByExpiryDateAsc(inventoryItemId, BigDecimal.ZERO);
        for (StockBatch batch : batches) {
            if (remaining.signum() <= 0) break;
            BigDecimal avail = Money.nz(batch.getQuantityRemaining());
            BigDecimal take = avail.min(remaining);
            batch.setQuantityRemaining(avail.subtract(take));
            batchRepository.save(batch);
            remaining = remaining.subtract(take);
        }
    }

    private void checkLowStock(InventoryItem item) {
        if (item.getReorderLevel() != null && Money.nz(item.getCurrentStock()).compareTo(item.getReorderLevel()) <= 0) {
            notificationService.notify("LOW_STOCK", "Low stock alert",
                    item.getName() + " is low — current " + item.getCurrentStock() + " " + item.getUnit() + " (reorder at " + item.getReorderLevel() + ")",
                    "WARNING", "INVENTORY_MANAGER", null, "INVENTORY", item.getId());
        }
    }

    @Transactional
    public void flagExpiringBatches() {
        List<StockBatch> expiring = batchRepository.findByExpiryDateBetween(LocalDate.now(), LocalDate.now().plusDays(7));
        for (StockBatch b : expiring) {
            if (Money.nz(b.getQuantityRemaining()).signum() > 0) {
                InventoryItem item = itemRepository.findById(b.getInventoryItemId()).orElse(null);
                if (item != null) {
                    notificationService.notify("EXPIRY_WARNING", "Batch expiring soon",
                            item.getName() + " batch " + b.getBatchNumber() + " expires " + b.getExpiryDate(),
                            "WARNING", "INVENTORY_MANAGER", null, "INVENTORY", item.getId());
                }
            }
        }
    }
}
