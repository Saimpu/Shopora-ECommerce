package com.thecodereveal.shopease.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stripe.model.PaymentIntent;
import com.thecodereveal.shopease.repositories.ProcessedStripeEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StripeWebhookServiceTest {
    @Mock private ProcessedStripeEventRepository events;
    @Mock private OrderService orderService;
    @Mock private OrderRefundTransactions refundTransactions;
    @InjectMocks private StripeWebhookService service;

    @Test
    void ignoresPreviouslyClaimedStripeEvent() {
        when(events.claimIfNew(eq("evt_already_seen"), eq("payment_intent.succeeded"), any()))
                .thenReturn(0);

        assertFalse(service.process("evt_already_seen", "payment_intent.succeeded",
                new ObjectMapper().createObjectNode(), null));

        verifyNoInteractions(orderService, refundTransactions);
    }

    @Test
    void routesAsynchronousProcessingEventsToOrderPaymentState() {
        PaymentIntent intent = mock(PaymentIntent.class);
        when(events.claimIfNew(eq("evt_processing"), eq("payment_intent.processing"), any())).thenReturn(1);

        assertTrue(service.process("evt_processing", "payment_intent.processing",
                new ObjectMapper().createObjectNode(), intent));

        verify(orderService).markPaymentIntentProcessing(intent);
        verifyNoInteractions(refundTransactions);
    }

    @Test
    void routesPaymentFailureEventsToOrderPaymentState() {
        PaymentIntent intent = mock(PaymentIntent.class);
        when(events.claimIfNew(eq("evt_failed"), eq("payment_intent.payment_failed"), any())).thenReturn(1);

        assertTrue(service.process("evt_failed", "payment_intent.payment_failed",
                new ObjectMapper().createObjectNode(), intent));

        verify(orderService).markPaymentIntentFailed(intent, false);
        verifyNoInteractions(refundTransactions);
    }
}
