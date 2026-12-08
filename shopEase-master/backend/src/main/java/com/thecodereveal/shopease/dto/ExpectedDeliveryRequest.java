package com.thecodereveal.shopease.dto;

import lombok.Data;

import java.util.Date;

@Data
public class ExpectedDeliveryRequest {
    private Date expectedDeliveryDate;
}
