package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTO for {@code POST /api/auth/forgot-password}.
 */
public record ForgotPasswordRequest(

        @NotBlank(message = "Email is required")

        @Email(message = "Please provide a valid email address")

        @Size(max = 100, message = "Email is too long")

        String email

) {
}
