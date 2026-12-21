package com.b9lounge.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public class OrderDtos {

    public record AddonSelection(@NotNull Long addonId, @NotNull @Min(1) @Max(20) Integer quantity) {
    }

    public record ItemRequest(
            @NotNull(message = "Menu item is required") Long menuItemId,
            Long variantId,
            @NotNull @Min(1) @Max(50) Integer quantity,
            @Valid List<AddonSelection> addons,
            @Size(max = 400) String specialInstructions,
            Boolean isComplimentary,
            String clientLineId) {
    }

    public record CreateOrderRequest(
            @NotBlank(message = "Order type is required") String orderType,
            Long tableId,
            Long customerId,
            @Min(1) @Max(50) Integer guestCount,
            Long waiterId,
            @Size(max = 500) String specialInstructions,
            @NotEmpty(message = "At least one item is required") @Valid List<ItemRequest> items,
            String clientRequestId,
            String sessionToken) {
    }

    public record AddItemsRequest(
            @NotEmpty @Valid List<ItemRequest> items,
            String clientRequestId) {
    }

    public record CancelItemRequest(
            @NotBlank(message = "Cancellation reason is required") @Size(max = 300) String reason) {
    }

    public record UpdateItemQuantityRequest(
            @NotNull @Min(1) @Max(50) Integer quantity,
            @Size(max = 300) String reason) {
    }

    public record ComplimentaryRequest(
            @NotNull Boolean complimentary,
            @Size(max = 300) String reason) {
    }

    public record TransferOrderRequest(
            @NotNull Long targetTableId,
            @Size(max = 300) String reason) {
    }

    public record MergeOrdersRequest(
            @NotEmpty List<Long> sourceOrderIds,
            @NotNull Long targetTableId,
            @Size(max = 300) String reason) {
    }

    public record SplitOrderRequest(
            @NotEmpty List<Long> orderItemIds,
            Long targetTableId,
            @Size(max = 300) String reason) {
    }

    public record OrderStatusRequest(
            @NotBlank String status,
            @Size(max = 300) String reason) {
    }

    // ---- Response views ----

    public record OrderItemView(
            Long id, Long menuItemId, String itemName, String variantName, Integer quantity,
            BigDecimal unitPrice, BigDecimal addonsTotal, BigDecimal lineSubtotal,
            BigDecimal discountAmount, BigDecimal taxRatePercent, BigDecimal taxAmount, BigDecimal lineTotal,
            String prepStation, Boolean isAlcoholic, String specialInstructions, String status,
            Boolean isComplimentary, String cancelReason, Integer roundNumber,
            String preparedAt, String servedAt, List<ModifierView> modifiers, String createdAt) {
    }

    public record ModifierView(Long id, Long addonId, String modifierName, BigDecimal price, Integer quantity) {
    }

    public record OrderView(
            Long id, String orderNumber, String orderType, Long tableId, String tableNumber,
            Long tableSessionId, Long customerId, String customerName, Integer guestCount,
            Long waiterId, String waiterName, String status, BigDecimal subtotal, BigDecimal discountTotal,
            BigDecimal taxableAmount, BigDecimal cgstTotal, BigDecimal sgstTotal, BigDecimal serviceCharge,
            BigDecimal roundOff, BigDecimal totalAmount, String paymentStatus, String specialInstructions,
            String kitchenStatus, String barStatus, Boolean isComplimentary, String cancellationReason,
            String placedAt, String completedAt, List<OrderItemView> items, String createdAt,
            BigDecimal paidAmount, BigDecimal balanceDue) {
    }

    public record KitchenTicketView(
            Long id, String ticketNumber, Long orderId, String orderNumber, String tableNumber,
            String station, String status, String priority, String notes,
            String startedAt, String readyAt, String completedAt, String createdAt, List<TicketItemView> items) {
    }

    public record TicketItemView(Long id, Long orderItemId, String itemName, Integer quantity,
                                 String modifiers, String specialInstructions, String status, String completedAt) {
    }

    public record BarTicketView(
            Long id, String ticketNumber, Long orderId, String orderNumber, String tableNumber,
            String status, String priority, String notes, Long ageVerifiedBy, String ageVerifiedAt,
            String startedAt, String readyAt, String completedAt, String createdAt, List<TicketItemView> items) {
    }

    public record OrderActionResponse(Boolean success, String message, OrderView order, String ticketNumber) {
    }
}
