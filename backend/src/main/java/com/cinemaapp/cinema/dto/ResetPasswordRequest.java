package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ResetPasswordRequest(

        @NotNull(message = "Challenge ID is required")
        UUID challengeId,

        @NotBlank(message = "Reset token is required")
        @Pattern(
                regexp = "[A-Za-z0-9_-]{43}",
                message = "Invalid reset token"
        )
        String token,

        @NotBlank(message = "New password is required")
        @Size(
                min = 8,
                max = 72,
                message = "Password must contain between 8 and 72 characters"
        )
        String newPassword

) {

    @Override
    public String toString() {

        return "ResetPasswordRequest[redacted]";
    }
}