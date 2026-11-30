package com.cinemaapp.cinema.kafka;

/**
 * Showtime එකක් database එකෙන් ස්ථිරව මකා දැමූ පසු ({@code DELETE /api/showtimes/{id}} හෝ
 * {@code POST /api/movies/{id}/purge}), transaction commit වීමෙන් අනතුරුව deletion signal
 * (tombstone) එකක් publish කිරීම සඳහා භාවිතා කරන අභ්‍යන්තර Spring Application Event එකකි.
 *
 * <p>{@link CatalogRefreshRequestedEvent} මෙන් නොව, මකා දැමූ showtime row එක තවදුරටත් DB හි
 * නොමැති නිසා {@code CatalogSnapshotService.buildSnapshot(showtimeId)} මෙහිදී call නොකරයි.
 */
public record CatalogShowtimeDeletedEvent(
        Long showtimeId
) {
}
