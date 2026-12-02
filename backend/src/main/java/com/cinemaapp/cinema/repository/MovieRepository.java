package com.cinemaapp.cinema.repository;

import com.cinemaapp.cinema.entity.Movie;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link Movie} persistence operations.
 */
public interface MovieRepository extends JpaRepository<Movie, Long> {

    /**
     * Gets movies filtered by archived status, sorted by ID.
     */
    List<Movie> findByArchivedOrderByIdAsc(boolean archived);
}