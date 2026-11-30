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

/**
 * Cinema Manager AI Bot එකට අවශ්‍ය
 * read-only database information සකස් කරයි.
 *
 * Movie, showtime, price සහ seat availability
 * ලබාගැනීමට existing services භාවිත කරයි.
 */
@Service
public class ChatbotContextService {

    // AI model එකට යවන records ගණන සීමා කරයි.
    private static final int MAX_RECORDS = 25;

    private final MovieRepository movieRepository;

    private final ShowtimeRepository showtimeRepository;

    private final CatalogSnapshotService catalogSnapshotService;

    private final Clock clock;

    public ChatbotContextService(
            MovieRepository movieRepository,
            ShowtimeRepository showtimeRepository,
            CatalogSnapshotService catalogSnapshotService,
            Clock clock
    ) {

        this.movieRepository = movieRepository;
        this.showtimeRepository = showtimeRepository;
        this.catalogSnapshotService = catalogSnapshotService;
        this.clock = clock;
    }

    /**
     * Manager chatbot එකට ලබාදෙන
     * database context එක නිර්මාණය කරයි.
     */
    public Map<String, Object> buildManagerContext() {

        LocalDateTime now = LocalDateTime.now(clock);

        // 1. Database එකෙන් movies ලබාගන්නවා.
        List<Movie> allMovies =
                movieRepository.findAll(
                        Sort.by("title")
                );

        // 2. Movies සඳහා ආරක්ෂිත fields තෝරනවා.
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

        // 3. සියලු showtimes කාල අනුපිළිවෙළින් ලබාගන්නවා.
        List<Showtime> upcomingShowtimes =
                showtimeRepository.findAll(
                                Sort.by("showDate", "showTime")
                        )
                        .stream()

                        // ආරම්භ වී නැති showtimes පමණයි.
                        .filter(showtime -> {

                            LocalDateTime start =
                                    showtime.getShowDate()
                                            .atTime(
                                                    showtime.getShowTime()
                                            );

                            return start.isAfter(now);
                        })
                        .toList();

        // 4. Existing CatalogSnapshotService reuse කරනවා.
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

        // 5. n8n වෙත යවන final context එක සකස් කරනවා.
        Map<String, Object> context =
                new LinkedHashMap<>();

        context.put(
                "asOf",
                ZonedDateTime.now(clock).toString()
        );

        context.put("movies", movies);

        context.put("upcomingShowtimes", showtimes);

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