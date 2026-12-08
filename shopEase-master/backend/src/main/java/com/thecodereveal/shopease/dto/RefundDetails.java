package com.thecodereveal.shopease.dto;

import com.thecodereveal.shopease.entities.RefundStatus;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.util.Date;

@Value
@Builder
public class RefundDetails {
    BigDecimal amount;
    RefundStatus status;
    String reason;
    String lastError;
    Date createdAt;
    Date completedAt;
}
