package com.thecodereveal.shopease.auth.services;

import com.thecodereveal.shopease.auth.entities.AuthProvider;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.auth.repositories.UserDetailRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Links an already verified manual account to Google while preserving its
 * original user record. The Google provider's verified email is matched to
 * the existing, enabled email/password account under a row lock.
 */
@Service
public class OAuth2AccountLinkService {

    private final UserDetailRepository userDetailRepository;

    public OAuth2AccountLinkService(UserDetailRepository userDetailRepository) {
        this.userDetailRepository = userDetailRepository;
    }

    /**
     * Returns an existing Google account, links an eligible manual account,
     * or returns null when no account exists yet.
     */
    @Transactional
    public User resolveOrLinkVerifiedGoogleAccount(OAuth2User googleUser) {
        if (googleUser == null) {
            throw oauthError("google_auth_failed", "Google authentication failed");
        }

        String rawEmail = googleUser.getAttribute("email");
        Boolean emailVerified = googleUser.getAttribute("email_verified");
        if (rawEmail == null || rawEmail.isBlank() || !Boolean.TRUE.equals(emailVerified)) {
            throw oauthError("email_unverified", "Google email is not verified");
        }

        String verifiedEmail = normalizeEmail(rawEmail);
        User existing = userDetailRepository.findByEmailIgnoreCaseForUpdate(verifiedEmail)
                .orElse(null);
        if (existing == null) {
            return null;
        }

        if (!verifiedEmail.equals(normalizeEmail(existing.getEmail()))) {
            throw providerMismatch();
        }

        if (AuthProvider.supportsGoogleLogin(existing.getProvider())) {
            return existing;
        }

        if (!AuthProvider.MANUAL.equals(existing.getProvider())) {
            throw providerMismatch();
        }

        // The manual account must already have completed its own email
        // verification. The verified Google email must identify that same
        // mailbox, and an existing password credential must remain present.
        if (!isAccountActive(existing)) {
            throw oauthError("account_inactive", "This account is not active");
        }
        if (existing.getPassword() == null || existing.getPassword().isBlank()) {
            throw providerMismatch();
        }

        // Change only the provider marker. User ID, password, roles, addresses,
        // orders (which reference this ID), and profile fields are preserved.
        existing.setProvider(AuthProvider.MANUAL_AND_GOOGLE);
        return userDetailRepository.save(existing);
    }

    private boolean isAccountActive(User user) {
        return user.isEnabled()
                && user.isAccountNonLocked()
                && user.isAccountNonExpired()
                && user.isCredentialsNonExpired();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private OAuth2AuthenticationException providerMismatch() {
        return oauthError(
                "account_provider_mismatch",
                "This account cannot be linked to the selected Google account"
        );
    }

    private OAuth2AuthenticationException oauthError(String code, String message) {
        return new OAuth2AuthenticationException(new OAuth2Error(code), message);
    }
}
