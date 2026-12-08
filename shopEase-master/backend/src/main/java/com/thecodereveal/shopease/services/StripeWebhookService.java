package com.thecodereveal.shopease.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.stripe.model.PaymentIntent;
import com.thecodereveal.shopease.entities.ProcessedStripeEvent;
import com.thecodereveal.shopease.repositories.ProcessedStripeEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Service
public class StripeWebhookService {
    private final ProcessedStripeEventRepository eventRepository;
    private final OrderService orderService;
    private final OrderRefundTransactions refundTransactions;

    public StripeWebhookService(ProcessedStripeEventRepository eventRepository,
                                OrderService orderService,
                                OrderRefundTransactions refundTransactions) {
        this.eventRepository = eventRepository;
        this.orderService = orderService;
        this.refundTransactions = refundTransactions;
    }

    @Transactional
    public boolean process(String eventId, String eventType, JsonNode object, PaymentIntent intent) {
        if (eventId == null || eventId.isBlank() || eventType == null) throw new IllegalArgumentException("Invalid Stripe event.");
        if (eventRepository.claimIfNew(eventId, eventType, new Date()) == 0) return false;
        switch (eventType) {
            case "payment_intent.succeeded" -> orderService.confirmStripePayment(requireIntent(intent));
            case "payment_intent.processing" -> orderService.markPaymentIntentProcessing(requireIntent(intent));
            case "payment_intent.payment_failed" -> orderService.markPaymentIntentFailed(requireIntent(intent), false);
            case "payment_intent.canceled" -> orderService.markPaymentIntentFailed(requireIntent(intent), true);
            case "refund.created", "refund.updated", "refund.failed" -> applyRefund(object, eventType);
            case "charge.refunded" -> applyChargeRefund(object);
            default -> { /* verified, unrelated events are safely recorded once */ }
        }
        return true;
    }

    private void applyRefund(JsonNode object, String eventType) {
        if (object == null) return;
        String paymentIntent = text(object, "payment_intent");
        String refundId = text(object, "id");
        String status = text(object, "status");
        Long amount = object.path("amount").canConvertToLong() ? object.path("amount").asLong() : null;
        String currency = text(object, "currency");
        String metadataOrderId = text(object.path("metadata"), "orderId");
        if ("refund.failed".equals(eventType)) status = "failed";
        if (refundId != null) refundTransactions.applyRefundEvent(
                paymentIntent, refundId, status, amount, currency, metadataOrderId);
    }

    private void applyChargeRefund(JsonNode object) {
        if (object == null) return;
        String paymentIntent = text(object, "payment_intent");
        JsonNode data = object.path("refunds").path("data");
        if (data.isArray()) {
            for (JsonNode item : data) {
                String refundId = text(item, "id");
                Long amount = item.path("amount").canConvertToLong() ? item.path("amount").asLong() : null;
                String currency = text(item, "currency");
                String metadataOrderId = text(item.path("metadata"), "orderId");
                if (refundId != null) refundTransactions.applyRefundEvent(
                        paymentIntent, refundId, text(item, "status"), amount, currency, metadataOrderId);
            }
        }
    }

    private String text(JsonNode object, String key) {
        JsonNode value = object.path(key);
        if (value.isTextual()) return value.asText();
        if (value.isObject()) return value.path("id").asText(null);
        return null;
    }

    private PaymentIntent requireIntent(PaymentIntent intent) {
        if (intent == null) throw new IllegalArgumentException("Stripe PaymentIntent was unavailable.");
        return intent;
    }
}
