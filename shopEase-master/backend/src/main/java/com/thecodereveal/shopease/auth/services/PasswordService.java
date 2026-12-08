package com.thecodereveal.shopease.auth.services;

import com.thecodereveal.shopease.auth.dto.ChangePasswordRequest;
import com.thecodereveal.shopease.auth.dto.ForgotPasswordRequest;
import com.thecodereveal.shopease.auth.dto.ResetPasswordRequest;
import com.thecodereveal.shopease.auth.entities.AuthProvider;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.auth.entities.PasswordResetToken;
import com.thecodereveal.shopease.auth.repositories.UserDetailRepository;
import com.thecodereveal.shopease.auth.repositories.PasswordResetTokenRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.security.SecureRandom;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Date;

@Service
public class PasswordService {

    @Autowired
    private UserDetailRepository userDetailRepository;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    @Value("${app.password-reset.expiration-minutes}")
    private long expirationMinutes;

    @Value("${app.password-reset.frontend-url}")
    private String frontendUrl;

    private final SecureRandom secureRandom =
            new SecureRandom();

    // CHANGE PASSWORD
    @Transactional
    public void changePassword(
            ChangePasswordRequest request,
            Principal principal) {

        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        User user = userDetailRepository
                .findByEmailForUpdate(principal.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        ));

        if (!isEligibleAccount(user)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Password change is not available for this account"
            );
        }

        if (request == null ||
                request.getCurrentPassword() == null ||
                request.getCurrentPassword().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is required"
            );
        }

        if (!passwordEncoder.matches(
                request.getCurrentPassword(),
                user.getPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is incorrect"
            );
        }

        validateNewPassword(
                request.getNewPassword(),
                request.getConfirmPassword()
        );

        updatePassword(user, request.getNewPassword());

        tokenRepository.deleteByUserId(user.getId());
    }

    // FORGOT PASSWORD
    @Transactional
    public void forgotPassword(
            ForgotPasswordRequest request) {

        if (request == null ||
                request.getEmail() == null ||
                request.getEmail().isBlank() ||
                request.getEmail().length() > 254) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valid email is required"
            );
        }

        String email = request.getEmail().trim();

        User user = userDetailRepository
                .findByEmailForUpdate(email)
                .orElse(null);

        // Do not reveal whether an account exists
        if (!isEligibleAccount(user)) {
            return;
        }

        String rawToken = generateSecureToken();

        String tokenHash = hashToken(rawToken);

        Instant now = Instant.now();

        // Reuse existing token record if available
        PasswordResetToken resetToken =
                tokenRepository.findByUserId(user.getId())
                        .orElseGet(PasswordResetToken::new);

        resetToken.setUser(user);
        resetToken.setTokenHash(tokenHash);
        resetToken.setCreatedAt(now);

        resetToken.setExpiresAt(
                now.plus(
                        expirationMinutes,
                        ChronoUnit.MINUTES
                )
        );

        tokenRepository.saveAndFlush(resetToken);

        String resetLink = UriComponentsBuilder
                .fromUriString(frontendUrl)
                .queryParam("token", rawToken)
                .build()
                .toUriString();

        emailService.sendPasswordResetMail(
                user,
                resetLink
        );
    }

    // RESET PASSWORD
    @Transactional
    public void resetPassword(
            ResetPasswordRequest request) {

        if (request == null ||
                request.getToken() == null ||
                !request.getToken().matches(
                        "[A-Za-z0-9_-]{43}")) {

            throw invalidToken();
        }

        validateNewPassword(
                request.getNewPassword(),
                request.getConfirmPassword()
        );

        String tokenHash = hashToken(
                request.getToken()
        );

        // Find account associated with token
        PasswordResetToken initialToken =
                tokenRepository.findByTokenHash(tokenHash)
                        .orElseThrow(this::invalidToken);

        String email = initialToken.getUser().getEmail();

        // Lock user to prevent concurrent password changes
        User user = userDetailRepository
                .findByEmailForUpdate(email)
                .orElseThrow(this::invalidToken);

        // Reload token after acquiring user lock
        PasswordResetToken resetToken =
                tokenRepository.findByTokenHash(tokenHash)
                        .orElseThrow(this::invalidToken);

        if (!resetToken.getUser().getId().equals(user.getId())
                || !resetToken.getExpiresAt()
                .isAfter(Instant.now())
                || !isEligibleAccount(user)) {

            throw invalidToken();
        }

        updatePassword(user, request.getNewPassword());

        // Single-use token
        tokenRepository.delete(resetToken);
    }

    // UPDATE PASSWORD AND INVALIDATE JWT
    private void updatePassword(
            User user,
            String newPassword) {

        if (passwordEncoder.matches(
                newPassword,
                user.getPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must be different "
                            + "from current password"
            );
        }

        user.setPassword(
                passwordEncoder.encode(newPassword)
        );

        user.setUpdatedOn(new Date());

        user.setTokenVersion(
                user.getTokenVersion() + 1
        );

        userDetailRepository.save(user);
    }

    // CHECK ACCOUNT PROVIDER
    private boolean isEligibleAccount(User user) {

        return user != null
                && user.isEnabled()
                && AuthProvider.supportsManualLogin(user.getProvider())
                && user.getPassword() != null
                && !user.getPassword().isBlank();
    }

    // GENERATE SECURE RANDOM TOKEN
    private String generateSecureToken() {

        byte[] bytes = new byte[32];

        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    // HASH TOKEN USING SHA-256
    private String hashToken(String token) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "Token hashing failed", e
            );
        }
    }

    // PASSWORD VALIDATION
    private void validateNewPassword(
            String newPassword,
            String confirmPassword) {

        if (newPassword == null ||
                newPassword.isBlank() ||
                newPassword.length() < 15) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must contain at least 15 characters"
            );
        }

        if (newPassword.getBytes(
                StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 UTF-8 bytes"
            );
        }

        if (!newPassword.equals(confirmPassword)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Passwords do not match"
            );
        }
    }

    private ResponseStatusException invalidToken() {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid or expired password reset token"
        );
    }
}
