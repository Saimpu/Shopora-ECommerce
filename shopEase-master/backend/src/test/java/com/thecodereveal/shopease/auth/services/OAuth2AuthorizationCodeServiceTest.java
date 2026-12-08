package com.thecodereveal.shopease.auth.services;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OAuth2AuthorizationCodeServiceTest {

    @Test
    void codeIsSessionBoundSingleUseAndNotJwtShaped() {
        OAuth2AuthorizationCodeService service = new OAuth2AuthorizationCodeService(
                Clock.systemUTC(), new SecureRandom(), Duration.ofSeconds(60));

        String code = service.issue("customer@example.test", "browser-session-a");

        assertEquals(43, code.length());
        assertFalse(code.contains("."));
        assertTrue(code.matches("[A-Za-z0-9_-]{43}"));
        assertNull(service.consume(code, "browser-session-b"));
        assertEquals("customer@example.test", service.consume(code, "browser-session-a"));
        assertNull(service.consume(code, "browser-session-a"));
    }

    @Test
    void expiredCodeCannotBeConsumed() {
        AdjustableClock clock = new AdjustableClock(Instant.parse("2026-12-06T00:00:00Z"));
        OAuth2AuthorizationCodeService service = new OAuth2AuthorizationCodeService(
                clock, new SecureRandom(), Duration.ofSeconds(60));
        String code = service.issue("customer@example.test", "browser-session");

        clock.advance(Duration.ofSeconds(61));

        assertNull(service.consume(code, "browser-session"));
    }

    private static final class AdjustableClock extends Clock {
        private Instant instant;

        private AdjustableClock(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }
    }
}
