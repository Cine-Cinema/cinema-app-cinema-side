package com.cinemaapp.cinema.dto;

import java.time.LocalDateTime;

/**
 * Response DTO representing a movie returned by {@code MovieController}.
 *
 * <p>Includes dynamically populated {@code posterUrl}, {@code archived}, and {@code archivedAt} fields.
 */
public class MovieResponse {

    private final Long id;
    private final String title;
    private final String description;
    private final int durationMinutes;
    private final boolean archived;
    private final LocalDateTime archivedAt;

    private String posterUrl;

    /** Backward-compatible constructor. */
    public MovieResponse(
            Long id,
            String title,
            String description,
            int durationMinutes
    ) {
        this(id, title, description, durationMinutes, false, null);
    }

    public MovieResponse(
            Long id,
            String title,
            String description,
            int durationMinutes,
            boolean archived,
            LocalDateTime archivedAt
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.durationMinutes = durationMinutes;
        this.archived = archived;
        this.archivedAt = archivedAt;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public boolean isArchived() {
        return archived;
    }

    public LocalDateTime getArchivedAt() {
        return archivedAt;
    }

    public String getPosterUrl() {
        return posterUrl;
    }

    public void setPosterUrl(String posterUrl) {
        this.posterUrl = posterUrl;
    }
}