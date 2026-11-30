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

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * චිත්‍රපට නාමාවලිය (Movie catalog) CRUD, archive/unarchive, සහ catalog refresh
 * මෙහෙයුම් කළමනාකරණය කරන Service පන්තියයි.
 */
@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final MovieImageRepository movieImageRepository;
    private final MovieCatalogRefreshService movieCatalogRefreshService;
    private final ShowtimeRepository showtimeRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** Legacy unit tests සඳහා backward-compatible constructor. */
    public MovieService(
            MovieRepository movieRepository,
            MovieImageRepository movieImageRepository,
            MovieCatalogRefreshService movieCatalogRefreshService
    ) {
        this(
                movieRepository,
                movieImageRepository,
                movieCatalogRefreshService,
                null,
                null,
                Clock.system(TimeConfig.CINEMA_TIME_ZONE)
        );
    }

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

        // STEP 1: Find the existing movie.
        Movie existingMovie = movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Movie not found with id: " + id
                ));

        // STEP 2: Update its information.
        existingMovie.setTitle(request.getTitle());

        existingMovie.setDescription(request.getDescription());

        existingMovie.setDurationMinutes(
                request.getDurationMinutes()
        );

        // STEP 3: Save the movie.
        Movie updatedMovie =
                movieRepository.save(existingMovie);

        // STEP 4: Request catalog refreshes for every showtime
        // associated with this movie.
        //
        // The AFTER_COMMIT listener will publish the
        // updated snapshots after the transaction commits.
        movieCatalogRefreshService.requestRefreshForMovie(
                updatedMovie.getId()
        );

        // STEP 5: Return the updated movie.
        return toResponse(updatedMovie);
    }

    /**
     * චිත්‍රපටයක් archive හෝ unarchive කරයි.
     *
     * <p>Archive කරන විට ({@code archived = true}):
     * <ul>
     *   <li>දැනට {@code active = true} පවතින showtimes lock කර {@code active = false} බවට පත් කර
     *       Kafka {@code cinema.catalog} හරහා update යවයි.</li>
     *   <li>පවතින customer bookings ({@code CONFIRMED}/{@code PAID}) කිසිවිටෙකත් අවලංගු නොකරයි.</li>
     * </ul>
     *
     * <p>Unarchive කරන විට ({@code archived = false}) පැරණි showtimes ස්වයංක්‍රීයව activate නොකරයි;
     * Manager හට අවශ්‍ය නම් වෙනම activate හෝ නව showtimes schedule කළ හැක.
     */
    @Transactional
    public MovieResponse archiveMovie(Long id, boolean archived) {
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
    public void deleteMovie(Long id) {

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