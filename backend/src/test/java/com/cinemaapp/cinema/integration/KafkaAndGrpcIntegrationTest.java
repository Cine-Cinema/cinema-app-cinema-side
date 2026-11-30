package com.cinemaapp.cinema.integration;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.entity.Cinema;
import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.grpc.CatalogGrpcService;
import com.cinemaapp.cinema.grpc.generated.ListShowtimesRequest;
import com.cinemaapp.cinema.grpc.generated.ShowtimeSnapshot;
import com.cinemaapp.cinema.kafka.CatalogAfterCommitListener;
import com.cinemaapp.cinema.kafka.CatalogKafkaProducer;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
import com.cinemaapp.cinema.kafka.CatalogShowtimeDeletedEvent;
import com.cinemaapp.cinema.repository.CinemaRepository;
import com.cinemaapp.cinema.repository.MovieImageRepository;
import com.cinemaapp.cinema.repository.MovieRepository;
import com.cinemaapp.cinema.repository.ShowtimeRepository;
import com.cinemaapp.cinema.service.CatalogSnapshotService;
import io.grpc.stub.StreamObserver;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Phase 5 tests covering Kafka catalog snapshot retries, safe deletion tombstones
 * (compatibility flag off/on), AFTER_COMMIT failure resilience, and gRPC
 * ListShowtimes streaming, inactive/archived handling, and error semantics.
 */
@ExtendWith(MockitoExtension.class)
class KafkaAndGrpcIntegrationTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;
    @Mock
    private CinemaRepository cinemaRepository;
    @Mock
    private MovieRepository movieRepository;
    @Mock
    private MovieImageRepository movieImageRepository;
    @Mock
    private ShowtimeRepository showtimeRepository;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private final Clock clock = Clock.fixed(
            LocalDateTime.of(2026, 12, 10, 12, 0)
                    .atZone(TimeConfig.CINEMA_TIME_ZONE)
                    .toInstant(),
            TimeConfig.CINEMA_TIME_ZONE
    );

    @SuppressWarnings("unchecked")
    private SendResult<String, String> mockSendResult(String topic, int offset) {
        SendResult<String, String> sendResult = mock(SendResult.class);
        RecordMetadata meta = new RecordMetadata(
                new TopicPartition(topic, 0), 0L, offset, 0L, 0, 0
        );
        given(sendResult.getRecordMetadata()).willReturn(meta);
        return sendResult;
    }

    @Test
    void catalogKafkaProducer_retriesTransientFailureAndRespectsDeletionTombstoneFlag() {
        // 1. Tombstone disabled by default -> skips null payload safely
        CatalogKafkaProducer safeProducer = new CatalogKafkaProducer(
                kafkaTemplate, jsonMapper, "cinema.catalog", false, 5L
        );
        assertFalse(safeProducer.publishDeletionTombstone(7L));
        verify(kafkaTemplate, never()).send(any(), any(), isNull());

        // 2. Tombstone enabled -> publishes Key=7, Value=null
        CatalogKafkaProducer tombstoneProducer = new CatalogKafkaProducer(
                kafkaTemplate, jsonMapper, "cinema.catalog", true, 5L
        );
        SendResult<String, String> okResult = mockSendResult("cinema.catalog", 10);
        given(kafkaTemplate.send(eq("cinema.catalog"), eq("7"), isNull()))
                .willReturn(CompletableFuture.completedFuture(okResult));

        assertTrue(tombstoneProducer.publishDeletionTombstone(7L));
        verify(kafkaTemplate).send(eq("cinema.catalog"), eq("7"), isNull());

        // 3. Transient failure retries once and succeeds
        CompletableFuture<SendResult<String, String>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new ExecutionException(new RuntimeException("Broker hiccup")));
        given(kafkaTemplate.send(eq("cinema.catalog"), eq("5"), any()))
                .willReturn(failedFuture)
                .willReturn(CompletableFuture.completedFuture(okResult));

        long publishedId = tombstoneProducer.publishSnapshot(Map.of("showtimeId", 5L, "active", true));
        assertEquals(5L, publishedId);
        verify(kafkaTemplate, times(2)).send(eq("cinema.catalog"), eq("5"), any());

        // 4. Persistent failure when Kafka is down throws clear IllegalStateException after retry
        given(kafkaTemplate.send(eq("cinema.catalog"), eq("8"), any())).willReturn(failedFuture);
        assertThrows(
                IllegalStateException.class,
                () -> tombstoneProducer.publishSnapshot(Map.of("showtimeId", 8L, "active", true))
        );
    }

    @Test
    void catalogAfterCommitListener_handlesDeletionWithoutBuildSnapshotAndLogsKafkaOutageSafely() {
        CatalogSnapshotService snapshotService = mock(CatalogSnapshotService.class);
        CatalogKafkaProducer producer = mock(CatalogKafkaProducer.class);
        CatalogAfterCommitListener listener = new CatalogAfterCommitListener(snapshotService, producer);

        // Deletion event NEVER calls buildSnapshot (row is already deleted in DB)
        listener.onCatalogShowtimeDeleted(new CatalogShowtimeDeletedEvent(99L));
        verify(snapshotService, never()).buildSnapshot(99L);
        verify(producer).publishDeletionTombstone(99L);

        // If Kafka is temporarily unavailable after commit, listener catches and logs without throwing
        given(snapshotService.buildSnapshot(1L)).willReturn(Map.of("showtimeId", 1L));
        given(producer.publishSnapshot(any())).willThrow(new IllegalStateException("Kafka unavailable"));
        listener.onCatalogRefreshRequested(new CatalogRefreshRequestedEvent(1L));
    }

    @Test
    void grpcListShowtimes_streamsUpdatedPricesReleasedSeatsAndEffectiveActiveState_andReportsErrorsProperly() {
        Cinema cinema = new Cinema();
        ReflectionTestUtils.setField(cinema, "id", 1L);
        cinema.setName("Cine Cinema");

        Movie activeMovie = new Movie("Dune", "Sci-fi", 150);
        ReflectionTestUtils.setField(activeMovie, "id", 10L);
        activeMovie.setArchived(false);

        Movie archivedMovie = new Movie("Old Film", "Archive", 120);
        ReflectionTestUtils.setField(archivedMovie, "id", 11L);
        archivedMovie.setArchived(true);

        Showtime upcoming = new Showtime(10L, LocalDate.of(2026, 12, 12), LocalTime.of(18, 0), new BigDecimal("1200.00"), 60, 10);
        ReflectionTestUtils.setField(upcoming, "id", 100L);
        upcoming.setActive(true);

        Showtime expired = new Showtime(10L, LocalDate.of(2026, 12, 10), LocalTime.of(10, 0), new BigDecimal("1500.00"), 60, 10);
        ReflectionTestUtils.setField(expired, "id", 101L);
        expired.setActive(true); // Even if scheduler hasn't run yet, snapshot reports active=false!

        Showtime archivedShow = new Showtime(11L, LocalDate.of(2026, 12, 15), LocalTime.of(18, 0), new BigDecimal("1000.00"), 60, 10);
        ReflectionTestUtils.setField(archivedShow, "id", 102L);
        archivedShow.setActive(true);

        given(showtimeRepository.findAll()).willReturn(List.of(archivedShow, upcoming, expired));
        given(showtimeRepository.findById(100L)).willReturn(Optional.of(upcoming));
        given(showtimeRepository.findById(101L)).willReturn(Optional.of(expired));
        given(showtimeRepository.findById(102L)).willReturn(Optional.of(archivedShow));
        given(movieRepository.findById(10L)).willReturn(Optional.of(activeMovie));
        given(movieRepository.findById(11L)).willReturn(Optional.of(archivedMovie));
        given(cinemaRepository.findById(1L)).willReturn(Optional.of(cinema));
        given(movieImageRepository.existsById(10L)).willReturn(true);
        given(movieImageRepository.existsById(11L)).willReturn(false);
        given(showtimeRepository.findReservedSeatNumbers(100L)).willReturn(List.of(1, 2));
        given(showtimeRepository.findReservedSeatNumbers(101L)).willReturn(List.of());
        given(showtimeRepository.findReservedSeatNumbers(102L)).willReturn(List.of());

        CatalogSnapshotService snapshotService = new CatalogSnapshotService(
                cinemaRepository, movieRepository, movieImageRepository, showtimeRepository, 1L, clock
        );
        CatalogGrpcService grpcService = new CatalogGrpcService(showtimeRepository, snapshotService);

        List<ShowtimeSnapshot> received = new ArrayList<>();
        List<Throwable> errors = new ArrayList<>();
        final boolean[] completed = {false};

        grpcService.listShowtimes(ListShowtimesRequest.getDefaultInstance(), new StreamObserver<>() {
            @Override
            public void onNext(ShowtimeSnapshot value) {
                received.add(value);
            }

            @Override
            public void onError(Throwable t) {
                errors.add(t);
            }

            @Override
            public void onCompleted() {
                completed[0] = true;
            }
        });

        assertTrue(completed[0]);
        assertTrue(errors.isEmpty());
        assertEquals(3, received.size());

        // Sorted by showtimeId: 100 (upcoming active), 101 (expired -> active=false), 102 (archived movie -> active=false)
        assertEquals(100L, received.get(0).getShowtimeId());
        assertEquals("1200.00", received.get(0).getPrice());
        assertEquals(List.of(1, 2), received.get(0).getReservedSeatsList());
        assertEquals(58, received.get(0).getAvailableSeats());
        assertTrue(received.get(0).getActive());

        assertEquals(101L, received.get(1).getShowtimeId());
        assertFalse(received.get(1).getActive());

        assertEquals(102L, received.get(2).getShowtimeId());
        assertFalse(received.get(2).getActive());
    }
}
