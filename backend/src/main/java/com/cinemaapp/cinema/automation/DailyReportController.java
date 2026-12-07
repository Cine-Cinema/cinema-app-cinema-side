package com.cinemaapp.cinema.automation;

import com.cinemaapp.cinema.chatbot.ReservationStatisticsService;
import com.cinemaapp.cinema.repository.CinemaRepository;
import com.cinemaapp.cinema.service.ShowtimeService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Provides read-only daily operational information
 * to the trusted n8n Daily Report workflow.
 *
 * No reservation or payment data is modified.
 */
@RestController
@RequestMapping("/api/automation")
public class DailyReportController {

    private final CinemaRepository cinemaRepository;

    private final ShowtimeService showtimeService;

    private final ReservationStatisticsService statisticsService;

    private final Clock clock;

    private final Long cinemaProfileId;

    private final String reportKey;

    public DailyReportController(
            CinemaRepository cinemaRepository,
            ShowtimeService showtimeService,
            ReservationStatisticsService statisticsService,
            Clock clock,
            @Value("${app.catalog.cinema-profile-id}")
            Long cinemaProfileId,
            @Value("${app.automation.report.key}")
            String reportKey
    ) {
        this.cinemaRepository = cinemaRepository;
        this.showtimeService = showtimeService;
        this.statisticsService = statisticsService;
        this.clock = clock;
        this.cinemaProfileId = cinemaProfileId;
        this.reportKey = reportKey;

        if (reportKey == null || reportKey.length() < 32) {
            throw new IllegalStateException(
                    "Daily Report API key must contain at least 32 characters"
            );
        }
    }

    /**
     * Returns today's showtimes and aggregate reservation statistics.
     *
     * Only a request with the configured secret header is accepted.
     */
    @GetMapping("/daily-report")
    public Map<String, Object> getDailyReport(
            @RequestHeader(
                    value = "X-Cine-Report-Key",
                    required = false
            )
            String suppliedKey
    ) {

        // STEP 1: Authenticate the automation request.

        boolean validKey = suppliedKey != null
                && MessageDigest.isEqual(
                reportKey.getBytes(StandardCharsets.UTF_8),
                suppliedKey.getBytes(StandardCharsets.UTF_8)
        );

        if (!validKey) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid report key"
            );
        }

        // STEP 2: Calculate today's date using the
        // existing cinema Clock (Asia/Colombo).

        LocalDate today = LocalDate.now(clock);

        // STEP 3: Read the configured cinema's name.

        String cinemaName = cinemaRepository
                .findById(cinemaProfileId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Configured cinema profile not found"
                ))
                .getName();

        // STEP 4: Get showtimes whose start date is today.

        List<Map<String, Object>> todayShowtimes =
                showtimeService.getAllShowtimes(today, null)
                        .stream()
                        .map(showtime -> {

                            Map<String, Object> item =
                                    new LinkedHashMap<>();

                            item.put(
                                    "showtimeId",
                                    showtime.getId()
                            );

                            item.put(
                                    "movieTitle",
                                    showtime.getMovieTitle()
                            );

                            item.put(
                                    "showTime",
                                    showtime.getShowTime().toString()
                            );

                            item.put(
                                    "endDate",
                                    showtime.getEndDate().toString()
                            );

                            item.put(
                                    "endTime",
                                    showtime.getEndTime().toString()
                            );

                            item.put(
                                    "lifecycleStatus",
                                    showtime.getLifecycleStatus().name()
                            );

                            item.put(
                                    "active",
                                    showtime.isActive()
                            );

                            item.put(
                                    "bookable",
                                    showtime.isBookable()
                            );

                            return item;
                        })
                        .toList();

        // STEP 5: Reuse the existing verified
        // read-only reservation statistics service.

        Map<String, Object> statistics =
                statisticsService.buildSummary();

        // STEP 6: Construct the final API response.

        Map<String, Object> report =
                new LinkedHashMap<>();

        report.put("cinemaName", cinemaName);

        // Get all verified manager email addresses.
// n8n uses these addresses to deliver the daily report.

        report.put(
                "recipientEmails",
                cinemaRepository.findAllVerifiedManagerEmails()
        );

        report.put("reportDate", today.toString());

        report.put(
                "asOf",
                ZonedDateTime.now(clock)
                        .toOffsetDateTime()
                        .toString()
        );

        report.put("timezone", "Asia/Colombo");

        report.put("todayShowtimes", todayShowtimes);

        report.put("reservationStatistics", statistics);

        // STEP 7: Return JSON without modifying the database.

        return report;
    }
}