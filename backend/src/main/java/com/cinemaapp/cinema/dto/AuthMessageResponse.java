package com.cinemaapp.cinema.dto;

/**
 * Generic message response returned by verification, resend, recovery, reset, and logout endpoints.
 */
public record AuthMessageResponse(
        String message
) {
}
