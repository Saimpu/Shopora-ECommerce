package com.thecodereveal.shopease.dto;

import com.thecodereveal.shopease.entities.OrderStatus;
import com.thecodereveal.shopease.entities.PaymentStatus;
import com.thecodereveal.shopease.entities.RefundStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderDetails {

    private UUID id;
    private Date orderDate;
    private Date paymentExpiresAt;
    private OrderAddressDto address;
    private BigDecimal totalAmount;
    private OrderStatus orderStatus;
    private String shipmentNumber;
    private String shipmentCarrier;
    private String shipmentTrackingUrl;
    private Date shipmentDate;
    private Date expectedDeliveryDate;
    private Date actualDeliveryDate;
    private String deliveryNotes;
    private String paymentMethod;
    private PaymentStatus paymentStatus;
    private RefundStatus refundStatus;
    private String cancellationReason;
    private Date cancelledAt;
    private Date codConfirmedAt;
    private String codConfirmedBy;
    private Date codPaymentCollectedAt;
    private String codPaymentCollectedBy;
    private String customerName;
    private String customerEmail;
    private String customerPhoneNumber;
    private RefundDetails refund;
    private List<OrderStatusHistoryDto> statusHistory;
    private List<OrderItemDetail> orderItemList;

}
