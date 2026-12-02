package com.cinemaapp.cinema.kafka;

/**
 * Internal Spring application event used to send a deletion signal (tombstone)
 * after a showtime is permanently deleted from the database ({@code DELETE /api/showtimes/{id}}
 * or {@code POST /api/movies/{id}/purge}) and the transaction commits.
 *
 * <p>Unlike {@link CatalogRefreshRequestedEvent}, this does not call
 * {@code CatalogSnapshotService.buildSnapshot(showtimeId)} because the deleted
 * showtime row is no longer in the database.
 */
public record CatalogShowtimeDeletedEvent(
        Long showtimeId
) {
}
