package com.thecodereveal.shopease.dto;

import com.thecodereveal.shopease.entities.OrderStatus;
import lombok.Data;

@Data
public class OrderStatusUpdateRequest {
    private OrderStatus status;
    private String note;
}
