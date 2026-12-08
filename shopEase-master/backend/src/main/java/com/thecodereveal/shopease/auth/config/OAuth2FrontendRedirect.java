package com.thecodereveal.shopease.auth.config;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.Set;

/** Builds redirects only to the configured ShopEase frontend origin. */
@Component
public class OAuth2FrontendRedirect {

    private static final Set<String> ALLOWED_PARAMETERS = Set.of("code", "error");

    private final URI callbackUri;

    public OAuth2FrontendRedirect(
            @Value("${app.frontend-url:http://localhost:3000}") String frontendUrl) {
        URI frontendOrigin = URI.create(frontendUrl.trim());
        String scheme = frontendOrigin.getScheme();
        String host = frontendOrigin.getHost();
        boolean localDevelopmentHost = "localhost".equalsIgnoreCase(host)
                || "127.0.0.1".equals(host)
                || "[::1]".equals(host);

        if (host == null
                || frontendOrigin.getUserInfo() != null
                || frontendOrigin.getQuery() != null
                || frontendOrigin.getFragment() != null
                || !("https".equalsIgnoreCase(scheme)
                    || ("http".equalsIgnoreCase(scheme) && localDevelopmentHost))) {
            throw new IllegalArgumentException(
                    "app.frontend-url must be an HTTPS frontend origin (HTTP is allowed for localhost development)"
            );
        }

        this.callbackUri = UriComponentsBuilder.newInstance()
                .scheme(scheme)
                .host(host)
                .port(frontendOrigin.getPort())
                .path("/oauth2/callback")
                .build()
                .toUri();
    }

    public ResponseEntity<Void> redirectResponse(String parameter, String value) {
        URI location = buildCallbackUri(parameter, value);
        HttpHeaders headers = secureRedirectHeaders();
        headers.setLocation(location);
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    public void sendRedirect(
            HttpServletResponse response,
            String parameter,
            String value) throws IOException {
        response.setStatus(HttpStatus.FOUND.value());
        response.setHeader(HttpHeaders.LOCATION, buildCallbackUri(parameter, value).toASCIIString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store, no-cache, max-age=0");
        response.setHeader(HttpHeaders.PRAGMA, "no-cache");
        response.setHeader("Referrer-Policy", "no-referrer");
    }

    private URI buildCallbackUri(String parameter, String value) {
        if (!ALLOWED_PARAMETERS.contains(parameter)) {
            throw new IllegalArgumentException("Unsupported OAuth callback parameter");
        }

        return UriComponentsBuilder.fromUri(callbackUri)
                .queryParam(parameter, value)
                .build()
                .encode()
                .toUri();
    }

    private HttpHeaders secureRedirectHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setCacheControl(CacheControl.noStore().getHeaderValue());
        headers.set("Pragma", "no-cache");
        headers.set("Referrer-Policy", "no-referrer");
        return headers;
    }
}
