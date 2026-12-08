package com.thecodereveal.shopease.dto;

import com.thecodereveal.shopease.entities.OrderStatus;
import com.thecodereveal.shopease.entities.PaymentStatus;
import com.thecodereveal.shopease.entities.RefundStatus;
import lombok.Builder;
import lombok.Value;

import java.util.UUID;

@Value
@Builder
public class OrderActionResponse {
    UUID orderId;
    OrderStatus orderStatus;
    PaymentStatus paymentStatus;
    RefundStatus refundStatus;
    String message;
}
