package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request DTO used to archive or unarchive a movie via {@code PATCH /api/movies/{id}/archive}.
 */
public class ArchiveMovieRequest {

    @NotNull(message = "Archived status is required")
    private Boolean archived;

    public ArchiveMovieRequest() {
    }

    public ArchiveMovieRequest(Boolean archived) {
        this.archived = archived;
    }

    public Boolean getArchived() {
        return archived;
    }

    public void setArchived(Boolean archived) {
        this.archived = archived;
    }
}
