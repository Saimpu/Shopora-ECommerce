package com.thecodereveal.shopease.auth.entities;

/**
 * Provider values stored on a user account. A linked account supports both
 * password and Google authentication without changing the user's identity.
 */
public final class AuthProvider {

    public static final String MANUAL = "manual";
    public static final String GOOGLE = "google";
    public static final String MANUAL_AND_GOOGLE = "manual,google";

    private AuthProvider() { }

    public static boolean supportsManualLogin(String provider) {
        return MANUAL.equals(provider) || MANUAL_AND_GOOGLE.equals(provider);
    }

    public static boolean supportsGoogleLogin(String provider) {
        return GOOGLE.equals(provider) || MANUAL_AND_GOOGLE.equals(provider);
    }
}
