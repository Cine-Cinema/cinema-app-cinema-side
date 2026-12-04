package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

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