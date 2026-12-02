package com.cinemaapp.cinema.enums;

/**
 * Time-based lifecycle status of a showtime.
 *
 * <p>This is different from {@code active} (the manager's flag that allows or blocks bookings):
 * <ul>
 *   <li>{@link #UPCOMING} — Showtime has not started yet ({@code currentTime < showStart}).</li>
 *   <li>{@link #IN_PROGRESS} — Movie is playing right now ({@code showStart <= currentTime < showEnd}).</li>
 *   <li>{@link #COMPLETED} — Movie has finished ({@code currentTime >= showEnd}).</li>
 * </ul>
 *
 * <p>Calculates {@code showEnd} as {@code showStart + durationMinutes}, so shows that cross
 * midnight are handled properly.
 */
public enum ShowtimeLifecycleStatus {
    UPCOMING,
    IN_PROGRESS,
    COMPLETED
}
