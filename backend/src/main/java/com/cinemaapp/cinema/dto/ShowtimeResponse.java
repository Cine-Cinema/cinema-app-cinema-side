package com.cinemaapp.cinema.dto;

import com.cinemaapp.cinema.enums.ShowtimeLifecycleStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * ShowtimeController මඟින් REST API client (React Manager UI) වෙත ආපසු යවන Showtime DTO එකයි.
 *
 * <p>{@link com.cinemaapp.cinema.entity.Showtime} entity හි දත්ත, චිත්‍රපටයේ නම,
 * ගණනය කළ {@code endDate}/{@code endTime}, කාලානුරූපී {@code lifecycleStatus}
 * ({@code UPCOMING}, {@code IN_PROGRESS}, {@code COMPLETED}), සහ සැබෑවටම ප්‍රවේශපත්‍ර
 * වෙන්කළ හැකිද යන්න දැක්වෙන {@code bookable} අගය මෙහි අඩංගු වේ.
 */
public class ShowtimeResponse {

    private final Long id;
    private final Long movieId;
    private final String movieTitle;

    private final LocalDate showDate;
    private final LocalTime showTime;

    private final LocalDate endDate;
    private final LocalTime endTime;

    private final BigDecimal price;

    private final Integer totalSeats;
    private final Integer seatsPerRow;

    private final boolean active;
    private final ShowtimeLifecycleStatus lifecycleStatus;
    private final boolean bookable;

    /**
     * Backward-compatible constructor (lifecycleStatus සහ bookable පසුව compute නොකරන legacy callers සඳහා).
     */
    public ShowtimeResponse(
            Long id,
            Long movieId,
            String movieTitle,
            LocalDate showDate,
            LocalTime showTime,
            LocalDate endDate,
            LocalTime endTime,
            BigDecimal price,
            Integer totalSeats,
            Integer seatsPerRow,
            boolean active
    ) {
        this(
                id,
                movieId,
                movieTitle,
                showDate,
                showTime,
                endDate,
                endTime,
                price,
                totalSeats,
                seatsPerRow,
                active,
                ShowtimeLifecycleStatus.UPCOMING,
                active
        );
    }

    public ShowtimeResponse(
            Long id,
            Long movieId,
            String movieTitle,
            LocalDate showDate,
            LocalTime showTime,
            LocalDate endDate,
            LocalTime endTime,
            BigDecimal price,
            Integer totalSeats,
            Integer seatsPerRow,
            boolean active,
            ShowtimeLifecycleStatus lifecycleStatus,
            boolean bookable
    ) {
        this.id = id;
        this.movieId = movieId;
        this.movieTitle = movieTitle;
        this.showDate = showDate;
        this.showTime = showTime;
        this.endDate = endDate;
        this.endTime = endTime;
        this.price = price;
        this.totalSeats = totalSeats;
        this.seatsPerRow = seatsPerRow;
        this.active = active;
        this.lifecycleStatus = lifecycleStatus;
        this.bookable = bookable;
    }

    public Long getId() {
        return id;
    }

    public Long getMovieId() {
        return movieId;
    }

    public String getMovieTitle() {
        return movieTitle;
    }

    public LocalDate getShowDate() {
        return showDate;
    }

    public LocalTime getShowTime() {
        return showTime;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public Integer getTotalSeats() {
        return totalSeats;
    }

    public Integer getSeatsPerRow() {
        return seatsPerRow;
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