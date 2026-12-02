package com.cinemaapp.cinema.dto;

import com.cinemaapp.cinema.enums.ShowtimeLifecycleStatus;

import java.util.List;

/**
 * Response DTO returned by {@code GET /api/showtimes/{id}/seats} with seat capacity,
 * row layout, booked seats, free seats, and booking/lifecycle status.
 */
public class ShowtimeSeatAvailabilityResponse {

    private final Long showtimeId;
    private final Integer totalSeats;
    private final Integer seatsPerRow;
    private final List<Integer> reservedSeats;
    private final Integer availableSeats;
    private final boolean active;
    private final ShowtimeLifecycleStatus lifecycleStatus;
    private final boolean bookable;

    /** Backward-compatible constructor. */
    public ShowtimeSeatAvailabilityResponse(
            Long showtimeId,
            Integer totalSeats,
            Integer seatsPerRow,
            List<Integer> reservedSeats,
            Integer availableSeats,
            boolean active
    ) {
        this(
                showtimeId,
                totalSeats,
                seatsPerRow,
                reservedSeats,
                availableSeats,
                active,
                ShowtimeLifecycleStatus.UPCOMING,
                active
        );
    }

    public ShowtimeSeatAvailabilityResponse(
            Long showtimeId,
            Integer totalSeats,
            Integer seatsPerRow,
            List<Integer> reservedSeats,
            Integer availableSeats,
            boolean active,
            ShowtimeLifecycleStatus lifecycleStatus,
            boolean bookable
    ) {
        this.showtimeId = showtimeId;
        this.totalSeats = totalSeats;
        this.seatsPerRow = seatsPerRow;
        // Make a read-only copy so callers cannot change this list
        this.reservedSeats = List.copyOf(reservedSeats);
        this.availableSeats = availableSeats;
        this.active = active;
        this.lifecycleStatus = lifecycleStatus;
        this.bookable = bookable;
    }

    public Long getShowtimeId() {
        return showtimeId;
    }

    public Integer getTotalSeats() {
        return totalSeats;
    }

    public Integer getSeatsPerRow() {
        return seatsPerRow;
    }

    public List<Integer> getReservedSeats() {
        return reservedSeats;
    }

    public Integer getAvailableSeats() {
        return availableSeats;
    }

    public boolean isActive() {
        return active;
    }

    public ShowtimeLifecycleStatus getLifecycleStatus() {
        return lifecycleStatus;
    }

    public boolean isBookable() {
        return bookable;
    }
}