package com.thecodereveal.shopease.auth.services;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Issues short-lived OAuth handoff codes. Only a SHA-256 digest is kept in
 * memory, and redemption is bound to the browser's authenticated HTTP session.
 */
@Service
public class OAuth2AuthorizationCodeService {

    static final Duration CODE_LIFETIME = Duration.ofSeconds(60);
    private static final int CODE_BYTES = 32;
    private static final int MAX_PENDING_CODES = 10_000;

    private final Clock clock;
    private final SecureRandom secureRandom;
    private final Duration codeLifetime;
    private final ConcurrentMap<String, CodeEntry> codes = new ConcurrentHashMap<>();

    public OAuth2AuthorizationCodeService() {
        this(Clock.systemUTC(), new SecureRandom(), CODE_LIFETIME);
    }

    OAuth2AuthorizationCodeService(Clock clock, SecureRandom secureRandom, Duration codeLifetime) {
        this.clock = clock;
        this.secureRandom = secureRandom;
        this.codeLifetime = codeLifetime;
    }

    public String issue(String email, String sessionId) {
        if (email == null || email.isBlank() || sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("An account and browser session are required");
        }

        Instant now = clock.instant();
        codes.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        if (codes.size() >= MAX_PENDING_CODES) {
            throw new IllegalStateException("Too many pending OAuth handoffs");
        }

        byte[] randomCode = new byte[CODE_BYTES];
        secureRandom.nextBytes(randomCode);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(randomCode);
        codes.put(digest(code), new CodeEntry(email, sessionId, now.plus(codeLifetime)));
        return code;
    }

    /** Returns the account email once, or {@code null} for an invalid handoff. */
    public String consume(String code, String sessionId) {
        if (code == null || code.isBlank() || sessionId == null || sessionId.isBlank()) {
            return null;
        }

        String key = digest(code);
        CodeEntry entry = codes.get(key);
        if (entry == null) {
            return null;
        }

        if (!entry.expiresAt().isAfter(clock.instant())) {
            codes.remove(key, entry);
            return null;
        }

        if (!constantTimeEquals(entry.sessionId(), sessionId)) {
            return null;
        }

        return codes.remove(key, entry) ? entry.email() : null;
    }

    private String digest(String code) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(code.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(
                left.getBytes(StandardCharsets.UTF_8),
                right.getBytes(StandardCharsets.UTF_8)
        );
    }

    private record CodeEntry(String email, String sessionId, Instant expiresAt) { }
}
