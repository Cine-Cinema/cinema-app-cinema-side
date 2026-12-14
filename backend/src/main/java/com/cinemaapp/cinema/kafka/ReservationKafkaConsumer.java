package com.cinemaapp.cinema.kafka;

import com.cinemaapp.cinema.dto.ReservationCancellationResult;
import com.cinemaapp.cinema.dto.ReservationRequest;
import com.cinemaapp.cinema.dto.ReservationResultResponse;
import com.cinemaapp.cinema.service.ReservationCancellationService;
import com.cinemaapp.cinema.service.ReservationService;
import com.cinemaapp.cinema.enums.ReservationStatus;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Locale;

/**
 * Handles booking create ({@code CREATE}) and cancel ({@code CANCEL}) messages sent from
 * the Fan backend on the Kafka {@code reservation.requests} topic.
 *
 * <p>Backward compatibility: messages without an {@code action} field are treated as
 * {@code CREATE}. The {@code CANCEL} flow only runs when
 * {@code app.kafka.reservation.kafka-cancellation-enabled=true}.
 */
@Component
public class ReservationKafkaConsumer {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    ReservationKafkaConsumer.class
            );

    private final ReservationService reservationService;
    private final ReservationCancellationService reservationCancellationService;
    private final ReservationResultProducer resultProducer;
    private final JsonMapper jsonMapper;
    private final boolean kafkaCancellationEnabled;

    /** Backward-compatible constructor for legacy tests. */
    public ReservationKafkaConsumer(
            ReservationService reservationService,
            ReservationResultProducer resultProducer,
            JsonMapper jsonMapper
    ) {
        this(
                reservationService,
                null,
                resultProducer,
                jsonMapper,
                false
        );
    }

    /**
     * Spring Constructor dependency injection.
     */
    @Autowired
    public ReservationKafkaConsumer(
            ReservationService reservationService,
            ReservationCancellationService reservationCancellationService,
            ReservationResultProducer resultProducer,
            JsonMapper jsonMapper,
            @Value("${app.kafka.reservation.kafka-cancellation-enabled:false}")
            boolean kafkaCancellationEnabled
    ) {
        this.reservationService = reservationService;
        this.reservationCancellationService = reservationCancellationService;
        this.resultProducer = resultProducer;
        this.jsonMapper = jsonMapper;
        this.kafkaCancellationEnabled = kafkaCancellationEnabled;
    }

    /**
     * Processes one Kafka message received from {@code reservation.requests}.
     */
    @KafkaListener(
            topics = "reservation.requests",
            groupId = "${app.kafka.reservation.consumer-group:cinema-reservation-service}",
            autoStartup = "${app.kafka.reservation.consumer-enabled:false}"
    )
    public void receiveReservation(String message) {

        logger.info("Received a Kafka reservation request");

        // STEP 1: Read the JSON tree to see whether the action is CREATE or CANCEL
        JsonNode root;
        try {
            root = jsonMapper.readTree(message);
        } catch (JacksonException exception) {
            logger.error("Invalid reservation JSON received from Kafka", exception);
            throw new IllegalArgumentException(
                    "Cannot parse reservation request JSON",
                    exception
            );
        }

        String action = root.hasNonNull("action")
                ? root.get("action").asString("").trim().toUpperCase(Locale.ROOT)
                : "CREATE";

        if ("CANCEL".equals(action)) {
            handleCancellationMessage(root);
            return;
        }

        if (!action.isEmpty() && !"CREATE".equals(action)) {
            logger.warn("Unsupported reservation action received from Kafka: action={}", action);
            throw new IllegalArgumentException("Unsupported reservation action: " + action);
        }

        // STEP 2 (CREATE): Map the JSON into the ReservationRequest DTO
        ReservationRequest request;
        try {
            request = jsonMapper.treeToValue(root, ReservationRequest.class);
        } catch (JacksonException exception) {
            logger.error("Invalid CREATE reservation JSON received from Kafka", exception);
            throw new IllegalArgumentException(
                    "Cannot deserialize reservation request",
                    exception
            );
        }

        // STEP 3: Save the reservation in PostgreSQL using a transaction lock
        ReservationResultResponse result =
                reservationService.processReservation(request);

        // Do not publish another booking result for
        // a reservation that has already been cancelled.
        if (result.getStatus() == ReservationStatus.CANCELLED) {

            logger.info(
                    "Ignored repeated CREATE request for cancelled reservation: id={}",
                    result.getReservationId()
            );

            return;
        }

        logger.info(
                "Reservation database processing completed: id={}, status={}",
                result.getReservationId(),
                result.getStatus()
        );

        // STEP 4: Send the result to reservation.results after the transaction commits
        resultProducer.publishResult(result);

        logger.info(
                "Reservation workflow completed: id={}",
                result.getReservationId()
        );
    }

    private void handleCancellationMessage(JsonNode root) {
        if (!kafkaCancellationEnabled || reservationCancellationService == null) {
            logger.warn(
                    "Ignored Kafka CANCEL request because app.kafka.reservation.kafka-cancellation-enabled is false"
            );
            return;
        }

        String reservationId = root.hasNonNull("reservationId")
                ? root.get("reservationId").asString(null)
                : null;
        Long customerId = root.hasNonNull("customerId") && root.get("customerId").isNumber()
                ? root.get("customerId").asLong()
                : null;
        String reason = root.hasNonNull("cancellationReason")
                ? root.get("cancellationReason").asString(null)
                : (root.hasNonNull("reason") ? root.get("reason").asString(null) : null);

        ReservationCancellationResult cancellationResult =
                reservationCancellationService.cancelCustomerReservation(
                        reservationId,
                        customerId,
                        reason
                );

        resultProducer.publishCancellationResult(cancellationResult);

        logger.info(
                "Reservation cancellation workflow completed: id={}, outcome={}, status={}",
                cancellationResult.getReservationId(),
                cancellationResult.getOutcome(),
                cancellationResult.getStatus()
        );
    }
}