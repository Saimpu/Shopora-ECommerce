package com.thecodereveal.shopease.auth.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class OAuth2AuthenticationFailureHandler implements AuthenticationFailureHandler {

    private final OAuth2FrontendRedirect frontendRedirect;

    public OAuth2AuthenticationFailureHandler(OAuth2FrontendRedirect frontendRedirect) {
        this.frontendRedirect = frontendRedirect;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) throws IOException, ServletException {
        String errorCode = "google_auth_failed";

        if (exception instanceof OAuth2AuthenticationException oauthException) {
            String providerError = oauthException.getError().getErrorCode();
            if ("access_denied".equals(providerError)) {
                errorCode = "access_denied";
            } else if ("authorization_request_not_found".equals(providerError)
                    || "invalid_state_parameter".equals(providerError)) {
                errorCode = "session_expired";
            }
        }

        frontendRedirect.sendRedirect(response, "error", errorCode);
    }
}
