package com.thecodereveal.shopease.dto;

import com.thecodereveal.shopease.entities.OrderStatus;
import lombok.Builder;
import lombok.Value;

import java.util.Date;

@Value
@Builder
public class OrderStatusHistoryDto {
    OrderStatus previousStatus;
    OrderStatus newStatus;
    Date changedAt;
    String actor;
    String note;
}
