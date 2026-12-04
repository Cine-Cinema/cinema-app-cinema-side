package com.cinemaapp.cinema.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Response DTO returned by Step 1 {@code POST /api/auth/login} when email, password, and
 * email-verification checks pass. Does not contain a JWT; the client must complete Step 2
 * via {@code POST /api/auth/verify-otp}.
 */
public record LoginChallengeResponse(

        String status,

        UUID challengeId,

        Instant expiresAt,

        long expiresInSeconds

) {
}
