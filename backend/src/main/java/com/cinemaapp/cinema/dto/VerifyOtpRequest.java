package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

/**
 * Request DTO for Step 2 {@code POST /api/auth/verify-otp}.
 * Validates that the OTP is exactly six digits (preserving leading zeros) and redacts
 * {@link #toString()} so OTP values never appear in logs.
 */
public record VerifyOtpRequest(

        @NotNull(message = "Challenge ID is required")
        UUID challengeId,

        @NotBlank(message = "Verification code is required")

        @Pattern(
                regexp = "[0-9]{6}",
                message = "Verification code must contain six digits"
        )
        String otp

) {

    @Override
    public String toString() {

        return "VerifyOtpRequest[redacted]";
    }
}
