package com.cinemaapp.cinema.enums;

/**
 * Status of a reservation managed by the Cinema backend.
 *
 * <ul>
 *   <li>{@link #CONFIRMED} — Requested seats are booked (not paid yet).</li>
 *   <li>{@link #REJECTED}  — Booking request was rejected (no seats booked).</li>
 *   <li>{@link #PAID}      — Manager confirmed that the customer has paid.</li>
 *   <li>{@link #CANCELLED} — Unpaid CONFIRMED booking was cancelled and seats were freed.</li>
 * </ul>
 *
 * <p>The Fan backend may use {@code PENDING} in its local DB while waiting for the Kafka reply.
 */
public enum ReservationStatus {

    CONFIRMED,
    REJECTED,
    PAID,
    CANCELLED
}