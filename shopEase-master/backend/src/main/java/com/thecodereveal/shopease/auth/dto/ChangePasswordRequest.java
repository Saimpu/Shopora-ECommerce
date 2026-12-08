package com.thecodereveal.shopease.auth.dto;

import lombok.Data;
import lombok.ToString;

@Data
public class ChangePasswordRequest {

    @ToString.Exclude
    private String currentPassword;

    @ToString.Exclude
    private String newPassword;

    @ToString.Exclude
    private String confirmPassword;
}