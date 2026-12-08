package com.thecodereveal.shopease.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;
import java.util.UUID;

@Entity
@Table(name = "email_notification_outbox", uniqueConstraints = {
        @UniqueConstraint(name = "uk_order_email_event", columnNames = {"order_id", "event_type", "dedupe_key"})
}, indexes = @Index(name = "idx_email_outbox_due", columnList = "status,next_attempt_at"))
@Getter
@Setter
@NoArgsConstructor
public class EmailNotificationOutbox {
    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "event_type", nullable = false, length = 48)
    private String eventType;

    @Column(name = "dedupe_key", nullable = false, length = 120)
    private String dedupeKey;

    @Column(name = "recipient_email", nullable = false, length = 320)
    private String recipientEmail;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(nullable = false)
    private int attempts;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "created_at", nullable = false)
    private Date createdAt;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "next_attempt_at", nullable = false)
    private Date nextAttemptAt;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "sent_at")
    private Date sentAt;

    @Column(name = "last_error", length = 500)
    private String lastError;
}
