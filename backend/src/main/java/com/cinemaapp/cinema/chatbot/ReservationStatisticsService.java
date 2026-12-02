package com.cinemaapp.cinema.chatbot;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.enums.ReservationStatus;
import com.cinemaapp.cinema.repository.ReservationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Read-only service that builds reservation statistics for the Cinema Manager chatbot.
 *
 * Returns only total booking counts without sending any personal customer details to the AI.
 */
@Service
public class ReservationStatisticsService {

    private final ReservationRepository reservationRepository;
    private final Clock clock;

    /**
     * Spring Boot constructor injection.
     */
    public ReservationStatisticsService(
            ReservationRepository reservationRepository,
            Clock clock
    ) {
        this.reservationRepository = reservationRepository;
        this.clock = clock;
    }

    /**
     * Builds a summary from the current reservation table.
     *
     * This method never writes anything to the database.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> buildSummary() {

        // 1. Get today's date in the cinema's official time zone.
        LocalDate today = LocalDate.now(clock);

        // 2. Start of today.
        LocalDateTime start =
                today.atStartOfDay();

        // 3. Start of tomorrow (exclusive end of today).
        LocalDateTime end =
                today.plusDays(1).atStartOfDay();

        // 4. Current status counts for all reservations.
        Map<String, Long> overallByStatus =
                new LinkedHashMap<>();

        // 5. Current status counts for reservations created today.
        Map<String, Long> todayByStatus =
                new LinkedHashMap<>();

        // 6. Loop through every status in the enum.
        for (ReservationStatus status :
                ReservationStatus.values()) {

            // Overall count.
            long overallCount =
                    reservationRepository.countByStatus(status);

            overallByStatus.put(
                    status.name(),
                    overallCount
            );

            // Today-created count for this current status.
            long todayCount =
                    reservationRepository
                            .countByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                                    status,
                                    start,
                                    end
                            );

            todayByStatus.put(
                    status.name(),
                    todayCount
            );
        }

        // 7. Overall total reservations.
        long totalReservations =
                reservationRepository.count();

        // 8. Today-created total reservations.
        long totalCreatedToday =
                reservationRepository
                        .countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                                start,
                                end
                        );

        // 9. Bookings cancelled today (uses cancelledAt instead of createdAt).
        long cancelledToday =
                reservationRepository
                        .countByStatusAndCancelledAtGreaterThanEqualAndCancelledAtLessThan(
                                ReservationStatus.CANCELLED,
                                start,
                                end
                        );

        // 10. Overall summary.
        Map<String, Object> overall =
                new LinkedHashMap<>();

        overall.put("total", totalReservations);

        overall.put(
                "byStatus",
                overallByStatus
        );

        // 11. Today-created summary.
        Map<String, Object> createdToday =
                new LinkedHashMap<>();

        createdToday.put(
                "date",
                today.toString()
        );

        createdToday.put(
                "totalCreated",
                totalCreatedToday
        );

        createdToday.put(
                "byCurrentStatus",
                todayByStatus
        );

        // 12. Final statistics response.
        Map<String, Object> result =
                new LinkedHashMap<>();

        // Important:
        // Historical reservations in reservation_archive
        // are NOT included in these counts.
        result.put(
                "scope",
                "CURRENT_RESERVATION_TABLE_ONLY"
        );

        result.put(
                "timezone",
                TimeConfig.CINEMA_TIME_ZONE.toString()
        );

        result.put(
                "overall",
                overall
        );

        result.put(
                "createdToday",
                createdToday
        );

        result.put(
                "cancelledToday",
                cancelledToday
        );

        return result;
    }
}