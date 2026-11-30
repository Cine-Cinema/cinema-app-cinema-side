package com.cinemaapp.cinema.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * සම්පූර්ණ showtime catalog snapshots සහ (සක්‍රීය කළ විට) deletion tombstones
 * Kafka {@code cinema.catalog} topic එකට publish කරන Producer පන්තියයි.
 */
@Component
public class CatalogKafkaProducer {

    private static final Logger logger =
            LoggerFactory.getLogger(CatalogKafkaProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String catalogTopic;
    private final boolean deletionTombstoneEnabled;
    private final long sendTimeoutSeconds;

    /** Legacy unit tests සඳහා backward-compatible constructor. */
    public CatalogKafkaProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            JsonMapper jsonMapper,
            String catalogTopic
    ) {
        this(kafkaTemplate, jsonMapper, catalogTopic, false, 15L);
    }

    @Autowired
    public CatalogKafkaProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            JsonMapper jsonMapper,
            @Value("${app.kafka.catalog.topic:cinema.catalog}")
            String catalogTopic,
            @Value("${app.kafka.catalog.deletion-tombstone-enabled:false}")
            boolean deletionTombstoneEnabled,
            @Value("${app.kafka.catalog.send-timeout-seconds:5}")
            long sendTimeoutSeconds
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.catalogTopic = catalogTopic;
        this.deletionTombstoneEnabled = deletionTombstoneEnabled;
        this.sendTimeoutSeconds = Math.max(1L, sendTimeoutSeconds);
    }

    /**
     * Publishes one complete catalog snapshot.
     *
     * The snapshot must contain a numeric showtimeId.
     *
     * @param snapshot JSON-compatible catalog fields.
     * @return Published showtime ID.
     */
    public long publishSnapshot(Map<String, Object> snapshot) {

        // Step 1: Ensure the snapshot exists.
        if (snapshot == null) {

            throw new IllegalArgumentException(
                    "Catalog snapshot is required"
            );
        }

        // Step 2: Read the showtime ID from the snapshot.
        Object rawShowtimeId = snapshot.get("showtimeId");

        // A JSON integer is normally mapped to Integer or Long.
        // Do not allow a missing, fractional, or string ID.
        if (!(rawShowtimeId instanceof Integer)
                && !(rawShowtimeId instanceof Long)) {

            throw new IllegalArgumentException(
                    "Catalog snapshot must contain a numeric showtimeId"
            );
        }

        long showtimeId = ((Number) rawShowtimeId).longValue();

        if (showtimeId <= 0) {

            throw new IllegalArgumentException(
                    "Showtime ID must be positive"
            );
        }

        // Step 3: Use the ID as the Kafka message key.
        String messageKey = String.valueOf(showtimeId);

        // Step 4: Serialize the supplied snapshot to JSON.
        //
        // Map keys are preserved, so we do not rename fields
        // from the approved Kafka contract.
        String jsonMessage =
                jsonMapper.writeValueAsString(snapshot);

        sendWithRetry(showtimeId, messageKey, jsonMessage, "snapshot");
        return showtimeId;
    }

    /**
     * Showtime එකක් database එකෙන් ස්ථිරව මකා දැමූ විට Kafka tombstone ({@code Key=showtimeId, Value=null})
     * පණිවිඩයක් publish කරයි.
     *
     * <p>ආරක්ෂක කොන්ත්‍රාත්තුව: {@code app.kafka.catalog.deletion-tombstone-enabled=false} නම්,
     * JSON-only Fan consumer බිඳ වැටීම වැළැක්වීමට null payload නොයවා ආරක්ෂිතව skip කරයි.
     */
    public boolean publishDeletionTombstone(Long showtimeId) {
        if (showtimeId == null || showtimeId <= 0) {
            throw new IllegalArgumentException("Showtime ID must be positive");
        }

        if (!deletionTombstoneEnabled) {
            logger.info(
                    "Skipped Kafka deletion tombstone for showtimeId={} because app.kafka.catalog.deletion-tombstone-enabled=false",
                    showtimeId
            );
            return false;
        }

        String messageKey = String.valueOf(showtimeId);
        sendWithRetry(showtimeId, messageKey, null, "deletion tombstone");
        return true;
    }

    private void sendWithRetry(
            long showtimeId,
            String messageKey,
            String payload,
            String payloadLabel
    ) {
        int maxAttempts = 2;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                SendResult<String, String> sendResult =
                        kafkaTemplate.send(
                                catalogTopic,
                                messageKey,
                                payload
                        ).get(sendTimeoutSeconds, TimeUnit.SECONDS);

                logger.info(
                        "Catalog {} published: showtimeId={}, topic={}, partition={}, offset={}",
                        payloadLabel,
                        showtimeId,
                        catalogTopic,
                        sendResult.getRecordMetadata().partition(),
                        sendResult.getRecordMetadata().offset()
                );
                return;

            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(
                        "Interrupted while publishing catalog " + payloadLabel,
                        exception
                );
            } catch (ExecutionException | TimeoutException exception) {
                if (attempt == maxAttempts) {
                    throw new IllegalStateException(
                            "Could not confirm catalog " + payloadLabel + " publication",
                            exception
                    );
                }
                logger.warn(
                        "Retrying catalog {} publication after failure (attempt {}/{}): showtimeId={}",
                        payloadLabel,
                        attempt,
                        maxAttempts,
                        showtimeId
                );
            }
        }
    }

    /**
     * Returns the currently configured Kafka topic.
     */
    public String getCatalogTopic() {
        return catalogTopic;
    }

    public boolean isDeletionTombstoneEnabled() {
        return deletionTombstoneEnabled;
    }
}