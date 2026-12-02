package com.cinemaapp.cinema.chatbot;

import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Showtime;

import com.cinemaapp.cinema.repository.MovieRepository;
import com.cinemaapp.cinema.repository.ShowtimeRepository;

import com.cinemaapp.cinema.service.CatalogSnapshotService;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.cinemaapp.cinema.dto.CinemaResponse;
import com.cinemaapp.cinema.service.CinemaProfileService;

/**
 * Prepares read-only database information for the Cinema Manager AI Bot.
 *
 * Uses existing services to get movie, showtime, price, and seat availability data.
 */
@Service
public class ChatbotContextService {

    // Limit how many records are sent to the AI model.
    private static final int MAX_RECORDS = 25;

    private final MovieRepository movieRepository;

    private final ShowtimeRepository showtimeRepository;

    private final CatalogSnapshotService catalogSnapshotService;

    private final Clock clock;

    private final CinemaProfileService cinemaProfileService;

    /**
     * Read-only booking statistics.
     */
    private final ReservationStatisticsService reservationStatisticsService;

    public ChatbotContextService(
            MovieRepository movieRepository,
            ShowtimeRepository showtimeRepository,
            CatalogSnapshotService catalogSnapshotService,
            CinemaProfileService cinemaProfileService,
            ReservationStatisticsService reservationStatisticsService,
            Clock clock
    ) {

        this.movieRepository = movieRepository;
        this.showtimeRepository = showtimeRepository;
        this.catalogSnapshotService = catalogSnapshotService;
        this.cinemaProfileService = cinemaProfileService;
        this.clock = clock;
        this.reservationStatisticsService = reservationStatisticsService;
    }

    /**
     * Builds the database context sent to the manager chatbot.
     */
    public Map<String, Object> buildManagerContext(
            Long cinemaId
    ) {

        LocalDateTime now = LocalDateTime.now(clock);

        // =======================================
        // CINEMA PROFILE INFORMATION
        // =======================================

        // 1. Get the signed-in manager's Cinema Profile.
        CinemaResponse cinema =
                cinemaProfileService.getProfile(cinemaId);

        // 2. Pick only the fields to share with the AI model.
        Map<String, Object> cinemaProfile =
                new LinkedHashMap<>();

        // 3. Add cinema name.
        cinemaProfile.put(
                "name",
                cinema.getName()
        );

        // 4. Add cinema address.
        cinemaProfile.put(
                "address",
                cinema.getAddress()
        );

        // 5. The database has no phone field, so set it to null (unknown).
        cinemaProfile.put(
                "contactPhone",
                null
        );

        // 6. Do not assume the manager login email is the public contact email.
        cinemaProfile.put(
                "publicContactEmail",
                null
        );

        // 7. No verified website is stored.
        cinemaProfile.put(
                "website",
                null
        );

        // 1. Load movies from the database.
        List<Movie> allMovies =
                movieRepository.findAll(
                        Sort.by("title")
                );

        // 2. Pick safe fields for each movie.
        List<Map<String, Object>> movies = allMovies
                .stream()
                .limit(MAX_RECORDS)
                .map(movie -> {

                    Map<String, Object> data =
                            new LinkedHashMap<>();

                    data.put("movieId", movie.getId());
                    data.put("title", movie.getTitle());
                    data.put("description", movie.getDescription());
                    data.put(
                            "durationMinutes",
                            movie.getDurationMinutes()
                    );
                    data.put("archived", movie.isArchived());

                    return data;
                })
                .toList();

        // 3. Load all showtimes sorted by date and time.
        List<Showtime> upcomingShowtimes =
                showtimeRepository.findAll(
                                Sort.by("showDate", "showTime")
                        )
                        .stream()

                        // Keep only showtimes that have not started yet.
                        .filter(showtime -> {

                            LocalDateTime start =
                                    showtime.getShowDate()
                                            .atTime(
                                                    showtime.getShowTime()
                                            );

                            return start.isAfter(now);
                        })
                        .toList();

        // 4. Reuse the existing CatalogSnapshotService.
        List<Map<String, Object>> showtimes =
                upcomingShowtimes
                        .stream()
                        .limit(MAX_RECORDS)
                        .map(showtime -> {

                            Map<String, Object> snapshot =
                                    catalogSnapshotService.buildSnapshot(
                                            showtime.getId()
                                    );

                            Map<String, Object> data =
                                    new LinkedHashMap<>();

                            data.put(
                                    "showtimeId",
                                    snapshot.get("showtimeId")
                            );

                            data.put(
                                    "title",
                                    snapshot.get("title")
                            );

                            data.put(
                                    "showDate",
                                    snapshot.get("showDate")
                            );

                            data.put(
                                    "showTime",
                                    snapshot.get("showTime")
                            );

                            data.put(
                                    "price",
                                    snapshot.get("price")
                            );

                            data.put(
                                    "totalSeats",
                                    snapshot.get("totalSeats")
                            );

                            data.put(
                                    "reservedSeats",
                                    snapshot.get("reservedSeats")
                            );

                            data.put(
                                    "availableSeats",
                                    snapshot.get("availableSeats")
                            );

                            data.put(
                                    "active",
                                    snapshot.get("active")
                            );

                            return data;
                        })
                        .toList();

        // 5. Build the final context map to send to n8n.
        Map<String, Object> context =
                new LinkedHashMap<>();

        context.put(
                "cinemaProfile",
                cinemaProfile
        );

        context.put(
                "asOf",
                ZonedDateTime.now(clock).toString()
        );

        context.put("movies", movies);

        context.put("upcomingShowtimes", showtimes);

        // Get read-only reservation statistics.
        Map<String, Object> reservationStatistics =
                reservationStatisticsService.buildSummary();

        // Add statistics to the AI chatbot context.
        context.put(
                "reservationStatistics",
                reservationStatistics
        );

        context.put(
                "moviesTruncated",
                allMovies.size() > MAX_RECORDS
        );

        context.put(
                "showtimesTruncated",
                upcomingShowtimes.size() > MAX_RECORDS
        );

        return context;
    }
}