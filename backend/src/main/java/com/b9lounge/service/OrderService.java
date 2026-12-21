package com.b9lounge.service;

import com.b9lounge.common.exception.ApiException;
import com.b9lounge.dto.OrderDtos.*;
import com.b9lounge.entity.*;
import com.b9lounge.repository.*;
import com.b9lounge.security.AuthUser;
import com.b9lounge.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderItemModifierRepository modifierRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final MenuItemRepository menuItemRepository;
    private final MenuVariantRepository variantRepository;
    private final MenuAddonRepository addonRepository;
    private final MenuItemAddonRepository itemAddonRepository;
    private final TableSessionRepository tableSessionRepository;
    private final RestaurantTableRepository tableRepository;
    private final KitchenTicketRepository kitchenTicketRepository;
    private final KitchenTicketItemRepository kitchenTicketItemRepository;
    private final BarTicketRepository barTicketRepository;
    private final BarTicketItemRepository barTicketItemRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final SequenceService sequenceService;
    private final PricingService pricingService;
    private final SettingsService settings;
    private final NotificationService notificationService;
    private final InventoryService inventoryService;
    private final QrTokenService qrTokenService;
    private final QrCodeRepository qrCodeRepository;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                        OrderItemModifierRepository modifierRepository, OrderStatusHistoryRepository historyRepository,
                        MenuItemRepository menuItemRepository, MenuVariantRepository variantRepository,
                        MenuAddonRepository addonRepository, MenuItemAddonRepository itemAddonRepository,
                        TableSessionRepository tableSessionRepository, RestaurantTableRepository tableRepository,
                        KitchenTicketRepository kitchenTicketRepository, KitchenTicketItemRepository kitchenTicketItemRepository,
                        BarTicketRepository barTicketRepository, BarTicketItemRepository barTicketItemRepository,
                        CustomerRepository customerRepository, UserRepository userRepository,
                        SequenceService sequenceService, PricingService pricingService, SettingsService settings,
                        NotificationService notificationService, InventoryService inventoryService,
                        QrTokenService qrTokenService, QrCodeRepository qrCodeRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.modifierRepository = modifierRepository;
        this.historyRepository = historyRepository;
        this.menuItemRepository = menuItemRepository;
        this.variantRepository = variantRepository;
        this.addonRepository = addonRepository;
        this.itemAddonRepository = itemAddonRepository;
        this.tableSessionRepository = tableSessionRepository;
        this.tableRepository = tableRepository;
        this.kitchenTicketRepository = kitchenTicketRepository;
        this.kitchenTicketItemRepository = kitchenTicketItemRepository;
        this.barTicketRepository = barTicketRepository;
        this.barTicketItemRepository = barTicketItemRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.sequenceService = sequenceService;
        this.pricingService = pricingService;
        this.settings = settings;
        this.notificationService = notificationService;
        this.inventoryService = inventoryService;
        this.qrTokenService = qrTokenService;
        this.qrCodeRepository = qrCodeRepository;
    }

    private static final List<String> ACTIVE_STATUSES = List.of("NEW", "ACCEPTED", "PREPARING", "PARTIALLY_READY", "READY", "SERVED", "BILLING_REQUESTED");
    private static final Set<String> VALID_ORDER_TYPES = Set.of("DINE_IN_QR", "WAITER_ASSISTED", "WALK_IN", "BAR", "MANAGER");

    // =====================================================================
    // Create order
    // =====================================================================
    @Transactional
    public OrderView createOrder(CreateOrderRequest request, AuthUser actor, String ip, HttpServletRequestCtx ctx) {
        String type = request.orderType().trim().toUpperCase();
        if (!VALID_ORDER_TYPES.contains(type)) {
            throw ApiException.badRequest("INVALID_ORDER_TYPE", "Unsupported order type: " + request.orderType());
        }
        // Idempotency: a repeated client request id returns the original order.
        if (request.clientRequestId() != null && !request.clientRequestId().isBlank()) {
            Optional<Order> existing = orderRepository.findByClientRequestId(request.clientRequestId());
            if (existing.isPresent()) {
                return toView(existing.get());
            }
        }

        boolean customerOrder = type.equals("DINE_IN_QR");
        TableSession session = null;
        RestaurantTable table = null;
        if (customerOrder) {
            // ---- Multi-layer re-verification on EVERY customer order ----
            if (request.sessionToken() == null || request.sessionToken().isBlank()) {
                throw ApiException.forbidden("SESSION_REQUIRED", "Please scan the QR code at your table to place an order.");
            }
            session = tableSessionRepository.findBySessionTokenHash(com.b9lounge.security.service.AuthService.sha256(request.sessionToken()))
                    .orElseThrow(() -> ApiException.forbidden("SESSION_INVALID", "Your table session is not valid. Please scan the QR code at your table again."));
            if (!QrVerificationService.sessionValid(session)) {
                throw ApiException.forbidden("SESSION_EXPIRED", "Your table session has expired. Please scan the QR code at your table again.");
            }
            if (!settings.qrOrderingEnabled()) {
                throw ApiException.forbidden("QR_ORDERING_DISABLED", "Table ordering is currently unavailable. Please ask our staff.");
            }
            // Re-check location proof at order time (do not rely on the scan alone).
            if (ctx != null && ctx.deviceFingerprint() != null && session.getDeviceFingerprint() != null
                    && !ctx.deviceFingerprint().equals(session.getDeviceFingerprint())) {
                throw ApiException.forbidden("DEVICE_MISMATCH", "This table session belongs to another device. Please scan the QR code at your table.");
            }
            if (settings.qrGeofenceEnabled()) {
                if (ctx == null || ctx.latitude() == null || ctx.longitude() == null) {
                    throw ApiException.forbidden("LOCATION_REQUIRED", QrTokenService.ERROR_OUTSIDE);
                }
                BigDecimal dist = QrVerificationService.haversineMeters(settings.qrLatitude(), settings.qrLongitude(), ctx.latitude(), ctx.longitude());
                if (dist.compareTo(BigDecimal.valueOf(settings.qrRadiusMeters())) > 0) {
                    throw ApiException.forbidden("OUTSIDE_GEOFENCE", QrTokenService.ERROR_OUTSIDE);
                }
                session.setCustomerLat(ctx.latitude());
                session.setCustomerLng(ctx.longitude());
                session.setDistanceMeters(dist);
            }
            long orderCount = orderRepository.countByTableSessionIdAndStatusNot(session.getId(), "CANCELLED");
            if (orderCount >= settings.qrMaxOrdersPerSession()) {
                throw ApiException.badRequest("SESSION_ORDER_LIMIT", "You have reached the maximum number of orders for this table session. Please contact our staff.");
            }
            table = tableRepository.findById(session.getTableId())
                    .orElseThrow(() -> ApiException.badRequest("TABLE_NOT_FOUND", "Your table is no longer available."));
            if (!Boolean.TRUE.equals(table.getIsActive()) || !Boolean.TRUE.equals(table.getQrOrderingEnabled())) {
                throw ApiException.forbidden("QR_ORDERING_DISABLED", "Table ordering is not available for this table. Please ask our staff.");
            }
            if (session.getQrCodeId() != null) {
                QrCode qr = qrCodeRepository.findById(session.getQrCodeId()).orElse(null);
                if (qr == null || !"ACTIVE".equals(qr.getStatus())) {
                    throw ApiException.forbidden("QR_INACTIVE", "This table QR code is no longer active. Please ask our staff for assistance.");
                }
            }
            session.setLastActivityAt(LocalDateTime.now());
            tableSessionRepository.save(session);
        } else if (request.tableId() != null) {
            table = tableRepository.findById(request.tableId())
                    .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Table not found"));
            if (table.getMergedIntoTableId() != null) {
                table = tableRepository.findById(table.getMergedIntoTableId()).orElse(table);
            }
        }

        Order order = new Order();
        order.setOrderNumber(sequenceService.orderNumber());
        order.setOrderType(type);
        order.setTableId(table != null ? table.getId() : null);
        order.setTableSessionId(session != null ? session.getId() : null);
        order.setCustomerId(request.customerId());
        order.setGuestCount(request.guestCount() != null ? request.guestCount() : 1);
        order.setWaiterId(request.waiterId() != null ? request.waiterId() : (customerOrder ? null : actor != null ? actor.getId() : null));
        order.setStatus("NEW");
        order.setPaymentStatus("UNPAID");
        order.setKitchenStatus("NEW");
        order.setBarStatus("NEW");
        order.setSpecialInstructions(request.specialInstructions());
        order.setClientRequestId(request.clientRequestId());
        order.setIsComplimentary(false);
        order.setPlacedAt(LocalDateTime.now());
        order.setCreatedBy(actor != null ? actor.getId() : null);
        // Monetary columns are NOT NULL in the schema — initialise before the first insert,
        // then recalculate authoritative totals from the priced lines below.
        order.setSubtotal(Money.zero());
        order.setDiscountTotal(Money.zero());
        order.setTaxableAmount(Money.zero());
        order.setCgstTotal(Money.zero());
        order.setSgstTotal(Money.zero());
        order.setServiceCharge(Money.zero());
        order.setRoundOff(Money.zero());
        order.setTotalAmount(Money.zero());
        order = orderRepository.save(order);

        // Persist items with authoritative server-side pricing.
        List<OrderItem> items = new ArrayList<>();
        for (ItemRequest ir : request.items()) {
            items.add(buildItem(order, ir, 1, customerOrder ? null : (actor != null ? actor.getId() : null), actor != null && actor.hasPermission("ORDER_COMP_APPROVE")));
        }
        orderItemRepository.saveAll(items);
        pricingService.recalculateOrder(order, items);
        orderRepository.save(order);
        historyRepository.save(history(order, null, "NEW", actor != null ? actor.getId() : null, customerOrder ? "Order placed via table QR" : "Order created", null));
        // Trigger inventory deduction via recipes + route tickets.
        inventoryService.deductForOrderItems(items);
        routeTickets(order, items, table);
        notifyNewOrder(order, table);

        return toView(order);
    }

    /** Context passed by controller for customer-originated requests (never trusted without backend checks). */
    public record HttpServletRequestCtx(BigDecimal latitude, BigDecimal longitude, String deviceFingerprint, String ip) {
    }

    private OrderItem buildItem(Order order, ItemRequest ir, int round, Long actorId, boolean canComp) {
        MenuItem mi = menuItemRepository.findById(ir.menuItemId())
                .orElseThrow(() -> ApiException.badRequest("ITEM_NOT_FOUND", "Menu item not found (id " + ir.menuItemId() + ")"));
        if (!Boolean.TRUE.equals(mi.getIsAvailable())) {
            throw ApiException.badRequest("ITEM_UNAVAILABLE", "'" + mi.getName() + "' is currently unavailable.");
        }
        BigDecimal variantPrice = null;
        String variantName = null;
        if (ir.variantId() != null) {
            MenuVariant v = variantRepository.findById(ir.variantId())
                    .orElseThrow(() -> ApiException.badRequest("VARIANT_NOT_FOUND", "Variant not found"));
            if (!v.getMenuItemId().equals(mi.getId())) {
                throw ApiException.badRequest("VARIANT_NOT_FOUND", "Variant does not belong to the selected item");
            }
            variantPrice = v.getPrice();
            variantName = v.getName();
        }
        // Add-ons: validate against the item's allowed add-ons and current addon prices.
        BigDecimal addonsPerUnit = BigDecimal.ZERO;
        List<OrderItemModifier> modifiers = new ArrayList<>();
        if (ir.addons() != null && !ir.addons().isEmpty()) {
            Set<Long> allowedAddonIds = new HashSet<>();
            for (MenuItemAddon link : itemAddonRepository.findByMenuItemId(mi.getId())) {
                allowedAddonIds.add(link.getAddonId());
            }
            List<Long> requestedIds = ir.addons().stream().map(AddonSelection::addonId).toList();
            Map<Long, MenuAddon> addonMap = new HashMap<>();
            for (MenuAddon a : addonRepository.findAllById(requestedIds)) {
                addonMap.put(a.getId(), a);
            }
            for (AddonSelection sel : ir.addons()) {
                MenuAddon addon = addonMap.get(sel.addonId());
                if (addon == null || !Boolean.TRUE.equals(addon.getIsActive())) {
                    throw ApiException.badRequest("ADDON_NOT_FOUND", "Selected add-on is not available");
                }
                if (!allowedAddonIds.isEmpty() && !allowedAddonIds.contains(addon.getId())) {
                    throw ApiException.badRequest("ADDON_NOT_ALLOWED", "'" + addon.getName() + "' is not available for '" + mi.getName() + "'");
                }
                int qty = sel.quantity() == null ? 1 : sel.quantity();
                addonsPerUnit = addonsPerUnit.add(Money.nz(addon.getPrice()).multiply(BigDecimal.valueOf(qty)));
                OrderItemModifier mod = new OrderItemModifier();
                mod.setAddonId(addon.getId());
                mod.setModifierName(qty > 1 ? addon.getName() + " x" + qty : addon.getName());
                mod.setPrice(Money.scale(Money.nz(addon.getPrice()).multiply(BigDecimal.valueOf(qty))));
                modifiers.add(mod);
            }
        }
        OrderItem item = new OrderItem();
        item.setOrderId(order.getId());
        item.setMenuItemId(mi.getId());
        item.setVariantId(ir.variantId());
        item.setItemName(mi.getName());
        item.setVariantName(variantName);
        item.setQuantity(ir.quantity());
        item.setPrepStation(mi.getPrepStation() == null ? "KITCHEN" : mi.getPrepStation());
        item.setIsAlcoholic(Boolean.TRUE.equals(mi.getIsAlcoholic()));
        item.setSpecialInstructions(ir.specialInstructions());
        item.setStatus("NEW");
        item.setRoundNumber(round);
        boolean comp = Boolean.TRUE.equals(ir.isComplimentary());
        if (comp && !canComp) {
            throw ApiException.forbidden("COMP_NOT_ALLOWED", "You do not have permission to mark items complimentary");
        }
        item.setIsComplimentary(comp);
        pricingService.recalculateLine(item, mi, variantPrice, addonsPerUnit, BigDecimal.ZERO);
        // Save to get id for modifiers
        OrderItem saved = orderItemRepository.save(item);
        for (OrderItemModifier mod : modifiers) {
            mod.setOrderItemId(saved.getId());
            modifierRepository.save(mod);
        }
        return saved;
    }

    // =====================================================================
    // Add items (additional round / modify existing order)
    // =====================================================================
    @Transactional
    public OrderView addItems(Long orderId, AddItemsRequest request, AuthUser actor, HttpServletRequestCtx ctx) {
        Order order = requireOrder(orderId);
        if (("CANCELLED".equals(order.getStatus()) || "COMPLETED".equals(order.getStatus()) || "CLOSED".equals(order.getStatus()))) {
            throw ApiException.badRequest("ORDER_CLOSED", "Cannot add items to a closed or cancelled order.");
        }
        if (request.clientRequestId() != null && request.clientRequestId().equals(order.getClientRequestId())) {
            return toView(order);
        }
        // Customer-originated add: validate session again if order is QR-based.
        if ("DINE_IN_QR".equals(order.getOrderType())) {
            TableSession session = order.getTableSessionId() != null
                    ? tableSessionRepository.findById(order.getTableSessionId()).orElse(null) : null;
            if (!QrVerificationService.sessionValid(session)) {
                throw ApiException.forbidden("SESSION_EXPIRED", "Your table session has expired. Please scan the QR code at your table again.");
            }
            if (session != null) {
                if (ctx != null && ctx.deviceFingerprint() != null && session.getDeviceFingerprint() != null
                        && !ctx.deviceFingerprint().equals(session.getDeviceFingerprint())) {
                    throw ApiException.forbidden("DEVICE_MISMATCH", "This table session belongs to another device.");
                }
                if (settings.qrGeofenceEnabled()) {
                    if (ctx == null || ctx.latitude() == null || ctx.longitude() == null) {
                        throw ApiException.forbidden("LOCATION_REQUIRED", QrTokenService.ERROR_OUTSIDE);
                    }
                    BigDecimal dist = QrVerificationService.haversineMeters(settings.qrLatitude(), settings.qrLongitude(), ctx.latitude(), ctx.longitude());
                    if (dist.compareTo(BigDecimal.valueOf(settings.qrRadiusMeters())) > 0) {
                        throw ApiException.forbidden("OUTSIDE_GEOFENCE", QrTokenService.ERROR_OUTSIDE);
                    }
                }
            }
        }
        List<OrderItem> existing = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        int nextRound = 1;
        for (OrderItem i : existing) {
            if (i.getRoundNumber() != null && i.getRoundNumber() >= nextRound) {
                nextRound = i.getRoundNumber() + 1;
            }
        }
        List<OrderItem> added = new ArrayList<>();
        boolean canComp = actor != null && actor.hasPermission("ORDER_COMP_APPROVE");
        for (ItemRequest ir : request.items()) {
            added.add(buildItem(order, ir, nextRound, actor != null ? actor.getId() : null, canComp));
        }
        existing.addAll(added);
        pricingService.recalculateOrder(order, existing);
        order.setStatus("NEW");
        orderRepository.save(order);
        historyRepository.save(history(order, null, "NEW", actor != null ? actor.getId() : null, "Items added (round " + nextRound + ")", null));
        inventoryService.deductForOrderItems(added);
        RestaurantTable table = order.getTableId() != null ? tableRepository.findById(order.getTableId()).orElse(null) : null;
        routeTickets(order, added, table);
        notifyNewOrder(order, table);
        return toView(order);
    }

    // =====================================================================
    // Cancel item / cancel order
    // =====================================================================
    @Transactional
    public OrderView cancelItem(Long orderId, Long itemId, String reason, AuthUser actor) {
        Order order = requireOrder(orderId);
        OrderItem item = orderItemRepository.findById(itemId)
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Order item not found"));
        if (!item.getOrderId().equals(orderId)) {
            throw ApiException.badRequest("ITEM_NOT_IN_ORDER", "Item does not belong to this order");
        }
        if ("CANCELLED".equals(item.getStatus())) {
            return toView(order);
        }
        if ("SERVED".equals(item.getStatus())) {
            throw ApiException.badRequest("ITEM_ALREADY_SERVED", "Served items cannot be cancelled. Use a refund or adjustment instead.");
        }
        if ("READY".equals(item.getStatus()) || "PREPARING".equals(item.getStatus())) {
            // Allowed but must record reason (kitchen waste) — still respects reason requirement.
        }
        item.setStatus("CANCELLED");
        item.setCancelReason(reason);
        item.setCancelledBy(actor != null ? actor.getId() : null);
        orderItemRepository.save(item);
        historyRepository.save(history(order, item.getStatus(), "ITEM_CANCELLED", actor != null ? actor.getId() : null,
                item.getItemName() + " cancelled: " + reason, null));
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        pricingService.recalculateOrder(order, items);
        orderRepository.save(order);
        refreshTicketStatuses(order, items);
        return toView(order);
    }

    @Transactional
    public OrderView cancelOrder(Long orderId, String reason, AuthUser actor) {
        Order order = requireOrder(orderId);
        if ("COMPLETED".equals(order.getStatus()) || "CLOSED".equals(order.getStatus())) {
            throw ApiException.badRequest("ORDER_FINALIZED", "Completed orders cannot be cancelled. Use a refund instead.");
        }
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        for (OrderItem item : items) {
            if (!"CANCELLED".equals(item.getStatus())) {
                if ("SERVED".equals(item.getStatus()) || "READY".equals(item.getStatus()) || "PREPARING".equals(item.getStatus())) {
                    throw ApiException.badRequest("ORDER_IN_PROGRESS", "Items already in preparation or served cannot be bulk-cancelled. Cancel individual items with a reason.");
                }
                item.setStatus("CANCELLED");
                item.setCancelReason(reason);
                item.setCancelledBy(actor != null ? actor.getId() : null);
            }
        }
        orderItemRepository.saveAll(items);
        order.setStatus("CANCELLED");
        order.setCancellationReason(reason);
        order.setCancelledBy(actor != null ? actor.getId() : null);
        order.setCompletedAt(LocalDateTime.now());
        pricingService.recalculateOrder(order, items);
        orderRepository.save(order);
        historyRepository.save(history(order, null, "CANCELLED", actor != null ? actor.getId() : null, reason, null));
        inventoryService.reverseDeductionForOrderItems(items);
        refreshTicketStatuses(order, items);
        notificationService.notify("ORDER_CANCELLED", "Order cancelled", "Order " + order.getOrderNumber() + " was cancelled: " + reason,
                "WARNING", "RESTAURANT_MANAGER", null, "ORDER", order.getId());
        return toView(order);
    }

    @Transactional
    public OrderView updateItemQuantity(Long orderId, Long itemId, int quantity, String reason, AuthUser actor) {
        Order order = requireOrder(orderId);
        OrderItem item = orderItemRepository.findById(itemId)
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Order item not found"));
        if (!item.getOrderId().equals(orderId)) {
            throw ApiException.badRequest("ITEM_NOT_IN_ORDER", "Item does not belong to this order");
        }
        if ("CANCELLED".equals(item.getStatus()) || "SERVED".equals(item.getStatus())) {
            throw ApiException.badRequest("ITEM_NOT_MODIFIABLE", "This item can no longer be modified");
        }
        if (quantity <= 0) {
            return cancelItem(orderId, itemId, reason != null ? reason : "Quantity set to zero", actor);
        }
        MenuItem mi = menuItemRepository.findById(item.getMenuItemId()).orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Menu item not found"));
        BigDecimal variantPrice = null;
        if (item.getVariantId() != null) {
            variantPrice = variantRepository.findById(item.getVariantId()).map(MenuVariant::getPrice).orElse(null);
        }
        // Recompute addons per unit from stored modifiers.
        BigDecimal addonsPerUnit = BigDecimal.ZERO;
        for (OrderItemModifier mod : modifierRepository.findByOrderItemId(item.getId())) {
            addonsPerUnit = addonsPerUnit.add(Money.nz(mod.getPrice()));
        }
        item.setQuantity(quantity);
        item.setDiscountAmount(Money.zero());
        pricingService.recalculateLine(item, mi, variantPrice, addonsPerUnit, BigDecimal.ZERO);
        orderItemRepository.save(item);
        historyRepository.save(history(order, null, "ITEM_MODIFIED", actor != null ? actor.getId() : null,
                item.getItemName() + " quantity set to " + quantity + (reason != null ? " (" + reason + ")" : ""), null));
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        pricingService.recalculateOrder(order, items);
        orderRepository.save(order);
        return toView(order);
    }

    // =====================================================================
    // Status transitions & KDS
    // =====================================================================
    @Transactional
    public OrderView acceptOrder(Long orderId, AuthUser actor) {
        Order order = requireOrder(orderId);
        if (!"NEW".equals(order.getStatus())) {
            throw ApiException.badRequest("INVALID_STATE", "Only new orders can be accepted.");
        }
        order.setStatus("ACCEPTED");
        orderRepository.save(order);
        historyRepository.save(history(order, "NEW", "ACCEPTED", actor != null ? actor.getId() : null, "Order accepted", null));
        return toView(order);
    }

    @Transactional
    public OrderView markItemStatus(Long orderId, Long itemId, String newStatus, AuthUser actor) {
        Order order = requireOrder(orderId);
        OrderItem item = orderItemRepository.findById(itemId)
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Order item not found"));
        if (!item.getOrderId().equals(orderId)) {
            throw ApiException.badRequest("ITEM_NOT_IN_ORDER", "Item does not belong to this order");
        }
        if ("CANCELLED".equals(item.getStatus())) {
            throw ApiException.badRequest("ITEM_CANCELLED", "Cancelled items cannot be updated.");
        }
        String status = newStatus.trim().toUpperCase();
        if (!Set.of("NEW", "PREPARING", "READY", "SERVED", "CANCELLED").contains(status)) {
            throw ApiException.badRequest("INVALID_STATUS", "Unsupported item status");
        }
        String previous = item.getStatus();
        item.setStatus(status);
        if ("READY".equals(status) && item.getPreparedAt() == null) item.setPreparedAt(LocalDateTime.now());
        if ("SERVED".equals(status)) item.setServedAt(LocalDateTime.now());
        orderItemRepository.save(item);
        historyRepository.save(history(order, previous, status, actor != null ? actor.getId() : null, item.getItemName() + " → " + status, null));
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        pricingService.recalculateOrder(order, items);
        recalcOrderStatusFromItems(order, items);
        orderRepository.save(order);
        refreshTicketStatuses(order, items);
        return toView(order);
    }

    @Transactional
    public OrderView markOrderStatus(Long orderId, String newStatus, String reason, AuthUser actor) {
        Order order = requireOrder(orderId);
        String status = newStatus.trim().toUpperCase();
        if (!Set.of("ACCEPTED", "PREPARING", "PARTIALLY_READY", "READY", "SERVED", "BILLING_REQUESTED", "COMPLETED", "CANCELLED").contains(status)) {
            throw ApiException.badRequest("INVALID_STATUS", "Unsupported order status");
        }
        if ("CANCELLED".equals(status)) {
            return cancelOrder(orderId, reason != null ? reason : "Cancelled", actor);
        }
        String previous = order.getStatus();
        order.setStatus(status);
        if ("COMPLETED".equals(status)) {
            order.setCompletedAt(LocalDateTime.now());
        }
        orderRepository.save(order);
        historyRepository.save(history(order, previous, status, actor != null ? actor.getId() : null, reason != null ? reason : "Status updated", null));
        return toView(order);
    }

    @Transactional
    public OrderView requestBill(Long orderId, AuthUser actor) {
        Order order = requireOrder(orderId);
        if ("CANCELLED".equals(order.getStatus())) {
            throw ApiException.badRequest("ORDER_CANCELLED", "Cancelled order cannot request a bill.");
        }
        order.setStatus("BILLING_REQUESTED");
        orderRepository.save(order);
        historyRepository.save(history(order, null, "BILLING_REQUESTED", actor != null ? actor.getId() : null, "Bill requested", null));
        notificationService.notify("BILL_REQUESTED", "Bill requested",
                "Table " + (order.getTableId() != null ? "order " + order.getOrderNumber() : order.getOrderNumber()) + " requested the bill.",
                "INFO", "CASHIER", null, "ORDER", order.getId());
        return toView(order);
    }

    // ---- Kitchen ticket operations ----
    @Transactional
    public KitchenTicketView kitchenItemAction(Long ticketId, Long ticketItemId, String action, AuthUser actor) {
        KitchenTicket ticket = kitchenTicketRepository.findById(ticketId)
                .orElseThrow(() -> ApiException.notFound("TICKET_NOT_FOUND", "Kitchen ticket not found"));
        KitchenTicketItem ti = kitchenTicketItemRepository.findById(ticketItemId)
                .orElseThrow(() -> ApiException.notFound("TICKET_ITEM_NOT_FOUND", "Ticket item not found"));
        if (!ti.getTicketId().equals(ticketId)) {
            throw ApiException.badRequest("TICKET_ITEM_MISMATCH", "Item does not belong to this ticket");
        }
        String newStatus = switch (action.toLowerCase()) {
            case "start" -> "PREPARING";
            case "ready" -> "READY";
            default -> throw ApiException.badRequest("INVALID_ACTION", "Unsupported kitchen action");
        };
        ti.setStatus(newStatus);
        if ("READY".equals(newStatus)) ti.setCompletedAt(LocalDateTime.now());
        kitchenTicketItemRepository.save(ti);
        // Reflect on order item.
        OrderItem oi = orderItemRepository.findById(ti.getOrderItemId()).orElse(null);
        if (oi != null && !"CANCELLED".equals(oi.getStatus())) {
            oi.setStatus(newStatus);
            if ("READY".equals(newStatus) && oi.getPreparedAt() == null) oi.setPreparedAt(LocalDateTime.now());
            orderItemRepository.save(oi);
        }
        List<KitchenTicketItem> all = kitchenTicketItemRepository.findByTicketId(ticketId);
        boolean allReady = all.stream().allMatch(i -> "READY".equals(i.getStatus()) || "CANCELLED".equals(i.getStatus()));
        boolean anyPreparing = all.stream().anyMatch(i -> "PREPARING".equals(i.getStatus()));
        if ("NEW".equals(ticket.getStatus()) && anyPreparing) {
            ticket.setStatus("PREPARING");
            ticket.setStartedAt(LocalDateTime.now());
        }
        if (allReady) {
            ticket.setStatus("READY");
            ticket.setReadyAt(LocalDateTime.now());
        }
        kitchenTicketRepository.save(ticket);
        syncOrderFromTicket(oi);
        return toKitchenView(ticket);
    }

    @Transactional
    public KitchenTicketView updateKitchenTicketStatus(Long ticketId, String action, AuthUser actor) {
        KitchenTicket ticket = kitchenTicketRepository.findById(ticketId)
                .orElseThrow(() -> ApiException.notFound("TICKET_NOT_FOUND", "Kitchen ticket not found"));
        switch (action.toLowerCase()) {
            case "start" -> {
                ticket.setStatus("PREPARING");
                ticket.setStartedAt(LocalDateTime.now());
                for (KitchenTicketItem i : kitchenTicketItemRepository.findByTicketId(ticketId)) {
                    if ("NEW".equals(i.getStatus())) {
                        i.setStatus("PREPARING");
                        kitchenTicketItemRepository.save(i);
                        syncOrderItemFromKitchen(ticket, i, "PREPARING");
                    }
                }
            }
            case "ready" -> {
                ticket.setStatus("READY");
                ticket.setReadyAt(LocalDateTime.now());
                for (KitchenTicketItem i : kitchenTicketItemRepository.findByTicketId(ticketId)) {
                    if (!"CANCELLED".equals(i.getStatus())) {
                        i.setStatus("READY");
                        i.setCompletedAt(LocalDateTime.now());
                        kitchenTicketItemRepository.save(i);
                        syncOrderItemFromKitchen(ticket, i, "READY");
                    }
                }
            }
            case "complete" -> {
                ticket.setStatus("COMPLETED");
                ticket.setCompletedAt(LocalDateTime.now());
            }
            default -> throw ApiException.badRequest("INVALID_ACTION", "Unsupported kitchen action");
        }
        ticket.setAssignedTo(actor != null ? actor.getId() : ticket.getAssignedTo());
        kitchenTicketRepository.save(ticket);
        if (ticket.getOrderId() != null) {
            orderRepository.findById(ticket.getOrderId()).ifPresent(o -> {
                if ("NEW".equals(o.getKitchenStatus())) {
                    o.setKitchenStatus(ticket.getStatus());
                    orderRepository.save(o);
                }
            });
        }
        return toKitchenView(ticket);
    }

    private void syncOrderItemFromKitchen(KitchenTicket ticket, KitchenTicketItem ti, String status) {
        OrderItem oi = orderItemRepository.findById(ti.getOrderItemId()).orElse(null);
        if (oi != null && !"CANCELLED".equals(oi.getStatus())) {
            oi.setStatus(status);
            if ("READY".equals(status) && oi.getPreparedAt() == null) oi.setPreparedAt(LocalDateTime.now());
            orderItemRepository.save(oi);
        }
        syncOrderFromTicket(oi);
    }

    private void syncOrderFromTicket(OrderItem oi) {
        if (oi == null) return;
        orderRepository.findById(oi.getOrderId()).ifPresent(order -> {
            List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());
            recalcOrderStatusFromItems(order, items);
            orderRepository.save(order);
        });
    }

    // ---- Bar ticket operations ----
    @Transactional
    public BarTicketView barItemAction(Long ticketId, Long ticketItemId, String action, AuthUser actor) {
        BarTicket ticket = barTicketRepository.findById(ticketId)
                .orElseThrow(() -> ApiException.notFound("TICKET_NOT_FOUND", "Bar ticket not found"));
        BarTicketItem ti = barTicketItemRepository.findById(ticketItemId)
                .orElseThrow(() -> ApiException.notFound("TICKET_ITEM_NOT_FOUND", "Ticket item not found"));
        if (!ti.getTicketId().equals(ticketId)) {
            throw ApiException.badRequest("TICKET_ITEM_MISMATCH", "Item does not belong to this ticket");
        }
        String newStatus = switch (action.toLowerCase()) {
            case "start" -> "PREPARING";
            case "ready" -> "READY";
            default -> throw ApiException.badRequest("INVALID_ACTION", "Unsupported bar action");
        };
        ti.setStatus(newStatus);
        if ("READY".equals(newStatus)) ti.setCompletedAt(LocalDateTime.now());
        barTicketItemRepository.save(ti);
        OrderItem oi = orderItemRepository.findById(ti.getOrderItemId()).orElse(null);
        if (oi != null && !"CANCELLED".equals(oi.getStatus())) {
            oi.setStatus(newStatus);
            if ("READY".equals(newStatus) && oi.getPreparedAt() == null) oi.setPreparedAt(LocalDateTime.now());
            orderItemRepository.save(oi);
        }
        List<BarTicketItem> all = barTicketItemRepository.findByTicketId(ticketId);
        boolean allReady = all.stream().allMatch(i -> "READY".equals(i.getStatus()) || "CANCELLED".equals(i.getStatus()));
        boolean anyPreparing = all.stream().anyMatch(i -> "PREPARING".equals(i.getStatus()));
        if ("NEW".equals(ticket.getStatus()) && anyPreparing) {
            ticket.setStatus("PREPARING");
            ticket.setStartedAt(LocalDateTime.now());
        }
        if (allReady) {
            ticket.setStatus("READY");
            ticket.setReadyAt(LocalDateTime.now());
        }
        ticket.setBartenderId(actor != null ? actor.getId() : ticket.getBartenderId());
        barTicketRepository.save(ticket);
        syncOrderFromTicket(oi);
        return toBarView(ticket);
    }

    @Transactional
    public BarTicketView updateBarTicketStatus(Long ticketId, String action, Long ageVerifiedBy, AuthUser actor) {
        BarTicket ticket = barTicketRepository.findById(ticketId)
                .orElseThrow(() -> ApiException.notFound("TICKET_NOT_FOUND", "Bar ticket not found"));
        switch (action.toLowerCase()) {
            case "start" -> {
                ticket.setStatus("PREPARING");
                ticket.setStartedAt(LocalDateTime.now());
                for (BarTicketItem i : barTicketItemRepository.findByTicketId(ticketId)) {
                    if ("NEW".equals(i.getStatus())) {
                        i.setStatus("PREPARING");
                        barTicketItemRepository.save(i);
                        syncOrderItemFromBar(ticket, i, "PREPARING");
                    }
                }
            }
            case "ready" -> {
                ticket.setStatus("READY");
                ticket.setReadyAt(LocalDateTime.now());
                for (BarTicketItem i : barTicketItemRepository.findByTicketId(ticketId)) {
                    if (!"CANCELLED".equals(i.getStatus())) {
                        i.setStatus("READY");
                        i.setCompletedAt(LocalDateTime.now());
                        barTicketItemRepository.save(i);
                        syncOrderItemFromBar(ticket, i, "READY");
                    }
                }
            }
            case "complete" -> {
                ticket.setStatus("COMPLETED");
                ticket.setCompletedAt(LocalDateTime.now());
            }
            case "verify-age" -> {
                ticket.setAgeVerifiedBy(ageVerifiedBy != null ? ageVerifiedBy : (actor != null ? actor.getId() : null));
                ticket.setAgeVerifiedAt(LocalDateTime.now());
            }
            default -> throw ApiException.badRequest("INVALID_ACTION", "Unsupported bar action");
        }
        ticket.setBartenderId(actor != null ? actor.getId() : ticket.getBartenderId());
        barTicketRepository.save(ticket);
        return toBarView(ticket);
    }

    private void syncOrderItemFromBar(BarTicket ticket, BarTicketItem ti, String status) {
        OrderItem oi = orderItemRepository.findById(ti.getOrderItemId()).orElse(null);
        if (oi != null && !"CANCELLED".equals(oi.getStatus())) {
            oi.setStatus(status);
            if ("READY".equals(status) && oi.getPreparedAt() == null) oi.setPreparedAt(LocalDateTime.now());
            orderItemRepository.save(oi);
        }
        syncOrderFromTicket(oi);
    }

    private void recalcOrderStatusFromItems(Order order, List<OrderItem> items) {
        List<OrderItem> active = items.stream().filter(i -> !"CANCELLED".equals(i.getStatus())).toList();
        if (active.isEmpty()) {
            return;
        }
        boolean allServed = active.stream().allMatch(i -> "SERVED".equals(i.getStatus()));
        boolean allReady = active.stream().allMatch(i -> "READY".equals(i.getStatus()) || "SERVED".equals(i.getStatus()));
        boolean anyPreparing = active.stream().anyMatch(i -> "PREPARING".equals(i.getStatus()) || "READY".equals(i.getStatus()) || "SERVED".equals(i.getStatus()));
        if (allServed && !"BILLING_REQUESTED".equals(order.getStatus()) && !"COMPLETED".equals(order.getStatus())) {
            order.setStatus("SERVED");
        } else if (allReady && !"SERVED".equals(order.getStatus()) && !"BILLING_REQUESTED".equals(order.getStatus()) && !"COMPLETED".equals(order.getStatus())) {
            order.setStatus("READY");
        } else if (anyPreparing && "NEW".equals(order.getStatus())) {
            order.setStatus("PREPARING");
        } else if (anyPreparing && "ACCEPTED".equals(order.getStatus())) {
            order.setStatus("PREPARING");
        }
    }

    private void refreshTicketStatuses(Order order, List<OrderItem> items) {
        for (KitchenTicket ticket : kitchenTicketRepository.findByOrderId(order.getId())) {
            List<KitchenTicketItem> tis = kitchenTicketItemRepository.findByTicketId(ticket.getId());
            boolean anyRemaining = tis.stream().anyMatch(t -> !"CANCELLED".equals(t.getStatus()));
            if (!anyRemaining && !"COMPLETED".equals(ticket.getStatus())) {
                ticket.setStatus("COMPLETED");
                ticket.setCompletedAt(LocalDateTime.now());
                kitchenTicketRepository.save(ticket);
            }
        }
        for (BarTicket ticket : barTicketRepository.findByOrderId(order.getId())) {
            List<BarTicketItem> tis = barTicketItemRepository.findByTicketId(ticket.getId());
            boolean anyRemaining = tis.stream().anyMatch(t -> !"CANCELLED".equals(t.getStatus()));
            if (!anyRemaining && !"COMPLETED".equals(ticket.getStatus())) {
                ticket.setStatus("COMPLETED");
                ticket.setCompletedAt(LocalDateTime.now());
                barTicketRepository.save(ticket);
            }
        }
    }

    // =====================================================================
    // Ticket routing
    // =====================================================================
    private void routeTickets(Order order, List<OrderItem> newItems, RestaurantTable table) {
        // Mark cancelled ticket items for cancelled order items.
        for (OrderItem item : newItems) {
            if ("CANCELLED".equals(item.getStatus())) {
                continue;
            }
            List<OrderItemModifier> mods = modifierRepository.findByOrderItemId(item.getId());
            String modText = mods.isEmpty() ? null : String.join(", ", mods.stream().map(OrderItemModifier::getModifierName).toList());
            if ("BAR".equalsIgnoreCase(item.getPrepStation())) {
                BarTicket ticket = barTicketRepository.findByOrderId(order.getId()).stream()
                        .filter(t -> "NEW".equals(t.getStatus()) || "PREPARING".equals(t.getStatus()))
                        .findFirst().orElse(null);
                if (ticket == null) {
                    ticket = new BarTicket();
                    ticket.setOrderId(order.getId());
                    ticket.setTicketNumber(sequenceService.barTicketNumber());
                    ticket.setOrderNumber(order.getOrderNumber());
                    ticket.setTableNumber(table != null ? table.getTableNumber() : null);
                    ticket.setStatus("NEW");
                    ticket.setPriority(Boolean.TRUE.equals(order.getIsComplimentary()) ? "HIGH" : "NORMAL");
                    ticket = barTicketRepository.save(ticket);
                }
                BarTicketItem bi = new BarTicketItem();
                bi.setTicketId(ticket.getId());
                bi.setOrderItemId(item.getId());
                bi.setItemName(item.getItemName() + (item.getVariantName() != null ? " (" + item.getVariantName() + ")" : ""));
                bi.setQuantity(item.getQuantity());
                bi.setModifiers(modText);
                bi.setSpecialInstructions(item.getSpecialInstructions());
                bi.setStatus("NEW");
                barTicketItemRepository.save(bi);
            } else {
                KitchenTicket ticket = kitchenTicketRepository.findByOrderId(order.getId()).stream()
                        .filter(t -> t.getStation().equalsIgnoreCase(item.getPrepStation()) && ("NEW".equals(t.getStatus()) || "PREPARING".equals(t.getStatus())))
                        .findFirst().orElse(null);
                if (ticket == null) {
                    ticket = new KitchenTicket();
                    ticket.setOrderId(order.getId());
                    ticket.setTicketNumber(sequenceService.kitchenTicketNumber());
                    ticket.setStation(item.getPrepStation() == null ? "KITCHEN" : item.getPrepStation());
                    ticket.setOrderNumber(order.getOrderNumber());
                    ticket.setTableNumber(table != null ? table.getTableNumber() : null);
                    ticket.setStatus("NEW");
                    ticket.setPriority("NORMAL");
                    ticket = kitchenTicketRepository.save(ticket);
                }
                KitchenTicketItem ki = new KitchenTicketItem();
                ki.setTicketId(ticket.getId());
                ki.setOrderItemId(item.getId());
                ki.setItemName(item.getItemName() + (item.getVariantName() != null ? " (" + item.getVariantName() + ")" : ""));
                ki.setQuantity(item.getQuantity());
                ki.setModifiers(modText);
                ki.setSpecialInstructions(item.getSpecialInstructions());
                ki.setStatus("NEW");
                kitchenTicketItemRepository.save(ki);
            }
        }
    }

    private void notifyNewOrder(Order order, RestaurantTable table) {
        String tableText = table != null ? "Table " + table.getTableNumber() : "Order";
        boolean hasBar = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId()).stream().anyMatch(i -> "BAR".equalsIgnoreCase(i.getPrepStation()));
        boolean hasKitchen = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId()).stream().anyMatch(i -> !"BAR".equalsIgnoreCase(i.getPrepStation()));
        if (hasKitchen) {
            notificationService.notify("NEW_ORDER", "New kitchen order", tableText + " · " + order.getOrderNumber(), "INFO", "KITCHEN_STAFF", null, "ORDER", order.getId());
            notificationService.broadcast("/topic/kitchen", Map.of("event", "NEW_ORDER", "orderId", order.getId(), "orderNumber", order.getOrderNumber()));
        }
        if (hasBar) {
            notificationService.notify("NEW_ORDER", "New bar order", tableText + " · " + order.getOrderNumber(), "INFO", "BAR_STAFF", null, "ORDER", order.getId());
            notificationService.broadcast("/topic/bar", Map.of("event", "NEW_ORDER", "orderId", order.getId(), "orderNumber", order.getOrderNumber()));
        }
        notificationService.broadcast("/topic/tables", Map.of("event", "TABLE_UPDATED", "tableId", table != null ? table.getId() : 0));
    }

    // =====================================================================
    // Complimentary / Transfer / Merge / Split
    // =====================================================================
    @Transactional
    public OrderView markComplimentary(Long orderId, Long itemId, boolean complimentary, String reason, AuthUser actor) {
        Order order = requireOrder(orderId);
        OrderItem item = orderItemRepository.findById(itemId)
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Order item not found"));
        if (!item.getOrderId().equals(orderId)) {
            throw ApiException.badRequest("ITEM_NOT_IN_ORDER", "Item does not belong to this order");
        }
        if ("CANCELLED".equals(item.getStatus())) {
            throw ApiException.badRequest("ITEM_CANCELLED", "Cancelled items cannot be modified");
        }
        MenuItem mi = menuItemRepository.findById(item.getMenuItemId())
                .orElseThrow(() -> ApiException.notFound("ITEM_NOT_FOUND", "Menu item not found"));
        BigDecimal variantPrice = item.getVariantId() != null
                ? variantRepository.findById(item.getVariantId()).map(MenuVariant::getPrice).orElse(null) : null;
        BigDecimal addonsPerUnit = BigDecimal.ZERO;
        for (OrderItemModifier mod : modifierRepository.findByOrderItemId(item.getId())) {
            addonsPerUnit = addonsPerUnit.add(Money.nz(mod.getPrice()));
        }
        item.setIsComplimentary(complimentary);
        pricingService.recalculateLine(item, mi, variantPrice, addonsPerUnit, BigDecimal.ZERO);
        orderItemRepository.save(item);
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        pricingService.applyOrderDiscount(order, items, order.getDiscountTotal() == null ? BigDecimal.ZERO : order.getDiscountTotal());
        orderRepository.save(order);
        historyRepository.save(history(order, null, complimentary ? "ITEM_COMPLIMENTARY" : "ITEM_COMP_REMOVED",
                actor != null ? actor.getId() : null, item.getItemName() + (complimentary ? " marked complimentary" : " complimentary removed")
                        + (reason != null ? " (" + reason + ")" : ""), null));
        if (complimentary) {
            notificationService.notify("COMPLIMENTARY", "Complimentary item approved",
                    item.getItemName() + " on order " + order.getOrderNumber() + (reason != null ? " — " + reason : ""),
                    "WARNING", "GENERAL_MANAGER", null, "ORDER", order.getId());
        }
        return toView(order);
    }

    @Transactional
    public OrderView transferOrder(Long orderId, Long targetTableId, String reason, AuthUser actor) {
        Order order = requireOrder(orderId);
        if ("COMPLETED".equals(order.getStatus()) || "CANCELLED".equals(order.getStatus()) || "MERGED".equals(order.getStatus())) {
            throw ApiException.badRequest("ORDER_CLOSED", "Closed orders cannot be transferred.");
        }
        RestaurantTable target = tableRepository.findById(targetTableId)
                .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Target table not found"));
        if (!Boolean.TRUE.equals(target.getIsActive())) {
            throw ApiException.badRequest("TABLE_INACTIVE", "Target table is not active.");
        }
        if (target.getMergedIntoTableId() != null) {
            target = tableRepository.findById(target.getMergedIntoTableId()).orElse(target);
        }
        Long previousTableId = order.getTableId();
        final Long resolvedTableId = target.getId();
        order.setTableId(resolvedTableId);
        if (order.getTableSessionId() != null) {
            tableSessionRepository.findById(order.getTableSessionId()).ifPresent(sess -> {
                sess.setTableId(resolvedTableId);
                tableSessionRepository.save(sess);
            });
        }
        orderRepository.save(order);
        historyRepository.save(history(order, null, "TRANSFERRED", actor != null ? actor.getId() : null,
                "Transferred from table " + previousTableId + " to table " + target.getTableNumber() + (reason != null ? " (" + reason + ")" : ""), null));
        // Update open tickets' table number.
        for (KitchenTicket t : kitchenTicketRepository.findByOrderId(orderId)) {
            if (!"COMPLETED".equals(t.getStatus())) {
                t.setTableNumber(target.getTableNumber());
                kitchenTicketRepository.save(t);
            }
        }
        for (BarTicket t : barTicketRepository.findByOrderId(orderId)) {
            if (!"COMPLETED".equals(t.getStatus())) {
                t.setTableNumber(target.getTableNumber());
                barTicketRepository.save(t);
            }
        }
        notificationService.broadcast("/topic/tables", Map.of("event", "TABLE_UPDATED", "tableId", target.getId()));
        return toView(order);
    }

    @Transactional
    public OrderView mergeOrders(List<Long> sourceOrderIds, Long targetTableId, String reason, AuthUser actor) {
        RestaurantTable target = tableRepository.findById(targetTableId)
                .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Target table not found"));
        List<Order> sources = orderRepository.findAllById(sourceOrderIds);
        if (sources.isEmpty()) {
            throw ApiException.badRequest("NO_SOURCE_ORDERS", "No source orders found to merge.");
        }
        Order targetOrder = orderRepository.findFirstByTableIdAndStatusInOrderByPlacedAtDesc(target.getId(), ACTIVE_STATUSES)
                .orElse(null);
        if (targetOrder == null) {
            // No existing order on the target table — move the first source order there.
            targetOrder = sources.get(0);
            targetOrder.setTableId(target.getId());
            orderRepository.save(targetOrder);
        }
        final Long targetOrderId = targetOrder.getId();
        List<Long> toMoveIds = sources.stream().map(Order::getId).filter(id -> !id.equals(targetOrderId)).toList();
        if (toMoveIds.isEmpty()) {
            throw ApiException.badRequest("NOTHING_TO_MERGE", "Select at least one other order to merge.");
        }
        for (Long sid : toMoveIds) {
            Order src = orderRepository.findById(sid).orElseThrow();
            if (!ACTIVE_STATUSES.contains(src.getStatus())) {
                throw ApiException.badRequest("ORDER_CLOSED", "Only open orders can be merged.");
            }
            List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(sid);
            for (OrderItem item : items) {
                item.setOrderId(targetOrderId);
            }
            orderItemRepository.saveAll(items);
            src.setStatus("MERGED");
            src.setCancellationReason("Merged into " + targetOrder.getOrderNumber() + (reason != null ? " — " + reason : ""));
            src.setCompletedAt(LocalDateTime.now());
            orderRepository.save(src);
        }
        List<OrderItem> all = orderItemRepository.findByOrderIdOrderByIdAsc(targetOrderId);
        pricingService.recalculateOrder(targetOrder, all);
        orderRepository.save(targetOrder);
        historyRepository.save(history(targetOrder, null, "MERGED", actor != null ? actor.getId() : null,
                "Merged orders " + toMoveIds + " into " + targetOrder.getOrderNumber(), null));
        return toView(targetOrder);
    }

    @Transactional
    public OrderView splitOrder(Long orderId, List<Long> orderItemIds, Long targetTableId, String reason, AuthUser actor) {
        Order source = requireOrder(orderId);
        if (!ACTIVE_STATUSES.contains(source.getStatus())) {
            throw ApiException.badRequest("ORDER_CLOSED", "Closed orders cannot be split.");
        }
        List<OrderItem> allItems = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        List<OrderItem> selected = allItems.stream().filter(i -> orderItemIds.contains(i.getId())).toList();
        if (selected.isEmpty()) {
            throw ApiException.badRequest("NO_ITEMS_SELECTED", "Select items to move to the new order.");
        }
        if (selected.size() == allItems.size()) {
            throw ApiException.badRequest("SPLIT_ALL_ITEMS", "Cannot split all items of an order.");
        }
        if (targetTableId != null) {
            RestaurantTable target = tableRepository.findById(targetTableId)
                    .orElseThrow(() -> ApiException.notFound("TABLE_NOT_FOUND", "Target table not found"));
            if (!Boolean.TRUE.equals(target.getIsActive())) {
                throw ApiException.badRequest("TABLE_INACTIVE", "Target table is not active.");
            }
        }
        Order newOrder = new Order();
        newOrder.setOrderNumber(sequenceService.orderNumber());
        newOrder.setOrderType(source.getOrderType());
        newOrder.setTableId(targetTableId != null ? targetTableId : source.getTableId());
        newOrder.setCustomerId(source.getCustomerId());
        newOrder.setGuestCount(1);
        newOrder.setWaiterId(source.getWaiterId());
        newOrder.setStatus("NEW");
        newOrder.setPaymentStatus("UNPAID");
        newOrder.setKitchenStatus("NEW");
        newOrder.setBarStatus("NEW");
        newOrder.setIsComplimentary(false);
        newOrder.setPlacedAt(LocalDateTime.now());
        newOrder.setCreatedBy(actor != null ? actor.getId() : null);
        newOrder.setSubtotal(Money.zero());
        newOrder.setDiscountTotal(Money.zero());
        newOrder.setTaxableAmount(Money.zero());
        newOrder.setCgstTotal(Money.zero());
        newOrder.setSgstTotal(Money.zero());
        newOrder.setServiceCharge(Money.zero());
        newOrder.setRoundOff(Money.zero());
        newOrder.setTotalAmount(Money.zero());
        newOrder = orderRepository.save(newOrder);
        for (OrderItem item : selected) {
            item.setOrderId(newOrder.getId());
        }
        orderItemRepository.saveAll(selected);
        List<OrderItem> remaining = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        pricingService.recalculateOrder(source, remaining);
        orderRepository.save(source);
        List<OrderItem> moved = orderItemRepository.findByOrderIdOrderByIdAsc(newOrder.getId());
        pricingService.recalculateOrder(newOrder, moved);
        orderRepository.save(newOrder);
        historyRepository.save(history(source, null, "SPLIT", actor != null ? actor.getId() : null,
                "Split " + selected.size() + " item(s) into " + newOrder.getOrderNumber() + (reason != null ? " (" + reason + ")" : ""), null));
        return toView(newOrder);
    }

    // =====================================================================
    // Reads
    // =====================================================================
    public Order requireOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("ORDER_NOT_FOUND", "Order not found"));
    }

    @Transactional(readOnly = true)
    public OrderView toView(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());
        Map<Long, List<OrderItemModifier>> modsByItem = new HashMap<>();
        for (OrderItem item : items) {
            modsByItem.put(item.getId(), modifierRepository.findByOrderItemId(item.getId()));
        }
        List<OrderItemView> itemViews = items.stream().map(i -> new OrderItemView(
                i.getId(), i.getMenuItemId(), i.getItemName(), i.getVariantName(), i.getQuantity(),
                i.getUnitPrice(), i.getAddonsTotal(), i.getLineSubtotal(), i.getDiscountAmount(),
                i.getTaxRatePercent(), i.getTaxAmount(), i.getLineTotal(), i.getPrepStation(),
                i.getIsAlcoholic(), i.getSpecialInstructions(), i.getStatus(), i.getIsComplimentary(),
                i.getCancelReason(), i.getRoundNumber(),
                str(i.getPreparedAt()), str(i.getServedAt()),
                modsByItem.getOrDefault(i.getId(), List.of()).stream()
                        .map(m -> new ModifierView(m.getId(), m.getAddonId(), m.getModifierName(), m.getPrice(), 1)).toList(),
                str(i.getCreatedAt()))).toList();
        String tableNumber = order.getTableId() != null
                ? tableRepository.findById(order.getTableId()).map(RestaurantTable::getTableNumber).orElse(null) : null;
        String waiterName = order.getWaiterId() != null
                ? userRepository.findById(order.getWaiterId()).map(User::getFullName).orElse(null) : null;
        String customerName = order.getCustomerId() != null
                ? customerRepository.findById(order.getCustomerId()).map(Customer::getFullName).orElse(null) : null;
        BigDecimal paid = BigDecimal.ZERO;
        BigDecimal balance = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
        if ("PAID".equals(order.getPaymentStatus())) {
            paid = order.getTotalAmount();
            balance = BigDecimal.ZERO;
        }
        return new OrderView(order.getId(), order.getOrderNumber(), order.getOrderType(), order.getTableId(), tableNumber,
                order.getTableSessionId(), order.getCustomerId(), customerName, order.getGuestCount(), order.getWaiterId(),
                waiterName, order.getStatus(), Money.scale(order.getSubtotal()), Money.scale(order.getDiscountTotal()),
                Money.scale(order.getTaxableAmount()), Money.scale(order.getCgstTotal()), Money.scale(order.getSgstTotal()),
                Money.scale(order.getServiceCharge()), Money.scale(order.getRoundOff()), Money.scale(order.getTotalAmount()),
                order.getPaymentStatus(), order.getSpecialInstructions(), order.getKitchenStatus(), order.getBarStatus(),
                order.getIsComplimentary(), order.getCancellationReason(), str(order.getPlacedAt()),
                str(order.getCompletedAt()), itemViews, str(order.getCreatedAt()), paid, balance);
    }

    public KitchenTicketView toKitchenView(KitchenTicket ticket) {
        List<TicketItemView> items = kitchenTicketItemRepository.findByTicketId(ticket.getId()).stream()
                .map(i -> new TicketItemView(i.getId(), i.getOrderItemId(), i.getItemName(), i.getQuantity(),
                        i.getModifiers(), i.getSpecialInstructions(), i.getStatus(), str(i.getCompletedAt()))).toList();
        return new KitchenTicketView(ticket.getId(), ticket.getTicketNumber(), ticket.getOrderId(), ticket.getOrderNumber(),
                ticket.getTableNumber(), ticket.getStation(), ticket.getStatus(), ticket.getPriority(), ticket.getNotes(),
                str(ticket.getStartedAt()), str(ticket.getReadyAt()), str(ticket.getCompletedAt()), str(ticket.getCreatedAt()), items);
    }

    public BarTicketView toBarView(BarTicket ticket) {
        List<TicketItemView> items = barTicketItemRepository.findByTicketId(ticket.getId()).stream()
                .map(i -> new TicketItemView(i.getId(), i.getOrderItemId(), i.getItemName(), i.getQuantity(),
                        i.getModifiers(), i.getSpecialInstructions(), i.getStatus(), str(i.getCompletedAt()))).toList();
        return new BarTicketView(ticket.getId(), ticket.getTicketNumber(), ticket.getOrderId(), ticket.getOrderNumber(),
                ticket.getTableNumber(), ticket.getStatus(), ticket.getPriority(), ticket.getNotes(),
                ticket.getAgeVerifiedBy(), str(ticket.getAgeVerifiedAt()), str(ticket.getStartedAt()), str(ticket.getReadyAt()),
                str(ticket.getCompletedAt()), str(ticket.getCreatedAt()), items);
    }

    private OrderStatusHistory history(Order order, String from, String to, Long userId, String notes, String reason) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.setOrderId(order.getId());
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setChangedBy(userId);
        String n = notes != null ? notes : "";
        if (reason != null && !reason.isBlank()) {
            n = n + (n.isBlank() ? "" : " | ") + "Reason: " + reason;
        }
        h.setNotes(n.length() > 500 ? n.substring(0, 500) : n);
        return h;
    }

    public static String str(LocalDateTime t) {
        return t == null ? null : t.toString();
    }
}
