package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.MovieImage;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * {@link MovieImage} (චිත්‍රපට poster ද්විමය දත්ත - PostgreSQL {@code movie_image} වගුව)
 * සඳහා Spring Data JPA repository අතුරුමුහුණතයි.
 *
 * <p>{@code movieId} ({@code Long}) ප්‍රාථමික යතුර ලෙස භාවිතා වන බැවින්
 * {@code findById(movieId)} සහ {@code deleteById(movieId)} කෙලින්ම චිත්‍රපට ID එක මත ක්‍රියා කරයි.
 */
public interface MovieImageRepository
        extends JpaRepository<MovieImage, Long> {
}