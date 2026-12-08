package com.thecodereveal.shopease.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaymentIntentServiceTest {
    @Test
    void normalizesVerifiedStripePaymentMethodTypes() {
        assertEquals("CARD", PaymentIntentService.normalizePaymentMethodType("card"));
        assertEquals("UPI", PaymentIntentService.normalizePaymentMethodType("upi"));
        assertEquals("US_BANK_ACCOUNT", PaymentIntentService.normalizePaymentMethodType("us_bank_account"));
        assertEquals("ONLINE", PaymentIntentService.normalizePaymentMethodType(null));
    }
}
