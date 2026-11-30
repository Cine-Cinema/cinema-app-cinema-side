package com.cinemaapp.cinema.dto;

import java.time.LocalDateTime;

/**
 * {@code POST /api/movies/{id}/purge} මඟින් archived චිත්‍රපටයක් හා එහි කල් ඉකුත් වූ
 * showtimes ස්ථිරව මකා දැමූ පසු Manager වෙත ලබා දෙන සාරාංශ ප්‍රතිචාර DTO එකයි.
 */
public class MoviePurgeResponse {

    private final Long movieId;
    private final String movieTitle;
    private final int deletedShowtimesCount;
    private final int archivedReservationsCount;
    private final boolean posterDeleted;
    private final LocalDateTime purgedAt;

    public MoviePurgeResponse(
            Long movieId,
            String movieTitle,
            int deletedShowtimesCount,
            int archivedReservationsCount,
            boolean posterDeleted,
            LocalDateTime purgedAt
    ) {
        this.movieId = movieId;
        this.movieTitle = movieTitle;
        this.deletedShowtimesCount = deletedShowtimesCount;
        this.archivedReservationsCount = archivedReservationsCount;
        this.posterDeleted = posterDeleted;
        this.purgedAt = purgedAt;
    }

    public Long getMovieId() {
        return movieId;
    }

    public String getMovieTitle() {
        return movieTitle;
    }

    public int getDeletedShowtimesCount() {
        return deletedShowtimesCount;
    }

    public int getArchivedReservationsCount() {
        return archivedReservationsCount;
    }

    public boolean isPosterDeleted() {
        return posterDeleted;
    }

    public LocalDateTime getPurgedAt() {
        return purgedAt;
    }
}
