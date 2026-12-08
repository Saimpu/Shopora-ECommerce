package com.thecodereveal.shopease.services;

import com.stripe.model.PaymentIntent;
import com.thecodereveal.shopease.auth.dto.OrderResponse;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.dto.*;
import com.thecodereveal.shopease.entities.*;
import com.thecodereveal.shopease.mapper.ProductMapper;
import com.thecodereveal.shopease.repositories.OrderRepository;
import com.thecodereveal.shopease.repositories.OrderRefundRepository;
import com.thecodereveal.shopease.repositories.OrderStatusHistoryRepository;
import com.thecodereveal.shopease.repositories.ProductVariantRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.*;

@Service
public class OrderService {

    @Value("${shopease.unpaid-payment-expiration-minutes:60}")
    private long unpaidPaymentExpirationMinutes;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductVariantRepository productVariantRepository;

    @Autowired
    private PaymentIntentService paymentIntentService;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private OrderRefundRepository orderRefundRepository;

    @Autowired
    private OrderStatusHistoryRepository orderStatusHistoryRepository;

    @Autowired
    private OrderManagementSupport orderManagementSupport;

    // CREATE ORDER
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse createOrder(
            OrderRequest request,
            Principal principal) throws Exception {

        User user = getCurrentUser(principal);

        // Validate address
        if (request.getAddressId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Delivery address is required"
            );
        }

        Address address = user.getAddressList()
                .stream()
                .filter(a -> request.getAddressId().equals(a.getId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid delivery address"
                ));

        // Validate payment method
        String paymentMethod = request.getPaymentMethod();

        if (!"CARD".equals(paymentMethod)
                && !"COD".equals(paymentMethod)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid payment method"
            );
        }

        // Validate order items
        if (request.getOrderItemRequests() == null
                || request.getOrderItemRequests().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Shopping cart is empty"
            );
        }

        Order order = Order.builder()
                .user(user)
                .address(address)
                .orderDate(new Date())
                .discount(BigDecimal.ZERO)
                .paymentMethod("COD".equals(paymentMethod) ? "COD" : "ONLINE")
                .orderStatus(OrderStatus.PENDING)
                .build();

        List<OrderItem> orderItems = new ArrayList<>();

        BigDecimal totalAmount = BigDecimal.ZERO;

        List<OrderItemRequest> items =
                new ArrayList<>(request.getOrderItemRequests());

        // Validate all items before acquiring locks
        for (OrderItemRequest item : items) {

            if (item == null
                    || item.getProductId() == null
                    || item.getProductVariantId() == null
                    || item.getQuantity() == null
                    || item.getQuantity() <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid order item"
                );
            }
        }

        // Consistent locking order reduces deadlock risk
        items.sort(Comparator.comparing(
                OrderItemRequest::getProductVariantId
        ));

        for (OrderItemRequest item : items) {

            // Lock and validate product variant
            ProductVariant variant = productVariantRepository
                    .findVariantForUpdate(
                            item.getProductVariantId(),
                            item.getProductId()
                    )
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Invalid product variant"
                            ));

            Product product = variant.getProduct();

            // Validate available stock
            if (variant.getStockQuantity() < item.getQuantity()) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock for "
                                + product.getName()
                );
            }

            // Calculate price using database price
            BigDecimal unitPrice = product.getPrice();

            if (unitPrice == null || unitPrice.signum() <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid product price"
                );
            }

            BigDecimal itemTotal = unitPrice.multiply(
                    BigDecimal.valueOf(item.getQuantity())
            );

            totalAmount = totalAmount.add(itemTotal);

            // Reserve stock
            variant.setStockQuantity(
                    variant.getStockQuantity()
                            - item.getQuantity()
            );

            productVariantRepository.save(variant);

            // Store order item
            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .productVariantId(variant.getId())
                    .quantity(item.getQuantity())
                    .itemPrice(unitPrice)
                    .order(order)
                    .build();

            orderItems.add(orderItem);
        }

        order.setTotalAmount(totalAmount);
        order.setOrderItemList(orderItems);

        // Create pending payment record
        Payment payment = new Payment();

        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setPaymentDate(new Date());
        payment.setOrder(order);
        payment.setAmount(totalAmount);
        payment.setPaymentMethod("COD".equals(paymentMethod) ? "COD" : "ONLINE");

        order.setPayment(payment);

        // Save order
        Order savedOrder = orderRepository.saveAndFlush(order);

        OrderResponse response = OrderResponse.builder()
                .orderId(savedOrder.getId())
                .paymentMethod(savedOrder.getPaymentMethod())
                .paymentStatus(PaymentStatus.PENDING.name())
                .message("COD".equals(paymentMethod) ? "Cash-on-delivery order placed." : "Online payment is required to confirm this order.")
                .build();

        // Create Stripe PaymentIntent for card payments
        if ("CARD".equals(paymentMethod)) {

            response.setCredentials(
                    paymentIntentService.createPaymentIntent(
                            savedOrder
                    )
            );
        }

        String initialNote = "COD".equals(paymentMethod) ? "Order placed" : "Awaiting verified online payment";
        orderManagementSupport.recordStatus(savedOrder, null,
                OrderStatus.PENDING, user.getEmail(), initialNote);
        if ("COD".equals(paymentMethod)) orderManagementSupport.enqueue(savedOrder, "ORDER_PLACED");

        return response;
    }

    // VERIFY STRIPE PAYMENT
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> updateStatus(
            String paymentIntentId,
            Principal principal) throws Exception {

        User user = getCurrentUser(principal);

        if (paymentIntentId == null
                || paymentIntentId.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "PaymentIntent ID is required"
            );
        }

        PaymentIntent intent = paymentIntentService.retrievePaymentIntent(paymentIntentId);
        Order order = loadOrderForPaymentIntent(intent);
        if (order.getUser() == null || !order.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        verifyPaymentIntent(order, intent);
        return applyPaymentIntentState(order, intent, user.getEmail());
    }

    /** Resume the existing order and PaymentIntent without creating another order or reserving stock again. */
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse retryPayment(UUID id, Principal principal) throws Exception {
        User user = getCurrentUser(principal);
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getUser() == null || !order.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot retry payment for this order");
        }
        if ("COD".equalsIgnoreCase(order.getPaymentMethod())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cash-on-delivery orders do not need online payment retry.");
        }
        if (order.getOrderStatus() != OrderStatus.PENDING || order.getPayment() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order is no longer awaiting payment.");
        }
        Payment payment = order.getPayment();
        if (payment.getPaymentStatus() == PaymentStatus.COMPLETED) {
            return retryResponse(order, "COMPLETED", "Payment is already verified.", null);
        }
        if (payment.getPaymentStatus() == PaymentStatus.PROCESSING) {
            return retryResponse(order, "PROCESSING", "Payment is still processing. Please wait for the result.", null);
        }
        Date cutoff = unpaidPaymentCutoff();
        if (order.getOrderDate() != null && order.getOrderDate().before(cutoff)) {
            cancelLocked(order, "Unpaid order expired", "system");
            return retryResponse(order, "EXPIRED", "The payment window expired. This order was cancelled and its reserved stock released.", null);
        }
        if (payment.getPaymentIntentId() == null || payment.getPaymentIntentId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A payment session is not available for this order.");
        }

        PaymentIntent intent = paymentIntentService.retrievePaymentIntent(payment.getPaymentIntentId());
        verifyPaymentIntent(order, intent);
        String method = paymentIntentService.resolvePaymentMethod(intent);
        applyVerifiedMethod(order, method);
        if ("succeeded".equals(intent.getStatus())) {
            completeVerifiedPayment(order, intent, method, user.getEmail());
            return retryResponse(order, order.getOrderStatus() == OrderStatus.CANCELLED ? "REFUND_PENDING" : "COMPLETED",
                    "Stripe verified this payment.", null);
        }
        if ("processing".equals(intent.getStatus())) {
            payment.setPaymentStatus(PaymentStatus.PROCESSING);
            orderRepository.save(order);
            return retryResponse(order, "PROCESSING", "Payment is still processing. Please wait for the result.", null);
        }

        Map<String, String> credentials;
        if ("canceled".equals(intent.getStatus())) {
            credentials = paymentIntentService.createRetryPaymentIntent(order, intent);
        } else if (Set.of("requires_payment_method", "requires_confirmation", "requires_action").contains(intent.getStatus())) {
            credentials = paymentIntentService.credentials(intent);
        } else {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This Stripe payment session cannot be retried.");
        }
        payment.setPaymentStatus(PaymentStatus.PENDING);
        orderRepository.save(order);
        return retryResponse(order, PaymentStatus.PENDING.name(), "Continue payment using the existing order.", credentials);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean expireUnpaidOrder(UUID id, Date cutoff) {
        Order order = orderRepository.findByIdForUpdate(id).orElse(null);
        if (order == null || order.getOrderStatus() != OrderStatus.PENDING || order.getPayment() == null
                || "COD".equalsIgnoreCase(order.getPaymentMethod()) || order.getOrderDate() == null
                || order.getOrderDate().after(cutoff)
                || order.getPayment().getPaymentStatus() == PaymentStatus.COMPLETED) return false;
        cancelLocked(order, "Unpaid order expired", "system");
        return true;
    }

    private OrderResponse retryResponse(Order order, String status, String message, Map<String, String> credentials) {
        return OrderResponse.builder().orderId(order.getId()).paymentMethod(order.getPaymentMethod())
                .paymentStatus(status).message(message).credentials(credentials).build();
    }

    private Date unpaidPaymentCutoff() {
        return new Date(System.currentTimeMillis() - Math.max(1L, unpaidPaymentExpirationMinutes) * 60_000L);
    }

    // GET CUSTOMER ORDER HISTORY
    @Transactional(readOnly = true)
    public List<OrderDetails> getOrdersByUser(String name) {

        User user = (User) userDetailsService
                .loadUserByUsername(name);

        List<Order> orders = orderRepository.findByUserOrderByOrderDateDesc(user);

        return orders.stream().map(this::toOrderDetails).toList();
    }

    @Transactional(readOnly = true)
    public OrderDetails getOrderForCustomer(UUID id, Principal principal) {
        User user = getCurrentUser(principal);
        Order order = orderRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        return toOrderDetails(order);
    }

    public OrderDetails toOrderDetails(Order order) {
        OrderRefund refund = orderRefundRepository.findByOrderId(order.getId()).orElse(null);
        List<OrderStatusHistoryDto> history = orderStatusHistoryRepository
                .findByOrderIdOrderByChangedAtAsc(order.getId()).stream()
                .map(item -> OrderStatusHistoryDto.builder()
                        .previousStatus(item.getPreviousStatus())
                        .newStatus(item.getNewStatus())
                        .changedAt(item.getChangedAt())
                        .actor(item.getActorEmail())
                        .note(item.getNote())
                        .build()).toList();
        return OrderDetails.builder()
                .id(order.getId())
                .orderDate(order.getOrderDate())
                .paymentExpiresAt(paymentExpiresAt(order))
                .orderStatus(order.getOrderStatus())
                .shipmentNumber(order.getShipmentTrackingNumber())
                .shipmentCarrier(order.getShipmentCarrier())
                .shipmentTrackingUrl(order.getShipmentTrackingUrl())
                .shipmentDate(order.getShipmentDate())
                .expectedDeliveryDate(order.getExpectedDeliveryDate())
                .actualDeliveryDate(order.getActualDeliveryDate())
                .deliveryNotes(order.getDeliveryNotes())
                .address(order.getAddress() == null ? null : OrderAddressDto.builder()
                        .id(order.getAddress().getId())
                        .name(order.getAddress().getName())
                        .street(order.getAddress().getStreet())
                        .city(order.getAddress().getCity())
                        .state(order.getAddress().getState())
                        .zipCode(order.getAddress().getZipCode())
                        .phoneNumber(order.getAddress().getPhoneNumber()).build())
                .totalAmount(order.getTotalAmount())
                .paymentMethod(order.getPaymentMethod())
                .paymentStatus(order.getPayment() == null ? null : order.getPayment().getPaymentStatus())
                .refundStatus(refund == null ? null : refund.getStatus())
                .cancellationReason(order.getCancellationReason())
                .cancelledAt(order.getCancelledAt())
                .codConfirmedAt(order.getCodConfirmedAt())
                .codConfirmedBy(order.getCodConfirmedBy())
                .codPaymentCollectedAt(order.getCodPaymentCollectedAt())
                .codPaymentCollectedBy(order.getCodPaymentCollectedBy())
                .customerName(order.getUser() == null ? null :
                        String.join(" ", Objects.toString(order.getUser().getFirstName(), ""),
                                Objects.toString(order.getUser().getLastName(), "")).trim())
                .customerEmail(order.getUser() == null ? null : order.getUser().getEmail())
                .customerPhoneNumber(order.getUser() == null ? null : order.getUser().getPhoneNumber())
                .refund(refund == null ? null : RefundDetails.builder()
                        .amount(refund.getAmount()).status(refund.getStatus())
                        .reason(refund.getReason()).createdAt(refund.getCreatedAt())
                        .lastError(refund.getLastError())
                        .completedAt(refund.getCompletedAt()).build())
                .statusHistory(history)
                .orderItemList(getItemDetails(order.getOrderItemList()))
                .build();
    }

    // MAP ORDER ITEMS
    private List<OrderItemDetail> getItemDetails(
            List<OrderItem> orderItems) {

        return orderItems.stream()
                .map(item -> OrderItemDetail.builder()
                        .id(item.getId())
                        .itemPrice(item.getItemPrice())
                        .product(productMapper.mapProductToDto(
                                item.getProduct()
                        ))
                        .productVariantId(
                                item.getProductVariantId()
                        )
                        .quantity(item.getQuantity())
                        .build())
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderActionResponse cancelOrder(UUID id, String reason, Principal principal) {
        User user = getCurrentUser(principal);
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!order.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot cancel this order");
        }
        return cancelLocked(order, reason, user.getEmail());
    }

    @Transactional(rollbackFor = Exception.class)
    public OrderActionResponse cancelOrderAsAdmin(UUID id, String reason, Principal principal) {
        User admin = getCurrentUser(principal);
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        return cancelLocked(order, reason, admin.getEmail());
    }

    private OrderActionResponse cancelLocked(Order order, String reason, String actor) {
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            OrderRefund existing = orderRefundRepository.findByOrderId(order.getId()).orElse(null);
            return action(order, existing == null ? null : existing.getStatus(), "This order was already cancelled.");
        }
        if (order.getOrderStatus() != OrderStatus.PENDING && order.getOrderStatus() != OrderStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only unshipped orders can be cancelled.");
        }
        String cleanReason = reason == null || reason.isBlank() ? "Customer requested cancellation" : reason.trim();
        if (cleanReason.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cancellation reason must be 500 characters or fewer.");
        }
        Payment payment = order.getPayment();
        OrderRefund refund = null;
        boolean online = !"COD".equalsIgnoreCase(order.getPaymentMethod());
        if (online && payment != null && payment.getPaymentIntentId() != null && !payment.getPaymentIntentId().isBlank()) {
            // Existing worker cancels unpaid intents or refunds captured online payments.
            refund = ensureCancellationRefund(order, cleanReason);
        } else if (online && payment != null && payment.getPaymentStatus() == PaymentStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A completed online payment cannot be reconciled for this order.");
        }

        OrderStatus previous = order.getOrderStatus();
        order.setOrderStatus(OrderStatus.CANCELLED);
        order.setCancellationReason(cleanReason);
        order.setCancelledAt(new Date());
        restoreReservedStock(order);
        orderRepository.save(order);
        orderManagementSupport.recordStatus(order, previous, OrderStatus.CANCELLED, actor, cleanReason);
        orderManagementSupport.enqueue(order, "ORDER_CANCELLED");
        if (refund != null && payment != null && payment.getPaymentStatus() == PaymentStatus.COMPLETED) {
            orderManagementSupport.enqueue(order, "REFUND_INITIATED");
        }
        return action(order, refund == null ? null : refund.getStatus(),
                refund == null ? "Order cancelled." : "Order cancelled. Any payment cancellation or refund is being reconciled.");
    }

    private OrderRefund ensureCancellationRefund(Order order, String reason) {
        OrderRefund existing = orderRefundRepository.findByOrderId(order.getId()).orElse(null);
        if (existing != null) {
            if (order.getPayment() != null && order.getPayment().getPaymentStatus() == PaymentStatus.COMPLETED
                    && (existing.getStatus() == RefundStatus.NOT_REQUIRED || existing.getStatus() == RefundStatus.FAILED)) {
                existing.setStatus(RefundStatus.PENDING);
                existing.setLastError(null);
                existing.setNextAttemptAt(new Date());
                existing.setUpdatedAt(new Date());
                return orderRefundRepository.save(existing);
            }
            return existing;
        }
        OrderRefund refund = new OrderRefund();
        refund.setOrder(order);
        refund.setPaymentIntentId(order.getPayment().getPaymentIntentId());
        refund.setAmount(order.getTotalAmount());
        refund.setStatus(RefundStatus.PENDING);
        refund.setReason(reason);
        Date now = new Date();
        refund.setCreatedAt(now);
        refund.setUpdatedAt(now);
        refund.setNextAttemptAt(now);
        return orderRefundRepository.saveAndFlush(refund);
    }

    private void restoreReservedStock(Order order) {
        if (order.getOrderItemList() == null || order.getOrderItemList().isEmpty()) return;
        List<OrderItem> items = new ArrayList<>(order.getOrderItemList());
        items.sort(Comparator.comparing(OrderItem::getProductVariantId));
        for (OrderItem item : items) {
            ProductVariant variant = productVariantRepository.findVariantForUpdate(
                    item.getProductVariantId(), item.getProduct().getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT, "Product variant no longer exists"));
            variant.setStockQuantity(variant.getStockQuantity() + item.getQuantity());
            productVariantRepository.save(variant);
        }
    }

    private OrderActionResponse action(Order order, RefundStatus refundStatus, String message) {
        return OrderActionResponse.builder().orderId(order.getId())
                .orderStatus(order.getOrderStatus())
                .paymentStatus(order.getPayment() == null ? null : order.getPayment().getPaymentStatus())
                .refundStatus(refundStatus).message(message).build();
    }
    @Transactional
    public void confirmStripePayment(PaymentIntent intent) {
        if (intent == null || !"succeeded".equals(intent.getStatus())) {
            throw new IllegalArgumentException("Payment has not succeeded");
        }
        Order order = loadOrderForPaymentIntent(intent);
        verifyPaymentIntent(order, intent);
        completeVerifiedPayment(order, intent, paymentIntentService.resolvePaymentMethod(intent), "stripe");
    }

    @Transactional
    public void markPaymentIntentProcessing(PaymentIntent intent) {
        Order order = loadOrderForPaymentIntentOrNull(intent);
        if (order == null || order.getPayment() == null
                || !Objects.equals(order.getPayment().getPaymentIntentId(), intent.getId())) return;
        if ("succeeded".equals(intent.getStatus())) {
            verifyPaymentIntent(order, intent);
            completeVerifiedPayment(order, intent, paymentIntentService.resolvePaymentMethod(intent), "stripe");
            return;
        }
        if (order.getPayment().getPaymentStatus() == PaymentStatus.COMPLETED) return;
        verifyPaymentIntent(order, intent);
        applyVerifiedMethod(order, paymentIntentService.resolvePaymentMethod(intent));
        order.getPayment().setPaymentStatus(PaymentStatus.PROCESSING);
        orderRepository.save(order);
    }

    @Transactional
    public void markPaymentIntentFailed(PaymentIntent intent, boolean cancelled) {
        Order order = loadOrderForPaymentIntentOrNull(intent);
        if (order == null || order.getPayment() == null
                || !Objects.equals(order.getPayment().getPaymentIntentId(), intent.getId())) return;
        // Stripe events can arrive out of order; the latest verified PaymentIntent state wins.
        if ("succeeded".equals(intent.getStatus())) {
            verifyPaymentIntent(order, intent);
            completeVerifiedPayment(order, intent, paymentIntentService.resolvePaymentMethod(intent), "stripe");
            return;
        }
        if ("processing".equals(intent.getStatus())) {
            markPaymentIntentProcessing(intent);
            return;
        }
        if (order.getPayment().getPaymentStatus() == PaymentStatus.COMPLETED) return;
        verifyPaymentIntent(order, intent);
        applyVerifiedMethod(order, paymentIntentService.resolvePaymentMethod(intent));
        order.getPayment().setPaymentStatus(PaymentStatus.FAILED);
        orderRepository.save(order);
    }

    private Map<String, String> applyPaymentIntentState(Order order, PaymentIntent intent, String actor) {
        if ("succeeded".equals(intent.getStatus())) {
            String method = paymentIntentService.resolvePaymentMethod(intent);
            completeVerifiedPayment(order, intent, method, actor);
            if (order.getOrderStatus() == OrderStatus.CANCELLED) {
                OrderRefund refund = orderRefundRepository.findByOrderId(order.getId()).orElse(null);
                Map<String, String> result = new HashMap<>();
                result.put("orderId", order.getId().toString());
                result.put("status", "REFUND_PENDING");
                if (refund != null) result.put("refundId", refund.getId().toString());
                result.put("message", "Payment succeeded after cancellation. A refund is being reconciled.");
                return result;
            }
            return paymentResult(order, "COMPLETED", "Payment verified. Your order is confirmed.");
        }
        if ("processing".equals(intent.getStatus())) {
            markPaymentIntentProcessing(intent);
            return paymentResult(order, "PROCESSING", "Payment is processing. Your order is not confirmed yet.");
        }
        boolean failed = "canceled".equals(intent.getStatus())
                || ("requires_payment_method".equals(intent.getStatus())
                    && (intent.getLastPaymentError() != null
                        || order.getPayment().getPaymentStatus() == PaymentStatus.FAILED));
        if (failed) {
            markPaymentIntentFailed(intent, "canceled".equals(intent.getStatus()));
            return paymentResult(order, "FAILED", "Payment failed. Your order is not confirmed; you can retry or cancel it in My Orders.");
        }
        if (order.getPayment().getPaymentStatus() != PaymentStatus.COMPLETED) {
            applyVerifiedMethod(order, paymentIntentService.resolvePaymentMethod(intent));
            if (order.getPayment().getPaymentStatus() != PaymentStatus.FAILED) {
                order.getPayment().setPaymentStatus(PaymentStatus.PENDING);
            }
            orderRepository.save(order);
        }
        return paymentResult(order, order.getPayment().getPaymentStatus().name(),
                "Payment is not yet verified. Do not treat this order as confirmed.");
    }

    private Map<String, String> paymentResult(Order order, String status, String message) {
        return Map.of("orderId", order.getId().toString(), "status", status, "message", message);
    }

    private Order loadOrderForPaymentIntent(PaymentIntent intent) {
        Order order = loadOrderForPaymentIntentOrNull(intent);
        if (order == null) throw new IllegalArgumentException("Order metadata is missing or the order was not found.");
        return order;
    }

    private Order loadOrderForPaymentIntentOrNull(PaymentIntent intent) {
        if (intent == null || intent.getMetadata() == null) return null;
        String orderId = intent.getMetadata().get("orderId");
        if (orderId == null) return null;
        try {
            return orderRepository.findByIdForUpdate(UUID.fromString(orderId)).orElse(null);
        } catch (IllegalArgumentException invalidId) {
            return null;
        }
    }

    private void verifyPaymentIntent(Order order, PaymentIntent intent) {
        Payment payment = order.getPayment();
        String metadataOrderId = intent.getMetadata() == null ? null : intent.getMetadata().get("orderId");
        if (payment == null || !Objects.equals(payment.getPaymentIntentId(), intent.getId())
                || !order.getId().toString().equals(metadataOrderId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment does not belong to this order.");
        }
        BigDecimal total = order.getTotalAmount();
        if (total == null || payment.getAmount() == null || payment.getAmount().compareTo(total) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stored payment amount does not match this order.");
        }
        long expectedAmount = total.multiply(BigDecimal.valueOf(100)).longValueExact();
        if (!"inr".equalsIgnoreCase(intent.getCurrency()) || !Objects.equals(intent.getAmount(), expectedAmount)
                || ("succeeded".equals(intent.getStatus()) && !Objects.equals(intent.getAmountReceived(), expectedAmount))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount or currency mismatch.");
        }
    }

    private void applyVerifiedMethod(Order order, String method) {
        if (method == null || method.isBlank() || "ONLINE".equalsIgnoreCase(method)) return;
        order.setPaymentMethod(method);
        order.getPayment().setPaymentMethod(method);
    }

    private void completeVerifiedPayment(Order order, PaymentIntent intent, String method, String actor) {
        verifyPaymentIntent(order, intent);
        Payment payment = order.getPayment();
        applyVerifiedMethod(order, method);
        if (payment.getPaymentStatus() == PaymentStatus.COMPLETED) {
            if (order.getOrderStatus() == OrderStatus.CANCELLED) {
                OrderRefund refund = ensureCancellationRefund(order, "Stripe payment completed after cancellation was requested");
                if (refund != null) orderManagementSupport.enqueue(order, "REFUND_INITIATED");
            }
            return;
        }
        payment.setPaymentStatus(PaymentStatus.COMPLETED);
        payment.setPaymentDate(new Date());
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            OrderRefund refund = ensureCancellationRefund(order, "Stripe payment completed after cancellation was requested");
            orderRepository.save(order);
            if (refund != null) orderManagementSupport.enqueue(order, "REFUND_INITIATED");
            return;
        }
        if (order.getOrderStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Order is not awaiting payment.");
        }
        OrderStatus previous = order.getOrderStatus();
        order.setOrderStatus(OrderStatus.IN_PROGRESS);
        orderRepository.save(order);
        orderManagementSupport.recordStatus(order, previous, OrderStatus.IN_PROGRESS, actor, "Stripe payment verified");
        orderManagementSupport.enqueue(order, "PAYMENT_SUCCESS");
    }

    private Date paymentExpiresAt(Order order) {
        if (order.getOrderDate() == null || "COD".equalsIgnoreCase(order.getPaymentMethod())) return null;
        return new Date(order.getOrderDate().getTime() + Math.max(1L, unpaidPaymentExpirationMinutes) * 60_000L);
    }

    // GET AUTHENTICATED USER
    private User getCurrentUser(Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return (User) userDetailsService
                .loadUserByUsername(principal.getName());
    }
}
