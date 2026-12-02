package com.cinemaapp.cinema.kafka;

/**
 * Internal Spring application event record (sent via {@code ApplicationEventPublisher}).
 *
 * <p>Signals that a new Kafka snapshot should be sent to {@code cinema.catalog} for
 * the given {@code showtimeId}. {@link CatalogAfterCommitListener} runs this only
 * <b>after the DB transaction commits</b>.
 * (This is not a Kafka message or part of the shared JSON contract.)
 */
public record CatalogRefreshRequestedEvent(
        Long showtimeId
) {
}