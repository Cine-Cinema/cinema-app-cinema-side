package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.dto.ReservationCancellationResult;
import com.cinemaapp.cinema.dto.ReservationRequest;
import com.cinemaapp.cinema.dto.ReservationResultResponse;
import com.cinemaapp.cinema.entity.Reservation;
import com.cinemaapp.cinema.entity.ReservationSeat;
import com.cinemaapp.cinema.entity.ReservationSeatHistory;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
import com.cinemaapp.cinema.kafka.ReservationKafkaConsumer;
import com.cinemaapp.cinema.kafka.ReservationResultProducer;
import com.cinemaapp.cinema.repository.ReservationRepository;
import com.cinemaapp.cinema.repository.ReservationSeatHistoryRepository;
import com.cinemaapp.cinema.repository.ReservationSeatRepository;
import com.cinemaapp.cinema.repository.ShowtimeRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Phase 3 tests covering customer/manager reservation cancellation, seat release,
 * reservation_seat_history preservation, idempotency, ownership & status guards,
 * concurrent lock ordering, and backward-compatible Kafka CANCEL handling.
 */
@ExtendWith(MockitoExtension.class)
class ReservationCancellationTest {

    private static final String RES_ID = "550e8400-e29b-41d4-a716-446655440000";

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private ReservationSeatRepository reservationSeatRepository;
    @Mock
    private ReservationSeatHistoryRepository reservationSeatHistoryRepository;
    @Mock
    private ShowtimeRepository showtimeRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private final Clock clock = Clock.fixed(
            LocalDateTime.of(2026, 12, 1, 10, 0)
                    .atZone(TimeConfig.CINEMA_TIME_ZONE)
                    .toInstant(),
            TimeConfig.CINEMA_TIME_ZONE
    );

    private Showtime futureShowtime() {
        Showtime s = new Showtime(10L, LocalDate.of(2026, 12, 1), LocalTime.of(18, 0), new BigDecimal("1500.00"), 60, 10);
        ReflectionTestUtils.setField(s, "id", 5L);
        return s;
    }

    private Reservation confirmedReservation() {
        return new Reservation(
                RES_ID,
                5L,
                25L,
                "John Silva",
                ReservationStatus.CONFIRMED,
                null,
                new BigDecimal("3000.00")
        );
    }

    private ReservationCancellationService service() {
        return new ReservationCancellationService(
                reservationRepository,
                reservationSeatRepository,
                reservationSeatHistoryRepository,
                showtimeRepository,
                eventPublisher,
                clock
        );
    }

    @Test
    void unpaidCancellation_releasesSeatsSavesHistoryPreservesAmountAndRefreshesCatalog() {
        Reservation reservation = confirmedReservation();
        Showtime showtime = futureShowtime();
        List<ReservationSeat> activeSeats = List.of(
                new ReservationSeat(RES_ID, 5L, 4),
                new ReservationSeat(RES_ID, 5L, 3)
        );

        given(reservationRepository.findById(RES_ID)).willReturn(Optional.of(reservation));
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(reservationRepository.findByIdForUpdate(RES_ID)).willReturn(Optional.of(reservation));
        given(reservationSeatRepository.findById_ReservationId(RES_ID)).willReturn(activeSeats);
        given(reservationSeatHistoryRepository.saveAllAndFlush(any())).willAnswer(inv -> inv.getArgument(0));
        given(reservationRepository.saveAndFlush(reservation)).willReturn(reservation);

        ReservationCancellationResult result = service().cancelCustomerReservation(
                RES_ID, 25L, "Schedule changed"
        );

        assertEquals("ACCEPTED", result.getOutcome());
        assertEquals(ReservationStatus.CANCELLED, result.getStatus());
        assertEquals(List.of(3, 4), result.getReleasedSeats());
        assertEquals(RES_ID, reservation.getId());
        assertEquals(new BigDecimal("3000.00"), reservation.getTotalAmount());
        assertEquals("Schedule changed", reservation.getReason());
        assertNotNull(reservation.getCancelledAt());

        // Strict lock order: Showtime locked BEFORE Reservation, then history saved BEFORE active seat deletion
        var order = inOrder(showtimeRepository, reservationRepository, reservationSeatHistoryRepository, reservationSeatRepository, eventPublisher);
        order.verify(showtimeRepository).findByIdForUpdate(5L);
        order.verify(reservationRepository).findByIdForUpdate(RES_ID);
        order.verify(reservationSeatHistoryRepository).saveAllAndFlush(any());
        order.verify(reservationSeatRepository).deleteByReservationId(RES_ID);
        order.verify(reservationSeatRepository).flush();
        order.verify(reservationRepository).saveAndFlush(reservation);
        order.verify(eventPublisher).publishEvent(new CatalogRefreshRequestedEvent(5L));

        // Verify another customer can now reserve released seats 3 and 4
        ReservationService bookingService = new ReservationService(
                reservationRepository, reservationSeatRepository, showtimeRepository, validator, eventPublisher, clock
        );
        ReservationRequest nextCustomer = new ReservationRequest();
        nextCustomer.setReservationId("99999999-9999-9999-9999-999999999999");
        nextCustomer.setShowtimeId(5L);
        nextCustomer.setCustomerId(88L);
        nextCustomer.setCustomerName("Kamal Perera");
        nextCustomer.setSeatNumbers(List.of(3, 4));

        given(reservationRepository.findById(nextCustomer.getReservationId())).willReturn(Optional.empty());
        given(showtimeRepository.findReservedSeatNumbers(5L)).willReturn(List.of()); // seats 3 & 4 now free!
        given(reservationRepository.saveAndFlush(any(Reservation.class))).willAnswer(inv -> inv.getArgument(0));
        given(reservationSeatRepository.saveAllAndFlush(any())).willAnswer(inv -> inv.getArgument(0));

        ReservationResultResponse rebooked = bookingService.processReservation(nextCustomer);
        assertEquals(ReservationStatus.CONFIRMED, rebooked.getStatus());
    }

    @Test
    void paidBooking_cannotBeCancelledByCustomerOrManagerSimpleFlow() {
        Reservation paid = new Reservation(
                RES_ID, 5L, 25L, "John Silva",
                ReservationStatus.PAID, null, new BigDecimal("3000.00")
        );
        Showtime showtime = futureShowtime();

        given(reservationRepository.findById(RES_ID)).willReturn(Optional.of(paid));
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(reservationRepository.findByIdForUpdate(RES_ID)).willReturn(Optional.of(paid));

        ReservationCancellationResult customerResult = service().cancelCustomerReservation(
                RES_ID, 25L, "Want refund"
        );
        assertEquals("REJECTED", customerResult.getOutcome());
        assertEquals(ReservationStatus.PAID, customerResult.getStatus());
        verify(reservationSeatRepository, never()).deleteByReservationId(any());

        ResponseStatusException managerEx = assertThrows(
                ResponseStatusException.class,
                () -> service().cancelByManager(RES_ID, "Manager attempt")
        );
        assertEquals(HttpStatus.CONFLICT, managerEx.getStatusCode());
    }

    @Test
    void cancellationAfterShowtimeStart_isRejectedForCustomer() {
        Clock startedClock = Clock.fixed(
                LocalDateTime.of(2026, 12, 1, 18, 0)
                        .atZone(TimeConfig.CINEMA_TIME_ZONE)
                        .toInstant(),
                TimeConfig.CINEMA_TIME_ZONE
        );
        ReservationCancellationService lateService = new ReservationCancellationService(
                reservationRepository, reservationSeatRepository, reservationSeatHistoryRepository,
                showtimeRepository, eventPublisher, startedClock
        );

        Reservation confirmed = confirmedReservation();
        Showtime showtime = futureShowtime();

        given(reservationRepository.findById(RES_ID)).willReturn(Optional.of(confirmed));
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(reservationRepository.findByIdForUpdate(RES_ID)).willReturn(Optional.of(confirmed));

        ReservationCancellationResult result = lateService.cancelCustomerReservation(RES_ID, 25L, "Late cancel");
        assertEquals("REJECTED", result.getOutcome());
        assertEquals(ReservationStatus.CONFIRMED, result.getStatus());
        verify(reservationSeatRepository, never()).deleteByReservationId(any());
    }

    @Test
    void cancellationByDifferentCustomer_isRejected() {
        Reservation confirmed = confirmedReservation(); // customerId = 25
        Showtime showtime = futureShowtime();

        given(reservationRepository.findById(RES_ID)).willReturn(Optional.of(confirmed));
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(reservationRepository.findByIdForUpdate(RES_ID)).willReturn(Optional.of(confirmed));

        ReservationCancellationResult result = service().cancelCustomerReservation(RES_ID, 999L, "Hijack");
        assertEquals("REJECTED", result.getOutcome());
        assertEquals(ReservationStatus.CONFIRMED, result.getStatus());
        verify(reservationSeatRepository, never()).deleteByReservationId(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void duplicateCancellation_isIdempotentAndSafe() {
        Reservation alreadyCancelled = confirmedReservation();
        alreadyCancelled.setStatus(ReservationStatus.CANCELLED);
        alreadyCancelled.setReason("Schedule changed");
        LocalDateTime cancelledTime = LocalDateTime.of(2026, 12, 1, 9, 30);
        alreadyCancelled.setCancelledAt(cancelledTime);

        Showtime showtime = futureShowtime();
        given(reservationRepository.findById(RES_ID)).willReturn(Optional.of(alreadyCancelled));
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(reservationRepository.findByIdForUpdate(RES_ID)).willReturn(Optional.of(alreadyCancelled));
        given(reservationSeatHistoryRepository.findById_ReservationIdOrderById_SeatNumberAsc(RES_ID))
                .willReturn(List.of(new ReservationSeatHistory(RES_ID, 5L, 3, cancelledTime)));

        ReservationCancellationResult result = service().cancelCustomerReservation(RES_ID, 25L, "Retry");
        assertEquals("ACCEPTED", result.getOutcome());
        assertEquals(ReservationStatus.CANCELLED, result.getStatus());
        assertEquals(List.of(3), result.getReleasedSeats());
        verify(reservationSeatRepository, never()).deleteByReservationId(any());
        verify(reservationRepository, never()).saveAndFlush(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void cancellationArrivingBeforeBookingConfirmation_doesNotPoisonReservationId() {
        given(reservationRepository.findById(RES_ID)).willReturn(Optional.empty());

        ReservationCancellationResult result = service().cancelCustomerReservation(RES_ID, 25L, "Early cancel");
        assertEquals("REJECTED", result.getOutcome());
        assertEquals(ReservationStatus.REJECTED, result.getStatus());
        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void failedSeatDeletion_abortsBeforeReservationStatusChanges() {
        Reservation confirmed = confirmedReservation();
        Showtime showtime = futureShowtime();

        given(reservationRepository.findById(RES_ID)).willReturn(Optional.of(confirmed));
        given(showtimeRepository.findByIdForUpdate(5L)).willReturn(Optional.of(showtime));
        given(reservationRepository.findByIdForUpdate(RES_ID)).willReturn(Optional.of(confirmed));
        given(reservationSeatRepository.findById_ReservationId(RES_ID))
                .willReturn(List.of(new ReservationSeat(RES_ID, 5L, 1)));
        given(reservationSeatHistoryRepository.saveAllAndFlush(any())).willAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("Simulated DB error")).when(reservationSeatRepository).deleteByReservationId(RES_ID);

        assertThrows(RuntimeException.class, () -> service().cancelCustomerReservation(RES_ID, 25L, "Fail"));
        assertEquals(ReservationStatus.CONFIRMED, confirmed.getStatus());
        verify(reservationRepository, never()).saveAndFlush(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void kafkaConsumer_handlesLegacyCreateAndEnabledCancelMessagesSafely() throws Exception {
        ReservationService bookingService = mock(ReservationService.class);
        ReservationCancellationService cancelService = mock(ReservationCancellationService.class);
        KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
        JsonMapper jsonMapper = JsonMapper.builder().build();
        ReservationResultProducer resultProducer = new ReservationResultProducer(kafkaTemplate, jsonMapper);

        SendResult<String, String> sendResult = mock(SendResult.class);
        org.apache.kafka.clients.producer.RecordMetadata meta = new org.apache.kafka.clients.producer.RecordMetadata(
                new org.apache.kafka.common.TopicPartition("reservation.results", 0),
                0L, 1, 0L, 0, 0
        );
        given(sendResult.getRecordMetadata()).willReturn(meta);
        given(kafkaTemplate.send(eq("reservation.results"), eq(RES_ID), any()))
                .willReturn(CompletableFuture.completedFuture(sendResult));

        // 1. Disabled cancellation flag ignores CANCEL safely
        ReservationKafkaConsumer disabledConsumer = new ReservationKafkaConsumer(
                bookingService, cancelService, resultProducer, jsonMapper, false
        );
        disabledConsumer.receiveReservation("""
                {"action":"CANCEL","reservationId":"%s","customerId":25,"cancellationReason":"No thanks"}
                """.formatted(RES_ID));
        verify(cancelService, never()).cancelCustomerReservation(any(), any(), any());

        // 2. Enabled cancellation flag processes CANCEL and publishes result without repurposing REJECTED status
        ReservationKafkaConsumer enabledConsumer = new ReservationKafkaConsumer(
                bookingService, cancelService, resultProducer, jsonMapper, true
        );
        given(cancelService.cancelCustomerReservation(RES_ID, 25L, "No thanks"))
                .willReturn(new ReservationCancellationResult(
                        RES_ID,
                        "ACCEPTED",
                        ReservationStatus.CANCELLED,
                        "No thanks",
                        List.of(1, 2),
                        LocalDateTime.of(2026, 12, 1, 10, 0)
                ));

        enabledConsumer.receiveReservation("""
                {"action":"CANCEL","reservationId":"%s","customerId":25,"cancellationReason":"No thanks"}
                """.formatted(RES_ID));

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("reservation.results"), eq(RES_ID), jsonCaptor.capture());
        var parsed = jsonMapper.readTree(jsonCaptor.getValue());
        assertEquals("CANCEL", parsed.get("action").asString());
        assertEquals("ACCEPTED", parsed.get("outcome").asString());
        assertEquals("CANCELLED", parsed.get("status").asString());
    }
}
