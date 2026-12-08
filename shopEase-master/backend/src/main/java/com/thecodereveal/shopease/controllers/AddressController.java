package com.thecodereveal.shopease.controllers;

import com.thecodereveal.shopease.dto.AddressRequest;
import com.thecodereveal.shopease.entities.Address;
import com.thecodereveal.shopease.services.AddressService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/address")
@CrossOrigin
public class AddressController {

    @Autowired
    private AddressService addressService;

    // CREATE ADDRESS
    @PostMapping
    public ResponseEntity<Address> createAddress(
            @RequestBody AddressRequest addressRequest,
            Principal principal) {

        Address address = addressService.createAddress(
                addressRequest, principal
        );

        return new ResponseEntity<>(
                address, HttpStatus.CREATED
        );
    }

    // GET ALL ADDRESSES
    @GetMapping
    public ResponseEntity<List<Address>> getAddresses(
            Principal principal) {

        return ResponseEntity.ok(
                addressService.getAddresses(principal)
        );
    }

    // GET ADDRESS BY ID
    @GetMapping("/{id}")
    public ResponseEntity<Address> getAddressById(
            @PathVariable UUID id,
            Principal principal) {

        return ResponseEntity.ok(
                addressService.getAddressById(id, principal)
        );
    }

    // UPDATE ADDRESS
    @PutMapping("/{id}")
    public ResponseEntity<Address> updateAddress(
            @PathVariable UUID id,
            @RequestBody AddressRequest addressRequest,
            Principal principal) {

        return ResponseEntity.ok(
                addressService.updateAddress(
                        id, addressRequest, principal
                )
        );
    }

    // DELETE ADDRESS
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAddress(
            @PathVariable UUID id,
            Principal principal) {

        addressService.deleteAddress(id, principal);

        return ResponseEntity.noContent().build();
    }
}