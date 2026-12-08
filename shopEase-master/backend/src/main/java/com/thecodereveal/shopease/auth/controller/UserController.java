package com.thecodereveal.shopease.auth.controller;

import com.thecodereveal.shopease.auth.dto.UserDetailsDto;
import com.thecodereveal.shopease.auth.dto.UpdateProfileRequest;
import com.thecodereveal.shopease.auth.services.UserService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/user")
@CrossOrigin
public class UserController {

    @Autowired
    private UserService userService;

    // GET USER PROFILE
    @GetMapping("/profile")
    public ResponseEntity<UserDetailsDto> getProfile(
            Principal principal) {

        return ResponseEntity.ok(
                userService.getProfile(principal)
        );
    }

    // UPDATE USER PROFILE
    @PutMapping("/profile")
    public ResponseEntity<UserDetailsDto> updateProfile(
            @RequestBody UpdateProfileRequest request,
            Principal principal) {

        return ResponseEntity.ok(
                userService.updateProfile(request, principal)
        );
    }
}