package com.thecodereveal.shopease.auth.dto;

import lombok.Data;
import lombok.ToString;

@Data
public class ResetPasswordRequest {

    @ToString.Exclude
    private String token;

    @ToString.Exclude
    private String newPassword;

    @ToString.Exclude
    private String confirmPassword;
}