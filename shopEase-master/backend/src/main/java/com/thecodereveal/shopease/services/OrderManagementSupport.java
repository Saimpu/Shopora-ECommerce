package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.entities.EmailNotificationOutbox;
import com.thecodereveal.shopease.entities.Order;
import com.thecodereveal.shopease.entities.OrderStatus;
import com.thecodereveal.shopease.entities.OrderStatusHistory;
import com.thecodereveal.shopease.repositories.EmailNotificationOutboxRepository;
import com.thecodereveal.shopease.repositories.OrderStatusHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Service
public class OrderManagementSupport {
    private final OrderStatusHistoryRepository historyRepository;
    private final EmailNotificationOutboxRepository outboxRepository;

    public OrderManagementSupport(OrderStatusHistoryRepository historyRepository,
                                  EmailNotificationOutboxRepository outboxRepository) {
        this.historyRepository = historyRepository;
        this.outboxRepository = outboxRepository;
    }

    public void recordStatus(Order order, OrderStatus previous, OrderStatus next,
                             String actorEmail, String note) {
        OrderStatusHistory item = new OrderStatusHistory();
        item.setOrder(order);
        item.setPreviousStatus(previous);
        item.setNewStatus(next);
        item.setChangedAt(new Date());
        item.setActorEmail(actorEmail);
        item.setNote(note == null || note.isBlank() ? null : note.trim());
        historyRepository.save(item);
    }

    @Transactional
    public void enqueue(Order order, String eventType) {
        enqueue(order, eventType, eventType);
    }

    @Transactional
    public void enqueue(Order order, String eventType, String dedupeKey) {
        if (order.getUser() == null || order.getUser().getEmail() == null ||
                outboxRepository.existsByOrderIdAndEventTypeAndDedupeKey(order.getId(), eventType, dedupeKey)) {
            return;
        }
        Date now = new Date();
        EmailNotificationOutbox notice = new EmailNotificationOutbox();
        notice.setOrderId(order.getId());
        notice.setEventType(eventType);
        notice.setDedupeKey(dedupeKey);
        notice.setRecipientEmail(order.getUser().getEmail());
        notice.setStatus("PENDING");
        notice.setAttempts(0);
        notice.setCreatedAt(now);
        notice.setNextAttemptAt(now);
        outboxRepository.save(notice);
    }
}
