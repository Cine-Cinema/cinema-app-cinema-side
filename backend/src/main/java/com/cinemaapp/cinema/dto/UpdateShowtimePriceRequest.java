package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * {@code PATCH /api/showtimes/{id}/price} මඟින් showtime එකක ticket මිල
 * පමණක් ආරක්ෂිතව යාවත්කාලීන කිරීමට භාවිතා කරන Request DTO එකයි.
 *
 * <p>දැනටමත් bookings ඇති future showtime එකක මිල වෙනස් කළද, පැරණි
 * {@code Reservation.totalAmount} අගයන් වෙනස් නොවේ.
 */
public class UpdateShowtimePriceRequest {

    @NotNull(message = "Ticket price is required")
    @DecimalMin(
            value = "0.00",
            inclusive = false,
            message = "Ticket price must be greater than zero"
    )
    @Digits(
            integer = 8,
            fraction = 2,
            message = "Ticket price must have at most 8 integer digits and 2 decimal places"
    )
    private BigDecimal price;

    public UpdateShowtimePriceRequest() {
    }

    public UpdateShowtimePriceRequest(BigDecimal price) {
        this.price = price;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }
}
