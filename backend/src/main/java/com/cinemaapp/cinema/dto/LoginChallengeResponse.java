package com.cinemaapp.cinema.dto;

import java.time.Instant;
import java.util.UUID;

public record LoginChallengeResponse(

        String status,

        UUID challengeId,

        Instant expiresAt,

        long expiresInSeconds

) {
}