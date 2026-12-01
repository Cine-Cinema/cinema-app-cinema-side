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
 * Cinema Manager chatbot සඳහා
 * reservation statistics සකස් කරන read-only service එක.
 *
 * Customerගේ පෞද්ගලික තොරතුරු AI වෙත නොයවා,
 * aggregate booking counts පමණක් ලබාදෙයි.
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
     * Current reservation table එකෙන් summary එකක් සකසයි.
     *
     * මෙම method එක database write operations සිදු නොකරයි.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> buildSummary() {

        // 1. Cinema එකේ official timezone එකෙන්
        // අද දිනය ලබාගන්නවා.
        LocalDate today = LocalDate.now(clock);

        // 2. අද දවසේ ආරම්භය.
        LocalDateTime start =
                today.atStartOfDay();

        // 3. හෙට දවසේ ආරම්භය.
        // මේක අද දවසේ exclusive upper boundary එක.
        LocalDateTime end =
                today.plusDays(1).atStartOfDay();

        // 4. සියලු reservations සඳහා
        // current status counts.
        Map<String, Long> overallByStatus =
                new LinkedHashMap<>();

        // 5. අද create කළ reservations සඳහා
        // current status counts.
        Map<String, Long> todayByStatus =
                new LinkedHashMap<>();

        // 6. Enum එකේ සියලු statuses හරහා iterate කරනවා.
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

        // 9. අද cancel කළ bookings.
        // මෙය createdAt වෙනුවට cancelledAt භාවිත කරයි.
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