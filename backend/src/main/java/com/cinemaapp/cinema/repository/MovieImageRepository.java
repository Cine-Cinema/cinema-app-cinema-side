package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.MovieImage;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link MovieImage} (movie poster binary data in the
 * PostgreSQL {@code movie_image} table).
 *
 * <p>Because {@code movieId} ({@code Long}) is the primary key,
 * {@code findById(movieId)} and {@code deleteById(movieId)} work directly with the movie ID.
 */
public interface MovieImageRepository
        extends JpaRepository<MovieImage, Long> {
}