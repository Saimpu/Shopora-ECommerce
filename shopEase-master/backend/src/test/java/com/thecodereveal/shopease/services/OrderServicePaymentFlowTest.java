package com.thecodereveal.shopease.services;

import com.stripe.model.PaymentIntent;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.entities.*;
import com.thecodereveal.shopease.mapper.ProductMapper;
import com.thecodereveal.shopease.repositories.OrderRefundRepository;
import com.thecodereveal.shopease.repositories.OrderRepository;
import com.thecodereveal.shopease.repositories.OrderStatusHistoryRepository;
import com.thecodereveal.shopease.repositories.ProductVariantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServicePaymentFlowTest {
    @Mock private UserDetailsService users;
    @Mock private OrderRepository orders;
    @Mock private ProductVariantRepository variants;
    @Mock private PaymentIntentService stripe;
    @Mock private ProductMapper productMapper;
    @Mock private OrderRefundRepository refunds;
    @Mock private OrderStatusHistoryRepository history;
    @Mock private OrderManagementSupport support;
    @InjectMocks private OrderService service;

    @Test
    void failedUpiWebhookPersistsFailureAndVerifiedMethod() {
        UUID orderId = UUID.randomUUID();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.PENDING)
                .paymentMethod("ONLINE").paymentIntentId("pi_upi_failed")
                .amount(new BigDecimal("250.00")).build();
        Order order = Order.builder().id(orderId).orderStatus(OrderStatus.PENDING)
                .paymentMethod("ONLINE").totalAmount(new BigDecimal("250.00")).payment(payment).build();
        PaymentIntent intent = verifiedIntent(orderId, "pi_upi_failed", "requires_payment_method", 25000L);
        when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(stripe.resolvePaymentMethod(intent)).thenReturn("UPI");

        service.markPaymentIntentFailed(intent, false);

        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());
        assertEquals("UPI", payment.getPaymentMethod());
        assertEquals("UPI", order.getPaymentMethod());
        verify(orders).save(order);
        verifyNoInteractions(support);
    }

    @Test
    void failedCardWebhookMarksThePaymentFailed() {
        UUID orderId = UUID.randomUUID();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.PENDING)
                .paymentMethod("ONLINE").paymentIntentId("pi_card_failed")
                .amount(new BigDecimal("250.00")).build();
        Order order = Order.builder().id(orderId).orderStatus(OrderStatus.PENDING)
                .paymentMethod("ONLINE").totalAmount(new BigDecimal("250.00")).payment(payment).build();
        PaymentIntent intent = verifiedIntent(orderId, "pi_card_failed", "requires_payment_method", 25000L);
        when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(stripe.resolvePaymentMethod(intent)).thenReturn("CARD");

        service.markPaymentIntentFailed(intent, false);

        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());
        assertEquals("CARD", payment.getPaymentMethod());
    }

    @Test
    void successfulCardWebhookConfirmsOrderAndQueuesConfirmation() {
        UUID orderId = UUID.randomUUID();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.PENDING)
                .paymentMethod("ONLINE").paymentIntentId("pi_card_success")
                .amount(new BigDecimal("250.00")).build();
        Order order = Order.builder().id(orderId).orderStatus(OrderStatus.PENDING)
                .paymentMethod("ONLINE").totalAmount(new BigDecimal("250.00")).payment(payment).build();
        PaymentIntent intent = verifiedIntent(orderId, "pi_card_success", "succeeded", 25000L);
        when(intent.getAmountReceived()).thenReturn(25000L);
        when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(stripe.resolvePaymentMethod(intent)).thenReturn("CARD");

        service.confirmStripePayment(intent);

        assertEquals(PaymentStatus.COMPLETED, payment.getPaymentStatus());
        assertEquals("CARD", payment.getPaymentMethod());
        assertEquals(OrderStatus.IN_PROGRESS, order.getOrderStatus());
        verify(support).enqueue(order, "PAYMENT_SUCCESS");
    }

    @Test
    void successfulUpiWebhookConfirmsOrderAndStoresUpiMethod() {
        UUID orderId = UUID.randomUUID();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.PENDING)
                .paymentMethod("ONLINE").paymentIntentId("pi_upi_success")
                .amount(new BigDecimal("250.00")).build();
        Order order = Order.builder().id(orderId).orderStatus(OrderStatus.PENDING)
                .paymentMethod("ONLINE").totalAmount(new BigDecimal("250.00")).payment(payment).build();
        PaymentIntent intent = verifiedIntent(orderId, "pi_upi_success", "succeeded", 25000L);
        when(intent.getAmountReceived()).thenReturn(25000L);
        when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(stripe.resolvePaymentMethod(intent)).thenReturn("UPI");

        service.confirmStripePayment(intent);

        assertEquals(PaymentStatus.COMPLETED, payment.getPaymentStatus());
        assertEquals("UPI", payment.getPaymentMethod());
        assertEquals("UPI", order.getPaymentMethod());
        assertEquals(OrderStatus.IN_PROGRESS, order.getOrderStatus());
        verify(support).enqueue(order, "PAYMENT_SUCCESS");
    }

    @Test
    void retryReusesExistingOrderAndPaymentIntentWithoutReservingStockAgain() throws Exception {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String email = "customer@example.com";
        User user = User.builder().id(userId).email(email).build();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.FAILED)
                .paymentMethod("UPI").paymentIntentId("pi_upi_retry")
                .amount(new BigDecimal("250.00")).build();
        Order order = Order.builder().id(orderId).user(user).orderDate(new Date())
                .orderStatus(OrderStatus.PENDING).paymentMethod("UPI")
                .totalAmount(new BigDecimal("250.00")).payment(payment).build();
        PaymentIntent intent = verifiedIntent(orderId, "pi_upi_retry", "requires_payment_method", 25000L);
        when(users.loadUserByUsername(email)).thenReturn(user);
        when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(stripe.retrievePaymentIntent("pi_upi_retry")).thenReturn(intent);
        when(stripe.resolvePaymentMethod(intent)).thenReturn("UPI");
        when(stripe.credentials(intent)).thenReturn(Map.of("client_secret", "pi_upi_retry_secret"));

        var response = service.retryPayment(orderId, (Principal) user::getEmail);

        assertEquals(orderId, response.getOrderId());
        assertEquals(PaymentStatus.PENDING.name(), response.getPaymentStatus());
        assertEquals("pi_upi_retry_secret", response.getCredentials().get("client_secret"));
        verify(orders, never()).saveAndFlush(any(Order.class));
        verifyNoInteractions(variants);
        verify(stripe, never()).createRetryPaymentIntent(any(), any());
    }

    @Test
    void cancellationRestoresReservedStockOnlyOnce() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID variantId = UUID.randomUUID();
        String email = "customer@example.com";
        User user = User.builder().id(userId).email(email).build();
        Product product = Product.builder().id(productId).build();
        ProductVariant variant = ProductVariant.builder().id(variantId).product(product).stockQuantity(3).build();
        OrderItem item = OrderItem.builder().product(product).productVariantId(variantId).quantity(2).build();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.FAILED)
                .paymentMethod("UPI").paymentIntentId("pi_upi_failed").build();
        Order order = Order.builder().id(orderId).user(user).orderDate(new Date())
                .orderStatus(OrderStatus.PENDING).paymentMethod("UPI").payment(payment)
                .orderItemList(List.of(item)).build();
        OrderRefund refund = new OrderRefund();
        when(users.loadUserByUsername(email)).thenReturn(user);
        when(orders.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(refunds.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(refunds.saveAndFlush(any(OrderRefund.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(variants.findVariantForUpdate(variantId, productId)).thenReturn(Optional.of(variant));

        service.cancelOrder(orderId, "Customer cancelled", (Principal) user::getEmail);
        service.cancelOrder(orderId, "Duplicate cancellation", (Principal) user::getEmail);

        assertEquals(OrderStatus.CANCELLED, order.getOrderStatus());
        assertEquals(5, variant.getStockQuantity());
        verify(variants, times(1)).findVariantForUpdate(variantId, productId);
        verify(orders, times(1)).save(order);
    }

    private PaymentIntent verifiedIntent(UUID orderId, String paymentIntentId, String status, long amount) {
        PaymentIntent intent = mock(PaymentIntent.class);
        when(intent.getId()).thenReturn(paymentIntentId);
        when(intent.getStatus()).thenReturn(status);
        when(intent.getMetadata()).thenReturn(Map.of("orderId", orderId.toString()));
        when(intent.getAmount()).thenReturn(amount);
        when(intent.getCurrency()).thenReturn("inr");
        return intent;
    }
}
