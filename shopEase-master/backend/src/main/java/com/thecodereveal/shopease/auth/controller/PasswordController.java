package com.thecodereveal.shopease.auth.controller;

import com.thecodereveal.shopease.auth.dto.ChangePasswordRequest;
import com.thecodereveal.shopease.auth.dto.ForgotPasswordRequest;
import com.thecodereveal.shopease.auth.dto.ResetPasswordRequest;
import com.thecodereveal.shopease.auth.services.PasswordService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@CrossOrigin
@RequestMapping("/api/auth")
public class PasswordController {

    @Autowired
    private PasswordService passwordService;

    // CHANGE PASSWORD
    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(
            @RequestBody ChangePasswordRequest request,
            Principal principal) {

        passwordService.changePassword(request, principal);

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Password changed successfully. "
                                + "Please log in again."
                )
        );
    }

    // FORGOT PASSWORD
    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(
            @RequestBody ForgotPasswordRequest request) {

        passwordService.forgotPassword(request);

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "If an eligible account exists, "
                                + "a password reset link will be sent."
                )
        );
    }

    // RESET PASSWORD
    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
            @RequestBody ResetPasswordRequest request) {

        passwordService.resetPassword(request);

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Password reset successfully. "
                                + "Please log in again."
                )
        );
    }
}