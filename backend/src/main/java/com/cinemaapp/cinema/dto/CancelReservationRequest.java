package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Request DTO that holds an optional cancellation reason (and customerId when needed)
 * for Manager REST, Dev customer tests, or Kafka CANCEL requests.
 */
public class CancelReservationRequest {

    @Positive(message = "Customer ID must be positive")
    private Long customerId;

    @Size(max = 200, message = "Cancellation reason cannot exceed 200 characters")
    private String reason;

    public CancelReservationRequest() {
    }

    public CancelReservationRequest(Long customerId, String reason) {
        this.customerId = customerId;
        this.reason = reason;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
