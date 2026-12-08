package com.thecodereveal.shopease.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.thecodereveal.shopease.auth.entities.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name="orders")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Order {

    @Id
    @GeneratedValue
    private UUID id;

    @Temporal(TemporalType.TIMESTAMP)
    private Date orderDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id",nullable = false)
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "address_id",nullable = false)
    @ToString.Exclude
    @JsonIgnore
    @EqualsAndHashCode.Exclude
    private Address address;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus orderStatus;

    @Column(nullable = false)
    private String paymentMethod;

    @Column(nullable = true)
    private String shipmentTrackingNumber;

    @Column(length = 120)
    private String shipmentCarrier;

    @Column(length = 2048)
    private String shipmentTrackingUrl;

    @Temporal(TemporalType.TIMESTAMP)
    private Date shipmentDate;

    @Column(nullable = true)
    @Temporal(TemporalType.TIMESTAMP)
    private Date expectedDeliveryDate;

    @Temporal(TemporalType.TIMESTAMP)
    private Date actualDeliveryDate;

    @Column(length = 1000)
    private String deliveryNotes;

    @Column(length = 500)
    private String cancellationReason;

    @Temporal(TemporalType.TIMESTAMP)
    private Date cancelledAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date codConfirmedAt;

    @Column(length = 320)
    private String codConfirmedBy;

    @Temporal(TemporalType.TIMESTAMP)
    private Date codPaymentCollectedAt;

    @Column(length = 320)
    private String codPaymentCollectedBy;

    @Version
    private long version;

    @OneToMany(fetch = FetchType.LAZY,mappedBy = "order",cascade = CascadeType.ALL)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<OrderItem> orderItemList;

    @Column(precision = 19, scale = 2)
    private BigDecimal discount;

    @OneToOne(fetch = FetchType.LAZY,mappedBy = "order",cascade = CascadeType.ALL)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Payment payment;

    @OneToOne(fetch = FetchType.LAZY, mappedBy = "order")
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private OrderRefund refund;

}
