package com.cinemaapp.cinema.exception;

/**
 * Custom unchecked exception thrown when a requested item ({@code Movie}, {@code MovieImage},
 * {@code Showtime}, {@code Reservation}) is not found in the database.
 * {@link GlobalExceptionHandler} turns this into an HTTP 404 Not Found response.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Creates a new not-found exception with a descriptive message for the API error payload.
     *
     * @param message explanation of which resource and ID could not be found
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}