package com.thecodereveal.shopease.auth.controller;

import com.thecodereveal.shopease.auth.config.JWTTokenHelper;
import com.thecodereveal.shopease.auth.config.OAuth2FrontendRedirect;
import com.thecodereveal.shopease.auth.dto.UserToken;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.auth.services.OAuth2AuthorizationCodeService;
import com.thecodereveal.shopease.auth.services.OAuth2Service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/oauth2")
@CrossOrigin(
        origins = "${app.frontend-url:http://localhost:3000}",
        allowCredentials = "true"
)
public class OAuth2Controller {

    private static final Set<String> FRONTEND_ERROR_CODES = Set.of(
            "access_denied",
            "account_inactive",
            "account_provider_mismatch",
            "email_unverified",
            "google_auth_failed",
            "session_expired"
    );

    private final OAuth2Service oAuth2Service;
    private final JWTTokenHelper jwtTokenHelper;
    private final OAuth2AuthorizationCodeService authorizationCodeService;
    private final OAuth2FrontendRedirect frontendRedirect;

    public OAuth2Controller(
            OAuth2Service oAuth2Service,
            JWTTokenHelper jwtTokenHelper,
            OAuth2AuthorizationCodeService authorizationCodeService,
            OAuth2FrontendRedirect frontendRedirect) {
        this.oAuth2Service = oAuth2Service;
        this.jwtTokenHelper = jwtTokenHelper;
        this.authorizationCodeService = authorizationCodeService;
        this.frontendRedirect = frontendRedirect;
    }

    /**
     * Spring redirects here after Google has authenticated the user. This
     * endpoint only returns an opaque one-time code to the frontend; it never
     * creates or redirects with a JWT.
     */
    @GetMapping("/success")
    public ResponseEntity<Void> callbackOAuth2(
            @AuthenticationPrincipal OAuth2User oAuth2User,
            HttpServletRequest request) {
        if (oAuth2User == null) {
            return redirectError("google_auth_failed");
        }

        try {
            User user = oAuth2Service.getOrCreateGoogleUser(oAuth2User);
            if (!isAccountActive(user)) {
                return redirectError("account_inactive");
            }

            HttpSession session = request.getSession(false);
            if (session == null) {
                return redirectError("session_expired");
            }

            String code = authorizationCodeService.issue(user.getEmail(), session.getId());
            return frontendRedirect.redirectResponse("code", code);
        } catch (OAuth2AuthenticationException exception) {
            return redirectError(safeFrontendErrorCode(exception.getError().getErrorCode()));
        } catch (RuntimeException exception) {
            return redirectError("google_auth_failed");
        }
    }

    /** Exchanges a session-bound one-time authorization code for the app JWT. */
    @PostMapping("/exchange")
    public ResponseEntity<?> exchangeAuthorizationCode(
            @RequestBody(required = false) OAuth2CodeExchangeRequest exchangeRequest,
            HttpServletRequest request) {
        if (exchangeRequest == null || exchangeRequest.code() == null || exchangeRequest.code().isBlank()) {
            return error(HttpStatus.BAD_REQUEST, "authorization_code_invalid",
                    "The Google sign-in code is missing. Please start again.");
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            return error(HttpStatus.UNAUTHORIZED, "session_expired",
                    "Your Google sign-in session expired. Please try again.");
        }

        String email = authorizationCodeService.consume(exchangeRequest.code(), session.getId());
        if (email == null) {
            return error(HttpStatus.UNAUTHORIZED, "authorization_code_invalid",
                    "The Google sign-in code expired or was already used. Please try again.");
        }

        try {
            User user = oAuth2Service.getUser(email);
            if (user == null) {
                return error(HttpStatus.UNAUTHORIZED, "authorization_code_invalid",
                        "The Google account is no longer available. Please sign in again.");
            }
            if (!oAuth2Service.supportsGoogleLogin(user)) {
                return error(HttpStatus.FORBIDDEN, "account_provider_mismatch",
                        "This Google account is not linked to an active ShopEase account. Please sign in again.");
            }
            if (!isAccountActive(user)) {
                return error(HttpStatus.FORBIDDEN, "account_inactive",
                        "This account is not active. Contact ShopEase support.");
            }

            String token = jwtTokenHelper.generateToken(user);
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .header("Pragma", "no-cache")
                    .body(UserToken.builder().token(token).build());
        } finally {
            invalidateSession(session);
        }
    }

    private boolean isAccountActive(User user) {
        return user != null
                && user.isEnabled()
                && user.isAccountNonLocked()
                && user.isAccountNonExpired()
                && user.isCredentialsNonExpired();
    }

    private ResponseEntity<Void> redirectError(String errorCode) {
        return frontendRedirect.redirectResponse("error", safeFrontendErrorCode(errorCode));
    }

    private String safeFrontendErrorCode(String errorCode) {
        return FRONTEND_ERROR_CODES.contains(errorCode) ? errorCode : "google_auth_failed";
    }

    private ResponseEntity<Map<String, String>> error(
            HttpStatus status,
            String code,
            String message) {
        return ResponseEntity.status(status)
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(Map.of("code", code, "message", message));
    }

    private void invalidateSession(HttpSession session) {
        try {
            session.invalidate();
        } catch (IllegalStateException ignored) {
            // The container may already have invalidated an expired session.
        }
    }

    public record OAuth2CodeExchangeRequest(String code) { }
}
