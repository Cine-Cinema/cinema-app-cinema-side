package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Reservation request DTO sent from the Fan backend.
 *
 * <p>The Cinema backend is the official source of truth for prices and seats.
 * If the optional {@code expectedPrice} field is sent and does not match the Cinema database
 * price, the booking is rejected to protect against old prices; if null, it works as before.
 */
public class ReservationRequest {

    @NotBlank
    @Pattern(
            regexp = "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}",
            message = "Reservation ID must be a valid UUID string"
    )
    private String reservationId;

    @NotNull
    @Positive
    private Long showtimeId;

    @NotNull
    @Positive
    private Long customerId;

    @NotBlank
    @Size(max = 100)
    private String customerName;

    @NotEmpty
    private List<@NotNull @Positive Integer> seatNumbers;

    /**
     * Backward-compatible optional field: the ticket price the customer saw in the Fan UI.
     * Cinema never uses this to calculate totalAmount; it only checks if the price changed
     * (stale-price protection).
     */
    @DecimalMin(
            value = "0.00",
            inclusive = false,
            message = "Expected price must be greater than zero"
    )
    @Digits(
            integer = 8,
            fraction = 2,
            message = "Expected price must have at most 8 integer digits and 2 decimal places"
    )
    private BigDecimal expectedPrice;

    public ReservationRequest() {
    }

    public String getReservationId() {
        return reservationId;
    }

    public void setReservationId(String reservationId) {
        this.reservationId = reservationId;
    }

    public Long getShowtimeId() {
        return showtimeId;
    }

    public void setShowtimeId(Long showtimeId) {
        this.showtimeId = showtimeId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public List<Integer> getSeatNumbers() {
        return seatNumbers;
    }

    public void setSeatNumbers(List<Integer> seatNumbers) {
        this.seatNumbers = seatNumbers;
    }

    public BigDecimal getExpectedPrice() {
        return expectedPrice;
    }

    public void setExpectedPrice(BigDecimal expectedPrice) {
        this.expectedPrice = expectedPrice;
    }
}