package com.thecodereveal.shopease.services;

import com.stripe.exception.StripeException;
import com.stripe.model.Charge;
import com.stripe.model.PaymentIntent;
import com.stripe.model.PaymentMethod;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.thecodereveal.shopease.entities.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Component
public class PaymentIntentService {

    public PaymentIntent retrievePaymentIntent(String paymentIntentId) throws StripeException {
        return PaymentIntent.retrieve(paymentIntentId);
    }

    public Map<String, String> createPaymentIntent(Order order) throws StripeException {
        return createPaymentIntent(order, "shopease-order-" + order.getId() + "-initial");
    }

    /** Creates a replacement only after the previous intent is terminally cancelled. */
    public Map<String, String> createRetryPaymentIntent(Order order, PaymentIntent previous) throws StripeException {
        if (previous == null || !"canceled".equals(previous.getStatus())) {
            throw new IllegalArgumentException("A new payment session can only replace a cancelled session.");
        }
        return createPaymentIntent(order, "shopease-order-" + order.getId() + "-retry-from-" + previous.getId());
    }

    public Map<String, String> credentials(PaymentIntent intent) {
        Map<String, String> credentials = new HashMap<>();
        credentials.put("client_secret", intent.getClientSecret());
        credentials.put("paymentIntentId", intent.getId());
        return credentials;
    }

    /** Reads the actual method from Stripe's Charge/PaymentMethod objects, never from browser input. */
    public String resolvePaymentMethod(PaymentIntent intent) {
        if (intent == null) return "ONLINE";
        try {
            String type = null;
            String chargeId = intent.getLatestCharge();
            if (chargeId != null && !chargeId.isBlank()) {
                Charge charge = intent.getLatestChargeObject();
                if (charge == null) charge = Charge.retrieve(chargeId);
                if (charge != null && intent.getId().equals(charge.getPaymentIntent())
                        && charge.getPaymentMethodDetails() != null) {
                    type = charge.getPaymentMethodDetails().getType();
                }
            }
            if ((type == null || type.isBlank()) && intent.getPaymentMethod() != null) {
                PaymentMethod paymentMethod = intent.getPaymentMethodObject();
                if (paymentMethod == null) paymentMethod = PaymentMethod.retrieve(intent.getPaymentMethod());
                if (paymentMethod != null && intent.getPaymentMethod().equals(paymentMethod.getId())) {
                    type = paymentMethod.getType();
                }
            }
            return normalizePaymentMethodType(type);
        } catch (StripeException exception) {
            throw new IllegalStateException("Stripe payment method could not be verified.", exception);
        }
    }

    static String normalizePaymentMethodType(String type) {
        if (type == null || type.isBlank()) return "ONLINE";
        String normalized = type.trim().replaceAll("[^A-Za-z0-9]+", "_")
                .replaceAll("^_+|_+$", "").toUpperCase(Locale.ROOT);
        return normalized.isBlank() ? "ONLINE" : normalized;
    }

    private Map<String, String> createPaymentIntent(Order order, String idempotencyKey) throws StripeException {
        long amount = order.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValueExact();
        if (amount <= 0) throw new IllegalArgumentException("Payment amount must be positive.");

        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(amount)
                .setCurrency("inr")
                .putMetadata("orderId", order.getId().toString())
                .setDescription("Shopease Order - " + order.getId())
                .setAutomaticPaymentMethods(PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                        .setEnabled(true).build())
                .build();

        RequestOptions options = RequestOptions.builder().setIdempotencyKey(idempotencyKey).build();
        PaymentIntent paymentIntent = PaymentIntent.create(params, options);
        order.getPayment().setPaymentIntentId(paymentIntent.getId());
        return credentials(paymentIntent);
    }
}
