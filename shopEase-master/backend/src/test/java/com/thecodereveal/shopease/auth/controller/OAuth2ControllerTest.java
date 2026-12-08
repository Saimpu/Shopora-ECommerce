package com.thecodereveal.shopease.auth.controller;

import com.thecodereveal.shopease.auth.config.JWTTokenHelper;
import com.thecodereveal.shopease.auth.config.OAuth2FrontendRedirect;
import com.thecodereveal.shopease.auth.dto.UserToken;
import com.thecodereveal.shopease.auth.entities.User;
import com.thecodereveal.shopease.auth.services.OAuth2AuthorizationCodeService;
import com.thecodereveal.shopease.auth.services.OAuth2Service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OAuth2ControllerTest {

    private OAuth2Service oAuth2Service;
    private JWTTokenHelper jwtTokenHelper;
    private OAuth2Controller controller;
    private OAuth2User googlePrincipal;
    private User googleUser;

    @BeforeEach
    void setUp() {
        oAuth2Service = mock(OAuth2Service.class);
        jwtTokenHelper = mock(JWTTokenHelper.class);
        OAuth2AuthorizationCodeService codeService = new OAuth2AuthorizationCodeService();
        OAuth2FrontendRedirect redirect = new OAuth2FrontendRedirect("http://localhost:3000");
        controller = new OAuth2Controller(oAuth2Service, jwtTokenHelper, codeService, redirect);
        googlePrincipal = mock(OAuth2User.class);
        googleUser = User.builder()
                .email("customer@example.test")
                .provider("google")
                .enabled(true)
                .authorities(new ArrayList<>())
                .build();
    }

    @Test
    void redirectsWithOpaqueCodeAndExchangesItOnlyOnceForSameSession() {
        MockHttpSession session = new MockHttpSession();
        MockHttpServletRequest request = requestWith(session);
        when(oAuth2Service.getOrCreateGoogleUser(googlePrincipal)).thenReturn(googleUser);
        when(oAuth2Service.getUser(googleUser.getEmail())).thenReturn(googleUser);
        when(oAuth2Service.supportsGoogleLogin(googleUser)).thenReturn(true);
        when(jwtTokenHelper.generateToken(googleUser)).thenReturn("header.payload.signature");

        var redirect = controller.callbackOAuth2(googlePrincipal, request);
        URI location = redirect.getHeaders().getLocation();

        assertEquals(HttpStatus.FOUND, redirect.getStatusCode());
        assertNotNull(location);
        assertTrue(location.toString().startsWith("http://localhost:3000/oauth2/callback?code="));
        assertFalse(location.toString().contains("header.payload.signature"));

        String code = UriComponentsBuilder.fromUri(location)
                .build()
                .getQueryParams()
                .getFirst("code");
        assertNotNull(code);

        MockHttpServletRequest otherBrowser = requestWith(new MockHttpSession());
        assertEquals(HttpStatus.UNAUTHORIZED,
                controller.exchangeAuthorizationCode(
                        new OAuth2Controller.OAuth2CodeExchangeRequest(code), otherBrowser
                ).getStatusCode());

        var exchange = controller.exchangeAuthorizationCode(
                new OAuth2Controller.OAuth2CodeExchangeRequest(code), request);
        assertEquals(HttpStatus.OK, exchange.getStatusCode());
        assertEquals("header.payload.signature", ((UserToken) exchange.getBody()).getToken());
        assertTrue(session.isInvalid());

        MockHttpServletRequest replay = requestWith(new MockHttpSession());
        assertEquals(HttpStatus.UNAUTHORIZED,
                controller.exchangeAuthorizationCode(
                        new OAuth2Controller.OAuth2CodeExchangeRequest(code), replay
                ).getStatusCode());
    }

    @Test
    void providerMismatchRedirectsWithOnlyASafeErrorCode() {
        when(oAuth2Service.getOrCreateGoogleUser(googlePrincipal)).thenThrow(
                new OAuth2AuthenticationException(new OAuth2Error("account_provider_mismatch")));

        var redirect = controller.callbackOAuth2(
                googlePrincipal,
                requestWith(new MockHttpSession())
        );
        String location = redirect.getHeaders().getLocation().toString();

        assertEquals(HttpStatus.FOUND, redirect.getStatusCode());
        assertTrue(location.endsWith("?error=account_provider_mismatch"));
        assertFalse(location.contains("token"));
        assertNull(redirect.getBody());
    }

    private MockHttpServletRequest requestWith(MockHttpSession session) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        return request;
    }
}
