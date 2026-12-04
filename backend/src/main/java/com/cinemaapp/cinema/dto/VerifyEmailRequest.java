package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

/**
 * Request DTO for {@code POST /api/auth/verify-email}.
 * Redacts {@link #toString()} so single-use verification tokens are never logged.
 */
public record VerifyEmailRequest(

        @NotNull(message = "Challenge ID is required")
        UUID challengeId,

        @NotBlank(message = "Verification token is required")
        @Pattern(
                regexp = "[A-Za-z0-9_-]{43}",
                message = "Invalid verification token"
        )
        String token

) {

    @Override
    public String toString() {
        return "VerifyEmailRequest[redacted]";
    }
}
