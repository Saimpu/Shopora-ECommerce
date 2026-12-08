package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.entities.OrderStatus;
import com.thecodereveal.shopease.entities.PaymentStatus;
import com.thecodereveal.shopease.repositories.OrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.EnumSet;
import java.util.UUID;

/** Expires stale unpaid online orders; the per-order service re-locks and revalidates before restoring stock. */
@Service
public class UnpaidOrderExpirationJob {
    private final OrderRepository orders;
    private final OrderService orderService;
    private final OrderRefundService refundService;

    @Value("${shopease.unpaid-payment-expiration-minutes:60}")
    private long expirationMinutes;

    public UnpaidOrderExpirationJob(OrderRepository orders, OrderService orderService, OrderRefundService refundService) {
        this.orders = orders;
        this.orderService = orderService;
        this.refundService = refundService;
    }

    @Scheduled(fixedDelayString = "${shopease.unpaid-payment-expiration-scan-ms:60000}")
    public void expireStalePayments() {
        Date cutoff = new Date(System.currentTimeMillis() - Math.max(1L, expirationMinutes) * 60_000L);
        for (UUID id : orders.findExpiredUnpaidOnlineOrderIds(OrderStatus.PENDING, cutoff,
                EnumSet.of(PaymentStatus.PENDING, PaymentStatus.PROCESSING, PaymentStatus.FAILED), PageRequest.of(0, 50))) {
            try {
                if (orderService.expireUnpaidOrder(id, cutoff)) refundService.processForOrder(id);
            } catch (RuntimeException ignored) {
                // Keep the row eligible for the next scheduled pass; do not log customer/payment data.
            }
        }
    }
}
