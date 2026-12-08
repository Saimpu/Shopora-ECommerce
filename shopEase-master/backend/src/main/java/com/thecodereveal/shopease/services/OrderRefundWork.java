package com.thecodereveal.shopease.services;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderRefundWork(UUID refundId, UUID orderId, String paymentIntentId,
                              BigDecimal amount, String reason) {
}
