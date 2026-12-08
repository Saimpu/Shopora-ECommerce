package com.thecodereveal.shopease.dto;

import lombok.Builder;
import lombok.Value;

import java.util.UUID;

@Value
@Builder
public class OrderAddressDto {
    UUID id;
    String name;
    String street;
    String city;
    String state;
    String zipCode;
    String phoneNumber;
}
