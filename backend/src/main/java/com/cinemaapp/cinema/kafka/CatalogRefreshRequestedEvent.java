package com.cinemaapp.cinema.kafka;

/**
 * අභ්‍යන්තර Spring application event record එකකි ({@code ApplicationEventPublisher} හරහා යවනු ලැබේ).
 *
 * <p>නිශ්චිත {@code showtimeId} එකක් සඳහා {@code cinema.catalog} වෙත නව Kafka
 * snapshot එකක් යැවිය යුතු බව දන්වයි. මෙය DB transaction එක <b>commit වූ පසු</b>
 * පමණක් {@link CatalogAfterCommitListener} මඟින් ක්‍රියාත්මක කෙරේ.
 * (මෙය Kafka message එකක් හෝ shared JSON contract එකේ කොටසක් නොවේ.)
 */
public record CatalogRefreshRequestedEvent(
        Long showtimeId
) {
}