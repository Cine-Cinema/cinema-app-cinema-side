package com.cinemaapp.cinema.exception;

/**
 * ඉල්ලූ domain දත්තය ({@code Movie}, {@code MovieImage}, {@code Showtime}, {@code Reservation})
 * database හි නොමැති විට විසි කරන custom unchecked exception එකයි.
 * {@link GlobalExceptionHandler} මඟින් මෙය HTTP 404 Not Found බවට හරවයි.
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