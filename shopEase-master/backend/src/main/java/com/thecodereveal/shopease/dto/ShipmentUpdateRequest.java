package com.thecodereveal.shopease.dto;

import lombok.Data;

import java.util.Date;

@Data
public class ShipmentUpdateRequest {
    private String carrier;
    private String trackingNumber;
    private String trackingUrl;
    private Date shipmentDate;
    private Date expectedDeliveryDate;
    private String deliveryNotes;
}
