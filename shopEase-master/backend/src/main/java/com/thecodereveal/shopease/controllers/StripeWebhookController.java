package com.thecodereveal.shopease.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.net.Webhook;
import com.thecodereveal.shopease.services.StripeWebhookService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/webhook")
public class StripeWebhookController {
    @Value("${stripe.webhook.secret}")
    private String webhookSecret;

    private final StripeWebhookService webhookService;
    private final ObjectMapper objectMapper;

    public StripeWebhookController(StripeWebhookService webhookService, ObjectMapper objectMapper) {
        this.webhookService = webhookService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/stripe")
    public ResponseEntity<String> handleWebhook(@RequestBody String payload,
                                                @RequestHeader("Stripe-Signature") String signature) {
        final Event event;
        try {
            event = Webhook.constructEvent(payload, signature, webhookSecret);
        } catch (SignatureVerificationException exception) {
            return ResponseEntity.badRequest().body("Invalid Stripe signature");
        } catch (Exception exception) {
            return ResponseEntity.badRequest().body("Invalid webhook payload");
        }

        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode object = root.path("data").path("object");
            PaymentIntent intent = null;
            if (event.getType() != null && event.getType().startsWith("payment_intent.")) {
                String id = object.path("id").asText();
                if (!id.startsWith("pi_")) return ResponseEntity.badRequest().body("Invalid PaymentIntent ID");
                intent = PaymentIntent.retrieve(id);
            }
            webhookService.process(event.getId(), event.getType(), object, intent);
            return ResponseEntity.ok("Webhook received");
        } catch (Exception exception) {
            // Do not log webhook body, secrets, or payment details. A 5xx asks Stripe to retry.
            return ResponseEntity.internalServerError().body("Webhook processing failed");
        }
    }
}
