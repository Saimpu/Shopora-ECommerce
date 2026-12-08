package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.entities.Order;
import com.thecodereveal.shopease.entities.OrderStatus;
import com.thecodereveal.shopease.entities.Payment;
import com.thecodereveal.shopease.entities.PaymentStatus;
import com.thecodereveal.shopease.repositories.OrderRefundRepository;
import com.thecodereveal.shopease.repositories.OrderRepository;
import com.thecodereveal.shopease.repositories.OrderStatusHistoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminOrderServiceTest {
    @Mock private OrderRepository orders;
    @Mock private OrderRefundRepository refunds;
    @Mock private OrderStatusHistoryRepository history;
    @Mock private OrderService orderService;
    @Mock private OrderManagementSupport support;
    @InjectMocks private AdminOrderService service;

    @Test
    void rejectsSkippingFromPendingToShipped() {
        UUID id = UUID.randomUUID();
        Order order = Order.builder().id(id).orderStatus(OrderStatus.PENDING).paymentMethod("CARD").build();
        when(orders.findByIdForUpdate(id)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateStatus(id, OrderStatus.SHIPPED, null, "admin@example.com"));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(OrderStatus.PENDING, order.getOrderStatus());
        verify(orders, never()).save(any());
        verifyNoInteractions(support);
    }

    @Test
    void preventsFailedUpiOrderFromEnteringFulfillment() {
        UUID id = UUID.randomUUID();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.FAILED).paymentMethod("UPI").build();
        Order order = Order.builder().id(id).orderStatus(OrderStatus.PENDING)
                .paymentMethod("UPI").payment(payment).build();
        when(orders.findByIdForUpdate(id)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateStatus(id, OrderStatus.IN_PROGRESS, null, "admin@example.com"));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(OrderStatus.PENDING, order.getOrderStatus());
        verify(orders, never()).save(any());
        verifyNoInteractions(support);
    }

    @Test
    void preventsFailedOnlineOrderShipmentEvenIfItsOrderStatusIsInProgress() {
        UUID id = UUID.randomUUID();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.FAILED).paymentMethod("UPI").build();
        Order order = Order.builder().id(id).orderStatus(OrderStatus.IN_PROGRESS)
                .paymentMethod("UPI").payment(payment).build();
        when(orders.findByIdForUpdate(id)).thenReturn(Optional.of(order));
        com.thecodereveal.shopease.dto.ShipmentUpdateRequest shipment =
                new com.thecodereveal.shopease.dto.ShipmentUpdateRequest();

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.updateShipment(id, shipment, "admin@example.com"));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(orders, never()).save(any());
        verifyNoInteractions(support);
    }

    @Test
    void onlyRecordsCodCollectionAfterDelivery() {
        UUID id = UUID.randomUUID();
        Payment payment = Payment.builder().paymentStatus(PaymentStatus.PENDING).paymentMethod("COD").build();
        Order order = Order.builder().id(id).orderStatus(OrderStatus.IN_PROGRESS)
                .paymentMethod("COD").payment(payment).build();
        when(orders.findByIdForUpdate(id)).thenReturn(Optional.of(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.confirmCodPayment(id, "admin@example.com"));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(PaymentStatus.PENDING, payment.getPaymentStatus());
        verify(orders, never()).save(any());
    }

    @Test
    void rejectsInvalidDateRangeBeforeQueryingOrders() {
        assertThrows(ResponseStatusException.class, () -> service.search(1, 20, null,
                null, null, null, null, java.time.LocalDate.parse("2025-02-02"),
                java.time.LocalDate.parse("2025-02-01"), "orderDate", "desc"));
        verifyNoInteractions(orders);
    }
}
