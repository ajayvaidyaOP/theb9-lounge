package com.b9lounge.controller;

import com.b9lounge.common.ApiResponse;
import com.b9lounge.common.PageResponse;
import com.b9lounge.common.exception.ApiException;
import com.b9lounge.dto.OrderDtos.*;
import com.b9lounge.entity.Order;
import com.b9lounge.entity.TableSession;
import com.b9lounge.repository.*;
import com.b9lounge.security.AuthUser;
import com.b9lounge.security.CurrentUser;
import com.b9lounge.security.service.AuthService;
import com.b9lounge.service.OrderService;
import com.b9lounge.service.QrVerificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
public class OrderController {

    private final OrderService orderService;
    private final OrderRepository orderRepository;
    private final TableSessionRepository tableSessionRepository;
    private final KitchenTicketRepository kitchenTicketRepository;
    private final BarTicketRepository barTicketRepository;

    public OrderController(OrderService orderService, OrderRepository orderRepository,
                           TableSessionRepository tableSessionRepository, KitchenTicketRepository kitchenTicketRepository,
                           BarTicketRepository barTicketRepository) {
        this.orderService = orderService;
        this.orderRepository = orderRepository;
        this.tableSessionRepository = tableSessionRepository;
        this.kitchenTicketRepository = kitchenTicketRepository;
        this.barTicketRepository = barTicketRepository;
    }

    // =====================================================================
    // CUSTOMER QR ORDER FLOW (session token — NOT a staff JWT)
    // =====================================================================
    public record CustomerOrderRequest(
            String sessionToken,
            String orderType,
            @Valid @NotEmpty(message = "At least one item is required") List<ItemRequest> items,
            String specialInstructions,
            Integer guestCount,
            String clientRequestId,
            BigDecimal latitude,
            BigDecimal longitude,
            String deviceFingerprint) {
    }

    @PostMapping("/qr/order")
    @PreAuthorize("permitAll()")
    public ApiResponse<OrderView> placeCustomerOrder(@Valid @RequestBody CustomerOrderRequest body, HttpServletRequest http) {
        CreateOrderRequest req = new CreateOrderRequest(
                "DINE_IN_QR", null, null, body.guestCount(), null, body.specialInstructions(),
                body.items(), body.clientRequestId(), body.sessionToken());
        OrderService.HttpServletRequestCtx ctx = new OrderService.HttpServletRequestCtx(
                body.latitude(), body.longitude(), body.deviceFingerprint(), QrVerificationService.clientIp(http));
        OrderView view = orderService.createOrder(req, null, QrVerificationService.clientIp(http), ctx);
        return ApiResponse.ok("Order placed successfully", view);
    }

    public record CustomerAddItemsRequest(
            String sessionToken,
            @Valid @NotEmpty List<ItemRequest> items,
            String clientRequestId,
            BigDecimal latitude,
            BigDecimal longitude,
            String deviceFingerprint) {
    }

    @PostMapping("/qr/order/{orderId}/items")
    @PreAuthorize("permitAll()")
    public ApiResponse<OrderView> addCustomerItems(@PathVariable Long orderId, @Valid @RequestBody CustomerAddItemsRequest body) {
        TableSession session = requireCustomerSession(body.sessionToken());
        Order order = orderService.requireOrder(orderId);
        if (order.getTableSessionId() == null || !order.getTableSessionId().equals(session.getId())) {
            throw ApiException.forbidden("SESSION_MISMATCH", "This order belongs to a different table session.");
        }
        OrderService.HttpServletRequestCtx ctx = new OrderService.HttpServletRequestCtx(
                body.latitude(), body.longitude(), body.deviceFingerprint(), null);
        return ApiResponse.ok("Items added", orderService.addItems(orderId, new AddItemsRequest(body.items(), body.clientRequestId()), null, ctx));
    }

    @PostMapping("/qr/order/{orderId}/request-bill")
    @PreAuthorize("permitAll()")
    public ApiResponse<OrderView> customerRequestBill(@PathVariable Long orderId, @RequestParam String sessionToken) {
        TableSession session = requireCustomerSession(sessionToken);
        Order order = orderService.requireOrder(orderId);
        if (order.getTableSessionId() == null || !order.getTableSessionId().equals(session.getId())) {
            throw ApiException.forbidden("SESSION_MISMATCH", "This order belongs to a different table session.");
        }
        return ApiResponse.ok(orderService.requestBill(orderId, null));
    }

    private TableSession requireCustomerSession(String token) {
        if (token == null || token.isBlank()) {
            throw ApiException.forbidden("SESSION_REQUIRED", "Please scan the QR code at your table to place an order.");
        }
        TableSession session = tableSessionRepository.findBySessionTokenHash(AuthService.sha256(token))
                .orElseThrow(() -> ApiException.forbidden("SESSION_INVALID", "Your table session is not valid. Please scan the QR code at your table again."));
        if (!QrVerificationService.sessionValid(session)) {
            throw ApiException.forbidden("SESSION_EXPIRED", "Your table session has expired. Please scan the QR code at your table again.");
        }
        return session;
    }

    // =====================================================================
    // STAFF ORDER MANAGEMENT
    // =====================================================================
    @PostMapping("/orders")
    @PreAuthorize("hasAuthority('PERM_ORDER_CREATE')")
    public ApiResponse<OrderView> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        if ("DINE_IN_QR".equalsIgnoreCase(request.orderType())) {
            throw ApiException.badRequest("INVALID_ORDER_TYPE", "QR orders must be placed from the customer table flow.");
        }
        AuthUser actor = CurrentUser.get();
        return ApiResponse.ok("Order created", orderService.createOrder(request, actor, null, null));
    }

    @GetMapping("/orders")
    @PreAuthorize("hasAuthority('PERM_ORDER_VIEW')")
    public ApiResponse<PageResponse<OrderView>> listOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String orderType,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) Long tableId,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "placedAt,desc") String sort) {
        PageRequest pageable = buildPageable(page, size, sort);
        Specification<Order> spec = (root, query, cb) -> cb.conjunction();
        if (status != null && !status.isBlank()) {
            List<String> statuses = Arrays.stream(status.split(",")).map(String::trim).map(String::toUpperCase).toList();
            spec = spec.and((root, query, cb) -> root.get("status").in(statuses));
        }
        if (orderType != null && !orderType.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("orderType"), orderType.toUpperCase()));
        }
        if (paymentStatus != null && !paymentStatus.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("paymentStatus"), paymentStatus.toUpperCase()));
        }
        if (tableId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("tableId"), tableId));
        }
        if (date != null && !date.isBlank()) {
            LocalDate d = LocalDate.parse(date);
            LocalDateTime start = d.atStartOfDay();
            LocalDateTime end = d.plusDays(1).atStartOfDay();
            spec = spec.and((root, query, cb) -> cb.and(cb.greaterThanOrEqualTo(root.get("placedAt"), start), cb.lessThan(root.get("placedAt"), end)));
        }
        if (from != null && !from.isBlank()) {
            LocalDateTime start = LocalDate.parse(from).atStartOfDay();
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("placedAt"), start));
        }
        if (to != null && !to.isBlank()) {
            LocalDateTime end = LocalDate.parse(to).plusDays(1).atStartOfDay();
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("placedAt"), end));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.get("orderNumber")), like));
        }
        Page<Order> result = orderRepository.findAll(spec, pageable);
        return ApiResponse.ok(PageResponse.from(result, orderService::toView));
    }

    @GetMapping("/orders/{id}")
    @PreAuthorize("hasAuthority('PERM_ORDER_VIEW')")
    public ApiResponse<OrderView> getOrder(@PathVariable Long id) {
        return ApiResponse.ok(orderService.toView(orderService.requireOrder(id)));
    }

    @PostMapping("/orders/{id}/items")
    @PreAuthorize("hasAuthority('PERM_ORDER_MANAGE')")
    public ApiResponse<OrderView> addItems(@PathVariable Long id, @Valid @RequestBody AddItemsRequest request) {
        return ApiResponse.ok(orderService.addItems(id, request, CurrentUser.get(), null));
    }

    @PostMapping("/orders/{id}/items/{itemId}/cancel")
    @PreAuthorize("hasAuthority('PERM_ORDER_CANCEL')")
    public ApiResponse<OrderView> cancelItem(@PathVariable Long id, @PathVariable Long itemId,
                                             @Valid @RequestBody CancelItemRequest request) {
        return ApiResponse.ok(orderService.cancelItem(id, itemId, request.reason(), CurrentUser.get()));
    }

    @PatchMapping("/orders/{id}/items/{itemId}/quantity")
    @PreAuthorize("hasAuthority('PERM_ORDER_MANAGE')")
    public ApiResponse<OrderView> updateQuantity(@PathVariable Long id, @PathVariable Long itemId,
                                                 @Valid @RequestBody UpdateItemQuantityRequest request) {
        return ApiResponse.ok(orderService.updateItemQuantity(id, itemId, request.quantity(), request.reason(), CurrentUser.get()));
    }

    @PostMapping("/orders/{id}/cancel")
    @PreAuthorize("hasAuthority('PERM_ORDER_CANCEL')")
    public ApiResponse<OrderView> cancelOrder(@PathVariable Long id, @Valid @RequestBody CancelItemRequest request) {
        return ApiResponse.ok(orderService.cancelOrder(id, request.reason(), CurrentUser.get()));
    }

    @PostMapping("/orders/{id}/accept")
    @PreAuthorize("hasAuthority('PERM_ORDER_MANAGE')")
    public ApiResponse<OrderView> acceptOrder(@PathVariable Long id) {
        return ApiResponse.ok(orderService.acceptOrder(id, CurrentUser.get()));
    }

    @PostMapping("/orders/{id}/items/{itemId}/status")
    @PreAuthorize("hasAuthority('PERM_ORDER_MANAGE') or hasAuthority('PERM_KITCHEN_MANAGE') or hasAuthority('PERM_BAR_MANAGE')")
    public ApiResponse<OrderView> markItemStatus(@PathVariable Long id, @PathVariable Long itemId,
                                                 @RequestBody Map<String, String> body) {
        return ApiResponse.ok(orderService.markItemStatus(id, itemId, body.get("status"), CurrentUser.get()));
    }

    @PostMapping("/orders/{id}/status")
    @PreAuthorize("hasAuthority('PERM_ORDER_MANAGE')")
    public ApiResponse<OrderView> markOrderStatus(@PathVariable Long id, @Valid @RequestBody OrderStatusRequest request) {
        return ApiResponse.ok(orderService.markOrderStatus(id, request.status(), request.reason(), CurrentUser.get()));
    }

    @PostMapping("/orders/{id}/request-bill")
    @PreAuthorize("hasAuthority('PERM_ORDER_VIEW')")
    public ApiResponse<OrderView> requestBill(@PathVariable Long id) {
        return ApiResponse.ok(orderService.requestBill(id, CurrentUser.get()));
    }

    @PostMapping("/orders/{id}/items/{itemId}/complimentary")
    @PreAuthorize("hasAuthority('PERM_ORDER_COMP_APPROVE')")
    public ApiResponse<OrderView> markComplimentary(@PathVariable Long id, @PathVariable Long itemId,
                                                    @Valid @RequestBody ComplimentaryRequest request) {
        return ApiResponse.ok("Complimentary status updated",
                orderService.markComplimentary(id, itemId, request.complimentary(), request.reason(), CurrentUser.get()));
    }

    @PostMapping("/orders/{id}/transfer")
    @PreAuthorize("hasAuthority('PERM_ORDER_MANAGE')")
    public ApiResponse<OrderView> transferOrder(@PathVariable Long id, @Valid @RequestBody TransferOrderRequest request) {
        return ApiResponse.ok("Order transferred", orderService.transferOrder(id, request.targetTableId(), request.reason(), CurrentUser.get()));
    }

    @PostMapping("/orders/merge")
    @PreAuthorize("hasAuthority('PERM_ORDER_MANAGE')")
    public ApiResponse<OrderView> mergeOrders(@Valid @RequestBody MergeOrdersRequest request) {
        return ApiResponse.ok("Orders merged", orderService.mergeOrders(request.sourceOrderIds(), request.targetTableId(), request.reason(), CurrentUser.get()));
    }

    @PostMapping("/orders/{id}/split")
    @PreAuthorize("hasAuthority('PERM_ORDER_MANAGE')")
    public ApiResponse<OrderView> splitOrder(@PathVariable Long id, @Valid @RequestBody SplitOrderRequest request) {
        return ApiResponse.ok("Order split", orderService.splitOrder(id, request.orderItemIds(), request.targetTableId(), request.reason(), CurrentUser.get()));
    }

    // =====================================================================
    // KITCHEN DISPLAY
    // =====================================================================
    @GetMapping("/kitchen/tickets")
    @PreAuthorize("hasAuthority('PERM_KITCHEN_VIEW')")
    public ApiResponse<List<KitchenTicketView>> kitchenTickets(@RequestParam(required = false) String station,
                                                               @RequestParam(defaultValue = "true") boolean activeOnly) {
        List<com.b9lounge.entity.KitchenTicket> tickets = activeOnly
                ? kitchenTicketRepository.findByStatusInOrderByCreatedAtAsc(List.of("NEW", "PREPARING", "READY"))
                : kitchenTicketRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
        if (station != null && !station.isBlank()) {
            tickets = tickets.stream().filter(t -> station.equalsIgnoreCase(t.getStation())).toList();
        }
        return ApiResponse.ok(tickets.stream().map(orderService::toKitchenView).toList());
    }

    @PostMapping("/kitchen/tickets/{ticketId}/items/{itemId}/{action}")
    @PreAuthorize("hasAuthority('PERM_KITCHEN_MANAGE')")
    public ApiResponse<KitchenTicketView> kitchenItemAction(@PathVariable Long ticketId, @PathVariable Long itemId,
                                                            @PathVariable String action) {
        return ApiResponse.ok(orderService.kitchenItemAction(ticketId, itemId, action, CurrentUser.get()));
    }

    @PostMapping("/kitchen/tickets/{ticketId}/{action}")
    @PreAuthorize("hasAuthority('PERM_KITCHEN_MANAGE')")
    public ApiResponse<KitchenTicketView> kitchenTicketAction(@PathVariable Long ticketId, @PathVariable String action) {
        return ApiResponse.ok(orderService.updateKitchenTicketStatus(ticketId, action, CurrentUser.get()));
    }

    // =====================================================================
    // BAR DISPLAY
    // =====================================================================
    @GetMapping("/bar/tickets")
    @PreAuthorize("hasAuthority('PERM_BAR_VIEW')")
    public ApiResponse<List<BarTicketView>> barTickets(@RequestParam(defaultValue = "true") boolean activeOnly) {
        List<com.b9lounge.entity.BarTicket> tickets = activeOnly
                ? barTicketRepository.findByStatusInOrderByCreatedAtAsc(List.of("NEW", "PREPARING", "READY"))
                : barTicketRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(tickets.stream().map(orderService::toBarView).toList());
    }

    @PostMapping("/bar/tickets/{ticketId}/items/{itemId}/{action}")
    @PreAuthorize("hasAuthority('PERM_BAR_MANAGE')")
    public ApiResponse<BarTicketView> barItemAction(@PathVariable Long ticketId, @PathVariable Long itemId,
                                                    @PathVariable String action) {
        return ApiResponse.ok(orderService.barItemAction(ticketId, itemId, action, CurrentUser.get()));
    }

    @PostMapping("/bar/tickets/{ticketId}/{action}")
    @PreAuthorize("hasAuthority('PERM_BAR_MANAGE')")
    public ApiResponse<BarTicketView> barTicketAction(@PathVariable Long ticketId, @PathVariable String action,
                                                      @RequestParam(required = false) Long ageVerifiedBy) {
        return ApiResponse.ok(orderService.updateBarTicketStatus(ticketId, action, ageVerifiedBy, CurrentUser.get()));
    }

    private static PageRequest buildPageable(int page, int size, String sort) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        String[] parts = sort == null ? new String[]{"placedAt", "desc"} : sort.split(",");
        String prop = parts[0].trim();
        Sort.Direction dir = parts.length > 1 && parts[1].trim().equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(safePage, safeSize, Sort.by(dir, prop));
    }
}
