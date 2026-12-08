package com.thecodereveal.shopease.services;

import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.RefundCreateParams;
import com.thecodereveal.shopease.repositories.OrderRefundRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class OrderRefundService {
    private final OrderRefundRepository refundRepository;
    private final OrderRefundTransactions transactions;

    public OrderRefundService(OrderRefundRepository refundRepository,
                              OrderRefundTransactions transactions) {
        this.refundRepository = refundRepository;
        this.transactions = transactions;
    }

    public void process(UUID refundId) {
        OrderRefundWork work = transactions.claim(refundId);
        if (work == null) return;
        if (work.paymentIntentId() == null || work.paymentIntentId().isBlank()) {
            transactions.markNotRequired(refundId);
            return;
        }
        try {
            PaymentIntent intent = PaymentIntent.retrieve(work.paymentIntentId());
            String linkedOrder = intent.getMetadata() == null ? null : intent.getMetadata().get("orderId");
            long expectedAmount = work.amount().multiply(BigDecimal.valueOf(100)).longValueExact();
            if (!work.orderId().toString().equals(linkedOrder) ||
                    !"inr".equalsIgnoreCase(intent.getCurrency()) ||
                    ("succeeded".equals(intent.getStatus()) &&
                            !Long.valueOf(expectedAmount).equals(intent.getAmountReceived()))) {
                transactions.markFailed(refundId, "Payment verification did not match this order.", null);
                return;
            }

            if ("canceled".equals(intent.getStatus())) {
                transactions.markNotRequired(refundId);
                return;
            }
            if (!"succeeded".equals(intent.getStatus())) {
                if (intent.getStatus().startsWith("requires_") || "requires_capture".equals(intent.getStatus())) {
                    PaymentIntent canceled = intent.cancel();
                    if ("canceled".equals(canceled.getStatus())) transactions.markNotRequired(refundId);
                    else transactions.retry(refundId, "Payment cancellation is still pending.");
                } else {
                    transactions.retry(refundId, "Payment is still processing; reconciliation is scheduled.");
                }
                return;
            }

            RefundCreateParams params = RefundCreateParams.builder()
                    .setPaymentIntent(intent.getId())
                    .setAmount(expectedAmount)
                    .putMetadata("orderId", work.orderId().toString())
                    .build();
            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey("shopease-refund-" + refundId)
                    .build();
            Refund refund = Refund.create(params, options);
            if ("succeeded".equalsIgnoreCase(refund.getStatus())) {
                transactions.markSucceeded(refundId, refund.getId());
            } else if ("failed".equalsIgnoreCase(refund.getStatus()) ||
                    "canceled".equalsIgnoreCase(refund.getStatus())) {
                transactions.markFailed(refundId, "Stripe reported that the refund failed.", refund.getId());
            } else {
                transactions.markProcessing(refundId, refund.getId());
            }
        } catch (StripeException | ArithmeticException exception) {
            // A timeout can happen after Stripe accepts a request. Keep the same
            // idempotency key and reconcile instead of reporting a false success.
            transactions.retry(refundId, "Stripe response could not be confirmed; safe retry scheduled.");
        }
    }

    public void processForOrder(UUID orderId) {
        refundRepository.findByOrderId(orderId).ifPresent(refund -> process(refund.getId()));
    }

    @Scheduled(fixedDelayString = "${shopease.order-jobs-delay-ms:30000}")
    public void reconcileDueRefunds() {
        Date now = new Date();
        Date staleBefore = new Date(now.getTime() - 5 * 60_000L);
        List<UUID> dueIds = refundRepository.findDueIds(
                com.thecodereveal.shopease.entities.RefundStatus.PENDING,
                com.thecodereveal.shopease.entities.RefundStatus.PROCESSING,
                now, staleBefore, PageRequest.of(0, 25));
        dueIds.forEach(this::process);
    }

    public void retryFailed(UUID orderId) {
        refundRepository.findByOrderId(orderId).ifPresent(refund -> {
            transactions.queueRetry(refund.getId());
            process(refund.getId());
        });
    }
}
