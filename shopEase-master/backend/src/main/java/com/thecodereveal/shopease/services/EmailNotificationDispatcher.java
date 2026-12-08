package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.entities.EmailNotificationOutbox;
import com.thecodereveal.shopease.entities.Order;
import com.thecodereveal.shopease.auth.services.EmailService;
import com.thecodereveal.shopease.repositories.EmailNotificationOutboxRepository;
import com.thecodereveal.shopease.repositories.OrderRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class EmailNotificationDispatcher {

    private static final Logger log =
            LoggerFactory.getLogger(EmailNotificationDispatcher.class);

    private final EmailNotificationOutboxRepository outboxRepository;
    private final OrderRepository orderRepository;
    private final EmailService emailService;
    private final EmailNotificationStateService stateService;

    public EmailNotificationDispatcher(
            EmailNotificationOutboxRepository outboxRepository,
            OrderRepository orderRepository,
            EmailService emailService,
            EmailNotificationStateService stateService) {

        this.outboxRepository = outboxRepository;
        this.orderRepository = orderRepository;
        this.emailService = emailService;
        this.stateService = stateService;
    }

    @Scheduled(fixedDelayString = "${shopease.order-jobs-delay-ms:30000}")
    public void dispatchDueNotifications() {

        log.info("Checking pending email notifications...");

        List<UUID> due;

        try {
            due = outboxRepository.findDueIds(
                    new Date(),
                    PageRequest.of(0, 25)
            );
        } catch (Exception exception) {
            log.error("Unable to retrieve pending notifications", exception);
            return;
        }

        log.info("Found {} pending email notifications", due.size());

        for (UUID id : due) {
            try {
                dispatchOne(id);
            } catch (Exception exception) {
                log.error(
                        "Notification processing failed. ID: {}",
                        id,
                        exception
                );
            }
        }
    }

    private void dispatchOne(UUID id) {

        EmailNotificationOutbox notice = stateService.claim(id);

        if (notice == null) {
            log.debug("Notification unavailable for processing: {}", id);
            return;
        }

        log.info(
                "Processing notification. ID: {}, Event: {}",
                id,
                notice.getEventType()
        );

        try {

            Order order = orderRepository
                    .findWithUserAndRefundById(notice.getOrderId())
                    .orElseThrow(() ->
                            new IllegalStateException("Order is unavailable")
                    );

            List<String> productSummary = order.getOrderItemList()
                    .stream()
                    .limit(8)
                    .map(item ->
                            Objects.toString(
                                    item.getProduct().getName(),
                                    "Product"
                            ) + " × " + item.getQuantity()
                    )
                    .toList();

            log.info(
                    "Attempting to send email for order: {}",
                    order.getId()
            );

            emailService.sendOrderNotification(
                    notice.getRecipientEmail(),
                    order.getUser().getFirstName(),
                    order.getId().toString(),
                    notice.getEventType(),
                    order.getOrderDate(),
                    order.getOrderStatus().name(),
                    order.getPaymentMethod(),
                    order.getTotalAmount(),
                    productSummary,
                    order.getShipmentCarrier(),
                    order.getShipmentTrackingNumber(),
                    order.getShipmentTrackingUrl(),
                    order.getExpectedDeliveryDate(),
                    order.getRefund() == null
                            ? null : order.getRefund().getAmount(),
                    order.getRefund() == null
                            ? null : order.getRefund().getStatus().name()
            );

            stateService.markSent(id);

            log.info(
                    "Email notification marked as sent. ID: {}, Order: {}",
                    id,
                    order.getId()
            );

        } catch (Exception exception) {

            log.error(
                    "Failed to send or record email notification. ID: {}",
                    id,
                    exception
            );

            try {
                stateService.markRetry(
                        id,
                        exception.getClass().getSimpleName()
                );

                log.info("Notification scheduled for retry. ID: {}", id);

            } catch (Exception retryException) {

                log.error(
                        "Failed to update notification retry status. ID: {}",
                        id,
                        retryException
                );
            }
        }
    }
}