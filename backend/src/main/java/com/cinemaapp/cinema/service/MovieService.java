package com.cinemaapp.cinema.service;

import com.cinemaapp.cinema.config.TimeConfig;
import com.cinemaapp.cinema.dto.MovieRequest;
import com.cinemaapp.cinema.dto.MovieResponse;
import com.cinemaapp.cinema.entity.Movie;
import com.cinemaapp.cinema.entity.Showtime;
import com.cinemaapp.cinema.exception.ResourceNotFoundException;
import com.cinemaapp.cinema.kafka.CatalogRefreshRequestedEvent;
import com.cinemaapp.cinema.repository.MovieImageRepository;
import com.cinemaapp.cinema.repository.MovieRepository;
import com.cinemaapp.cinema.repository.ShowtimeRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.Objects;
import java.util.Map;
import java.util.HashMap;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service that manages movie catalog CRUD, archive/unarchive, and catalog refresh actions.
 */
@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final MovieImageRepository movieImageRepository;
    private final MovieCatalogRefreshService movieCatalogRefreshService;
    private final ShowtimeRepository showtimeRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /**
     * Spring constructor dependency injection.
     */
    @Autowired
    public MovieService(
            MovieRepository movieRepository,
            MovieImageRepository movieImageRepository,
            MovieCatalogRefreshService movieCatalogRefreshService,
            ShowtimeRepository showtimeRepository,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.movieRepository = movieRepository;
        this.movieImageRepository = movieImageRepository;
        this.movieCatalogRefreshService = movieCatalogRefreshService;
        this.showtimeRepository = showtimeRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Returns all movies (or filtered by archived status) with poster URLs.
     */
    @Transactional(readOnly = true)
    public List<MovieResponse> getAllMovies() {
        return getAllMovies(null);
    }

    @Transactional(readOnly = true)
    public List<MovieResponse> getAllMovies(Boolean archived) {
        List<Movie> movies = archived == null
                ? movieRepository.findAll(Sort.by("id"))
                : movieRepository.findByArchivedOrderByIdAsc(archived);

        return movies.stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves a movie or throws 404 if it does not exist.
     */
    public MovieResponse getMovieById(Long id) {

        Movie movie = movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movie not found with id: " + id
                ));

        return toResponse(movie);
    }

    /**
     * Creates movie metadata.
     *
     * No catalog snapshot is needed until the movie has a showtime.
     */
    public MovieResponse createMovie(MovieRequest request) {

        Movie movie = new Movie(
                request.getTitle(),
                request.getDescription(),
                request.getDurationMinutes()
        );

        Movie savedMovie = movieRepository.save(movie);

        return toResponse(savedMovie);
    }

    /**
     * Updates movie metadata and requests catalog refresh
     * for ALL related showtimes.
     *
     * The helper must run inside this transaction so
     * its Spring events can be handled AFTER_COMMIT.
     */

    @Transactional
    public MovieResponse updateMovie(

            Long id,
            MovieRequest request
    ) {
        showtimeRepository.acquireScheduleLock();

        // STEP 1: Find the existing movie.
        Movie existingMovie = movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movie not found with id: " + id
                ));

        // STEP 2: Validate scheduling if duration has changed.
        if (!Objects.equals(
                existingMovie.getDurationMinutes(),
                request.getDurationMinutes()
        )) {

            validateDurationChange(
                    existingMovie,
                    request.getDurationMinutes()
            );
        }

        // STEP 3: Update movie information.
        existingMovie.setTitle(request.getTitle());

        existingMovie.setDescription(request.getDescription());

        existingMovie.setDurationMinutes(
                request.getDurationMinutes()
        );

        // STEP 4: Save the movie.
        Movie updatedMovie =
                movieRepository.save(existingMovie);

        // STEP 5: Request catalog refreshes.
        movieCatalogRefreshService.requestRefreshForMovie(
                updatedMovie.getId()
        );

        // STEP 6: Return the updated movie.
        return toResponse(updatedMovie);
    }

    /**
     * Ensures that changing a movie's duration does not
     * create overlapping showtimes in the single cinema hall.
     */
    private void validateDurationChange(
            Movie movie,
            Integer newDurationMinutes
    ) {

        Long movieId = movie.getId();

        List<Showtime> affectedShowtimes =
                showtimeRepository
                        .findByMovieIdOrderByShowDateAscShowTimeAsc(
                                movieId
                        );

        // No showtimes means no possible scheduling conflict.
        if (affectedShowtimes.isEmpty()) {
            return;
        }

        // Use the configured cinema timezone.
        LocalDateTime now = LocalDateTime.now(clock);

        // Protect screenings that have already started.
        for (Showtime showtime : affectedShowtimes) {

            LocalDateTime startDateTime = LocalDateTime.of(
                    showtime.getShowDate(),
                    showtime.getShowTime()
            );

            if (!startDateTime.isAfter(now)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot change movie duration because showtime ID "
                                + showtime.getId()
                                + " has already started."
                );
            }
        }

        List<Showtime> allShowtimes =
                showtimeRepository.findAll();

        // Cache movie durations to avoid repeated database queries.
        Map<Long, Integer> durations = new HashMap<>();

        // Use the proposed duration for every showtime
        // belonging to the movie being updated.
        durations.put(movieId, newDurationMinutes);

        for (Showtime affected : affectedShowtimes) {

            LocalDateTime newStart = LocalDateTime.of(
                    affected.getShowDate(),
                    affected.getShowTime()
            );

            LocalDateTime newEnd =
                    newStart.plusMinutes(newDurationMinutes);

            for (Showtime other : allShowtimes) {

                // A showtime cannot conflict with itself.
                if (Objects.equals(
                        affected.getId(),
                        other.getId()
                )) {
                    continue;
                }

                Integer otherDuration =
                        durations.computeIfAbsent(
                                other.getMovieId(),
                                id -> movieRepository.findById(id)
                                        .orElseThrow(() ->
                                                new IllegalStateException(
                                                        "Movie missing: " + id
                                                )
                                        )
                                        .getDurationMinutes()
                        );

                LocalDateTime otherStart = LocalDateTime.of(
                        other.getShowDate(),
                        other.getShowTime()
                );

                LocalDateTime otherEnd =
                        otherStart.plusMinutes(otherDuration);

                boolean overlaps =
                        newStart.isBefore(otherEnd)
                                && newEnd.isAfter(otherStart);

                if (overlaps) {

                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Cannot change movie duration to "
                                    + newDurationMinutes
                                    + " minutes. Showtime ID "
                                    + affected.getId()
                                    + " starting at "
                                    + newStart
                                    + " would overlap with showtime ID "
                                    + other.getId()
                                    + " starting at "
                                    + otherStart
                                    + ". Adjust the showtime schedule first."
                    );
                }
            }
        }
    }

    /**
     * Archives or unarchives a movie.
     *
     * <p>When archiving ({@code archived = true}):
     * <ul>
     *   <li>Locks active showtimes ({@code active = true}), sets {@code active = false},
     *       and sends updates via Kafka {@code cinema.catalog}.</li>
     *   <li>Never cancels existing customer bookings ({@code CONFIRMED}/{@code PAID}).</li>
     * </ul>
     *
     * <p>When unarchiving ({@code archived = false}), old showtimes are not turned back on
     * automatically; the manager can activate them separately or add new showtimes.
     */
    @Transactional
    public MovieResponse archiveMovie(Long id, boolean archived) {
        showtimeRepository.acquireScheduleLock();
        Movie movie = movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movie not found with id: " + id
                ));

        if (movie.isArchived() == archived) {
            return toResponse(movie);
        }

        movie.setArchived(archived);
        movie.setArchivedAt(archived ? LocalDateTime.now(clock) : null);
        Movie savedMovie = movieRepository.saveAndFlush(movie);

        if (archived && showtimeRepository != null) {
            List<Showtime> showtimes =
                    showtimeRepository.findByMovieIdOrderByShowDateAscShowTimeAsc(id);

            for (Showtime showtime : showtimes) {
                if (!showtime.isActive()) {
                    continue;
                }
                Showtime lockedShowtime = showtimeRepository
                        .findByIdForUpdate(showtime.getId())
                        .orElse(null);
                if (lockedShowtime != null && lockedShowtime.isActive()) {
                    lockedShowtime.setActive(false);
                    showtimeRepository.saveAndFlush(lockedShowtime);
                    if (eventPublisher != null) {
                        eventPublisher.publishEvent(
                                new CatalogRefreshRequestedEvent(lockedShowtime.getId())
                        );
                    }
                }
            }
        }

        return toResponse(savedMovie);
    }

    /**
     * Deletes a movie.
     *
     * Existing database foreign-key constraints protect
     * movies referenced by posters or showtimes.
     */
    @Transactional
    public void deleteMovie(Long id) {

        showtimeRepository.acquireScheduleLock();

        Movie movie = movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movie not found with id: " + id
                ));

        movieRepository.delete(movie);
    }

    /**
     * Returns the public relative poster URL
     * if a poster exists.
     */
    private String buildPosterUrl(Long movieId) {

        boolean posterExists =
                movieImageRepository.existsById(movieId);

        if (!posterExists) {
            return null;
        }

        return "/api/movies/" + movieId + "/poster";
    }

    /**
     * Adds the poster URL to the MovieResponse.
     */
    private MovieResponse attachPosterUrl(
            MovieResponse response
    ) {

        String posterUrl =
                buildPosterUrl(response.getId());

        response.setPosterUrl(posterUrl);

        return response;
    }

    /**
     * Converts a Movie entity into MovieResponse.
     */
    private MovieResponse toResponse(Movie movie) {

        MovieResponse response = new MovieResponse(
                movie.getId(),
                movie.getTitle(),
                movie.getDescription(),
                movie.getDurationMinutes(),
                movie.isArchived(),
                movie.getArchivedAt()
        );

        return attachPosterUrl(response);
    }
}