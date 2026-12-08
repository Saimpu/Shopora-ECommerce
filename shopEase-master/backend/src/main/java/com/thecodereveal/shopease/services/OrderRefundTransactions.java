package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.entities.*;
import com.thecodereveal.shopease.repositories.OrderRefundRepository;
import com.thecodereveal.shopease.repositories.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Calendar;
import java.util.Date;
import java.util.UUID;

@Service
public class OrderRefundTransactions {
    private final OrderRefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final OrderManagementSupport managementSupport;

    public OrderRefundTransactions(OrderRefundRepository refundRepository,
                                   OrderRepository orderRepository,
                                   OrderManagementSupport managementSupport) {
        this.refundRepository = refundRepository;
        this.orderRepository = orderRepository;
        this.managementSupport = managementSupport;
    }

    @Transactional
    public OrderRefundWork claim(UUID refundId) {
        OrderRefund refund = refundRepository.findByIdForUpdate(refundId).orElse(null);
        Date now = new Date();
        if (refund == null || refund.getStatus() == RefundStatus.SUCCEEDED ||
                refund.getStatus() == RefundStatus.FAILED ||
                refund.getStatus() == RefundStatus.NOT_REQUIRED) return null;
        if (refund.getNextAttemptAt() != null && refund.getNextAttemptAt().after(now)) return null;
        if (refund.getStatus() == RefundStatus.PROCESSING &&
                refund.getUpdatedAt().after(new Date(now.getTime() - 5 * 60_000L))) return null;
        refund.setStatus(RefundStatus.PROCESSING);
        refund.setAttempts(refund.getAttempts() + 1);
        refund.setUpdatedAt(now);
        refundRepository.save(refund);
        return new OrderRefundWork(refund.getId(), refund.getOrder().getId(),
                refund.getPaymentIntentId(), refund.getAmount(), refund.getReason());
    }

    @Transactional
    public void markSucceeded(UUID id, String stripeRefundId) {
        OrderRefund refund = refundRepository.findByIdForUpdate(id).orElse(null);
        if (refund == null || refund.getStatus() == RefundStatus.SUCCEEDED) return;
        Date now = new Date();
        refund.setStripeRefundId(stripeRefundId);
        refund.setStatus(RefundStatus.SUCCEEDED);
        refund.setUpdatedAt(now);
        refund.setCompletedAt(now);
        refund.setNextAttemptAt(null);
        refund.setLastError(null);
        Order order = orderRepository.findByIdForUpdate(refund.getOrder().getId()).orElse(refund.getOrder());
        if (order.getPayment() != null) {
            order.getPayment().setPaymentStatus(PaymentStatus.COMPLETED);
            order.getPayment().setPaymentDate(now);
        }
        refundRepository.save(refund);
        orderRepository.save(order);
        managementSupport.enqueue(order, "REFUND_COMPLETED");
    }

    @Transactional
    public void markNotRequired(UUID id) {
        OrderRefund refund = refundRepository.findByIdForUpdate(id).orElse(null);
        if (refund == null || refund.getStatus() == RefundStatus.SUCCEEDED) return;
        Date now = new Date();
        refund.setStatus(RefundStatus.NOT_REQUIRED);
        refund.setUpdatedAt(now);
        refund.setCompletedAt(now);
        refund.setNextAttemptAt(null);
        refund.setLastError(null);
        Order order = orderRepository.findByIdForUpdate(refund.getOrder().getId()).orElse(refund.getOrder());
        if (order.getPayment() != null && order.getPayment().getPaymentStatus() != PaymentStatus.COMPLETED) {
            order.getPayment().setPaymentStatus(PaymentStatus.FAILED);
        }
        refundRepository.save(refund);
        orderRepository.save(order);
    }

    @Transactional
    public void markProcessing(UUID id, String stripeRefundId) {
        refundRepository.findByIdForUpdate(id).ifPresent(refund -> {
            if (refund.getStatus() == RefundStatus.SUCCEEDED ||
                    refund.getStatus() == RefundStatus.FAILED ||
                    refund.getStatus() == RefundStatus.NOT_REQUIRED) return;
            refund.setStatus(RefundStatus.PROCESSING);
            refund.setStripeRefundId(stripeRefundId);
            refund.setUpdatedAt(new Date());
            refund.setNextAttemptAt(null);
            refundRepository.save(refund);
        });
    }

    @Transactional
    public void retry(UUID id, String safeError) {
        refundRepository.findByIdForUpdate(id).ifPresent(refund -> {
            if (refund.getStatus() == RefundStatus.SUCCEEDED || refund.getStatus() == RefundStatus.NOT_REQUIRED) return;
            Date now = new Date();
            refund.setStatus(RefundStatus.PENDING);
            refund.setLastError(safeError);
            refund.setUpdatedAt(now);
            Calendar next = Calendar.getInstance();
            next.setTime(now);
            next.add(Calendar.MINUTE, (int) Math.min(60, 1L << Math.min(6, refund.getAttempts())));
            refund.setNextAttemptAt(next.getTime());
            refundRepository.save(refund);
        });
    }

    @Transactional
    public void markFailed(UUID id, String safeError, String stripeRefundId) {
        OrderRefund refund = refundRepository.findByIdForUpdate(id).orElse(null);
        if (refund == null || refund.getStatus() == RefundStatus.SUCCEEDED) return;
        Date now = new Date();
        refund.setStatus(RefundStatus.FAILED);
        refund.setStripeRefundId(stripeRefundId);
        refund.setLastError(safeError);
        refund.setUpdatedAt(now);
        refund.setCompletedAt(now);
        refund.setNextAttemptAt(null);
        refundRepository.save(refund);
        managementSupport.enqueue(refund.getOrder(), "REFUND_FAILED");
    }

    @Transactional
    public void queueRetry(UUID id) {
        OrderRefund refund = refundRepository.findByIdForUpdate(id).orElseThrow();
        if (refund.getStatus() != RefundStatus.FAILED) return;
        refund.setStatus(RefundStatus.PENDING);
        refund.setLastError(null);
        refund.setNextAttemptAt(new Date());
        refund.setUpdatedAt(new Date());
        refundRepository.save(refund);
    }

    @Transactional
    public void applyRefundEvent(String paymentIntentId, String refundId, String status,
                                 Long amountMinor, String currency, String metadataOrderId) {
        OrderRefund refund = refundRepository.findByStripeRefundId(refundId)
                .or(() -> refundRepository.findFirstByPaymentIntentId(paymentIntentId))
                .orElse(null);
        if (refund == null) return;
        long expectedAmount;
        try {
            expectedAmount = refund.getAmount().multiply(java.math.BigDecimal.valueOf(100)).longValueExact();
        } catch (ArithmeticException exception) {
            return;
        }
        if (paymentIntentId == null || !paymentIntentId.equals(refund.getPaymentIntentId()) ||
                refund.getOrder() == null || metadataOrderId == null ||
                !refund.getOrder().getId().toString().equals(metadataOrderId) ||
                amountMinor == null || amountMinor != expectedAmount ||
                !"inr".equalsIgnoreCase(currency)) return;
        if ("succeeded".equalsIgnoreCase(status)) markSucceeded(refund.getId(), refundId);
        else if ("failed".equalsIgnoreCase(status) || "canceled".equalsIgnoreCase(status)) {
            markFailed(refund.getId(), "Stripe reported that the refund failed.", refundId);
        } else markProcessing(refund.getId(), refundId);
    }
}
