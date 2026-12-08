package com.thecodereveal.shopease.auth.services;

import com.thecodereveal.shopease.auth.entities.Authority;
import com.thecodereveal.shopease.auth.repositories.AuthorityRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AuthorityService {

    @Autowired
    private AuthorityRepository authorityRepository;

    public List<Authority> getUserAuthority() {

        Authority authority =
                authorityRepository.findByRoleCode("USER");

        if (authority == null) {
            throw new IllegalStateException(
                    "USER authority not configured"
            );
        }

        List<Authority> authorities = new ArrayList<>();

        authorities.add(authority);

        return authorities;
    }

    public Authority createAuthority(
            String role, String description) {

        Authority existing =
                authorityRepository.findByRoleCode(role);

        if (existing != null) {
            return existing;
        }

        Authority authority = Authority.builder()
                .roleCode(role)
                .roleDescription(description)
                .build();

        return authorityRepository.save(authority);
    }
}