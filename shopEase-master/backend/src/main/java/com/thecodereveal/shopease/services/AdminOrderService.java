package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.dto.*;
import com.thecodereveal.shopease.entities.*;
import com.thecodereveal.shopease.repositories.OrderRefundRepository;
import com.thecodereveal.shopease.repositories.OrderRepository;
import com.thecodereveal.shopease.repositories.OrderStatusHistoryRepository;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class AdminOrderService {
    private final OrderRepository orders;
    private final OrderRefundRepository refunds;
    private final OrderStatusHistoryRepository history;
    private final OrderService orderService;
    private final OrderManagementSupport support;

    public AdminOrderService(OrderRepository orders, OrderRefundRepository refunds,
                             OrderStatusHistoryRepository history, OrderService orderService,
                             OrderManagementSupport support) {
        this.orders = orders;
        this.refunds = refunds;
        this.history = history;
        this.orderService = orderService;
        this.support = support;
    }

    @Transactional(readOnly = true)
    public AdminOrderPage search(int page, int size, String q, String orderStatus,
                                 String paymentMethod, String paymentStatus, String refundStatus,
                                 LocalDate from, LocalDate to, String sortBy, String sortDirection) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(100, size));
        if (from != null && to != null && from.isAfter(to)) throw bad("Start date must not be after end date.");
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String sort = Set.of("orderDate", "totalAmount", "orderStatus").contains(sortBy) ? sortBy : "orderDate";
        Specification<Order> spec = Specification.<Order>where(null);
        if (q != null && !q.isBlank()) {
            String needle = q.trim().toLowerCase(Locale.ROOT);
            UUID id = parseUuid(needle);
            spec = spec.and((root, query, cb) -> {
                if (id != null) return cb.equal(root.get("id"), id);
                var user = root.join("user", JoinType.LEFT);
                return cb.or(cb.like(cb.lower(user.get("email")), "%" + needle + "%"),
                        cb.like(cb.lower(user.get("firstName")), "%" + needle + "%"),
                        cb.like(cb.lower(user.get("lastName")), "%" + needle + "%"));
            });
        }
        if (orderStatus != null && !orderStatus.isBlank()) {
            OrderStatus parsed = enumValue(OrderStatus.class, orderStatus, "order status");
            spec = spec.and((root, query, cb) -> cb.equal(root.get("orderStatus"), parsed));
        }
        if (paymentMethod != null && !paymentMethod.isBlank()) {
            String value = paymentMethod.trim().toUpperCase(Locale.ROOT);
            if (!value.matches("[A-Z][A-Z0-9_]{1,39}")) throw bad("Invalid payment method filter.");
            spec = spec.and((root, query, cb) -> cb.equal(cb.upper(root.get("paymentMethod")), value));
        }
        if (paymentStatus != null && !paymentStatus.isBlank()) {
            PaymentStatus parsed = enumValue(PaymentStatus.class, paymentStatus, "payment status");
            spec = spec.and((root, query, cb) -> cb.equal(root.join("payment", JoinType.LEFT).get("paymentStatus"), parsed));
        }
        if (refundStatus != null && !refundStatus.isBlank()) {
            RefundStatus parsed = enumValue(RefundStatus.class, refundStatus, "refund status");
            spec = spec.and((root, query, cb) -> cb.equal(root.join("refund", JoinType.LEFT).get("status"), parsed));
        }
        if (from != null) {
            Date start = Date.from(from.atStartOfDay(ZoneId.systemDefault()).toInstant());
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("orderDate"), start));
        }
        if (to != null) {
            Date end = Date.from(to.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("orderDate"), end));
        }
        Page<Order> result = orders.findAll(spec, PageRequest.of(safePage - 1, safeSize, Sort.by(direction, sort)));
        return AdminOrderPage.builder().content(result.getContent().stream().map(orderService::toOrderDetails).toList())
                .page(safePage).size(safeSize).totalElements(result.getTotalElements()).totalPages(result.getTotalPages()).build();
    }

    @Transactional(readOnly = true)
    public OrderDetails get(UUID id) {
        return orderService.toOrderDetails(orders.findWithUserAndRefundById(id)
                .orElseThrow(() -> notFound("Order not found")));
    }

    @Transactional(readOnly = true)
    public AdminOrderStatistics statistics() {
        return AdminOrderStatistics.builder().totalOrders(orders.count())
                .pendingOrders(orders.countByOrderStatus(OrderStatus.PENDING))
                .confirmedOrders(orders.countByCodConfirmedAtIsNotNull())
                .inProgressOrders(orders.countByOrderStatus(OrderStatus.IN_PROGRESS))
                .shippedOrders(orders.countByOrderStatus(OrderStatus.SHIPPED))
                .deliveredOrders(orders.countByOrderStatus(OrderStatus.DELIVERED))
                .cancelledOrders(orders.countByOrderStatus(OrderStatus.CANCELLED))
                .pendingRefunds(refunds.countByStatus(RefundStatus.PENDING))
                .processingRefunds(refunds.countByStatus(RefundStatus.PROCESSING))
                .completedRefunds(refunds.countByStatus(RefundStatus.SUCCEEDED))
                .failedRefunds(refunds.countByStatus(RefundStatus.FAILED))
                .collectedRevenue(zero(orders.sumPaymentAmounts(PaymentStatus.COMPLETED)))
                .refundedTotal(zero(refunds.sumAmountByStatus(RefundStatus.SUCCEEDED))).build();
    }

    @Transactional
    public OrderDetails confirmCod(UUID id, String actor) {
        Order order = lock(id);
        if (!"COD".equalsIgnoreCase(order.getPaymentMethod())) throw conflict("This is not a COD order.");
        if (order.getOrderStatus() == OrderStatus.IN_PROGRESS && order.getCodConfirmedAt() != null) return orderService.toOrderDetails(order);
        if (order.getOrderStatus() != OrderStatus.PENDING || order.getPayment() == null || order.getPayment().getPaymentStatus() == PaymentStatus.COMPLETED) {
            throw conflict("This COD order cannot be confirmed.");
        }
        OrderStatus previous = order.getOrderStatus();
        order.setCodConfirmedAt(new Date());
        order.setCodConfirmedBy(actor);
        order.setOrderStatus(OrderStatus.IN_PROGRESS);
        orders.save(order);
        support.recordStatus(order, previous, OrderStatus.IN_PROGRESS, actor, "Cash-on-delivery order confirmed");
        support.enqueue(order, "COD_CONFIRMED");
        return orderService.toOrderDetails(order);
    }

    @Transactional
    public OrderDetails confirmCodPayment(UUID id, String actor) {
        Order order = lock(id);
        if (!"COD".equalsIgnoreCase(order.getPaymentMethod()) || order.getPayment() == null) throw conflict("This order has no COD payment.");
        if (order.getPayment().getPaymentStatus() == PaymentStatus.COMPLETED) return orderService.toOrderDetails(order);
        if (order.getOrderStatus() != OrderStatus.DELIVERED) throw conflict("COD collection can be recorded after delivery only.");
        Date now = new Date();
        order.getPayment().setPaymentStatus(PaymentStatus.COMPLETED);
        order.getPayment().setPaymentDate(now);
        order.setCodPaymentCollectedAt(now);
        order.setCodPaymentCollectedBy(actor);
        orders.save(order);
        return orderService.toOrderDetails(order);
    }

    @Transactional
    public OrderDetails updateStatus(UUID id, OrderStatus next, String note, String actor) {
        if (next == null || next == OrderStatus.PENDING || next == OrderStatus.CANCELLED) throw bad("Use the dedicated cancellation action; this status is not assignable.");
        if (note != null && note.length() > 500) throw bad("Status note must be 500 characters or fewer.");
        Order order = lock(id);
        OrderStatus previous = order.getOrderStatus();
        if (previous == next) return orderService.toOrderDetails(order);
        if (next == OrderStatus.IN_PROGRESS) {
            if (previous != OrderStatus.PENDING || "COD".equalsIgnoreCase(order.getPaymentMethod())
                    || order.getPayment() == null || order.getPayment().getPaymentStatus() != PaymentStatus.COMPLETED) {
                throw conflict("Only an online order with verified payment can enter processing directly.");
            }
        } else if (next == OrderStatus.SHIPPED) {
            if (previous != OrderStatus.IN_PROGRESS) throw conflict("Only processing orders can be shipped.");
            requireFulfillmentEligible(order);
            if (blank(order.getShipmentCarrier()) || blank(order.getShipmentTrackingNumber())) throw conflict("Add shipment details before marking the order as shipped.");
            if (order.getShipmentDate() == null) order.setShipmentDate(new Date());
        } else if (next == OrderStatus.DELIVERED) {
            if (previous != OrderStatus.SHIPPED) throw conflict("Only shipped orders can be delivered.");
            order.setActualDeliveryDate(new Date());
        }
        order.setOrderStatus(next);
        orders.save(order);
        support.recordStatus(order, previous, next, actor, note);
        if (next == OrderStatus.SHIPPED) support.enqueue(order, "ORDER_SHIPPED");
        if (next == OrderStatus.DELIVERED) support.enqueue(order, "ORDER_DELIVERED");
        return orderService.toOrderDetails(order);
    }

    @Transactional
    public OrderDetails updateShipment(UUID id, ShipmentUpdateRequest request, String actor) {
        Order order = lock(id);
        if (order.getOrderStatus() != OrderStatus.IN_PROGRESS && order.getOrderStatus() != OrderStatus.SHIPPED) throw conflict("Shipment details are unavailable for this order.");
        requireFulfillmentEligible(order);
        String carrier = required(request.getCarrier(), 120, "Carrier");
        String tracking = required(request.getTrackingNumber(), 160, "Tracking number");
        String url = safeUrl(request.getTrackingUrl());
        Date shipDate = request.getShipmentDate() == null ? new Date() : request.getShipmentDate();
        Date expected = request.getExpectedDeliveryDate() == null ? order.getExpectedDeliveryDate() : request.getExpectedDeliveryDate();
        boolean expectedDateChanged = !Objects.equals(order.getExpectedDeliveryDate(), expected);
        if (shipDate.after(new Date())) throw bad("Shipment date cannot be in the future.");
        if (order.getOrderDate() != null && shipDate.before(order.getOrderDate())) throw bad("Shipment date cannot be before the order date.");
        if (expected != null && order.getOrderDate() != null && expected.before(order.getOrderDate())) throw bad("Expected delivery cannot be before the order date.");
        if (expected != null && expected.before(shipDate)) throw bad("Expected delivery cannot be before shipment date.");
        if (request.getDeliveryNotes() != null && request.getDeliveryNotes().length() > 1000) throw bad("Delivery notes are too long.");
        OrderStatus previous = order.getOrderStatus();
        order.setShipmentCarrier(carrier);
        order.setShipmentTrackingNumber(tracking);
        order.setShipmentTrackingUrl(url);
        order.setShipmentDate(shipDate);
        order.setExpectedDeliveryDate(expected);
        order.setDeliveryNotes(trimToNull(request.getDeliveryNotes()));
        if (previous == OrderStatus.IN_PROGRESS) order.setOrderStatus(OrderStatus.SHIPPED);
        orders.save(order);
        if (previous != order.getOrderStatus()) {
            support.recordStatus(order, previous, order.getOrderStatus(), actor, "Shipment created");
            support.enqueue(order, "ORDER_SHIPPED");
        }
        if (expectedDateChanged) support.enqueue(order, "DELIVERY_DATE_UPDATED", "delivery-" + expected.getTime());
        return orderService.toOrderDetails(order);
    }

    @Transactional
    public OrderDetails updateExpectedDelivery(UUID id, Date expected, String actor) {
        if (expected == null) throw bad("Expected delivery date is required.");
        Order order = lock(id);
        if (order.getOrderStatus() == OrderStatus.PENDING || order.getOrderStatus() == OrderStatus.CANCELLED || order.getOrderStatus() == OrderStatus.DELIVERED) throw conflict("Expected delivery cannot be changed for this order.");
        if (order.getOrderDate() != null && expected.before(order.getOrderDate())) throw bad("Expected delivery cannot be before the order date.");
        if (order.getShipmentDate() != null && expected.before(order.getShipmentDate())) throw bad("Expected delivery cannot be before shipment date.");
        if (Objects.equals(expected, order.getExpectedDeliveryDate())) return orderService.toOrderDetails(order);
        order.setExpectedDeliveryDate(expected);
        orders.save(order);
        support.enqueue(order, "DELIVERY_DATE_UPDATED", "delivery-" + expected.getTime());
        return orderService.toOrderDetails(order);
    }

    @Transactional
    public OrderActionResponse requestRefund(UUID id) {
        Order order = lock(id);
        Payment payment = order.getPayment();
        if (order.getOrderStatus() != OrderStatus.CANCELLED || "COD".equalsIgnoreCase(order.getPaymentMethod())
                || payment == null || payment.getPaymentStatus() != PaymentStatus.COMPLETED || blank(payment.getPaymentIntentId())) {
            throw conflict("Only cancelled, paid online orders can be refunded.");
        }
        OrderRefund refund = refunds.findByOrderId(id).orElseGet(() -> {
            OrderRefund created = new OrderRefund();
            created.setOrder(order);
            created.setPaymentIntentId(payment.getPaymentIntentId());
            created.setAmount(order.getTotalAmount());
            created.setStatus(RefundStatus.PENDING);
            created.setReason("Admin initiated refund");
            Date now = new Date();
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            created.setNextAttemptAt(now);
            return refunds.saveAndFlush(created);
        });
        if (refund.getStatus() == RefundStatus.FAILED) {
            refund.setStatus(RefundStatus.PENDING);
            refund.setLastError(null);
            refund.setNextAttemptAt(new Date());
            refund.setUpdatedAt(new Date());
            refunds.save(refund);
        }
        support.enqueue(order, "REFUND_INITIATED");
        return OrderActionResponse.builder().orderId(id).orderStatus(order.getOrderStatus())
                .paymentStatus(payment.getPaymentStatus()).refundStatus(refund.getStatus())
                .message("Refund queued for Stripe reconciliation.").build();
    }

    @Transactional(readOnly = true)
    public List<OrderStatusHistoryDto> history(UUID id) {
        if (!orders.existsById(id)) throw notFound("Order not found");
        return history.findByOrderIdOrderByChangedAtAsc(id).stream().map(item -> OrderStatusHistoryDto.builder()
                .previousStatus(item.getPreviousStatus()).newStatus(item.getNewStatus()).changedAt(item.getChangedAt())
                .actor(item.getActorEmail()).note(item.getNote()).build()).toList();
    }

    private Order lock(UUID id) { return orders.findByIdForUpdate(id).orElseThrow(() -> notFound("Order not found")); }

    private void requireFulfillmentEligible(Order order) {
        if (order.getOrderStatus() == OrderStatus.CANCELLED || order.getOrderStatus() == OrderStatus.DELIVERED) throw conflict("Cancelled or delivered orders cannot ship.");
        if ("COD".equalsIgnoreCase(order.getPaymentMethod())) {
            if (order.getCodConfirmedAt() == null) throw conflict("Confirm the COD order before shipment.");
        } else if (order.getPayment() == null || order.getPayment().getPaymentStatus() != PaymentStatus.COMPLETED) {
            throw conflict("Online payment must be verified before fulfillment or shipment.");
        }
    }

    private String safeUrl(String value) {
        if (value == null || value.isBlank()) return null;
        if (value.length() > 2048) throw bad("Tracking URL is too long.");
        try {
            URI uri = URI.create(value.trim());
            if (uri.getHost() == null || uri.getUserInfo() != null || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) throw bad("Tracking URL must use HTTP or HTTPS.");
            return uri.toASCIIString();
        } catch (IllegalArgumentException exception) { throw bad("Tracking URL must be valid."); }
    }

    private String required(String value, int max, String label) {
        String cleaned = trimToNull(value);
        if (cleaned == null) throw bad(label + " is required.");
        if (cleaned.length() > max) throw bad(label + " is too long.");
        return cleaned;
    }
    private String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private BigDecimal zero(BigDecimal value) { return value == null ? BigDecimal.ZERO : value; }
    private UUID parseUuid(String value) { try { return UUID.fromString(value); } catch (IllegalArgumentException ignored) { return null; } }
    private <T extends Enum<T>> T enumValue(Class<T> type, String value, String label) {
        try { return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ignored) { throw bad("Invalid " + label + " filter."); }
    }
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}
