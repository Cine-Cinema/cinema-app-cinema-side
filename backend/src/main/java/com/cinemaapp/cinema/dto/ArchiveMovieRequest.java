package com.cinemaapp.cinema.dto;

import jakarta.validation.constraints.NotNull;

/**
 * {@code PATCH /api/movies/{id}/archive} මඟින් චිත්‍රපටයක් archive හෝ unarchive
 * කිරීමට භාවිතා කරන Request DTO එකයි.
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
