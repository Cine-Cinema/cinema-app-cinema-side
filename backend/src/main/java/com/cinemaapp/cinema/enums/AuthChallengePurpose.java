package com.cinemaapp.cinema.enums;

import java.time.Duration;

/**
 * Supported authentication challenge purposes and their server-enforced lifetimes.
 */
public enum AuthChallengePurpose {

    /** Email verification link sent on registration or resend-verification (valid 30 minutes). */
    VERIFY_EMAIL(Duration.ofMinutes(30)),

    /** Password recovery link sent via background worker (valid 15 minutes). */
    RESET_PASSWORD(Duration.ofMinutes(15)),

    /** Six-digit Step 2 login verification code (valid 5 minutes). */
    LOGIN_OTP(Duration.ofMinutes(5));

    private final Duration validity;

    AuthChallengePurpose(Duration validity) {
        this.validity = validity;
    }

    /** Returns how long a challenge of this purpose remains valid after issuance. */
    public Duration getValidity() {
        return validity;
    }
}
