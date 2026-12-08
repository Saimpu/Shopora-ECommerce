package com.thecodereveal.shopease.dto;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;

@Value
@Builder
public class AdminOrderStatistics {
    long totalOrders;
    long pendingOrders;
    long confirmedOrders;
    long inProgressOrders;
    long shippedOrders;
    long deliveredOrders;
    long cancelledOrders;
    long pendingRefunds;
    long processingRefunds;
    long completedRefunds;
    long failedRefunds;
    BigDecimal collectedRevenue;
    BigDecimal refundedTotal;
}
