package com.thecodereveal.shopease.dto;

import lombok.Builder;
import lombok.Value;

import java.util.List;

@Value
@Builder
public class AdminOrderPage {
    List<OrderDetails> content;
    int page;
    int size;
    long totalElements;
    int totalPages;
}
