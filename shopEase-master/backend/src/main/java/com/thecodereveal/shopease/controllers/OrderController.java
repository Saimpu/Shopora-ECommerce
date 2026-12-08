package com.thecodereveal.shopease.controllers;

import com.thecodereveal.shopease.auth.dto.OrderResponse;
import com.thecodereveal.shopease.dto.OrderDetails;
import com.thecodereveal.shopease.dto.OrderRequest;
import com.thecodereveal.shopease.dto.OrderActionResponse;
import com.thecodereveal.shopease.dto.CancelOrderRequest;
import com.thecodereveal.shopease.dto.OrderDetails;
import com.thecodereveal.shopease.dto.RefundDetails;
import com.thecodereveal.shopease.services.OrderService;
import com.thecodereveal.shopease.services.OrderRefundService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/order")
@CrossOrigin
public class OrderController {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRefundService refundService;

    // Create order
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestBody OrderRequest orderRequest,
            Principal principal) throws Exception {

        OrderResponse response =
                orderService.createOrder(
                        orderRequest, principal
                );

        return new ResponseEntity<>(
                response, HttpStatus.CREATED
        );
    }

    // Verify payment
    @PostMapping("/update-payment")
    public ResponseEntity<Map<String, String>> updatePaymentStatus(
            @RequestBody Map<String, String> request,
            Principal principal) throws Exception {

        Map<String, String> response =
                orderService.updateStatus(
                        request.get("paymentIntent"),
                        principal
                );

        if ("REFUND_PENDING".equals(response.get("status"))) {
            try { refundService.process(UUID.fromString(response.get("refundId"))); }
            catch (RuntimeException ignored) { /* queued reconciliation will retry */ }
        }

        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/retry-payment")
    public ResponseEntity<OrderResponse> retryPayment(@PathVariable UUID id, Principal principal) throws Exception {
        OrderResponse response = orderService.retryPayment(id, principal);
        if ("EXPIRED".equals(response.getPaymentStatus())) {
            try { refundService.processForOrder(id); }
            catch (RuntimeException ignored) { /* the scheduled refund worker retries Stripe cancellation */ }
            return ResponseEntity.status(HttpStatus.GONE).body(response);
        }
        return ResponseEntity.ok(response);
    }

    // Cancel order
    @PostMapping("/cancel/{id}")
    public ResponseEntity<OrderActionResponse> cancelOrder(
            @PathVariable UUID id,
            @RequestBody(required = false) CancelOrderRequest request,
            Principal principal) throws Exception {

        OrderActionResponse response = orderService.cancelOrder(
                id, request == null ? null : request.getReason(), principal);
        try { refundService.processForOrder(id); }
        catch (RuntimeException ignored) { /* cancellation is committed; retry is scheduled */ }
        return ResponseEntity.ok(response);
    }

    // Get customer orders
    @GetMapping("/user")
    public ResponseEntity<List<OrderDetails>> getOrderByUser(
            Principal principal) {

        List<OrderDetails> orders =
                orderService.getOrdersByUser(
                        principal.getName()
                );

        return ResponseEntity.ok(orders);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderDetails> getOrder(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(orderService.getOrderForCustomer(id, principal));
    }

    @GetMapping("/{id}/tracking")
    public ResponseEntity<OrderDetails> getTracking(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok(orderService.getOrderForCustomer(id, principal));
    }

    @GetMapping("/{id}/refund")
    public ResponseEntity<RefundDetails> getRefund(@PathVariable UUID id, Principal principal) {
        RefundDetails refund = orderService.getOrderForCustomer(id, principal).getRefund();
        if (refund == null) return ResponseEntity.noContent().<RefundDetails>build();
        return ResponseEntity.ok(refund);
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<com.thecodereveal.shopease.dto.OrderStatusHistoryDto>> getHistory(
            @PathVariable UUID id, Principal principal) {
        OrderDetails detail = orderService.getOrderForCustomer(id, principal);
        return ResponseEntity.ok(detail.getStatusHistory());
    }
}
