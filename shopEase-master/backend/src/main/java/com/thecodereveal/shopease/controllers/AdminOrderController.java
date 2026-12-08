package com.thecodereveal.shopease.controllers;

import com.thecodereveal.shopease.dto.*;
import com.thecodereveal.shopease.services.AdminOrderService;
import com.thecodereveal.shopease.services.OrderRefundService;
import com.thecodereveal.shopease.services.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/orders")
@CrossOrigin
public class AdminOrderController {
    private final AdminOrderService adminOrderService;
    private final OrderService orderService;
    private final OrderRefundService refundService;

    public AdminOrderController(AdminOrderService adminOrderService, OrderService orderService,
                                OrderRefundService refundService) {
        this.adminOrderService = adminOrderService;
        this.orderService = orderService;
        this.refundService = refundService;
    }

    @GetMapping
    public ResponseEntity<AdminOrderPage> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String orderStatus,
            @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String refundStatus,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "orderDate") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection) {
        return ResponseEntity.ok(adminOrderService.search(page, size, q, orderStatus,
                paymentMethod, paymentStatus, refundStatus, from, to, sortBy, sortDirection));
    }

    @GetMapping("/statistics")
    public ResponseEntity<AdminOrderStatistics> statistics() {
        return ResponseEntity.ok(adminOrderService.statistics());
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderDetails> get(@PathVariable UUID id) {
        return ResponseEntity.ok(adminOrderService.get(id));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<OrderStatusHistoryDto>> history(@PathVariable UUID id) {
        return ResponseEntity.ok(adminOrderService.history(id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<OrderDetails> updateStatus(@PathVariable UUID id,
                                                     @RequestBody OrderStatusUpdateRequest request,
                                                     Principal principal) {
        return ResponseEntity.ok(adminOrderService.updateStatus(id, request.getStatus(), request.getNote(), principal.getName()));
    }

    @PostMapping("/{id}/confirm-cod")
    public ResponseEntity<OrderDetails> confirmCod(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(adminOrderService.confirmCod(id, principal.getName()));
    }

    @PostMapping("/{id}/confirm-cod-payment")
    public ResponseEntity<OrderDetails> confirmCodPayment(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(adminOrderService.confirmCodPayment(id, principal.getName()));
    }

    @PatchMapping("/{id}/shipment")
    public ResponseEntity<OrderDetails> shipment(@PathVariable UUID id,
                                                  @RequestBody ShipmentUpdateRequest request,
                                                  Principal principal) {
        return ResponseEntity.ok(adminOrderService.updateShipment(id, request, principal.getName()));
    }

    @PatchMapping("/{id}/expected-delivery")
    public ResponseEntity<OrderDetails> expectedDelivery(@PathVariable UUID id,
                                                          @RequestBody ExpectedDeliveryRequest request,
                                                          Principal principal) {
        return ResponseEntity.ok(adminOrderService.updateExpectedDelivery(id, request.getExpectedDeliveryDate(), principal.getName()));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<OrderActionResponse> cancel(@PathVariable UUID id,
                                                       @RequestBody(required = false) CancelOrderRequest request,
                                                       Principal principal) {
        OrderActionResponse response = orderService.cancelOrderAsAdmin(
                id, request == null ? "Admin cancelled the order" : request.getReason(), principal);
        try { refundService.processForOrder(id); }
        catch (RuntimeException ignored) { /* queued reconciliation will retry */ }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/refund")
    public ResponseEntity<OrderActionResponse> refund(@PathVariable UUID id) {
        OrderActionResponse response = adminOrderService.requestRefund(id);
        try { refundService.processForOrder(id); }
        catch (RuntimeException ignored) { /* queued reconciliation will retry */ }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/refund/retry")
    public ResponseEntity<Void> retryRefund(@PathVariable UUID id) {
        refundService.retryFailed(id);
        return ResponseEntity.noContent().build();
    }
}
