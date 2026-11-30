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
 * Fan backend එකෙන් ලැබෙන reservation request DTO එකයි.
 *
 * <p>Cinema backend එක මිල හා ආසන වලංගුතාවයේ අවසන් තීරකයා (authoritative source) වේ.
 * Optional {@code expectedPrice} field එක ලබා දුන් විට පමණක්, customer දුටු මිල හා
 * Cinema database මිල නොගැළපේ නම් stale-price booking ප්‍රතික්ෂේප කරයි; null නම්
 * පවතින කොන්ත්‍රාත්තුව ලෙසම ක්‍රියා කරයි.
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
     * Backward-compatible optional field: Fan UI හි customer දුටු ඒකක ticket මිල.
     * Cinema විසින් totalAmount ගණනය කිරීමට කිසිවිටෙකත් මෙය භාවිත නොකරයි; මිල වෙනස් වී ඇත්දැයි
     * තහවුරු කිරීමට (stale-price protection) පමණක් යොදාගනී.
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