package com.thecodereveal.shopease.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Date;
import java.util.UUID;

@Entity
@Table(name = "order_refund", uniqueConstraints = {
        @UniqueConstraint(name = "uk_order_refund_order", columnNames = "order_id"),
        @UniqueConstraint(name = "uk_order_refund_stripe_id", columnNames = "stripe_refund_id")
})
@Getter
@Setter
@NoArgsConstructor
public class OrderRefund {
    @Id
    @GeneratedValue
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    @JsonIgnore
    private Order order;

    @Column(length = 255)
    private String paymentIntentId;

    @Column(length = 255)
    private String stripeRefundId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private RefundStatus status;

    @Column(length = 500)
    private String reason;

    @Column(length = 500)
    private String lastError;

    @Column(nullable = false)
    private int attempts;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(nullable = false)
    private Date createdAt;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(nullable = false)
    private Date updatedAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date nextAttemptAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date completedAt;
}
