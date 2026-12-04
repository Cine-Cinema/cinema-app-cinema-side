package com.cinemaapp.cinema.enums;

import java.time.Duration;

public enum AuthChallengePurpose {

    VERIFY_EMAIL(Duration.ofMinutes(30)),

    RESET_PASSWORD(Duration.ofMinutes(15)),

    LOGIN_OTP(Duration.ofMinutes(5));

    private final Duration validity;

    AuthChallengePurpose(Duration validity) {
        this.validity = validity;
    }

    public Duration getValidity() {
        return validity;
    }
}