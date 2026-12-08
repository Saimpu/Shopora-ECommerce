package com.thecodereveal.shopease.auth.services;

import com.thecodereveal.shopease.auth.dto.UserDetailsDto;
import com.thecodereveal.shopease.auth.dto.UpdateProfileRequest;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.auth.repositories.UserDetailRepository;
import com.thecodereveal.shopease.repositories.AddressRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.GrantedAuthority;

import java.security.Principal;
import java.util.Date;

@Service
public class UserService {

    @Autowired
    private UserDetailRepository userDetailRepository;

    @Autowired
    private AddressRepository addressRepository;

    // GET USER PROFILE
    @Transactional(readOnly = true)
    public UserDetailsDto getProfile(Principal principal) {

        User user = getCurrentUser(principal);

        return mapToDto(user);
    }

    // UPDATE USER PROFILE
    @Transactional
    public UserDetailsDto updateProfile(
            UpdateProfileRequest request,
            Principal principal) {

        User user = getCurrentUser(principal);

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Profile details are required"
            );
        }

        validateName(request.getFirstName(), "First name");
        validateName(request.getLastName(), "Last name");

        if (request.getPhoneNumber() == null ||
                !request.getPhoneNumber().trim()
                        .matches("[6-9][0-9]{9}")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid mobile number"
            );
        }

        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setPhoneNumber(request.getPhoneNumber().trim());
        user.setUpdatedOn(new Date());

        User updatedUser = userDetailRepository.save(user);

        return mapToDto(updatedUser);
    }

    // GET CURRENT AUTHENTICATED USER
    private User getCurrentUser(Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        User user = userDetailRepository.findByEmail(
                principal.getName()
        );

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
            );
        }

        return user;
    }

    // CONVERT USER ENTITY TO DTO
    private UserDetailsDto mapToDto(User user) {

        return UserDetailsDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .authorityList(
                        user.getAuthorities()
                                .stream()
                                .map(GrantedAuthority::getAuthority)
                                .toList()
                )
                .addressList(
                        addressRepository.findByUserId(user.getId())
                )
                .build();
    }

    // VALIDATE NAME
    private void validateName(
            String name,
            String fieldName) {

        if (name == null || name.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " is required"
            );
        }

        if (name.trim().length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " is too long"
            );
        }
    }
}