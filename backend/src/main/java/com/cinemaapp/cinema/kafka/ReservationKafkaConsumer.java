package com.cinemaapp.cinema.kafka;

import com.cinemaapp.cinema.dto.ReservationCancellationResult;
import com.cinemaapp.cinema.dto.ReservationRequest;
import com.cinemaapp.cinema.dto.ReservationResultResponse;
import com.cinemaapp.cinema.service.ReservationCancellationService;
import com.cinemaapp.cinema.service.ReservationService;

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
 * Fan Backend වෙතින් Kafka {@code reservation.requests} topic එක හරහා එන
 * booking නිර්මාණ ({@code CREATE}) සහ අවලංගු කිරීමේ ({@code CANCEL}) පණිවිඩ හසුරුවයි.
 *
 * <p>Backward compatibility: {@code action} field එක නොමැති පණිවිඩ ස්වයංක්‍රීයව
 * {@code CREATE} ලෙස සලකයි. {@code CANCEL} ක්‍රියාවලිය {@code app.kafka.reservation.kafka-cancellation-enabled=true}
 * කළ විට පමණක් සක්‍රීය වේ.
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

    /** Legacy tests සඳහා backward-compatible constructor. */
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
     * {@code reservation.requests} වෙතින් ලැබෙන එක් Kafka පණිවිඩයක් process කරයි.
     */
    @KafkaListener(
            topics = "reservation.requests",
            groupId = "${app.kafka.reservation.consumer-group:cinema-reservation-service}",
            autoStartup = "${app.kafka.reservation.consumer-enabled:false}"
    )
    public void receiveReservation(String message) {

        logger.info("Received a Kafka reservation request");

        // STEP 1: JSON tree එක කියවා CREATE ද CANCEL ද යන්න හඳුනා ගනී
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

        // STEP 2 (CREATE): පවතින ReservationRequest DTO එකට map කරයි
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

        // STEP 3: PostgreSQL තුළ transaction lock සහිතව reservation process කරයි
        ReservationResultResponse result =
                reservationService.processReservation(request);

        logger.info(
                "Reservation database processing completed: id={}, status={}",
                result.getReservationId(),
                result.getStatus()
        );

        // STEP 4: Transaction commit වූ පසු reservation.results වෙත තීරණය යවයි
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