package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.entities.OrderRefund;
import com.thecodereveal.shopease.entities.Order;
import com.thecodereveal.shopease.entities.RefundStatus;
import com.thecodereveal.shopease.repositories.OrderRefundRepository;
import com.thecodereveal.shopease.repositories.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderRefundTransactionsTest {
    @Mock private OrderRefundRepository refunds;
    @Mock private OrderRepository orders;
    @Mock private OrderManagementSupport support;
    @InjectMocks private OrderRefundTransactions transactions;

    @Test
    void staleProcessingWebhookDoesNotReopenFailedRefund() {
        UUID id = UUID.randomUUID();
        OrderRefund refund = new OrderRefund();
        refund.setId(id);
        refund.setStatus(RefundStatus.FAILED);
        when(refunds.findByIdForUpdate(id)).thenReturn(Optional.of(refund));

        transactions.markProcessing(id, "re_123");

        assertEquals(RefundStatus.FAILED, refund.getStatus());
        verify(refunds, never()).save(refund);
    }

    @Test
    void ignoresRefundEventWithAmountThatDoesNotMatchTheOrderRecord() {
        UUID orderId = UUID.randomUUID();
        Order order = Order.builder().id(orderId).build();
        OrderRefund refund = new OrderRefund();
        refund.setId(UUID.randomUUID());
        refund.setOrder(order);
        refund.setPaymentIntentId("pi_order");
        refund.setAmount(new BigDecimal("12.50"));
        refund.setStatus(RefundStatus.PROCESSING);
        when(refunds.findByStripeRefundId("re_partial")).thenReturn(Optional.empty());
        when(refunds.findFirstByPaymentIntentId("pi_order")).thenReturn(Optional.of(refund));

        transactions.applyRefundEvent("pi_order", "re_partial", "succeeded", 100L, "inr", orderId.toString());

        assertEquals(RefundStatus.PROCESSING, refund.getStatus());
        verify(refunds, never()).save(refund);
        verifyNoInteractions(orders, support);
    }
}
