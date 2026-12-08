package com.thecodereveal.shopease.services;

import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.dto.AddressRequest;
import com.thecodereveal.shopease.entities.Address;
import com.thecodereveal.shopease.repositories.AddressRepository;
import com.thecodereveal.shopease.repositories.OrderRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@Service
public class AddressService {

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private AddressRepository addressRepository;

    @Autowired
    private OrderRepository orderRepository;

    // CREATE ADDRESS
    @Transactional
    public Address createAddress(
            AddressRequest request,
            Principal principal) {

        User user = getCurrentUser(principal);

        validateAddress(request);

        Address address = Address.builder()
                .user(user)
                .build();

        mapAddress(request, address);

        return addressRepository.save(address);
    }

    // GET ALL USER ADDRESSES
    @Transactional(readOnly = true)
    public List<Address> getAddresses(Principal principal) {

        User user = getCurrentUser(principal);

        return addressRepository.findByUserId(
                user.getId()
        );
    }

    // GET SINGLE ADDRESS
    @Transactional(readOnly = true)
    public Address getAddressById(
            UUID id,
            Principal principal) {

        return getOwnedAddress(id, principal);
    }

    // UPDATE ADDRESS
    @Transactional
    public Address updateAddress(
            UUID id,
            AddressRequest request,
            Principal principal) {

        Address address = getOwnedAddress(id, principal);

        validateAddress(request);

        // Protect existing order delivery addresses
        if (orderRepository.existsByAddressId(id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Address is linked to an order. "
                            + "Please create a new address."
            );
        }

        mapAddress(request, address);

        return addressRepository.save(address);
    }

    // DELETE ADDRESS
    @Transactional
    public void deleteAddress(
            UUID id,
            Principal principal) {

        Address address = getOwnedAddress(id, principal);

        // Prevent deletion of addresses used in orders
        if (orderRepository.existsByAddressId(id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Address is linked to an existing order"
            );
        }

        addressRepository.delete(address);
    }

    // VALIDATE ADDRESS OWNERSHIP
    private Address getOwnedAddress(
            UUID id,
            Principal principal) {

        User user = getCurrentUser(principal);

        return addressRepository
                .findByIdAndUserId(id, user.getId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Address not found"
                        ));
    }

    // GET AUTHENTICATED USER
    private User getCurrentUser(Principal principal) {

        if (principal == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        return (User) userDetailsService
                .loadUserByUsername(principal.getName());
    }

    // MAP REQUEST TO ENTITY
    private void mapAddress(
            AddressRequest request,
            Address address) {

        address.setName(request.getName().trim());
        address.setStreet(request.getStreet().trim());
        address.setCity(request.getCity().trim());
        address.setState(request.getState().trim());
        address.setZipCode(request.getZipCode().trim());
        address.setPhoneNumber(
                request.getPhoneNumber().trim()
        );
    }

    // VALIDATE ADDRESS FIELDS
    private void validateAddress(AddressRequest request) {

        if (request == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Address is required"
            );
        }

        validateField(request.getName(), "Name");
        validateField(request.getStreet(), "Street");
        validateField(request.getCity(), "City");
        validateField(request.getState(), "State");
        validateField(request.getZipCode(), "Zip code");
        validateField(
                request.getPhoneNumber(),
                "Phone number"
        );

        // Indian PIN code validation
        if (!request.getZipCode().trim()
                .matches("[1-9][0-9]{5}")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid PIN code"
            );
        }

        // Indian mobile number validation
        if (!request.getPhoneNumber().trim()
                .matches("[6-9][0-9]{9}")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid mobile number"
            );
        }
    }

    private void validateField(
            String value,
            String fieldName) {

        if (value == null || value.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " is required"
            );
        }

        if (value.trim().length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " is too long"
            );
        }
    }
}