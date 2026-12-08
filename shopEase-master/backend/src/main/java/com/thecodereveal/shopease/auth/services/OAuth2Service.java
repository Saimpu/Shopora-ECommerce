package com.thecodereveal.shopease.auth.services;

import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.auth.entities.AuthProvider;
import com.thecodereveal.shopease.auth.repositories.UserDetailRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class OAuth2Service {

    @Autowired
    private UserDetailRepository userDetailRepository;

    @Autowired
    private AuthorityService authorityService;

    @Autowired
    private OAuth2AccountLinkService accountLinkService;

    public User getUser(String userName) {
        if (userName == null || userName.isBlank()) {
            return null;
        }
        return userDetailRepository.findByEmailIgnoreCase(normalizeEmail(userName));
    }

    /**
     * Resolves a verified Google identity. It links an enabled, previously
     * email-verified manual account only when the verified Google email matches
     * that account, otherwise it creates a new customer account.
     */
    public User getOrCreateGoogleUser(OAuth2User oAuth2User) {
        if (oAuth2User == null) {
            throw oauthError("google_auth_failed", "Google authentication failed");
        }

        String email = oAuth2User.getAttribute("email");
        Boolean emailVerified = oAuth2User.getAttribute("email_verified");
        if (email == null || email.isBlank() || !Boolean.TRUE.equals(emailVerified)) {
            throw oauthError("email_unverified", "Google email is not verified");
        }

        User existing = accountLinkService.resolveOrLinkVerifiedGoogleAccount(oAuth2User);
        if (existing != null) {
            return existing;
        }

        try {
            return createUser(oAuth2User, "google");
        } catch (DataIntegrityViolationException | IllegalStateException exception) {
            User concurrentlyCreated = accountLinkService
                    .resolveOrLinkVerifiedGoogleAccount(oAuth2User);
            if (concurrentlyCreated != null) {
                return concurrentlyCreated;
            }
            throw oauthError("google_auth_failed", "Google authentication failed");
        }
    }

    public boolean supportsGoogleLogin(User user) {
        return user != null && AuthProvider.supportsGoogleLogin(user.getProvider());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private OAuth2AuthenticationException oauthError(String code, String message) {
        return new OAuth2AuthenticationException(new OAuth2Error(code), message);
    }

    @Transactional
    public User createUser(
            OAuth2User oAuth2User, String provider) {

        String firstName =
                oAuth2User.getAttribute("given_name");

        String lastName =
                oAuth2User.getAttribute("family_name");

        String rawEmail = oAuth2User.getAttribute("email");

        Boolean emailVerified =
                oAuth2User.getAttribute("email_verified");

        if (rawEmail == null || rawEmail.isBlank()
                || !Boolean.TRUE.equals(emailVerified)) {

            throw new IllegalArgumentException(
                    "Google email is not verified"
            );
        }

        if (!AuthProvider.GOOGLE.equals(provider)) {
            throw new IllegalArgumentException(
                    "Unsupported authentication provider"
            );
        }

        String email = normalizeEmail(rawEmail);

        User existingUser =
                userDetailRepository.findByEmailIgnoreCase(email);

        if (existingUser != null) {
            throw new IllegalStateException(
                    "Account already exists"
            );
        }

        User user = User.builder()
                .firstName(firstName)
                .lastName(lastName)
                .email(email)
                .provider(AuthProvider.GOOGLE)
                .enabled(true)
                .authorities(
                        authorityService.getUserAuthority()
                )
                .build();

        return userDetailRepository.save(user);
    }
}
